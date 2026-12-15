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
)

object MediaFolderProbe {
    private val childProjection = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_LAST_MODIFIED,
    )

    suspend fun probe(context: Context, treeUri: Uri, maxFiles: Int = 2000): MediaProbeResult =
        withContext(Dispatchers.IO) {
            val folders = ArrayDeque<String>()
            folders.addLast(DocumentsContract.getTreeDocumentId(treeUri))
            var mediaCount = 0
            var latestMediaId: String? = null
            var latestModified = Long.MIN_VALUE

            while (folders.isNotEmpty() && mediaCount < maxFiles) {
                ensureActive()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri,
                    folders.removeFirst(),
                )
                val childFolders = mutableListOf<String>()
                var folderMediaCount = 0
                var folderLatestId = latestMediaId
                var folderLatestModified = latestModified
                try {
                    context.contentResolver.query(childrenUri, childProjection, null, null, null)
                        ?.use { cursor ->
                            val idIndex = cursor.getColumnIndex(Document.COLUMN_DOCUMENT_ID)
                            val mimeIndex = cursor.getColumnIndex(Document.COLUMN_MIME_TYPE)
                            val nameIndex = cursor.getColumnIndex(Document.COLUMN_DISPLAY_NAME)
                            val modifiedIndex = cursor.getColumnIndex(Document.COLUMN_LAST_MODIFIED)
                            if (idIndex < 0 || mimeIndex < 0) return@use

                            while (folderMediaCount < maxFiles - mediaCount && cursor.moveToNext()) {
                                ensureActive()
                                val id = cursor.getString(idIndex) ?: continue
                                val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty() else ""
                                if (name.startsWith(".")) continue

                                val mimeType = cursor.getString(mimeIndex).orEmpty()
                                if (mimeType == Document.MIME_TYPE_DIR) {
                                    if (name != "Sent") childFolders.add(id)
                                    continue
                                }
                                if (!mimeType.startsWith("image/") && !mimeType.startsWith("video/")) continue

                                folderMediaCount++
                                val modified = if (modifiedIndex >= 0 && !cursor.isNull(modifiedIndex)) {
                                    cursor.getLong(modifiedIndex)
                                } else {
                                    0L
                                }
                                if (folderLatestId == null || modified > folderLatestModified) {
                                    folderLatestId = id
                                    folderLatestModified = modified
                                }
                            }
                        }
                } catch (_: SecurityException) {
                    continue
                }
                folders.addAll(childFolders)
                mediaCount += folderMediaCount
                latestMediaId = folderLatestId
                latestModified = folderLatestModified
            }

            MediaProbeResult(
                mediaCount = mediaCount,
                latestMediaUri = latestMediaId?.let { DocumentsContract.buildDocumentUriUsingTree(treeUri, it) },
                countIsCapped = mediaCount >= maxFiles,
            )
        }
}
