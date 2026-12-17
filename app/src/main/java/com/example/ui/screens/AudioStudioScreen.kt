package com.example.ui.screens

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.data.model.GeneratedRecap
import com.example.data.model.VoicePersona
import com.example.ui.components.StudioProcessingCard
import com.example.ui.components.VoiceAvatarOrb
import com.example.ui.components.VoicePickerBottomSheet
import com.example.ui.components.VoiceSpeedSliderControl
import com.example.ui.components.formatSpeedBadge
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun AudioStudioScreen(
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    audioTextInput: String,
    selectedPersona: VoicePersona,
    playbackSpeed: Float,
    voiceSpeedMap: Map<VoicePersona, Float>,
    isGeneratingAudio: Boolean,
    isExportingWav: Boolean,
    audioError: String?,
    audioClips: List<GeneratedAudioClip>,
    activeRecap: GeneratedRecap?,
    batchVoiceState: BatchVoiceState,
    useNavigationRail: Boolean,
    onAudioTextChange: (String) -> Unit,
    onSelectPersona: (VoicePersona) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectSpeedForPersona: (VoicePersona, Float) -> Unit,
    onGenerateAudio: () -> Unit,
    onLoadRecapText: () -> Unit,
    onDeleteClip: (GeneratedAudioClip) -> Unit,
    onExportWav: (GeneratedAudioClip) -> Unit,
    onExportSrt: (GeneratedRecap) -> Unit,
    onRequestSample: suspend (VoicePersona, String?) -> File?,
    onClearPreviewState: () -> Unit,
    onClearError: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hmaColors = LocalHmaColors.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var showVoicePicker by remember { mutableStateOf(false) }
    var showRecapSheet by remember { mutableStateOf(false) }

    var playingClipId by remember { mutableStateOf<Long?>(null) }
    var isPlayingQuickPreview by remember { mutableStateOf(false) }
    var playProgress by remember { mutableFloatStateOf(0f) }
    var previewJob by remember { mutableStateOf<Job?>(null) }

    val fallbackScriptLine = remember(activeRecap) {
        activeRecap?.subtitles?.firstOrNull()?.text?.trim()?.takeIf { it.isNotEmpty() }
            ?: activeRecap?.beats?.firstOrNull()?.narration?.trim()?.takeIf { it.isNotEmpty() }
    }
    val previewCandidateText = remember(audioTextInput, fallbackScriptLine) {
        audioTextInput.trim().takeIf { it.isNotEmpty() } ?: fallbackScriptLine
    }
    val previewSourceLabel = when {
        audioTextInput.isNotBlank() -> strings.voicePreviewSourceCustom
        fallbackScriptLine != null -> strings.voicePreviewSourceScript
        else -> strings.voicePreviewSourceSample
    }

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
                    playingClipId = null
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

    LaunchedEffect(playingClipId, isPlayingQuickPreview, playbackSpeed, voiceSpeedMap, audioClips) {
        exoPlayer.volume = 1.0f
        val activeClip = playingClipId?.let { id -> audioClips.firstOrNull { it.id == id } }
        val activeSpeed = when {
            isPlayingQuickPreview -> playbackSpeed
            activeClip != null -> voiceSpeedMap[activeClip.voicePersona] ?: activeClip.speed
            else -> playbackSpeed
        }.coerceIn(0.5f, 2.0f)
        exoPlayer.playbackParameters = PlaybackParameters(activeSpeed, 1.0f)
        while (playingClipId != null || isPlayingQuickPreview) {
            if (exoPlayer.isPlaying) {
                val dur = exoPlayer.duration.coerceAtLeast(1L)
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                playProgress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            delay(75L)
        }
        playProgress = 0f
    }

    fun stopAudioPlayback() {
        previewJob?.cancel()
        previewJob = null
        runCatching {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
        playingClipId = null
        isPlayingQuickPreview = false
        playProgress = 0f
        onClearPreviewState()
    }

    fun togglePlayClip(clip: GeneratedAudioClip) {
        if (playingClipId == clip.id) {
            stopAudioPlayback()
            return
        }
        stopAudioPlayback()
        runCatching {
            val file = File(clip.filePath)
            require(file.exists()) { "Audio file not found" }
            val effectiveSpeed = (voiceSpeedMap[clip.voicePersona] ?: clip.speed).coerceIn(0.5f, 2.0f)
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            exoPlayer.volume = 1.0f
            exoPlayer.playbackParameters = PlaybackParameters(effectiveSpeed, 1.0f)
            exoPlayer.prepare()
            boostHelper.attach(exoPlayer.audioSessionId)
            exoPlayer.play()
            playingClipId = clip.id
            playProgress = 0f
        }.onFailure { err ->
            playingClipId = null
            playProgress = 0f
            onShowSnackbar(err.localizedMessage ?: "Unable to play audio")
        }
    }

    fun toggleQuickPreview() {
        if (isPlayingQuickPreview) {
            stopAudioPlayback()
            return
        }
        stopAudioPlayback()
        previewJob = scope.launch {
            val file = onRequestSample(selectedPersona, previewCandidateText)
            if (file == null || !file.exists()) {
                onShowSnackbar("Unable to play voice preview")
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
                onShowSnackbar(err.localizedMessage ?: "Audio preview error")
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Top Per-Voice Playback Speed Card (0.5x – 2.0x Slider + Quick Presets + Active Recap Chip)
            val activeVoiceLabel = if (uiLanguage == AppUiLanguage.BURMESE) {
                selectedPersona.displayNameMm
            } else {
                selectedPersona.displayNameEn
            }
            val activeVoiceAccent = Color(selectedPersona.accentHex)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                shadowElevation = if (hmaColors.isDark) 0.dp else 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceSpeedSliderControl(
                        title = "$activeVoiceLabel · ${strings.speedLabel}",
                        speed = playbackSpeed,
                        resetLabel = strings.voiceSpeedResetLabel,
                        accentColor = activeVoiceAccent,
                        onSpeedChange = onSelectSpeed,
                        compact = true,
                        showPresets = true,
                        testTagPrefix = "audio_speed"
                    )

                    if (activeRecap != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = hmaColors.softAccentBg,
                                border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .height(36.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { showRecapSheet = true }
                                    .testTag("view_active_recap_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Description,
                                        contentDescription = null,
                                        tint = hmaColors.brandAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.viewRecapScriptChip,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = hmaColors.brandAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Error banner if audio generation fails
            if (!audioError.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = audioError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearError) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Center Area: Empty State OR Audio Clips List
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (audioClips.isEmpty() && !isGeneratingAudio) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(hmaColors.softAccentBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = strings.audioEmptyMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isGeneratingAudio) {
                            item {
                                StudioProcessingCard(statusMessage = strings.generatingVoiceStatus)
                            }
                        }

                        items(audioClips, key = { it.id }) { clip ->
                            val isPlaying = playingClipId == clip.id
                            val clipSpeed = (voiceSpeedMap[clip.voicePersona] ?: clip.speed).coerceIn(0.5f, 2.0f)
                            AudioTrackCard(
                                clip = clip,
                                uiLanguage = uiLanguage,
                                strings = strings,
                                isPlaying = isPlaying,
                                isExportingWav = isExportingWav,
                                progress = if (isPlaying) playProgress else 0f,
                                activePlaybackSpeed = clipSpeed,
                                onSpeedChange = { spd -> onSelectSpeedForPersona(clip.voicePersona, spd) },
                                onTogglePlay = { togglePlayClip(clip) },
                                onExportWav = { onExportWav(clip) },
                                onDelete = {
                                    if (isPlaying) togglePlayClip(clip)
                                    onDeleteClip(clip)
                                }
                            )
                        }
                    }
                }
            }

            // Bottom Dock matching Screenshot 2: Voice Persona Pill + Burmese Input + Coral Waveform Button
            val bottomDockPadding = if (useNavigationRail) 12.dp else 86.dp
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .let { mod ->
                        if (useNavigationRail) mod else mod.windowInsetsPadding(WindowInsets.navigationBars)
                    }
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomDockPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(visible = isPlayingQuickPreview || batchVoiceState.isLoadingPreview) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = hmaColors.softAccentBg,
                        border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_inline_preview_bar")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (batchVoiceState.isLoadingPreview && !isPlayingQuickPreview) {
                                        CircularProgressIndicator(
                                            color = hmaColors.brandAccent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.HighQuality,
                                            contentDescription = null,
                                            tint = hmaColors.brandAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isPlayingQuickPreview) {
                                            "${strings.voiceBurmeseClarityBadge} · ${strings.voicePreviewPlayingLabel}"
                                        } else {
                                            strings.generatingVoiceStatus
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = hmaColors.brandAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = hmaColors.brandAccent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { stopAudioPlayback() }
                                        .testTag("audio_stop_inline_preview_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Stop,
                                            contentDescription = strings.voiceStopPreviewAction,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = strings.sheetStopButton,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            if (isPlayingQuickPreview) {
                                LinearProgressIndicator(
                                    progress = { playProgress.coerceIn(0.03f, 1f) },
                                    color = hmaColors.brandAccent,
                                    trackColor = hmaColors.brandAccent.copy(alpha = 0.2f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Quick Free Male (Thiha) Chip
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
                            .height(42.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                stopAudioPlayback()
                                onSelectPersona(VoicePersona.THIHA_FREE)
                            }
                            .testTag("audio_quick_voice_thiha")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 6.dp, end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VoiceAvatarOrb(persona = VoicePersona.THIHA_FREE, size = 26.dp)
                            Text(
                                text = strings.voiceQuickMaleChip,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (thihaSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (thihaSelected) thihaAccent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }

                    // Quick Free Female (Nilar) Chip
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
                            .height(42.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                stopAudioPlayback()
                                onSelectPersona(VoicePersona.NILAR_FREE)
                            }
                            .testTag("audio_quick_voice_nilar")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 6.dp, end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VoiceAvatarOrb(persona = VoicePersona.NILAR_FREE, size = 26.dp)
                            Text(
                                text = strings.voiceQuickFemaleChip,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (nilarSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (nilarSelected) nilarAccent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }

                    // Voice Persona Picker Pill -> opens full VoicePickerBottomSheet
                    val voicePillBg = if (hmaColors.isDark) hmaColors.cardSurface else Color(0xFFF4F4F5)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = voicePillBg,
                        border = if (hmaColors.isDark) BorderStroke(1.dp, hmaColors.cardBorder) else null,
                        modifier = Modifier
                            .height(42.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                stopAudioPlayback()
                                showVoicePicker = true
                            }
                            .testTag("voice_persona_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 6.dp, end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VoiceAvatarOrb(
                                persona = selectedPersona,
                                size = 28.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.voiceMoreVoicesChip,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Quick Preview Listen Pill
                    val isLoadingQuick = batchVoiceState.isLoadingPreview && !isPlayingQuickPreview
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isPlayingQuickPreview) hmaColors.brandAccent else hmaColors.softAccentBg,
                        border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .height(42.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !isLoadingQuick && !isGeneratingAudio) {
                                toggleQuickPreview()
                            }
                            .testTag("audio_quick_preview_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            when {
                                isLoadingQuick -> {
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
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = strings.voicePreviewAction,
                                        tint = hmaColors.brandAccent,
                                        modifier = Modifier.size(16.dp)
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

                    if (activeRecap != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = hmaColors.neutralPillBg,
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onLoadRecapText)
                                .testTag("load_recap_into_audio_chip")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.useActiveRecapChip,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Burmese Input Pill + Coral Waveform Generate Button
                val inputPillBg = if (hmaColors.isDark) hmaColors.cardSurface else Color(0xFFF4F4F5)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = inputPillBg,
                        border = if (hmaColors.isDark) BorderStroke(1.dp, hmaColors.cardBorder) else null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp, max = 112.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (audioTextInput.isEmpty()) {
                                Text(
                                    text = strings.burmeseTextPlaceholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = audioTextInput,
                                onValueChange = onAudioTextChange,
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(hmaColors.brandAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("audio_burmese_input")
                            )
                        }
                    }

                    val canGenerate = audioTextInput.isNotBlank() && !isGeneratingAudio
                    val mutedGenerateColor = hmaColors.brandAccent.copy(alpha = 0.48f)
                    Surface(
                        shape = CircleShape,
                        color = if (canGenerate) hmaColors.brandAccent else mutedGenerateColor,
                        modifier = Modifier
                            .size(52.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(enabled = canGenerate, onClick = onGenerateAudio)
                            .testTag("generate_audio_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isGeneratingAudio) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = "Generate audio",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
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
            previewCandidateText = previewCandidateText,
            previewSourceLabel = previewSourceLabel,
            onSelectPersona = onSelectPersona,
            onRequestSample = onRequestSample,
            onClearPreviewState = onClearPreviewState,
            onShowToast = onShowSnackbar,
            onDismiss = { showVoicePicker = false }
        )
    }

    if (showRecapSheet && activeRecap != null) {
        AlertDialog(
            onDismissRequest = { showRecapSheet = false },
            title = { Text(activeRecap.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = activeRecap.openingHook,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = hmaColors.brandAccent
                        )
                    }
                    items(activeRecap.beats) { beat ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = beat.timecode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = beat.narration,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(activeRecap.toPlainScript()))
                            onShowSnackbar(strings.copiedScriptToast)
                        }
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.copyScriptButton)
                    }
                    Button(
                        onClick = {
                            showRecapSheet = false
                            onExportSrt(activeRecap)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = hmaColors.brandAccent)
                    ) {
                        Text(strings.exportSrtButton, color = Color.White)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecapSheet = false }) {
                    Text(strings.closeLabel)
                }
            }
        )
    }
}

@Composable
private fun AudioTrackCard(
    clip: GeneratedAudioClip,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    isPlaying: Boolean,
    isExportingWav: Boolean,
    progress: Float,
    activePlaybackSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onExportWav: () -> Unit,
    onDelete: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val personaColor = Color(clip.voicePersona.accentHex)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = hmaColors.cardSurface,
        border = BorderStroke(1.dp, if (isPlaying) hmaColors.brandAccent else hmaColors.cardBorder),
        shadowElevation = if (hmaColors.isDark) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audio_clip_card_${clip.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(personaColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = hmaColors.brandAccent,
                            modifier = Modifier
                                .size(42.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePlay)
                                .testTag("play_audio_btn_${clip.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column {
                            val effectiveDurMs = (clip.durationMs / activePlaybackSpeed.coerceIn(0.5f, 2.0f))
                                .toLong()
                                .coerceAtLeast(300L)
                            Text(
                                text = "${if (uiLanguage == AppUiLanguage.BURMESE) clip.voicePersona.displayNameMm else clip.voicePersona.displayNameEn} · ${formatSpeedBadge(activePlaybackSpeed)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = personaColor
                            )
                            Text(
                                text = GeneratedRecap.formatShortTime(effectiveDurMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onExportWav,
                            enabled = !isExportingWav,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            if (isExportingWav) {
                                CircularProgressIndicator(
                                    color = hmaColors.brandAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.SaveAlt,
                                    contentDescription = strings.exportWavButton,
                                    tint = hmaColors.brandAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.exportWavButton,
                                fontSize = 12.sp,
                                color = hmaColors.brandAccent
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete clip",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = clip.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (isPlaying) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = hmaColors.brandAccent,
                            trackColor = hmaColors.cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        VoiceSpeedSliderControl(
                            title = strings.speedLabel,
                            speed = activePlaybackSpeed,
                            resetLabel = strings.voiceSpeedResetLabel,
                            accentColor = personaColor,
                            onSpeedChange = onSpeedChange,
                            compact = true,
                            showPresets = false,
                            testTagPrefix = "player_card_${clip.id}_speed"
                        )
                    }
                }
            }
        }
    }
}
