package com.example

import com.example.data.prefs.SafScanRules
import com.example.worker.SafFilterDecision
import com.example.worker.SafSubDirEntry
import com.example.worker.SafSyncLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafSyncLogicUnitTest {

    @Test
    fun resolveMimeType_recognizesWhatsAppOpusVoiceNotesEvenWithOctetStream() {
        assertEquals(
            "audio/ogg",
            SafSyncLogic.resolveMimeType("application/octet-stream", "PTT-20261214-WA0001.opus")
        )
        assertEquals(
            "audio/ogg",
            SafSyncLogic.resolveMimeType("application/ogg", "PTT-20261214-WA0002.opus")
        )
        assertEquals(
            "audio/ogg",
            SafSyncLogic.resolveMimeType("", "PTT-20261214-WA0003.opus")
        )
        assertEquals(
            "image/jpeg",
            SafSyncLogic.resolveMimeType("image/jpeg", "IMG-20261214-WA0001.jpg")
        )
    }

    @Test
    fun evaluateFile_enforcesMinSizeMaxFileSizeSeparateMaxVideoSizeAndTypeToggles() {
        val rules = SafScanRules(
            includeImages = true,
            includeVideos = true,
            includeAudio = true,
            includeDocuments = false,
            minFileSizeKb = 50,
            maxFileSizeMb = 10,
            maxVideoSizeMb = 20
        )

        // Below minimum size (20 KB < 50 KB)
        assertEquals(
            SafFilterDecision.BELOW_MIN_SIZE,
            SafSyncLogic.evaluateFile("image/jpeg", 20L * 1024L, rules)
        )

        // Image within bounds (500 KB)
        assertEquals(
            SafFilterDecision.ACCEPT,
            SafSyncLogic.evaluateFile("image/jpeg", 500L * 1024L, rules)
        )

        // Image above maxFileSizeMb (12 MB > 10 MB)
        assertEquals(
            SafFilterDecision.ABOVE_MAX_SIZE,
            SafSyncLogic.evaluateFile("image/jpeg", 12L * 1024L * 1024L, rules)
        )

        // Video uses maxVideoSizeMb (15 MB <= 20 MB passes, 25 MB > 20 MB rejected)
        assertEquals(
            SafFilterDecision.ACCEPT,
            SafSyncLogic.evaluateFile("video/mp4", 15L * 1024L * 1024L, rules)
        )
        assertEquals(
            SafFilterDecision.ABOVE_MAX_SIZE,
            SafSyncLogic.evaluateFile("video/mp4", 25L * 1024L * 1024L, rules)
        )

        // Documents disabled
        assertEquals(
            SafFilterDecision.TYPE_DISABLED,
            SafSyncLogic.evaluateFile("application/pdf", 200L * 1024L, rules)
        )

        // Videos disabled completely
        val noVideoRules = rules.copy(includeVideos = false)
        assertEquals(
            SafFilterDecision.TYPE_DISABLED,
            SafSyncLogic.evaluateFile("video/mp4", 2L * 1024L * 1024L, noVideoRules)
        )

        // No limit (0 MB) allows large videos
        val unlimitedRules = SafScanRules(minFileSizeKb = 0, maxFileSizeMb = 0, maxVideoSizeMb = 0)
        assertEquals(
            SafFilterDecision.ACCEPT,
            SafSyncLogic.evaluateFile("video/mp4", 500L * 1024L * 1024L, unlimitedRules)
        )
    }

    @Test
    fun isWeeklySubfolderName_validatesWhatsAppYYYYWWPattern() {
        assertTrue(SafSyncLogic.isWeeklySubfolderName("202643"))
        assertTrue(SafSyncLogic.isWeeklySubfolderName("202650"))
        assertTrue(SafSyncLogic.isWeeklySubfolderName("202601"))
        assertFalse(SafSyncLogic.isWeeklySubfolderName("202654"))
        assertFalse(SafSyncLogic.isWeeklySubfolderName("202600"))
        assertFalse(SafSyncLogic.isWeeklySubfolderName("Sent"))
        assertFalse(SafSyncLogic.isWeeklySubfolderName("20264"))
        assertFalse(SafSyncLogic.isWeeklySubfolderName("WhatsApp Voice Notes"))
    }

    @Test
    fun selectSubfoldersToScan_sortsWeeklyVoiceNotesNewestFirstAndSkipsSent() {
        val subDirs = listOf(
            SafSubDirEntry("id_43", "202643", 1000L),
            SafSubDirEntry("id_44", "202644", 2000L),
            SafSubDirEntry("id_45", "202645", 3000L),
            SafSubDirEntry("id_46", "202646", 4000L),
            SafSubDirEntry("id_47", "202647", 5000L),
            SafSubDirEntry("id_48", "202648", 6000L),
            SafSubDirEntry("id_49", "202649", 7000L),
            SafSubDirEntry("id_50", "202650", 8000L),
            SafSubDirEntry("id_sent", "Sent", 9000L),
            SafSubDirEntry("id_hidden", ".Statuses", 9500L)
        )

        val rules = SafScanRules(skipSentSubfolders = true)

        // Initial scan: newest weekly folder first, Sent and hidden skipped
        val initialOrder = SafSyncLogic.selectSubfoldersToScan(subDirs, minModifiedCutoff = 0L, rules = rules)
        assertEquals(listOf("202650", "202649", "202648", "202647", "202646", "202645", "202644", "202643"), initialOrder.map { it.name })

        // Incremental scan with cutoff after all mtimes: STILL keeps top 2 newest weeks (202650, 202649)
        val incrementalOrder = SafSyncLogic.selectSubfoldersToScan(subDirs, minModifiedCutoff = 20_000L, rules = rules)
        assertEquals(listOf("202650", "202649"), incrementalOrder.map { it.name })

        // When skipSentSubfolders = false, Sent is included
        val includeSent = SafSyncLogic.selectSubfoldersToScan(
            subDirs = listOf(SafSubDirEntry("id_sent", "Sent", 9000L)),
            minModifiedCutoff = 0L,
            rules = SafScanRules(skipSentSubfolders = false)
        )
        assertEquals(listOf("Sent"), includeSent.map { it.name })
    }

    @Test
    fun isTemporaryOrPartialFileName_skipsInProgressDownloads() {
        assertTrue(SafSyncLogic.isTemporaryOrPartialFileName(".pending-1734201234-IMG.jpg"))
        assertTrue(SafSyncLogic.isTemporaryOrPartialFileName("VID-20261214-WA0001.mp4.tmp"))
        assertTrue(SafSyncLogic.isTemporaryOrPartialFileName("video.part"))
        assertTrue(SafSyncLogic.isTemporaryOrPartialFileName("file.crdownload"))
        assertFalse(SafSyncLogic.isTemporaryOrPartialFileName("IMG-20261214-WA0001.jpg"))
        assertFalse(SafSyncLogic.isTemporaryOrPartialFileName("PTT-20261214-WA0002.opus"))
    }
}
