package com.example.worker

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.EchoVaultDao
import com.example.data.local.MediaAssetEntity
import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SafScanResult(
    val foldersScanned: Int,
    val filesBackedUp: Int
)

class SafMediaSyncEngine(
    private val context: Context,
    private val dao: EchoVaultDao,
    private val fileManager: VaultFileManager
) {
    companion object {
        private const val MAX_FILE_SIZE_BYTES = 35L * 1024L * 1024L
        private const val MAX_SCAN_DEPTH = 2
        private const val MAX_FILES_PER_FOLDER_SCAN = 120

        private val SUPPORTED_MIME_PREFIXES = listOf("image/", "video/", "audio/")
        private val SUPPORTED_DOC_MIMES = setOf("application/pdf")
    }

    suspend fun syncAllEnabledFolders(): SafScanResult = withContext(Dispatchers.IO) {
        val folders = dao.getEnabledWatchedFolders()
        if (folders.isEmpty()) return@withContext SafScanResult(0, 0)

        var totalAdded = 0
        var scannedCount = 0

        for (folder in folders) {
            val treeUri = runCatching { Uri.parse(folder.treeUri) }.getOrNull() ?: continue
            val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: continue
            if (!rootDoc.exists() || !rootDoc.canRead()) continue

            scannedCount++
            val collected = mutableListOf<DocumentFile>()
            collectFiles(rootDoc, depth = 0, out = collected)

            // Snapshot newest files first so recent attachments are preserved before deletion
            val candidates = collected
                .sortedByDescending { it.lastModified() }
                .take(MAX_FILES_PER_FOLDER_SCAN)

            var addedForFolder = 0
            for (doc in candidates) {
                val originKey = doc.uri.toString()
                if (dao.getMediaByOriginUri(originKey) != null) continue

                val mime = doc.type ?: guessMimeFromName(doc.name.orEmpty())
                if (!isSupportedMime(mime)) continue

                val length = doc.length()
                if (length <= 0L || length > MAX_FILE_SIZE_BYTES) continue

                val copied = runCatching {
                    context.contentResolver.openInputStream(doc.uri)?.use { stream ->
                        fileManager.copyStreamToMediaVault(
                            inputStream = stream,
                            suggestedName = doc.name ?: "media_file",
                            uniqueSeed = "$originKey|${doc.lastModified()}"
                        )
                    }
                }.getOrNull() ?: continue

                val inserted = dao.insertMediaAsset(
                    MediaAssetEntity(
                        source = MediaAssetEntity.SOURCE_SAF_BACKUP,
                        originUri = originKey,
                        vaultFilePath = copied.first,
                        mimeType = mime,
                        fileName = doc.name ?: copied.first.substringAfterLast('/'),
                        sizeBytes = copied.second,
                        conversationId = null,
                        appName = null,
                        folderName = folder.displayName,
                        capturedAt = doc.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
                if (inserted != -1L) {
                    addedForFolder++
                    totalAdded++
                }
            }

            dao.recordFolderScan(
                treeUri = folder.treeUri,
                timestamp = System.currentTimeMillis(),
                addedCount = addedForFolder
            )
        }

        SafScanResult(foldersScanned = scannedCount, filesBackedUp = totalAdded)
    }

    private fun collectFiles(dir: DocumentFile, depth: Int, out: MutableList<DocumentFile>) {
        if (depth > MAX_SCAN_DEPTH || out.size >= MAX_FILES_PER_FOLDER_SCAN * 3) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            val name = child.name.orEmpty()
            if (name.startsWith(".")) continue
            if (child.isDirectory) {
                collectFiles(child, depth + 1, out)
            } else if (child.isFile) {
                out.add(child)
            }
        }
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
