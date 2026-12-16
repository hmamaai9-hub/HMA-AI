package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppUiLanguage
import com.example.data.model.CaptionColorOption
import com.example.data.model.CaptionCustomizationPalette
import com.example.data.model.EditorCaptionBoxShape
import com.example.data.model.EditorCaptionFont
import com.example.data.model.EditorCaptionPosition
import com.example.data.model.EditorCaptionSize
import com.example.data.model.EditorCaptionStyle
import com.example.data.model.EditorExportSettings
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptionStyleEditorSheet(
    settings: EditorExportSettings,
    previewSubtitleText: String,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onSettingsChanged: (EditorExportSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hmaColors = LocalHmaColors.current
    var draft by remember(settings) { mutableStateOf(settings) }

    val updateDraft: (EditorExportSettings) -> Unit = { updated ->
        val normalized = updated.copy(burnCaptions = true)
        draft = normalized
        onSettingsChanged(normalized)
    }

    val effectiveSampleText = remember(previewSubtitleText, strings.editorCaptionSampleText) {
        previewSubtitleText.trim().takeIf { it.isNotBlank() } ?: strings.editorCaptionSampleText
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            // Top Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = hmaColors.softAccentBg,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.FormatSize,
                            contentDescription = null,
                            tint = hmaColors.brandAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = strings.editorCaptionStudioTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedButton(
                    onClick = {
                        updateDraft(
                            EditorExportSettings(
                                resolutionHeight = draft.resolutionHeight,
                                burnCaptions = true,
                                includeOriginalAudio = draft.includeOriginalAudio,
                                originalAudioVolume = draft.originalAudioVolume
                            )
                        )
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("caption_reset_default_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.editorCaptionResetDefault,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            // Pinned Cinema Live Preview Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(126.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF101522),
                                Color(0xFF1F162B),
                                Color(0xFF0A0D12)
                            )
                        )
                    )
            ) {
                // Top-left Live Badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.52f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = strings.editorCaptionLivePreviewTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = Color(0xFFFFD54F),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Top-right Font + Size Spec Tag
                val fontBadgeText = if (uiLanguage == AppUiLanguage.BURMESE) {
                    draft.captionFont.labelMm
                } else {
                    draft.captionFont.labelEn
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.48f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = fontBadgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                CaptionOverlayPreviewContent(
                    text = effectiveSampleText,
                    settings = draft,
                    baseFontSizeSp = 15.0f,
                    applyPositionPadding = false
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Scrollable Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Quick Presets Strip
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.editorCaptionPresetsLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EditorCaptionStyle.entries.forEach { preset ->
                            val selected = draft.captionStyle == preset
                            val label = if (uiLanguage == AppUiLanguage.BURMESE) preset.labelMm else preset.labelEn
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) hmaColors.brandAccent else hmaColors.cardSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) hmaColors.brandAccent else hmaColors.cardBorder
                                ),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { updateDraft(draft.withPreset(preset)) }
                                    .testTag("caption_preset_${preset.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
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
                }

                // 2. Burmese Font Picker (2x2 Live Cards)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.editorCaptionFontLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorCaptionFont.entries.chunked(2).forEach { rowFonts ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowFonts.forEach { fontOption ->
                                    val selected = draft.captionFont == fontOption
                                    val label = if (uiLanguage == AppUiLanguage.BURMESE) fontOption.labelMm else fontOption.labelEn
                                    val tagline = if (uiLanguage == AppUiLanguage.BURMESE) fontOption.taglineMm else fontOption.taglineEn
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) hmaColors.softAccentBg else hmaColors.cardSurface,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) hmaColors.brandAccent else hmaColors.cardBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                updateDraft(draft.copy(captionFont = fontOption))
                                            }
                                            .testTag("caption_font_${fontOption.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "မြန်မာစာတန်း",
                                                fontFamily = BurmeseCaptionFonts.composeFontFamily(fontOption),
                                                fontWeight = BurmeseCaptionFonts.composeFontWeight(fontOption),
                                                fontSize = 15.sp,
                                                color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "$label · $tagline",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Text Color & Outline Section
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = hmaColors.cardSurface,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.editorCaptionTextColorLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        ColorSwatchStrip(
                            options = CaptionCustomizationPalette.textColors,
                            selectedArgb = draft.textColorArgb,
                            testTagPrefix = "caption_text_color",
                            onSelect = { colorArgb ->
                                updateDraft(draft.copy(textColorArgb = colorArgb))
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.editorCaptionOutlineThicknessLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = hmaColors.softAccentBg
                            ) {
                                val label = if (draft.outlineWidthDp <= 0.15f) {
                                    strings.editorCaptionOutlineOffLabel
                                } else {
                                    String.format(Locale.US, "%.1f px", draft.outlineWidthDp)
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = hmaColors.brandAccent,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Slider(
                            value = draft.outlineWidthDp,
                            onValueChange = { valRounded ->
                                val snapped = (valRounded * 2f).roundToInt() / 2f
                                updateDraft(draft.copy(outlineWidthDp = snapped.coerceIn(0f, 10f)))
                            },
                            valueRange = 0f..10f,
                            colors = SliderDefaults.colors(
                                thumbColor = hmaColors.brandAccent,
                                activeTrackColor = hmaColors.brandAccent
                            ),
                            modifier = Modifier.testTag("caption_outline_thickness_slider")
                        )

                        val outlineEnabled = draft.outlineWidthDp > 0.15f
                        Column(
                            modifier = Modifier.alpha(if (outlineEnabled) 1f else 0.45f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.editorCaptionOutlineColorLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            ColorSwatchStrip(
                                options = CaptionCustomizationPalette.outlineColors,
                                selectedArgb = draft.outlineColorArgb,
                                testTagPrefix = "caption_outline_color",
                                onSelect = { colorArgb ->
                                    val nextWidth = if (draft.outlineWidthDp <= 0.15f) 2.5f else draft.outlineWidthDp
                                    updateDraft(
                                        draft.copy(
                                            outlineColorArgb = colorArgb,
                                            outlineWidthDp = nextWidth
                                        )
                                    )
                                }
                            )
                        }
                    }
                }

                // 4. Background Box Controls
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = hmaColors.cardSurface,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.editorCaptionBoxShapeLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorCaptionBoxShape.entries.forEach { shapeOption ->
                                val selected = draft.boxShape == shapeOption
                                val label = if (uiLanguage == AppUiLanguage.BURMESE) shapeOption.labelMm else shapeOption.labelEn
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            val nextOpacity = if (shapeOption != EditorCaptionBoxShape.NONE && draft.boxOpacity < 0.08f) {
                                                0.75f
                                            } else {
                                                draft.boxOpacity
                                            }
                                            updateDraft(draft.copy(boxShape = shapeOption, boxOpacity = nextOpacity))
                                        }
                                        .testTag("caption_box_shape_${shapeOption.name.lowercase()}")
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
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = draft.boxShape != EditorCaptionBoxShape.NONE) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = strings.editorCaptionBoxColorLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                ColorSwatchStrip(
                                    options = CaptionCustomizationPalette.boxColors,
                                    selectedArgb = draft.boxColorArgb,
                                    testTagPrefix = "caption_box_color",
                                    onSelect = { colorArgb ->
                                        updateDraft(draft.copy(boxColorArgb = colorArgb))
                                    }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = strings.editorCaptionBoxOpacityLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = hmaColors.softAccentBg
                                    ) {
                                        Text(
                                            text = "${(draft.boxOpacity * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = hmaColors.brandAccent,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Slider(
                                    value = draft.boxOpacity,
                                    onValueChange = { nextAlpha ->
                                        val snapped = (nextAlpha * 20f).roundToInt() / 20f
                                        updateDraft(draft.copy(boxOpacity = snapped.coerceIn(0f, 1f)))
                                    },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = hmaColors.brandAccent,
                                        activeTrackColor = hmaColors.brandAccent
                                    ),
                                    modifier = Modifier.testTag("caption_box_opacity_slider")
                                )
                            }
                        }
                    }
                }

                // 5. Size & Position
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = hmaColors.cardSurface,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.editorCaptionSizeLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorCaptionSize.entries.forEach { sz ->
                                val selected = draft.captionSize == sz
                                val label = if (uiLanguage == AppUiLanguage.BURMESE) sz.labelMm else sz.labelEn
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { updateDraft(draft.copy(captionSize = sz)) }
                                        .testTag("caption_size_${sz.name.lowercase()}")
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

                        Text(
                            text = strings.editorCaptionPosLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorCaptionPosition.entries.forEach { pos ->
                                val selected = draft.captionPosition == pos
                                val label = if (uiLanguage == AppUiLanguage.BURMESE) pos.labelMm else pos.labelEn
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) hmaColors.brandAccent else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { updateDraft(draft.copy(captionPosition = pos)) }
                                        .testTag("caption_pos_${pos.name.lowercase()}")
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
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Done / Apply Button
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = hmaColors.brandAccent,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("caption_apply_done_button")
            ) {
                Text(
                    text = strings.editorCaptionApplyButton,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun ColorSwatchStrip(
    options: List<CaptionColorOption>,
    selectedArgb: Int,
    testTagPrefix: String,
    onSelect: (Int) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, option ->
            val selected = option.argb == selectedArgb
            val swatchColor = Color(option.argb)
            val ringSize by animateDpAsState(
                targetValue = if (selected) 2.5.dp else 1.dp,
                animationSpec = spring(),
                label = "swatch_ring"
            )
            val checkTint = if (swatchColor.luminance() > 0.55f) Color(0xFF141418) else Color.White

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(option.argb) }
                    .testTag("${testTagPrefix}_$idx")
            ) {
                Surface(
                    shape = CircleShape,
                    color = swatchColor,
                    border = BorderStroke(
                        width = ringSize,
                        color = if (selected) hmaColors.brandAccent else hmaColors.cardBorder
                    ),
                    shadowElevation = if (selected) 3.dp else 0.dp,
                    modifier = Modifier.size(34.dp)
                ) {
                    if (selected) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = option.nameEn,
                                tint = checkTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
