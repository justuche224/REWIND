package com.example

import com.example.data.prefs.VaultSettings
import com.example.data.repository.VaultRepository
import com.example.ui.components.VaultFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
}
