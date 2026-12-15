package com.zynkart.rewind.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class AtomicClearResult(
    val removedCount: Int,
    val pathsToDelete: List<String>
)

@Dao
interface EchoVaultDao {

    // ---- Conversations ----

    @Query(
        """
        SELECT * FROM conversations
        ORDER BY isPinned DESC, lastTimestamp DESC
        """
    )
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations")
    suspend fun getAllConversationsOnce(): List<ConversationEntity>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    fun observeConversation(id: Long): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE conversationKey = :key LIMIT 1")
    suspend fun getConversationByKey(key: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: Long): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Update
    suspend fun updateConversation(conversation: ConversationEntity)

    @Query("UPDATE conversations SET isPinned = :pinned WHERE id = :id")
    suspend fun setConversationPinned(id: Long, pinned: Boolean)

    @Query("UPDATE conversations SET hasMedia = :hasMedia WHERE id = :id")
    suspend fun updateConversationHasMedia(id: Long, hasMedia: Boolean)

    @Query("UPDATE conversations SET hasMedia = 0")
    suspend fun clearAllConversationsHasMedia()

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversationById(id: Long)

    @Query(
        """
        SELECT DISTINCT conversationId FROM messages
        WHERE currentText LIKE '%' || :query || '%' ESCAPE '\'
           OR originalText LIKE '%' || :query || '%' ESCAPE '\'
           OR senderName LIKE '%' || :query || '%' ESCAPE '\'
        """
    )
    fun observeMatchingConversationIds(query: String): Flow<List<Long>>

    // ---- Messages & Revisions ----

    @Transaction
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    fun observeMessagesWithRevisions(conversationId: Long): Flow<List<MessageWithRevisions>>

    @Transaction
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessagesWithRevisionsOnce(conversationId: Long): List<MessageWithRevisions>

    @Query("SELECT * FROM messages ORDER BY timestamp ASC, id ASC")
    suspend fun getAllMessagesOnce(): List<MessageEntity>

    @Query("SELECT * FROM message_revisions ORDER BY changedAt ASC, id ASC")
    suspend fun getAllRevisionsOnce(): List<MessageRevisionEntity>

    @Query("SELECT * FROM messages WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun getMessageByFingerprint(fingerprint: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentMessagesInConversation(conversationId: Long, limit: Int = 12): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE notificationKey = :notificationKey ORDER BY timestamp DESC, id DESC LIMIT 5")
    suspend fun getRecentMessagesByNotificationKey(notificationKey: String): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessage(message: MessageEntity): Long

    @Update
    suspend fun updateMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevision(revision: MessageRevisionEntity): Long

    @Query("SELECT COUNT(*) FROM messages WHERE conversationId = :conversationId")
    suspend fun countMessagesInConversation(conversationId: Long): Int

    @Query("SELECT COUNT(*) FROM messages WHERE conversationId = :conversationId AND isDeleted = 1")
    suspend fun countDeletedInConversation(conversationId: Long): Int

    @Query("SELECT COUNT(*) FROM messages WHERE conversationId = :conversationId AND isEdited = 1")
    suspend fun countEditedInConversation(conversationId: Long): Int

    @Query("SELECT COUNT(*) FROM messages WHERE conversationId = :conversationId AND previewImagePath IS NOT NULL")
    suspend fun countMediaInConversation(conversationId: Long): Int

    @Query("SELECT DISTINCT conversationId FROM messages WHERE previewImagePath = :path")
    suspend fun getConversationIdsWithPreviewPath(path: String): List<Long>

    @Query("UPDATE messages SET previewImagePath = NULL WHERE previewImagePath = :path")
    suspend fun clearPreviewPathByFilePath(path: String)

    @Query("UPDATE messages SET previewImagePath = NULL WHERE previewImagePath IS NOT NULL")
    suspend fun clearAllPreviewPaths()

    @Query("SELECT COUNT(*) FROM messages WHERE previewImagePath = :path")
    suspend fun countMessageReferencesToPath(path: String): Int

