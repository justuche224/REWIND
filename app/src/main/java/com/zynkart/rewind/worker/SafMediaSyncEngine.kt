package com.zynkart.rewind.worker

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.zynkart.rewind.data.local.EchoVaultDao
import com.zynkart.rewind.data.local.MediaAssetEntity
import com.zynkart.rewind.data.prefs.SafScanRules
import com.zynkart.rewind.data.prefs.VaultPreferences
import com.zynkart.rewind.data.storage.VaultFileManager
import com.zynkart.rewind.ui.components.SafFolderPathHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SafScanResult(
    val foldersScanned: Int,
    val filesBackedUp: Int,
    val skippedByRules: Int = 0
)

enum class SafFilterDecision {
    ACCEPT,
    UNSUPPORTED_TYPE,
    TYPE_DISABLED,
    BELOW_MIN_SIZE,
    ABOVE_MAX_SIZE
}

data class SafSubDirEntry(
    val docId: String,
    val name: String,
    val lastModified: Long
)

private data class SafFileCandidate(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val lastModified: Long,
    val sizeBytes: Long,
    val labelFolderName: String
)

/**
 * Pure, testable SAF filtering, targeted WhatsApp allowlist, and weekly subfolder helpers.
 */
object SafSyncLogic {
    private val SUPPORTED_MIME_PREFIXES = listOf("image/", "video/", "audio/")
    private val SUPPORTED_DOC_MIMES = setOf("application/pdf")
    private val WEEKLY_FOLDER_REGEX = Regex("^(\\d{4})(\\d{2})$")

    private val IGNORED_SUBFOLDER_NAMES = setOf(
        "thumbnails",
        ".thumbnails",
        "cache",
        "stickers",
        "wallpaper",
        "wallpapers",
        "databases",
        "backups",
        "whatsapp stickers",
        "whatsapp sticker packs",
        "whatsapp branded stickers",
        "whatsapp profile photos",
        "whatsapp business stickers",
        "whatsapp business sticker packs",
        "whatsapp business branded stickers",
        "whatsapp business profile photos",
        ".statuses",
        ".shared",
        ".links",
        ".trash"
    )

    // Only skip outgoing Sent folders — incoming Private folders are ALWAYS included!
    private val SENT_SUBFOLDER_NAMES = setOf("sent")
    private val TEMP_FILE_EXTENSIONS = setOf("tmp", "temp", "part", "partial", "crdownload", "download", "pending")

    // Strict 6-folder chat-media allowlist when scanning top-level WhatsApp/Media or WhatsApp Business/Media
    private val WHATSAPP_IMAGE_FOLDERS = setOf("whatsapp images", "whatsapp business images")
    private val WHATSAPP_VIDEO_FOLDERS = setOf(
        "whatsapp video",
        "whatsapp business video",
        "whatsapp video notes",
        "whatsapp business video notes"
    )
    private val WHATSAPP_AUDIO_FOLDERS = setOf(
        "whatsapp voice notes",
        "whatsapp business voice notes",
        "whatsapp audio",
        "whatsapp business audio"
    )
    private val WHATSAPP_DOC_FOLDERS = setOf("whatsapp documents", "whatsapp business documents")
    private val WHATSAPP_ALL_CHAT_MEDIA_FOLDERS =
        WHATSAPP_IMAGE_FOLDERS + WHATSAPP_VIDEO_FOLDERS + WHATSAPP_AUDIO_FOLDERS + WHATSAPP_DOC_FOLDERS

    const val WEEKLY_FOLDERS_INCREMENTAL_ALWAYS_KEEP = 2
    const val WEEKLY_FOLDERS_INITIAL_SCAN_LIMIT = 8

    fun isTemporaryOrPartialFileName(name: String): Boolean {
        val lower = name.trim().lowercase()
        if (lower.isEmpty()) return true
        if (lower.startsWith(".") || lower.startsWith("pending-") || lower.startsWith(".pending-")) return true
        val ext = lower.substringAfterLast('.', "")
        if (ext in TEMP_FILE_EXTENSIONS) return true
        return false
    }

