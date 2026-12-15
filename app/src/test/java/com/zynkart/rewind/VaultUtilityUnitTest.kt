package com.zynkart.rewind

import com.zynkart.rewind.data.local.ConversationEntity
import com.zynkart.rewind.data.local.MessageEntity
import com.zynkart.rewind.data.local.MessageRevisionEntity
import com.zynkart.rewind.data.local.MessageWithRevisions
import com.zynkart.rewind.data.prefs.VaultSettings
import com.zynkart.rewind.data.repository.VaultRepository
import com.zynkart.rewind.data.storage.ThreadExportFormatter
import com.zynkart.rewind.data.storage.VaultBackupCrypto
import com.zynkart.rewind.ui.components.VaultFormatters
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class VaultUtilityUnitTest {

    @Test
    fun escapeLikeQuery_escapesWildcardsAndBackslash() {
        assertEquals("hello", VaultRepository.escapeLikeQuery("hello"))
        assertEquals("100\\%", VaultRepository.escapeLikeQuery("100%"))
        assertEquals("user\\_name", VaultRepository.escapeLikeQuery("user_name"))
        assertEquals("a\\\\b\\%c\\_d", VaultRepository.escapeLikeQuery("a\\b%c_d"))
        assertEquals("", VaultRepository.escapeLikeQuery(""))
    }

    @Test
    fun formatDateDivider_handlesTodayYesterdayCrossYearAndOlderDates() {
        val jan1 = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 1, 10, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dec31PrevYear = Calendar.getInstance().apply {
            set(2025, Calendar.DECEMBER, 31, 22, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dec20PrevYear = Calendar.getInstance().apply {
            set(2025, Calendar.DECEMBER, 20, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val march15 = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 15, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val march10 = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 10, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        assertEquals("Today", VaultFormatters.formatDateDivider(jan1.timeInMillis, nowMs = jan1.timeInMillis))
        assertEquals(
            "Yesterday",
            VaultFormatters.formatDateDivider(dec31PrevYear.timeInMillis, nowMs = jan1.timeInMillis)
        )
        assertTrue(
            VaultFormatters.formatDateDivider(dec20PrevYear.timeInMillis, nowMs = jan1.timeInMillis)
                .contains("2025")
        )
        val sameYearOlder = VaultFormatters.formatDateDivider(march10.timeInMillis, nowMs = march15.timeInMillis)
        assertTrue(sameYearOlder.isNotBlank() && !sameYearOlder.contains("2026"))
        assertEquals("", VaultFormatters.formatDateDivider(0L))
    }

    @Test
    fun dayBucketKey_groupsSameDayAndSeparatesAdjacentDays() {
        val morning = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 12, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val evening = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 12, 23, 59, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nextDay = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 13, 0, 1, 0)
            set(Calendar.MILLISECOND, 0)
        }

        assertEquals(
            VaultFormatters.dayBucketKey(morning.timeInMillis),
            VaultFormatters.dayBucketKey(evening.timeInMillis)
        )
        assertNotEquals(
            VaultFormatters.dayBucketKey(evening.timeInMillis),
            VaultFormatters.dayBucketKey(nextDay.timeInMillis)
        )
    }

    @Test
    fun formatMessageClock_respects12HourAnd24HourModes() {
        val afternoon = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 1, 15, 7, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals("15:07", VaultFormatters.formatMessageClock(afternoon.timeInMillis, is24Hour = true))
        val twelveHour = VaultFormatters.formatMessageClock(afternoon.timeInMillis, is24Hour = false)
        assertTrue(twelveHour.startsWith("3:07"))
        assertEquals("", VaultFormatters.formatMessageClock(0L, is24Hour = true))
    }

    @Test
    fun formatBytesRetentionAndLockTimeout_formatExpectedValues() {
        val prevLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("512 B", VaultFormatters.formatBytes(512L))
            assertEquals("2.0 KB", VaultFormatters.formatBytes(2048L))
            assertEquals("1.5 MB", VaultFormatters.formatBytes((1.5 * 1024 * 1024).toLong()))
            assertEquals("1.00 GB", VaultFormatters.formatBytes(1024L * 1024L * 1024L))
        } finally {
            Locale.setDefault(prevLocale)
        }

        assertEquals("Forever", VaultFormatters.formatRetention(VaultSettings.RETENTION_FOREVER))
        assertEquals("30 days", VaultFormatters.formatRetention(30))
        assertEquals("1 year", VaultFormatters.formatRetention(365))

        assertEquals("Immediate", VaultFormatters.formatLockTimeout(0))
        assertEquals("1 minute", VaultFormatters.formatLockTimeout(60))
        assertEquals("5 minutes", VaultFormatters.formatLockTimeout(300))
    }

    @Test
    fun floorMod_handlesIntMinValueSafelyForAvatarPaletteIndex() {
        val idx = Math.floorMod(Int.MIN_VALUE, 5)
        assertTrue(idx in 0..4)
    }

    @Test
    fun vaultBackupCrypto_roundTripAndTamperRejection() {
        val payload = """{"schemaVersion":1,"conversations":[{"title":"Family Chat"}]}""".toByteArray(Charsets.UTF_8)
        val pass = "correct-horse-battery".toCharArray()

        val encrypted = VaultBackupCrypto.encrypt(payload, pass)
        assertFalse(encrypted.contentEquals(payload))

        val decrypted = VaultBackupCrypto.decrypt(encrypted, pass)
        assertArrayEquals(payload, decrypted)

        // Wrong passphrase must fail GCM authentication
        try {
            VaultBackupCrypto.decrypt(encrypted, "wrong-passphrase".toCharArray())
            fail("Expected decryption to fail with wrong passphrase")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message?.contains("Incorrect passphrase", ignoreCase = true) == true)
        }

        // Tampered ciphertext must fail GCM authentication
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
        try {
            VaultBackupCrypto.decrypt(tampered, pass)
            fail("Expected decryption to fail on tampered ciphertext")
        } catch (_: IllegalArgumentException) {
            // expected
        }

        // Short passphrase must be rejected
        try {
            VaultBackupCrypto.encrypt(payload, "123".toCharArray())
            fail("Expected short passphrase rejection")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun threadExportFormatter_formatsTextJsonAndSafeFileName() {
        val conv = ConversationEntity(
            id = 7L,
            conversationKey = "com.whatsapp::family",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            title = "Weekend / Trip: \"2026\"",
            isGroup = true,
            totalCount = 1,
            deletedCount = 1,
            editedCount = 1
        )
        val msg = MessageEntity(
            id = 10L,
            conversationId = 7L,
            fingerprint = "fp1",
            notificationKey = "nk1",
            senderName = "Maya",
            currentText = "Meet at 8pm \"sharp\"\nBring snacks",
            originalText = "Meet at 7pm",
            isEdited = true,
            editedAt = 1_700_000_100_000L,
            isDeleted = true,
            deletedAt = 1_700_000_200_000L,
            timestamp = 1_700_000_000_000L
        )
        val rev = MessageRevisionEntity(
            id = 1L,
            messageId = 10L,
            previousText = "Meet at 7pm",
            newText = "Meet at 8pm \"sharp\"\nBring snacks",
            changedAt = 1_700_000_100_000L
        )
        val items = listOf(MessageWithRevisions(msg, listOf(rev)))

        val fileName = ThreadExportFormatter.suggestFileName(conv.title, "json")
        assertTrue(fileName.startsWith("rewind_"))
        assertTrue(fileName.endsWith(".json"))
        assertFalse(fileName.contains('/'))
        assertFalse(fileName.contains('"'))

        val txt = ThreadExportFormatter.formatAsPlainText(conv, items)
        assertTrue(txt.contains("DELETED"))
        assertTrue(txt.contains("EDITED"))
        assertTrue(txt.contains("Original: Meet at 7pm"))

        val json = ThreadExportFormatter.formatAsJson(conv, items)
        assertTrue(json.contains("\"schemaVersion\": 1"))
        assertTrue(json.contains("\\\"sharp\\\"\\nBring snacks"))
        assertTrue(json.contains("\"previousText\": \"Meet at 7pm\""))
    }
}
