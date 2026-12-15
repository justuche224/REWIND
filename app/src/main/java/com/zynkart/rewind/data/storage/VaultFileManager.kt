package com.zynkart.rewind.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.zynkart.rewind.data.local.EchoVaultDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest

data class VaultStorageStats(
    val databaseBytes: Long = 0L,
    val avatarsBytes: Long = 0L,
    val previewsBytes: Long = 0L,
    val safMediaBytes: Long = 0L
) {
    val totalBytes: Long
        get() = databaseBytes + avatarsBytes + previewsBytes + safMediaBytes
}

class VaultFileManager(private val context: Context) {

    private val avatarsDir: File
        get() = File(context.filesDir, "avatars").apply { if (!exists()) mkdirs() }

    private val previewsDir: File
        get() = File(context.filesDir, "previews").apply { if (!exists()) mkdirs() }

    private val mediaVaultDir: File
        get() = File(context.filesDir, "media_vault").apply { if (!exists()) mkdirs() }

    suspend fun saveAvatarBitmap(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        saveCompressedBitmap(
            bitmap = bitmap,
            targetDir = avatarsDir,
            maxDimension = 192,
            quality = 82,
            prefix = "av"
        )
    }

    suspend fun savePreviewBitmap(bitmap: Bitmap): Pair<String, Long>? = withContext(Dispatchers.IO) {
        val path = saveCompressedBitmap(
            bitmap = bitmap,
            targetDir = previewsDir,
            maxDimension = 1080,
            quality = 85,
            prefix = "pv"
        ) ?: return@withContext null
        val file = File(path)
        path to file.length()
    }

    suspend fun copyStreamToMediaVault(
        inputStream: InputStream,
        suggestedName: String,
        uniqueSeed: String,
        maxBytes: Long = Long.MAX_VALUE
    ): Pair<String, Long>? = withContext(Dispatchers.IO) {
        val safeExt = suggestedName.substringAfterLast('.', "").lowercase()
            .filter { it.isLetterOrDigit() }
            .take(8)
            .ifBlank { "bin" }
        val hash = sha256Short("$uniqueSeed|$suggestedName")
        val destFile = File(mediaVaultDir, "saf_${hash}.$safeExt")
        if (destFile.exists() && destFile.length() > 0L) {
            return@withContext if (destFile.length() <= maxBytes) {
                destFile.absolutePath to destFile.length()
            } else {
                null
            }
        }

        val tempFile = runCatching {
            File.createTempFile("saf_${hash}_", ".tmp", mediaVaultDir)
        }.getOrNull() ?: return@withContext null

        try {
            var totalWritten = 0L
            val buffer = ByteArray(16 * 1024)
            FileOutputStream(tempFile).use { output ->
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read <= 0) break
                    totalWritten += read
                    if (totalWritten > maxBytes) {
                        return@withContext null
                    }
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
            if (totalWritten <= 0L) return@withContext null

            if (destFile.exists() && destFile.length() > 0L) {
                return@withContext destFile.absolutePath to destFile.length()
            }
            if (tempFile.renameTo(destFile)) {
                destFile.absolutePath to destFile.length()
            } else {
                // Fallback if rename fails due to race: verify if another thread finished destFile
                if (destFile.exists() && destFile.length() > 0L) {
                    destFile.absolutePath to destFile.length()
                } else {
                    null
                }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            if (tempFile.exists()) {
                runCatching { tempFile.delete() }
            }
        }
    }

    private fun saveCompressedBitmap(
        bitmap: Bitmap,
        targetDir: File,
        maxDimension: Int,
        quality: Int,
        prefix: String
    ): String? {
        return runCatching {
            val scaled = scaleBitmapIfNeeded(bitmap, maxDimension)
            val baos = ByteArrayOutputStream()
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            val compressedOk = scaled.compress(format, quality, baos)
            val bytes = baos.toByteArray()
            if (scaled !== bitmap) {
                scaled.recycle()
            }
            if (!compressedOk || bytes.isEmpty()) return@runCatching null

            val hash = sha256Short(bytes)
            val file = File(targetDir, "${prefix}_$hash.webp")
            if (file.exists() && file.length() > 0L) {
                return@runCatching file.absolutePath
            }
            val tempFile = File.createTempFile("${prefix}_${hash}_", ".tmp", targetDir)
            try {
                FileOutputStream(tempFile).use {
                    it.write(bytes)
                    it.flush()
                }
                if (tempFile.renameTo(file) || (file.exists() && file.length() > 0L)) {
                    file.absolutePath
                } else {
                    null
                }
            } finally {
                if (tempFile.exists()) {
                    runCatching { tempFile.delete() }
                }
            }
        }.getOrNull()
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    suspend fun pruneUnreferencedAvatars(referencedPaths: Set<String>) = withContext(Dispatchers.IO) {
        val staleCutoff = System.currentTimeMillis() - 60_000L
        avatarsDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".tmp")) {
                if (file.lastModified() < staleCutoff) runCatching { file.delete() }
            } else if (file.absolutePath !in referencedPaths) {
                runCatching { file.delete() }
            }
        }
        // Also sweep abandoned .tmp files in previews and media_vault
        listOf(previewsDir, mediaVaultDir).forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".tmp") && file.lastModified() < staleCutoff) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    suspend fun wipeAllVaultFiles() = withContext(Dispatchers.IO) {
        listOf(avatarsDir, previewsDir, mediaVaultDir).forEach { dir ->
            runCatching {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    suspend fun computeStorageStats(): VaultStorageStats = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath(EchoVaultDatabase.DATABASE_NAME)
        val dbWal = File(dbFile.path + "-wal")
        val dbShm = File(dbFile.path + "-shm")
        val dbBytes = (if (dbFile.exists()) dbFile.length() else 0L) +
            (if (dbWal.exists()) dbWal.length() else 0L) +
            (if (dbShm.exists()) dbShm.length() else 0L)

        VaultStorageStats(
            databaseBytes = dbBytes,
            avatarsBytes = folderSize(avatarsDir),
            previewsBytes = folderSize(previewsDir),
            safMediaBytes = folderSize(mediaVaultDir)
        )
    }

    fun getShareUri(filePath: String): Uri? {
        val file = File(filePath)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }.getOrNull()
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.listFiles()?.sumOf {
            if (it.isFile && !it.name.endsWith(".tmp")) it.length() else 0L
        } ?: 0L
    }

    private fun sha256Short(input: String): String = sha256Short(input.toByteArray())

    private fun sha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }
}
