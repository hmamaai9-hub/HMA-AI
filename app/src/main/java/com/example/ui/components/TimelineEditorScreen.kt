package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.media.AudioSessionBoostHelper
import com.example.data.media.SubtitleTimelineSyncer
import com.example.data.media.VideoProcessor
import com.example.data.model.AppUiLanguage
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorExportState
import com.example.data.model.EditorStylingTab
import com.example.data.model.ExportedVideo
import com.example.data.model.TimelineClip
import com.example.data.model.VideoSelection
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs

@OptIn(UnstableApi::class)
@Composable
fun TimelineEditorScreen(
    video: VideoSelection,
    clips: List<TimelineClip>,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    showCaptions: Boolean,
    muteOriginalAudio: Boolean,
    aspectMode: EditorAspectMode,
    exportSettings: EditorExportSettings,
    exportState: EditorExportState,
    isExportMinimized: Boolean,
    defaultTitleFallback: String,
    unusedGapCount: Int,
    preTrimTotalMs: Long,
    onToggleCaptions: () -> Unit,
    onToggleMuteOriginal: () -> Unit,
    onSelectAspectMode: (EditorAspectMode) -> Unit,
    onUpdateSettings: (EditorExportSettings) -> Unit,
    onToggleRemoveUnused: (Boolean) -> Unit,
    onPickCustomLogo: () -> Unit,
    onUpdateClip: (
        clipId: String,
        newText: String,
        newVoiceSpeed: Float,
        newVideoSpeed: Float,
        isMuted: Boolean,
        newSourceStartMs: Long,
        newSourceEndMs: Long
    ) -> Unit,
    onAutoSyncAll: () -> Unit,
    onExportSrt: () -> Unit,
    onSplitClip: (clipId: String) -> Unit,
    onRemoveClip: (clipId: String) -> Unit,
    onExportMp4: () -> Unit,
    onMinimizeExport: () -> Unit,
    onCancelExport: () -> Unit,
    onShareExported: (ExportedVideo) -> Unit,
    onDoneExport: () -> Unit,
    onClearExportError: () -> Unit,
    editorStatusEvents: Flow<String> = emptyFlow(),
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val hmaColors = LocalHmaColors.current
    val editorSnackbarHostState = remember { SnackbarHostState() }
    val editorScope = rememberCoroutineScope()

    val showEditorNotice: (String) -> Unit = remember(editorSnackbarHostState, editorScope) {
        { msg ->
            if (msg.isNotBlank()) {
                editorScope.launch {
                    editorSnackbarHostState.currentSnackbarData?.dismiss()
                    editorSnackbarHostState.showSnackbar(msg)
                }
            }
        }
    }

    LaunchedEffect(editorStatusEvents) {
        editorStatusEvents.collect { notice ->
            showEditorNotice(notice)
        }
    }

    BackHandler { onBack() }

    var isPlaying by remember { mutableStateOf(false) }
    var isVideoExpanded by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var activeStylingTab by remember { mutableStateOf<EditorStylingTab?>(null) }
    var inspectingClipId by remember { mutableStateOf<String?>(null) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var activeClipIndex by remember { mutableIntStateOf(0) }
    var seekGeneration by remember { mutableIntStateOf(0) }

    val timelineScrollState = rememberScrollState()
    val clipListState = rememberLazyListState()

    val totalOutputMs = remember(clips) {
        clips.sumOf { it.timelineDurationMs }.coerceAtLeast(1_000L)
    }

    val syncedCues = remember(clips) {
        SubtitleTimelineSyncer.buildSyncedSubtitlesFromClips(clips, splitLongLines = true)
    }

    val outOfSyncCount = remember(clips) {
        SubtitleTimelineSyncer.outOfSyncClipCount(clips)
    }

    val clipStartOffsets = remember(clips) {
        val offsets = LongArray(clips.size)
        var acc = 0L
        clips.forEachIndexed { idx, clip ->
            offsets[idx] = acc
            acc += clip.timelineDurationMs
        }
        offsets
    }

    val exoPlayer = remember(video.uriString) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(video.uriString.toUri()))
            repeatMode = Player.REPEAT_MODE_ALL
            prepare()
        }
    }
    val voiceBoostHelper = remember { AudioSessionBoostHelper() }
    val voicePlayer = remember {
        val mediaAttrs = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()
        ExoPlayer.Builder(context)
            .setAudioAttributes(mediaAttrs, false)
            .build()
            .apply {
                volume = 1.0f
            }
    }

    LaunchedEffect(voicePlayer) {
        voiceBoostHelper.attach(voicePlayer.audioSessionId)
    }

    DisposableEffect(video.uriString) {
        val voiceListener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                voiceBoostHelper.attach(audioSessionId)
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                if (playing) {
                    voiceBoostHelper.attach(voicePlayer.audioSessionId)
                }
            }
        }
        voicePlayer.addListener(voiceListener)
        onDispose {
            voicePlayer.removeListener(voiceListener)
            runCatching { exoPlayer.release() }
            runCatching { voicePlayer.release() }
            voiceBoostHelper.release()
        }
    }

    LaunchedEffect(muteOriginalAudio, exportSettings.originalAudioVolume) {
        exoPlayer.volume = if (muteOriginalAudio) {
            0f
        } else {
            exportSettings.originalAudioVolume.coerceIn(0f, 1f)
        }
    }

    fun startVoiceForClip(clip: TimelineClip, offsetInClipMs: Long) {
        runCatching {
            voicePlayer.stop()
            voicePlayer.clearMediaItems()
        }
        if (clip.isMuted || clip.audioFilePath.isBlank()) return
        val file = File(clip.audioFilePath)
        if (!file.exists()) return
        runCatching {
            val speed = clip.voiceSpeed.coerceIn(0.5f, 2.0f)
            val clipStart = clip.audioStartMs.coerceAtLeast(0L)
            val clipEnd = (clipStart + clip.audioDurationMs.coerceAtLeast(350L)).coerceAtLeast(clipStart + 350L)
            val clippedVoiceItem = MediaItem.Builder()
                .setUri(Uri.fromFile(file))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clipStart)
                        .setEndPositionMs(clipEnd)
                        .build()
                )
                .build()
            voicePlayer.setMediaItem(clippedVoiceItem)
            voicePlayer.volume = 1.0f
            voicePlayer.playbackParameters = PlaybackParameters(speed, 1.0f)
            voicePlayer.prepare()
            voiceBoostHelper.attach(voicePlayer.audioSessionId)
            val seekTarget = (offsetInClipMs * speed).toLong()
                .coerceIn(0L, (clip.audioDurationMs - 80L).coerceAtLeast(0L))
            if (seekTarget > 0L) voicePlayer.seekTo(seekTarget)
            voicePlayer.play()
        }
    }

    fun resolvedClipVideoSpeed(clip: TimelineClip): Float {
        return if (abs(clip.syncDriftMs) <= SubtitleTimelineSyncer.DRIFT_WARNING_THRESHOLD_MS) {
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
    }

    fun seekToTimelineMs(targetMs: Long, autoPlay: Boolean = isPlaying) {
        if (clips.isEmpty()) return
        val clampedMs = targetMs.coerceIn(0L, (totalOutputMs - 40L).coerceAtLeast(0L))
        val idx = clipStartOffsets.indexOfLast { it <= clampedMs }.coerceIn(0, clips.lastIndex)
        val clip = clips[idx]
        val offsetInClip = (clampedMs - clipStartOffsets[idx]).coerceAtLeast(0L)
        val lockedSpeed = resolvedClipVideoSpeed(clip)
        playheadMs = clampedMs
        activeClipIndex = idx
        val mappedVideoPos = (clip.sourceStartMs + (offsetInClip * lockedSpeed).toLong())
            .coerceIn(clip.sourceStartMs, clip.sourceEndMs)
        exoPlayer.seekTo(mappedVideoPos.coerceIn(0L, video.durationMs.coerceAtLeast(1L)))
        exoPlayer.playbackParameters = PlaybackParameters(lockedSpeed, 1.0f)
        seekGeneration++
        if (autoPlay) {
            exoPlayer.play()
            startVoiceForClip(clip, offsetInClip)
        } else {
            runCatching {
                exoPlayer.pause()
                voicePlayer.pause()
            }
        }
    }

    fun seekToClip(index: Int, autoPlay: Boolean = isPlaying) {
        if (clips.isEmpty()) return
        val safeIdx = index.coerceIn(0, clips.lastIndex)
        seekToTimelineMs(clipStartOffsets.getOrElse(safeIdx) { 0L }, autoPlay = autoPlay)
    }

    // Re-sync paused preview frame immediately after clip edits, splits, removals, or gap-trims
    LaunchedEffect(clips) {
        if (!isPlaying && clips.isNotEmpty()) {
            val clampedMs = playheadMs.coerceIn(0L, (totalOutputMs - 40L).coerceAtLeast(0L))
            val idx = clipStartOffsets.indexOfLast { it <= clampedMs }.coerceIn(0, clips.lastIndex)
            val clip = clips[idx]
            val offsetInClip = (clampedMs - clipStartOffsets[idx]).coerceAtLeast(0L)
            val lockedSpeed = resolvedClipVideoSpeed(clip)
            playheadMs = clampedMs
            activeClipIndex = idx
            val mappedVideoPos = (clip.sourceStartMs + (offsetInClip * lockedSpeed).toLong())
                .coerceIn(clip.sourceStartMs, clip.sourceEndMs)
            exoPlayer.seekTo(mappedVideoPos.coerceIn(0L, video.durationMs.coerceAtLeast(1L)))
            exoPlayer.playbackParameters = PlaybackParameters(lockedSpeed, 1.0f)
        }
    }

    // Master Playback Loop with Voice-Anchored Continuous Frame Lock
    LaunchedEffect(isPlaying, clips, seekGeneration) {
        if (!isPlaying || clips.isEmpty()) {
            exoPlayer.pause()
            runCatching { voicePlayer.pause() }
            return@LaunchedEffect
        }

        var lastPlayedIndex = -1
        var clipStartWallMs = android.os.SystemClock.elapsedRealtime()
        var lastDriftCorrectionWallMs = 0L

        while (isPlaying && clips.isNotEmpty()) {
            val idx = clipStartOffsets.indexOfLast { it <= playheadMs }.coerceIn(0, clips.lastIndex)
            val clip = clips[idx]
            val clipStartOffset = clipStartOffsets[idx]
            val clipDur = clip.timelineDurationMs.coerceAtLeast(400L)
            val lockedSpeed = resolvedClipVideoSpeed(clip)

            if (idx != lastPlayedIndex) {
                val initialOffset = (playheadMs - clipStartOffset).coerceIn(0L, clipDur)
                activeClipIndex = idx
                lastPlayedIndex = idx
                clipStartWallMs = android.os.SystemClock.elapsedRealtime() - initialOffset
                val mappedVideoPos = (clip.sourceStartMs + (initialOffset * lockedSpeed).toLong())
                    .coerceIn(clip.sourceStartMs, clip.sourceEndMs)
                exoPlayer.seekTo(mappedVideoPos)
                exoPlayer.playbackParameters = PlaybackParameters(lockedSpeed, 1.0f)
                exoPlayer.play()
                startVoiceForClip(clip, initialOffset)
                clipListState.animateScrollToItem(idx)
            }

            delay(35L)

            val nowTick = android.os.SystemClock.elapsedRealtime()
            val wallElapsedInClip = (nowTick - clipStartWallMs).coerceAtLeast(0L)
            val voiceDrivenOffset = if (!clip.isMuted && voicePlayer.isPlaying) {
                val pos = voicePlayer.currentPosition
                if (pos > 0L) {
                    val vOffset = (pos.toFloat() / clip.voiceSpeed.coerceIn(0.5f, 2.0f)).toLong()
                    clipStartWallMs = nowTick - vOffset
                    vOffset
                } else {
                    wallElapsedInClip
                }
            } else {
                wallElapsedInClip
            }
            val nextOffsetInClip = voiceDrivenOffset.coerceAtLeast(0L)

            if (nextOffsetInClip >= clipDur) {
                if (idx < clips.lastIndex) {
                    playheadMs = clipStartOffsets[idx + 1]
                    continue
                } else {
                    playheadMs = 0L
                    isPlaying = false
                    activeClipIndex = 0
                    runCatching {
                        voicePlayer.stop()
                        voicePlayer.clearMediaItems()
                    }
                    exoPlayer.pause()
                    exoPlayer.seekTo(clips.firstOrNull()?.sourceStartMs ?: 0L)
                    break
                }
            }

            playheadMs = (clipStartOffset + nextOffsetInClip).coerceAtMost(totalOutputMs)

            // Continuous frame-lock guard: keep visual frame locked to [sourceStartMs..sourceEndMs]
            val expectedVideoPos = (clip.sourceStartMs + (nextOffsetInClip * lockedSpeed).toLong())
                .coerceIn(clip.sourceStartMs, clip.sourceEndMs)
            val actualVideoPos = exoPlayer.currentPosition
            val nowWall = android.os.SystemClock.elapsedRealtime()
            val boundaryReachedEarly = actualVideoPos >= (clip.sourceEndMs - 30L) &&
                nextOffsetInClip < (clipDur - 80L)
            if (boundaryReachedEarly) {
                if (exoPlayer.isPlaying) exoPlayer.pause()
                exoPlayer.seekTo(expectedVideoPos)
            } else if (kotlin.math.abs(actualVideoPos - expectedVideoPos) > 220L &&
                nowWall - lastDriftCorrectionWallMs > 280L
            ) {
                lastDriftCorrectionWallMs = nowWall
                exoPlayer.seekTo(expectedVideoPos)
                if (!exoPlayer.isPlaying) exoPlayer.play()
            }
        }
    }

    val currentClip = clips.getOrNull(activeClipIndex)
    val activeCaptionText = remember(syncedCues, playheadMs, currentClip?.id, currentClip?.text) {
        syncedCues.firstOrNull { playheadMs in it.startMs..it.endMs }?.text
            ?: currentClip?.text.orEmpty()
    }
    val inspectingClip = clips.firstOrNull { it.id == inspectingClipId }
    val softPeachBg = hmaColors.softAccentBg
    val circleButtonBg = hmaColors.cardSurface

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val availableHeight = maxHeight
            val effectiveExpanded = isVideoExpanded && activeStylingTab == null
            val compactPreviewCap = (availableHeight * 0.34f).coerceIn(170.dp, 214.dp)
            val previewHeight = if (effectiveExpanded) {
                (availableHeight * 0.52f).coerceIn(280.dp, 380.dp)
            } else {
                compactPreviewCap
            }
            val stylingBodyMaxHeight = (availableHeight - previewHeight - 238.dp).coerceIn(175.dp, 350.dp)

            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Top Toolbar Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = circleButtonBg,
                        border = BorderStroke(1.dp, hmaColors.cardBorder),
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                            .testTag("editor_back_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Text(
                        text = video.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    // CC Toggle
                    EditorCircleIconButton(
                        icon = Icons.Filled.ClosedCaption,
                        contentDescription = "Toggle Captions",
                        isActive = showCaptions,
                        activeBg = softPeachBg,
                        activeTint = hmaColors.brandAccent,
                        inactiveBg = circleButtonBg,
                        onClick = onToggleCaptions,
                        testTag = "editor_cc_button"
                    )

                    // Original Video Audio Mute Toggle
                    EditorCircleIconButton(
                        icon = if (muteOriginalAudio) Icons.Filled.MusicOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Toggle Original Audio",
                        isActive = !muteOriginalAudio,
                        activeBg = softPeachBg,
                        activeTint = hmaColors.brandAccent,
                        inactiveBg = circleButtonBg,
                        onClick = onToggleMuteOriginal,
                        testTag = "editor_mute_orig_button"
                    )

                    // Unified 6-Tab Styling Studio Toggle Button (matching sample top toolbar ⏹)
                    EditorCircleIconButton(
                        icon = Icons.Filled.CropSquare,
                        contentDescription = strings.editorCaptionStudioTitle,
                        isActive = activeStylingTab != null ||
                            aspectMode != EditorAspectMode.ORIGINAL ||
                            exportSettings.frameSettings.enabled ||
                            exportSettings.videoTransform.blurBoxEnabled ||
                            exportSettings.logoSettings.enabled ||
                            exportSettings.titleSettings.enabled,
                        activeBg = softPeachBg,
                        activeTint = hmaColors.brandAccent,
                        inactiveBg = circleButtonBg,
                        onClick = {
                            isPlaying = false
                            activeStylingTab = if (activeStylingTab == null) {
                                EditorStylingTab.VIDEO
                            } else {
                                null
                            }
                        },
                        testTag = "editor_aspect_button"
                    )

                    // Settings Gear Button (Resolution + Caption Styling)
                    EditorCircleIconButton(
                        icon = Icons.Filled.Settings,
                        contentDescription = strings.editorSettingsTitle,
                        isActive = false,
                        activeBg = softPeachBg,
                        activeTint = hmaColors.brandAccent,
                        inactiveBg = circleButtonBg,
                        onClick = { showSettingsDialog = true },
                        testTag = "editor_settings_button"
                    )

                    // Coral Export MP4 Button
                    Surface(
                        shape = CircleShape,
                        color = hmaColors.brandAccent,
                        modifier = Modifier
                            .size(42.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                isPlaying = false
                                activeStylingTab = null
                                onExportMp4()
                            }
                            .testTag("editor_export_mp4_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.FileUpload,
                                contentDescription = strings.editorExportTitle,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                // 2. Cinema Video Preview Viewport + Live Interactive Overlays
                EditorVideoViewport(
                    video = video,
                    exoPlayer = exoPlayer,
                    previewHeight = previewHeight,
                    aspectMode = aspectMode,
                    exportSettings = exportSettings,
                    showCaptions = showCaptions,
                    activeCaptionText = activeCaptionText,
                    playheadMs = playheadMs,
                    isVideoExpanded = effectiveExpanded,
                    isBlurBoxEditing = activeStylingTab == EditorStylingTab.VIDEO ||
                        activeStylingTab == EditorStylingTab.FRAME ||
                        activeStylingTab == EditorStylingTab.LOGO,
                    onToggleExpand = { isVideoExpanded = !isVideoExpanded },
                    onTapCaptions = {
                        isPlaying = false
                        activeStylingTab = EditorStylingTab.CAPTIONS
                    },
                    onUpdateSettings = onUpdateSettings
                )

                // 3. Play/Pause Circle + Time Readout + Source -> Recap Duration
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = hmaColors.brandAccent,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                if (clips.isEmpty()) return@clickable
                                isPlaying = !isPlaying
                            }
                            .testTag("editor_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Text(
                        text = "${VideoProcessor.formatTimecode(playheadMs)} / ${VideoProcessor.formatTimecode(totalOutputMs)}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Text(
                        text = "${VideoProcessor.formatTimecode(video.durationMs)} → ${VideoProcessor.formatTimecode(totalOutputMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 4. Stats Pills Strip
                EditorStatsStrip(
                    clips = clips,
                    totalOutputMs = totalOutputMs,
                    uiLanguage = uiLanguage,
                    estimatedSizeBytes = video.fileSizeBytes,
                    sourceDurationMs = video.durationMs,
                    resolutionHeight = exportSettings.resolutionHeight
                )

                // 5. Sync Status + Dedicated Caption Style + Auto-Sync + Direct .SRT Export Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isAllSynced = outOfSyncCount == 0 && clips.isNotEmpty()
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isAllSynced) hmaColors.successSoftBg else WarmAmber.copy(alpha = 0.14f),
                        border = BorderStroke(
                            1.dp,
                            if (isAllSynced) hmaColors.successInk.copy(alpha = 0.3f) else WarmAmber.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isAllSynced) Icons.Filled.Check else Icons.Filled.SyncProblem,
                                contentDescription = null,
                                tint = if (isAllSynced) hmaColors.successInk else WarmAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isAllSynced) {
                                    String.format(Locale.getDefault(), strings.editorSyncedStatusFormat, syncedCues.size)
                                } else {
                                    String.format(Locale.getDefault(), strings.editorDriftWarningFormat, outOfSyncCount)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isAllSynced) hmaColors.successInk else WarmAmber,
                                maxLines = 1
                            )
                        }
                    }

                    // Dedicated Caption Style Studio Button
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hmaColors.cardSurface,
                        border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                isPlaying = false
                                activeStylingTab = EditorStylingTab.CAPTIONS
                            }
                            .testTag("editor_caption_style_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FormatSize,
                                contentDescription = strings.editorCaptionStudioTitle,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = strings.editorCaptionButtonLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = hmaColors.brandAccent,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hmaColors.softAccentBg,
                        border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = clips.isNotEmpty()) {
                                isPlaying = false
                                onAutoSyncAll()
                            }
                            .testTag("editor_auto_sync_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = null,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = strings.editorAutoSyncButton,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = hmaColors.brandAccent,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hmaColors.neutralPillBg,
                        border = BorderStroke(1.dp, hmaColors.cardBorder),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = clips.isNotEmpty()) { onExportSrt() }
                            .testTag("editor_export_srt_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SaveAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = strings.editorExportSrtAction,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 6. Dual-Track Timeline Ruler with Interactive Scrubbing
                DualTrackTimelineRuler(
                    clips = clips,
                    activeClipIndex = activeClipIndex,
                    playheadMs = playheadMs,
                    isPlaying = isPlaying,
                    scrollState = timelineScrollState,
                    onSelectClip = { index, clip ->
                        isPlaying = false
                        exoPlayer.pause()
                        runCatching { voicePlayer.pause() }
                        seekToClip(index, autoPlay = false)
                        inspectingClipId = clip.id
                    },
                    onScrubToMs = { targetMs ->
                        seekToTimelineMs(targetMs, autoPlay = isPlaying)
                    }
                )

                // 7. Tip Instruction Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCut,
                        contentDescription = null,
                        tint = hmaColors.brandAccent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = strings.editorTipInstruction,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 8. Synced Clip List Below
                val chainedAfterList = remember(clips) {
                    clips.indices.map { idx ->
                        SubtitleTimelineSyncer.chainedAfterOrderIndex(clips, idx)
                    }
                }
                LazyColumn(
                    state = clipListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    itemsIndexed(
                        items = clips,
                        key = { _, item -> item.id }
                    ) { index, clip ->
                        val isActive = index == activeClipIndex
                        val startTimeMs = clipStartOffsets.getOrElse(index) { 0L }
                        EditorClipListRow(
                            clip = clip,
                            startTimeMs = startTimeMs,
                            isActive = isActive,
                            chainedAfterOrderIndex = chainedAfterList.getOrNull(index),
                            uiLanguage = uiLanguage,
                            strings = strings,
                            onRowClick = { seekToClip(index, autoPlay = isPlaying) },
                            onScissorsClick = {
                                isPlaying = false
                                exoPlayer.pause()
                                runCatching { voicePlayer.pause() }
                                seekToClip(index, autoPlay = false)
                                inspectingClipId = clip.id
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = activeStylingTab != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val currentTab = activeStylingTab ?: EditorStylingTab.CAPTIONS
                EditorStylingBottomSheet(
                    activeTab = currentTab,
                    settings = exportSettings,
                    aspectMode = aspectMode,
                    defaultTitleFallback = defaultTitleFallback,
                    previewThumbnail = video.thumbnail,
                    unusedGapCount = unusedGapCount,
                    originalDurationMs = preTrimTotalMs,
                    trimmedDurationMs = totalOutputMs,
                    maxBodyHeight = stylingBodyMaxHeight,
                    uiLanguage = uiLanguage,
                    strings = strings,
                    onSelectTab = { activeStylingTab = it },
                    onUpdateSettings = onUpdateSettings,
                    onSelectAspectMode = onSelectAspectMode,
                    onToggleRemoveUnused = onToggleRemoveUnused,
                    onPickCustomLogo = onPickCustomLogo,
                    onDismiss = { activeStylingTab = null }
                )
            }

            SnackbarHost(
                hostState = editorSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }

    if (inspectingClip != null) {
        val inspectingIdx = clips.indexOfFirst { it.id == inspectingClip.id }.coerceAtLeast(0)
        ClipInspectorBottomSheet(
            clip = inspectingClip,
            outputStartMs = clipStartOffsets.getOrElse(inspectingIdx) { 0L },
            totalVideoDurationMs = video.durationMs,
            canRemove = clips.size > 1,
            uiLanguage = uiLanguage,
            strings = strings,
            onSave = { newText, voiceSpd, videoSpd, muted, srcStart, srcEnd ->
                onUpdateClip(inspectingClip.id, newText, voiceSpd, videoSpd, muted, srcStart, srcEnd)
            },
            onSplit = { onSplitClip(inspectingClip.id) },
            onRemove = { onRemoveClip(inspectingClip.id) },
            onDismiss = { inspectingClipId = null }
        )
    }

    if (showSettingsDialog) {
        EditorSettingsDialog(
            settings = exportSettings,
            uiLanguage = uiLanguage,
            strings = strings,
            onApply = onUpdateSettings,
            onOpenCaptionStudio = {
                showSettingsDialog = false
                activeStylingTab = EditorStylingTab.CAPTIONS
            },
            onDismiss = { showSettingsDialog = false }
        )
    }

    EditorExportProgressDialog(
        exportState = exportState,
        isMinimized = isExportMinimized,
        strings = strings,
        onMinimize = onMinimizeExport,
        onCancel = onCancelExport,
        onShareExported = onShareExported,
        onDoneExport = onDoneExport,
        onDismissError = onClearExportError
    )
}

@Composable
private fun EditorCircleIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    isActive: Boolean,
    activeBg: Color,
    activeTint: Color,
    inactiveBg: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val hmaColors = LocalHmaColors.current
    Surface(
        shape = CircleShape,
        color = if (isActive) activeBg else inactiveBg,
        border = if (!isActive) BorderStroke(1.dp, hmaColors.cardBorder) else null,
        modifier = Modifier
            .size(40.dp)
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun EditorClipListRow(
    clip: TimelineClip,
    startTimeMs: Long,
    isActive: Boolean,
    chainedAfterOrderIndex: Int?,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onRowClick: () -> Unit,
    onScissorsClick: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val rowBg = if (isActive) hmaColors.softAccentBg else Color.Transparent
    val badgeBg = if (isActive) hmaColors.brandAccent else hmaColors.neutralPillBg
    val badgeTextColor = if (isActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val speedTagTint = if (hmaColors.isDark) hmaColors.brandAccent else hmaColors.brandDeep
    val voiceSpdStr = "${String.format(Locale.US, "%.2f", clip.voiceSpeed).trimEnd('0').trimEnd('.')}x"
    val videoSpdStr = "${String.format(Locale.US, "%.2f", clip.videoSpeed).trimEnd('0').trimEnd('.')}x"
    val showVoiceSpeedTag = abs(clip.voiceSpeed - 1.0f) > 0.03f
    val hasDrift = abs(clip.syncDriftMs) > SubtitleTimelineSyncer.DRIFT_WARNING_THRESHOLD_MS

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onRowClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("editor_clip_row_${clip.orderIndex}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = clip.orderIndex.toString(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                ),
                color = badgeTextColor
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = clip.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = VideoProcessor.formatTimecode(startTimeMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Movie,
                        contentDescription = null,
                        tint = if (hasDrift) WarmAmber else hmaColors.brandAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${strings.editorVideoSpeedTag} $videoSpdStr",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (hasDrift) WarmAmber else speedTagTint
                    )
                }

                if (showVoiceSpeedTag) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = hmaColors.brandAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${strings.editorAudioSpeedTag} $voiceSpdStr",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = speedTagTint
                        )
                    }
                }

                if (chainedAfterOrderIndex != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            tint = hmaColors.brandAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (uiLanguage == AppUiLanguage.BURMESE) {
                                "$chainedAfterOrderIndex နောက်မှ"
                            } else {
                                "After #$chainedAfterOrderIndex"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = speedTagTint
                        )
                    }
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = hmaColors.neutralPillBg,
            modifier = Modifier
                .size(40.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(onClick = onScissorsClick)
                .testTag("editor_clip_scissors_${clip.orderIndex}")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.ContentCut,
                    contentDescription = strings.editorClipInspectorTitle,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
