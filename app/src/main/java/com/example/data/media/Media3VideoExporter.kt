package com.example.data.media

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.model.ColorFilterPreset
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorExportSettings
import com.example.data.model.TimelineClip
import com.example.ui.components.EditorFilterMath
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.math.abs

private const val EXPORTER_TAG = "Media3VideoExporter"

@OptIn(UnstableApi::class)
class Media3VideoExporter(private val context: Context) {

    suspend fun exportMergedMp4(
        videoUriString: String,
        clips: List<TimelineClip>,
        aspectMode: EditorAspectMode,
        settings: EditorExportSettings,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.Main) {
        if (clips.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No timeline clips to export"))
        }

        val exportDir = File(context.filesDir, "exported_videos").apply { mkdirs() }
        val outputFile = File(exportDir, "hma_recap_${System.currentTimeMillis()}.mp4")
        if (outputFile.exists()) outputFile.delete()

        val tempSilenceFiles = mutableListOf<File>()
        var visualAssets: ExportVisualAssets? = null

        try {
            val videoUri = videoUriString.toUri()
            val clipTimedCaptions = SubtitleTimelineSyncer
                .buildSyncedSubtitlesFromClips(clips, splitLongLines = true)
                .map { cue ->
                    TimedCaptionWindow(
                        startUs = cue.startMs * 1_000L,
                        endUs = cue.endMs * 1_000L,
                        text = cue.text
                    )
                }

            visualAssets = withContext(Dispatchers.IO) {
                ExportVisualAssetLoader.loadAssets(
                    context = context,
                    videoUri = videoUri,
                    sampleTimeMs = clips.firstOrNull()?.sourceStartMs ?: 0L,
                    aspectMode = aspectMode,
                    settings = settings
                )
            }

            val vt = settings.videoTransform
            val cf = settings.colorFilter
            val clampedScale = vt.scale.coerceIn(0.85f, 1.5f)
            val needsTransform = abs(clampedScale - 1.0f) > 0.01f || vt.isMirrored
            val needsColorGrade = cf.preset != ColorFilterPreset.ORIGINAL && cf.intensity > 0.01f

            // Build Video Track Sequence with precision drift lock + Scale/Mirror + Color Grading
            val videoEditedItems = clips.map { clip ->
                val clippedMedia = MediaItem.Builder()
                    .setUri(videoUri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.sourceStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(clip.sourceEndMs.coerceAtLeast(clip.sourceStartMs + 300L))
                            .build()
                    )
                    .build()

                val targetSpeed = if (abs(clip.syncDriftMs) <= SubtitleTimelineSyncer.DRIFT_WARNING_THRESHOLD_MS) {
                    SubtitleTimelineSyncer.computeExactLockedVideoSpeed(
                        sourceDurationMs = clip.sourceDurationMs,
                        effectiveAudioDurationMs = clip.effectiveAudioDurationMs
                    )
                } else {
                    clip.videoSpeed.coerceIn(
                        SubtitleTimelineSyncer.MIN_VIDEO_SPEED,
                        SubtitleTimelineSyncer.MAX_VIDEO_SPEED
                    )
                }

                val videoEffects = mutableListOf<Effect>()
                if (needsTransform) {
                    videoEffects += ScaleAndRotateTransformation.Builder()
                        .setScale(if (vt.isMirrored) -clampedScale else clampedScale, clampedScale)
                        .build()
                }
                if (needsColorGrade) {
                    val rgbMatrix4x4 = EditorFilterMath.buildMedia3GlRgbMatrix4x4(cf.preset, cf.intensity)
                    videoEffects += RgbMatrix { _, _ -> rgbMatrix4x4 }
                }

                val audioProcessors = mutableListOf<androidx.media3.common.audio.AudioProcessor>()
                if (settings.includeOriginalAudio) {
                    val gain = settings.originalAudioVolume.coerceIn(0f, 1f)
                    audioProcessors += ChannelMixingAudioProcessor().apply {
                        putChannelMixingMatrix(ChannelMixingMatrix.createForConstantGain(2, 2).scaleBy(gain))
                    }
                }

                val editedItemBuilder = EditedMediaItem.Builder(clippedMedia)
                    .setRemoveAudio(!settings.includeOriginalAudio)
                    .setEffects(Effects(audioProcessors, videoEffects))
                if (abs(targetSpeed - 1.0f) > 0.006f) {
                    val lockedSpeed = targetSpeed
                    editedItemBuilder.setSpeed(object : SpeedProvider {
                        override fun getSpeed(presentationTimeUs: Long): Float = lockedSpeed
                        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                    })
                }
                editedItemBuilder.build()
            }

            val videoTrackBuilder = EditedMediaItemSequence.Builder(
                if (settings.includeOriginalAudio) setOf(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO)
                else setOf(C.TRACK_TYPE_VIDEO)
            )
            videoEditedItems.forEach { videoTrackBuilder.addItem(it) }
            val videoSequence = videoTrackBuilder.build()

            // Build Voiceover Track Sequence (reuse generated silence WAVs by duration for 30-50+ clip exports)
            val silenceCache = mutableMapOf<Long, File>()
            val audioEditedItems = withContext(Dispatchers.IO) {
                clips.map { clip ->
                    val sourceAudioFile = File(clip.audioFilePath)
                    val hasVoiceFile = !clip.isMuted && sourceAudioFile.exists() && sourceAudioFile.length() > 44L
                    val usableFile = if (hasVoiceFile) {
                        sourceAudioFile
                    } else {
                        val keyMs = clip.timelineDurationMs.coerceAtLeast(400L)
                        silenceCache.getOrPut(keyMs) {
                            createSilentWav(keyMs).also { tempSilenceFiles += it }
                        }
                    }

                    val audioProcessors = mutableListOf<androidx.media3.common.audio.AudioProcessor>()
                    if (hasVoiceFile && abs(clip.voiceSpeed - 1.0f) > 0.02f) {
                        audioProcessors += SonicAudioProcessor().apply {
                            setSpeed(clip.voiceSpeed.coerceIn(0.5f, 2.0f))
                        }
                    }

                    val audioMediaBuilder = MediaItem.Builder().setUri(Uri.fromFile(usableFile))
                    if (hasVoiceFile && (clip.audioStartMs > 0L || clip.isSplitChild)) {
                        val audioClipStart = clip.audioStartMs.coerceAtLeast(0L)
                        val audioClipEnd = (audioClipStart + clip.audioDurationMs.coerceAtLeast(350L))
                            .coerceAtLeast(audioClipStart + 350L)
                        audioMediaBuilder.setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(audioClipStart)
                                .setEndPositionMs(audioClipEnd)
                                .build()
                        )
                    }

                    EditedMediaItem.Builder(audioMediaBuilder.build())
                        .setRemoveVideo(true)
                        .setEffects(Effects(audioProcessors, emptyList()))
                        .build()
                }
            }

            val audioSequenceBuilder = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
            audioEditedItems.forEach { audioSequenceBuilder.addItem(it) }
            val audioSequence = audioSequenceBuilder.build()

            // Global Composition Effects: Centered Aspect Fit + Resolution + Unified Canvas Overlay
            val globalEffects = mutableListOf<Effect>()
            aspectMode.ratio?.let { ratio ->
                globalEffects += Presentation.createForAspectRatio(ratio, Presentation.LAYOUT_SCALE_TO_FIT)
            }
            globalEffects += Presentation.createForHeight(settings.resolutionHeight)

            val hasBlurredMargins = aspectMode != EditorAspectMode.ORIGINAL &&
                vt.blurredBackgroundEnabled &&
                visualAssets.blurredBackdrop != null
            val needsOverlay = settings.burnCaptions ||
                vt.blurBoxEnabled ||
                settings.frameSettings.enabled ||
                (settings.titleSettings.enabled && settings.titleSettings.text.isNotBlank()) ||
                settings.logoSettings.enabled ||
                settings.logoSettings.watermarkEnabled ||
                hasBlurredMargins

            if (needsOverlay) {
                val unifiedOverlay: TextureOverlay = BurmeseUnifiedCanvasOverlay(
                    context = context,
                    windows = clipTimedCaptions,
                    aspectMode = aspectMode,
                    settings = settings,
                    visualAssets = visualAssets
                )
                globalEffects += OverlayEffect(ImmutableList.of(unifiedOverlay))
            }

            val composition = Composition.Builder(videoSequence, audioSequence)
                .setEffects(Effects(emptyList(), globalEffects))
                .build()

            runTransformerExport(composition, outputFile.absolutePath, onProgress)
            Result.success(outputFile)
        } catch (e: Exception) {
            Log.e(EXPORTER_TAG, "Merged MP4 export failed", e)
            if (outputFile.exists()) outputFile.delete()
            Result.failure(e)
        } finally {
            tempSilenceFiles.forEach { runCatching { it.delete() } }
            visualAssets?.recycle()
        }
    }

    private suspend fun runTransformerExport(
        composition: Composition,
        outputPath: String,
        onProgress: (Int) -> Unit
    ) {
        val mainHandler = Handler(Looper.getMainLooper())
        suspendCancellableCoroutine { continuation: CancellableContinuation<Unit> ->
            var finished = false
            val progressHolder = ProgressHolder()
            lateinit var transformer: Transformer

            val progressRunnable = object : Runnable {
                override fun run() {
                    if (finished || !continuation.isActive) return
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress.coerceIn(0, 99))
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                        mainHandler.postDelayed(this, 250L)
                    }
                }
            }

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (finished) return
                    finished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    onProgress(100)
                    if (continuation.isActive) continuation.resume(Unit)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    if (finished) return
                    finished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.failure(exportException))
                    }
                }
            }

            transformer = Transformer.Builder(context)
                .addListener(listener)
                .build()

            continuation.invokeOnCancellation {
                finished = true
                mainHandler.removeCallbacks(progressRunnable)
                runCatching { transformer.cancel() }
            }

            onProgress(2)
            transformer.start(composition, outputPath)
            mainHandler.postDelayed(progressRunnable, 250L)
        }
    }

    private fun createSilentWav(durationMs: Long): File {
        val sampleRate = 24_000
        val totalSamples = ((sampleRate * durationMs) / 1000L).toInt().coerceAtLeast(1_200)
        val dataSize = totalSamples * 2
        val file = File.createTempFile("hma_silence_", ".wav", context.cacheDir)
        FileOutputStream(file).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(36 + dataSize)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16)
            header.putShort(1)
            header.putShort(1)
            header.putInt(sampleRate)
            header.putInt(sampleRate * 2)
            header.putShort(2)
            header.putShort(16)
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(dataSize)
            out.write(header.array())
            val zeros = ByteArray(4096)
            var remaining = dataSize
            while (remaining > 0) {
                val chunk = remaining.coerceAtMost(zeros.size)
                out.write(zeros, 0, chunk)
                remaining -= chunk
            }
        }
        return file
    }
}
