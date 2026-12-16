package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.BatchVoiceState
import com.example.data.model.DetectedSpeakerRoster
import com.example.data.model.ExternalSubtitleTrack
import com.example.data.model.GeneratedRecap
import com.example.data.model.MediaPrepProgress
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapRequestConfig
import com.example.data.model.RecapTone
import com.example.data.model.TimelineClip
import com.example.data.model.VideoSelection
import com.example.data.model.VideoStudioTab
import com.example.data.model.VoicePersona
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LocalHmaColors
import com.example.ui.viewmodel.StudioUiState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoStudioBottomSheet(
    video: VideoSelection,
    activeTab: VideoStudioTab,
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
    voiceLines: List<String>,
    selectedPersona: VoicePersona,
    playbackSpeed: Float,
    voiceSpeedMap: Map<VoicePersona, Float> = emptyMap(),
    batchVoiceState: BatchVoiceState,
    timelineClips: List<TimelineClip>,
    isExportingWav: Boolean,
    audioError: String?,
    onDismiss: () -> Unit,
    onOpenHelp: () -> Unit,
    onSelectTab: (VideoStudioTab) -> Unit,
    onSelectAiEngine: (AiEngineMode) -> Unit,
    onSelectUiLanguage: (AppUiLanguage) -> Unit,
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
    onImportManualAnswer: (rawAnswer: String, onResult: (success: Boolean, message: String) -> Unit) -> Unit,
    onOpenExternalAi: (provider: String, onError: (String) -> Unit) -> Unit,
    onSaveManualScript: (String, String) -> Unit,
    onRefineRecap: (String) -> Unit = {},
    onClearRefineError: () -> Unit = {},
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
    onOpenEditorRoom: () -> Unit,
    onAutoGenerateSubtitles: () -> Unit,
    onExportSrt: (GeneratedRecap) -> Unit,
    voiceStatusEvents: Flow<String> = emptyFlow(),
    onShowToast: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hmaColors = LocalHmaColors.current
    val sheetSnackbarHostState = remember { SnackbarHostState() }
    val sheetScope = rememberCoroutineScope()

    val showSheetMessage: (String) -> Unit = remember(sheetSnackbarHostState, sheetScope) {
        { msg ->
            if (msg.isNotBlank()) {
                sheetScope.launch {
                    sheetSnackbarHostState.currentSnackbarData?.dismiss()
                    sheetSnackbarHostState.showSnackbar(msg)
                }
            }
        }
    }

    LaunchedEffect(voiceStatusEvents) {
        voiceStatusEvents.collect { notice ->
            showSheetMessage(notice)
        }
    }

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
                    .heightIn(min = 520.dp, max = 760.dp)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Header Row: Video Thumbnail + Title + Engine Pill + Language Pill + Help (?) + Close (x)
                StudioSheetHeaderRow(
                    video = video,
                    uiLanguage = uiLanguage,
                    strings = strings,
                    selectedEngine = config.aiEngine,
                    onSelectAiEngine = onSelectAiEngine,
                    onSelectUiLanguage = onSelectUiLanguage,
                    onOpenHelp = onOpenHelp,
                    onDismiss = onDismiss
                )

                // 2. Segmented 3-Tab Pill Bar: [ ဇာတ်ညွှန်း ] [ အသံများ ] [ တည်းဖြတ် ]
                StudioSegmentedTabRow(
                    activeTab = activeTab,
                    strings = strings,
                    onSelectTab = onSelectTab,
                    surfaceBg = hmaColors.neutralPillBg
                )

                // 3. Active Tab Content
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    when (activeTab) {
                        VideoStudioTab.SCRIPT -> StudioScriptTabContent(
                            video = video,
                            uiLanguage = uiLanguage,
                            strings = strings,
                            config = config,
                            studioUiState = studioUiState,
                            prepProgress = prepProgress,
                            externalSubtitleTrack = externalSubtitleTrack,
                            isImportingSubtitle = isImportingSubtitle,
                            subtitleImportError = subtitleImportError,
                            speakerRoster = speakerRoster,
                            isManualMode = isManualMode,
                            activeRecap = activeRecap,
                            isRefining = isRefining,
                            refineError = refineError,
                            onImportSubtitle = onImportSubtitle,
                            onUpdateSubtitleOffset = onUpdateSubtitleOffset,
                            onRemoveSubtitle = onRemoveSubtitle,
                            onSelectOutputLanguage = onSelectOutputLanguage,
                            onSelectTone = onSelectTone,
                            onSelectLength = onSelectLength,
                            onUpdateCustomFocus = onUpdateCustomFocus,
                            onToggleManualMode = onToggleManualMode,
                            onAutoGenerate = onAutoGenerate,
                            onCancelGeneration = onCancelGeneration,
                            onBuildManualPrompt = onBuildManualPrompt,
                            onImportManualAnswer = { rawAnswer, onSuccessClear ->
                                onImportManualAnswer(rawAnswer) { ok, msg ->
                                    if (ok) {
                                        onSuccessClear()
                                    }
                                    showSheetMessage(msg)
                                }
                            },
                            onOpenExternalAi = { provider ->
                                onOpenExternalAi(provider, showSheetMessage)
                            },
                            onSaveManualScript = onSaveManualScript,
                            onRefineRecap = onRefineRecap,
                            onClearRefineError = onClearRefineError,
                            onGoToVoices = {
                                onSelectTab(VideoStudioTab.VOICES)
                            },
                            onShowToast = showSheetMessage
                        )

                        VideoStudioTab.VOICES -> StudioVoicesTabContent(
                            uiLanguage = uiLanguage,
                            strings = strings,
                            voiceLines = voiceLines,
                            videoDurationMs = video.durationMs,
                            selectedPersona = selectedPersona,
                            playbackSpeed = playbackSpeed,
                            voiceSpeedMap = voiceSpeedMap,
                            batchVoiceState = batchVoiceState,
                            isExportingWav = isExportingWav,
                            audioError = audioError,
                            onSelectPersona = onSelectPersona,
                            onSelectSpeed = onSelectSpeed,
                            onGenerateAllLines = onGenerateAllLines,
                            onGenerateSingleLine = onGenerateSingleLine,
                            onStopBatch = onStopBatch,
                            onResetAllLines = onResetAllLines,
                            onExportCombinedWav = onExportCombinedWav,
                            onUpdateVoiceLines = onUpdateVoiceLines,
                            onRequestSample = onRequestSample,
                            onClearPreviewState = onClearPreviewState,
                            onGoToScriptTab = { onSelectTab(VideoStudioTab.SCRIPT) },
                            onShowToast = showSheetMessage
                        )

                        VideoStudioTab.EDIT -> StudioEditTabContent(
                            video = video,
                            strings = strings,
                            activeRecap = activeRecap,
                            timelineClips = timelineClips,
                            readyVoicesCount = batchVoiceState.lineAudioMap.size,
                            totalVoiceLinesCount = voiceLines.size,
                            onOpenEditorRoom = onOpenEditorRoom,
                            onGoToVoices = { onSelectTab(VideoStudioTab.VOICES) },
                            onAutoGenerateSubtitles = onAutoGenerateSubtitles,
                            onExportSrt = onExportSrt,
                            onGenerateNow = {
                                onSelectTab(VideoStudioTab.SCRIPT)
                                onAutoGenerate()
                            },
                            onShowToast = showSheetMessage
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            SnackbarHost(
                hostState = sheetSnackbarHostState,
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
private fun StudioSheetHeaderRow(
    video: VideoSelection,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    selectedEngine: AiEngineMode,
    onSelectAiEngine: (AiEngineMode) -> Unit,
    onSelectUiLanguage: (AppUiLanguage) -> Unit,
    onOpenHelp: () -> Unit,
    onDismiss: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    var showLangMenu by remember { mutableStateOf(false) }
    var showEngineMenu by remember { mutableStateOf(false) }
    val engineColor = if (selectedEngine == AiEngineMode.HMA_AI) {
        hmaColors.brandAccent
    } else {
        ElectricCyan
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Video Thumbnail
        Box(
            modifier = Modifier
                .size(width = 50.dp, height = 36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF14100E)),
            contentAlignment = Alignment.Center
        ) {
            if (video.thumbnail != null) {
                Image(
                    bitmap = video.thumbnail.asImageBitmap(),
                    contentDescription = video.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Movie,
                    contentDescription = null,
                    tint = hmaColors.brandAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Video Title / Hashtag Style Name
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.displayName,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Active AI Engine Dropdown Pill
        Box {
            Surface(
                shape = RoundedCornerShape(50),
                color = engineColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, engineColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .height(40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { showEngineMenu = true }
                    .testTag("sheet_engine_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(engineColor)
                    )
                    Text(
                        text = selectedEngine.badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = engineColor,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = strings.engineSwitcherTooltip,
                        tint = engineColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = showEngineMenu,
                onDismissRequest = { showEngineMenu = false }
            ) {
                AiEngineMode.entries.forEach { mode ->
                    val isSelected = selectedEngine == mode
                    val itemColor = if (mode == AiEngineMode.HMA_AI) hmaColors.brandAccent else ElectricCyan
                    val itemTitle = if (uiLanguage == AppUiLanguage.BURMESE) mode.displayNameMm else mode.displayNameEn
                    val itemTag = if (mode == AiEngineMode.HMA_AI) strings.engineHmaTag else strings.engineGeminiTag

                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = itemTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (isSelected) itemColor else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = itemTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (mode == AiEngineMode.HMA_AI) Icons.Filled.AutoAwesome else Icons.Filled.Memory,
                                contentDescription = null,
                                tint = itemColor,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = strings.engineActiveBadge,
                                    tint = itemColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            onSelectAiEngine(mode)
                            showEngineMenu = false
                        }
                    )
                }
            }
        }

        // Language Dropdown Pill (🇲🇲 v / 🇺🇸 v)
        Box {
            Surface(
                shape = RoundedCornerShape(50),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier
                    .height(40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { showLangMenu = true }
                    .testTag("sheet_language_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (uiLanguage == AppUiLanguage.BURMESE) "🇲🇲" else "🇺🇸",
                        fontSize = 15.sp
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = strings.uiLanguageTitle,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = showLangMenu,
                onDismissRequest = { showLangMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("🇲🇲 မြန်မာ (MM)") },
                    onClick = {
                        onSelectUiLanguage(AppUiLanguage.BURMESE)
                        showLangMenu = false
                    }
                )
                DropdownMenuItem(
                    text = { Text("🇺🇸 English (EN)") },
                    onClick = {
                        onSelectUiLanguage(AppUiLanguage.ENGLISH)
                        showLangMenu = false
                    }
                )
            }
        }

        // Help (?) Circle Button
        Surface(
            shape = CircleShape,
            color = hmaColors.cardSurface,
            border = BorderStroke(1.dp, hmaColors.cardBorder),
            modifier = Modifier
                .size(40.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(onClick = onOpenHelp)
                .testTag("sheet_help_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = strings.tabHelp,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        // Close (x) Circle Button
        Surface(
            shape = CircleShape,
            color = hmaColors.cardSurface,
            border = BorderStroke(1.dp, hmaColors.cardBorder),
            modifier = Modifier
                .size(40.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .testTag("sheet_close_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = strings.closeLabel,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun StudioSegmentedTabRow(
    activeTab: VideoStudioTab,
    strings: StudioStrings,
    onSelectTab: (VideoStudioTab) -> Unit,
    surfaceBg: Color
) {
    val hmaColors = LocalHmaColors.current
    val items = listOf(
        Triple(VideoStudioTab.SCRIPT, strings.sheetScriptTab, Icons.Filled.AutoAwesome),
        Triple(VideoStudioTab.VOICES, strings.sheetVoicesTab, Icons.Filled.GraphicEq),
        Triple(VideoStudioTab.EDIT, strings.sheetEditTab, Icons.Filled.ContentCut)
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = surfaceBg,
        border = BorderStroke(1.dp, hmaColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEach { (tab, label, icon) ->
                StudioSegmentItem(
                    label = label,
                    icon = icon,
                    selected = activeTab == tab,
                    selectedContainerColor = if (hmaColors.isDark) hmaColors.brandAccent else hmaColors.cardSurface,
                    selectedContentColor = if (hmaColors.isDark) Color.White else hmaColors.brandAccent,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_tab_${tab.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun StudioSegmentItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    selectedContainerColor: Color,
    selectedContentColor: Color,
    unselectedContentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) selectedContainerColor else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) selectedContentColor else unselectedContentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) selectedContentColor else unselectedContentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
