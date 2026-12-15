package com.zynkart.rewind.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "conversations",
    indices = [
        Index(value = ["conversationKey"], unique = true),
        Index(value = ["packageName"]),
        Index(value = ["lastTimestamp"])
    ]
)
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationKey: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val isGroup: Boolean = false,
    val avatarPath: String? = null,
    val lastMessageText: String = "",
    val lastSenderName: String? = null,
    val lastTimestamp: Long = System.currentTimeMillis(),
    val totalCount: Int = 0,
    val deletedCount: Int = 0,
    val editedCount: Int = 0,
    val hasMedia: Boolean = false,
    val isPinned: Boolean = false
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversationId"]),
        Index(value = ["fingerprint"], unique = true),
        Index(value = ["notificationKey"]),
        Index(value = ["timestamp"])
    ]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: Long,
    val fingerprint: String,
    val notificationKey: String,
    val senderName: String,
    val senderAvatarPath: String? = null,
    val currentText: String,
    val originalText: String,
    val isEdited: Boolean = false,
    val editedAt: Long? = null,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val previewImagePath: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val sourceType: String = SOURCE_STANDARD
) {
    companion object {
        const val SOURCE_MESSAGING_STYLE = "MESSAGING_STYLE"
        const val SOURCE_STANDARD = "STANDARD"
    }
}

@Entity(
    tableName = "message_revisions",
    foreignKeys = [
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["messageId"])]
)
data class MessageRevisionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val messageId: Long,
    val previousText: String,
    val newText: String,
    val changedAt: Long = System.currentTimeMillis()
)

data class MessageWithRevisions(
    @Embedded val message: MessageEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "messageId"
    )
    val revisions: List<MessageRevisionEntity>
)

@Entity(
    tableName = "media_assets",
    indices = [
        Index(value = ["originUri"], unique = true),
        Index(value = ["source"]),
        Index(value = ["capturedAt"])
    ]
)
data class MediaAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val source: String,
    val originUri: String,
    val vaultFilePath: String,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long,
    val conversationId: Long? = null,
    val appName: String? = null,
    val folderName: String? = null,
    val capturedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val SOURCE_NOTIFICATION_PREVIEW = "NOTIFICATION_PREVIEW"
        const val SOURCE_SAF_BACKUP = "SAF_BACKUP"
    }
}

@Entity(tableName = "monitored_apps")
data class MonitoredAppEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val isMessagingDefault: Boolean = false,
    val isEnabled: Boolean = false,
    val capturedCount: Int = 0
)

@Entity(tableName = "watched_folders")
data class WatchedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val lastScannedAt: Long = 0L,
    val filesBackedUpCount: Int = 0,
    val isEnabled: Boolean = true
)

@Entity(tableName = "dismissed_media")
data class DismissedMediaEntity(
    @PrimaryKey val originUri: String,
    val dismissedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ignored_conversations")
data class IgnoredConversationEntity(
    @PrimaryKey val conversationKey: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val ignoredAt: Long = System.currentTimeMillis()
)
