package com.example.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.example.data.local.ConversationEntity
import com.example.data.local.EchoVaultDao
import com.example.data.local.MediaAssetEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRevisionEntity
import com.example.data.storage.VaultFileManager
import java.security.MessageDigest

data class ParsedMessageItem(
    val senderName: String,
    val text: String,
    val timestamp: Long,
    val senderAvatar: Bitmap?,
    val previewImage: Bitmap?,
    val previewUriString: String?,
    val previewMimeType: String?,
    val sourceType: String
)

data class ParsedNotificationPayload(
    val packageName: String,
    val appName: String,
    val notificationKey: String,
    val conversationKey: String,
    val conversationTitle: String,
    val isGroup: Boolean,
    val conversationAvatar: Bitmap?,
    val messages: List<ParsedMessageItem>,
    val indicatesMediaAttachment: Boolean
)

class NotificationIngestionEngine(
    private val context: Context,
    private val dao: EchoVaultDao,
    private val fileManager: VaultFileManager
) {
    companion object {
        private val DELETION_PATTERNS = listOf(
            "this message was deleted",
            "you deleted this message",
            "message deleted",
            "unsent a message",
            "deleted a message",
            "this message was removed",
            "removed a message",
            "message was deleted"
        )

        private val NOISE_PREFIXES = listOf(
            "checking for new messages",
            "whatsapp web is currently active",
            "backup in progress",
            "restoring media",
            "downloading",
            "uploading",
            "sending message",
            "ongoing call",
            "incoming voice call",
            "incoming video call"
        )

        private val MEDIA_HINT_KEYWORDS = listOf(
            "photo", "image", "video", "voice message", "audio", "gif", "sticker", "document", "📷", "🎥", "🎤", "📄"
        )

        fun isDeletionNotice(rawText: String): Boolean {
            val normalized = rawText.trim().lowercase()
                .replace(Regex("^[^a-z0-9]+"), "")
                .trim()
            return DELETION_PATTERNS.any { normalized.contains(it) }
        }

        fun isNoiseText(rawText: String): Boolean {
            val normalized = rawText.trim().lowercase()
            if (normalized.isBlank()) return true
            if (NOISE_PREFIXES.any { normalized.startsWith(it) }) return true
            // Summary lines like "5 new messages" or "12 messages from 3 chats"
            if (Regex("^\\d+\\s+(new\\s+)?messages?(\\s+from\\s+\\d+\\s+chats?)?$").matches(normalized)) {
                return true
            }
            return false
        }

        fun buildFingerprint(
            packageName: String,
            conversationKey: String,
            senderName: String,
            text: String,
            timestamp: Long,
            isMessagingStyle: Boolean
        ): String {
            // MessagingStyle carries exact message timestamps; standard notifications bucket to 15s
            val timePart = if (isMessagingStyle) (timestamp / 1000L) else (timestamp / 15_000L)
            val canonical = listOf(
                packageName.lowercase(),
                conversationKey.lowercase(),
                senderName.trim().lowercase(),
                text.trim().lowercase(),
                timePart.toString()
            ).joinToString("|")
            val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray())
            return digest.take(16).joinToString("") { "%02x".format(it) }
        }
    }

    fun parseNotification(sbn: StatusBarNotification, appLabel: String): ParsedNotificationPayload? {
        val notification = sbn.notification ?: return null
        val flags = notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return null
        if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return null
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null

        val extras = notification.extras ?: return null
        val largeIconBitmap = extractLargeIconBitmap(notification)
        val extraPictureBitmap = extractExtraPictureBitmap(notification)

        val messagingStyle = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        if (messagingStyle != null && messagingStyle.messages.isNotEmpty()) {
            val isGroup = messagingStyle.isGroupConversation
            val rawConvTitle = messagingStyle.conversationTitle?.toString()?.trim()
            val lastSender = messagingStyle.messages.lastOrNull()?.person?.name?.toString()?.trim()
            val convTitle = when {
                !rawConvTitle.isNullOrBlank() -> rawConvTitle
                !lastSender.isNullOrBlank() -> lastSender
                else -> extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            }.ifBlank { appLabel }

            val shortcutId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notification.shortcutId?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            val convKey = "${sbn.packageName}::${shortcutId ?: convTitle.lowercase()}"

            var indicatesMedia = extraPictureBitmap != null
            val parsedItems = messagingStyle.messages.mapNotNull { msg ->
                val text = msg.text?.toString()?.trim().orEmpty()
                val sender = msg.person?.name?.toString()?.trim()
                    ?.takeIf { it.isNotBlank() } ?: convTitle
                val dataUri = msg.dataUri
                val mime = msg.dataMimeType
                val uriBitmap = if (dataUri != null && (mime?.startsWith("image/") == true)) {
                    decodeUriBitmapSafely(dataUri)
                } else {
                    null
                }
                if (dataUri != null || hasMediaHint(text)) {
                    indicatesMedia = true
                }
                if (text.isBlank() && uriBitmap == null) return@mapNotNull null
                if (uriBitmap == null && isNoiseText(text)) return@mapNotNull null

                val personAvatar = msg.person?.icon?.let { iconCompat ->
                    runCatching {
                        drawableToBitmap(iconCompat.loadDrawable(context))
                    }.getOrNull()
                }
                val itemTimestamp = if (msg.timestamp > 0L) msg.timestamp else sbn.postTime
                ParsedMessageItem(
                    senderName = sender,
                    text = text.ifBlank { "[Image]" },
                    timestamp = itemTimestamp,
                    senderAvatar = personAvatar ?: largeIconBitmap,
                    previewImage = uriBitmap,
                    previewUriString = dataUri?.toString(),
                    previewMimeType = mime,
                    sourceType = MessageEntity.SOURCE_MESSAGING_STYLE
                )
            }

            if (parsedItems.isEmpty()) return null

            // Attach EXTRA_PICTURE to the latest message if no URI bitmap was found
            val finalItems = if (extraPictureBitmap != null && parsedItems.none { it.previewImage != null }) {
                parsedItems.dropLast(1) + parsedItems.last().copy(
                    previewImage = extraPictureBitmap,
                    previewMimeType = "image/webp"
                )
            } else {
                parsedItems
            }

            return ParsedNotificationPayload(
                packageName = sbn.packageName,
                appName = appLabel,
                notificationKey = sbn.key,
                conversationKey = convKey,
                conversationTitle = convTitle,
                isGroup = isGroup,
                conversationAvatar = largeIconBitmap ?: finalItems.lastOrNull()?.senderAvatar,
                messages = finalItems,
                indicatesMediaAttachment = indicatesMedia
            )
        }

        // Standard / BigText fallback extraction
        val rawTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?: ""
        val rawBody = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?: ""

        if (rawBody.isBlank() && extraPictureBitmap == null) return null
        if (extraPictureBitmap == null && isNoiseText(rawBody)) return null

        val isGroupExtra = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
        // Parse "Group Name: Sender" pattern commonly used when MessagingStyle isn't populated
        val (convTitle, senderName, inferredGroup) = parseTitleAndSender(rawTitle, appLabel, isGroupExtra)
        val convKey = "${sbn.packageName}::${convTitle.lowercase()}"

        val item = ParsedMessageItem(
            senderName = senderName,
            text = rawBody.ifBlank { "[Image]" },
            timestamp = sbn.postTime,
            senderAvatar = largeIconBitmap,
            previewImage = extraPictureBitmap,
            previewUriString = null,
            previewMimeType = if (extraPictureBitmap != null) "image/webp" else null,
            sourceType = MessageEntity.SOURCE_STANDARD
        )

        return ParsedNotificationPayload(
            packageName = sbn.packageName,
            appName = appLabel,
            notificationKey = sbn.key,
            conversationKey = convKey,
            conversationTitle = convTitle,
            isGroup = inferredGroup,
            conversationAvatar = largeIconBitmap,
            messages = listOf(item),
            indicatesMediaAttachment = extraPictureBitmap != null || hasMediaHint(rawBody)
        )
    }

    suspend fun ingest(payload: ParsedNotificationPayload): Boolean {
        val convAvatarPath = payload.conversationAvatar?.let { fileManager.saveAvatarBitmap(it) }

        var conversation = dao.getConversationByKey(payload.conversationKey)
        val conversationId = if (conversation == null) {
            val created = ConversationEntity(
                conversationKey = payload.conversationKey,
                packageName = payload.packageName,
                appName = payload.appName,
                title = payload.conversationTitle,
                isGroup = payload.isGroup,
                avatarPath = convAvatarPath,
                lastMessageText = payload.messages.last().text,
                lastSenderName = payload.messages.last().senderName,
                lastTimestamp = payload.messages.last().timestamp,
                totalCount = 0,
                deletedCount = 0,
                editedCount = 0,
                hasMedia = false
            )
            val newId = dao.insertConversation(created)
            if (newId == -1L) {
                dao.getConversationByKey(payload.conversationKey)?.id ?: return false
            } else {
                newId
            }
        } else {
            conversation.id
        }

        val recentInConv = dao.getRecentMessagesInConversation(conversationId, limit = 15)
        val recentByKey = dao.getRecentMessagesByNotificationKey(payload.notificationKey)
        var anyChanged = false

        for (item in payload.messages) {
            val senderAvatarPath = item.senderAvatar?.let { fileManager.saveAvatarBitmap(it) } ?: convAvatarPath

            // 1. Check if this incoming item is a deletion placeholder ("This message was deleted")
            if (isDeletionNotice(item.text)) {
                val target = recentInConv.firstOrNull { !it.isDeleted && it.senderName.equals(item.senderName, ignoreCase = true) }
                    ?: recentByKey.firstOrNull { !it.isDeleted }
                    ?: recentInConv.firstOrNull { !it.isDeleted }
                if (target != null) {
                    dao.updateMessage(
                        target.copy(
                            isDeleted = true,
                            deletedAt = item.timestamp
                        )
                    )
                    anyChanged = true
                }
                continue
            }

            val isMessaging = item.sourceType == MessageEntity.SOURCE_MESSAGING_STYLE
            val fingerprint = buildFingerprint(
                packageName = payload.packageName,
                conversationKey = payload.conversationKey,
                senderName = item.senderName,
                text = item.text,
                timestamp = item.timestamp,
                isMessagingStyle = isMessaging
            )

            // 2. Exact deduplication by fingerprint
            val existingByFp = dao.getMessageByFingerprint(fingerprint)
            if (existingByFp != null) {
                // If we now have a preview image or avatar that wasn't captured earlier, enrich it
                if (existingByFp.previewImagePath == null && item.previewImage != null) {
                    val savedPreview = fileManager.savePreviewBitmap(item.previewImage)
                    if (savedPreview != null) {
                        dao.updateMessage(existingByFp.copy(previewImagePath = savedPreview.first))
                        insertPreviewMediaAsset(
                            path = savedPreview.first,
                            sizeBytes = savedPreview.second,
                            originKey = "preview::${fingerprint}",
                            conversationId = conversationId,
                            appName = payload.appName,
                            capturedAt = item.timestamp
                        )
                        anyChanged = true
                    }
                }
                continue
            }

            // 3. Soft deduplication for stacked group repeats (same sender + exact same text within 2 minutes)
            val recentDuplicate = recentInConv.firstOrNull {
                it.senderName.equals(item.senderName, ignoreCase = true) &&
                    it.currentText.trim().equals(item.text.trim(), ignoreCase = true) &&
                    kotlin.math.abs(it.timestamp - item.timestamp) <= 120_000L
            }
            if (recentDuplicate != null) {
                continue
            }

            // 4. Edit detection:
            // Case A: MessagingStyle message sharing exact timestamp (within 1s) & senderName with different text
            val editedTarget = if (isMessaging) {
                recentInConv.firstOrNull {
                    it.senderName.equals(item.senderName, ignoreCase = true) &&
                        kotlin.math.abs(it.timestamp - item.timestamp) <= 1000L &&
                        !it.currentText.trim().equals(item.text.trim(), ignoreCase = false)
                }
            } else {
                // Case B: Standard single-message notification updated with same notificationKey & sender within 15 min
                recentByKey.firstOrNull {
                    it.conversationId == conversationId &&
                        it.sourceType == MessageEntity.SOURCE_STANDARD &&
                        it.senderName.equals(item.senderName, ignoreCase = true) &&
                        !it.currentText.trim().equals(item.text.trim(), ignoreCase = false) &&
                        (item.timestamp - it.timestamp) in 1_000L..900_000L &&
                        item.text.length > 2 &&
                        // Avoid misclassifying concatenated inbox summaries as edits
                        !item.text.contains("\n${it.currentText}")
                }
            }

            if (editedTarget != null) {
                dao.insertRevision(
                    MessageRevisionEntity(
                        messageId = editedTarget.id,
                        previousText = editedTarget.currentText,
                        newText = item.text,
                        changedAt = System.currentTimeMillis()
                    )
                )
                dao.updateMessage(
                    editedTarget.copy(
                        currentText = item.text,
                        isEdited = true,
                        editedAt = System.currentTimeMillis()
                    )
                )
                anyChanged = true
                continue
            }

            // 5. Save optional preview image bitmap
            val savedPreview = item.previewImage?.let { fileManager.savePreviewBitmap(it) }

            val newMessage = MessageEntity(
                conversationId = conversationId,
                fingerprint = fingerprint,
                notificationKey = payload.notificationKey,
                senderName = item.senderName,
                senderAvatarPath = senderAvatarPath,
                currentText = item.text,
                originalText = item.text,
                isEdited = false,
                editedAt = null,
                isDeleted = false,
                deletedAt = null,
                previewImagePath = savedPreview?.first,
                timestamp = item.timestamp,
                sourceType = item.sourceType
            )
            val insertedId = dao.insertMessage(newMessage)
            if (insertedId != -1L) {
                anyChanged = true
                dao.incrementAppCapturedCount(payload.packageName)
                if (savedPreview != null) {
                    insertPreviewMediaAsset(
                        path = savedPreview.first,
                        sizeBytes = savedPreview.second,
                        originKey = item.previewUriString ?: "preview::$fingerprint",
                        conversationId = conversationId,
                        appName = payload.appName,
                        capturedAt = item.timestamp
                    )
                }
            }
        }

        if (anyChanged) {
            refreshConversationSummary(
                conversationId = conversationId,
                fallbackTitle = payload.conversationTitle,
                isGroup = payload.isGroup,
                avatarPath = convAvatarPath
            )
        }
        return anyChanged
    }

    private suspend fun insertPreviewMediaAsset(
        path: String,
        sizeBytes: Long,
        originKey: String,
        conversationId: Long,
        appName: String,
        capturedAt: Long
    ) {
        val fileName = path.substringAfterLast('/')
        dao.insertMediaAsset(
            MediaAssetEntity(
                source = MediaAssetEntity.SOURCE_NOTIFICATION_PREVIEW,
                originUri = originKey,
                vaultFilePath = path,
                mimeType = "image/webp",
                fileName = fileName,
                sizeBytes = sizeBytes,
                conversationId = conversationId,
                appName = appName,
                folderName = null,
                capturedAt = capturedAt
            )
        )
    }

    private suspend fun refreshConversationSummary(
        conversationId: Long,
        fallbackTitle: String,
        isGroup: Boolean,
        avatarPath: String?
    ) {
        val conv = dao.getConversationById(conversationId) ?: return
        val latest = dao.getRecentMessagesInConversation(conversationId, limit = 1).firstOrNull()
        val total = dao.countMessagesInConversation(conversationId)
        val deleted = dao.countDeletedInConversation(conversationId)
        val edited = dao.countEditedInConversation(conversationId)
        val media = dao.countMediaInConversation(conversationId)

        dao.updateConversation(
            conv.copy(
                title = conv.title.ifBlank { fallbackTitle },
                isGroup = conv.isGroup || isGroup,
                avatarPath = avatarPath ?: conv.avatarPath,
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

    private fun parseTitleAndSender(
        rawTitle: String,
        appLabel: String,
        isGroupExtra: Boolean
    ): Triple<String, String, Boolean> {
        if (rawTitle.isBlank()) return Triple(appLabel, appLabel, isGroupExtra)
        val colonIdx = rawTitle.indexOf(':')
        if (colonIdx in 1 until (rawTitle.length - 1)) {
            val left = rawTitle.substring(0, colonIdx).trim()
            val right = rawTitle.substring(colonIdx + 1).trim()
            if (left.isNotBlank() && right.isNotBlank()) {
                return Triple(left, right, true)
            }
        }
        return Triple(rawTitle, rawTitle, isGroupExtra)
    }

    private fun hasMediaHint(text: String): Boolean {
        val lower = text.lowercase()
        return MEDIA_HINT_KEYWORDS.any { lower.contains(it) }
    }

    private fun extractLargeIconBitmap(notification: Notification): Bitmap? {
        return runCatching {
            val icon: Icon? = notification.getLargeIcon()
            if (icon != null) {
                drawableToBitmap(icon.loadDrawable(context))
            } else {
                @Suppress("DEPRECATION")
                notification.extras?.getParcelable(Notification.EXTRA_LARGE_ICON)
            }
        }.getOrNull()
    }

    private fun extractExtraPictureBitmap(notification: Notification): Bitmap? {
        val extras = notification.extras ?: return null
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val pictureIcon = extras.getParcelable(Notification.EXTRA_PICTURE_ICON, Icon::class.java)
                if (pictureIcon != null) {
                    return@runCatching drawableToBitmap(pictureIcon.loadDrawable(context))
                }
            }
            @Suppress("DEPRECATION")
            extras.getParcelable<Bitmap>(Notification.EXTRA_PICTURE)
        }.getOrNull()
    }

    private fun decodeUriBitmapSafely(uri: Uri): Bitmap? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable?): Bitmap? {
        if (drawable == null) return null
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 128
        val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 128
        val bitmap = Bitmap.createBitmap(width.coerceAtMost(512), height.coerceAtMost(512), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
