package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AppUiLanguage
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorStylingTab
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors

/**
 * Unified 6-tab inline bottom styling sheet anchored over the timeline area so the upper
 * video preview remains completely visible, undimmed, and interactive for dragging logos
 * and resizing the subtitle blur box in real time.
 */
@Composable
fun EditorStylingBottomSheet(
    activeTab: EditorStylingTab,
    settings: EditorExportSettings,
    aspectMode: EditorAspectMode,
    defaultTitleFallback: String,
    previewThumbnail: Bitmap?,
    unusedGapCount: Int,
    originalDurationMs: Long,
    trimmedDurationMs: Long,
    maxBodyHeight: Dp = 320.dp,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onSelectTab: (EditorStylingTab) -> Unit,
    onUpdateSettings: (EditorExportSettings) -> Unit,
    onSelectAspectMode: (EditorAspectMode) -> Unit,
    onToggleRemoveUnused: (Boolean) -> Unit,
    onPickCustomLogo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    val isBurmese = uiLanguage == AppUiLanguage.BURMESE

    BackHandler(onBack = onDismiss)

    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 18.dp,
        border = BorderStroke(1.dp, hmaColors.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(top = 12.dp, bottom = 14.dp)
        ) {
            // Top 6-Tab Pill Strip + Circular Close Button (matching sample screenshots)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = hmaColors.neutralPillBg,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        EditorStylingTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val tabLabel = if (isBurmese) tab.labelMm else tab.labelEn
                            val icon = when (tab) {
                                EditorStylingTab.CAPTIONS -> Icons.Filled.ClosedCaption
                                EditorStylingTab.TITLE -> Icons.Filled.Title
                                EditorStylingTab.LOGO -> Icons.Filled.Image
                                EditorStylingTab.VIDEO -> Icons.Filled.Movie
                                EditorStylingTab.FRAME -> Icons.Filled.CropSquare
                                EditorStylingTab.COLOR -> Icons.Filled.Palette
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) hmaColors.brandAccent else Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onSelectTab(tab) }
                                    .testTag("styling_tab_${tab.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (selected) 14.dp else 11.dp,
                                        vertical = 8.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tabLabel,
                                        tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (selected) {
                                        Text(
                                            text = tabLabel,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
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
                        .clickable(onClick = onDismiss)
                        .testTag("styling_sheet_close_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.closeLabel,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Tab Body (bounded dynamically below Play/Pause transport bar)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxBodyHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                when (activeTab) {
                    EditorStylingTab.CAPTIONS -> CaptionsTabContent(
                        settings = settings,
                        uiLanguage = uiLanguage,
                        strings = strings,
                        onUpdateSettings = onUpdateSettings
                    )
                    EditorStylingTab.TITLE -> TitleTabContent(
                        settings = settings,
                        defaultTitleFallback = defaultTitleFallback,
                        strings = strings,
                        onUpdateSettings = onUpdateSettings
                    )
                    EditorStylingTab.LOGO -> LogoTabContent(
                        settings = settings,
                        strings = strings,
                        onUpdateSettings = onUpdateSettings,
                        onPickCustomLogo = onPickCustomLogo
                    )
                    EditorStylingTab.VIDEO -> VideoTabContent(
                        aspectMode = aspectMode,
                        settings = settings,
                        unusedGapCount = unusedGapCount,
                        originalDurationMs = originalDurationMs,
                        trimmedDurationMs = trimmedDurationMs,
                        uiLanguage = uiLanguage,
                        strings = strings,
                        onSelectAspectMode = onSelectAspectMode,
                        onUpdateSettings = onUpdateSettings,
                        onToggleRemoveUnused = onToggleRemoveUnused
                    )
                    EditorStylingTab.FRAME -> FrameTabContent(
                        settings = settings,
                        strings = strings,
                        onUpdateSettings = onUpdateSettings
                    )
                    EditorStylingTab.COLOR -> ColorTabContent(
                        settings = settings,
                        previewThumbnail = previewThumbnail,
                        uiLanguage = uiLanguage,
                        strings = strings,
                        onUpdateSettings = onUpdateSettings
                    )
                }
            }
        }
    }
}
