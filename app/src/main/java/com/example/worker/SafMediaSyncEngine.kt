package com.example.worker

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.data.local.EchoVaultDao
import com.example.data.local.MediaAssetEntity
import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SafScanResult(
    val foldersScanned: Int,
    val filesBackedUp: Int
)

private data class SafFileCandidate(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val lastModified: Long,
    val sizeBytes: Long
)

class SafMediaSyncEngine(
    private val context: Context,
    private val dao: EchoVaultDao,
    private val fileManager: VaultFileManager
) {
    companion object {
        private val syncMutex = Mutex()

        private const val MAX_FILE_SIZE_BYTES = 35L * 1024L * 1024L
        private const val MAX_SCAN_DEPTH = 2
        private const val MAX_FILES_PER_FOLDER_SCAN = 120
        private const val MAX_METADATA_ENTRIES_PER_FOLDER = 10_000
        private const val INCREMENTAL_OVERLAP_MS = 60_000L

        private val SUPPORTED_MIME_PREFIXES = listOf("image/", "video/", "audio/")
        private val SUPPORTED_DOC_MIMES = setOf("application/pdf")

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
            if (folders.isEmpty()) return@withContext SafScanResult(0, 0)

            var totalAdded = 0
            var scannedCount = 0

            for (folder in folders) {
                val treeUri = runCatching { Uri.parse(folder.treeUri) }.getOrNull() ?: continue
                val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                    ?: continue

                val scanStartedAt = System.currentTimeMillis()
                val minModifiedCutoff = if (folder.lastScannedAt > INCREMENTAL_OVERLAP_MS) {
                    folder.lastScannedAt - INCREMENTAL_OVERLAP_MS
                } else {
                    0L
                }

                val collected = mutableListOf<SafFileCandidate>()
                val rootReadable = collectFilesViaCursor(
                    treeUri = treeUri,
                    parentDocId = rootDocId,
                    depth = 0,
                    minModifiedCutoff = minModifiedCutoff,
                    out = collected
                )
                if (!rootReadable) continue

                scannedCount++

                // Snapshot newest files first so recent attachments are preserved before deletion
                val candidates = collected
                    .sortedByDescending { it.lastModified }
                    .take(MAX_FILES_PER_FOLDER_SCAN)

                var addedForFolder = 0
                for (doc in candidates) {
                    val originKey = doc.uri.toString()
                    if (dao.getMediaByOriginUri(originKey) != null) continue
                    if (dao.isMediaDismissed(originKey)) continue

                    val copied = runCatching {
                        context.contentResolver.openInputStream(doc.uri)?.use { stream ->
                            fileManager.copyStreamToMediaVault(
                                inputStream = stream,
                                suggestedName = doc.name,
                                uniqueSeed = "$originKey|${doc.lastModified}"
                            )
                        }
                    }.getOrNull() ?: continue

                    val inserted = dao.insertMediaAsset(
                        MediaAssetEntity(
                            source = MediaAssetEntity.SOURCE_SAF_BACKUP,
                            originUri = originKey,
                            vaultFilePath = copied.first,
                            mimeType = doc.mimeType,
                            fileName = doc.name.ifBlank { copied.first.substringAfterLast('/') },
                            sizeBytes = copied.second,
                            conversationId = null,
                            appName = null,
                            folderName = folder.displayName,
                            capturedAt = doc.lastModified.takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    )
                    if (inserted != -1L) {
                        addedForFolder++
                        totalAdded++
                    }
                }

                dao.recordFolderScan(
                    treeUri = folder.treeUri,
                    timestamp = scanStartedAt,
                    addedCount = addedForFolder
                )
            }

            SafScanResult(foldersScanned = scannedCount, filesBackedUp = totalAdded)
        }
    }

    private fun collectFilesViaCursor(
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        minModifiedCutoff: Long,
        out: MutableList<SafFileCandidate>
    ): Boolean {
        if (depth > MAX_SCAN_DEPTH || out.size >= MAX_METADATA_ENTRIES_PER_FOLDER) return true

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val subDirs = mutableListOf<String>()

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

                    val rawMime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    if (rawMime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < MAX_SCAN_DEPTH) {
                            subDirs.add(docId)
                        }
                        continue
                    }

                    val mime = rawMime.ifBlank { guessMimeFromName(name) }
                    if (!isSupportedMime(mime)) continue

                    val lastModified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    if (minModifiedCutoff > 0L && lastModified > 0L && lastModified < minModifiedCutoff) {
                        continue
                    }

                    val sizeBytes = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    if (sizeBytes <= 0L || sizeBytes > MAX_FILE_SIZE_BYTES) continue

                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    out.add(
                        SafFileCandidate(
                            uri = docUri,
                            name = name.ifBlank { "media_file" },
                            mimeType = mime,
                            lastModified = lastModified,
                            sizeBytes = sizeBytes
                        )
                    )
                }
                true
            } ?: false
        }.getOrDefault(false)

        if (!queried && depth == 0) return false

        for (childDirId in subDirs) {
            if (out.size >= MAX_METADATA_ENTRIES_PER_FOLDER) break
            collectFilesViaCursor(
                treeUri = treeUri,
                parentDocId = childDirId,
                depth = depth + 1,
                minModifiedCutoff = minModifiedCutoff,
                out = out
            )
        }
        return true
    }

    private fun isSupportedMime(mime: String): Boolean {
        val lower = mime.lowercase()
        return SUPPORTED_MIME_PREFIXES.any { lower.startsWith(it) } || lower in SUPPORTED_DOC_MIMES
    }

    private fun guessMimeFromName(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp4", "mkv", "mov" -> "video/mp4"
            "opus", "ogg", "m4a", "mp3", "aac", "wav" -> "audio/ogg"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }
}
