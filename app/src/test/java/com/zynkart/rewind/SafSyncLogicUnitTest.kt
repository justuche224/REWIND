package com.zynkart.rewind

import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.data.prefs.SafScanRules
import com.zynkart.rewind.ui.components.PresetCoverageState
import com.zynkart.rewind.ui.components.SafFolderPathHelper
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog
import com.zynkart.rewind.worker.SafFilterDecision
import com.zynkart.rewind.worker.SafSubDirEntry
import com.zynkart.rewind.worker.SafSyncLogic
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
    fun selectSubfoldersToScan_alwaysIncludesIncomingPrivateSubfolderWhileSkippingSent() {
        val subDirs = listOf(
            SafSubDirEntry("id_private", "Private", 5000L),
            SafSubDirEntry("id_sent", "Sent", 6000L),
            SafSubDirEntry("id_hidden", ".Links", 7000L)
        )

        val result = SafSyncLogic.selectSubfoldersToScan(
            subDirs = subDirs,
            minModifiedCutoff = 0L,
            rules = SafScanRules(skipSentSubfolders = true),
            parentDocId = "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video"
        )
        assertEquals(listOf("Private"), result.map { it.name })
    }

    @Test
    fun selectSubfoldersToScan_appliesStrictWhatsAppMediaAllowlistAndTypePruning() {
        val mediaChildren = listOf(
            SafSubDirEntry("1", "WallPaper", 100L),
            SafSubDirEntry("2", "WhatsApp AI Media", 200L),
            SafSubDirEntry("3", "WhatsApp Animated Gifs", 300L),
            SafSubDirEntry("4", "WhatsApp Audio", 400L),
            SafSubDirEntry("5", "WhatsApp Branded Stickers", 500L),
            SafSubDirEntry("6", "WhatsApp Business Attachments", 600L),
            SafSubDirEntry("7", "WhatsApp Documents", 700L),
            SafSubDirEntry("8", "WhatsApp Images", 800L),
            SafSubDirEntry("9", "WhatsApp Profile Photos", 900L),
            SafSubDirEntry("10", "WhatsApp Sticker Packs", 1000L),
            SafSubDirEntry("11", "WhatsApp Stickers", 1100L),
            SafSubDirEntry("12", "WhatsApp Video", 1200L),
            SafSubDirEntry("13", "WhatsApp Video Notes", 1300L),
            SafSubDirEntry("14", "WhatsApp Voice Notes", 1400L),
            SafSubDirEntry("15", ".Statuses", 1500L)
        )

        val allEnabled = SafSyncLogic.selectSubfoldersToScan(
            subDirs = mediaChildren,
            minModifiedCutoff = 0L,
            rules = SafScanRules(
                includeImages = true,
                includeVideos = true,
                includeAudio = true,
                includeDocuments = true
            ),
            parentDocId = "primary:Android/media/com.whatsapp/WhatsApp/Media"
        ).map { it.name }.toSet()

        assertEquals(
            setOf(
                "WhatsApp Images",
                "WhatsApp Video",
                "WhatsApp Voice Notes",
                "WhatsApp Video Notes",
                "WhatsApp Audio",
                "WhatsApp Documents"
            ),
            allEnabled
        )

        // When videos and documents are turned OFF, those subfolders are never entered at all
        val photosAndVoiceOnly = SafSyncLogic.selectSubfoldersToScan(
            subDirs = mediaChildren,
            minModifiedCutoff = 0L,
            rules = SafScanRules(
                includeImages = true,
                includeVideos = false,
                includeAudio = true,
                includeDocuments = false
            ),
            parentDocId = "primary:Android/media/com.whatsapp/WhatsApp/Media"
        ).map { it.name }.toSet()

        assertEquals(
            setOf("WhatsApp Images", "WhatsApp Voice Notes", "WhatsApp Audio"),
            photosAndVoiceOnly
        )
    }

    @Test
    fun selectSubfoldersToScan_fromWhatsAppAppRootOnlyEntersMediaAndSkipsDatabasesAndBackups() {
        val appRootChildren = listOf(
            SafSubDirEntry("1", "Backups", 100L),
            SafSubDirEntry("2", "Databases", 200L),
            SafSubDirEntry("3", "Media", 300L),
            SafSubDirEntry("4", ".Shared", 400L)
        )

        val selected = SafSyncLogic.selectSubfoldersToScan(
            subDirs = appRootChildren,
            minModifiedCutoff = 0L,
            rules = SafScanRules(),
            parentDocId = "primary:Android/media/com.whatsapp/WhatsApp"
        )
        assertEquals(listOf("Media"), selected.map { it.name })
    }

    @Test
    fun safFolderPathHelper_extractsRelativePathAndFormatsDisambiguatedLabels() {
        val waImagesPrivateUri =
            "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia%2FWhatsApp%20Images%2FPrivate"
        val waVideoPrivateUri =
            "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia%2FWhatsApp%20Video%2FPrivate"
        val waMediaRootUri =
            "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia"
        val telegramPhotosUri =
            "content://com.android.externalstorage.documents/tree/primary%3APictures%2FTelegram"

        assertEquals(
            "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Private",
            SafFolderPathHelper.extractRelativePath(waImagesPrivateUri)
        )
        assertEquals(
            "WhatsApp Images › Private",
            SafFolderPathHelper.formatFriendlyFolderName(waImagesPrivateUri, "Private")
        )
        assertEquals(
            "WhatsApp Video › Private",
            SafFolderPathHelper.formatFriendlyFolderName(waVideoPrivateUri, "Private")
        )
        assertEquals(
            "WhatsApp (All Media)",
            SafFolderPathHelper.formatFriendlyFolderName(waMediaRootUri, "Media")
        )
        assertEquals(
            "Telegram Photos",
            SafFolderPathHelper.formatFriendlyFolderName(telegramPhotosUri, "Telegram")
        )
        assertTrue(SafFolderPathHelper.isSmartWhatsAppRoot(waMediaRootUri))
        assertFalse(SafFolderPathHelper.isSmartWhatsAppRoot(waImagesPrivateUri))
    }

    @Test
    fun safFolderPathHelper_resolvesActivePausedCoveredByParentAndNotConnectedStates() {
        val whatsappGroup = SocialMediaFolderCatalog.POPULAR_APPS.first { it.appKey == "whatsapp" }
        val imagesPreset = whatsappGroup.subPresets.first { it.id == "wa_images" }
        val voicePreset = whatsappGroup.subPresets.first { it.id == "wa_voice_notes" }

        // Not connected
        assertEquals(
            PresetCoverageState.NotConnected,
            SafFolderPathHelper.resolvePresetCoverage(imagesPreset, emptyList())
        )

        // Connected parent WhatsApp/Media covers child presets
        val parentFolder = WatchedFolderEntity(
            treeUri = "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia",
            displayName = "WhatsApp (All Media)",
            isEnabled = true
        )
        val primaryCoverage = SafFolderPathHelper.resolvePresetCoverage(whatsappGroup.primaryPreset, listOf(parentFolder))
        assertTrue(primaryCoverage is PresetCoverageState.Active)

        val imagesCoverage = SafFolderPathHelper.resolvePresetCoverage(imagesPreset, listOf(parentFolder))
        assertTrue(imagesCoverage is PresetCoverageState.CoveredByParent)

        val voiceCoverage = SafFolderPathHelper.resolvePresetCoverage(voicePreset, listOf(parentFolder))
        assertTrue(voiceCoverage is PresetCoverageState.CoveredByParent)

        // Paused exact folder shows Paused state
        val pausedImages = WatchedFolderEntity(
            treeUri = "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia%2FWhatsApp%20Images",
            displayName = "WhatsApp Images",
            isEnabled = false
        )
        val pausedState = SafFolderPathHelper.resolvePresetCoverage(imagesPreset, listOf(pausedImages))
        assertTrue(pausedState is PresetCoverageState.Paused)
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
