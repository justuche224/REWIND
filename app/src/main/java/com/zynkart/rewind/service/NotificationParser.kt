package com.zynkart.rewind.service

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
import androidx.room.withTransaction
import com.zynkart.rewind.data.local.ConversationEntity
import com.zynkart.rewind.data.local.EchoVaultDao
import com.zynkart.rewind.data.local.EchoVaultDatabase
import com.zynkart.rewind.data.local.MediaAssetEntity
import com.zynkart.rewind.data.local.MessageEntity
import com.zynkart.rewind.data.local.MessageRevisionEntity
import com.zynkart.rewind.data.storage.VaultFileManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max

data class ParsedMessageItem(
    val senderName: String,
    val text: String,
    val timestamp: Long,
    val senderAvatar: Bitmap?,
    val previewImage: Bitmap?,
    val previewUri: Uri? = null,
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

data class VaultAlertEvent(
    val conversationId: Long,
    val appName: String,
    val conversationTitle: String,
    val senderName: String,
    val previewText: String,
    val isDeleted: Boolean
)

data class IngestionResult(
    val anyChanged: Boolean = false,
    val conversationId: Long? = null,
    val deletedEvents: List<VaultAlertEvent> = emptyList(),
    val editedEvents: List<VaultAlertEvent> = emptyList()
)

class NotificationIngestionEngine(
    private val context: Context,
    private val dao: EchoVaultDao,
    private val fileManager: VaultFileManager,
    private val database: EchoVaultDatabase? = null
) {
    companion object {
        private val ingestionMutex = Mutex()

        // Anchored / exact deletion notices across English and common locales
        private val EXACT_DELETION_NOTICES = setOf(
            "this message was deleted",
            "you deleted this message",
            "message deleted",
            "message was deleted",
            "this message was removed",
            "deleted message",
            "this message has been deleted",
            "this message was unsent",
            "message unsent",
            "este mensaje fue eliminado",
            "eliminaste este mensaje",
            "ce message a été supprimé",
            "vous avez supprimé ce message",
            "mensagem apagada",
            "esta mensagem foi apagada",
            "você apagou esta mensagem",
            "diese nachricht wurde gelöscht",
            "du hast diese nachricht gelöscht",
            "questo messaggio è stato eliminato",
            "pesan ini telah dihapus",
            "bu mesaj silindi"
        )

        // Matches concise action notices like "Alex unsent a message" or "You removed a message"
        private val ACTION_DELETION_REGEX = Regex(
            pattern = "^(?:[^\\n]{1,36}\\s+)?(?:unsent|deleted|removed)\\s+(?:a|this)\\s+message$",
            option = RegexOption.IGNORE_CASE
        )

        private val EXPLICIT_EDIT_MARKER_REGEX = Regex(
            pattern = "(?:^edited[:\\s]|\\(edited\\)$|\\[edited\\]$|^✏️\\s*)",
            option = RegexOption.IGNORE_CASE
        )

        private val OTP_KEYWORD_REGEX = Regex(
            pattern = "\\b(?:otp|one[-\\s]?time\\s+(?:password|passcode|code|pin)|verification\\s+code|security\\s+code|login\\s+code|sign[-\\s]?in\\s+code|auth(?:entication)?\\s+code|passcode|2fa|two[-\\s]?factor|confirm(?:ation)?\\s+code|do\\s+not\\s+share\\s+(?:this|your)\\s+code)\\b",
            option = RegexOption.IGNORE_CASE
        )

        private val OTP_CODE_REGEX = Regex(
            pattern = "(?:\\b(?:G-)?\\d{4,8}\\b|\\b\\d{3}[-\\s]\\d{3}\\b)"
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
            "photo", "image", "pic", "video", "voice message", "voice note", "audio",
            "gif", "sticker", "document", "pdf", "attachment",
            "📷", "📸", "🎥", "📹", "🎞", "🎤", "🎙", "🎵", "🔊", "📄", "📎"
        )

        fun isDeletionNotice(rawText: String): Boolean {
            val trimmed = rawText.trim()
            if (trimmed.isBlank() || trimmed.length > 90 || trimmed.contains('\n')) return false

            val normalized = trimmed
                .lowercase()
                .replace(Regex("^[^\\p{L}\\p{N}]+"), "")
                .replace(Regex("[^\\p{L}\\p{N}]+$"), "")
                .replace(Regex("\\s+"), " ")
                .trim()

            if (normalized.isBlank()) return false
            if (normalized in EXACT_DELETION_NOTICES) return true
            if (ACTION_DELETION_REGEX.matches(normalized)) return true

            // Handle "Sender: This message was deleted" formatted notices
            val colonIndex = normalized.indexOf(':')
            if (colonIndex in 1..36) {
                val afterColon = normalized.substring(colonIndex + 1)
                    .replace(Regex("^[^\\p{L}\\p{N}]+"), "")
                    .trim()
                if (afterColon in EXACT_DELETION_NOTICES) return true
            }
            return false
        }

        fun isOtpOrSecurityCode(rawText: String): Boolean {
            val trimmed = rawText.trim()
            if (trimmed.length < 6 || trimmed.length > 420) return false
            return OTP_KEYWORD_REGEX.containsMatchIn(trimmed) && OTP_CODE_REGEX.containsMatchIn(trimmed)
        }

        fun hasExplicitEditMarker(rawText: String): Boolean {
            return EXPLICIT_EDIT_MARKER_REGEX.containsMatchIn(rawText.trim())
        }

        fun isLikelyTextEdit(previousText: String, newText: String): Boolean {
            val prev = normalizeForComparison(previousText)
            val next = normalizeForComparison(newText)
            if (prev == next) return false
            if (hasExplicitEditMarker(newText)) return true
            if (prev.length < 6 || next.length < 6) return false
            // Avoid classifying concatenated inbox summaries as edits
            if (newText.contains("\n$previousText") || newText.contains("$previousText\n")) return false

            val maxLen = max(prev.length, next.length)
            if (maxLen > 300) {
                return tokenJaccardSimilarity(prev, next) >= 0.55f
            }

            val distance = levenshteinDistance(prev, next)
            val charSimilarity = 1f - (distance.toFloat() / maxLen.toFloat())
            if (charSimilarity >= 0.58f) return true
            return tokenJaccardSimilarity(prev, next) >= 0.60f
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

        private fun normalizeForComparison(text: String): String {
            return text.trim()
                .replace(EXPLICIT_EDIT_MARKER_REGEX, "")
                .lowercase()
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        private fun tokenJaccardSimilarity(a: String, b: String): Float {
            val tokensA = a.split(' ').filter { it.isNotBlank() }.toSet()
            val tokensB = b.split(' ').filter { it.isNotBlank() }.toSet()
            if (tokensA.isEmpty() || tokensB.isEmpty()) return 0f
            val intersection = tokensA.intersect(tokensB).size
            val union = tokensA.union(tokensB).size
            return if (union == 0) 0f else intersection.toFloat() / union.toFloat()
        }

        private fun levenshteinDistance(a: String, b: String): Int {
            if (a == b) return 0
            if (a.isEmpty()) return b.length
            if (b.isEmpty()) return a.length

            var prev = IntArray(b.length + 1) { it }
            var curr = IntArray(b.length + 1)
            for (i in 1..a.length) {
                curr[0] = i
                val ca = a[i - 1]
                for (j in 1..b.length) {
                    val cost = if (ca == b[j - 1]) 0 else 1
                    curr[j] = minOf(
                        curr[j - 1] + 1,
                        prev[j] + 1,
                        prev[j - 1] + cost
                    )
                }
                val swap = prev
                prev = curr
                curr = swap
            }
            return prev[b.length]
        }
    }

    fun parseNotification(
        sbn: StatusBarNotification,
        appLabel: String,
        skipOtpMessages: Boolean = true
    ): ParsedNotificationPayload? {
        val notification = sbn.notification ?: return null
        val flags = notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return null
        if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return null
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null

        val extras = notification.extras ?: return null
        val largeIconBitmap = extractLargeIconBitmap(notification)
        val extraPictureBitmap = extractExtraPictureBitmap(notification)
        val shortcutId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.shortcutId?.takeIf { it.isNotBlank() }
        } else {
            null
        }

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

            val convKey = "${sbn.packageName}::${shortcutId ?: convTitle.lowercase()}"

            var indicatesMedia = extraPictureBitmap != null
            val parsedItems = messagingStyle.messages.mapNotNull { msg ->
                val text = msg.text?.toString()?.trim().orEmpty()
                val sender = msg.person?.name?.toString()?.trim()
                    ?.takeIf { it.isNotBlank() } ?: convTitle
                val dataUri = msg.dataUri
                val mime = msg.dataMimeType
                val hasImageUri = dataUri != null && (mime?.startsWith("image/") == true)
                if (dataUri != null || hasMediaHint(text)) {
                    indicatesMedia = true
                }
                if (text.isBlank() && !hasImageUri) return@mapNotNull null
                if (!hasImageUri && isNoiseText(text)) return@mapNotNull null
                if (skipOtpMessages && !hasImageUri && isOtpOrSecurityCode(text)) return@mapNotNull null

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
                    previewImage = null,
                    previewUri = if (hasImageUri) dataUri else null,
                    previewUriString = dataUri?.toString(),
                    previewMimeType = mime,
                    sourceType = MessageEntity.SOURCE_MESSAGING_STYLE
                )
            }

            if (parsedItems.isEmpty()) return null

            // Attach EXTRA_PICTURE to the latest message if no URI bitmap was found
            val finalItems = if (extraPictureBitmap != null && parsedItems.none { it.previewImage != null || it.previewUri != null }) {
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
        if (skipOtpMessages && extraPictureBitmap == null && isOtpOrSecurityCode(rawBody)) return null

        val isGroupExtra = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
        // Parse "Group Name: Sender" pattern commonly used when MessagingStyle isn't populated
        val (convTitle, senderName, inferredGroup) = parseTitleAndSender(rawTitle, appLabel, isGroupExtra)
        val convKey = "${sbn.packageName}::${shortcutId ?: convTitle.lowercase()}"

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

    suspend fun ingest(payload: ParsedNotificationPayload): IngestionResult = ingestionMutex.withLock {
        if (payload.messages.isEmpty()) return@withLock IngestionResult()
        if (dao.isConversationIgnored(payload.conversationKey)) {
            return@withLock IngestionResult()
        }

        val existingConversation = dao.getConversationByKey(payload.conversationKey)
        // Do not create a permanent empty ghost chat if an unseen conversation arrives with ONLY deletion notices
        if (existingConversation == null && payload.messages.all { isDeletionNotice(it.text) }) {
            return@withLock IngestionResult()
        }

        val convAvatarPath = payload.conversationAvatar?.let { fileManager.saveAvatarBitmap(it) }

        runInTransactionIfAvailable {
            val conversation = dao.getConversationByKey(payload.conversationKey)
            val conversationId = if (conversation == null) {
                val firstRealMessage = payload.messages.lastOrNull { !isDeletionNotice(it.text) }
                    ?: payload.messages.last()
                val created = ConversationEntity(
                    conversationKey = payload.conversationKey,
                    packageName = payload.packageName,
                    appName = payload.appName,
                    title = payload.conversationTitle,
                    isGroup = payload.isGroup,
                    avatarPath = convAvatarPath,
                    lastMessageText = firstRealMessage.text,
                    lastSenderName = firstRealMessage.senderName,
                    lastTimestamp = firstRealMessage.timestamp,
                    totalCount = 0,
                    deletedCount = 0,
                    editedCount = 0,
                    hasMedia = false
                )
                val newId = dao.insertConversation(created)
                if (newId == -1L) {
                    dao.getConversationByKey(payload.conversationKey)?.id ?: return@runInTransactionIfAvailable IngestionResult()
                } else {
                    newId
                }
            } else {
                conversation.id
            }

            // Mutable snapshots updated in-loop so multi-message payloads stay consistent
            val recentInConv = dao.getRecentMessagesInConversation(conversationId, limit = 25).toMutableList()
            val recentByKey = dao.getRecentMessagesByNotificationKey(payload.notificationKey).toMutableList()
            var anyChanged = false
            val deletedEvents = mutableListOf<VaultAlertEvent>()
            val editedEvents = mutableListOf<VaultAlertEvent>()

            for (item in payload.messages) {
                // 1. Handle deletion placeholder ("This message was deleted")
                if (isDeletionNotice(item.text)) {
                    val isMessaging = item.sourceType == MessageEntity.SOURCE_MESSAGING_STYLE
                    // Avoid cascading deletions when an already-deleted placeholder is reposted in a group stack
                    if (isMessaging) {
                        val alreadyHandled = recentInConv.any {
                            it.isDeleted &&
                                abs(it.timestamp - item.timestamp) <= 2_000L &&
                                (it.senderName.equals(item.senderName, ignoreCase = true) || item.senderName.equals(payload.conversationTitle, ignoreCase = true))
                        }
                        if (alreadyHandled) continue
                    }

                    val target = if (isMessaging) {
                        recentInConv.firstOrNull {
                            !it.isDeleted &&
                                it.senderName.equals(item.senderName, ignoreCase = true) &&
                                abs(it.timestamp - item.timestamp) <= 2_000L
                        } ?: recentInConv.firstOrNull {
                            !it.isDeleted && abs(it.timestamp - item.timestamp) <= 2_000L
                        } ?: recentInConv.firstOrNull {
                            !it.isDeleted && it.senderName.equals(item.senderName, ignoreCase = true)
                        } ?: recentByKey.firstOrNull { !it.isDeleted }
                            ?: recentInConv.firstOrNull { !it.isDeleted }
                    } else {
                        recentInConv.firstOrNull {
                            !it.isDeleted && it.senderName.equals(item.senderName, ignoreCase = true)
                        } ?: recentByKey.firstOrNull { !it.isDeleted }
                            ?: recentInConv.firstOrNull { !it.isDeleted }
                    }

                    if (target != null) {
                        val deletedCopy = target.copy(
                            isDeleted = true,
                            deletedAt = System.currentTimeMillis()
                        )
                        dao.updateMessage(deletedCopy)
                        replaceInList(recentInConv, deletedCopy)
                        replaceInList(recentByKey, deletedCopy)
                        deletedEvents += VaultAlertEvent(
                            conversationId = conversationId,
                            appName = payload.appName,
                            conversationTitle = payload.conversationTitle,
                            senderName = target.senderName,
                            previewText = target.currentText,
                            isDeleted = true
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
                    // Enrich preview image lazily only if the existing message lacks one
                    if (existingByFp.previewImagePath == null && (item.previewImage != null || item.previewUri != null)) {
                        val previewBitmap = item.previewImage ?: item.previewUri?.let { decodeUriBitmapSafely(it) }
                        val savedPreview = previewBitmap?.let { fileManager.savePreviewBitmap(it) }
                        if (savedPreview != null) {
                            val enriched = existingByFp.copy(previewImagePath = savedPreview.first)
                            dao.updateMessage(enriched)
                            replaceInList(recentInConv, enriched)
                            replaceInList(recentByKey, enriched)
                            insertPreviewMediaAsset(
                                path = savedPreview.first,
                                sizeBytes = savedPreview.second,
                                originKey = item.previewUriString ?: "preview::$fingerprint",
                                conversationId = conversationId,
                                appName = payload.appName,
                                capturedAt = item.timestamp
                            )
                            anyChanged = true
                        }
                    }
                    continue
                }

                // 3. Deduplicate reposted messages (including previously edited messages whose currentText matches)
                val recentDuplicate = recentInConv.firstOrNull {
                    val sameSender = it.senderName.equals(item.senderName, ignoreCase = true)
                    val sameText = it.currentText.trim().equals(item.text.trim(), ignoreCase = true)
                    val withinWindow = if (isMessaging) {
                        abs(it.timestamp - item.timestamp) <= 2_000L ||
                            (it.isEdited && abs((it.editedAt ?: it.timestamp) - item.timestamp) <= 120_000L)
                    } else {
                        abs(it.timestamp - item.timestamp) <= 120_000L
                    }
                    sameSender && sameText && withinWindow
                }
                if (recentDuplicate != null) {
                    continue
                }

                // 4. Edit detection:
                // Case A: MessagingStyle — exact timestamp match (reliable edit signal), OR <= 1s with text similarity/edit marker
                val editedTarget = if (isMessaging) {
                    recentInConv.firstOrNull {
                        it.senderName.equals(item.senderName, ignoreCase = true) &&
                            !it.currentText.trim().equals(item.text.trim(), ignoreCase = false) &&
                            (
                                it.timestamp == item.timestamp ||
                                    (abs(it.timestamp - item.timestamp) <= 1_000L && isLikelyTextEdit(it.currentText, item.text))
                                )
                    }
                } else {
                    // Case B: Standard notification — only treat as edit when same notificationKey/sender AND
                    // exact timestamp OR explicit edit marker / strong lexical similarity (never overwrite normal follow-ups)
                    recentByKey.firstOrNull {
                        it.conversationId == conversationId &&
                            it.sourceType == MessageEntity.SOURCE_STANDARD &&
                            it.senderName.equals(item.senderName, ignoreCase = true) &&
                            !it.currentText.trim().equals(item.text.trim(), ignoreCase = false) &&
                            abs(item.timestamp - it.timestamp) <= 900_000L &&
                            (
                                it.timestamp == item.timestamp ||
                                    isLikelyTextEdit(it.currentText, item.text)
                                )
                    }
                }

                if (editedTarget != null) {
                    val now = System.currentTimeMillis()
                    dao.insertRevision(
                        MessageRevisionEntity(
                            messageId = editedTarget.id,
                            previousText = editedTarget.currentText,
                            newText = item.text,
                            changedAt = now
                        )
                    )
                    val updatedMessage = editedTarget.copy(
                        currentText = item.text,
                        isEdited = true,
                        editedAt = now
                    )
                    dao.updateMessage(updatedMessage)
                    replaceInList(recentInConv, updatedMessage)
                    replaceInList(recentByKey, updatedMessage)
                    editedEvents += VaultAlertEvent(
                        conversationId = conversationId,
                        appName = payload.appName,
                        conversationTitle = payload.conversationTitle,
                        senderName = updatedMessage.senderName,
                        previewText = item.text,
                        isDeleted = false
                    )
                    anyChanged = true
                    continue
                }

                // 5. Save optional sender avatar and preview image lazily only for genuinely new messages
                val senderAvatarPath = item.senderAvatar?.let { fileManager.saveAvatarBitmap(it) } ?: convAvatarPath
                val previewBitmap = item.previewImage ?: item.previewUri?.let { decodeUriBitmapSafely(it) }
                val savedPreview = previewBitmap?.let { fileManager.savePreviewBitmap(it) }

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
                    val persisted = newMessage.copy(id = insertedId)
                    recentInConv.add(0, persisted)
                    recentByKey.add(0, persisted)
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
            IngestionResult(
                anyChanged = anyChanged,
                conversationId = conversationId,
                deletedEvents = deletedEvents,
                editedEvents = editedEvents
            )
        }
    }

    private suspend fun <T> runInTransactionIfAvailable(block: suspend () -> T): T {
        val db = database
        return if (db != null) db.withTransaction { block() } else block()
    }

    private fun replaceInList(list: MutableList<MessageEntity>, updated: MessageEntity) {
        val index = list.indexOfFirst { it.id == updated.id }
        if (index >= 0) {
            list[index] = updated
        }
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
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxDim = 1080
            var sampleSize = 1
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                while ((bounds.outWidth / sampleSize) > maxDim * 2 || (bounds.outHeight / sampleSize) > maxDim * 2) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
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
