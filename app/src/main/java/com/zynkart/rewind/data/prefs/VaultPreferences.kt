package com.zynkart.rewind.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "echovault_prefs")

data class SafScanRules(
    val includeImages: Boolean = true,
    val includeVideos: Boolean = true,
    val includeAudio: Boolean = true,
    val includeDocuments: Boolean = true,
    val minFileSizeKb: Int = 0,
    val maxFileSizeMb: Int = DEFAULT_MAX_FILE_SIZE_MB,
    val maxVideoSizeMb: Int = DEFAULT_MAX_VIDEO_SIZE_MB,
    val maxFilesPerScan: Int = DEFAULT_MAX_FILES_PER_SCAN,
    val skipSentSubfolders: Boolean = true
) {
    val minFileSizeBytes: Long
        get() = minFileSizeKb.coerceAtLeast(0).toLong() * 1024L

    val maxFileSizeBytes: Long
        get() = if (maxFileSizeMb <= 0) Long.MAX_VALUE else maxFileSizeMb.toLong() * 1024L * 1024L

    val maxVideoSizeBytes: Long
        get() = if (maxVideoSizeMb <= 0) Long.MAX_VALUE else maxVideoSizeMb.toLong() * 1024L * 1024L

    fun summaryLabel(): String {
        val parts = mutableListOf<String>()
        if (minFileSizeKb > 0) {
            parts += "Min ${formatKbLimit(minFileSizeKb)}"
        }
        parts += if (includeVideos) {
            if (maxVideoSizeMb > 0) "Videos ≤ ${maxVideoSizeMb} MB" else "Videos: any size"
        } else {
            "Videos off"
        }
        parts += if (maxFileSizeMb > 0) "Files ≤ ${maxFileSizeMb} MB" else "Files: any size"
        if (!includeImages || !includeAudio || !includeDocuments) {
            val disabled = buildList {
                if (!includeImages) add("Photos")
                if (!includeAudio) add("Audio")
                if (!includeDocuments) add("Docs")
            }
            parts += "No ${disabled.joinToString("/")}"
        }
        return parts.joinToString(" • ")
    }

    companion object {
        const val NO_LIMIT = 0
        const val DEFAULT_MAX_FILE_SIZE_MB = 35
        const val DEFAULT_MAX_VIDEO_SIZE_MB = 25
        const val DEFAULT_MAX_FILES_PER_SCAN = 120

        val MIN_SIZE_KB_OPTIONS = listOf(0, 10, 50, 100, 500, 1024)
        val MAX_FILE_MB_OPTIONS = listOf(5, 10, 25, 35, 50, 100, NO_LIMIT)
        val MAX_VIDEO_MB_OPTIONS = listOf(5, 10, 15, 25, 50, 100, NO_LIMIT)
        val MAX_FILES_PER_SCAN_OPTIONS = listOf(50, 120, 250, 500)

        fun formatKbLimit(kb: Int): String = when {
            kb <= 0 -> "No min"
            kb >= 1024 && kb % 1024 == 0 -> "${kb / 1024} MB"
            kb >= 1024 -> String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
            else -> "$kb KB"
        }

        fun formatMbLimit(mb: Int): String = if (mb <= 0) "No limit" else "$mb MB"
    }
}

