package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.example.data.model.VoicePersona
import com.example.data.model.VoiceTier
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VoicePickerBottomSheet(
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    selectedPersona: VoicePersona,
    playbackSpeed: Float,
    batchVoiceState: BatchVoiceState,
    previewCandidateText: String?,
    previewSourceLabel: String,
    onSelectPersona: (VoicePersona) -> Unit,
    onRequestSample: suspend (VoicePersona, String?) -> File?,
    onClearPreviewState: () -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hmaColors = LocalHmaColors.current
    val scope = rememberCoroutineScope()
    val pickerSnackbarHostState = remember { SnackbarHostState() }

    val showPickerNotice: (String) -> Unit = remember(pickerSnackbarHostState, scope) {
        { msg ->
            if (msg.isNotBlank()) {
                scope.launch {
                    pickerSnackbarHostState.currentSnackbarData?.dismiss()
                    pickerSnackbarHostState.showSnackbar(msg)
                }
            }
        }
    }

    var playingPersona by remember { mutableStateOf<VoicePersona?>(null) }
    var playProgress by remember { mutableFloatStateOf(0f) }
    var useLiveText by remember(previewCandidateText) {
        mutableStateOf(!previewCandidateText.isNullOrBlank())
    }
    var previewJob by remember { mutableStateOf<Job?>(null) }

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
                    playingPersona = null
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
            onClearPreviewState()
        }
    }

    LaunchedEffect(playingPersona, playbackSpeed) {
        exoPlayer.volume = 1.0f
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed.coerceIn(0.5f, 2.0f), 1.0f)
        while (playingPersona != null) {
            if (exoPlayer.isPlaying) {
                val dur = exoPlayer.duration.coerceAtLeast(1L)
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                playProgress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            delay(65L)
        }
        playProgress = 0f
    }

    fun stopActivePreview() {
        previewJob?.cancel()
        previewJob = null
        runCatching {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
        playingPersona = null
        playProgress = 0f
        onClearPreviewState()
    }

    fun handlePreviewClick(persona: VoicePersona) {
        if (playingPersona == persona) {
            stopActivePreview()
            return
        }
        stopActivePreview()

        val activeText = if (useLiveText && !previewCandidateText.isNullOrBlank()) {
            previewCandidateText
        } else {
            null
        }

        previewJob = scope.launch {
            val file = onRequestSample(persona, activeText)
            if (file == null || !file.exists()) {
                showPickerNotice("Unable to play voice preview")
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
                playingPersona = persona
                playProgress = 0f
            }.onFailure { err ->
                playingPersona = null
                playProgress = 0f
                onClearPreviewState()
                showPickerNotice(err.localizedMessage ?: "Audio preview error")
            }
        }
    }

    val liteVoices = remember { VoicePersona.entries.filter { it.tier == VoiceTier.LITE } }
    val standardVoices = remember { VoicePersona.entries.filter { it.tier == VoiceTier.STANDARD } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Header Row: "အသံ ရွေးပါ" + Close X
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.voicePickerTitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    shape = CircleShape,
                    color = hmaColors.neutralPillBg,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .testTag("voice_picker_close_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.closeLabel,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Preview Source Banner: Shows whether preview plays Custom/Script text or Burmese studio sample
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = hmaColors.softAccentBg,
                border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.22f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_preview_source_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                imageVector = Icons.Filled.HighQuality,
                                contentDescription = null,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.voiceBurmeseClarityBadge,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = hmaColors.brandAccent
                            )
                        }

                        if (!previewCandidateText.isNullOrBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PreviewSourceToggleChip(
                                    label = strings.voiceUseLiveTextChip,
                                    selected = useLiveText,
                                    onClick = {
                                        if (!useLiveText) {
                                            stopActivePreview()
                                            useLiveText = true
                                        }
                                    },
                                    modifier = Modifier.testTag("preview_source_live_chip")
                                )
                                PreviewSourceToggleChip(
                                    label = strings.voiceUseSampleChip,
                                    selected = !useLiveText,
                                    onClick = {
                                        if (useLiveText) {
                                            stopActivePreview()
                                            useLiveText = false
                                        }
                                    },
                                    modifier = Modifier.testTag("preview_source_sample_chip")
                                )
                            }
                        }
                    }

                    Text(
                        text = if (useLiveText && !previewCandidateText.isNullOrBlank()) {
                            previewSourceLabel
                        } else {
                            strings.voicePreviewSourceSample
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (useLiveText && !previewCandidateText.isNullOrBlank()) {
                        Text(
                            text = "“${previewCandidateText.trim()}”",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Lite Tier Section
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.voiceLiteTierTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = strings.voiceLiteTierDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            liteVoices.forEach { persona ->
                VoiceOptionCard(
                    persona = persona,
                    uiLanguage = uiLanguage,
                    strings = strings,
                    isSelected = selectedPersona == persona,
                    isLoadingPreview = batchVoiceState.isLoadingPreview && batchVoiceState.previewingPersona == persona,
                    isPlayingPreview = playingPersona == persona,
                    playProgress = if (playingPersona == persona) playProgress else 0f,
                    onSelect = {
                        stopActivePreview()
                        onSelectPersona(persona)
                        onDismiss()
                    },
                    onPlayClick = { handlePreviewClick(persona) }
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Standard Tier Section
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.voiceStandardTierTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = strings.voiceStandardTierDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            standardVoices.forEach { persona ->
                VoiceOptionCard(
                    persona = persona,
                    uiLanguage = uiLanguage,
                    strings = strings,
                    isSelected = selectedPersona == persona,
                    isLoadingPreview = batchVoiceState.isLoadingPreview && batchVoiceState.previewingPersona == persona,
                    isPlayingPreview = playingPersona == persona,
                    playProgress = if (playingPersona == persona) playProgress else 0f,
                    onSelect = {
                        stopActivePreview()
                        onSelectPersona(persona)
                        onDismiss()
                    },
                    onPlayClick = { handlePreviewClick(persona) }
                )
            }
        }

            SnackbarHost(
                hostState = pickerSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun PreviewSourceToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, hmaColors.cardBorder),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun VoiceAvatarOrb(
    persona: VoicePersona,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val baseDeep = Color(persona.accentHex)
    val silkHighlight = Color(persona.secondaryHex)
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    ) {
        val w = this.size.width
        val h = this.size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(baseDeep.copy(alpha = 0.95f), silkHighlight, baseDeep),
                start = Offset(0f, h),
                end = Offset(w, 0f)
            )
        )
        val band1 = Path().apply {
            moveTo(-w * 0.15f, h * 0.65f)
            quadraticTo(w * 0.35f, h * 0.35f, w * 1.15f, h * 0.18f)
        }
        drawPath(
            path = band1,
            color = Color.White.copy(alpha = 0.32f),
            style = Stroke(width = w * 0.24f, cap = StrokeCap.Round)
        )
        val band2 = Path().apply {
            moveTo(-w * 0.1f, h * 0.92f)
            quadraticTo(w * 0.48f, h * 0.62f, w * 1.1f, h * 0.50f)
        }
        drawPath(
            path = band2,
            color = silkHighlight.copy(alpha = 0.55f),
            style = Stroke(width = w * 0.14f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun VoiceOptionCard(
    persona: VoicePersona,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    isSelected: Boolean,
    isLoadingPreview: Boolean,
    isPlayingPreview: Boolean,
    playProgress: Float,
    onSelect: () -> Unit,
    onPlayClick: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val cardBg = if (hmaColors.isDark) hmaColors.cardSurface else Color(0xFFF6F6F7)
    val activeCardBg = hmaColors.cardSurface
    val playBg = if (isPlayingPreview) hmaColors.brandAccent else hmaColors.softAccentBg
    val border = BorderStroke(
        width = if (isSelected || isPlayingPreview) 1.6.dp else 1.dp,
        color = if (isSelected || isPlayingPreview) hmaColors.brandAccent else Color.Transparent
    )

    val nameLabel = if (uiLanguage == AppUiLanguage.BURMESE) persona.displayNameMm else persona.displayNameEn
    val genderLabel = if (uiLanguage == AppUiLanguage.BURMESE) persona.genderMm else persona.genderEn

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected || isPlayingPreview) activeCardBg else cardBg,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
            .testTag("voice_option_${persona.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left Avatar / Waveform Circle + Optional Selected Badge
            Box(modifier = Modifier.size(48.dp)) {
                VoiceAvatarOrb(
                    persona = persona,
                    size = 48.dp
                )

                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(hmaColors.brandAccent)
                            .border(1.5.dp, activeCardBg, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

            // Middle: Voice Name + FREE Badge + Gender + Waveform Strip
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = nameLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (persona.isFreeTier) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = hmaColors.successInk.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = strings.voiceFreeBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp
                                ),
                                color = hmaColors.successInk,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val roleLabel = if (uiLanguage == AppUiLanguage.BURMESE) persona.roleTagMm else persona.roleTagEn
                    Text(
                        text = if (roleLabel.isNotBlank()) "$genderLabel · $roleLabel" else genderLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                InteractiveWaveformStrip(
                    activeColor = hmaColors.brandAccent,
                    inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                    progress = if (isPlayingPreview) playProgress else 0f,
                    isPlaying = isPlayingPreview,
                    seed = persona.ordinal
                )
            }

            // Right Play / Pause / Spinner Preview Button (enabled on ALL voices including Lite)
            Surface(
                shape = CircleShape,
                color = playBg,
                modifier = Modifier
                    .size(44.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(enabled = !isLoadingPreview, onClick = onPlayClick)
                    .testTag("voice_preview_${persona.name.lowercase()}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    when {
                        isLoadingPreview -> {
                            CircularProgressIndicator(
                                color = hmaColors.brandAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        isPlayingPreview -> {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Pause preview",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Preview $nameLabel",
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveWaveformStrip(
    activeColor: Color,
    inactiveColor: Color,
    progress: Float,
    isPlaying: Boolean,
    seed: Int
) {
    val heights = remember(seed) {
        val pattern = listOf(
            0.18f, 0.18f, 0.55f, 0.78f, 0.55f, 0.22f, 0.18f, 0.42f, 0.78f, 0.96f,
            0.72f, 0.55f, 0.72f, 0.88f, 0.96f, 0.76f, 0.48f, 0.65f, 0.75f, 0.52f,
            0.68f, 0.36f, 0.18f, 0.18f, 0.18f
        )
        pattern.indices.map { i -> pattern[(i + seed * 3) % pattern.size] }
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val barCount = heights.size
        val step = size.width / barCount.toFloat()
        val barWidth = (step * 0.46f).coerceAtLeast(2.2.dp.toPx())
        heights.forEachIndexed { index, ratio ->
            val fraction = (index + 1).toFloat() / barCount.toFloat()
            val barColor = if (isPlaying && fraction <= progress.coerceAtLeast(0.06f)) {
                activeColor
            } else if (isPlaying) {
                activeColor.copy(alpha = 0.28f)
            } else {
                inactiveColor
            }
            val barHeight = (size.height * ratio).coerceAtLeast(2.8.dp.toPx())
            val x = index * step
            val y = (size.height - barHeight) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