    fun resolveMimeType(rawMime: String, fileName: String): String {
        val trimmed = rawMime.trim().lowercase()
        val guessed = guessMimeFromName(fileName)
        return when {
            trimmed.isBlank() -> guessed
            // Android's ExternalStorageProvider often labels .opus / voice notes as octet-stream or application/ogg
            trimmed == "application/octet-stream" || trimmed == "application/ogg" -> {
                if (guessed != "application/octet-stream") guessed else trimmed
            }
            else -> trimmed
        }
    }

    fun guessMimeFromName(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "heic", "heif" -> "image/heic"
            "mp4", "mkv", "mov", "webm", "3gp" -> "video/mp4"
            "opus", "ogg" -> "audio/ogg"
            "m4a", "mp3", "aac", "wav", "amr", "flac" -> "audio/mpeg"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }

    fun isSupportedMime(mime: String): Boolean {
        val lower = mime.lowercase()
        return SUPPORTED_MIME_PREFIXES.any { lower.startsWith(it) } || lower in SUPPORTED_DOC_MIMES
    }

    fun evaluateFile(
        mimeType: String,
        sizeBytes: Long,
        rules: SafScanRules
    ): SafFilterDecision {
        val lower = mimeType.lowercase()
        if (!isSupportedMime(lower)) return SafFilterDecision.UNSUPPORTED_TYPE
        if (sizeBytes <= 0L) return SafFilterDecision.BELOW_MIN_SIZE

        val isImage = lower.startsWith("image/")
        val isVideo = lower.startsWith("video/")
        val isAudio = lower.startsWith("audio/")
        val isDoc = lower in SUPPORTED_DOC_MIMES

        val typeAllowed = when {
            isImage -> rules.includeImages
            isVideo -> rules.includeVideos
            isAudio -> rules.includeAudio
            isDoc -> rules.includeDocuments
            else -> false
        }
        if (!typeAllowed) return SafFilterDecision.TYPE_DISABLED

        if (rules.minFileSizeBytes > 0L && sizeBytes < rules.minFileSizeBytes) {
            return SafFilterDecision.BELOW_MIN_SIZE
        }

        val maxAllowed = if (isVideo) rules.maxVideoSizeBytes else rules.maxFileSizeBytes
        if (sizeBytes > maxAllowed) {
            return SafFilterDecision.ABOVE_MAX_SIZE
        }

        return SafFilterDecision.ACCEPT
    }

    /**
     * Recognizes WhatsApp Voice Notes / Video Notes weekly folders formatted as YYYYWW (e.g. 202643..202650).
     */
    fun isWeeklySubfolderName(name: String): Boolean {
        val match = WEEKLY_FOLDER_REGEX.matchEntire(name.trim()) ?: return false
        val year = match.groupValues[1].toIntOrNull() ?: return false
        val week = match.groupValues[2].toIntOrNull() ?: return false
        return year in 2000..2100 && week in 1..53
    }

