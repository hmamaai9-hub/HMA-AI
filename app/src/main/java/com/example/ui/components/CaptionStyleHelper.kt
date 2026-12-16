package com.example.ui.components

import android.content.Context
import android.graphics.Typeface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.EditorCaptionBoxShape
import com.example.data.model.EditorCaptionFont
import com.example.data.model.EditorCaptionPosition
import com.example.data.model.EditorExportSettings

object BurmeseCaptionFonts {
    val NotoSansMyanmarFamily = FontFamily(
        Font(R.font.noto_sans_myanmar, FontWeight.Normal),
        Font(R.font.noto_sans_myanmar, FontWeight.SemiBold),
        Font(R.font.noto_sans_myanmar, FontWeight.Bold),
        Font(R.font.noto_sans_myanmar, FontWeight.ExtraBold)
    )

    val NotoSerifMyanmarFamily = FontFamily(
        Font(R.font.noto_serif_myanmar, FontWeight.Normal),
        Font(R.font.noto_serif_myanmar, FontWeight.Bold)
    )

    val PadaukMyanmarFamily = FontFamily(
        Font(R.font.padauk, FontWeight.Normal),
        Font(R.font.padauk, FontWeight.Bold)
    )

    fun composeFontFamily(font: EditorCaptionFont): FontFamily = when (font) {
        EditorCaptionFont.NOTO_SANS,
        EditorCaptionFont.BOLD_DISPLAY -> NotoSansMyanmarFamily
        EditorCaptionFont.NOTO_SERIF -> NotoSerifMyanmarFamily
        EditorCaptionFont.PADAUK -> PadaukMyanmarFamily
    }

    fun composeFontWeight(font: EditorCaptionFont): FontWeight = when (font) {
        EditorCaptionFont.NOTO_SANS -> FontWeight.SemiBold
        EditorCaptionFont.NOTO_SERIF -> FontWeight.Normal
        EditorCaptionFont.PADAUK -> FontWeight.Normal
        EditorCaptionFont.BOLD_DISPLAY -> FontWeight.ExtraBold
    }

    fun loadAndroidTypeface(context: Context, font: EditorCaptionFont): Typeface {
        val resId = when (font) {
            EditorCaptionFont.NOTO_SANS,
            EditorCaptionFont.BOLD_DISPLAY -> R.font.noto_sans_myanmar
            EditorCaptionFont.NOTO_SERIF -> R.font.noto_serif_myanmar
            EditorCaptionFont.PADAUK -> R.font.padauk
        }
        val base = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT
        return if (font.isBoldWeight) {
            Typeface.create(base, Typeface.BOLD)
        } else {
            base
        }
    }
}

@Composable
fun BoxScope.CaptionOverlayPreviewContent(
    text: String,
    settings: EditorExportSettings,
    baseFontSizeSp: Float = 13.5f,
    applyPositionPadding: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (text.isBlank()) return

    val captionAlignment = if (applyPositionPadding) {
        when (settings.captionPosition) {
            EditorCaptionPosition.TOP -> Alignment.TopCenter
            EditorCaptionPosition.MID_LOW,
            EditorCaptionPosition.BOTTOM -> Alignment.BottomCenter
        }
    } else {
        Alignment.Center
    }

    val bottomPad: Dp = if (applyPositionPadding) {
        when (settings.captionPosition) {
            EditorCaptionPosition.TOP -> 14.dp
            EditorCaptionPosition.MID_LOW -> 44.dp
            EditorCaptionPosition.BOTTOM -> 14.dp
        }
    } else 0.dp

    val topPad: Dp = if (applyPositionPadding && settings.captionPosition == EditorCaptionPosition.TOP) {
        14.dp
    } else 6.dp

    val scaledFontSize: TextUnit = (baseFontSizeSp * settings.captionSize.scaleFactor).sp
    val fontFamily = BurmeseCaptionFonts.composeFontFamily(settings.captionFont)
    val fontWeight = BurmeseCaptionFonts.composeFontWeight(settings.captionFont)

    val textColor = Color(settings.textColorArgb)
    val outlineColor = Color(settings.outlineColorArgb)
    val effectiveBoxColor = if (settings.boxShape == EditorCaptionBoxShape.NONE) {
        Color.Transparent
    } else {
        Color(settings.boxColorArgb).copy(alpha = settings.boxOpacity.coerceIn(0f, 1f))
    }

    val boxShape = when (settings.boxShape) {
        EditorCaptionBoxShape.NONE -> RectangleShape
        EditorCaptionBoxShape.PILL -> RoundedCornerShape(50)
        EditorCaptionBoxShape.ROUNDED_CARD -> RoundedCornerShape(10.dp)
        EditorCaptionBoxShape.FULL_BAR -> RectangleShape
    }

    val horizontalOuterPad = if (settings.boxShape == EditorCaptionBoxShape.FULL_BAR) 0.dp else 16.dp
    val boxContainerModifier = modifier
        .align(captionAlignment)
        .let { m ->
            if (settings.boxShape == EditorCaptionBoxShape.FULL_BAR) m.fillMaxWidth() else m
        }
        .padding(
            start = horizontalOuterPad,
            end = horizontalOuterPad,
            top = topPad,
            bottom = bottomPad
        )

    val innerPadH = when (settings.boxShape) {
        EditorCaptionBoxShape.PILL -> 14.dp
        EditorCaptionBoxShape.FULL_BAR -> 16.dp
        EditorCaptionBoxShape.ROUNDED_CARD -> 11.dp
        EditorCaptionBoxShape.NONE -> 6.dp
    }
    val innerPadV = when (settings.boxShape) {
        EditorCaptionBoxShape.NONE -> 3.dp
        else -> 6.dp
    }

    Surface(
        shape = boxShape,
        color = effectiveBoxColor,
        modifier = boxContainerModifier
    ) {
        Box(
            modifier = Modifier.padding(horizontal = innerPadH, vertical = innerPadV),
            contentAlignment = Alignment.Center
        ) {
            val baseStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = fontFamily,
                fontWeight = fontWeight,
                fontSize = scaledFontSize,
                lineHeight = 1.4.em
            )

            val outlineWidth = settings.outlineWidthDp.coerceIn(0f, 12f)
            if (outlineWidth > 0.15f) {
                Text(
                    text = text,
                    style = baseStyle.copy(
                        drawStyle = Stroke(
                            width = outlineWidth * 1.45f,
                            join = StrokeJoin.Round
                        )
                    ),
                    color = outlineColor,
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = text,
                style = baseStyle,
                color = textColor,
                textAlign = TextAlign.Center
            )
        }
    }
}
