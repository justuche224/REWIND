package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "echovault_prefs")

data class VaultSettings(
    val biometricLockEnabled: Boolean = false,
    val autoLockTimeoutSeconds: Int = 0,
    val flagSecureEnabled: Boolean = false,
    val skipOtpMessages: Boolean = true,
    val retentionDays: Int = 30,
    val autoScanSafOnNotification: Boolean = true,
    val hasDismissedSetupBanner: Boolean = false,
    val lastCleanupAt: Long = 0L
) {
    companion object {
        const val RETENTION_FOREVER = -1
        val RETENTION_OPTIONS = listOf(7, 30, 90, 365, RETENTION_FOREVER)
        val LOCK_TIMEOUT_OPTIONS = listOf(0, 60, 300)
    }
}

class VaultPreferences(private val context: Context) {

    private object Keys {
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock_enabled")
        val AUTO_LOCK_TIMEOUT = intPreferencesKey("auto_lock_timeout_seconds")
        val FLAG_SECURE = booleanPreferencesKey("flag_secure_enabled")
        val SKIP_OTP_MESSAGES = booleanPreferencesKey("skip_otp_messages")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val AUTO_SCAN_SAF = booleanPreferencesKey("auto_scan_saf_on_notification")
        val DISMISSED_SETUP = booleanPreferencesKey("dismissed_setup_banner")
        val LAST_CLEANUP_AT = longPreferencesKey("last_cleanup_at")
    }

    val settingsFlow: Flow<VaultSettings> = context.vaultDataStore.data.map { prefs ->
        VaultSettings(
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            autoLockTimeoutSeconds = prefs[Keys.AUTO_LOCK_TIMEOUT] ?: 0,
            flagSecureEnabled = prefs[Keys.FLAG_SECURE] ?: false,
            skipOtpMessages = prefs[Keys.SKIP_OTP_MESSAGES] ?: true,
            retentionDays = prefs[Keys.RETENTION_DAYS] ?: 30,
            autoScanSafOnNotification = prefs[Keys.AUTO_SCAN_SAF] ?: true,
            hasDismissedSetupBanner = prefs[Keys.DISMISSED_SETUP] ?: false,
            lastCleanupAt = prefs[Keys.LAST_CLEANUP_AT] ?: 0L
        )
    }

    suspend fun getSettings(): VaultSettings = settingsFlow.first()

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setAutoLockTimeoutSeconds(seconds: Int) {
        context.vaultDataStore.edit { it[Keys.AUTO_LOCK_TIMEOUT] = seconds }
    }

    suspend fun setFlagSecureEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.FLAG_SECURE] = enabled }
    }

    suspend fun setSkipOtpMessages(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.SKIP_OTP_MESSAGES] = enabled }
    }

    suspend fun setRetentionDays(days: Int) {
        context.vaultDataStore.edit { it[Keys.RETENTION_DAYS] = days }
    }

    suspend fun setAutoScanSafOnNotification(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.AUTO_SCAN_SAF] = enabled }
    }

    suspend fun setDismissedSetupBanner(dismissed: Boolean) {
        context.vaultDataStore.edit { it[Keys.DISMISSED_SETUP] = dismissed }
    }

    suspend fun recordLastCleanupAt(timestamp: Long) {
        context.vaultDataStore.edit { it[Keys.LAST_CLEANUP_AT] = timestamp }
    }
}