    fun shouldSkipSubfolder(name: String, rules: SafScanRules): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.startsWith(".")) return true
        val lower = trimmed.lowercase()
        if (lower in IGNORED_SUBFOLDER_NAMES) return true
        if (rules.skipSentSubfolders && lower in SENT_SUBFOLDER_NAMES) return true
        return false
    }

    /**
     * Detects if a directory's children represent a WhatsApp/Media container (containing folders like
     * WhatsApp Images, WhatsApp Video, WhatsApp Voice Notes, etc.) so we apply the strict 6-folder allowlist.
     */
    fun isWhatsAppMediaContainer(parentDocId: String, childDirs: List<SafSubDirEntry>): Boolean {
        val normalizedId = parentDocId.lowercase().trimEnd('/')
        if (normalizedId.endsWith("/whatsapp/media") || normalizedId.endsWith("/whatsapp business/media")) {
            return true
        }
        val matchCount = childDirs.count { it.name.trim().lowercase() in WHATSAPP_ALL_CHAT_MEDIA_FOLDERS }
        return matchCount >= 2
    }

    /**
     * Detects if a directory is one level above Media (e.g., com.whatsapp/WhatsApp or WhatsApp Business)
     * so we step cleanly into Media and ignore Backups/Databases.
     */
    fun isWhatsAppAppRootContainer(parentDocId: String, childDirs: List<SafSubDirEntry>): Boolean {
        val normalizedId = parentDocId.lowercase().trimEnd('/')
        val hasMediaChild = childDirs.any { it.name.trim().equals("media", ignoreCase = true) }
        if (!hasMediaChild) return false
        return normalizedId.endsWith("/whatsapp") ||
            normalizedId.endsWith("/whatsapp business") ||
            normalizedId.endsWith("primary:whatsapp") ||
            normalizedId.endsWith("primary:whatsapp business") ||
            childDirs.any { it.name.trim().equals("databases", ignoreCase = true) }
    }

    private fun isAllowedWhatsAppChatFolder(folderName: String, rules: SafScanRules): Boolean {
        val lower = folderName.trim().lowercase()
        return when (lower) {
            in WHATSAPP_IMAGE_FOLDERS -> rules.includeImages
            in WHATSAPP_VIDEO_FOLDERS -> rules.includeVideos
            in WHATSAPP_AUDIO_FOLDERS -> rules.includeAudio
            in WHATSAPP_DOC_FOLDERS -> rules.includeDocuments
            else -> false
        }
    }

    /**
     * Orders and prunes subdirectories so:
     * 1. Top-level WhatsApp/Media roots ONLY scan the 6 real chat folders (pruned by enabled Type Limits)
     *    and never open Stickers, Profile Photos, WallPaper, GIFs, or AI Media.
     * 2. Top-level WhatsApp roots step cleanly into Media and skip Databases/Backups.
     * 3. Incoming Private/ subfolders are ALWAYS included while outgoing Sent/ is skipped if enabled.
     * 4. Weekly YYYYWW voice-note folders are scanned newest-first without stalling on old weeks.
     */
    fun selectSubfoldersToScan(
        subDirs: List<SafSubDirEntry>,
        minModifiedCutoff: Long,
        rules: SafScanRules,
        parentDocId: String = ""
    ): List<SafSubDirEntry> {
        if (subDirs.isEmpty()) return emptyList()

        // Case 1: User picked WhatsApp app root (one level above Media) -> only enter Media
        if (isWhatsAppAppRootContainer(parentDocId, subDirs)) {
            return subDirs.filter { it.name.trim().equals("media", ignoreCase = true) }
        }

        // Case 2: User picked WhatsApp/Media (or WA Business/Media) -> strict 6-folder allowlist + type pruning
        if (isWhatsAppMediaContainer(parentDocId, subDirs)) {
            return subDirs
                .filter { isAllowedWhatsAppChatFolder(it.name, rules) }
                .sortedByDescending { it.lastModified }
        }

        val eligible = subDirs.filterNot { shouldSkipSubfolder(it.name, rules) }
        if (eligible.isEmpty()) return emptyList()

        val weekly = eligible.filter { isWeeklySubfolderName(it.name) }
        val regular = eligible.filterNot { isWeeklySubfolderName(it.name) }

        val selectedWeekly = if (weekly.isNotEmpty()) {
            // Sort newest week first: 202650, 202649, 202648...
            val newestFirst = weekly.sortedWith(
                compareByDescending<SafSubDirEntry> { it.name.trim().toIntOrNull() ?: 0 }
                    .thenByDescending { it.lastModified }
            )
            if (minModifiedCutoff > 0L) {
                val alwaysInclude = newestFirst.take(WEEKLY_FOLDERS_INCREMENTAL_ALWAYS_KEEP)
                val recentlyTouched = newestFirst
                    .drop(WEEKLY_FOLDERS_INCREMENTAL_ALWAYS_KEEP)
                    .filter { it.lastModified <= 0L || it.lastModified >= minModifiedCutoff }
                alwaysInclude + recentlyTouched
            } else {
                newestFirst.take(WEEKLY_FOLDERS_INITIAL_SCAN_LIMIT)
            }
        } else {
            emptyList()
        }

        // Prioritize incoming Private/ subfolders alongside newest regular folders
        val sortedRegular = regular.sortedByDescending { it.lastModified }
        return selectedWeekly + sortedRegular
    }
}

