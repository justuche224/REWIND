package com.zynkart.rewind.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.zynkart.rewind.data.local.ConversationEntity
import com.zynkart.rewind.data.local.EchoVaultDao
import com.zynkart.rewind.data.local.EchoVaultDatabase
import com.zynkart.rewind.data.local.IgnoredConversationEntity
import com.zynkart.rewind.data.local.MediaAssetEntity
import com.zynkart.rewind.data.local.MessageWithRevisions
import com.zynkart.rewind.data.local.MonitoredAppEntity
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.data.prefs.SafScanRules
import com.zynkart.rewind.data.prefs.VaultPreferences
import com.zynkart.rewind.data.prefs.VaultSettings
import com.zynkart.rewind.data.storage.VaultBackupManager
import com.zynkart.rewind.data.storage.VaultFileManager
import com.zynkart.rewind.data.storage.VaultRestoreSummary
import com.zynkart.rewind.data.storage.VaultStorageStats
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class VaultRepository(
    private val context: Context,
    private val database: EchoVaultDatabase,
    private val dao: EchoVaultDao,
    val preferences: VaultPreferences,
    val fileManager: VaultFileManager
) {
    val backupManager: VaultBackupManager = VaultBackupManager(context, database, dao)
    companion object {
        val DEFAULT_MESSAGING_PACKAGES: Set<String> = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "org.thoughtcrime.securesms",
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.instagram.android",
            "com.facebook.orca",
            "com.discord",
            "com.snapchat.android",
            "com.viber.voip",
            "com.Slack",
            "com.microsoft.teams",
            "com.twitter.android",
            "jp.naver.line.android",
            "com.tencent.mm"
        )

        fun escapeLikeQuery(raw: String): String {
            return raw
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
        }
    }

    val conversations: Flow<List<ConversationEntity>> = dao.observeConversations()
    val ignoredConversations: Flow<List<IgnoredConversationEntity>> = dao.observeIgnoredConversations()
    val allMedia: Flow<List<MediaAssetEntity>> = dao.observeAllMedia()
    val monitoredApps: Flow<List<MonitoredAppEntity>> = dao.observeMonitoredApps()
    val watchedFolders: Flow<List<WatchedFolderEntity>> = dao.observeWatchedFolders()
    val settings: Flow<VaultSettings> = preferences.settingsFlow
    val totalMessageCount: Flow<Int> = dao.observeTotalMessageCount()
    val totalDeletedCount: Flow<Int> = dao.observeTotalDeletedCount()
    val totalEditedCount: Flow<Int> = dao.observeTotalEditedCount()

    fun observeConversation(conversationId: Long): Flow<ConversationEntity?> =
        dao.observeConversation(conversationId)

    fun observeMessagesWithRevisions(conversationId: Long): Flow<List<MessageWithRevisions>> =
        dao.observeMessagesWithRevisions(conversationId)

    fun observeMatchingConversationIds(query: String): Flow<List<Long>> =
        dao.observeMatchingConversationIds(escapeLikeQuery(query))

    suspend fun syncInstalledApps() = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val myPkg = context.packageName
        val discovered = resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == myPkg) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                val isMessaging = pkg in DEFAULT_MESSAGING_PACKAGES
                MonitoredAppEntity(
                    packageName = pkg,
                    appLabel = label,
                    isMessagingDefault = isMessaging,
                    isEnabled = isMessaging,
                    capturedCount = 0
                )
            }
            .distinctBy { it.packageName }

        if (discovered.isNotEmpty()) {
            dao.syncInstalledAppsAtomic(discovered)
        }
    }

    suspend fun setAppEnabled(packageName: String, enabled: Boolean) {
        dao.setAppEnabled(packageName, enabled)
    }

    suspend fun toggleConversationPinned(conversationId: Long, currentlyPinned: Boolean) {
        dao.setConversationPinned(conversationId, !currentlyPinned)
    }

    suspend fun setConversationsPinned(ids: List<Long>, pinned: Boolean) {
        if (ids.isEmpty()) return
        ids.chunked(500).forEach { chunk ->
            dao.setConversationsPinned(chunk, pinned)
        }
    }

    suspend fun deleteConversation(conversationId: Long) = withContext(Dispatchers.IO) {
        val safePaths = dao.deleteConversationAtomic(conversationId)
        safePaths.forEach { fileManager.deleteFileQuietly(it) }
        pruneUnusedAvatars()
    }

    suspend fun deleteConversations(conversationIds: List<Long>) = withContext(Dispatchers.IO) {
        if (conversationIds.isEmpty()) return@withContext
        val safePaths = dao.deleteConversationsAtomic(conversationIds)
        safePaths.forEach { fileManager.deleteFileQuietly(it) }
        pruneUnusedAvatars()
    }

    suspend fun ignoreConversation(conversation: ConversationEntity) = withContext(Dispatchers.IO) {
        dao.insertIgnoredConversation(
            IgnoredConversationEntity(
                conversationKey = conversation.conversationKey,
                packageName = conversation.packageName,
                appName = conversation.appName,
                title = conversation.title
            )
        )
    }

    suspend fun ignoreConversations(conversations: List<ConversationEntity>) = withContext(Dispatchers.IO) {
        for (conv in conversations) {
            dao.insertIgnoredConversation(
                IgnoredConversationEntity(
                    conversationKey = conv.conversationKey,
                    packageName = conv.packageName,
                    appName = conv.appName,
                    title = conv.title
                )
            )
        }
    }

    suspend fun unignoreConversation(conversationKey: String) = withContext(Dispatchers.IO) {
        dao.deleteIgnoredConversation(conversationKey)
    }

    suspend fun deleteMediaAsset(id: Long) = withContext(Dispatchers.IO) {
        val safePath = dao.deleteMediaAssetAtomic(id)
        if (safePath != null) {
            fileManager.deleteFileQuietly(safePath)
        }
    }

    suspend fun deleteMediaAssets(assetIds: List<Long>) = withContext(Dispatchers.IO) {
        if (assetIds.isEmpty()) return@withContext
        val safePaths = dao.deleteMediaAssetsAtomic(assetIds)
        safePaths.forEach { fileManager.deleteFileQuietly(it) }
    }

    suspend fun clearMediaCache(source: String): Int = withContext(Dispatchers.IO) {
        val result = dao.clearMediaBySourceAtomic(source)
        result.pathsToDelete.forEach { fileManager.deleteFileQuietly(it) }
        result.removedCount
    }

    suspend fun exportThread(conversationId: Long, uri: Uri, asJson: Boolean): Int =
        backupManager.exportThreadToUri(conversationId, uri, asJson)

    suspend fun exportEncryptedBackup(uri: Uri, passphrase: String): Int =
        backupManager.exportEncryptedVaultToUri(uri, passphrase)

    suspend fun importEncryptedBackup(uri: Uri, passphrase: String): VaultRestoreSummary =
        backupManager.importEncryptedVaultFromUri(uri, passphrase)

    suspend fun wipeEntireVault() = withContext(Dispatchers.IO) {
        dao.wipeVaultDataAtomic()
        fileManager.wipeAllVaultFiles()
    }

    suspend fun addWatchedFolder(treeUri: String, displayName: String) = withContext(Dispatchers.IO) {
        dao.addOrReactivateWatchedFolder(treeUri, displayName)
        syncSafPeriodicSchedule()
    }

    suspend fun setWatchedFolderEnabled(treeUri: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        dao.setWatchedFolderEnabled(treeUri, enabled)
        if (enabled) {
            dao.resetFolderScanTimestamp(treeUri)
        }
        syncSafPeriodicSchedule()
    }

    suspend fun updateSafScanRules(rules: SafScanRules) = withContext(Dispatchers.IO) {
        preferences.updateSafScanRules(rules)
        // Reset incremental watermarks so newly enabled types or raised size limits pick up existing files
        dao.resetAllFolderScanTimestamps()
    }

    suspend fun removeWatchedFolder(treeUri: String) = withContext(Dispatchers.IO) {
        dao.deleteWatchedFolder(treeUri)
        syncSafPeriodicSchedule()
    }

    suspend fun runCleanupNow(): Int = withContext(Dispatchers.IO) {
        val prefs = preferences.getSettings()
        if (prefs.retentionDays == VaultSettings.RETENTION_FOREVER || prefs.retentionDays <= 0) {
            preferences.recordLastCleanupAt(System.currentTimeMillis())
            return@withContext 0
        }
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(prefs.retentionDays.toLong())
        val result = dao.runRetentionCleanupAtomic(cutoff)
        result.pathsToDelete.forEach { fileManager.deleteFileQuietly(it) }
        pruneUnusedAvatars()
        preferences.recordLastCleanupAt(System.currentTimeMillis())
        result.removedCount
    }

    suspend fun computeStorageStats(): VaultStorageStats = fileManager.computeStorageStats()

    private suspend fun syncSafPeriodicSchedule() {
        val hasEnabled = dao.getEnabledWatchedFolders().isNotEmpty()
        com.zynkart.rewind.worker.WorkScheduler.syncPeriodicSafSchedule(context, hasEnabled)
    }

    private suspend fun pruneUnusedAvatars() {
        val referenced = (dao.getAllReferencedConversationAvatars() + dao.getAllReferencedSenderAvatars()).toSet()
        fileManager.pruneUnreferencedAvatars(referenced)
    }
}
