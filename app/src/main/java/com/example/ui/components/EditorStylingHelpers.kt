package com.example.ui.components

import android.graphics.ColorMatrix as AndroidColorMatrix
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CaptionColorOption
import com.example.data.model.CaptionCustomizationPalette
import com.example.data.model.ColorFilterPreset
import com.example.data.model.EditorLogoCorner
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors

object EditorFilterMath {

    fun watermarkCornerForTimeMs(timeMs: Long): EditorLogoCorner {
        val slot = ((timeMs.coerceAtLeast(0L) / 10_000L) % 4L).toInt()
        return when (slot) {
            0 -> EditorLogoCorner.TOP_LEFT
            1 -> EditorLogoCorner.TOP_RIGHT
            2 -> EditorLogoCorner.BOTTOM_RIGHT
            else -> EditorLogoCorner.BOTTOM_LEFT
        }
    }

    fun cornerNormalizedPosition(corner: EditorLogoCorner): Pair<Float, Float> = when (corner) {
        EditorLogoCorner.TOP_LEFT -> 0.14f to 0.14f
        EditorLogoCorner.TOP_RIGHT -> 0.86f to 0.14f
        EditorLogoCorner.BOTTOM_LEFT -> 0.14f to 0.84f
        EditorLogoCorner.BOTTOM_RIGHT -> 0.86f to 0.84f
    }

