package com.zynkart.rewind.ui.screens.onboarding.flow

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class MediaProbeResult(
    val mediaCount: Int,
    val latestMediaUri: Uri?,
    val countIsCapped: Boolean,
    val readFailed: Boolean = false,
)

object MediaFolderProbe {
    private val childProjection = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_LAST_MODIFIED,
    )

    suspend fun probe(context: Context, treeUri: Uri, maxFiles: Int = 2000): MediaProbeResult {
        require(maxFiles >= 0)
        return withContext(Dispatchers.IO) {
            val folders = ArrayDeque<String>()
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val visited = hashSetOf(rootId)
            folders.addLast(rootId)
            var readFailed = false
            var mediaCount = 0
            var latestMediaId: String? = null
            var latestModified = Long.MIN_VALUE

            while (folders.isNotEmpty() && mediaCount < maxFiles) {
                ensureActive()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri,
                    folders.removeFirst(),
                )
                try {
                    val cursor = context.contentResolver.query(childrenUri, childProjection, null, null, null)
                    if (cursor == null) {
                        readFailed = true
                        continue
                    }
                    cursor.use {
                        val idIndex = cursor.getColumnIndex(Document.COLUMN_DOCUMENT_ID)
                        val mimeIndex = cursor.getColumnIndex(Document.COLUMN_MIME_TYPE)
                        if (idIndex < 0 || mimeIndex < 0) {
                            readFailed = true
                            return@use
                        }
                        val nameIndex = cursor.getColumnIndex(Document.COLUMN_DISPLAY_NAME)
                        val modifiedIndex = cursor.getColumnIndex(Document.COLUMN_LAST_MODIFIED)

                        while (mediaCount < maxFiles && cursor.moveToNext()) {
                            ensureActive()
                            val id = cursor.getString(idIndex) ?: continue
                            val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty() else ""
                            if (name.startsWith(".")) continue

                            val mimeType = cursor.getString(mimeIndex).orEmpty()
                            if (mimeType == Document.MIME_TYPE_DIR) {
                                if (name != "Sent" && visited.add(id)) folders.addLast(id)
                                continue
                            }
                            if (!mimeType.startsWith("image/") && !mimeType.startsWith("video/")) continue

                            mediaCount++
                            val modified = if (modifiedIndex >= 0 && !cursor.isNull(modifiedIndex)) {
                                cursor.getLong(modifiedIndex)
                            } else {
                                0L
                            }
                            if (latestMediaId == null || modified > latestModified) {
                                latestMediaId = id
                                latestModified = modified
                            }
                        }
                    }
                } catch (_: SecurityException) {
                    readFailed = true
                }
            }

            MediaProbeResult(
                mediaCount = mediaCount,
                latestMediaUri = latestMediaId?.let { DocumentsContract.buildDocumentUriUsingTree(treeUri, it) },
                countIsCapped = mediaCount >= maxFiles,
                readFailed = readFailed,
            )
        }
    }
}
