package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppUiLanguage
import com.example.data.model.CaptionCustomizationPalette
import com.example.data.model.EditorCaptionBoxShape
import com.example.data.model.EditorCaptionFont
import com.example.data.model.EditorCaptionPosition
import com.example.data.model.EditorCaptionSize
import com.example.data.model.EditorCaptionStyle
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorLogoCorner
import com.example.data.model.EditorLogoSize
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
fun CaptionsTabContent(
    settings: EditorExportSettings,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onUpdateSettings: (EditorExportSettings) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val isBurmese = uiLanguage == AppUiLanguage.BURMESE

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Show Toggle (ပိတ် / ဖွင့်)
        StudioOffOnToggleRow(
            label = strings.toggleShowLabel,
            checked = settings.burnCaptions,
            strings = strings,
            testTagPrefix = "style_captions_show",
            onCheckedChange = { enabled ->
                onUpdateSettings(settings.copy(burnCaptions = enabled))
            }
        )

        // 2. Quick Presets Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EditorCaptionStyle.entries.forEach { preset ->
                val selected = settings.captionStyle == preset
                val label = if (isBurmese) preset.labelMm else preset.labelEn
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) hmaColors.brandAccent else hmaColors.neutralPillBg,
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { onUpdateSettings(settings.withPreset(preset).copy(burnCaptions = true)) }
                        .testTag("style_caption_preset_${preset.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 3. Font Strip (4 Myanmar preview cards matching Screenshot 5)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = strings.editorCaptionFontLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditorCaptionFont.entries.forEach { fontOption ->
                    val selected = settings.captionFont == fontOption
                    val previewSample = when (fontOption) {
                        EditorCaptionFont.NOTO_SANS -> if (isBurmese) "အမျိုး" else "Modern"
                        EditorCaptionFont.BOLD_DISPLAY -> if (isBurmese) "အမျိုးသမီးများ" else "Bold"
                        EditorCaptionFont.NOTO_SERIF -> if (isBurmese) "အမျိုးသမီး" else "Serif"
                        EditorCaptionFont.PADAUK -> if (isBurmese) "အမျိုးသမီး" else "Padauk"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) hmaColors.softAccentBg else hmaColors.neutralPillBg,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) hmaColors.brandAccent else Color.Transparent
                        ),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdateSettings(settings.copy(captionFont = fontOption)) }
                            .testTag("style_caption_font_${fontOption.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = previewSample,
                                    fontFamily = BurmeseCaptionFonts.composeFontFamily(fontOption),
                                    fontWeight = BurmeseCaptionFonts.composeFontWeight(fontOption),
                                    fontSize = 15.sp,
                                    color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                if (selected) {
                                    Surface(
                                        shape = CircleShape,
                                        color = hmaColors.brandAccent,
                                        modifier = Modifier.size(16.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Size (သေး / လတ် / ကြီး)
        StudioSegmentedRow(
            label = strings.logoSizeLabel,
            options = listOf(
                EditorCaptionSize.COMPACT to strings.sizeSmallShort,
                EditorCaptionSize.STANDARD to strings.sizeMediumShort,
                EditorCaptionSize.LARGE to strings.sizeLargeShort
            ),
            selected = settings.captionSize,
            testTagPrefix = "style_caption_size",
            onSelect = { sz -> onUpdateSettings(settings.copy(captionSize = sz)) }
        )

        // 5. Background (မရှိ / ဖျော့ / ပြည့်)
        val bgMode = when {
            settings.boxShape == EditorCaptionBoxShape.NONE || settings.boxOpacity <= 0.05f -> 0
            settings.boxOpacity < 0.80f -> 1
            else -> 2
        }
        StudioSegmentedRow(
            label = strings.editorCaptionBoxLabel.substringBefore(" "),
            options = listOf(
                0 to strings.captionBgNone,
                1 to strings.captionBgSoft,
                2 to strings.captionBgFull
            ),
            selected = bgMode,
            testTagPrefix = "style_caption_bg",
            onSelect = { mode ->
                val updated = when (mode) {
                    0 -> settings.copy(boxShape = EditorCaptionBoxShape.NONE, boxOpacity = 0f)
                    1 -> settings.copy(
                        boxShape = if (settings.boxShape == EditorCaptionBoxShape.NONE) EditorCaptionBoxShape.PILL else settings.boxShape,
                        boxOpacity = 0.62f
                    )
                    else -> settings.copy(
                        boxShape = if (settings.boxShape == EditorCaptionBoxShape.NONE) EditorCaptionBoxShape.ROUNDED_CARD else settings.boxShape,
                        boxOpacity = 0.90f
                    )
                }
                onUpdateSettings(updated)
            }
        )

        // 6. Color Swatches + Custom Color Picker
        StudioSwatchAndCustomColorSection(
            colorLabel = strings.editorCaptionTextColorLabel.substringAfterLast(" "),
            customColorLabel = strings.customColorLabel,
            options = CaptionCustomizationPalette.vividSwatches,
            selectedArgb = settings.textColorArgb,
            testTagPrefix = "style_caption_color",
            onSelect = { argb -> onUpdateSettings(settings.copy(textColorArgb = argb)) }
        )

        // 7. Outline OFF/ON (အနားကွပ်) + thickness slider when ON
        val hasOutline = settings.outlineWidthDp > 0.25f
        StudioOffOnToggleRow(
            label = strings.captionOutlineShort,
            checked = hasOutline,
            strings = strings,
            testTagPrefix = "style_caption_outline",
            onCheckedChange = { on ->
                onUpdateSettings(settings.copy(outlineWidthDp = if (on) 2.5f else 0f))
            }
        )

        AnimatedVisibility(visible = hasOutline) {
            Slider(
                value = settings.outlineWidthDp,
                onValueChange = { next ->
                    val snapped = ((next * 2f).roundToInt() / 2f).coerceIn(0.5f, 8f)
                    onUpdateSettings(settings.copy(outlineWidthDp = snapped))
                },
                valueRange = 0.5f..8f,
                colors = SliderDefaults.colors(
                    thumbColor = hmaColors.brandAccent,
                    activeTrackColor = hmaColors.brandAccent
                ),
                modifier = Modifier.testTag("style_caption_outline_slider")
            )
        }

        // 8. Position (အပေါ် / အလယ် / အောက်)
        StudioSegmentedRow(
            label = strings.logoPositionLabel,
            options = listOf(
                EditorCaptionPosition.TOP to strings.posTopShort,
                EditorCaptionPosition.MID_LOW to strings.posMidShort,
                EditorCaptionPosition.BOTTOM to strings.posBottomShort
            ),
            selected = settings.captionPosition,
            testTagPrefix = "style_caption_pos",
            onSelect = { pos -> onUpdateSettings(settings.copy(captionPosition = pos)) }
        )
    }
}

@Composable
fun TitleTabContent(
    settings: EditorExportSettings,
    defaultTitleFallback: String,
    strings: StudioStrings,
    onUpdateSettings: (EditorExportSettings) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val title = settings.titleSettings

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StudioOffOnToggleRow(
            label = strings.toggleShowLabel,
            checked = title.enabled,
            strings = strings,
            testTagPrefix = "style_title_show",
            onCheckedChange = { enabled ->
                val resolvedText = if (enabled && title.text.isBlank()) defaultTitleFallback else title.text
                onUpdateSettings(
                    settings.copy(
                        titleSettings = title.copy(enabled = enabled, text = resolvedText)
                    )
                )
            }
        )

        OutlinedTextField(
            value = title.text,
            onValueChange = { next ->
                onUpdateSettings(
                    settings.copy(
                        titleSettings = title.copy(text = next, enabled = if (next.isNotBlank()) true else title.enabled)
                    )
                )
            },
            label = { Text(strings.titleTextLabel) },
            placeholder = { Text(strings.titleTextPlaceholder) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("style_title_text_input")
        )

        StudioSegmentedRow(
            label = strings.logoSizeLabel,
            options = listOf(
                EditorCaptionSize.COMPACT to strings.sizeSmallShort,
                EditorCaptionSize.STANDARD to strings.sizeMediumShort,
                EditorCaptionSize.LARGE to strings.sizeLargeShort
            ),
            selected = title.size,
            testTagPrefix = "style_title_size",
            onSelect = { sz ->
                onUpdateSettings(settings.copy(titleSettings = title.copy(size = sz)))
            }
        )

        StudioOffOnToggleRow(
            label = strings.titleBgLabel,
            checked = title.hasBackground,
            strings = strings,
            testTagPrefix = "style_title_bg",
            onCheckedChange = { hasBg ->
                onUpdateSettings(settings.copy(titleSettings = title.copy(hasBackground = hasBg)))
            }
        )

        StudioSwatchAndCustomColorSection(
            colorLabel = strings.editorCaptionTextColorLabel.substringAfterLast(" "),
            customColorLabel = strings.customColorLabel,
            options = CaptionCustomizationPalette.vividSwatches,
            selectedArgb = title.colorArgb,
            testTagPrefix = "style_title_color",
            onSelect = { argb ->
                onUpdateSettings(settings.copy(titleSettings = title.copy(colorArgb = argb)))
            }
        )

        val currentPosSlot = when {
            title.normalizedY < 0.35f -> 0
            title.normalizedY < 0.68f -> 1
            else -> 2
        }
        StudioSegmentedRow(
            label = strings.logoPositionLabel,
            options = listOf(
                0 to strings.posTopShort,
                1 to strings.posMidShort,
                2 to strings.posBottomShort
            ),
            selected = currentPosSlot,
            testTagPrefix = "style_title_pos",
            onSelect = { slot ->
                val targetY = when (slot) {
                    0 -> 0.11f
                    1 -> 0.48f
                    else -> 0.85f
                }
                onUpdateSettings(
                    settings.copy(
                        titleSettings = title.copy(normalizedX = 0.50f, normalizedY = targetY)
                    )
                )
            }
        )

        Text(
            text = strings.titleDragHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun LogoTabContent(
    settings: EditorExportSettings,
    strings: StudioStrings,
    onUpdateSettings: (EditorExportSettings) -> Unit,
    onPickCustomLogo: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val logo = settings.logoSettings
    val customBitmap by rememberLocalLogoBitmap(logo.customUriString)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Show Logo Toggle
        StudioOffOnToggleRow(
            label = strings.toggleShowLabel,
            checked = logo.enabled,
            strings = strings,
            testTagPrefix = "style_logo_show",
            onCheckedChange = { enabled ->
                onUpdateSettings(settings.copy(logoSettings = logo.copy(enabled = enabled)))
            }
        )

        // 2. Preset Logos + Replace Photo Picker Button (matching Screenshot 3)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.logoLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Preset 1: HMA Coral Badge
                val isBrandSelected = logo.presetId == "hma_brand"
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF14171F),
                    border = BorderStroke(
                        width = if (isBrandSelected) 2.dp else 1.dp,
                        color = if (isBrandSelected) hmaColors.brandAccent else hmaColors.cardBorder
                    ),
                    modifier = Modifier
                        .size(width = 74.dp, height = 44.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onUpdateSettings(
                                settings.copy(logoSettings = logo.copy(presetId = "hma_brand", enabled = true))
                            )
                        }
                        .testTag("style_logo_preset_brand")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(hmaColors.brandAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "H",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                        }
                        Text(
                            text = "HMA\nAI",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = hmaColors.brandAccent
                        )
                    }
                }

                // Preset 2: Official HMA AI Icon (or current custom picked image thumbnail)
                val isMainSelected = logo.presetId == "hma_ai" || (logo.presetId == "custom" && customBitmap != null)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(
                        width = if (isMainSelected) 2.dp else 1.dp,
                        color = if (isMainSelected) hmaColors.brandAccent else hmaColors.cardBorder
                    ),
                    modifier = Modifier
                        .size(width = 56.dp, height = 44.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val nextPreset = if (logo.presetId == "custom" && customBitmap != null) "custom" else "hma_ai"
                            onUpdateSettings(
                                settings.copy(logoSettings = logo.copy(presetId = nextPreset, enabled = true))
                            )
                        }
                        .testTag("style_logo_preset_hma")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                        val bmp = customBitmap
                        if (logo.presetId == "custom" && bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = strings.logoLabel,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.ic_hma_ai_logo),
                                contentDescription = strings.logoLabel,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Replace / Upload Custom Logo (zero-permission Photo Picker)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = hmaColors.neutralPillBg,
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onPickCustomLogo)
                        .testTag("style_logo_replace_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Upload,
                            contentDescription = strings.logoReplaceAction,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.logoReplaceAction,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 3. Size (သေး / လတ် / ကြီး)
        StudioSegmentedRow(
            label = strings.logoSizeLabel,
            options = listOf(
                EditorLogoSize.SMALL to strings.sizeSmallShort,
                EditorLogoSize.MEDIUM to strings.sizeMediumShort,
                EditorLogoSize.LARGE to strings.sizeLargeShort
            ),
            selected = logo.size,
            testTagPrefix = "style_logo_size",
            onSelect = { sz ->
                onUpdateSettings(settings.copy(logoSettings = logo.copy(size = sz)))
            }
        )

        // 4. Opacity Slider (မြင်သာမှု 90%)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = strings.logoOpacityLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = logo.opacity,
                onValueChange = { next ->
                    val snapped = ((next * 20f).roundToInt() / 20f).coerceIn(0.1f, 1f)
                    onUpdateSettings(settings.copy(logoSettings = logo.copy(opacity = snapped)))
                },
                valueRange = 0.1f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = hmaColors.brandAccent,
                    activeTrackColor = hmaColors.brandAccent
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("style_logo_opacity_slider")
            )
            Text(
                text = "${(logo.opacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // 5. Corner Position Buttons (4 corner mini-boxes matching Screenshot 3)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.logoPositionLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = hmaColors.neutralPillBg
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    EditorLogoCorner.entries.forEach { corner ->
                        val selected = logo.corner == corner
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) hmaColors.brandAccent else Color.Transparent,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    val (nx, ny) = EditorFilterMath.cornerNormalizedPosition(corner)
                                    onUpdateSettings(
                                        settings.copy(
                                            logoSettings = logo.copy(
                                                corner = corner,
                                                normalizedX = nx,
                                                normalizedY = ny
                                            )
                                        )
                                    )
                                }
                                .testTag("style_logo_corner_${corner.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                LogoCornerMiniIcon(
                                    corner = corner,
                                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = strings.logoDragHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 6. Watermark Toggle ("Made With HMA AI" shifting every 10s)
        StudioOffOnToggleRow(
            label = strings.logoWatermarkLabel,
            checked = logo.watermarkEnabled,
            strings = strings,
            testTagPrefix = "style_logo_watermark",
            onCheckedChange = { enabled ->
                onUpdateSettings(settings.copy(logoSettings = logo.copy(watermarkEnabled = enabled)))
            }
        )

        Text(
            text = strings.logoWatermarkHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LogoCornerMiniIcon(corner: EditorLogoCorner, tint: Color) {
    val dotAlignment = when (corner) {
        EditorLogoCorner.TOP_LEFT -> Alignment.TopStart
        EditorLogoCorner.TOP_RIGHT -> Alignment.TopEnd
        EditorLogoCorner.BOTTOM_LEFT -> Alignment.BottomStart
        EditorLogoCorner.BOTTOM_RIGHT -> Alignment.BottomEnd
    }
    Surface(
        shape = RoundedCornerShape(3.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, tint),
        modifier = Modifier.size(width = 22.dp, height = 16.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(2.5.dp)) {
            Box(
                modifier = Modifier
                    .align(dotAlignment)
                    .size(5.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(tint)
            )
        }
    }
}

@Composable
fun rememberLocalLogoBitmap(uriString: String?): androidx.compose.runtime.State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, uriString) {
        value = withContext(Dispatchers.IO) {
            if (uriString.isNullOrBlank()) return@withContext null
            runCatching {
                val parsed = uriString.toUri()
                val stream = if (parsed.scheme == "file" && parsed.path != null) {
                    File(parsed.path!!).inputStream()
                } else {
                    context.contentResolver.openInputStream(parsed)
                }
                stream?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
            }.getOrNull()
        }
    }
}
