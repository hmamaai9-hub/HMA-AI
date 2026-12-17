package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.CanvasOverlay
import com.example.R
import com.example.data.model.ColorFilterPreset
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorCaptionBoxShape
import com.example.data.model.EditorCaptionPosition
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorLogoCorner
import com.example.ui.components.BurmeseCaptionFonts
import com.example.ui.components.EditorFilterMath
import com.example.ui.components.EditorVideoGeometry
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

internal data class TimedCaptionWindow(
    val startUs: Long,
    val endUs: Long,
    val text: String
)

internal data class ExportVisualAssets(
    val sourceAspectRatio: Float,
    val blurredBackdrop: Bitmap?,
    val logoBitmap: Bitmap?
) {
    fun recycle() {
        blurredBackdrop?.let { if (!it.isRecycled) it.recycle() }
        logoBitmap?.let { if (!it.isRecycled) it.recycle() }
    }
}

internal object ExportVisualAssetLoader {

    fun loadAssets(
        context: Context,
        videoUri: Uri,
        sampleTimeMs: Long,
        aspectMode: EditorAspectMode,
        settings: EditorExportSettings
    ): ExportVisualAssets {
        var sourceAspectRatio = 16f / 9f
        var rawFrame: Bitmap? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (effW, effH) = if (rot == 90 || rot == 270) h to w else w to h
            if (effW > 0 && effH > 0) {
                sourceAspectRatio = effW.toFloat() / effH.toFloat()
            }

            val needBackdrop = ((aspectMode != EditorAspectMode.ORIGINAL || settings.videoTransform.scale < 0.99f) &&
                settings.videoTransform.blurredBackgroundEnabled) ||
                settings.videoTransform.blurBoxEnabled
            if (needBackdrop) {
                rawFrame = retriever.getFrameAtTime(
                    sampleTimeMs.coerceAtLeast(0L) * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: retriever.getFrameAtTime(-1L)
            }
        } catch (_: Exception) {
            // Keep safe defaults
        } finally {
            runCatching { retriever.release() }
        }

        val blurredBackdrop = rawFrame?.let { frame ->
            val blurred = createSmoothBlurredFrame(
                source = frame,
                preset = settings.colorFilter.preset,
                intensity = settings.colorFilter.intensity,
                isMirrored = settings.videoTransform.isMirrored
            )
            if (blurred !== frame && !frame.isRecycled) {
                frame.recycle()
            }
            blurred
        }

        val logoBitmap = if (settings.logoSettings.enabled && settings.logoSettings.presetId != "hma_brand") {
            loadLogoBitmap(context, settings.logoSettings.presetId, settings.logoSettings.customUriString)
        } else {
            null
        }

        return ExportVisualAssets(
            sourceAspectRatio = sourceAspectRatio,
            blurredBackdrop = blurredBackdrop,
            logoBitmap = logoBitmap
        )
    }