class SafMediaSyncEngine(
    private val context: Context,
    private val dao: EchoVaultDao,
    private val fileManager: VaultFileManager,
    private val preferences: VaultPreferences
) {
    companion object {
        private val syncMutex = Mutex()

        // Depth 3 covers WhatsApp -> Media -> WhatsApp Images -> Private and WhatsApp -> Media -> Voice Notes -> 202650
        private const val MAX_SCAN_DEPTH = 3
        private const val MAX_METADATA_ENTRIES_PER_FOLDER = 10_000
        private const val INCREMENTAL_OVERLAP_MS = 120_000L
        private const val FRESH_FILE_STABILITY_WINDOW_MS = 2_500L
        private const val FRESH_FILE_SIZE_THRESHOLD_BYTES = 256L * 1024L
        private const val STABILITY_RECHECK_DELAY_MS = 350L

        private val CHILD_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )
    }

    suspend fun syncAllEnabledFolders(): SafScanResult = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val folders = dao.getEnabledWatchedFolders()
            if (folders.isEmpty()) return@withContext SafScanResult(0, 0, 0)

            val rules = preferences.getSettings().safScanRules
            val maxPerFolder = rules.maxFilesPerScan.coerceIn(10, 1000)

            // Batch-load known & dismissed origin URIs once per sync pass (eliminates N+1 queries)
            val existingOriginUris = dao.getAllMediaOriginUris().toHashSet()
            val dismissedOriginUris = dao.getAllDismissedOriginUris().toHashSet()

            var totalAdded = 0
            var totalSkippedByRules = 0
            var scannedCount = 0

            for (folder in folders) {
                currentCoroutineContext().ensureActive()
                val treeUri = runCatching { Uri.parse(folder.treeUri) }.getOrNull() ?: continue
                val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                    ?: continue
                val friendlyRootLabel = SafFolderPathHelper.formatFriendlyFolderName(
                    treeUriString = folder.treeUri,
                    fallbackName = folder.displayName
                )

                val scanStartedAt = System.currentTimeMillis()
                val minModifiedCutoff = if (folder.lastScannedAt > INCREMENTAL_OVERLAP_MS) {
                    folder.lastScannedAt - INCREMENTAL_OVERLAP_MS
                } else {
                    0L
                }

                val collected = mutableListOf<SafFileCandidate>()
                val skippedCounter = intArrayOf(0)
                val rootReadable = collectFilesViaCursor(
                    treeUri = treeUri,
                    parentDocId = rootDocId,
                    currentFolderLabel = friendlyRootLabel,
                    depth = 0,
                    minModifiedCutoff = minModifiedCutoff,
                    rules = rules,
                    softCandidateCap = (maxPerFolder * 3).coerceAtMost(MAX_METADATA_ENTRIES_PER_FOLDER),
                    out = collected,
                    skippedByRulesOut = skippedCounter
                )
                if (!rootReadable) continue

                scannedCount++
                totalSkippedByRules += skippedCounter[0]

                // Snapshot newest files first; apply maxPerFolder cap to NEWLY backed-up files
                // so already-archived or dismissed entries never starve older eligible files.
                val candidates = collected.sortedByDescending { it.lastModified }

                var addedForFolder = 0
                for (doc in candidates) {
                    currentCoroutineContext().ensureActive()
                    if (addedForFolder >= maxPerFolder) break

                    val originKey = doc.uri.toString()
                    if (originKey in existingOriginUris) continue
                    if (originKey in dismissedOriginUris) continue

                    // If a large file was modified just moments ago, make sure the app finished writing it
                    // before copying; otherwise defer it to the next staggered follow-up pass.
                    if (isActivelyGrowingFile(doc)) continue

                    val maxAllowedBytes = if (doc.mimeType.startsWith("video/")) {
                        rules.maxVideoSizeBytes
                    } else {
                        rules.maxFileSizeBytes
                    }

                    val copied = try {
                        context.contentResolver.openInputStream(doc.uri)?.use { stream ->
                            fileManager.copyStreamToMediaVault(
                                inputStream = stream,
                                suggestedName = doc.name,
                                uniqueSeed = "$originKey|${doc.lastModified}",
                                maxBytes = maxAllowedBytes
                            )
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        null
                    } ?: continue

                    if (copied.second <= 0L) {
                        if (dao.isPathUnreferenced(copied.first)) {
                            fileManager.deleteFileQuietly(copied.first)
                        }
                        continue
                    }

                    val inserted = try {
                        dao.insertMediaAsset(
                            MediaAssetEntity(
                                source = MediaAssetEntity.SOURCE_SAF_BACKUP,
                                originUri = originKey,
                                vaultFilePath = copied.first,
                                mimeType = doc.mimeType,
                                fileName = doc.name.ifBlank { copied.first.substringAfterLast('/') },
                                sizeBytes = copied.second,
                                conversationId = null,
                                appName = null,
                                folderName = doc.labelFolderName,
                                capturedAt = doc.lastModified.takeIf { it > 0L } ?: System.currentTimeMillis()
                            )
                        )
                    } catch (ce: CancellationException) {
                        if (dao.isPathUnreferenced(copied.first)) {
                            fileManager.deleteFileQuietly(copied.first)
                        }
                        throw ce
                    } catch (_: Throwable) {
                        if (dao.isPathUnreferenced(copied.first)) {
                            fileManager.deleteFileQuietly(copied.first)
                        }
                        -1L
                    }

                    if (inserted != -1L) {
                        existingOriginUris.add(originKey)
                        addedForFolder++
                        totalAdded++
                    } else {
                        existingOriginUris.add(originKey)
                        if (dao.isPathUnreferenced(copied.first)) {
                            fileManager.deleteFileQuietly(copied.first)
                        }
                    }
                }

                dao.recordFolderScan(
                    treeUri = folder.treeUri,
                    timestamp = scanStartedAt,
                    addedCount = addedForFolder
                )
            }

            SafScanResult(
                foldersScanned = scannedCount,
                filesBackedUp = totalAdded,
                skippedByRules = totalSkippedByRules
            )
        }
    }

    private fun collectFilesViaCursor(
        treeUri: Uri,
        parentDocId: String,
        currentFolderLabel: String,
        depth: Int,
        minModifiedCutoff: Long,
        rules: SafScanRules,
        softCandidateCap: Int,
        out: MutableList<SafFileCandidate>,
        skippedByRulesOut: IntArray
    ): Boolean {
        if (depth > MAX_SCAN_DEPTH || out.size >= MAX_METADATA_ENTRIES_PER_FOLDER) return true

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val rawSubDirs = mutableListOf<SafSubDirEntry>()

        val queried = runCatching {
            context.contentResolver.query(childrenUri, CHILD_PROJECTION, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                if (idIdx < 0) return@use false

                while (cursor.moveToNext() && out.size < MAX_METADATA_ENTRIES_PER_FOLDER) {
                    val docId = cursor.getString(idIdx) ?: continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    if (name.startsWith(".")) continue

                    val lastModified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val rawMime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""

                    if (rawMime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < MAX_SCAN_DEPTH) {
                            rawSubDirs.add(SafSubDirEntry(docId = docId, name = name, lastModified = lastModified))
                        }
                        continue
                    }

                    if (SafSyncLogic.isTemporaryOrPartialFileName(name)) continue

                    if (minModifiedCutoff > 0L && lastModified > 0L && lastModified < minModifiedCutoff) {
                        continue
                    }

                    val mime = SafSyncLogic.resolveMimeType(rawMime, name)
                    val sizeBytes = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L

                    when (SafSyncLogic.evaluateFile(mime, sizeBytes, rules)) {
                        SafFilterDecision.ACCEPT -> {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            out.add(
                                SafFileCandidate(
                                    uri = docUri,
                                    name = name.ifBlank { "media_file" },
                                    mimeType = mime,
                                    lastModified = lastModified,
                                    sizeBytes = sizeBytes,
                                    labelFolderName = currentFolderLabel
                                )
                            )
                        }
                        SafFilterDecision.TYPE_DISABLED,
                        SafFilterDecision.BELOW_MIN_SIZE,
                        SafFilterDecision.ABOVE_MAX_SIZE -> {
                            if (sizeBytes > 0L) {
                                skippedByRulesOut[0]++
                            }
                        }
                        SafFilterDecision.UNSUPPORTED_TYPE -> Unit
                    }
                }
                true
            } ?: false
        }.getOrDefault(false)

        if (!queried && depth == 0) return false

        val orderedSubDirs = SafSyncLogic.selectSubfoldersToScan(
            subDirs = rawSubDirs,
            minModifiedCutoff = minModifiedCutoff,
            rules = rules,
            parentDocId = parentDocId
        )
        val hasWeeklyFolders = orderedSubDirs.any { SafSyncLogic.isWeeklySubfolderName(it.name) }

        for (childDir in orderedSubDirs) {
            if (out.size >= MAX_METADATA_ENTRIES_PER_FOLDER) break
            // For weekly WhatsApp Voice Notes archives on initial scan, stop once we already have
            // enough newest voice notes from the latest weeks.
            if (hasWeeklyFolders && minModifiedCutoff == 0L && out.size >= softCandidateCap) break

            val nextLabel = when {
                SafSyncLogic.isWeeklySubfolderName(childDir.name) -> currentFolderLabel
                childDir.name.equals("private", ignoreCase = true) -> {
                    if (currentFolderLabel.endsWith("Private", ignoreCase = true)) {
                        currentFolderLabel
                    } else {
                        "$currentFolderLabel › Private"
                    }
                }
                childDir.name.equals("media", ignoreCase = true) -> currentFolderLabel
                else -> SafFolderPathHelper.formatFriendlySubfolderName(childDir.name, currentFolderLabel)
            }

            collectFilesViaCursor(
                treeUri = treeUri,
                parentDocId = childDir.docId,
                currentFolderLabel = nextLabel,
                depth = depth + 1,
                minModifiedCutoff = minModifiedCutoff,
                rules = rules,
                softCandidateCap = softCandidateCap,
                out = out,
                skippedByRulesOut = skippedByRulesOut
            )
        }
        return true
    }

    private suspend fun isActivelyGrowingFile(doc: SafFileCandidate): Boolean {
        val ageMs = System.currentTimeMillis() - doc.lastModified
        if (doc.lastModified <= 0L || ageMs > FRESH_FILE_STABILITY_WINDOW_MS) return false
        if (doc.sizeBytes < FRESH_FILE_SIZE_THRESHOLD_BYTES) return false

        delay(STABILITY_RECHECK_DELAY_MS)
        val latestSize = queryDocumentSize(doc.uri) ?: return false
        return latestSize != doc.sizeBytes || latestSize <= 0L
    }

    private fun queryDocumentSize(docUri: Uri): Long? {
        return runCatching {
            val proj = arrayOf(DocumentsContract.Document.COLUMN_SIZE)
            context.contentResolver.query(docUri, proj, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        }.getOrNull()
    }
}