    @Query("SELECT COUNT(*) FROM messages")
    fun observeTotalMessageCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE isDeleted = 1")
    fun observeTotalDeletedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE isEdited = 1")
    fun observeTotalEditedCount(): Flow<Int>

    // ---- Media Assets & Dismissed SAF Tombstones ----

    @Query("SELECT * FROM media_assets ORDER BY capturedAt DESC")
    fun observeAllMedia(): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets WHERE source = :source ORDER BY capturedAt DESC")
    fun observeMediaBySource(source: String): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets WHERE source = :source")
    suspend fun getMediaAssetsBySource(source: String): List<MediaAssetEntity>

    @Query("SELECT * FROM media_assets WHERE originUri = :originUri LIMIT 1")
    suspend fun getMediaByOriginUri(originUri: String): MediaAssetEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMediaAsset(asset: MediaAssetEntity): Long

    @Query("DELETE FROM media_assets WHERE id = :id")
    suspend fun deleteMediaAssetById(id: Long)

    @Query("SELECT * FROM media_assets WHERE id = :id LIMIT 1")
    suspend fun getMediaAssetById(id: Long): MediaAssetEntity?

    @Query("SELECT vaultFilePath FROM media_assets WHERE conversationId = :conversationId")
    suspend fun getMediaPathsForConversation(conversationId: Long): List<String>

    @Query("DELETE FROM media_assets WHERE conversationId = :conversationId")
    suspend fun deleteMediaAssetsForConversation(conversationId: Long): Int

    @Query("DELETE FROM media_assets WHERE conversationId IS NOT NULL AND conversationId NOT IN (SELECT id FROM conversations)")
    suspend fun deleteOrphanedConversationMediaAssets(): Int

    @Query("SELECT COUNT(*) FROM media_assets WHERE vaultFilePath = :path")
    suspend fun countMediaAssetReferencesToPath(path: String): Int

    @Query("SELECT vaultFilePath FROM media_assets WHERE capturedAt < :cutoffMs")
    suspend fun getExpiredMediaPaths(cutoffMs: Long): List<String>

    @Query("DELETE FROM media_assets WHERE capturedAt < :cutoffMs")
    suspend fun deleteExpiredMediaAssets(cutoffMs: Long): Int

    @Query("SELECT vaultFilePath FROM media_assets WHERE source = :source")
    suspend fun getMediaPathsBySource(source: String): List<String>

    @Query("DELETE FROM media_assets WHERE source = :source")
    suspend fun deleteMediaBySource(source: String): Int

    @Query("SELECT originUri FROM media_assets")
    suspend fun getAllMediaOriginUris(): List<String>

