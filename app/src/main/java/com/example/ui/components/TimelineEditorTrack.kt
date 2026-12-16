package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.media.VideoProcessor
import com.example.data.model.AppUiLanguage
import com.example.data.model.EditorCaptionPosition
import com.example.data.model.EditorCaptionSize
import com.example.data.model.EditorCaptionStyle
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorExportState
import com.example.data.model.ExportedVideo
import com.example.data.model.TimelineClip
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EditorStatsStrip(
    clips: List<TimelineClip>,
    totalOutputMs: Long,
    uiLanguage: AppUiLanguage,
    estimatedSizeBytes: Long,
    sourceDurationMs: Long = totalOutputMs,
    resolutionHeight: Int = 720
) {
    val hmaColors = LocalHmaColors.current
    val pillBg = hmaColors.cardSurface
    val metrics = remember(clips, totalOutputMs, sourceDurationMs, estimatedSizeBytes, resolutionHeight) {
        com.example.data.media.SubtitleTimelineSyncer.computeTimelineMetrics(
            clips = clips,
            totalOutputMs = totalOutputMs,
            sourceDurationMs = sourceDurationMs,
            sourceFileSizeBytes = estimatedSizeBytes,
            resolutionHeight = resolutionHeight
        )
    }

    val statLabels = if (uiLanguage == AppUiLanguage.BURMESE) {
        listOf(
            Triple(Icons.Filled.FileUpload, "ဗီဒီယို ${metrics.estimatedMb} MB ခန့်", false),
            Triple(Icons.Filled.ContentCut, "${metrics.cutCount} နေရာ ဖြတ်", false),
            Triple(null, "စာကြောင်း ${metrics.totalClips} ကြောင်း", false),
            Triple(Icons.Filled.Speed, "${metrics.fastCount} ကြောင်း မြန်", true),
            Triple(null, "${metrics.slowCount} နေရာ နှေး", false),
            Triple(Icons.Filled.Link, "${metrics.chainedCount} ကြောင်း ဆက်", false)
        )
    } else {
        listOf(
            Triple(Icons.Filled.FileUpload, "~${metrics.estimatedMb} MB MP4", false),
            Triple(Icons.Filled.ContentCut, "${metrics.cutCount} cuts", false),
            Triple(null, "${metrics.totalClips} lines", false),
            Triple(Icons.Filled.Speed, "${metrics.fastCount} fast", true),
            Triple(null, "${metrics.slowCount} slowed", false),
            Triple(Icons.Filled.Link, "${metrics.chainedCount} chained", false)
        )
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(statLabels.size) { idx ->
            val (icon, text, _) = statLabels[idx]
            Surface(
                shape = RoundedCornerShape(50),
                color = pillBg,
                border = BorderStroke(1.dp, hmaColors.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun DualTrackTimelineRuler(
    clips: List<TimelineClip>,
    activeClipIndex: Int,
    playheadMs: Long,
    isPlaying: Boolean,
    scrollState: ScrollState,
    onSelectClip: (Int, TimelineClip) -> Unit,
    onScrubToMs: (Long) -> Unit = {}
) {
    val hmaColors = LocalHmaColors.current
    val density = LocalDensity.current

    // Compute exact dp width for every clip (min 58.dp so number + speed stay crisp)
    val clipWidthsDp: List<Dp> = clips.map { clip ->
        val sec = clip.timelineDurationMs / 1000f
        (sec * 34f).dp.coerceAtLeast(58.dp)
    }
    val clipGapDp = 4.dp
    val clipGapPx = with(density) { clipGapDp.toPx() }
    val clipWidthsPx = with(density) { clipWidthsDp.map { it.toPx() } }

    fun mapLocalXToTimelineMs(localX: Float): Long {
        if (clips.isEmpty()) return 0L
        var xCursor = 0f
        var timeCursor = 0L
        for (i in clips.indices) {
            val wPx = clipWidthsPx[i].coerceAtLeast(1f)
            val dur = clips[i].timelineDurationMs.coerceAtLeast(1L)
            if (localX <= xCursor + wPx || i == clips.lastIndex) {
                val frac = ((localX - xCursor) / wPx).coerceIn(0f, 1f)
                return timeCursor + (dur * frac).toLong()
            }
            xCursor += wPx + clipGapPx
            timeCursor += dur
        }
        return timeCursor
    }

    // Compute playhead X offset in Dp
    val playheadOffsetDp: Dp = run {
        var accMs = 0L
        var accDp = 16.dp
        for (i in clips.indices) {
            val dur = clips[i].timelineDurationMs.coerceAtLeast(1L)
            val w = clipWidthsDp[i]
            if (playheadMs <= accMs + dur || i == clips.lastIndex) {
                val frac = ((playheadMs - accMs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                accDp += w * frac
                break
            }
            accMs += dur
            accDp += w + clipGapDp
        }
        accDp
    }

    LaunchedEffect(activeClipIndex, isPlaying) {
        if (isPlaying && clips.isNotEmpty()) {
            val targetPx = with(density) { (playheadOffsetDp - 140.dp).coerceAtLeast(0.dp).toPx() }
            scrollState.animateScrollTo(targetPx.roundToInt())
        }
    }

    val videoTrackBg = hmaColors.softAccentBg
    val playheadColor = MaterialTheme.colorScheme.onBackground

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Interactive Time Ruler Row: tap or drag horizontally to scrub playhead
            Row(
                horizontalArrangement = Arrangement.spacedBy(clipGapDp),
                modifier = Modifier
                    .height(26.dp)
                    .pointerInput(clips, clipWidthsPx) {
                        detectTapGestures { offset ->
                            onScrubToMs(mapLocalXToTimelineMs(offset.x))
                        }
                    }
                    .pointerInput(clips, clipWidthsPx) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            onScrubToMs(mapLocalXToTimelineMs(change.position.x))
                        }
                    }
                    .testTag("timeline_scrub_ruler")
            ) {
                var runningMs = 0L
                clips.forEachIndexed { index, clip ->
                    val w = clipWidthsDp[index]
                    Box(
                        modifier = Modifier
                            .width(w)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = if (index == 0 || index % 2 == 0) {
                                VideoProcessor.formatTimecode(runningMs)
                            } else {
                                "|"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    runningMs += clip.timelineDurationMs
                }
            }

            // Track 1: Video Pacing Speed Segments (Warm sand-peach blocks)
            Row(horizontalArrangement = Arrangement.spacedBy(clipGapDp)) {
                clips.forEachIndexed { index, clip ->
                    val w = clipWidthsDp[index]
                    val speedStr = "${String.format(Locale.US, "%.2f", clip.videoSpeed).trimEnd('0').trimEnd('.')}x"
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = videoTrackBg,
                        modifier = Modifier
                            .width(w)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectClip(index, clip) }
                            .testTag("timeline_video_block_$index")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = speedStr,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                ),
                                color = if (hmaColors.isDark) hmaColors.brandAccent else hmaColors.brandDeep,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Track 2: Voiceover Clip Numbered Pills (Vibrant coral orange)
            Row(horizontalArrangement = Arrangement.spacedBy(clipGapDp)) {
                clips.forEachIndexed { index, clip ->
                    val w = clipWidthsDp[index]
                    val isActive = index == activeClipIndex
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (clip.isMuted) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        } else {
                            hmaColors.brandAccent
                        },
                        border = if (isActive) {
                            BorderStroke(2.2.dp, playheadColor)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .width(w)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectClip(index, clip) }
                            .testTag("timeline_audio_block_$index")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = clip.orderIndex.toString(),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Playhead Indicator Dot + Vertical Needle Line
        val playheadPx = with(density) { playheadOffsetDp.toPx().roundToInt() }
        Column(
            modifier = Modifier
                .offset { IntOffset(x = playheadPx - 5, y = 12) }
                .width(10.dp)
                .height(92.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(playheadColor)
            )
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight()
                    .background(playheadColor)
            )
        }
    }
}

@Composable
fun EditorSettingsDialog(
    settings: EditorExportSettings,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onApply: (EditorExportSettings) -> Unit,
    onOpenCaptionStudio: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    var resHeight by remember(settings) { mutableStateOf(settings.resolutionHeight) }
    var burnCaptions by remember(settings) { mutableStateOf(settings.burnCaptions) }
    var keepOrigAudio by remember(settings) { mutableStateOf(settings.includeOriginalAudio) }
    var draftStyleSettings by remember(settings) { mutableStateOf(settings) }
    var captionPosition by remember(settings) { mutableStateOf(settings.captionPosition) }
    var captionSize by remember(settings) { mutableStateOf(settings.captionSize) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editorSettingsTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.editorResolutionLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(480, 720, 1080).forEach { h ->
                        val selected = resHeight == h
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { resHeight = h }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${h}p",
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.editorBurnCaptionsLabel, modifier = Modifier.weight(1f))
                    Switch(
                        checked = burnCaptions,
                        onCheckedChange = { burnCaptions = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = hmaColors.brandAccent
                        )
                    )
                }

                AnimatedVisibility(visible = burnCaptions) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.editorCaptionStyleLabel, style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorCaptionStyle.entries.forEach { style ->
                                val selected = draftStyleSettings.captionStyle == style
                                val label = if (uiLanguage == AppUiLanguage.BURMESE) style.labelMm else style.labelEn
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { draftStyleSettings = draftStyleSettings.withPreset(style) }
                                        .testTag("settings_caption_style_${style.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = hmaColors.softAccentBg,
                            border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenCaptionStudio() }
                                .testTag("settings_open_caption_studio")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = strings.editorCaptionCustomizeLink,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = hmaColors.brandAccent,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Text(strings.editorCaptionPosLabel, style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorCaptionPosition.entries.forEach { pos ->
                                val selected = captionPosition == pos
                                val label = if (uiLanguage == AppUiLanguage.BURMESE) pos.labelMm else pos.labelEn
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { captionPosition = pos }
                                        .testTag("settings_caption_pos_${pos.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Text(strings.editorCaptionSizeLabel, style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorCaptionSize.entries.forEach { sz ->
                                val selected = captionSize == sz
                                val label = if (uiLanguage == AppUiLanguage.BURMESE) sz.labelMm else sz.labelEn
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { captionSize = sz }
                                        .testTag("settings_caption_size_${sz.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.editorKeepOrigAudioLabel, modifier = Modifier.weight(1f))
                    Switch(
                        checked = keepOrigAudio,
                        onCheckedChange = { keepOrigAudio = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = hmaColors.brandAccent
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(
                        draftStyleSettings.copy(
                            resolutionHeight = resHeight,
                            burnCaptions = burnCaptions,
                            includeOriginalAudio = keepOrigAudio,
                            captionPosition = captionPosition,
                            captionSize = captionSize
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = hmaColors.brandAccent,
                    contentColor = Color.White
                )
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.closeLabel)
            }
        }
    )
}

@Composable
fun EditorExportProgressDialog(
    exportState: EditorExportState,
    isMinimized: Boolean,
    strings: StudioStrings,
    onMinimize: () -> Unit,
    onCancel: () -> Unit,
    onShareExported: (ExportedVideo) -> Unit,
    onDoneExport: () -> Unit,
    onDismissError: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val coralAccent = hmaColors.brandAccent
    val softPeachBg = hmaColors.softAccentBg
    val neutralPillBg = hmaColors.neutralPillBg

    when (exportState) {
        is EditorExportState.Exporting -> {
            if (isMinimized) return
            var showDetails by remember { mutableStateOf(false) }

            Dialog(
                onDismissRequest = {},
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = hmaColors.cardSurface,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_rendering_dialog")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileUpload,
                                contentDescription = null,
                                tint = coralAccent,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = strings.exportRenderingTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${exportState.progressPercent}%",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (exportState.progressPercent / 100f).coerceIn(0.02f, 1f) },
                            color = coralAccent,
                            trackColor = hmaColors.cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )

                        Text(
                            text = strings.exportLocationDetailsToggle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = TextDecoration.Underline,
                                fontSize = 13.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showDetails = !showDetails }
                                .padding(vertical = 2.dp)
                                .testTag("export_details_toggle")
                        )

                        AnimatedVisibility(visible = showDetails) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = neutralPillBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = exportState.detailText.ifBlank {
                                        "Clips: ${exportState.totalClips} · ${exportState.elapsedSec}s"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Text(
                            text = strings.exportBackgroundHint,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = softPeachBg,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onMinimize)
                                    .testTag("export_pause_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Pause,
                                        contentDescription = null,
                                        tint = coralAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.exportPauseButton,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = coralAccent,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = neutralPillBg,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onCancel)
                                    .testTag("export_cancel_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = strings.exportCancelButton,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        is EditorExportState.Completed -> {
            Dialog(
                onDismissRequest = onDoneExport,
                properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = hmaColors.cardSurface,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_ready_dialog")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(hmaColors.successSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = hmaColors.successInk,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Text(
                            text = strings.exportReadyTitle,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = strings.exportReadyBody,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = String.format(
                                Locale.getDefault(),
                                strings.exportStatsFormat,
                                exportState.elapsedSec.coerceAtLeast(1),
                                exportState.clipCount.coerceAtLeast(1)
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = coralAccent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onShareExported(exportState.exportedVideo) }
                                    .testTag("export_ready_share_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Redo,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.exportShareButton,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = neutralPillBg,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onDoneExport)
                                    .testTag("export_ready_done_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = strings.exportDoneButton,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        is EditorExportState.Error -> {
            AlertDialog(
                onDismissRequest = onDismissError,
                title = { Text("Export Error") },
                text = { Text(exportState.message) },
                confirmButton = {
                    Button(
                        onClick = onDismissError,
                        colors = ButtonDefaults.buttonColors(containerColor = coralAccent)
                    ) {
                        Text(strings.closeLabel)
                    }
                }
            )
        }

        else -> Unit
    }
}
