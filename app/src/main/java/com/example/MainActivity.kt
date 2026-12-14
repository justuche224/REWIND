package com.example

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
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.BiometricLockHelper
import com.example.ui.EchoVaultRoot
import com.example.ui.EchoVaultViewModel
import com.example.ui.screens.BiometricLockOverlay
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.EchoVaultTheme

class MainActivity : FragmentActivity() {

    private val viewModel: EchoVaultViewModel by viewModels()
    private var promptInFlight: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val loadedSettings by viewModel.loadedVaultSettings.collectAsStateWithLifecycle()
            val isVaultLocked by viewModel.isVaultLocked.collectAsStateWithLifecycle()
            val lockErrorMessage by viewModel.lockErrorMessage.collectAsStateWithLifecycle()
            val biometricAvailable = BiometricLockHelper.canAuthenticate(this)

            // Sync FLAG_SECURE window protection with user preference and locked state
            LaunchedEffect(loadedSettings?.flagSecureEnabled, isVaultLocked) {
                val shouldSecure = (loadedSettings?.flagSecureEnabled == true) || isVaultLocked
                if (shouldSecure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Evaluate lock once DataStore preferences finish loading (prevents cold-launch flash)
            LaunchedEffect(loadedSettings?.biometricLockEnabled) {
                if (loadedSettings != null && viewModel.evaluateLockState(biometricAvailable)) {
                    triggerBiometricPrompt()
                }
            }

            EchoVaultTheme {
                val settings = loadedSettings
                val mustLock = settings != null && (
                    isVaultLocked ||
                        (settings.biometricLockEnabled && !viewModel.hasUnlockedThisSession && biometricAvailable)
                    )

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
                            biometricAvailable = biometricAvailable,
                            onRequestBiometricEnable = { enable ->
                                if (!enable) {
                                    if (biometricAvailable) {
                                        BiometricLockHelper.authenticate(
                                            activity = this,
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
                                } else if (biometricAvailable) {
                                    BiometricLockHelper.authenticate(
                                        activity = this,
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
                                if (settings.biometricLockEnabled && biometricAvailable) {
                                    BiometricLockHelper.authenticate(
                                        activity = this,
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

    override fun onStart() {
        super.onStart()
        viewModel.refreshSystemStatus()
        if (viewModel.evaluateLockState(BiometricLockHelper.canAuthenticate(this))) {
            triggerBiometricPrompt()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.onAppBackgrounded()
        }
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
