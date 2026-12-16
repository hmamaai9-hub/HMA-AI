package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.media.VideoProcessor
import com.example.data.model.AppUiLanguage
import com.example.data.model.CaptionCustomizationPalette
import com.example.data.model.ColorFilterPreset
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorFrameThickness
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VideoTabContent(
    aspectMode: EditorAspectMode,
    settings: EditorExportSettings,
    unusedGapCount: Int,
    originalDurationMs: Long,
    trimmedDurationMs: Long,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onSelectAspectMode: (EditorAspectMode) -> Unit,
    onUpdateSettings: (EditorExportSettings) -> Unit,
    onToggleRemoveUnused: (Boolean) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val isBurmese = uiLanguage == AppUiLanguage.BURMESE
    val transform = settings.videoTransform

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Ratio Selector (မူရင်း / 16:9 / 9:16 / 1:1)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = strings.videoRatioLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = hmaColors.neutralPillBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val ratios = listOf(
                        EditorAspectMode.ORIGINAL to if (isBurmese) "မူရင်း" else "Original",
                        EditorAspectMode.LANDSCAPE_16_9 to "16:9",
                        EditorAspectMode.VERTICAL_9_16 to "9:16",
                        EditorAspectMode.SQUARE_1_1 to "1:1"
                    )
                    ratios.forEach { (mode, label) ->
                        val selected = aspectMode == mode
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) hmaColors.brandAccent else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectAspectMode(mode) }
                                .testTag("style_video_ratio_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (mode != EditorAspectMode.ORIGINAL) {
                                    val iconTint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    val (wDp, hDp) = when (mode) {
                                        EditorAspectMode.LANDSCAPE_16_9 -> 14.dp to 9.dp
                                        EditorAspectMode.VERTICAL_9_16 -> 9.dp to 14.dp
                                        EditorAspectMode.SQUARE_1_1 -> 11.dp to 11.dp
                                        EditorAspectMode.ORIGINAL -> 12.dp to 12.dp
                                    }
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 5.dp)
                                            .size(width = wDp, height = hDp)
                                            .border(1.5.dp, iconTint, RoundedCornerShape(2.dp))
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Scale Zoom Strip (0.9x, 1.0x, 1.1x, 1.15x, 1.2x, 1.25x)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = strings.videoScaleLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = hmaColors.neutralPillBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val scales = listOf(0.9f, 1.0f, 1.1f, 1.15f, 1.2f, 1.25f)
                    scales.forEach { factor ->
                        val selected = kotlin.math.abs(transform.scale - factor) < 0.02f
                        val label = "${String.format(Locale.US, "%.2f", factor).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }}x"
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) hmaColors.brandAccent else Color.Transparent,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    onUpdateSettings(
                                        settings.copy(videoTransform = transform.copy(scale = factor))
                                    )
                                }
                                .testTag("style_video_scale_${factor.toString().replace('.', '_')}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Mirror Toggle (မှန်ပြောင်း)
        StudioOffOnToggleRow(
            label = strings.videoMirrorLabel,
            checked = transform.isMirrored,
            strings = strings,
            testTagPrefix = "style_video_mirror",
            onCheckedChange = { mirrored ->
                onUpdateSettings(settings.copy(videoTransform = transform.copy(isMirrored = mirrored)))
            }
        )

        // 4. Subtitle Blur Cover Box Toggle (စာတန်းဖုံးအကွက်)
        StudioOffOnToggleRow(
            label = strings.videoBlurBoxLabel,
            checked = transform.blurBoxEnabled,
            strings = strings,
            testTagPrefix = "style_video_blurbox",
            onCheckedChange = { enabled ->
                onUpdateSettings(settings.copy(videoTransform = transform.copy(blurBoxEnabled = enabled)))
            }
        )

        Text(
            text = strings.videoMirrorHint,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider(color = hmaColors.cardBorder)

        // 5. Remove Unused / Silent Gaps Toggle (မလိုအပ်တာ ဖယ်ရှားရန်)
        StudioOffOnToggleRow(
            label = strings.videoRemoveUnusedLabel,
            checked = transform.removeUnusedGaps,
            strings = strings,
            testTagPrefix = "style_video_remove_unused",
            onCheckedChange = onToggleRemoveUnused
        )

        if (transform.removeUnusedGaps) {
            val summaryText = if (unusedGapCount > 0) {
                String.format(
                    Locale.getDefault(),
                    strings.videoRemoveUnusedSummaryFormat,
                    unusedGapCount,
                    VideoProcessor.formatTimecode(originalDurationMs),
                    VideoProcessor.formatTimecode(trimmedDurationMs)
                )
            } else {
                strings.videoRemoveUnusedNoGaps
            }
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Text(
            text = strings.videoRemoveUnusedHint,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun FrameTabContent(
    settings: EditorExportSettings,
    strings: StudioStrings,
    onUpdateSettings: (EditorExportSettings) -> Unit
) {
    val frame = settings.frameSettings
    val hmaColors = LocalHmaColors.current

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Show Frame Toggle
        StudioOffOnToggleRow(
            label = strings.toggleShowLabel,
            checked = frame.enabled,
            strings = strings,
            testTagPrefix = "style_frame_show",
            onCheckedChange = { enabled ->
                onUpdateSettings(settings.copy(frameSettings = frame.copy(enabled = enabled)))
            }
        )

        // 2. Thickness Selector (သေး / ပုံမှန် / ကြီး with visual frame stroke icons matching Screenshot 4)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = strings.frameThicknessLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = hmaColors.neutralPillBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val items = listOf(
                        EditorFrameThickness.THIN to strings.sizeSmallShort,
                        EditorFrameThickness.MEDIUM to strings.sizeMediumShort,
                        EditorFrameThickness.THICK to strings.sizeLargeShort
                    )
                    items.forEach { (thickness, label) ->
                        val selected = frame.thickness == thickness
                        val strokeDp = when (thickness) {
                            EditorFrameThickness.THIN -> 1.2.dp
                            EditorFrameThickness.MEDIUM -> 2.4.dp
                            EditorFrameThickness.THICK -> 4.dp
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) hmaColors.brandAccent else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    onUpdateSettings(
                                        settings.copy(frameSettings = frame.copy(thickness = thickness, enabled = true))
                                    )
                                }
                                .testTag("style_frame_thickness_${thickness.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                val strokeTint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                Box(
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(width = 18.dp, height = 13.dp)
                                        .border(strokeDp, strokeTint, RoundedCornerShape(2.dp))
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Color Swatches + Custom Color Picker
        StudioSwatchAndCustomColorSection(
            colorLabel = strings.editorCaptionTextColorLabel.substringAfterLast(" "),
            customColorLabel = strings.customColorLabel,
            options = CaptionCustomizationPalette.vividSwatches,
            selectedArgb = frame.colorArgb,
            testTagPrefix = "style_frame_color",
            onSelect = { argb ->
                onUpdateSettings(settings.copy(frameSettings = frame.copy(colorArgb = argb, enabled = true)))
            }
        )

        Text(
            text = strings.frameHint,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ColorTabContent(
    settings: EditorExportSettings,
    previewThumbnail: Bitmap?,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onUpdateSettings: (EditorExportSettings) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val isBurmese = uiLanguage == AppUiLanguage.BURMESE
    val colorCfg = settings.colorFilter
    val thumbImageBitmap = remember(previewThumbnail) { previewThumbnail?.asImageBitmap() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Horizontal Filter Thumbnail Cards (Original / Vivid / Warm / Cool / Cinematic)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ColorFilterPreset.entries.forEach { preset ->
                val selected = colorCfg.preset == preset
                val label = if (isBurmese) preset.labelMm else preset.labelEn
                val filterForPreview = remember(preset) {
                    EditorFilterMath.composeColorFilter(preset, 1f)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onUpdateSettings(settings.copy(colorFilter = colorCfg.copy(preset = preset)))
                        }
                        .testTag("style_color_preset_${preset.name.lowercase()}")
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (selected) 2.2.dp else 1.dp,
                            color = if (selected) hmaColors.brandAccent else hmaColors.cardBorder
                        ),
                        color = Color(0xFF141822),
                        modifier = Modifier.size(width = 74.dp, height = 48.dp)
                    ) {
                        if (thumbImageBitmap != null) {
                            Image(
                                bitmap = thumbImageBitmap,
                                contentDescription = label,
                                contentScale = ContentScale.Crop,
                                colorFilter = filterForPreview,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        when (preset) {
                                            ColorFilterPreset.ORIGINAL -> Color(0xFF334155)
                                            ColorFilterPreset.VIVID -> Color(0xFFE11D48)
                                            ColorFilterPreset.WARM -> Color(0xFFD97706)
                                            ColorFilterPreset.COOL -> Color(0xFF0284C7)
                                            ColorFilterPreset.CINEMATIC -> Color(0xFF1E293B)
                                        }
                                    )
                            )
                        }
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        // 2. Intensity Slider (ပြင်းအား 100%)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = strings.colorIntensityLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = colorCfg.intensity,
                onValueChange = { next ->
                    val snapped = ((next * 20f).roundToInt() / 20f).coerceIn(0f, 1f)
                    onUpdateSettings(settings.copy(colorFilter = colorCfg.copy(intensity = snapped)))
                },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = hmaColors.brandAccent,
                    activeTrackColor = hmaColors.brandAccent
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("style_color_intensity_slider")
            )
            Text(
                text = "${(colorCfg.intensity * 100).roundToInt()}%",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Text(
            text = strings.colorFilterHint,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
