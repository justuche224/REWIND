package com.zynkart.rewind

import android.app.ActivityManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.annotation.VisibleForTesting
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.zynkart.rewind.disguise.EXTRA_ENTRY_TOKEN
import com.zynkart.rewind.disguise.EntryGate
import com.zynkart.rewind.disguise.EntryToken
import com.zynkart.rewind.disguise.LauncherSwitcher
import com.zynkart.rewind.disguise.VaultEntryGuard
import com.zynkart.rewind.puzzles.PuzzlesActivity
import com.zynkart.rewind.security.BiometricLockHelper
import com.zynkart.rewind.service.VaultAlertNotifier
import com.zynkart.rewind.ui.EchoVaultRoot
import com.zynkart.rewind.ui.EchoVaultViewModel
import com.zynkart.rewind.ui.screens.BiometricLockOverlay
import com.zynkart.rewind.ui.theme.AmoledBlack
import com.zynkart.rewind.ui.theme.EchoVaultTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val EXTRA_DISGUISE_TURNED_OFF = "com.zynkart.rewind.extra.DISGUISE_TURNED_OFF"

class VaultActivity : FragmentActivity() {

    private val viewModel: EchoVaultViewModel by viewModels()
    private var promptInFlight: Boolean = false
    private var unlockPromptInFlight: Boolean = false
    // A lock-guarded action's prompt (turn off disguise, change code, wipe): same exemption as the unlock prompt.
    private var guardedPromptInFlight: Boolean = false