data class VaultSettings(
    val biometricLockEnabled: Boolean = false,
    val autoLockTimeoutSeconds: Int = 0,
    val flagSecureEnabled: Boolean = false,
    val skipOtpMessages: Boolean = true,
    val alertOnDeleteOrEdit: Boolean = false,
    val retentionDays: Int = 30,
    val autoScanSafOnNotification: Boolean = true,
    val hasDismissedSetupBanner: Boolean = false,
    val hasDismissedFolderTipsBanner: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val lastCleanupAt: Long = 0L,
    val safScanRules: SafScanRules = SafScanRules(),
    val onboardingStepId: String? = null,
    val dismissedSetupItemIds: Set<String> = emptySet()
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
        val ALERT_ON_DELETE_OR_EDIT = booleanPreferencesKey("alert_on_delete_or_edit")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val AUTO_SCAN_SAF = booleanPreferencesKey("auto_scan_saf_on_notification")
        val DISMISSED_SETUP = booleanPreferencesKey("dismissed_setup_banner")
        val DISMISSED_SETUP_ITEMS = stringSetPreferencesKey("dismissed_setup_items")
        val DISMISSED_FOLDER_TIPS = booleanPreferencesKey("dismissed_folder_tips_banner")
        val COMPLETED_ONBOARDING = booleanPreferencesKey("completed_onboarding")
        val ONBOARDING_STEP = stringPreferencesKey("onboarding_step")
        val LAST_CLEANUP_AT = longPreferencesKey("last_cleanup_at")

        // SAF folder scanner limits & filters
        val SAF_INCLUDE_IMAGES = booleanPreferencesKey("saf_include_images")
        val SAF_INCLUDE_VIDEOS = booleanPreferencesKey("saf_include_videos")
        val SAF_INCLUDE_AUDIO = booleanPreferencesKey("saf_include_audio")
        val SAF_INCLUDE_DOCUMENTS = booleanPreferencesKey("saf_include_documents")
        val SAF_MIN_FILE_SIZE_KB = intPreferencesKey("saf_min_file_size_kb")
        val SAF_MAX_FILE_SIZE_MB = intPreferencesKey("saf_max_file_size_mb")
        val SAF_MAX_VIDEO_SIZE_MB = intPreferencesKey("saf_max_video_size_mb")
        val SAF_MAX_FILES_PER_SCAN = intPreferencesKey("saf_max_files_per_scan")
        val SAF_SKIP_SENT_SUBFOLDERS = booleanPreferencesKey("saf_skip_sent_subfolders")
    }

    val settingsFlow: Flow<VaultSettings> = context.vaultDataStore.data.map { prefs ->
        VaultSettings(
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            autoLockTimeoutSeconds = prefs[Keys.AUTO_LOCK_TIMEOUT] ?: 0,
            flagSecureEnabled = prefs[Keys.FLAG_SECURE] ?: false,
            skipOtpMessages = prefs[Keys.SKIP_OTP_MESSAGES] ?: true,
            alertOnDeleteOrEdit = prefs[Keys.ALERT_ON_DELETE_OR_EDIT] ?: false,
            retentionDays = prefs[Keys.RETENTION_DAYS] ?: 30,
            autoScanSafOnNotification = prefs[Keys.AUTO_SCAN_SAF] ?: true,
            hasDismissedSetupBanner = prefs[Keys.DISMISSED_SETUP] ?: false,
            dismissedSetupItemIds = prefs[Keys.DISMISSED_SETUP_ITEMS].orEmpty(),
            hasDismissedFolderTipsBanner = prefs[Keys.DISMISSED_FOLDER_TIPS] ?: false,
            hasCompletedOnboarding = prefs[Keys.COMPLETED_ONBOARDING] ?: false,
            onboardingStepId = prefs[Keys.ONBOARDING_STEP],
            lastCleanupAt = prefs[Keys.LAST_CLEANUP_AT] ?: 0L,
            safScanRules = SafScanRules(
                includeImages = prefs[Keys.SAF_INCLUDE_IMAGES] ?: true,
                includeVideos = prefs[Keys.SAF_INCLUDE_VIDEOS] ?: true,
                includeAudio = prefs[Keys.SAF_INCLUDE_AUDIO] ?: true,
                includeDocuments = prefs[Keys.SAF_INCLUDE_DOCUMENTS] ?: true,
                minFileSizeKb = (prefs[Keys.SAF_MIN_FILE_SIZE_KB] ?: 0).coerceAtLeast(0),
                maxFileSizeMb = (prefs[Keys.SAF_MAX_FILE_SIZE_MB] ?: SafScanRules.DEFAULT_MAX_FILE_SIZE_MB).coerceAtLeast(0),
                maxVideoSizeMb = (prefs[Keys.SAF_MAX_VIDEO_SIZE_MB] ?: SafScanRules.DEFAULT_MAX_VIDEO_SIZE_MB).coerceAtLeast(0),
                maxFilesPerScan = (prefs[Keys.SAF_MAX_FILES_PER_SCAN] ?: SafScanRules.DEFAULT_MAX_FILES_PER_SCAN).coerceIn(10, 1000),
                skipSentSubfolders = prefs[Keys.SAF_SKIP_SENT_SUBFOLDERS] ?: true
            )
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

    suspend fun setAlertOnDeleteOrEdit(enabled: Boolean) {
        context.vaultDataStore.edit { it[Keys.ALERT_ON_DELETE_OR_EDIT] = enabled }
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

    suspend fun dismissSetupItem(id: String) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.DISMISSED_SETUP_ITEMS] = prefs[Keys.DISMISSED_SETUP_ITEMS].orEmpty() + id
        }
    }

    suspend fun setDismissedFolderTipsBanner(dismissed: Boolean) {
        context.vaultDataStore.edit { it[Keys.DISMISSED_FOLDER_TIPS] = dismissed }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.COMPLETED_ONBOARDING] = completed
            if (completed) prefs.remove(Keys.ONBOARDING_STEP)
        }
    }

    suspend fun setOnboardingStepId(id: String?) {
        context.vaultDataStore.edit { prefs ->
            if (id == null) {
                prefs.remove(Keys.ONBOARDING_STEP)
            } else {
                prefs[Keys.ONBOARDING_STEP] = id
            }
        }
    }

    suspend fun recordLastCleanupAt(timestamp: Long) {
        context.vaultDataStore.edit { it[Keys.LAST_CLEANUP_AT] = timestamp }
    }

    suspend fun updateSafScanRules(rules: SafScanRules) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.SAF_INCLUDE_IMAGES] = rules.includeImages
            prefs[Keys.SAF_INCLUDE_VIDEOS] = rules.includeVideos
            prefs[Keys.SAF_INCLUDE_AUDIO] = rules.includeAudio
            prefs[Keys.SAF_INCLUDE_DOCUMENTS] = rules.includeDocuments
            prefs[Keys.SAF_MIN_FILE_SIZE_KB] = rules.minFileSizeKb.coerceAtLeast(0)
            prefs[Keys.SAF_MAX_FILE_SIZE_MB] = rules.maxFileSizeMb.coerceAtLeast(0)
            prefs[Keys.SAF_MAX_VIDEO_SIZE_MB] = rules.maxVideoSizeMb.coerceAtLeast(0)
            prefs[Keys.SAF_MAX_FILES_PER_SCAN] = rules.maxFilesPerScan.coerceIn(10, 1000)
            prefs[Keys.SAF_SKIP_SENT_SUBFOLDERS] = rules.skipSentSubfolders
        }
    }
}