    private fun loadLogoBitmap(context: Context, presetId: String, customUri: String?): Bitmap? {
        if (presetId == "custom" && !customUri.isNullOrBlank()) {
            runCatching {
                val parsed = customUri.toUri()
                if (parsed.scheme == "file" && parsed.path != null) {
                    val file = File(parsed.path!!)
                    if (file.exists()) return BitmapFactory.decodeFile(file.absolutePath)
                }
                context.contentResolver.openInputStream(parsed)?.use { input ->
                    return BitmapFactory.decodeStream(input)
                }
            }
        }
        return runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_hma_ai_logo)
        }.getOrNull()
    }

    private fun createSmoothBlurredFrame(
        source: Bitmap,
        preset: ColorFilterPreset,
        intensity: Float,
        isMirrored: Boolean
    ): Bitmap {
        val tinyW = 48
        val tinyH = (48f * source.height / source.width.coerceAtLeast(1)).roundToInt().coerceIn(24, 96)
        val tiny = source.scale(tinyW, tinyH)
        val blurredTiny = boxBlurBitmap(tiny, radius = 3, passes = 2)
        if (blurredTiny !== tiny && !tiny.isRecycled) tiny.recycle()

        val outW = 192
        val outH = (192f * blurredTiny.height / blurredTiny.width.coerceAtLeast(1)).roundToInt().coerceIn(96, 384)
        val upscaled = blurredTiny.scale(outW, outH)
        if (!blurredTiny.isRecycled) blurredTiny.recycle()

        val hasGrade = preset != ColorFilterPreset.ORIGINAL && intensity > 0.01f
        if (!hasGrade && !isMirrored) return upscaled

        val processed = createBitmap(outW, outH)
        val c = Canvas(processed)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (hasGrade) {
            p.colorFilter = ColorMatrixColorFilter(
                ColorMatrix(EditorFilterMath.buildAndroidColorMatrixValues(preset, intensity))
            )
        }
        if (isMirrored) {
            val m = Matrix().apply {
                setScale(-1f, 1f, outW / 2f, outH / 2f)
            }
            c.drawBitmap(upscaled, m, p)
        } else {
            c.drawBitmap(upscaled, 0f, 0f, p)
        }
        if (!upscaled.isRecycled) upscaled.recycle()
        return processed
    }

    private fun boxBlurBitmap(src: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = src.width
        val h = src.height
        var current = IntArray(w * h)
        src.getPixels(current, 0, w, 0, 0, w, h)
        var next = IntArray(w * h)

        repeat(passes) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                for (x in 0 until w) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    var count = 0
                    val x0 = (x - radius).coerceAtLeast(0)
                    val x1 = (x + radius).coerceAtMost(w - 1)
                    for (nx in x0..x1) {
                        val px = current[rowOff + nx]
                        rSum += (px shr 16) and 0xFF
                        gSum += (px shr 8) and 0xFF
                        bSum += px and 0xFF
                        count++
                    }
                    next[rowOff + x] = Color.rgb(rSum / count, gSum / count, bSum / count)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    var count = 0
                    val y0 = (y - radius).coerceAtLeast(0)
                    val y1 = (y + radius).coerceAtMost(h - 1)
                    for (ny in y0..y1) {
                        val px = next[ny * w + x]
                        rSum += (px shr 16) and 0xFF
                        gSum += (px shr 8) and 0xFF
                        bSum += px and 0xFF
                        count++
                    }
                    current[y * w + x] = Color.rgb(rSum / count, gSum / count, bSum / count)
                }
            }
        }
        return Bitmap.createBitmap(current, w, h, Bitmap.Config.ARGB_8888)
    }
}

