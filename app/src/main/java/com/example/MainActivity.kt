package com.example

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.BiometricLockHelper
import com.example.ui.EchoVaultRoot
import com.example.ui.EchoVaultViewModel
import com.example.ui.screens.BiometricLockOverlay
import com.example.ui.theme.EchoVaultTheme

class MainActivity : FragmentActivity() {

    private val viewModel: EchoVaultViewModel by viewModels()

    private var isVaultLocked by mutableStateOf(false)
    private var lockErrorMessage by mutableStateOf<String?>(null)
    private var lastBackgroundedAt: Long = 0L
    private var hasUnlockedThisSession: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val settings by viewModel.vaultSettings.collectAsStateWithLifecycle()
            val biometricAvailable = BiometricLockHelper.canAuthenticate(this)

            // Sync FLAG_SECURE window protection with user preference
            LaunchedEffect(settings.flagSecureEnabled) {
                if (settings.flagSecureEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Lock on cold launch if biometric lock is enabled
            LaunchedEffect(settings.biometricLockEnabled) {
                if (settings.biometricLockEnabled && !hasUnlockedThisSession && biometricAvailable) {
                    isVaultLocked = true
                    triggerBiometricPrompt()
                } else if (!settings.biometricLockEnabled) {
                    isVaultLocked = false
                }
            }

            EchoVaultTheme {
                if (isVaultLocked && settings.biometricLockEnabled) {
                    BiometricLockOverlay(
                        errorMessage = lockErrorMessage,
                        onUnlockClick = { triggerBiometricPrompt() }
                    )
                } else {
                    EchoVaultRoot(
                        viewModel = viewModel,
                        biometricAvailable = biometricAvailable,
                        onRequestBiometricEnable = { enable ->
                            if (!enable) {
                                viewModel.setBiometricLockEnabled(false)
                                isVaultLocked = false
                            } else if (biometricAvailable) {
                                BiometricLockHelper.authenticate(
                                    activity = this,
                                    title = "Enable Biometric Lock",
                                    subtitle = "Confirm your identity to protect EchoVault",
                                    onSuccess = {
                                        hasUnlockedThisSession = true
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
                        }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.refreshSystemStatus()
        val settings = viewModel.vaultSettings.value
        if (settings.biometricLockEnabled && lastBackgroundedAt > 0L) {
            val elapsedSeconds = (System.currentTimeMillis() - lastBackgroundedAt) / 1000L
            if (elapsedSeconds >= settings.autoLockTimeoutSeconds && BiometricLockHelper.canAuthenticate(this)) {
                isVaultLocked = true
                triggerBiometricPrompt()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            lastBackgroundedAt = System.currentTimeMillis()
        }
    }

    private fun triggerBiometricPrompt() {
        lockErrorMessage = null
        BiometricLockHelper.authenticate(
            activity = this,
            onSuccess = {
                hasUnlockedThisSession = true
                isVaultLocked = false
                lockErrorMessage = null
            },
            onFailure = { msg ->
                lockErrorMessage = msg
            }
        )
    }
}
