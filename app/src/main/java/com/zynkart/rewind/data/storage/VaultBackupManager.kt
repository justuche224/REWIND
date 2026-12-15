package com.zynkart.rewind.data.storage

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.zynkart.rewind.data.local.ConversationEntity
import com.zynkart.rewind.data.local.EchoVaultDao
import com.zynkart.rewind.data.local.EchoVaultDatabase
import com.zynkart.rewind.data.local.IgnoredConversationEntity
import com.zynkart.rewind.data.local.MessageEntity
import com.zynkart.rewind.data.local.MessageRevisionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VaultRestoreSummary(
    val conversationsImported: Int,
    val messagesImported: Int,
    val ignoredChatsImported: Int
)

class VaultBackupManager(
    private val context: Context,
    private val database: EchoVaultDatabase,
    private val dao: EchoVaultDao
) {
    companion object {
        private const val BACKUP_JSON_SCHEMA = 1

        fun suggestEncryptedBackupFileName(): String {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            return "rewind_vault_backup_$stamp.rewind"
        }
    }

    suspend fun exportThreadToUri(
        conversationId: Long,
        uri: Uri,
        asJson: Boolean
    ): Int = withContext(Dispatchers.IO) {
        val conversation = dao.getConversationById(conversationId)
            ?: throw IllegalStateException("Conversation no longer exists.")
        val messages = dao.getMessagesWithRevisionsOnce(conversationId)
        val content = if (asJson) {
            ThreadExportFormatter.formatAsJson(conversation, messages)
        } else {
            ThreadExportFormatter.formatAsPlainText(conversation, messages)
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: throw IllegalStateException("Unable to write to the selected destination.")
        messages.size
    }

    suspend fun exportEncryptedVaultToUri(
        uri: Uri,
        passphrase: String
    ): Int = withContext(Dispatchers.IO) {
        val (conversations, messages, revisions, ignored) = database.withTransaction {
            Tuple4(
                dao.getAllConversationsOnce(),
                dao.getAllMessagesOnce(),
                dao.getAllRevisionsOnce(),
                dao.getAllIgnoredConversationsOnce()
            )
        }

        val revByMessage = revisions.groupBy { it.messageId }
        val convKeyById = conversations.associate { it.id to it.conversationKey }

        val root = JSONObject().apply {
            put("schemaVersion", BACKUP_JSON_SCHEMA)
            put("exportedAt", System.currentTimeMillis())

            put("conversations", JSONArray().apply {
                for (conv in conversations) {
                    put(
                        JSONObject().apply {
                            put("conversationKey", conv.conversationKey)
                            put("packageName", conv.packageName)
                            put("appName", conv.appName)
                            put("title", conv.title)
                            put("isGroup", conv.isGroup)
                            put("lastMessageText", conv.lastMessageText)
                            if (conv.lastSenderName != null) put("lastSenderName", conv.lastSenderName)
                            put("lastTimestamp", conv.lastTimestamp)
                            put("isPinned", conv.isPinned)
                        }
                    )
                }
            })

            put("messages", JSONArray().apply {
                for (msg in messages) {
                    val convKey = convKeyById[msg.conversationId] ?: continue
                    put(
                        JSONObject().apply {
                            put("conversationKey", convKey)
                            put("fingerprint", msg.fingerprint)
                            put("notificationKey", msg.notificationKey)
                            put("senderName", msg.senderName)
                            put("currentText", msg.currentText)
                            put("originalText", msg.originalText)
                            put("isEdited", msg.isEdited)
                            if (msg.editedAt != null) put("editedAt", msg.editedAt)
                            put("isDeleted", msg.isDeleted)
                            if (msg.deletedAt != null) put("deletedAt", msg.deletedAt)
                            put("timestamp", msg.timestamp)
                            put("sourceType", msg.sourceType)
                            val msgRevs = revByMessage[msg.id].orEmpty()
                            if (msgRevs.isNotEmpty()) {
                                put("revisions", JSONArray().apply {
                                    for (rev in msgRevs) {
                                        put(
                                            JSONObject().apply {
                                                put("previousText", rev.previousText)
                                                put("newText", rev.newText)
                                                put("changedAt", rev.changedAt)
                                            }
                                        )
                                    }
                                })
                            }
                        }
                    )
                }
            })

            put("ignoredConversations", JSONArray().apply {
                for (item in ignored) {
                    put(
                        JSONObject().apply {
                            put("conversationKey", item.conversationKey)
                            put("packageName", item.packageName)
                            put("appName", item.appName)
                            put("title", item.title)
                            put("ignoredAt", item.ignoredAt)
                        }
                    )
                }
            })
        }

        val plaintext = root.toString().toByteArray(Charsets.UTF_8)
        val passChars = passphrase.toCharArray()
        val encrypted = try {
            VaultBackupCrypto.encrypt(plaintext, passChars)
        } finally {
            passChars.fill('\u0000')
        }

        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(encrypted)
            out.flush()
        } ?: throw IllegalStateException("Unable to write encrypted backup file.")

        messages.size
    }

    suspend fun importEncryptedVaultFromUri(
        uri: Uri,
        passphrase: String
    ): VaultRestoreSummary = withContext(Dispatchers.IO) {
        val rawBytes = readBytesBounded(uri)
        val passChars = passphrase.toCharArray()
        val decrypted = try {
            VaultBackupCrypto.decrypt(rawBytes, passChars)
        } finally {
            passChars.fill('\u0000')
        }
        val root = JSONObject(decrypted.toString(Charsets.UTF_8))

        val schema = root.optInt("schemaVersion", -1)
        if (schema != BACKUP_JSON_SCHEMA) {
            throw IllegalArgumentException("Unsupported vault backup schema ($schema).")
        }

        database.withTransaction {
            var importedConvs = 0
            var importedMsgs = 0
            var importedIgnored = 0
            val touchedConversationIds = mutableSetOf<Long>()

            val convArray = root.optJSONArray("conversations") ?: JSONArray()
            val convIdByKey = mutableMapOf<String, Long>()
            for (i in 0 until convArray.length()) {
                val obj = convArray.optJSONObject(i) ?: continue
                val key = obj.optString("conversationKey").takeIf { it.isNotBlank() } ?: continue
                val existing = dao.getConversationByKey(key)
                if (existing != null) {
                    convIdByKey[key] = existing.id
                } else {
                    val created = ConversationEntity(
                        conversationKey = key,
                        packageName = obj.optString("packageName", "unknown"),
                        appName = obj.optString("appName", "Unknown App"),
                        title = obj.optString("title", "Conversation"),
                        isGroup = obj.optBoolean("isGroup", false),
                        lastMessageText = obj.optString("lastMessageText", ""),
                        lastSenderName = obj.optString("lastSenderName").takeIf { it.isNotBlank() },
                        lastTimestamp = obj.optLong("lastTimestamp", System.currentTimeMillis()),
                        isPinned = obj.optBoolean("isPinned", false)
                    )
                    val id = dao.insertConversation(created)
                    val resolvedId = if (id != -1L) id else dao.getConversationByKey(key)?.id
                    if (resolvedId != null) {
                        convIdByKey[key] = resolvedId
                        touchedConversationIds.add(resolvedId)
                        importedConvs++
                    }
                }
            }

            val msgArray = root.optJSONArray("messages") ?: JSONArray()
            for (i in 0 until msgArray.length()) {
                val obj = msgArray.optJSONObject(i) ?: continue
                val convKey = obj.optString("conversationKey").takeIf { it.isNotBlank() } ?: continue
                val convId = convIdByKey[convKey] ?: dao.getConversationByKey(convKey)?.id ?: continue
                val fingerprint = obj.optString("fingerprint").takeIf { it.isNotBlank() } ?: continue

                val entity = MessageEntity(
                    conversationId = convId,
                    fingerprint = fingerprint,
                    notificationKey = obj.optString("notificationKey", "restored"),
                    senderName = obj.optString("senderName", "Contact"),
                    currentText = obj.optString("currentText", ""),
                    originalText = obj.optString("originalText", obj.optString("currentText", "")),
                    isEdited = obj.optBoolean("isEdited", false),
                    editedAt = if (obj.has("editedAt") && !obj.isNull("editedAt")) obj.optLong("editedAt") else null,
                    isDeleted = obj.optBoolean("isDeleted", false),
                    deletedAt = if (obj.has("deletedAt") && !obj.isNull("deletedAt")) obj.optLong("deletedAt") else null,
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    sourceType = obj.optString("sourceType", MessageEntity.SOURCE_STANDARD)
                )
                val insertedMsgId = dao.insertMessage(entity)
                if (insertedMsgId != -1L) {
                    importedMsgs++
                    touchedConversationIds.add(convId)
                    val revArray = obj.optJSONArray("revisions")
                    if (revArray != null) {
                        for (r in 0 until revArray.length()) {
                            val revObj = revArray.optJSONObject(r) ?: continue
                            dao.insertRevision(
                                MessageRevisionEntity(
                                    messageId = insertedMsgId,
                                    previousText = revObj.optString("previousText", ""),
                                    newText = revObj.optString("newText", ""),
                                    changedAt = revObj.optLong("changedAt", entity.timestamp)
                                )
                            )
                        }
                    }
                }
            }

            for (convId in touchedConversationIds) {
                dao.recalculateConversationSummaryAtomic(convId)
            }

            val ignoredArray = root.optJSONArray("ignoredConversations") ?: JSONArray()
            for (i in 0 until ignoredArray.length()) {
                val obj = ignoredArray.optJSONObject(i) ?: continue
                val key = obj.optString("conversationKey").takeIf { it.isNotBlank() } ?: continue
                dao.insertIgnoredConversation(
                    IgnoredConversationEntity(
                        conversationKey = key,
                        packageName = obj.optString("packageName", "unknown"),
                        appName = obj.optString("appName", "Unknown App"),
                        title = obj.optString("title", "Conversation"),
                        ignoredAt = obj.optLong("ignoredAt", System.currentTimeMillis())
                    )
                )
                importedIgnored++
            }

            VaultRestoreSummary(
                conversationsImported = importedConvs,
                messagesImported = importedMsgs,
                ignoredChatsImported = importedIgnored
            )
        }
    }

    private data class Tuple4<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private fun readBytesBounded(uri: Uri): ByteArray {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open the selected backup file.")
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > VaultBackupCrypto.MAX_BACKUP_BYTES) {
                    throw IllegalArgumentException("Backup file exceeds maximum supported size.")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
    }
}
