package com.example.ui.components

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.example.data.model.AppUiLanguage
import com.example.data.model.BatchVoiceState
import com.example.data.model.GeneratedAudioClip
import com.example.data.model.VoicePersona
import com.example.data.model.VoiceTier
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.example.data.model.GeneratedRecap
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private enum class VoiceLineFilter {
    ALL,
    PENDING,
    DONE
}

@OptIn(UnstableApi::class)
@Composable
fun StudioVoicesTabContent(
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    voiceLines: List<String>,
    videoDurationMs: Long,
    selectedPersona: VoicePersona,
    playbackSpeed: Float,
    voiceSpeedMap: Map<VoicePersona, Float> = emptyMap(),
    batchVoiceState: BatchVoiceState,
    isExportingWav: Boolean,
    audioError: String?,
    onSelectPersona: (VoicePersona) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onGenerateAllLines: () -> Unit,
    onGenerateSingleLine: (Int, String) -> Unit,
    onStopBatch: () -> Unit,
    onResetAllLines: () -> Unit,
    onExportCombinedWav: () -> Unit,
    onUpdateVoiceLines: (String) -> Unit,
    onRequestSample: suspend (VoicePersona, String?) -> File?,
    onClearPreviewState: () -> Unit,
    onGoToScriptTab: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val hmaColors = LocalHmaColors.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var showSpeedSlider by remember { mutableStateOf(false) }
    var showVoicePicker by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var lineFilter by remember { mutableStateOf(VoiceLineFilter.ALL) }
    var showEditLinesDialog by remember { mutableStateOf(false) }
    var editingScriptDraft by remember(voiceLines) {
        mutableStateOf(voiceLines.joinToString("\n"))
    }

    var playingLineIndex by remember { mutableStateOf<Int?>(null) }
    var isSequencePlaying by remember { mutableStateOf(false) }
    var isPlayingQuickPreview by remember { mutableStateOf(false) }
    var playProgress by remember { mutableFloatStateOf(0f) }
    var previewJob by remember { mutableStateOf<Job?>(null) }

    val previewScriptLine = remember(voiceLines, batchVoiceState.lineAudioMap) {
        val pendingIdx = voiceLines.indices.firstOrNull { it !in batchVoiceState.lineAudioMap }
        if (pendingIdx != null) voiceLines[pendingIdx] else voiceLines.firstOrNull()
    }

    val currentVoiceLines by rememberUpdatedState(voiceLines)
    val currentLineAudioMap by rememberUpdatedState(batchVoiceState.lineAudioMap)
    val currentIsSequence by rememberUpdatedState(isSequencePlaying)
    val currentPlayingLineIdx by rememberUpdatedState(playingLineIndex)
    val currentSelectedPersona by rememberUpdatedState(selectedPersona)
    val currentPlaybackSpeed by rememberUpdatedState(playbackSpeed)
    val currentVoiceSpeedMap by rememberUpdatedState(voiceSpeedMap)

    val boostHelper = remember { AudioSessionBoostHelper() }
    val exoPlayer = remember {
        val mediaAttrs = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()
        ExoPlayer.Builder(context)
            .setAudioAttributes(mediaAttrs, true)
            .build()
            .apply {
                volume = 1.0f
                playbackParameters = PlaybackParameters(playbackSpeed.coerceIn(0.5f, 2.0f), 1.0f)
            }
    }

    LaunchedEffect(exoPlayer) {
        boostHelper.attach(exoPlayer.audioSessionId)
    }

    fun playClipAtIndex(index: Int, clip: GeneratedAudioClip, sequential: Boolean) {
        runCatching {
            val file = File(clip.filePath)
            require(file.exists()) { "Audio clip missing" }
            val effectiveSpeed = (
                currentVoiceSpeedMap[clip.voicePersona]
                    ?: if (clip.voicePersona == currentSelectedPersona) currentPlaybackSpeed else clip.speed
                ).coerceIn(0.5f, 2.0f)
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            exoPlayer.volume = 1.0f
            exoPlayer.playbackParameters = PlaybackParameters(effectiveSpeed, 1.0f)
            exoPlayer.prepare()
            boostHelper.attach(exoPlayer.audioSessionId)
            exoPlayer.play()
            playingLineIndex = index
            isSequencePlaying = sequential
            playProgress = 0f
        }.onFailure { err ->
            playingLineIndex = null
            isSequencePlaying = false
            playProgress = 0f
            onShowToast(err.localizedMessage ?: "Audio playback failed")
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                boostHelper.attach(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    boostHelper.attach(exoPlayer.audioSessionId)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    if (currentIsSequence && currentPlayingLineIdx != null) {
                        val nextIdx = ((currentPlayingLineIdx!! + 1) until currentVoiceLines.size)
                            .firstOrNull { idx ->
                                val nextClip = currentLineAudioMap[idx]
                                nextClip != null && File(nextClip.filePath).exists()
                            }
                        if (nextIdx != null) {
                            val nextClip = currentLineAudioMap[nextIdx]!!
                            playClipAtIndex(nextIdx, nextClip, sequential = true)
                            return
                        }
                    }
                    playingLineIndex = null
                    isSequencePlaying = false
                    isPlayingQuickPreview = false
                    playProgress = 0f
                    onClearPreviewState()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            previewJob?.cancel()
            exoPlayer.removeListener(listener)
            runCatching { exoPlayer.release() }
            boostHelper.release()
        }
    }

    LaunchedEffect(playingLineIndex, isPlayingQuickPreview, playbackSpeed, selectedPersona, voiceSpeedMap) {
        exoPlayer.volume = 1.0f
        val activeClip = playingLineIndex?.let { batchVoiceState.lineAudioMap[it] }
        val activeSpeed = when {
            isPlayingQuickPreview -> playbackSpeed
            activeClip != null -> voiceSpeedMap[activeClip.voicePersona]
                ?: if (activeClip.voicePersona == selectedPersona) playbackSpeed else activeClip.speed
            else -> playbackSpeed
        }.coerceIn(0.5f, 2.0f)
        exoPlayer.playbackParameters = PlaybackParameters(activeSpeed, 1.0f)
        while (playingLineIndex != null || isPlayingQuickPreview) {
            if (exoPlayer.isPlaying) {
                val dur = exoPlayer.duration.coerceAtLeast(1L)
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                playProgress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            delay(75L)
        }
        playProgress = 0f
    }

    fun stopAllVoicePlayback() {
        previewJob?.cancel()
        previewJob = null
        runCatching {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
        playingLineIndex = null
        isSequencePlaying = false
        isPlayingQuickPreview = false
        playProgress = 0f
        onClearPreviewState()
    }

    fun togglePlayLine(index: Int, clip: GeneratedAudioClip) {
        if (playingLineIndex == index && !isSequencePlaying) {
            stopAllVoicePlayback()
            return
        }
        stopAllVoicePlayback()
        playClipAtIndex(index, clip, sequential = false)
    }

    fun togglePlayAllSequence() {
        if (isSequencePlaying) {
            stopAllVoicePlayback()
            return
        }
        val firstReady = voiceLines.indices.firstOrNull { idx ->
            val clip = batchVoiceState.lineAudioMap[idx]
            clip != null && File(clip.filePath).exists()
        } ?: return
        stopAllVoicePlayback()
        playClipAtIndex(firstReady, batchVoiceState.lineAudioMap[firstReady]!!, sequential = true)
    }

    fun toggleQuickScriptPreview() {
        if (isPlayingQuickPreview) {
            stopAllVoicePlayback()
            return
        }
        stopAllVoicePlayback()
        previewJob = scope.launch {
            val file = onRequestSample(selectedPersona, previewScriptLine)
            if (file == null || !file.exists()) {
                onShowToast("Unable to play voice preview")
                return@launch
            }
            runCatching {
                exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                exoPlayer.volume = 1.0f
                exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed.coerceIn(0.5f, 2.0f), 1.0f)
                exoPlayer.prepare()
                boostHelper.attach(exoPlayer.audioSessionId)
                exoPlayer.play()
                isPlayingQuickPreview = true
                playProgress = 0f
            }.onFailure { err ->
                isPlayingQuickPreview = false
                playProgress = 0f
                onClearPreviewState()
                onShowToast(err.localizedMessage ?: "Audio preview error")
            }
        }
    }

    val totalCount = voiceLines.size
    val doneCount = voiceLines.indices.count { it in batchVoiceState.lineAudioMap }
    val remainingCount = (totalCount - doneCount).coerceAtLeast(0)

    val effectiveVoiceTotalMs = remember(voiceLines, batchVoiceState.lineAudioMap, playbackSpeed, selectedPersona, voiceSpeedMap) {
        val readyClips = voiceLines.indices.mapNotNull { batchVoiceState.lineAudioMap[it] }
        if (readyClips.isEmpty()) 0L
        else {
            val speechMs = readyClips.sumOf { clip ->
                val spd = voiceSpeedMap[clip.voicePersona]
                    ?: if (clip.voicePersona == selectedPersona) playbackSpeed else clip.speed
                (clip.durationMs / spd.coerceIn(0.5f, 2.0f)).toLong().coerceAtLeast(300L)
            }
            val gapsMs = ((readyClips.size - 1).coerceAtLeast(0)) * 140L
            speechMs + gapsMs
        }
    }
    val exceedsVideoDuration = videoDurationMs > 0L && effectiveVoiceTotalMs > videoDurationMs + 1500L

    val filteredIndexedLines = remember(voiceLines, batchVoiceState.lineAudioMap, lineFilter) {
        voiceLines.mapIndexed { idx, text -> idx to text }.filter { (idx, _) ->
            when (lineFilter) {
                VoiceLineFilter.ALL -> true
                VoiceLineFilter.PENDING -> idx !in batchVoiceState.lineAudioMap
                VoiceLineFilter.DONE -> idx in batchVoiceState.lineAudioMap
            }
        }
    }

    LaunchedEffect(playingLineIndex, isSequencePlaying, filteredIndexedLines) {
        val activeIdx = playingLineIndex ?: return@LaunchedEffect
        if (!isSequencePlaying) return@LaunchedEffect
        val gridPos = filteredIndexedLines.indexOfFirst { it.first == activeIdx }
        if (gridPos >= 0) {
            runCatching { gridState.animateScrollToItem(gridPos) }
        }
    }

    val softPeachBg = hmaColors.softAccentBg
    val softStopBg = hmaColors.neutralPillBg
    val activeVoiceName = if (uiLanguage == AppUiLanguage.BURMESE) {
        selectedPersona.displayNameMm
    } else {
        selectedPersona.displayNameEn
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Unified Speed Toggle Pill | Voice Selector Pill | Filter Circle Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val formattedSpeed = String.format(Locale.US, "%.2f", playbackSpeed).trimEnd('0').trimEnd('.')
            Surface(
                shape = RoundedCornerShape(50),
                color = if (showSpeedSlider) softPeachBg else hmaColors.cardSurface,
                border = BorderStroke(
                    width = if (showSpeedSlider) 1.3.dp else 1.dp,
                    color = if (showSpeedSlider) hmaColors.brandAccent else hmaColors.cardBorder
                ),
                modifier = Modifier
                    .height(40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { showSpeedSlider = !showSpeedSlider }
                    .testTag("voices_speed_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(softPeachBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = hmaColors.brandAccent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = "${formattedSpeed}x",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (showSpeedSlider) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = strings.speedLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Voice Selector Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { showVoicePicker = true }
                    .testTag("voices_picker_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceAvatarOrb(
                        persona = selectedPersona,
                        size = 24.dp
                    )
                    Text(
                        text = activeVoiceName,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Circular Filter Button
            Box {
                Surface(
                    shape = CircleShape,
                    color = softPeachBg,
                    border = if (lineFilter != VoiceLineFilter.ALL) {
                        BorderStroke(1.2.dp, hmaColors.brandAccent)
                    } else {
                        null
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { showFilterMenu = true }
                        .testTag("voices_filter_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.FilterList,
                            contentDescription = "Filter lines",
                            tint = hmaColors.brandAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showFilterMenu,
                    onDismissRequest = { showFilterMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = strings.filterAll,
                                fontWeight = if (lineFilter == VoiceLineFilter.ALL) FontWeight.Bold else FontWeight.Normal,
                                color = if (lineFilter == VoiceLineFilter.ALL) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            lineFilter = VoiceLineFilter.ALL
                            showFilterMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (uiLanguage == AppUiLanguage.BURMESE) "ကျန်ရှိသေး" else "Pending",
                                fontWeight = if (lineFilter == VoiceLineFilter.PENDING) FontWeight.Bold else FontWeight.Normal,
                                color = if (lineFilter == VoiceLineFilter.PENDING) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            lineFilter = VoiceLineFilter.PENDING
                            showFilterMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (uiLanguage == AppUiLanguage.BURMESE) "ထုတ်ပြီး" else "Completed",
                                fontWeight = if (lineFilter == VoiceLineFilter.DONE) FontWeight.Bold else FontWeight.Normal,
                                color = if (lineFilter == VoiceLineFilter.DONE) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            lineFilter = VoiceLineFilter.DONE
                            showFilterMenu = false
                        }
                    )
                }
            }
        }

        // Row 1b: Always-available Free Male (Thiha) & Free Female (Nilar) Quick Switch + Audition
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val thihaSelected = selectedPersona == VoicePersona.THIHA_FREE
            val thihaAccent = Color(0xFF0EA5E9)
            Surface(
                shape = RoundedCornerShape(50),
                color = if (thihaSelected) thihaAccent.copy(alpha = if (hmaColors.isDark) 0.22f else 0.14f) else hmaColors.cardSurface,
                border = BorderStroke(
                    width = if (thihaSelected) 1.5.dp else 1.dp,
                    color = if (thihaSelected) thihaAccent else hmaColors.cardBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = !batchVoiceState.isBatchRunning) {
                        stopAllVoicePlayback()
                        onSelectPersona(VoicePersona.THIHA_FREE)
                    }
                    .testTag("voices_quick_thiha")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceAvatarOrb(persona = VoicePersona.THIHA_FREE, size = 22.dp)
                    Text(
                        text = strings.voiceQuickMaleChip,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (thihaSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (thihaSelected) thihaAccent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val nilarSelected = selectedPersona == VoicePersona.NILAR_FREE
            val nilarAccent = hmaColors.brandAccent
            Surface(
                shape = RoundedCornerShape(50),
                color = if (nilarSelected) nilarAccent.copy(alpha = if (hmaColors.isDark) 0.22f else 0.14f) else hmaColors.cardSurface,
                border = BorderStroke(
                    width = if (nilarSelected) 1.5.dp else 1.dp,
                    color = if (nilarSelected) nilarAccent else hmaColors.cardBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = !batchVoiceState.isBatchRunning) {
                        stopAllVoicePlayback()
                        onSelectPersona(VoicePersona.NILAR_FREE)
                    }
                    .testTag("voices_quick_nilar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceAvatarOrb(persona = VoicePersona.NILAR_FREE, size = 22.dp)
                    Text(
                        text = strings.voiceQuickFemaleChip,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (nilarSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (nilarSelected) nilarAccent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val isLoadingTopAudition = batchVoiceState.isLoadingPreview && !isPlayingQuickPreview
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isPlayingQuickPreview) hmaColors.brandAccent else softPeachBg,
                border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.28f)),
                modifier = Modifier
                    .height(40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = !isLoadingTopAudition && !batchVoiceState.isBatchRunning) {
                        toggleQuickScriptPreview()
                    }
                    .testTag("voices_quick_top_preview")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when {
                        isLoadingTopAudition -> {
                            CircularProgressIndicator(
                                color = hmaColors.brandAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        isPlayingQuickPreview -> {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = strings.voiceStopPreviewAction,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = strings.voicePreviewAction,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isPlayingQuickPreview) strings.voiceStopPreviewAction else strings.voicePreviewAction,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isPlayingQuickPreview) Color.White else hmaColors.brandAccent,
                        maxLines = 1
                    )
                }
            }
        }

        // Row 1c: Expandable 0.5x – 2.0x Playback Speed Slider (compact by default so grid stays spacious)
        AnimatedVisibility(visible = showSpeedSlider) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voices_speed_slider_card")
            ) {
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    VoiceSpeedSliderControl(
                        title = "$activeVoiceName · ${strings.speedLabel}",
                        speed = playbackSpeed,
                        resetLabel = strings.voiceSpeedResetLabel,
                        accentColor = Color(selectedPersona.accentHex),
                        onSpeedChange = onSelectSpeed,
                        compact = true,
                        showPresets = true,
                        testTagPrefix = "voices_tab_speed"
                    )
                }
            }
        }

        // Stitched Narration Strip: Total Duration vs Video + Play All Sequence + Save Combined .WAV
        AnimatedVisibility(visible = doneCount > 0) {
            val warningAmber = Color(0xFFD97706)
            val borderColor = if (exceedsVideoDuration) warningAmber.copy(alpha = 0.5f) else hmaColors.brandAccent.copy(alpha = 0.25f)
            val bgColor = if (exceedsVideoDuration) warningAmber.copy(alpha = 0.10f) else hmaColors.softAccentBg
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bgColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voices_stitch_summary_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (exceedsVideoDuration) Icons.Filled.WarningAmber else Icons.Filled.HighQuality,
                                contentDescription = null,
                                tint = if (exceedsVideoDuration) warningAmber else hmaColors.brandAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = String.format(
                                    Locale.getDefault(),
                                    strings.voiceDurationSummaryFormat,
                                    GeneratedRecap.formatShortTime(effectiveVoiceTotalMs),
                                    GeneratedRecap.formatShortTime(videoDurationMs.coerceAtLeast(0L))
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (exceedsVideoDuration) warningAmber else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (exceedsVideoDuration) {
                        Text(
                            text = strings.voiceExceedsVideoHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = warningAmber
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isSequencePlaying) hmaColors.brandAccent else MaterialTheme.colorScheme.surface,
                            border = if (isSequencePlaying) null else BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !batchVoiceState.isBatchRunning) {
                                    togglePlayAllSequence()
                                }
                                .testTag("voices_play_all_sequence_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isSequencePlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = if (isSequencePlaying) strings.voiceStopSequence else strings.voicePlayAllSequence,
                                    tint = if (isSequencePlaying) Color.White else hmaColors.brandAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isSequencePlaying) strings.voiceStopSequence else strings.voicePlayAllSequence,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isSequencePlaying) Color.White else hmaColors.brandAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, hmaColors.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !isExportingWav && !batchVoiceState.isBatchRunning) {
                                    stopAllVoicePlayback()
                                    onExportCombinedWav()
                                }
                                .testTag("voices_save_combined_wav_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isExportingWav) {
                                    CircularProgressIndicator(
                                        color = hmaColors.brandAccent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.SaveAlt,
                                        contentDescription = strings.voiceSaveCombinedWav,
                                        tint = hmaColors.brandAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isExportingWav) strings.voicePreparingWavStatus else strings.voiceSaveCombinedWav,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Row 2: Line Count (left) | Pencil Edit | Reset All (when clips exist) | Generate All OR Stop
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "$doneCount/$totalCount ${strings.voiceLinesUnit}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            Spacer(modifier = Modifier.weight(1f))

            // Pencil Edit Lines Circle Button
            Surface(
                shape = CircleShape,
                color = softPeachBg,
                modifier = Modifier
                    .size(40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(enabled = !batchVoiceState.isBatchRunning) {
                        stopAllVoicePlayback()
                        editingScriptDraft = voiceLines.joinToString("\n")
                        showEditLinesDialog = true
                    }
                    .testTag("voices_edit_lines_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = strings.voiceEditLinesTitle,
                        tint = hmaColors.brandAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (doneCount > 0 && !batchVoiceState.isBatchRunning) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = hmaColors.neutralPillBg,
                    modifier = Modifier
                        .height(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            stopAllVoicePlayback()
                            onResetAllLines()
                        }
                        .testTag("voices_reset_all_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = strings.voiceResetAllAction,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = strings.voiceResetAllAction,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            if (batchVoiceState.isBatchRunning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = hmaColors.brandAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (uiLanguage == AppUiLanguage.BURMESE) {
                            "${strings.voiceRemainingLabel} $remainingCount ${strings.voiceLinesUnit}"
                        } else {
                            "$remainingCount ${strings.voiceRemainingLabel}"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = softStopBg,
                        modifier = Modifier
                            .height(40.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onStopBatch)
                            .testTag("voices_stop_batch_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .border(1.8.dp, hmaColors.brandAccent, RoundedCornerShape(2.5.dp))
                            )
                            Text(
                                text = strings.sheetStopButton,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp
                                ),
                                color = hmaColors.brandAccent
                            )
                        }
                    }
                }
            } else if (remainingCount > 0 || voiceLines.isEmpty()) {
                val buttonLabel = if (doneCount in 1 until totalCount) {
                    String.format(Locale.getDefault(), strings.voiceBatchResumeFormat, remainingCount)
                } else {
                    strings.voiceBatchGenerateAll
                }
                Button(
                    onClick = {
                        stopAllVoicePlayback()
                        onGenerateAllLines()
                    },
                    enabled = voiceLines.isNotEmpty() && remainingCount > 0,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = hmaColors.brandAccent,
                        contentColor = Color.White,
                        disabledContainerColor = hmaColors.brandAccent.copy(alpha = 0.45f),
                        disabledContentColor = Color.White.copy(alpha = 0.85f)
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("voices_generate_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        if (!audioError.isNullOrBlank()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = audioError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // 2-Column Script Line Grid OR Friendly Empty State
        if (voiceLines.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = hmaColors.brandAccent,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = strings.voiceNoLinesYet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onGoToScriptTab,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = hmaColors.brandAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(strings.sheetScriptTab, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 200.dp, max = 520.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                itemsIndexed(
                    items = filteredIndexedLines,
                    key = { _, pair -> pair.first },
                    span = { pos, _ ->
                        val isLastOdd = filteredIndexedLines.size % 2 == 1 && pos == filteredIndexedLines.lastIndex
                        GridItemSpan(if (isLastOdd) maxLineSpan else 1)
                    }
                ) { _, (index, lineText) ->
                    val clip = batchVoiceState.lineAudioMap[index]
                    val isActiveLine = batchVoiceState.activeLineIndex == index
                    val isPlayingThis = playingLineIndex == index

                    VoiceLineGridCard(
                        lineNumber = index + 1,
                        lineText = lineText,
                        clip = clip,
                        uiLanguage = uiLanguage,
                        strings = strings,
                        liveSpeedForPersona = clip?.let {
                            voiceSpeedMap[it.voicePersona]
                                ?: if (it.voicePersona == selectedPersona) playbackSpeed else it.speed
                        },
                        isGenerating = isActiveLine,
                        isBatchRunning = batchVoiceState.isBatchRunning,
                        isPlaying = isPlayingThis,
                        playProgress = if (isPlayingThis) playProgress else 0f,
                        onClick = {
                            if (clip != null) {
                                togglePlayLine(index, clip)
                            } else {
                                stopAllVoicePlayback()
                                onGenerateSingleLine(index, lineText)
                            }
                        },
                        onRegenerateClick = {
                            stopAllVoicePlayback()
                            onGenerateSingleLine(index, lineText)
                        }
                    )
                }
            }
        }
    }

    if (showVoicePicker) {
        VoicePickerBottomSheet(
            uiLanguage = uiLanguage,
            strings = strings,
            selectedPersona = selectedPersona,
            playbackSpeed = playbackSpeed,
            batchVoiceState = batchVoiceState,
            previewCandidateText = previewScriptLine,
            previewSourceLabel = if (!previewScriptLine.isNullOrBlank()) {
                strings.voicePreviewSourceScript
            } else {
                strings.voicePreviewSourceSample
            },
            onSelectPersona = onSelectPersona,
            onRequestSample = onRequestSample,
            onClearPreviewState = onClearPreviewState,
            onShowToast = onShowToast,
            onDismiss = { showVoicePicker = false }
        )
    }

    if (showEditLinesDialog) {
        AlertDialog(
            onDismissRequest = { showEditLinesDialog = false },
            title = { Text(strings.voiceEditLinesTitle) },
            text = {
                OutlinedTextField(
                    value = editingScriptDraft,
                    onValueChange = { editingScriptDraft = it },
                    label = { Text(strings.sheetManualBodyLabel) },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voices_edit_lines_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateVoiceLines(editingScriptDraft)
                        showEditLinesDialog = false
                    },
                    enabled = editingScriptDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = hmaColors.brandAccent,
                        contentColor = Color.White
                    )
                ) {
                    Text(strings.sheetSaveManualButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditLinesDialog = false }) {
                    Text(strings.closeLabel)
                }
            }
        )
    }
}

@Composable
private fun VoiceLineGridCard(
    lineNumber: Int,
    lineText: String,
    clip: GeneratedAudioClip?,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    liveSpeedForPersona: Float?,
    isGenerating: Boolean,
    isBatchRunning: Boolean,
    isPlaying: Boolean,
    playProgress: Float,
    onClick: () -> Unit,
    onRegenerateClick: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val cardBg = hmaColors.cardSurface
    val badgeBg = when {
        clip != null || isPlaying -> hmaColors.softAccentBg
        else -> hmaColors.neutralPillBg
    }
    val badgeTextColor = when {
        clip != null || isPlaying -> hmaColors.brandAccent
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isPlaying || isGenerating) 1.4.dp else 1.dp,
            color = if (isPlaying || isGenerating) hmaColors.brandAccent else hmaColors.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !isGenerating, onClick = onClick)
            .testTag("voice_line_card_$lineNumber")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lineNumber.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                ),
                                color = badgeTextColor
                            )
                        }

                        if (clip != null) {
                            val voiceShort = if (uiLanguage == AppUiLanguage.BURMESE) {
                                clip.voicePersona.displayNameMm.substringBefore(" (")
                            } else {
                                clip.voicePersona.displayNameEn.substringBefore(" (")
                            }
                            Text(
                                text = "$voiceShort · ${formatSpeedBadge(liveSpeedForPersona ?: clip.speed)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (clip != null && !isGenerating && !isBatchRunning) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(hmaColors.neutralPillBg)
                                    .clickable(onClick = onRegenerateClick)
                                    .testTag("voice_regenerate_line_$lineNumber"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = strings.voiceRegenerateLineAction,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        when {
                            isGenerating -> {
                                CircularProgressIndicator(
                                    color = hmaColors.brandAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            isPlaying -> {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(hmaColors.brandAccent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Pause,
                                        contentDescription = "Pause",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            clip != null -> {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(hmaColors.successInk),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Generated",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = "Generate audio",
                                    tint = if (isBatchRunning) {
                                        hmaColors.brandAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = lineText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isGenerating) {
                LinearProgressIndicator(
                    color = hmaColors.brandAccent,
                    trackColor = hmaColors.brandAccent.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            } else if (isPlaying) {
                LinearProgressIndicator(
                    progress = { playProgress.coerceIn(0.05f, 1f) },
                    color = hmaColors.brandAccent,
                    trackColor = hmaColors.brandAccent.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }
    }
}