@OptIn(UnstableApi::class)
internal class BurmeseUnifiedCanvasOverlay(
    context: Context,
    private val windows: List<TimedCaptionWindow>,
    private val aspectMode: EditorAspectMode,
    private val settings: EditorExportSettings,
    private val visualAssets: ExportVisualAssets
) : CanvasOverlay(false) {

    private var videoWidth = 1280
    private var videoHeight = 720

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val blurDimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(72, 0, 0, 0)
    }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val captionTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = BurmeseCaptionFonts.loadAndroidTypeface(context, settings.captionFont)
        isFakeBoldText = settings.captionFont.isBoldWeight
    }
    private val titleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = BurmeseCaptionFonts.loadAndroidTypeface(context, settings.titleSettings.font)
        isFakeBoldText = true
    }
    private val wmTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = TypefaceProvider.boldSans
    }

    override fun configure(videoSize: androidx.media3.common.util.Size) {
        super.configure(videoSize)
        videoWidth = videoSize.width.coerceAtLeast(320)
        videoHeight = videoSize.height.coerceAtLeast(320)
    }

    override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        val canvasW = videoWidth.toFloat()
        val canvasH = videoHeight.toFloat()

        // 1. Blurred Margin Fill for Aspect Ratio != Original or Zoomed Out
        val backdrop = visualAssets.blurredBackdrop
        if ((aspectMode != EditorAspectMode.ORIGINAL || settings.videoTransform.scale < 0.99f) &&
            settings.videoTransform.blurredBackgroundEnabled &&
            backdrop != null &&
            !backdrop.isRecycled
        ) {
            drawBlurredAspectMargins(canvas, canvasW, canvasH, backdrop)
        }

        // 2. Subtitle Blur Cover Box (locked to video footage rect)
        if (settings.videoTransform.blurBoxEnabled) {
            drawBlurCoverBox(canvas, canvasW, canvasH, backdrop)
        }

        // 3. Unmirrored, Ungraded Frame Border
        if (settings.frameSettings.enabled) {
            drawFrameBorder(canvas, canvasW, canvasH)
        }

        // 4. Title Banner Overlay
        val titleCfg = settings.titleSettings
        if (titleCfg.enabled && titleCfg.text.isNotBlank()) {
            drawTitleOverlay(canvas, canvasW, canvasH)
        }

        // 5. Brand Logo Overlay
        if (settings.logoSettings.enabled) {
            drawLogoOverlay(canvas, canvasW, canvasH)
        }

        // 6. 10-Second Corner-Shifting "Made With HMA AI" Watermark
        if (settings.logoSettings.watermarkEnabled) {
            drawWatermarkOverlay(canvas, canvasW, canvasH, presentationTimeUs / 1_000L)
        }

        // 7. Burned Burmese Subtitles (topmost layer)
        if (settings.burnCaptions) {
            val caption = findCaptionBinarySearch(presentationTimeUs)?.trim()?.takeIf { it.isNotEmpty() }
            if (caption != null) {
                drawCaption(canvas, canvasW, canvasH, caption)
            }
        }
    }

    private fun drawBlurredAspectMargins(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        backdrop: Bitmap
    ) {
        val canvasRatio = canvasW / canvasH
        val srcRatio = visualAssets.sourceAspectRatio.coerceIn(0.2f, 5f)
        val unscaledRect = if (abs(canvasRatio - srcRatio) < 0.02f) {
            RectF(0f, 0f, canvasW, canvasH)
        } else if (srcRatio < canvasRatio) {
            val drawnW = canvasH * srcRatio
            val left = (canvasW - drawnW) / 2f
            RectF(left, 0f, left + drawnW, canvasH)
        } else {
            val drawnH = canvasW / srcRatio
            val top = (canvasH - drawnH) / 2f
            RectF(0f, top, canvasW, top + drawnH)
        }
        val insetScale = settings.videoTransform.scale.coerceIn(0.85f, 1.0f)
        val cx = unscaledRect.centerX()
        val cy = unscaledRect.centerY()
        val visibleRect = RectF(
            cx - (unscaledRect.width() * insetScale) / 2f,
            cy - (unscaledRect.height() * insetScale) / 2f,
            cx + (unscaledRect.width() * insetScale) / 2f,
            cy + (unscaledRect.height() * insetScale) / 2f
        )

        val srcCrop = centerCropSrcRect(backdrop.width, backdrop.height, canvasRatio)
        val fullCanvas = RectF(0f, 0f, canvasW, canvasH)
        val margins = listOf(
            RectF(0f, 0f, visibleRect.left, canvasH),
            RectF(visibleRect.right, 0f, canvasW, canvasH),
            RectF(visibleRect.left, 0f, visibleRect.right, visibleRect.top),
            RectF(visibleRect.left, visibleRect.bottom, visibleRect.right, canvasH)
        )
        bitmapPaint.alpha = 255
        margins.forEach { margin ->
            if (margin.width() > 1f && margin.height() > 1f) {
                canvas.withClip(margin) {
                    drawBitmap(backdrop, srcCrop, fullCanvas, bitmapPaint)
                    drawRect(margin, blurDimPaint)
                }
            }
        }
    }

    private fun drawBlurCoverBox(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        backdrop: Bitmap?
    ) {
        val vt = settings.videoTransform
        val videoRect = EditorVideoGeometry.computeVisibleVideoRectNormalized(
            containerRatio = canvasW / canvasH,
            sourceAspectRatio = visualAssets.sourceAspectRatio,
            videoScale = vt.scale
        )
        val mapped = EditorVideoGeometry.mapBlurBoxToContainer(
            videoRect = videoRect,
            boxX = vt.blurBoxX,
            boxY = vt.blurBoxY,
            boxW = vt.blurBoxWidth,
            boxH = vt.blurBoxHeight
        )
        val left = (mapped.left * canvasW).coerceIn(0f, canvasW)
        val top = (mapped.top * canvasH).coerceIn(0f, canvasH)
        val right = (mapped.right * canvasW).coerceIn(left + 4f, canvasW)
        val bottom = (mapped.bottom * canvasH).coerceIn(top + 4f, canvasH)
        val rect = RectF(left, top, right, bottom)
        val radius = min(canvasW, canvasH) * 0.012f

        if (backdrop != null && !backdrop.isRecycled) {
            val srcCrop = centerCropSrcRect(backdrop.width, backdrop.height, canvasW / canvasH)
            canvas.withSave {
                val clipPath = android.graphics.Path().apply {
                    addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
                }
                clipPath(clipPath)
                bitmapPaint.alpha = 225
                drawBitmap(backdrop, srcCrop, RectF(0f, 0f, canvasW, canvasH), bitmapPaint)
            }
        }

        bgPaint.shader = LinearGradient(
            rect.left, rect.top, rect.left, rect.bottom,
            intArrayOf(0x997A7E85.toInt(), 0xCC63676E.toInt(), 0x997A7E85.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, radius, radius, bgPaint)
        bgPaint.shader = null
    }

    private fun drawFrameBorder(canvas: Canvas, canvasW: Float, canvasH: Float) {
        val insetScale = settings.videoTransform.scale.coerceIn(0.85f, 1.0f)
        val fw = canvasW * insetScale
        val fh = canvasH * insetScale
        val fLeft = (canvasW - fw) / 2f
        val fTop = (canvasH - fh) / 2f
        val strokePx = (min(canvasW, canvasH) * settings.frameSettings.thickness.strokeFraction).coerceAtLeast(3f)
        val half = strokePx / 2f
        framePaint.color = settings.frameSettings.colorArgb
        framePaint.strokeWidth = strokePx
        canvas.drawRect(fLeft + half, fTop + half, fLeft + fw - half, fTop + fh - half, framePaint)
    }

    private fun drawTitleOverlay(canvas: Canvas, canvasW: Float, canvasH: Float) {
        val cfg = settings.titleSettings
        val fontSize = (canvasH * 0.040f * cfg.size.scaleFactor).coerceIn(18f, 68f)
        titleTextPaint.textSize = fontSize
        val maxW = (canvasW * 0.86f).roundToInt().coerceAtLeast(180)
        val layout = StaticLayout.Builder
            .obtain(cfg.text, 0, cfg.text.length, titleTextPaint, maxW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.12f)
            .setIncludePad(false)
            .build()

        val textW = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) } ?: maxW.toFloat()
        val padH = fontSize * 0.65f
        val padV = fontSize * 0.32f
        val boxW = (textW + padH * 2f).coerceAtMost(canvasW * 0.92f)
        val boxH = layout.height + padV * 2f

        val cx = cfg.normalizedX.coerceIn(0.15f, 0.85f) * canvasW
        val cy = cfg.normalizedY.coerceIn(0.08f, 0.90f) * canvasH
        val left = (cx - boxW / 2f).coerceIn(canvasW * 0.04f, (canvasW - boxW - canvasW * 0.04f).coerceAtLeast(0f))
        val top = (cy - boxH / 2f).coerceIn(canvasH * 0.03f, (canvasH - boxH - canvasH * 0.03f).coerceAtLeast(0f))

        if (cfg.hasBackground) {
            val alpha = (cfg.boxOpacity.coerceIn(0f, 1f) * 255f).roundToInt()
            bgPaint.color = Color.argb(
                alpha,
                Color.red(cfg.boxColorArgb),
                Color.green(cfg.boxColorArgb),
                Color.blue(cfg.boxColorArgb)
            )
            val r = fontSize * 0.36f
            canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), r, r, bgPaint)
        }

        canvas.withTranslation(left + (boxW - maxW) / 2f, top + padV) {
            titleTextPaint.style = Paint.Style.FILL
            titleTextPaint.color = cfg.colorArgb
            layout.draw(this)
        }
    }

    private fun drawLogoOverlay(canvas: Canvas, canvasW: Float, canvasH: Float) {
        val cfg = settings.logoSettings
        val cx = cfg.normalizedX.coerceIn(0.08f, 0.92f) * canvasW
        val cy = cfg.normalizedY.coerceIn(0.08f, 0.92f) * canvasH
        val alphaInt = (cfg.opacity.coerceIn(0.1f, 1f) * 255f).roundToInt().coerceIn(20, 255)
        val logoTargetW = (canvasW * cfg.size.widthFraction).coerceIn(48f, canvasW * 0.32f)

        val bmp = visualAssets.logoBitmap
        if (cfg.presetId != "hma_brand" && bmp != null && !bmp.isRecycled) {
            val ratio = bmp.height.toFloat() / bmp.width.coerceAtLeast(1).toFloat()
            val drawW = logoTargetW
            val drawH = (drawW * ratio).coerceAtMost(canvasH * 0.32f)
            val dst = RectF(cx - drawW / 2f, cy - drawH / 2f, cx + drawW / 2f, cy + drawH / 2f)
            bitmapPaint.alpha = alphaInt
            canvas.drawBitmap(bmp, null, dst, bitmapPaint)
            bitmapPaint.alpha = 255
        } else {
            val textSize = (logoTargetW * 0.22f).coerceIn(14f, 34f)
            wmTextPaint.textSize = textSize
            val label = "HMA AI"
            val tw = wmTextPaint.measureText(label)
            val badgeW = tw + textSize * 1.4f
            val badgeH = textSize * 2.0f
            val rect = RectF(cx - badgeW / 2f, cy - badgeH / 2f, cx + badgeW / 2f, cy + badgeH / 2f)
            bgPaint.color = Color.argb((alphaInt * 0.82f).roundToInt(), 20, 23, 31)
            canvas.drawRoundRect(rect, textSize * 0.55f, textSize * 0.55f, bgPaint)
            framePaint.color = Color.argb(alphaInt, 255, 86, 48)
            framePaint.strokeWidth = 2.5f
            canvas.drawRoundRect(rect, textSize * 0.55f, textSize * 0.55f, framePaint)
            wmTextPaint.color = Color.argb(alphaInt, 255, 255, 255)
            val textY = rect.centerY() - (wmTextPaint.descent() + wmTextPaint.ascent()) / 2f
            canvas.drawText(label, rect.centerX() - tw / 2f, textY, wmTextPaint)
        }
    }

    private fun drawWatermarkOverlay(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        timeMs: Long
    ) {
        val text = "Made With HMA AI"
        val fontSize = (min(canvasW, canvasH) * 0.025f).coerceIn(13f, 26f)
        wmTextPaint.textSize = fontSize
        val tw = wmTextPaint.measureText(text)
        val padH = fontSize * 0.75f
        val padV = fontSize * 0.38f
        val boxW = tw + padH * 2f
        val boxH = fontSize * 1.35f + padV * 2f
        val marginX = canvasW * 0.03f
        val marginY = canvasH * 0.03f

        val corner = EditorFilterMath.watermarkCornerForTimeMs(timeMs)
        val (left, top) = when (corner) {
            EditorLogoCorner.TOP_LEFT -> marginX to marginY
            EditorLogoCorner.TOP_RIGHT -> (canvasW - boxW - marginX) to marginY
            EditorLogoCorner.BOTTOM_LEFT -> marginX to (canvasH - boxH - marginY)
            EditorLogoCorner.BOTTOM_RIGHT -> (canvasW - boxW - marginX) to (canvasH - boxH - marginY)
        }

        val rect = RectF(left, top, left + boxW, top + boxH)
        bgPaint.color = Color.argb(122, 0, 0, 0)
        canvas.drawRoundRect(rect, boxH / 2f, boxH / 2f, bgPaint)
        wmTextPaint.color = Color.argb(225, 255, 255, 255)
        val textY = rect.centerY() - (wmTextPaint.descent() + wmTextPaint.ascent()) / 2f
        canvas.drawText(text, left + padH, textY, wmTextPaint)
    }

    private fun drawCaption(canvas: Canvas, canvasW: Float, canvasH: Float, caption: String) {
        val fontSize = (canvasH * 0.042f * settings.captionSize.scaleFactor).coerceIn(18f, 64f)
        captionTextPaint.textSize = fontSize

        val maxTextWidth = (canvasW * 0.84f).roundToInt().coerceAtLeast(200)
        val layout = StaticLayout.Builder
            .obtain(caption, 0, caption.length, captionTextPaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.15f)
            .setIncludePad(false)
            .build()

        val padH = when (settings.boxShape) {
            EditorCaptionBoxShape.PILL -> fontSize * 0.82f
            EditorCaptionBoxShape.FULL_BAR -> fontSize * 0.9f
            EditorCaptionBoxShape.ROUNDED_CARD -> fontSize * 0.68f
            EditorCaptionBoxShape.NONE -> 0f
        }
        val padV = if (settings.boxShape == EditorCaptionBoxShape.NONE) 0f else fontSize * 0.42f
        val boxWidth = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) } ?: maxTextWidth.toFloat()
        val rectWidth = when (settings.boxShape) {
            EditorCaptionBoxShape.FULL_BAR -> canvasW
            EditorCaptionBoxShape.NONE -> 0f
            else -> (boxWidth + padH * 2f).coerceAtMost(canvasW * 0.92f)
        }
        val left = if (settings.boxShape == EditorCaptionBoxShape.FULL_BAR) 0f else (canvasW - rectWidth) / 2f

        val totalBoxHeight = layout.height + padV * 2f
        val (top, bottom) = when (settings.captionPosition) {
            EditorCaptionPosition.TOP -> {
                val t = (canvasH * 0.08f).coerceAtLeast(16f)
                t to (t + totalBoxHeight).coerceAtMost(canvasH - 16f)
            }
            EditorCaptionPosition.MID_LOW -> {
                val b = canvasH - (canvasH * 0.22f)
                (b - totalBoxHeight).coerceAtLeast(16f) to b
            }
            EditorCaptionPosition.BOTTOM -> {
                val b = canvasH - (canvasH * 0.08f)
                (b - totalBoxHeight).coerceAtLeast(16f) to b
            }
        }

        val alphaInt = (settings.boxOpacity.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        if (settings.boxShape != EditorCaptionBoxShape.NONE && alphaInt > 0) {
            val baseColor = settings.boxColorArgb
            bgPaint.color = Color.argb(alphaInt, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
            val boxRect = RectF(left, top, left + rectWidth, bottom)
            val radius = when (settings.boxShape) {
                EditorCaptionBoxShape.PILL -> (bottom - top) / 2f
                EditorCaptionBoxShape.ROUNDED_CARD -> fontSize * 0.42f
                EditorCaptionBoxShape.FULL_BAR,
                EditorCaptionBoxShape.NONE -> 0f
            }
            if (radius > 0.5f) canvas.drawRoundRect(boxRect, radius, radius, bgPaint)
            else canvas.drawRect(boxRect, bgPaint)
        }

        canvas.withTranslation((canvasW - maxTextWidth) / 2f, top + padV) {
            val outlineDp = settings.outlineWidthDp.coerceIn(0f, 12f)
            if (outlineDp > 0.15f) {
                captionTextPaint.style = Paint.Style.STROKE
                captionTextPaint.strokeJoin = Paint.Join.ROUND
                captionTextPaint.strokeCap = Paint.Cap.ROUND
                captionTextPaint.strokeWidth = (outlineDp * (fontSize / 20f)).coerceAtLeast(1.5f)
                captionTextPaint.color = settings.outlineColorArgb
                layout.draw(this)
            }
            captionTextPaint.style = Paint.Style.FILL
            captionTextPaint.color = settings.textColorArgb
            layout.draw(this)
        }
    }

    private fun centerCropSrcRect(bmpW: Int, bmpH: Int, targetRatio: Float): Rect {
        val bmpRatio = bmpW.toFloat() / bmpH.coerceAtLeast(1).toFloat()
        return if (bmpRatio > targetRatio) {
            val cropW = (bmpH * targetRatio).roundToInt().coerceIn(1, bmpW)
            val left = ((bmpW - cropW) / 2f).roundToInt()
            Rect(left, 0, left + cropW, bmpH)
        } else {
            val cropH = (bmpW / targetRatio).roundToInt().coerceIn(1, bmpH)
            val top = ((bmpH - cropH) / 2f).roundToInt()
            Rect(0, top, bmpW, top + cropH)
        }
    }

    private fun findCaptionBinarySearch(timeUs: Long): String? {
        if (windows.isEmpty()) return null
        var low = 0
        var high = windows.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val win = windows[mid]
            when {
                timeUs < win.startUs -> high = mid - 1
                timeUs > win.endUs -> low = mid + 1
                else -> return win.text
            }
        }
        return null
    }
}

private object TypefaceProvider {
    val boldSans: android.graphics.Typeface =
        android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
}