    /** Shows the prompt for lock-guarded actions; replaced in tests. */
    @VisibleForTesting
    internal var guardedAuthenticator: (
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String?) -> Unit
    ) -> Unit = { activity, title, subtitle, onSuccess, onFailure ->
        BiometricLockHelper.authenticate(activity, title, subtitle, onSuccess, onFailure)
    }
    private var puzzlesTaskDescriptionShown: Boolean = false
    private var userLeft: Boolean = false
    private var biometricAvailable by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Consume the single-use token before anything can suspend, then let the disguise state decide.
        val tokenValid = consumeEntryToken(intent)
        viewModel.requestEntry(tokenValid)
        // A token only exists while disguised: make the very first frame secure.
        if (tokenValid) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        // Until entry is decided, recents must not read "Rewind" (e.g. a stale alert tapped while disguised).
        // The enabled launcher alias is a synchronous stand-in for the disguise state.
        if (tokenValid ||
            (viewModel.entryGate.value != EntryGate.Allowed && LauncherSwitcher.isPuzzlesLauncherEnabled(this))
        ) {
            showPuzzlesTaskDescription(true)
        }
        lifecycleScope.launch {
            viewModel.entryGate.first { it == EntryGate.Denied }
            redirectToPuzzles()
        }
        lifecycleScope.launch {
            viewModel.disguiseTurnedOn.collect { openPuzzlesAsTaskRoot() }
        }
        lifecycleScope.launch {
            viewModel.disguiseTurnedOff.collect { openVaultAsTaskRoot() }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        biometricAvailable = BiometricLockHelper.canAuthenticate(this)
        handleNotificationDeepLink(intent)
        if (intent?.getBooleanExtra(EXTRA_DISGUISE_TURNED_OFF, false) == true) {
            intent.removeExtra(EXTRA_DISGUISE_TURNED_OFF)
            viewModel.showMessage("Disguise turned off")
        }

        setContent {
            val loadedSettings by viewModel.loadedVaultSettings.collectAsStateWithLifecycle()
            val isVaultLocked by viewModel.isVaultLocked.collectAsStateWithLifecycle()
            val hasUnlockedThisSession by viewModel.hasUnlockedThisSession.collectAsStateWithLifecycle()
            val lockErrorMessage by viewModel.lockErrorMessage.collectAsStateWithLifecycle()
            val entryGate by viewModel.entryGate.collectAsStateWithLifecycle()
            val isDisguised by viewModel.isDisguised.collectAsStateWithLifecycle()
            val canUseBiometrics = biometricAvailable
            val entryAllowed = entryGate == EntryGate.Allowed
            // Unknown counts as disguised (fail closed)
            val disguisedSession = entryAllowed && isDisguised != false

            val settings = loadedSettings
            val mustLock = settings != null && (
                isVaultLocked ||
                    (settings.biometricLockEnabled && !hasUnlockedThisSession && canUseBiometrics)
                )

            // Sync FLAG_SECURE window protection with user preference, effective lock state and disguise
            LaunchedEffect(settings?.flagSecureEnabled, mustLock, disguisedSession) {
                val shouldSecure = (settings?.flagSecureEnabled == true) || mustLock || disguisedSession
                if (shouldSecure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Recents must read "Puzzles" while disguised
            LaunchedEffect(disguisedSession, entryAllowed) {
                if (entryAllowed) showPuzzlesTaskDescription(disguisedSession)
            }

            // Evaluate lock once DataStore preferences finish loading and entry is granted (prevents cold-launch flash)
            LaunchedEffect(settings?.biometricLockEnabled, canUseBiometrics, entryAllowed) {
                if (entryAllowed && settings != null && viewModel.evaluateLockState(canUseBiometrics)) {
                    triggerBiometricPrompt()
                }
            }

            EchoVaultTheme {
                when {
                    !entryAllowed || settings == null -> {
                        // Hold pitch-black AMOLED splash until entry is granted and preferences load,
                        // so private chats never flash (and never show at all to a disguised, ungranted launch)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AmoledBlack)
                        )
                    }

                    mustLock -> {
                        BiometricLockOverlay(
                            errorMessage = lockErrorMessage,
                            onUnlockClick = { triggerBiometricPrompt() }
                        )
                    }

                    else -> {
                        EchoVaultRoot(
                            viewModel = viewModel,
                            biometricAvailable = canUseBiometrics,
                            onRequestBiometricEnable = { enable ->
                                if (!enable) {
                                    if (canUseBiometrics) {
                                        launchGuardedBiometric(
                                            title = "Disable Biometric Lock",
                                            subtitle = "Confirm your identity to turn off app lock",
                                            onSuccess = {
                                                viewModel.setBiometricLockEnabled(false)
                                                viewModel.onVaultLockDisabled()
                                                viewModel.showMessage("Biometric lock disabled")
                                            },
                                            onFailure = { msg ->
                                                if (!msg.isNullOrBlank()) {
                                                    viewModel.showMessage(msg)
                                                }
                                            }
                                        )
                                    } else {
                                        viewModel.setBiometricLockEnabled(false)
                                        viewModel.onVaultLockDisabled()
                                    }
                                } else if (canUseBiometrics) {
                                    launchGuardedBiometric(
                                        title = "Enable Biometric Lock",
                                        subtitle = "Confirm your identity to protect Rewind",
                                        onSuccess = {
                                            viewModel.onVaultUnlocked()
                                            viewModel.setBiometricLockEnabled(true)
                                            viewModel.showMessage("Biometric lock enabled")
                                        },
                                        onFailure = { msg ->
                                            if (!msg.isNullOrBlank()) {
                                                viewModel.showMessage(msg)
                                            }
                                        }
                                    )
                                } else {
                                    viewModel.showMessage("Set up a fingerprint, face unlock, or screen lock in Android Settings first")
                                }
                            },
                            onRequestWipeVault = {
                                if (settings.biometricLockEnabled && canUseBiometrics) {
                                    launchGuardedBiometric(
                                        title = "Confirm Vault Wipe",
                                        subtitle = "Verify your identity to permanently erase all archived data",
                                        onSuccess = { viewModel.wipeEntireVault() },
                                        onFailure = { msg ->
                                            if (!msg.isNullOrBlank()) {
                                                viewModel.showMessage(msg)
                                            }
                                        }
                                    )
                                } else {
                                    viewModel.wipeEntireVault()
                                }
                            },
                            onRequestTurnOnDisguise = { code ->
                                runLockGuarded(
                                    lockEnabled = settings.biometricLockEnabled && canUseBiometrics,
                                    title = "Turn On Disguise",
                                    subtitle = "Confirm your identity to disguise Rewind",
                                    action = { viewModel.turnOnDisguise(code) }
                                )
                            },
                            onRequestChangeDisguiseCode = { code ->
                                runLockGuarded(
                                    lockEnabled = settings.biometricLockEnabled && canUseBiometrics,
                                    title = "Change Code",
                                    subtitle = "Confirm your identity to change the code",
                                    action = { viewModel.changeDisguiseCode(code) }
                                )
                            },
                            onRequestTurnOffDisguise = {
                                runLockGuarded(
                                    lockEnabled = settings.biometricLockEnabled && canUseBiometrics,
                                    title = "Turn Off Disguise",
                                    subtitle = "Confirm your identity to turn off the disguise",
                                    action = { viewModel.turnOffDisguise() }
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val tokenValid = consumeEntryToken(intent)
        viewModel.requestEntry(tokenValid)
        if (tokenValid) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        handleNotificationDeepLink(intent)
    }

    override fun onStart() {
        super.onStart()
        // A disguised session kept alive for an external screen must not be resumed much later without the code.
        if (viewModel.consumeExpiredDisguisedReturn(SystemClock.elapsedRealtime()) && viewModel.isDisguised.value != false) {
            redirectToPuzzles()
            return
        }
        biometricAvailable = BiometricLockHelper.canAuthenticate(this)
        viewModel.refreshSystemStatus()
        if (viewModel.entryGate.value == EntryGate.Allowed && viewModel.evaluateLockState(biometricAvailable)) {
            triggerBiometricPrompt()
        }
    }

    override fun onResume() {
        super.onResume()
        // Every return from an external screen passes through here (after onStart's lock evaluation),
        // and nothing resumes between marking a launch and the pause it causes.
        viewModel.clearExternalLaunchPending()
        userLeft = false
    }

    /**
     * Home / recents switch. Android also sends this hint when we start an activity ourselves (no
     * FLAG_ACTIVITY_NO_USER_ACTION), so ignore it while one of our launches or our own prompt is in flight:
     * those are the exemptions, and onResume / failed launches clear them for a real Home press later.
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!viewModel.isExternalLaunchPending() && !ownPromptInFlight()) userLeft = true
    }

    override fun onStop() {
        super.onStop()
        // Below API 30 the PIN/pattern fallback of our prompts is a separate activity that stops this one;
        // finishing then would lose the result. The archive stays hidden behind the lock overlay meanwhile
        // (unlock prompt) or behind the system credential screen (guarded actions).
        val credentialScreenOpen = ownPromptInFlight() && Build.VERSION.SDK_INT < Build.VERSION_CODES.R
        promptInFlight = false
        unlockPromptInFlight = false
        guardedPromptInFlight = false
        if (!isChangingConfigurations) {
            viewModel.onAppBackgrounded()
        }
        val disguised = viewModel.isDisguised.value != false // unknown counts as disguised (fail closed)
        val exempt = !userLeft && (viewModel.isExternalLaunchPending() || credentialScreenOpen)
        userLeft = false
        if (VaultEntryGuard.finishOnStop(disguised, isChangingConfigurations, exempt)) {
            finish()
        } else if (disguised && !isChangingConfigurations) {
            viewModel.onDisguisedExemptStop(SystemClock.elapsedRealtime())
        }
    }

    /** Reads and strips the entry token; true only for the one live token PuzzlesActivity issued. */
    private fun consumeEntryToken(intent: Intent?): Boolean {
        val token = intent?.getStringExtra(EXTRA_ENTRY_TOKEN) ?: return false
        intent.removeExtra(EXTRA_ENTRY_TOKEN)
        return EntryToken.consume(token)
    }

    private fun redirectToPuzzles() {
        if (isFinishing) return
        startActivity(
            Intent(this, PuzzlesActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        )
        finish()
    }

    /**
     * After turning the disguise on: the game becomes the task root, so the archive leaves the back stack.
     * In the background a start may be blocked silently, so there we only drop the task (and its Rewind
     * thumbnail); the launcher already opens the game.
     */
    private fun openPuzzlesAsTaskRoot() {
        if (isFinishing) return
        val foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        val started = foreground && runCatching {
            startActivity(
                Intent(this, PuzzlesActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
        }.isSuccess
        // After a successful CLEAR_TASK start the task belongs to the game: only finish this activity.
        if (started) finish() else finishAndRemoveTask()
    }

    /**
     * After turning the disguise off: the game was the task root, so Back would land in it. Restart Rewind
     * as the task root (no token: it is no longer disguised). In the background, only drop the task.
     */
    private fun openVaultAsTaskRoot() {
        if (isFinishing) return
        val foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        val started = foreground && runCatching {
            startActivity(
                Intent(this, VaultActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    .putExtra(EXTRA_DISGUISE_TURNED_OFF, true)
            )
        }.isSuccess
        if (started) finish() else finishAndRemoveTask()
    }

    @Suppress("DEPRECATION") // the label/bitmap constructor is the only one that works on API 24-27
    private fun showPuzzlesTaskDescription(disguised: Boolean) {
        if (disguised) {
            setTaskDescription(ActivityManager.TaskDescription(getString(R.string.puzzles_name), puzzlesIcon()))
            puzzlesTaskDescriptionShown = true
        } else if (puzzlesTaskDescriptionShown) {
            setTaskDescription(ActivityManager.TaskDescription(getString(R.string.app_name)))
            puzzlesTaskDescriptionShown = false
        }
    }

    private fun puzzlesIcon(): Bitmap? =
        runCatching { ContextCompat.getDrawable(this, R.mipmap.ic_puzzles)?.toBitmap() }.getOrNull()

    private fun handleNotificationDeepLink(intent: Intent?) {
        val convId = intent?.getLongExtra(VaultAlertNotifier.EXTRA_CONVERSATION_ID, -1L) ?: -1L
        if (convId > 0L) {
            viewModel.setPendingNavigationConversationId(convId)
            intent?.removeExtra(VaultAlertNotifier.EXTRA_CONVERSATION_ID)
        }
    }

    private fun ownPromptInFlight(): Boolean = unlockPromptInFlight || guardedPromptInFlight

    @VisibleForTesting
    internal fun launchGuardedBiometric(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String?) -> Unit
    ) {
        if (promptInFlight) return
        promptInFlight = true
        guardedPromptInFlight = true
        // Every outcome (success, failure, cancel, error, a launch that throws) clears both flags.
        var settled = false
        val clear = {
            settled = true
            promptInFlight = false
            guardedPromptInFlight = false
        }
        try {
            guardedAuthenticator(
                this,
                title,
                subtitle,
                {
                    clear()
                    onSuccess()
                },
                { msg ->
                    clear()
                    onFailure(msg)
                }
            )
        } catch (e: Exception) {
            if (settled) throw e // thrown by a callback, not by the launch
            clear()
            onFailure(e.localizedMessage)
        }
    }

    /** Runs [action] directly, or behind the biometric prompt when the app lock is on and usable. */
    private fun runLockGuarded(lockEnabled: Boolean, title: String, subtitle: String, action: () -> Unit) {
        if (!lockEnabled) {
            action()
            return
        }
        launchGuardedBiometric(
            title = title,
            subtitle = subtitle,
            onSuccess = action,
            onFailure = { msg ->
                if (!msg.isNullOrBlank()) {
                    viewModel.showMessage(msg)
                }
            }
        )
    }

    private fun triggerBiometricPrompt() {
        if (promptInFlight) return
        promptInFlight = true
        unlockPromptInFlight = true
        viewModel.onVaultLockError(null)
        BiometricLockHelper.authenticate(
            activity = this,
            onSuccess = {
                promptInFlight = false
                unlockPromptInFlight = false
                viewModel.onVaultUnlocked()
            },
            onFailure = { msg ->
                promptInFlight = false
                unlockPromptInFlight = false
                viewModel.onVaultLockError(msg)
            }
        )
    }
}
