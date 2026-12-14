package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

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

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversationById(id: Long)

    @Query("SELECT DISTINCT conversationId FROM messages WHERE currentText LIKE '%' || :query || '%' OR originalText LIKE '%' || :query || '%' OR senderName LIKE '%' || :query || '%'")
    fun observeMatchingConversationIds(query: String): Flow<List<Long>>

    // ---- Messages & Revisions ----

    @Transaction
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    fun observeMessagesWithRevisions(conversationId: Long): Flow<List<MessageWithRevisions>>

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

    @Query("SELECT COUNT(*) FROM messages")
    fun observeTotalMessageCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE isDeleted = 1")
    fun observeTotalDeletedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE isEdited = 1")
    fun observeTotalEditedCount(): Flow<Int>

    // ---- Media Assets ----

    @Query("SELECT * FROM media_assets ORDER BY capturedAt DESC")
    fun observeAllMedia(): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets WHERE source = :source ORDER BY capturedAt DESC")
    fun observeMediaBySource(source: String): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets WHERE originUri = :originUri LIMIT 1")
    suspend fun getMediaByOriginUri(originUri: String): MediaAssetEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMediaAsset(asset: MediaAssetEntity): Long

    @Query("DELETE FROM media_assets WHERE id = :id")
    suspend fun deleteMediaAssetById(id: Long)

    @Query("SELECT * FROM media_assets WHERE id = :id LIMIT 1")
    suspend fun getMediaAssetById(id: Long): MediaAssetEntity?

    @Query("SELECT vaultFilePath FROM media_assets WHERE capturedAt < :cutoffMs")
    suspend fun getExpiredMediaPaths(cutoffMs: Long): List<String>

    @Query("DELETE FROM media_assets WHERE capturedAt < :cutoffMs")
    suspend fun deleteExpiredMediaAssets(cutoffMs: Long): Int

    @Query("SELECT vaultFilePath FROM media_assets WHERE source = :source")
    suspend fun getMediaPathsBySource(source: String): List<String>

    @Query("DELETE FROM media_assets WHERE source = :source")
    suspend fun deleteMediaBySource(source: String): Int

    // ---- Cleanup ----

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

    // ---- Watched SAF Folders ----

    @Query("SELECT * FROM watched_folders ORDER BY displayName COLLATE NOCASE ASC")
    fun observeWatchedFolders(): Flow<List<WatchedFolderEntity>>

    @Query("SELECT * FROM watched_folders WHERE isEnabled = 1")
    suspend fun getEnabledWatchedFolders(): List<WatchedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchedFolder(folder: WatchedFolderEntity)

    @Query("UPDATE watched_folders SET isEnabled = :enabled WHERE treeUri = :treeUri")
    suspend fun setWatchedFolderEnabled(treeUri: String, enabled: Boolean)

    @Query("UPDATE watched_folders SET lastScannedAt = :timestamp, filesBackedUpCount = filesBackedUpCount + :addedCount WHERE treeUri = :treeUri")
    suspend fun recordFolderScan(treeUri: String, timestamp: Long, addedCount: Int)

    @Query("DELETE FROM watched_folders WHERE treeUri = :treeUri")
    suspend fun deleteWatchedFolder(treeUri: String)
}