    fun buildAndroidColorMatrixValues(
        preset: ColorFilterPreset,
        intensity: Float
    ): FloatArray {
        val alpha = intensity.coerceIn(0f, 1f)
        if (preset == ColorFilterPreset.ORIGINAL || alpha <= 0.01f) {
            return AndroidColorMatrix().array
        }

        val target = AndroidColorMatrix()
        when (preset) {
            ColorFilterPreset.ORIGINAL -> Unit
            ColorFilterPreset.VIVID -> {
                target.setSaturation(1.42f)
                val contrast = AndroidColorMatrix(
                    floatArrayOf(
                        1.08f, 0f, 0f, 0f, -6f,
                        0f, 1.08f, 0f, 0f, -6f,
                        0f, 0f, 1.08f, 0f, -6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                target.postConcat(contrast)
            }
            ColorFilterPreset.WARM -> {
                target.setSaturation(1.12f)
                val warmShift = AndroidColorMatrix(
                    floatArrayOf(
                        1.10f, 0f, 0f, 0f, 10f,
                        0f, 1.02f, 0f, 0f, 4f,
                        0f, 0f, 0.88f, 0f, -8f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                target.postConcat(warmShift)
            }
            ColorFilterPreset.COOL -> {
                target.setSaturation(1.04f)
                val coolShift = AndroidColorMatrix(
                    floatArrayOf(
                        0.90f, 0f, 0f, 0f, -8f,
                        0f, 1.02f, 0f, 0f, 3f,
                        0f, 0f, 1.14f, 0f, 12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                target.postConcat(coolShift)
            }
            ColorFilterPreset.CINEMATIC -> {
                target.setSaturation(0.88f)
                val cinema = AndroidColorMatrix(
                    floatArrayOf(
                        1.15f, 0f, 0f, 0f, -12f,
                        0f, 1.12f, 0f, 0f, -10f,
                        0f, 0f, 1.18f, 0f, -6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                target.postConcat(cinema)
            }
        }

        val identity = AndroidColorMatrix().array
        val targetArr = target.array
        return FloatArray(20) { i ->
            identity[i] + (targetArr[i] - identity[i]) * alpha
        }
    }

    fun composeColorFilter(preset: ColorFilterPreset, intensity: Float): ColorFilter? {
        if (preset == ColorFilterPreset.ORIGINAL || intensity <= 0.01f) return null
        return ColorFilter.colorMatrix(ComposeColorMatrix(buildAndroidColorMatrixValues(preset, intensity)))
    }

    /**
     * Converts Android 4x5 row-major ColorMatrix to Media3 RgbMatrix 4x4 column-major OpenGL matrix.
     */
    fun buildMedia3GlRgbMatrix4x4(preset: ColorFilterPreset, intensity: Float): FloatArray {
        val m = buildAndroidColorMatrixValues(preset, intensity)
        return floatArrayOf(
            m[0], m[5], m[10], 0f,
            m[1], m[6], m[11], 0f,
            m[2], m[7], m[12], 0f,
            m[4] / 255f, m[9] / 255f, m[14] / 255f, 1f
        )
    }
}

data class NormalizedRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

object EditorVideoGeometry {
    fun computeVisibleVideoRectNormalized(
        containerRatio: Float,
        sourceAspectRatio: Float,
        videoScale: Float
    ): NormalizedRect {
        val safeContainer = containerRatio.coerceIn(0.2f, 5f)
        val safeSource = sourceAspectRatio.coerceIn(0.2f, 5f)
        val clampedScale = videoScale.coerceIn(0.85f, 1.5f)

        val baseW: Float
        val baseH: Float
        if (kotlin.math.abs(safeContainer - safeSource) < 0.02f) {
            baseW = 1f
            baseH = 1f
        } else if (safeSource < safeContainer) {
            baseW = safeSource / safeContainer
            baseH = 1f
        } else {
            baseW = 1f
            baseH = safeContainer / safeSource
        }

        val scaledW = baseW * clampedScale
        val scaledH = baseH * clampedScale
        return NormalizedRect(
            left = (1f - scaledW) / 2f,
            top = (1f - scaledH) / 2f,
            width = scaledW,
            height = scaledH
        )
    }

    fun mapBlurBoxToContainer(
        videoRect: NormalizedRect,
        boxX: Float,
        boxY: Float,
        boxW: Float,
        boxH: Float
    ): NormalizedRect {
        return NormalizedRect(
            left = videoRect.left + boxX.coerceIn(0f, 0.95f) * videoRect.width,
            top = videoRect.top + boxY.coerceIn(0f, 0.95f) * videoRect.height,
            width = boxW.coerceIn(0.18f, 1.0f) * videoRect.width,
            height = boxH.coerceIn(0.06f, 0.45f) * videoRect.height
        )
    }
}

@Composable
fun StudioOffOnToggleRow(
    label: String,
    checked: Boolean,
    strings: StudioStrings,
    testTagPrefix: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = hmaColors.neutralPillBg,
            modifier = Modifier.heightIn(min = 42.dp)
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf(false to strings.toggleOffLabel, true to strings.toggleOnLabel).forEach { (isOn, pillText) ->
                    val selected = checked == isOn
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) hmaColors.brandAccent else Color.Transparent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { onCheckedChange(isOn) }
                            .testTag("${testTagPrefix}_${if (isOn) "on" else "off"}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = pillText,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun <T> StudioSegmentedRow(
    label: String?,
    options: List<Pair<T, String>>,
    selected: T,
    testTagPrefix: String,
    onSelect: (T) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = hmaColors.neutralPillBg,
            modifier = if (label.isNullOrBlank()) Modifier.fillMaxWidth() else Modifier.weight(1f, fill = false)
        ) {
            Row(
                modifier = Modifier
                    .padding(3.dp)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                options.forEachIndexed { idx, (value, text) ->
                    val isSelected = value == selected
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) hmaColors.brandAccent else Color.Transparent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelect(value) }
                            .testTag("${testTagPrefix}_$idx")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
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

@Composable
fun StudioSwatchAndCustomColorSection(
    colorLabel: String,
    customColorLabel: String,
    options: List<CaptionColorOption>,
    selectedArgb: Int,
    testTagPrefix: String,
    onSelect: (Int) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    var showCustomPicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = colorLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { idx, option ->
                    val selected = option.argb == selectedArgb
                    val swatchColor = Color(option.argb)
                    val ringWidth by animateDpAsState(
                        targetValue = if (selected) 2.5.dp else 1.dp,
                        animationSpec = spring(),
                        label = "swatch_ring"
                    )
                    val checkTint = if (swatchColor.luminance() > 0.55f) Color(0xFF141418) else Color.White

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onSelect(option.argb) }
                            .testTag("${testTagPrefix}_$idx")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = swatchColor,
                            border = BorderStroke(
                                width = ringWidth,
                                color = if (selected) hmaColors.brandAccent else hmaColors.cardBorder
                            ),
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            modifier = Modifier.size(30.dp)
                        ) {
                            if (selected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = option.nameEn,
                                        tint = checkTint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom color expandable row (matches screenshot rainbow orb + chevron)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { showCustomPicker = !showCustomPicker }
                .padding(vertical = 4.dp)
                .testTag("${testTagPrefix}_custom_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = customColorLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.sweepGradient(
                                listOf(
                                    Color.Red,
                                    Color.Yellow,
                                    Color.Green,
                                    Color.Cyan,
                                    Color.Blue,
                                    Color.Magenta,
                                    Color.Red
                                )
                            )
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(selectedArgb))
                    )
                }
                Icon(
                    imageVector = if (showCustomPicker) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = customColorLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(visible = showCustomPicker) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CaptionCustomizationPalette.customColorChoices.forEachIndexed { idx, argb ->
                    val isPicked = argb == selectedArgb
                    val color = Color(argb)
                    val checkTint = if (color.luminance() > 0.55f) Color(0xFF141418) else Color.White
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onSelect(argb) }
                            .testTag("${testTagPrefix}_custom_$idx")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = color,
                            border = BorderStroke(
                                width = if (isPicked) 2.5.dp else 1.dp,
                                color = if (isPicked) hmaColors.brandAccent else hmaColors.cardBorder
                            ),
                            modifier = Modifier.size(30.dp)
                        ) {
                            if (isPicked) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = checkTint,
                                        modifier = Modifier.size(14.dp)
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
