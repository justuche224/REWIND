package com.zynkart.rewind

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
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
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zynkart.rewind.security.BiometricLockHelper
import com.zynkart.rewind.service.VaultAlertNotifier
import com.zynkart.rewind.ui.EchoVaultRoot
import com.zynkart.rewind.ui.EchoVaultViewModel
import com.zynkart.rewind.ui.screens.BiometricLockOverlay
import com.zynkart.rewind.ui.theme.AmoledBlack
import com.zynkart.rewind.ui.theme.EchoVaultTheme

class VaultActivity : FragmentActivity() {

    private val viewModel: EchoVaultViewModel by viewModels()
    private var promptInFlight: Boolean = false
    private var biometricAvailable by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        biometricAvailable = BiometricLockHelper.canAuthenticate(this)
        handleNotificationDeepLink(intent)

        setContent {
            val loadedSettings by viewModel.loadedVaultSettings.collectAsStateWithLifecycle()
            val isVaultLocked by viewModel.isVaultLocked.collectAsStateWithLifecycle()
            val hasUnlockedThisSession by viewModel.hasUnlockedThisSession.collectAsStateWithLifecycle()
            val lockErrorMessage by viewModel.lockErrorMessage.collectAsStateWithLifecycle()
            val canUseBiometrics = biometricAvailable

            val settings = loadedSettings
            val mustLock = settings != null && (
                isVaultLocked ||
                    (settings.biometricLockEnabled && !hasUnlockedThisSession && canUseBiometrics)
                )

            // Sync FLAG_SECURE window protection with user preference and effective lock state
            LaunchedEffect(settings?.flagSecureEnabled, mustLock) {
                val shouldSecure = (settings?.flagSecureEnabled == true) || mustLock
                if (shouldSecure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Evaluate lock once DataStore preferences finish loading (prevents cold-launch flash)
            LaunchedEffect(settings?.biometricLockEnabled, canUseBiometrics) {
                if (settings != null && viewModel.evaluateLockState(canUseBiometrics)) {
                    triggerBiometricPrompt()
                }
            }

            EchoVaultTheme {
                when {
                    settings == null -> {
                        // Hold pitch-black AMOLED splash until preferences load so private chats never flash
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
        handleNotificationDeepLink(intent)
    }

    override fun onStart() {
        super.onStart()
        biometricAvailable = BiometricLockHelper.canAuthenticate(this)
        viewModel.refreshSystemStatus()
        if (viewModel.evaluateLockState(biometricAvailable)) {
            triggerBiometricPrompt()
        }
    }

    override fun onStop() {
        super.onStop()
        promptInFlight = false
        if (!isChangingConfigurations) {
            viewModel.onAppBackgrounded()
        }
    }

    private fun handleNotificationDeepLink(intent: Intent?) {
        val convId = intent?.getLongExtra(VaultAlertNotifier.EXTRA_CONVERSATION_ID, -1L) ?: -1L
        if (convId > 0L) {
            viewModel.setPendingNavigationConversationId(convId)
            intent?.removeExtra(VaultAlertNotifier.EXTRA_CONVERSATION_ID)
        }
    }

    private fun launchGuardedBiometric(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String?) -> Unit
    ) {
        if (promptInFlight) return
        promptInFlight = true
        BiometricLockHelper.authenticate(
            activity = this,
            title = title,
            subtitle = subtitle,
            onSuccess = {
                promptInFlight = false
                onSuccess()
            },
            onFailure = { msg ->
                promptInFlight = false
                onFailure(msg)
            }
        )
    }

    private fun triggerBiometricPrompt() {
        if (promptInFlight) return
        promptInFlight = true
        viewModel.onVaultLockError(null)
        BiometricLockHelper.authenticate(
            activity = this,
            onSuccess = {
                promptInFlight = false
                viewModel.onVaultUnlocked()
            },
            onFailure = { msg ->
                promptInFlight = false
                viewModel.onVaultLockError(msg)
            }
        )
    }
}
