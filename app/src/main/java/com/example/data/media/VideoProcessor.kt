package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.example.ai.ChapterKeyframeBatch
import com.example.ai.VideoPayload
import com.example.data.model.RecapLength
import com.example.data.model.VideoIngestionMode
import com.example.data.model.VideoSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private const val MAX_DIRECT_VIDEO_BYTES = 18L * 1024L * 1024L
private const val MAX_DOWNLOAD_VIDEO_BYTES = 500L * 1024L * 1024L
private const val FILMSTRIP_FRAME_COUNT = 5
private const val AI_KEYFRAME_COUNT = 16
private const val CHAPTER_FRAMES_COUNT = 10
private const val MAX_FRAME_DIMENSION = 768
private const val CHAPTER_FRAME_DIMENSION = 640

data class DownloadedVideoResult(
    val file: File,
    val localUri: Uri,
    val platform: VideoLinkPlatform,
    val resolvedTitle: String?
)

class VideoProcessor(private val context: Context) {

    suspend fun downloadResolvedVideo(
        resolved: ResolvedVideoMedia,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): DownloadedVideoResult = withContext(Dispatchers.IO) {
        val downloadsDir = File(context.filesDir, "imported_videos").apply { mkdirs() }
        val safeBase = (resolved.title ?: "${resolved.platform.name.lowercase(Locale.US)}_video")
            .replace(Regex("[^a-zA-Z0-9\\u1000-\\u109F_-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "hma_video" }
        val outFile = File(downloadsDir, "${safeBase}_${System.currentTimeMillis()}.mp4")

        val url = URL(resolved.downloadUrl)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 18_000
            readTimeout = 35_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty(
                "User-Agent",
                resolved.extraHeaders["User-Agent"]
                    ?: "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
            )
            resolved.extraHeaders.forEach { (k, v) ->
                if (!k.equals("User-Agent", ignoreCase = true)) {
                    setRequestProperty(k, v)
                }
            }
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw VideoLinkResolutionException(
                    resolved.platform,
                    LinkFailureReason.NETWORK_ERROR,
                    "Download failed with HTTP $code."
                )
            }

            val contentType = connection.contentType.orEmpty().lowercase(Locale.US)
            if (contentType.contains("text/html")) {
                throw VideoLinkResolutionException(
                    resolved.platform,
                    LinkFailureReason.PRIVATE_OR_LOGIN_REQUIRED,
                    "Platform returned a web page instead of a playable video stream."
                )
            }

            val totalBytes = connection.contentLengthLong.coerceAtLeast(-1L)
            if (totalBytes > MAX_DOWNLOAD_VIDEO_BYTES) {
                throw VideoLinkResolutionException(
                    resolved.platform,
                    LinkFailureReason.FILE_TOO_LARGE,
                    "Remote video exceeds 500 MB download limit."
                )
            }

            var success = false
            try {
                connection.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var totalRead = 0L
                        var lastReported = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            totalRead += read
                            if (totalRead > MAX_DOWNLOAD_VIDEO_BYTES) {
                                throw VideoLinkResolutionException(
                                    resolved.platform,
                                    LinkFailureReason.FILE_TOO_LARGE,
                                    "Remote video exceeds 500 MB download limit."
                                )
                            }
                            output.write(buffer, 0, read)
                            if (totalRead - lastReported >= 64 * 1024L || read < buffer.size) {
                                lastReported = totalRead
                                onProgress(totalRead, totalBytes)
                            }
                        }
                    }
                }
                if (!outFile.exists() || outFile.length() < 4096L) {
                    throw VideoLinkResolutionException(
                        resolved.platform,
                        LinkFailureReason.UNSUPPORTED_OR_NOT_FOUND,
                        "Downloaded file was empty or invalid."
                    )
                }
                onProgress(outFile.length(), if (totalBytes > 0) totalBytes else outFile.length())
                success = true
            } finally {
                if (!success && outFile.exists()) {
                    outFile.delete()
                }
            }

            pruneImportedDownloads(keepFile = outFile)

            DownloadedVideoResult(
                file = outFile,
                localUri = Uri.fromFile(outFile),
                platform = resolved.platform,
                resolvedTitle = resolved.title
            )
        } finally {
            connection.disconnect()
        }
    }

    fun pruneImportedDownloads(keepFile: File? = null) {
        val keepPath = keepFile?.absolutePath
        listOf(
            File(context.filesDir, "imported_videos"),
            File(context.cacheDir, "downloads")
        ).forEach { dir ->
            if (!dir.exists() || !dir.isDirectory) return@forEach
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.absolutePath != keepPath) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    suspend fun inspectVideo(uri: Uri): VideoSelection = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected Video"
        var fileSizeBytes = 0L

        if (uri.scheme == "content") {
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0) {
                        displayName = cursor.getString(nameIndex) ?: displayName
                    }
                    if (sizeIndex >= 0) {
                        fileSizeBytes = cursor.getLong(sizeIndex)
                    }
                }
            }
        } else if (uri.scheme == "file") {
            uri.path?.let { p ->
                val f = File(p)
                if (f.exists()) {
                    displayName = f.name
                    fileSizeBytes = f.length()
                }
            }
        }

        val mimeType = if (uri.scheme == "content") {
            resolver.getType(uri) ?: "video/mp4"
        } else {
            "video/mp4"
        }

        var durationMs = 0L
        var thumbnail: Bitmap? = null
        val filmstrip = mutableListOf<Bitmap>()

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durationMs = durationStr?.toLongOrNull() ?: 0L

            val heroTimeUs = if (durationMs > 2000L) (durationMs * 1000L) / 5L else 0L
            thumbnail = retriever.getFrameAtTime(
                heroTimeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )?.let { scaleBitmap(it, 640) }

            if (durationMs > 0L) {
                for (i in 0 until FILMSTRIP_FRAME_COUNT) {
                    val fraction = (i + 0.5) / FILMSTRIP_FRAME_COUNT
                    val timeUs = (durationMs * 1000L * fraction).toLong()
                    retriever.getFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )?.let { filmstrip.add(scaleBitmap(it, 240)) }
                }
            } else if (thumbnail != null) {
                filmstrip.add(thumbnail)
            }
        } finally {
            retriever.release()
        }

        val effectiveSize = if (fileSizeBytes > 0L) {
            fileSizeBytes
        } else {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }

        val ingestionMode = if (effectiveSize in 1L..MAX_DIRECT_VIDEO_BYTES) {
            VideoIngestionMode.DIRECT_VIDEO
        } else {
            VideoIngestionMode.KEYFRAME_SEQUENCE
        }

        VideoSelection(
            uriString = uri.toString(),
            displayName = displayName,
            mimeType = mimeType,
            durationMs = durationMs,
            fileSizeBytes = effectiveSize,
            thumbnail = thumbnail,
            filmstripFrames = filmstrip,
            ingestionMode = ingestionMode
        )
    }

    suspend fun extractQuickRosterFrames(
        uri: Uri,
        durationMs: Long
    ): List<Pair<String, Bitmap>> = withContext(Dispatchers.IO) {
        val frames = mutableListOf<Pair<String, Bitmap>>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val safeDur = if (durationMs > 0L) {
                durationMs
            } else {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 10_000L
            }
            val fractions = listOf(0.12, 0.36, 0.62, 0.86)
            for (frac in fractions) {
                val ms = (safeDur * frac).toLong().coerceAtLeast(0L)
                val bmp = retriever.getFrameAtTime(ms * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (bmp != null) {
                    frames.add(formatTimecode(ms) to scaleBitmap(bmp, 480))
                }
            }
        } catch (_: Exception) {
            // Fall back cleanly if frame read fails
        } finally {
            retriever.release()
        }
        frames
    }

    suspend fun preparePayload(
        selection: VideoSelection,
        length: RecapLength = RecapLength.STANDARD
    ): VideoPayload = withContext(Dispatchers.IO) {
        val uri = selection.uriString.toUri()
        val useChaptered = length.chapterCount > 1 ||
            (selection.durationMs >= 8L * 60_000L && length.targetBeats >= 10)

        if (useChaptered) {
            val chapterCount = if (length.chapterCount > 1) {
                length.chapterCount
            } else if (selection.durationMs >= 30L * 60_000L) {
                5
            } else {
                3
            }
            val totalBeats = length.targetBeats.coerceAtLeast(if (chapterCount >= 5) 36 else 20)
            val chapters = extractChapteredKeyframes(
                uri = uri,
                durationMs = selection.durationMs,
                chapterCount = chapterCount,
                totalTargetBeats = totalBeats
            )
            if (chapters.isEmpty()) {
                throw IllegalStateException("Could not read frames from the selected long video.")
            }
            return@withContext VideoPayload.ChapteredSequence(chapters)
        }

        if (selection.ingestionMode == VideoIngestionMode.DIRECT_VIDEO) {
            val bytes = readBytesUpToLimit(uri, MAX_DIRECT_VIDEO_BYTES)
            if (bytes != null && bytes.isNotEmpty()) {
                return@withContext VideoPayload.DirectBytes(bytes, selection.mimeType)
            }
        }
        val keyframes = extractTimestampedKeyframes(uri, selection.durationMs)
        if (keyframes.isEmpty()) {
            throw IllegalStateException("Could not read frames from the selected video.")
        }
        VideoPayload.KeyframeSequence(keyframes)
    }

    private fun readBytesUpToLimit(uri: Uri, maxBytes: Long): ByteArray? {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    return null
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
    }

    private fun extractTimestampedKeyframes(
        uri: Uri,
        durationMs: Long
    ): List<Pair<String, Bitmap>> {
        val frames = mutableListOf<Pair<String, Bitmap>>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val actualDuration = if (durationMs > 0L) {
                durationMs
            } else {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 10_000L
            }

            val count = if (actualDuration < 8_000L) 7 else AI_KEYFRAME_COUNT
            for (i in 0 until count) {
                val fraction = if (count == 1) 0.0 else i.toDouble() / (count - 1).toDouble()
                val timeMs = (actualDuration * fraction).toLong()
                val timeUs = timeMs * 1000L
                val frame = retriever.getFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                if (frame != null) {
                    frames.add(formatTimecode(timeMs) to scaleBitmap(frame, MAX_FRAME_DIMENSION))
                }
            }
        } finally {
            retriever.release()
        }
        return frames
    }

    private suspend fun extractChapteredKeyframes(
        uri: Uri,
        durationMs: Long,
        chapterCount: Int,
        totalTargetBeats: Int
    ): List<ChapterKeyframeBatch> {
        val batches = mutableListOf<ChapterKeyframeBatch>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val actualDuration = if (durationMs > 0L) {
                durationMs
            } else {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: (10L * 60_000L)
            }

            val safeChapters = chapterCount.coerceAtLeast(1)
            val chapterSpan = (actualDuration / safeChapters).coerceAtLeast(1_000L)
            val baseBeats = (totalTargetBeats / safeChapters).coerceAtLeast(1)
            val extraBeats = totalTargetBeats % safeChapters

            for (idx in 0 until safeChapters) {
                currentCoroutineContext().ensureActive()
                val startMs = idx * chapterSpan
                val endMs = if (idx == safeChapters - 1) actualDuration else ((idx + 1) * chapterSpan)
                val targetBeatsForChapter = baseBeats + if (idx < extraBeats) 1 else 0
                val spanMs = (endMs - startMs).coerceAtLeast(1_000L)
                val frames = mutableListOf<Pair<String, Bitmap>>()

                for (f in 0 until CHAPTER_FRAMES_COUNT) {
                    val fraction = (f + 0.5) / CHAPTER_FRAMES_COUNT.toDouble()
                    val timeMs = (startMs + (spanMs * fraction)).toLong().coerceIn(startMs, endMs)
                    val frame = retriever.getFrameAtTime(
                        timeMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )
                    if (frame != null) {
                        frames.add(formatTimecode(timeMs) to scaleBitmap(frame, CHAPTER_FRAME_DIMENSION))
                    }
                }

                if (frames.isNotEmpty()) {
                    batches.add(
                        ChapterKeyframeBatch(
                            chapterIndex = idx + 1,
                            totalChapters = safeChapters,
                            startMs = startMs,
                            endMs = endMs,
                            targetBeats = targetBeatsForChapter,
                            frames = frames
                        )
                    )
                }
            }
        } finally {
            retriever.release()
        }
        return batches
    }

    private fun scaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return source.scale(targetW, targetH)
    }

    companion object {
        fun formatTimecode(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val hours = totalSec / 3600L
            val mins = (totalSec % 3600L) / 60L
            val secs = totalSec % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }

        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0L) return "-- MB"
            val mb = bytes / (1024.0 * 1024.0)
            return String.format(Locale.US, "%.1f MB", mb)
        }
    }
}
