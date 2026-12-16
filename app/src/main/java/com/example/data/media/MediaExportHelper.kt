package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MediaExportHelper {

    suspend fun saveMp4ToGallery(
        context: Context,
        sourceFile: File,
        displayTitle: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("Exported video file not found."))
        }

        val safeName = displayTitle
            .replace(Regex("[^a-zA-Z0-9\\u1000-\\u109F_-]+"), "_")
            .trim('_')
            .ifBlank { "hma_recap_${System.currentTimeMillis()}" }
        val fileName = "${safeName}_${System.currentTimeMillis()}.mp4"

        return@withContext runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/HMA AI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val itemUri = resolver.insert(collection, values)
                    ?: error("Unable to create MediaStore video entry.")

                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Unable to write to Gallery output stream.")

                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                itemUri
            } else {
                val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    ?: context.filesDir
                val targetFile = File(moviesDir, fileName)
                sourceFile.inputStream().use { input ->
                    targetFile.outputStream().use { out -> input.copyTo(out) }
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(targetFile.absolutePath),
                    arrayOf("video/mp4"),
                    null
                )
                Uri.fromFile(targetFile)
            }
        }
    }

    fun shareExportedMp4(
        context: Context,
        file: File,
        shareTitle: String
    ): Result<Unit> = runCatching {
        if (!file.exists()) error("Exported video file does not exist.")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, shareTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    suspend fun extractMp4Thumbnail(
        context: Context,
        mp4File: File
    ): String? = withContext(Dispatchers.IO) {
        if (!mp4File.exists() || mp4File.length() == 0L) return@withContext null
        val retriever = android.media.MediaMetadataRetriever()
        return@withContext try {
            retriever.setDataSource(mp4File.absolutePath)
            val bitmap = retriever.getFrameAtTime(
                500_000L,
                android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: retriever.frameAtTime
            if (bitmap != null) {
                val thumbDir = File(context.filesDir, "exported_videos").apply { mkdirs() }
                val thumbFile = File(thumbDir, "thumb_${mp4File.nameWithoutExtension}.jpg")
                thumbFile.outputStream().use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
                }
                bitmap.recycle()
                thumbFile.absolutePath
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
