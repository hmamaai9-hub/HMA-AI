package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.media.VideoProcessor
import com.example.data.model.AppUiLanguage
import com.example.data.model.ExternalSubtitleTrack
import com.example.data.model.GeneratedRecap
import com.example.data.model.MediaPrepProgress
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapRequestConfig
import com.example.data.model.RecapTone
import com.example.data.model.VideoSelection
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.StudioUiState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.model.DetectedSpeakerRoster
import com.example.data.model.TimelineClip
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StudioScriptTabContent(
    video: VideoSelection,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    config: RecapRequestConfig,
    studioUiState: StudioUiState,
    prepProgress: MediaPrepProgress,
    externalSubtitleTrack: ExternalSubtitleTrack?,
    isImportingSubtitle: Boolean,
    subtitleImportError: String?,
    speakerRoster: DetectedSpeakerRoster,
    isManualMode: Boolean,
    activeRecap: GeneratedRecap?,
    isRefining: Boolean = false,
    refineError: String? = null,
    onImportSubtitle: () -> Unit,
    onUpdateSubtitleOffset: (Long) -> Unit,
    onRemoveSubtitle: () -> Unit,
    onSelectOutputLanguage: (RecapOutputLanguage) -> Unit,
    onSelectTone: (RecapTone) -> Unit,
    onSelectLength: (RecapLength) -> Unit,
    onUpdateCustomFocus: (String) -> Unit,
    onToggleManualMode: (Boolean) -> Unit,
    onAutoGenerate: () -> Unit,
    onCancelGeneration: () -> Unit,
    onBuildManualPrompt: () -> String,
    onImportManualAnswer: (String, () -> Unit) -> Unit,
    onOpenExternalAi: (String) -> Unit,
    onSaveManualScript: (String, String) -> Unit,
    onRefineRecap: (String) -> Unit = {},
    onClearRefineError: () -> Unit = {},
    onGoToVoices: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val clipboardManager = LocalClipboardManager.current

    var showSegmentMenu by remember { mutableStateOf(false) }
    var showToneMenu by remember { mutableStateOf(false) }
    var showCustomFocus by remember(video.uriString) { mutableStateOf(config.customFocus.isNotBlank()) }
    var manualAnswerDraft by remember(video.uriString) { mutableStateOf("") }
    var showDirectEditor by remember(video.uriString) { mutableStateOf(false) }
    var manualHookDraft by remember(video.uriString) { mutableStateOf(activeRecap?.openingHook.orEmpty()) }
    var manualBodyDraft by remember(video.uriString) {
        mutableStateOf(activeRecap?.beats?.joinToString("\n") { it.narration }.orEmpty())
    }
    var refineInstructionDraft by remember(video.uriString) { mutableStateOf("") }
    var wasRefining by remember { mutableStateOf(false) }

    LaunchedEffect(isRefining, refineError) {
        if (wasRefining && !isRefining && refineError == null) {
            refineInstructionDraft = ""
        }
        wasRefining = isRefining
    }

    LaunchedEffect(activeRecap?.id, activeRecap?.openingHook, activeRecap?.beats) {
        if (activeRecap != null) {
            manualHookDraft = activeRecap.openingHook
            manualBodyDraft = activeRecap.beats.joinToString("\n") { it.narration }
        } else {
            manualHookDraft = ""
            manualBodyDraft = ""
        }
    }

    val launchExternalAiWithPrompt: (String) -> Unit = { provider ->
        val promptText = onBuildManualPrompt()
        if (promptText.isNotBlank()) {
            clipboardManager.setText(AnnotatedString(promptText))
            onShowToast(strings.manualPromptCopiedToast)
        }
        onOpenExternalAi(provider)
    }

    val isBusy = studioUiState is StudioUiState.PreparingMedia ||
        studioUiState is StudioUiState.Generating ||
        prepProgress.isPreparing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Row: CC Output Language + Parts Pill (left) and Narration Style Pill (right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                val langCode = when (config.outputLanguage) {
                    RecapOutputLanguage.BURMESE -> "MM"
                    RecapOutputLanguage.BILINGUAL -> "MM+EN"
                    RecapOutputLanguage.ENGLISH -> "EN"
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = hmaColors.softAccentBg,
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { showSegmentMenu = true }
                        .testTag("sheet_cc_parts_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ClosedCaption,
                            contentDescription = null,
                            tint = hmaColors.brandAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        val partsChipText = if (uiLanguage == AppUiLanguage.BURMESE) {
                            "$langCode · အပိုင်း ${config.length.targetBeats} ခု"
                        } else {
                            "$langCode · ${config.length.targetBeats} ${strings.sheetPartsSuffix}"
                        }
                        Text(
                            text = partsChipText,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showSegmentMenu,
                    onDismissRequest = { showSegmentMenu = false }
                ) {
                    RecapOutputLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (uiLanguage == AppUiLanguage.BURMESE) lang.labelMm else lang.labelEn,
                                    fontWeight = if (config.outputLanguage == lang) FontWeight.Bold else FontWeight.Normal,
                                    color = if (config.outputLanguage == lang) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                onSelectOutputLanguage(lang)
                                showSegmentMenu = false
                            }
                        )
                    }
                    RecapLength.entries.forEach { length ->
                        DropdownMenuItem(
                            text = {
                                val label = if (uiLanguage == AppUiLanguage.BURMESE) length.labelMm else length.labelEn
                                val unitLabel = if (uiLanguage == AppUiLanguage.BURMESE) {
                                    "အပိုင်း ${length.targetBeats} ခု"
                                } else {
                                    "${length.targetBeats} ${strings.sheetPartsSuffix}"
                                }
                                Text(
                                    text = "$label ($unitLabel)",
                                    fontWeight = if (config.length == length) FontWeight.Bold else FontWeight.Normal,
                                    color = if (config.length == length) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                onSelectLength(length)
                                showSegmentMenu = false
                            }
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = hmaColors.neutralPillBg,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { showToneMenu = !showToneMenu }
                    .testTag("sheet_tone_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (uiLanguage == AppUiLanguage.BURMESE) {
                            config.tone.labelMm
                        } else {
                            config.tone.labelEn
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (showToneMenu) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Exact 4-Style Floating Card Dropdown (matching Reference Screenshot 1)
        AnimatedVisibility(visible = showToneMenu) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("style_dropdown_card")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RecapTone.entries.forEach { tone ->
                        val isSelected = config.tone == tone
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) hmaColors.neutralPillBg else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectTone(tone)
                                    showToneMenu = false
                                }
                                .testTag("style_option_${tone.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (uiLanguage == AppUiLanguage.BURMESE) tone.labelMm else tone.labelEn,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 15.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = hmaColors.brandAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val durationLabel = VideoProcessor.formatTimecode(video.durationMs)
        val promptCoverageText = if (externalSubtitleTrack != null && externalSubtitleTrack.cueCount > 0) {
            String.format(
                Locale.getDefault(),
                strings.promptSubtitlesReadyFormat,
                externalSubtitleTrack.cueCount,
                durationLabel
            )
        } else {
            String.format(
                Locale.getDefault(),
                strings.promptScenesReadyFormat,
                config.length.targetBeats,
                durationLabel
            )
        }

        // Readiness Line 1: Real Subtitle Cue Count OR Scene Parts + Time Span
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = hmaColors.successInk,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = promptCoverageText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val speakerLineText = when {
            speakerRoster.isAnalyzing && speakerRoster.voiceCount <= 0 -> strings.analyzingSpeakersNotice
            speakerRoster.voiceCount > 0 && speakerRoster.characterSummary.isNotBlank() -> String.format(
                Locale.getDefault(),
                strings.promptSpeakersDetectedFormat,
                speakerRoster.voiceCount,
                speakerRoster.characterSummary
            )
            speakerRoster.voiceCount > 0 -> String.format(
                Locale.getDefault(),
                strings.promptSpeakersCountOnlyFormat,
                speakerRoster.voiceCount
            )
            else -> strings.sheetAudioScenesReadyNotice
        }

        // Readiness Line 2: Real Auto-Detected Speakers & V1/V2 Roster
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.RecordVoiceOver,
                contentDescription = null,
                tint = hmaColors.successInk,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(16.dp)
            )
            Text(
                text = speakerLineText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (video.durationMs >= 10L * 60_000L || config.length.chapterCount > 1) {
            val chapCount = config.length.chapterCount.coerceAtLeast(if (video.durationMs >= 30L * 60_000L) 5 else 3)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = hmaColors.softAccentBg,
                border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = String.format(
                        Locale.getDefault(),
                        strings.longMovieAutoDetectedFormat,
                        durationLabel,
                        chapCount,
                        config.length.targetBeats
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = hmaColors.brandAccent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }

        if (!isBusy && (!isManualMode || externalSubtitleTrack != null)) {
            ExternalSubtitleSyncCard(
                track = externalSubtitleTrack,
                isImporting = isImportingSubtitle,
                errorMessage = subtitleImportError,
                strings = strings,
                onImportClick = onImportSubtitle,
                onUpdateOffsetMs = onUpdateSubtitleOffset,
                onRemoveTrack = onRemoveSubtitle
            )
        }

        if (!isBusy) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = hmaColors.neutralPillBg,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (config.customFocus.isNotBlank()) hmaColors.brandAccent.copy(alpha = 0.4f) else hmaColors.cardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 36.dp)
                            .clickable { showCustomFocus = !showCustomFocus }
                            .testTag("sheet_custom_focus_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.directorFocusLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (config.customFocus.isNotBlank()) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = if (showCustomFocus) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(visible = showCustomFocus) {
                        OutlinedTextField(
                            value = config.customFocus,
                            onValueChange = onUpdateCustomFocus,
                            placeholder = {
                                Text(
                                    text = strings.directorFocusPlaceholder,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = hmaColors.cardSurface,
                                unfocusedContainerColor = hmaColors.cardSurface,
                                focusedBorderColor = hmaColors.brandAccent,
                                unfocusedBorderColor = hmaColors.cardBorder
                            ),
                            minLines = 1,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_custom_focus_input")
                        )
                    }
                }
            }
        }

        // Error banner if Gemini failed
        if (studioUiState is StudioUiState.Error) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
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
                        text = studioUiState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Live Elapsed Timer when busy
        var elapsedSec by remember(prepProgress.startedAtMs, isBusy) { mutableLongStateOf(0L) }
        LaunchedEffect(isBusy, prepProgress.startedAtMs) {
            if (!isBusy || prepProgress.startedAtMs <= 0L) {
                elapsedSec = 0L
                return@LaunchedEffect
            }
            while (isBusy) {
                elapsedSec = ((System.currentTimeMillis() - prepProgress.startedAtMs) / 1000L).coerceAtLeast(0L)
                delay(500L)
            }
        }

        // Swap cleanly between Ready ("Auto စာသား" + Manual) and Active Streaming Soft-Peach Card
        if (isBusy) {
            val targetParts = prepProgress.targetParts.coerceAtLeast(config.length.targetBeats)
            val completedParts = prepProgress.completedParts.coerceIn(0, targetParts)
            val progressFraction = prepProgress.progress.coerceIn(0.01f, 0.99f)
            val percentInt = (progressFraction * 100).toInt().coerceIn(1, 99)

            val pulseTransition = rememberInfiniteTransition(label = "stream_dot")
            val dotAlpha by pulseTransition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot_alpha"
            )

            val peachCardBg = hmaColors.softAccentBg
            val stopButtonBg = if (hmaColors.isDark) {
                Color(0xFF4C1D24)
            } else {
                Color(0xFFFADAD2)
            }
            val stopButtonContent = if (hmaColors.isDark) {
                Color(0xFFFCA5A5)
            } else {
                Color(0xFFC83E2B)
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = peachCardBg,
                border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_streaming_progress_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeEngineLabel = config.aiEngine.badgeLabel
                        Text(
                            text = if (uiLanguage == AppUiLanguage.BURMESE) {
                                "$activeEngineLabel က အပိုင်း $targetParts ခု (1-$targetParts) ကို ရေးနေသည်..."
                            } else {
                                "$activeEngineLabel is writing $targetParts parts (1-$targetParts)..."
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (prepProgress.totalChapters > 1) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = hmaColors.brandAccent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = String.format(
                                        Locale.getDefault(),
                                        strings.chapterProgressBadgeFormat,
                                        prepProgress.currentChapter.coerceAtLeast(1),
                                        prepProgress.totalChapters
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = hmaColors.brandAccent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(hmaColors.brandAccent.copy(alpha = dotAlpha))
                        )
                        Text(
                            text = prepProgress.statusText.ifBlank {
                                if (uiLanguage == AppUiLanguage.BURMESE) {
                                    "${config.aiEngine.badgeLabel} က အပိုင်း 1-$targetParts ၏ အခန်းများကို ဖတ်နေသည်..."
                                } else {
                                    "${config.aiEngine.badgeLabel} is reading scenes 1-$targetParts..."
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val mins = elapsedSec / 60L
                        val secs = elapsedSec % 60L
                        Text(
                            text = String.format(Locale.US, "%d:%02d", mins, secs),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        color = hmaColors.brandAccent,
                        trackColor = hmaColors.cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                    )

                    Text(
                        text = if (uiLanguage == AppUiLanguage.BURMESE) {
                            "$percentInt% · အပိုင်း $targetParts ခုအနက် $completedParts ခု ရပြီ"
                        } else {
                            "$percentInt% · $completedParts of $targetParts parts ready"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = stopButtonBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onCancelGeneration)
                            .testTag("sheet_stop_generation_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .border(1.8.dp, stopButtonContent, RoundedCornerShape(3.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.sheetStopButton,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = stopButtonContent
                            )
                        }
                    }

                    Text(
                        text = strings.sheetKeepOpenNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Ready State: Solid Charcoal CTA ("Auto စာသား" or "ChatGPT ဖွင့်ရန်") + "Manual" Switch
            val readyAutoContainer = if (hmaColors.isDark) hmaColors.brandAccent else Color(0xFF1A1614)
            val readyAutoContent = Color.White

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isManualMode) {
                    Button(
                        onClick = { launchExternalAiWithPrompt("chatgpt") },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = readyAutoContainer,
                            contentColor = readyAutoContent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("sheet_open_chatgpt_button")
                    ) {
                        OpenAiSwirlIcon(
                            tint = readyAutoContent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.manualOpenAiButton,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Button(
                        onClick = onAutoGenerate,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = readyAutoContainer,
                            contentColor = readyAutoContent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("sheet_auto_generate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.sheetAutoScriptButton,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.sheetManualLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = isManualMode,
                        onCheckedChange = onToggleManualMode,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = hmaColors.brandAccent
                        ),
                        modifier = Modifier.testTag("sheet_manual_switch")
                    )
                }
            }

            // Dynamic helper caption matching Auto or Manual mode & active AI engine
            val autoHelperText = if (config.aiEngine.badgeLabel != "Gemini AI") {
                strings.sheetAutoHelperCaption.replace("Gemini AI", config.aiEngine.badgeLabel)
            } else {
                strings.sheetAutoHelperCaption
            }
            Text(
                text = if (isManualMode) strings.manualOpenAiCaption else autoHelperText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Previous Answer Indicator when in Auto mode
            if (!isManualMode && activeRecap != null && activeRecap.beats.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = hmaColors.successInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = String.format(
                            Locale.getDefault(),
                            strings.previousAnswerPartsFormat,
                            activeRecap.beats.size
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Manual Mode Step 1 & Step 2 + Direct Answer Input Box (matching Reference Screenshots 2 & 3)
        AnimatedVisibility(visible = isManualMode && !isBusy) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Step 1 Row: [1] [ Prompt ကူးရန် ] [ChatGPT Icon] [Gemini Icon]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(hmaColors.softAccentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "1",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = hmaColors.brandAccent
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hmaColors.softAccentBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                val promptText = onBuildManualPrompt()
                                if (promptText.isNotBlank()) {
                                    clipboardManager.setText(AnnotatedString(promptText))
                                    onShowToast(strings.manualPromptCopiedToast)
                                }
                            }
                            .testTag("manual_copy_prompt_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.manualCopyPromptButton,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                ),
                                color = hmaColors.brandAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = hmaColors.neutralPillBg,
                        border = BorderStroke(1.dp, hmaColors.cardBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { launchExternalAiWithPrompt("chatgpt") }
                            .testTag("manual_launch_chatgpt_icon")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            OpenAiSwirlIcon(
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = hmaColors.neutralPillBg,
                        border = BorderStroke(1.dp, hmaColors.cardBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { launchExternalAiWithPrompt("gemini") }
                            .testTag("manual_launch_gemini_icon")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            GeminiSparkleIcon(
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Step 2 Row: [2] [ အဖြေ ပြန်ထည့်ရန် ]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(hmaColors.softAccentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "2",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = hmaColors.brandAccent
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hmaColors.softAccentBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                val pasted = clipboardManager.getText()?.text?.trim().orEmpty()
                                val target = pasted.ifBlank { manualAnswerDraft.trim() }
                                if (target.isBlank()) {
                                    onShowToast(strings.manualAnswerEmptyToast)
                                } else {
                                    manualAnswerDraft = target
                                    onImportManualAnswer(target) {
                                        manualAnswerDraft = ""
                                    }
                                }
                            }
                            .testTag("manual_paste_answer_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = null,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.manualPasteAnswerButton,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                ),
                                color = hmaColors.brandAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Dynamic "✓ ယခင် အဖြေမှ အပိုင်း X ခု" when an active recap exists
                if (activeRecap != null && activeRecap.beats.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = hmaColors.successInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = String.format(
                                Locale.getDefault(),
                                strings.previousAnswerPartsFormat,
                                activeRecap.beats.size
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Direct Answer Paste Input Box ("သို့မဟုတ် အဖြေကို ဒီမှာ ထည့်ပါ")
                OutlinedTextField(
                    value = manualAnswerDraft,
                    onValueChange = { manualAnswerDraft = it },
                    placeholder = {
                        Text(
                            text = strings.manualAnswerInputHint,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = hmaColors.neutralPillBg,
                        unfocusedContainerColor = hmaColors.neutralPillBg,
                        focusedBorderColor = hmaColors.brandAccent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_answer_input")
                )

                AnimatedVisibility(visible = manualAnswerDraft.isNotBlank()) {
                    Button(
                        onClick = {
                            onImportManualAnswer(manualAnswerDraft) {
                                manualAnswerDraft = ""
                            }
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = hmaColors.brandAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("manual_apply_answer_button")
                    ) {
                        Text(
                            text = strings.manualApplyAnswerButton,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Hybrid Direct Opening Hook & Script Editor
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = hmaColors.cardSurface,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .clickable { showDirectEditor = !showDirectEditor }
                                .testTag("manual_direct_editor_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.sheetDirectEditorToggle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = if (showDirectEditor) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(visible = showDirectEditor) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = strings.sheetManualHookLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = hmaColors.brandAccent
                                )
                                OutlinedTextField(
                                    value = manualHookDraft,
                                    onValueChange = { manualHookDraft = it },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = hmaColors.neutralPillBg,
                                        unfocusedContainerColor = hmaColors.neutralPillBg,
                                        focusedBorderColor = hmaColors.brandAccent,
                                        unfocusedBorderColor = Color.Transparent
                                    ),
                                    minLines = 1,
                                    maxLines = 3,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_hook_input")
                                )

                                Text(
                                    text = strings.sheetManualBodyLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = hmaColors.brandAccent
                                )
                                OutlinedTextField(
                                    value = manualBodyDraft,
                                    onValueChange = { manualBodyDraft = it },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = hmaColors.neutralPillBg,
                                        unfocusedContainerColor = hmaColors.neutralPillBg,
                                        focusedBorderColor = hmaColors.brandAccent,
                                        unfocusedBorderColor = Color.Transparent
                                    ),
                                    minLines = 4,
                                    maxLines = 8,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_script_body_input")
                                )

                                Button(
                                    onClick = {
                                        onSaveManualScript(manualHookDraft, manualBodyDraft)
                                        onShowToast(strings.sheetSavedManualToast)
                                    },
                                    enabled = manualHookDraft.isNotBlank() || manualBodyDraft.isNotBlank(),
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = hmaColors.brandAccent,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("manual_save_script_button")
                                ) {
                                    Text(
                                        text = strings.sheetSaveManualButton,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Generated Script Preview Card (when recap exists)
        if (activeRecap != null && !isBusy) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = activeRecap.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (activeRecap.openingHook.isNotBlank()) {
                        Text(
                            text = activeRecap.openingHook,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = hmaColors.brandAccent
                        )
                    }
                    activeRecap.beats.forEachIndexed { idx, beat ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${idx + 1}. ${beat.timecode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = beat.narration,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // AI Script Refine Bar (Quick Presets + Custom Instruction)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = hmaColors.neutralPillBg,
                        border = BorderStroke(1.dp, hmaColors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("script_refine_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoFixHigh,
                                        contentDescription = null,
                                        tint = hmaColors.brandAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = strings.refineTitle,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (isRefining) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = hmaColors.brandAccent
                                    )
                                }
                            }

                            val quickRefines = listOf(
                                Triple(
                                    strings.refineQuickShorter,
                                    "Shorten the narration concisely for a tight 45-second recap while preserving the ending twist and aligned subtitles.",
                                    "script_refine_chip_shorter"
                                ),
                                Triple(
                                    strings.refineQuickPunchy,
                                    "Make the opening hook and scene narrations more dramatic, tense, and engaging.",
                                    "script_refine_chip_punchy"
                                ),
                                Triple(
                                    strings.refineQuickBurmese,
                                    "Polish the script into vivid, natural spoken Burmese storytelling flow.",
                                    "script_refine_chip_burmese"
                                )
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                quickRefines.forEach { (chipLabel, promptInstruction, tag) ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = hmaColors.cardSurface,
                                        border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(50))
                                            .clickable(enabled = !isRefining) {
                                                refineInstructionDraft = chipLabel
                                                onRefineRecap(promptInstruction)
                                            }
                                            .testTag(tag)
                                    ) {
                                        Text(
                                            text = chipLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isRefining) MaterialTheme.colorScheme.onSurfaceVariant else hmaColors.brandAccent,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }

                            if (!refineError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = refineError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = onClearRefineError,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = strings.closeLabel,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = refineInstructionDraft,
                                    onValueChange = { refineInstructionDraft = it },
                                    enabled = !isRefining,
                                    placeholder = {
                                        Text(
                                            text = strings.refinePlaceholder,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = hmaColors.cardSurface,
                                        unfocusedContainerColor = hmaColors.cardSurface,
                                        focusedBorderColor = hmaColors.brandAccent,
                                        unfocusedBorderColor = hmaColors.cardBorder
                                    ),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("script_refine_input")
                                )
                                Button(
                                    onClick = { onRefineRecap(refineInstructionDraft) },
                                    enabled = !isRefining && refineInstructionDraft.isNotBlank(),
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = hmaColors.brandAccent,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("script_refine_submit_button")
                                ) {
                                    Text(
                                        text = strings.refineApplyButton,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(activeRecap.toPlainScript()))
                                onShowToast(strings.copiedScriptToast)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.copyScriptButton, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onGoToVoices,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = hmaColors.brandAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.sheetSendToVoicesButton, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenAiSwirlIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val strokeWidth = w * 0.095f
        val rOuter = w * 0.38f
        val rInner = w * 0.16f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        for (i in 0 until 6) {
            val angleDeg = i * 60.0
            val rad = Math.toRadians(angleDeg)
            val radNext = Math.toRadians(angleDeg + 75.0)
            val startX = cx + (rInner * cos(rad)).toFloat()
            val startY = cy + (rInner * sin(rad)).toFloat()
            val midX = cx + (rOuter * cos(rad + 0.35)).toFloat()
            val midY = cy + (rOuter * sin(rad + 0.35)).toFloat()
            val endX = cx + (rOuter * 0.85f * cos(radNext)).toFloat()
            val endY = cy + (rOuter * 0.85f * sin(radNext)).toFloat()

            val path = Path().apply {
                moveTo(startX, startY)
                quadraticTo(midX, midY, endX, endY)
            }
            drawPath(path = path, color = tint, style = stroke)
        }
        drawCircle(
            color = tint,
            radius = rInner * 0.9f,
            center = Offset(cx, cy),
            style = stroke
        )
    }
}

@Composable
private fun GeminiSparkleIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val path = Path().apply {
            moveTo(cx, 0f)
            quadraticTo(cx, cy, w, cy)
            quadraticTo(cx, cy, cx, h)
            quadraticTo(cx, cy, 0f, cy)
            quadraticTo(cx, cy, cx, 0f)
            close()
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun StudioEditTabContent(
    video: VideoSelection,
    strings: StudioStrings,
    activeRecap: GeneratedRecap?,
    timelineClips: List<TimelineClip>,
    readyVoicesCount: Int,
    totalVoiceLinesCount: Int,
    onOpenEditorRoom: () -> Unit,
    onGoToVoices: () -> Unit,
    onAutoGenerateSubtitles: () -> Unit,
    onExportSrt: (GeneratedRecap) -> Unit,
    onGenerateNow: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (readyVoicesCount > 0) {
            Spacer(modifier = Modifier.height(4.dp))
            // Hero Coral Gradient Pill: Open Editor Room
            Surface(
                shape = RoundedCornerShape(50),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .height(54.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(hmaColors.brandAccent, WarmAmber)
                        )
                    )
                    .clickable(onClick = onOpenEditorRoom)
                    .testTag("sheet_open_editor_room_button"),
                color = Color.Transparent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCut,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.openEditorRoomButton,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = Color.White
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = hmaColors.successInk,
                    modifier = Modifier.size(16.dp)
                )
                val readyCountText = String.format(
                    Locale.getDefault(),
                    strings.allVoicesReadyFormat,
                    readyVoicesCount
                )
                Text(
                    text = readyCountText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (totalVoiceLinesCount > 0) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = hmaColors.brandAccent,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = strings.tabAudio,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Button(
                onClick = onGoToVoices,
                colors = ButtonDefaults.buttonColors(
                    containerColor = hmaColors.brandAccent,
                    contentColor = Color.White
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text(strings.sheetVoicesTab, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = hmaColors.brandAccent,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = strings.voiceNoLinesYet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onGenerateNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = hmaColors.brandAccent,
                    contentColor = Color.White
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.sheetAutoScriptButton, fontWeight = FontWeight.SemiBold)
            }
        }

        if (activeRecap != null) {
            val cues = activeRecap.subtitles
            val totalSubtitleDurationMs = (cues.maxOfOrNull { it.endMs }
                ?: timelineClips.sumOf { it.timelineDurationMs }
                .takeIf { it > 0L }
                ?: video.durationMs)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_subtitles_sync_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Subtitles,
                            contentDescription = null,
                            tint = hmaColors.brandAccent,
                            modifier = Modifier.size(19.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.editTabSubtitlesTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (cues.isNotEmpty()) {
                                    String.format(
                                        Locale.getDefault(),
                                        strings.editTabSubtitlesSummaryFormat,
                                        cues.size,
                                        VideoProcessor.formatTimecode(totalSubtitleDurationMs)
                                    )
                                } else {
                                    strings.editTabSubtitlesMissingHint
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (cues.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = hmaColors.neutralPillBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                cues.take(2).forEach { cue ->
                                    Text(
                                        text = "${VideoProcessor.formatTimecode(cue.startMs)} → ${VideoProcessor.formatTimecode(cue.endMs)} · ${cue.text}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hmaColors.softAccentBg,
                        border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onAutoGenerateSubtitles)
                            .testTag("edit_auto_sync_subtitles_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = null,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.editorAutoGenSubtitlesButton,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = hmaColors.brandAccent,
                                maxLines = 1
                            )
                        }
                    }

                    if (cues.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(activeRecap.toSrtString()))
                                    onShowToast(strings.copiedSrtToast)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("edit_copy_srt_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.copySrtButton, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onExportSrt(activeRecap) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("edit_save_srt_button")
                            ) {
                                Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.exportSrtButton, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
