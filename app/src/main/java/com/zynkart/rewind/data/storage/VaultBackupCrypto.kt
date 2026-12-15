package com.zynkart.rewind.data.storage

import com.zynkart.rewind.data.local.ConversationEntity
import com.zynkart.rewind.data.local.MessageWithRevisions
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-JVM authenticated encryption (PBKDF2WithHmacSHA256 + AES-256-GCM) for Rewind backups.
 * Format: [4B magic "RWND"][1B version=1][16B salt][12B IV][ciphertext + 16B GCM auth tag]
 */
object VaultBackupCrypto {
    private val MAGIC = byteArrayOf('R'.code.toByte(), 'W'.code.toByte(), 'N'.code.toByte(), 'D'.code.toByte())
    private const val FORMAT_VERSION: Byte = 1
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val PBKDF2_ITERATIONS = 120_000
    const val MIN_PASSWORD_LENGTH = 6
    const val MAX_BACKUP_BYTES = 50 * 1024 * 1024 // 50 MB safety cap

    fun encrypt(plaintext: ByteArray, password: CharArray): ByteArray {
        require(password.size >= MIN_PASSWORD_LENGTH) {
            "Passphrase must be at least $MIN_PASSWORD_LENGTH characters."
        }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val header = MAGIC + byteArrayOf(FORMAT_VERSION) + salt + iv
        cipher.updateAAD(header)
        val ciphertext = cipher.doFinal(plaintext)

        return ByteArrayOutputStream(header.size + ciphertext.size).apply {
            write(header)
            write(ciphertext)
        }.toByteArray()
    }

    fun decrypt(encrypted: ByteArray, password: CharArray): ByteArray {
        val headerLength = MAGIC.size + 1 + SALT_BYTES + IV_BYTES
        if (encrypted.size < headerLength + (GCM_TAG_BITS / 8)) {
            throw IllegalArgumentException("Backup file is invalid or truncated.")
        }
        if (encrypted.size > MAX_BACKUP_BYTES) {
            throw IllegalArgumentException("Backup file exceeds maximum supported size.")
        }
        for (i in MAGIC.indices) {
            if (encrypted[i] != MAGIC[i]) {
                throw IllegalArgumentException("Unrecognized backup file format.")
            }
        }
        val version = encrypted[MAGIC.size]
        if (version != FORMAT_VERSION) {
            throw IllegalArgumentException("Unsupported backup version ($version).")
        }

        val saltStart = MAGIC.size + 1
        val ivStart = saltStart + SALT_BYTES
        val cipherStart = ivStart + IV_BYTES

        val salt = encrypted.copyOfRange(saltStart, ivStart)
        val iv = encrypted.copyOfRange(ivStart, cipherStart)
        val header = encrypted.copyOfRange(0, cipherStart)
        val ciphertext = encrypted.copyOfRange(cipherStart, encrypted.size)
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(header)
        return try {
            cipher.doFinal(ciphertext)
        } catch (_: AEADBadTagException) {
            throw IllegalArgumentException("Incorrect passphrase or corrupted backup file.")
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * Pure-JVM readable TXT and structured JSON formatters for single-thread export.
 */
object ThreadExportFormatter {

    fun suggestFileName(conversationTitle: String, extension: String): String {
        val safeTitle = conversationTitle
            .trim()
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "conversation" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "rewind_${safeTitle}_$stamp.$extension"
    }

    fun formatAsPlainText(
        conversation: ConversationEntity,
        messages: List<MessageWithRevisions>
    ): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }
        val sb = StringBuilder()
        sb.appendLine("Rewind Private Thread Export")
        sb.appendLine("Conversation: ${conversation.title}")
        sb.appendLine("App: ${conversation.appName} (${conversation.packageName})")
        sb.appendLine("Messages: ${messages.size} (${conversation.deletedCount} deleted, ${conversation.editedCount} edited)")
        sb.appendLine("Exported: ${dateFmt.format(Date())}")
        sb.appendLine("=".repeat(56))
        sb.appendLine()

        for (item in messages) {
            val msg = item.message
            val tags = buildList {
                if (msg.isDeleted) add("DELETED")
                if (msg.isEdited) add("EDITED")
                if (msg.previewImagePath != null) add("MEDIA")
            }
            val tagSuffix = if (tags.isEmpty()) "" else " [${tags.joinToString(", ")}]"
            sb.appendLine("[${dateFmt.format(Date(msg.timestamp))}] ${msg.senderName}$tagSuffix:")
            sb.appendLine("  ${msg.currentText}")

            if (msg.isEdited) {
                val sorted = item.revisions.sortedBy { it.changedAt }
                sb.appendLine("  Original: ${msg.originalText}")
                sorted.forEachIndexed { idx, rev ->
                    sb.appendLine("  Revision ${idx + 1} (${dateFmt.format(Date(rev.changedAt))}): ${rev.previousText} -> ${rev.newText}")
                }
            }
            sb.appendLine()
        }
        return sb.toString()
    }

    fun formatAsJson(
        conversation: ConversationEntity,
        messages: List<MessageWithRevisions>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("{")
        sb.appendLine("  \"schemaVersion\": 1,")
        sb.appendLine("  \"exportedAt\": ${System.currentTimeMillis()},")
        sb.appendLine("  \"conversation\": {")
        sb.appendLine("    \"title\": ${jsonString(conversation.title)},")
        sb.appendLine("    \"appName\": ${jsonString(conversation.appName)},")
        sb.appendLine("    \"packageName\": ${jsonString(conversation.packageName)},")
        sb.appendLine("    \"isGroup\": ${conversation.isGroup},")
        sb.appendLine("    \"totalCount\": ${messages.size},")
        sb.appendLine("    \"deletedCount\": ${conversation.deletedCount},")
        sb.appendLine("    \"editedCount\": ${conversation.editedCount}")
        sb.appendLine("  },")
        sb.appendLine("  \"messages\": [")

        messages.forEachIndexed { index, item ->
            val msg = item.message
            val sortedRevs = item.revisions.sortedBy { it.changedAt }
            sb.appendLine("    {")
            sb.appendLine("      \"senderName\": ${jsonString(msg.senderName)},")
            sb.appendLine("      \"timestamp\": ${msg.timestamp},")
            sb.appendLine("      \"currentText\": ${jsonString(msg.currentText)},")
            sb.appendLine("      \"originalText\": ${jsonString(msg.originalText)},")
            sb.appendLine("      \"isDeleted\": ${msg.isDeleted},")
            sb.appendLine("      \"deletedAt\": ${msg.deletedAt ?: "null"},")
            sb.appendLine("      \"isEdited\": ${msg.isEdited},")
            sb.appendLine("      \"editedAt\": ${msg.editedAt ?: "null"},")
            sb.append("      \"revisions\": [")
            if (sortedRevs.isNotEmpty()) {
                sb.appendLine()
                sortedRevs.forEachIndexed { revIdx, rev ->
                    sb.append("        { \"previousText\": ${jsonString(rev.previousText)}, \"newText\": ${jsonString(rev.newText)}, \"changedAt\": ${rev.changedAt} }")
                    sb.appendLine(if (revIdx < sortedRevs.lastIndex) "," else "")
                }
                sb.append("      ")
            }
            sb.appendLine("]")
            sb.append("    }")
            sb.appendLine(if (index < messages.lastIndex) "," else "")
        }

        sb.appendLine("  ]")
        sb.appendLine("}")
        return sb.toString()
    }

    internal fun jsonString(raw: String): String {
        val sb = StringBuilder(raw.length + 2)
        sb.append('"')
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}