    @Query("SELECT originUri FROM dismissed_media")
    suspend fun getAllDismissedOriginUris(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM dismissed_media WHERE originUri = :originUri)")
    suspend fun isMediaDismissed(originUri: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDismissedMedia(items: List<DismissedMediaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDismissedMediaItem(item: DismissedMediaEntity)

    // ---- Cleanup & Atomic Cross-Table Operations ----

    @Query("SELECT previewImagePath FROM messages WHERE timestamp < :cutoffMs AND previewImagePath IS NOT NULL")
    suspend fun getExpiredPreviewPaths(cutoffMs: Long): List<String>

    @Query("DELETE FROM messages WHERE timestamp < :cutoffMs")
    suspend fun deleteExpiredMessages(cutoffMs: Long): Int

    @Query("DELETE FROM conversations WHERE id NOT IN (SELECT DISTINCT conversationId FROM messages)")
    suspend fun deleteEmptyConversations(): Int

    @Query("SELECT previewImagePath FROM messages WHERE conversationId = :conversationId AND previewImagePath IS NOT NULL")
    suspend fun getPreviewPathsForConversation(conversationId: Long): List<String>

    @Query("SELECT avatarPath FROM conversations WHERE avatarPath IS NOT NULL")
    suspend fun getAllReferencedConversationAvatars(): List<String>

    @Query("SELECT senderAvatarPath FROM messages WHERE senderAvatarPath IS NOT NULL")
    suspend fun getAllReferencedSenderAvatars(): List<String>

    @Transaction
    suspend fun deleteConversationAtomic(conversationId: Long): List<String> {
        val previewPaths = getPreviewPathsForConversation(conversationId)
        val mediaPaths = getMediaPathsForConversation(conversationId)
        deleteMediaAssetsForConversation(conversationId)
        deleteConversationById(conversationId)
        return (previewPaths + mediaPaths).distinct().filter { isPathUnreferenced(it) }
    }

    @Transaction
    suspend fun deleteConversationsAtomic(conversationIds: List<Long>): List<String> {
        val candidatePaths = mutableSetOf<String>()
        for (conversationId in conversationIds) {
            candidatePaths += getPreviewPathsForConversation(conversationId)
            candidatePaths += getMediaPathsForConversation(conversationId)
            deleteMediaAssetsForConversation(conversationId)
            deleteConversationById(conversationId)
        }
        return candidatePaths.filter { isPathUnreferenced(it) }
    }

    @Query("UPDATE conversations SET isPinned = :pinned WHERE id IN (:ids)")
    suspend fun setConversationsPinned(ids: List<Long>, pinned: Boolean)

    @Transaction
    suspend fun deleteMediaAssetsAtomic(assetIds: List<Long>): List<String> {
        val paths = mutableListOf<String>()
        for (id in assetIds) {
            deleteMediaAssetAtomic(id)?.let { paths.add(it) }
        }
        return paths.distinct()
    }

    @Transaction
    suspend fun deleteMediaAssetAtomic(assetId: Long): String? {
        val asset = getMediaAssetById(assetId) ?: return null
        deleteMediaAssetById(assetId)

        if (asset.source == MediaAssetEntity.SOURCE_SAF_BACKUP) {
            insertDismissedMediaItem(DismissedMediaEntity(originUri = asset.originUri))
        } else if (asset.source == MediaAssetEntity.SOURCE_NOTIFICATION_PREVIEW) {
            val affectedConvIds = getConversationIdsWithPreviewPath(asset.vaultFilePath).toMutableSet()
            asset.conversationId?.let { affectedConvIds.add(it) }
            clearPreviewPathByFilePath(asset.vaultFilePath)
            affectedConvIds.forEach { convId ->
                val remainingMedia = countMediaInConversation(convId)
                updateConversationHasMedia(convId, remainingMedia > 0)
            }
        }

        return if (isPathUnreferenced(asset.vaultFilePath)) asset.vaultFilePath else null
    }

    @Transaction
    suspend fun clearMediaBySourceAtomic(source: String): AtomicClearResult {
        val assets = getMediaAssetsBySource(source)
        if (source == MediaAssetEntity.SOURCE_SAF_BACKUP && assets.isNotEmpty()) {
            insertDismissedMedia(assets.map { DismissedMediaEntity(originUri = it.originUri) })
        }

        val deletedRows = deleteMediaBySource(source)

        if (source == MediaAssetEntity.SOURCE_NOTIFICATION_PREVIEW) {
            clearAllPreviewPaths()
            clearAllConversationsHasMedia()
        }

        val safeToDeletePaths = assets
            .map { it.vaultFilePath }
            .distinct()
            .filter { isPathUnreferenced(it) }

        return AtomicClearResult(removedCount = deletedRows, pathsToDelete = safeToDeletePaths)
    }

    @Transaction
    suspend fun runRetentionCleanupAtomic(cutoffMs: Long): AtomicClearResult {
        val expiredPreviews = getExpiredPreviewPaths(cutoffMs)
        val expiredMedia = getExpiredMediaPaths(cutoffMs)
        val deletedMsgs = deleteExpiredMessages(cutoffMs)
        val deletedMedia = deleteExpiredMediaAssets(cutoffMs)
        deleteEmptyConversations()
        deleteOrphanedConversationMediaAssets()

        // Recalculate summary counters & latest message snippet for all surviving conversations
        val survivingConversations = getAllConversationsOnce()
        for (conv in survivingConversations) {
            val latest = getRecentMessagesInConversation(conv.id, limit = 1).firstOrNull()
            val total = countMessagesInConversation(conv.id)
            val deleted = countDeletedInConversation(conv.id)
            val edited = countEditedInConversation(conv.id)
            val media = countMediaInConversation(conv.id)
            updateConversation(
                conv.copy(
                    lastMessageText = latest?.currentText ?: conv.lastMessageText,
                    lastSenderName = latest?.senderName ?: conv.lastSenderName,
                    lastTimestamp = latest?.timestamp ?: conv.lastTimestamp,
                    totalCount = total,
                    deletedCount = deleted,
                    editedCount = edited,
                    hasMedia = media > 0
                )
            )
        }

        val safeToDeletePaths = (expiredPreviews + expiredMedia)
            .distinct()
            .filter { isPathUnreferenced(it) }

        return AtomicClearResult(
            removedCount = deletedMsgs + deletedMedia,
            pathsToDelete = safeToDeletePaths
        )
    }

    suspend fun isPathUnreferenced(path: String): Boolean {
        return countMessageReferencesToPath(path) == 0 && countMediaAssetReferencesToPath(path) == 0
    }

    // ---- Monitored Apps ----

    @Query("SELECT * FROM monitored_apps ORDER BY isEnabled DESC, isMessagingDefault DESC, appLabel COLLATE NOCASE ASC")
    fun observeMonitoredApps(): Flow<List<MonitoredAppEntity>>

    @Query("SELECT * FROM monitored_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getMonitoredApp(packageName: String): MonitoredAppEntity?

    @Query("SELECT packageName FROM monitored_apps WHERE isEnabled = 1")
    suspend fun getEnabledPackageNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMonitoredApps(apps: List<MonitoredAppEntity>)

    @Query("UPDATE monitored_apps SET isEnabled = :enabled WHERE packageName = :packageName")
    suspend fun setAppEnabled(packageName: String, enabled: Boolean)

    @Query("UPDATE monitored_apps SET appLabel = :label WHERE packageName = :packageName")
    suspend fun updateAppLabel(packageName: String, label: String)

    @Query("UPDATE monitored_apps SET capturedCount = capturedCount + 1 WHERE packageName = :packageName")
    suspend fun incrementAppCapturedCount(packageName: String)

    @Query("DELETE FROM monitored_apps WHERE packageName = :packageName AND capturedCount = 0")
    suspend fun deleteMonitoredAppWithoutHistory(packageName: String)

    @Transaction
    suspend fun syncInstalledAppsAtomic(discovered: List<MonitoredAppEntity>) {
        if (discovered.isEmpty()) return
        val existingByPkg = getAllMonitoredAppsOnce().associateBy { it.packageName }
        val discoveredPkgs = HashSet<String>(discovered.size)
        val toInsert = mutableListOf<MonitoredAppEntity>()

        for (app in discovered) {
            discoveredPkgs.add(app.packageName)
            val existing = existingByPkg[app.packageName]
            if (existing == null) {
                toInsert.add(app)
            } else if (existing.appLabel != app.appLabel) {
                updateAppLabel(app.packageName, app.appLabel)
            }
        }
        if (toInsert.isNotEmpty()) {
            insertMonitoredApps(toInsert)
        }
        for (existing in existingByPkg.values) {
            if (existing.capturedCount == 0 && existing.packageName !in discoveredPkgs) {
                deleteMonitoredAppWithoutHistory(existing.packageName)
            }
        }
    }

    // ---- Watched SAF Folders ----

    @Query("SELECT * FROM watched_folders ORDER BY displayName COLLATE NOCASE ASC")
    fun observeWatchedFolders(): Flow<List<WatchedFolderEntity>>

    @Query("SELECT * FROM watched_folders WHERE isEnabled = 1")
    suspend fun getEnabledWatchedFolders(): List<WatchedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWatchedFolderIfAbsent(folder: WatchedFolderEntity): Long

    @Query("UPDATE watched_folders SET displayName = :displayName, isEnabled = 1 WHERE treeUri = :treeUri")
    suspend fun reactivateWatchedFolder(treeUri: String, displayName: String)

    @Transaction
    suspend fun addOrReactivateWatchedFolder(treeUri: String, displayName: String) {
        val inserted = insertWatchedFolderIfAbsent(
            WatchedFolderEntity(
                treeUri = treeUri,
                displayName = displayName,
                lastScannedAt = 0L,
                filesBackedUpCount = 0,
                isEnabled = true
            )
        )
        if (inserted == -1L) {
            reactivateWatchedFolder(treeUri, displayName)
        }
    }

    @Query("UPDATE watched_folders SET isEnabled = :enabled WHERE treeUri = :treeUri")
    suspend fun setWatchedFolderEnabled(treeUri: String, enabled: Boolean)

    @Query("UPDATE watched_folders SET lastScannedAt = 0")
    suspend fun resetAllFolderScanTimestamps()

    @Query("UPDATE watched_folders SET lastScannedAt = 0 WHERE treeUri = :treeUri")
    suspend fun resetFolderScanTimestamp(treeUri: String)

    @Query("UPDATE watched_folders SET lastScannedAt = :timestamp, filesBackedUpCount = filesBackedUpCount + :addedCount WHERE treeUri = :treeUri")
    suspend fun recordFolderScan(treeUri: String, timestamp: Long, addedCount: Int)

    @Query("DELETE FROM watched_folders WHERE treeUri = :treeUri")
    suspend fun deleteWatchedFolder(treeUri: String)

    // ---- Ignored / Muted Conversations ----

    @Query("SELECT * FROM ignored_conversations ORDER BY ignoredAt DESC")
    fun observeIgnoredConversations(): Flow<List<IgnoredConversationEntity>>

    @Query("SELECT * FROM ignored_conversations ORDER BY ignoredAt DESC")
    suspend fun getAllIgnoredConversationsOnce(): List<IgnoredConversationEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM ignored_conversations WHERE conversationKey = :conversationKey)")
    suspend fun isConversationIgnored(conversationKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIgnoredConversation(item: IgnoredConversationEntity)

    @Query("DELETE FROM ignored_conversations WHERE conversationKey = :conversationKey")
    suspend fun deleteIgnoredConversation(conversationKey: String)

    // ---- Vault Backup, Restore & Full Wipe ----

    @Query("SELECT * FROM monitored_apps")
    suspend fun getAllMonitoredAppsOnce(): List<MonitoredAppEntity>

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()

    @Query("DELETE FROM media_assets")
    suspend fun deleteAllMediaAssets()

    @Query("DELETE FROM dismissed_media")
    suspend fun deleteAllDismissedMedia()

    @Query("DELETE FROM ignored_conversations")
    suspend fun deleteAllIgnoredConversations()

    @Query("UPDATE monitored_apps SET capturedCount = 0")
    suspend fun resetAllAppCapturedCounts()

    @Transaction
    suspend fun wipeVaultDataAtomic() {
        deleteAllMediaAssets()
        deleteAllConversations()
        deleteAllDismissedMedia()
        deleteAllIgnoredConversations()
        resetAllAppCapturedCounts()
    }

    @Transaction
    suspend fun recalculateConversationSummaryAtomic(conversationId: Long) {
        val conv = getConversationById(conversationId) ?: return
        val latest = getRecentMessagesInConversation(conversationId, limit = 1).firstOrNull()
        val total = countMessagesInConversation(conversationId)
        val deleted = countDeletedInConversation(conversationId)
        val edited = countEditedInConversation(conversationId)
        val media = countMediaInConversation(conversationId)
        updateConversation(
            conv.copy(
                lastMessageText = latest?.currentText ?: conv.lastMessageText,
                lastSenderName = latest?.senderName ?: conv.lastSenderName,
                lastTimestamp = latest?.timestamp ?: conv.lastTimestamp,
                totalCount = total,
                deletedCount = deleted,
                editedCount = edited,
                hasMedia = media > 0
            )
        )
    }
}
