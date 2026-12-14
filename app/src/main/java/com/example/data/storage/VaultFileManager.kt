package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.data.local.EchoVaultDatabase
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
        uniqueSeed: String
    ): Pair<String, Long>? = withContext(Dispatchers.IO) {
        runCatching {
            val safeExt = suggestedName.substringAfterLast('.', "").lowercase()
                .filter { it.isLetterOrDigit() }
                .take(8)
                .ifBlank { "bin" }
            val hash = sha256Short("$uniqueSeed|$suggestedName")
            val destFile = File(mediaVaultDir, "saf_${hash}.$safeExt")
            if (!destFile.exists() || destFile.length() == 0L) {
                FileOutputStream(destFile).use { output ->
                    inputStream.copyTo(output, bufferSize = 16 * 1024)
                }
            }
            destFile.absolutePath to destFile.length()
        }.getOrNull()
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
            scaled.compress(format, quality, baos)
            val bytes = baos.toByteArray()
            if (scaled !== bitmap) {
                scaled.recycle()
            }
            val hash = sha256Short(bytes)
            val file = File(targetDir, "${prefix}_$hash.webp")
            if (!file.exists()) {
                FileOutputStream(file).use { it.write(bytes) }
            }
            file.absolutePath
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
        avatarsDir.listFiles()?.forEach { file ->
            if (file.absolutePath !in referencedPaths) {
                file.delete()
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
        return dir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
    }

    private fun sha256Short(input: String): String = sha256Short(input.toByteArray())

    private fun sha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }
}
