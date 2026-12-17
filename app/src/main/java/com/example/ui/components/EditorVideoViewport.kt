package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.media.MediaMetadataRetriever
import android.os.Build
import android.view.LayoutInflater
import android.view.TextureView
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.ColorFilterPreset
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorLogoCorner
import com.example.data.model.VideoSelection
import com.example.ui.theme.LocalHmaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun EditorVideoViewport(
    video: VideoSelection,
    exoPlayer: ExoPlayer,
    previewHeight: Dp,
    aspectMode: EditorAspectMode,
    exportSettings: EditorExportSettings,
    showCaptions: Boolean,
    activeCaptionText: String,
    playheadMs: Long,
    isVideoExpanded: Boolean,
    isBlurBoxEditing: Boolean,
    onToggleExpand: () -> Unit,
    onTapCaptions: () -> Unit,
    onUpdateSettings: (EditorExportSettings) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val density = LocalDensity.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val latestSettings by rememberUpdatedState(exportSettings)
    var fallbackBitmap by remember(video.uriString) { mutableStateOf<Bitmap?>(null) }
    var sourceAspectRatio by remember(video.uriString) {
        val t = video.thumbnail
        val initial = if (t != null && t.height > 0) t.width.toFloat() / t.height.toFloat() else (16f / 9f)
        mutableFloatStateOf(initial.coerceIn(0.2f, 5f))
    }

    LaunchedEffect(video.uriString, video.thumbnail) {
        val loaded = withContext(Dispatchers.IO) {
            var ratio: Float? = null
            var frame: Bitmap? = null
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, video.uriString.toUri())
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (w != null && h != null && w > 0 && h > 0) {
                    val (effW, effH) = if (rot == 90 || rot == 270) h to w else w to h
                    ratio = (effW.toFloat() / effH.toFloat()).coerceIn(0.2f, 5f)
                }
                if (video.thumbnail == null) {
                    frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(-1L)
                }
            } catch (_: Exception) {
                // Keep safe defaults
            } finally {
                runCatching { retriever.release() }
            }
            ratio to frame
        }
        loaded.first?.let { sourceAspectRatio = it }
        if (video.thumbnail == null && loaded.second != null) {
            fallbackBitmap = loaded.second
        }
    }

    val activeThumbBitmap = remember(video.thumbnail, fallbackBitmap) {
        (video.thumbnail ?: fallbackBitmap)?.asImageBitmap()
    }
    val customLogoBitmap by rememberLocalLogoBitmap(exportSettings.logoSettings.customUriString)

    val transform = exportSettings.videoTransform
    val colorCfg = exportSettings.colorFilter
    val composeColorFilter = remember(colorCfg.preset, colorCfg.intensity) {
        EditorFilterMath.composeColorFilter(colorCfg.preset, colorCfg.intensity)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(previewHeight)
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        val frameModifier = aspectMode.ratio?.let { r ->
            Modifier
                .fillMaxHeight()
                .aspectRatio(r, matchHeightConstraintsFirst = true)
        } ?: Modifier.fillMaxSize()

        BoxWithConstraints(
            modifier = frameModifier.clipToBounds()
        ) {
            val frameWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val frameHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val clampedScale = transform.scale.coerceIn(0.85f, 1.5f)
            val videoRect = EditorVideoGeometry.computeVisibleVideoRectNormalized(
                containerRatio = frameWidthPx / frameHeightPx,
                sourceAspectRatio = sourceAspectRatio,
                videoScale = clampedScale
            )
            val latestFrameWidthPx by rememberUpdatedState(frameWidthPx)
            val latestFrameHeightPx by rememberUpdatedState(frameHeightPx)
            val latestVideoWidthPx by rememberUpdatedState((frameWidthPx * videoRect.width).coerceAtLeast(1f))
            val latestVideoHeightPx by rememberUpdatedState((frameHeightPx * videoRect.height).coerceAtLeast(1f))

            // 1. Blurred Fill Side/Top-Bottom Backdrop when Aspect Ratio != Original or Zoomed Out
            if ((aspectMode != EditorAspectMode.ORIGINAL || clampedScale < 0.99f) &&
                transform.blurredBackgroundEnabled &&
                activeThumbBitmap != null
            ) {
                Image(
                    bitmap = activeThumbBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = composeColorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = if (transform.isMirrored) -1.16f else 1.16f
                            scaleY = 1.16f
                        }
                        .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(20.dp) else Modifier)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                )
            }

            // 2. Live Video Layer (Transformable TextureView + Color Grading)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = if (transform.isMirrored) -clampedScale else clampedScale
                        scaleY = clampedScale
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(
                            R.layout.editor_texture_player_view,
                            FrameLayout(ctx),
                            false
                        ) as PlayerView).apply {
                            player = exoPlayer
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    update = { view ->
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        val surface = view.videoSurfaceView as? TextureView
                        if (surface != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            if (colorCfg.preset != ColorFilterPreset.ORIGINAL && colorCfg.intensity > 0.01f) {
                                val cm = ColorMatrix(
                                    EditorFilterMath.buildAndroidColorMatrixValues(
                                        colorCfg.preset,
                                        colorCfg.intensity
                                    )
                                )
                                surface.setRenderEffect(
                                    AndroidRenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm))
                                )
                            } else {
                                surface.setRenderEffect(null)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Lightweight color-filter preview tint fallback for API < 31
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
                    colorCfg.preset != ColorFilterPreset.ORIGINAL &&
                    colorCfg.intensity > 0.01f
                ) {
                    val overlayTint = when (colorCfg.preset) {
                        ColorFilterPreset.ORIGINAL -> Color.Transparent
                        ColorFilterPreset.VIVID -> Color(0x22FF4081)
                        ColorFilterPreset.WARM -> Color(0x33FF9800)
                        ColorFilterPreset.COOL -> Color(0x3300B0FF)
                        ColorFilterPreset.CINEMATIC -> Color(0x380F172A)
                    }.copy(alpha = 0.24f * colorCfg.intensity)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(overlayTint)
                    )
                }
            }

            // 3. Draggable & Resizable Subtitle Blur Cover Box (locked to video footage rect)
            if (transform.blurBoxEnabled) {
                val mappedBox = EditorVideoGeometry.mapBlurBoxToContainer(
                    videoRect = videoRect,
                    boxX = transform.blurBoxX,
                    boxY = transform.blurBoxY,
                    boxW = transform.blurBoxWidth,
                    boxH = transform.blurBoxHeight
                )
                val boxXPx = (mappedBox.left * frameWidthPx).roundToInt()
                val boxYPx = (mappedBox.top * frameHeightPx).roundToInt()
                val boxW = (maxWidth * mappedBox.width).coerceAtLeast(24.dp)
                val boxH = (maxHeight * mappedBox.height).coerceAtLeast(14.dp)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(boxXPx, boxYPx) }
                        .size(width = boxW, height = boxH)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xBB7A7E85),
                                        Color(0xE863676E),
                                        Color(0xBB7A7E85)
                                    )
                                )
                            )
                            .then(
                                if (isBlurBoxEditing) {
                                    Modifier.border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.7f),
                                        RoundedCornerShape(4.dp)
                                    )
                                } else Modifier
                            )
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val cur = latestSettings.videoTransform
                                    val dx = dragAmount.x / latestVideoWidthPx
                                    val dy = dragAmount.y / latestVideoHeightPx
                                    val maxLeft = (1f - cur.blurBoxWidth).coerceAtLeast(0f)
                                    val maxTop = (1f - cur.blurBoxHeight).coerceAtLeast(0f)
                                    onUpdateSettings(
                                        latestSettings.copy(
                                            videoTransform = cur.copy(
                                                blurBoxX = (cur.blurBoxX + dx).coerceIn(0f, maxLeft),
                                                blurBoxY = (cur.blurBoxY + dy).coerceIn(0f, maxTop)
                                            )
                                        )
                                    )
                                }
                            }
                            .testTag("editor_blur_cover_box")
                    )

                    if (isBlurBoxEditing) {
                        // Top-right Close (✕) Handle
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 8.dp, y = (-10).dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable {
                                    onUpdateSettings(
                                        latestSettings.copy(
                                            videoTransform = latestSettings.videoTransform.copy(blurBoxEnabled = false)
                                        )
                                    )
                                }
                                .testTag("editor_blur_box_close")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Hide blur box",
                                    tint = Color(0xFF1E293B),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        // Bottom-right Resize (⤢) Handle
                        Surface(
                            shape = CircleShape,
                            color = hmaColors.brandAccent,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 8.dp, y = 10.dp)
                                .size(26.dp)
                                .clip(CircleShape)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val cur = latestSettings.videoTransform
                                        val dw = dragAmount.x / latestVideoWidthPx
                                        val dh = dragAmount.y / latestVideoHeightPx
                                        val maxW = (1f - cur.blurBoxX).coerceAtLeast(0.18f)
                                        val maxH = (1f - cur.blurBoxY).coerceAtLeast(0.06f)
                                        onUpdateSettings(
                                            latestSettings.copy(
                                                videoTransform = cur.copy(
                                                    blurBoxWidth = (cur.blurBoxWidth + dw).coerceIn(0.18f, maxW),
                                                    blurBoxHeight = (cur.blurBoxHeight + dh).coerceIn(0.06f, maxH)
                                                )
                                            )
                                        )
                                    }
                                }
                                .testTag("editor_blur_box_resize")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInFull,
                                    contentDescription = "Resize blur box",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Ungraded, Unmirrored Frame Border Overlay (hugs inner video if scaled < 1.0x)
            val frameCfg = exportSettings.frameSettings
            if (frameCfg.enabled) {
                val insetScale = clampedScale.coerceAtMost(1.0f)
                val borderW = (min(maxWidth.value, maxHeight.value) * frameCfg.thickness.strokeFraction).dp
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxSize(insetScale)
                        .border(width = borderW, color = Color(frameCfg.colorArgb))
                )
            }

            // 5. Draggable Title Banner Overlay (unmirrored & ungraded)
            val titleCfg = exportSettings.titleSettings
            if (titleCfg.enabled && titleCfg.text.isNotBlank()) {
                val centerX = titleCfg.normalizedX.coerceIn(0.15f, 0.85f)
                val centerY = titleCfg.normalizedY.coerceIn(0.08f, 0.90f)
                val titleOffsetY = ((centerY - 0.5f) * frameHeightPx).roundToInt()
                val titleOffsetX = ((centerX - 0.5f) * frameWidthPx).roundToInt()
                val titleFontSize = (13.5f * titleCfg.size.scaleFactor).sp

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (titleCfg.hasBackground) {
                        Color(titleCfg.boxColorArgb).copy(alpha = titleCfg.boxOpacity)
                    } else Color.Transparent,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(titleOffsetX, titleOffsetY) }
                        .padding(horizontal = 16.dp)
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val cur = latestSettings.titleSettings
                                onUpdateSettings(
                                    latestSettings.copy(
                                        titleSettings = cur.copy(
                                            normalizedX = (cur.normalizedX + dragAmount.x / latestFrameWidthPx).coerceIn(0.15f, 0.85f),
                                            normalizedY = (cur.normalizedY + dragAmount.y / latestFrameHeightPx).coerceIn(0.08f, 0.90f)
                                        )
                                    )
                                )
                            }
                        }
                        .testTag("editor_title_overlay")
                ) {
                    Text(
                        text = titleCfg.text,
                        fontFamily = BurmeseCaptionFonts.composeFontFamily(titleCfg.font),
                        fontWeight = FontWeight.Bold,
                        fontSize = titleFontSize,
                        color = Color(titleCfg.colorArgb),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // 6. Draggable Brand Logo Overlay
            val logoCfg = exportSettings.logoSettings
            if (logoCfg.enabled) {
                val logoWidthDp = (maxWidth * logoCfg.size.widthFraction).coerceIn(28.dp, 92.dp)
                val lx = ((logoCfg.normalizedX.coerceIn(0.08f, 0.92f) - 0.5f) * frameWidthPx).roundToInt()
                val ly = ((logoCfg.normalizedY.coerceIn(0.08f, 0.92f) - 0.5f) * frameHeightPx).roundToInt()

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(lx, ly) }
                        .alpha(logoCfg.opacity.coerceIn(0.1f, 1f))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val cur = latestSettings.logoSettings
                                onUpdateSettings(
                                    latestSettings.copy(
                                        logoSettings = cur.copy(
                                            normalizedX = (cur.normalizedX + dragAmount.x / latestFrameWidthPx).coerceIn(0.08f, 0.92f),
                                            normalizedY = (cur.normalizedY + dragAmount.y / latestFrameHeightPx).coerceIn(0.08f, 0.92f)
                                        )
                                    )
                                )
                            }
                        }
                        .testTag("editor_logo_overlay")
                ) {
                    when {
                        logoCfg.presetId == "custom" && customLogoBitmap != null -> {
                            Image(
                                bitmap = customLogoBitmap!!,
                                contentDescription = "Custom Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(logoWidthDp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                        logoCfg.presetId == "hma_brand" -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xCC14171F),
                                border = BorderStroke(1.dp, hmaColors.brandAccent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(hmaColors.brandAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "H",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = Color.White
                                        )
                                    }
                                    Text(
                                        text = "HMA AI",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        else -> {
                            Image(
                                painter = painterResource(id = R.drawable.ic_hma_ai_logo),
                                contentDescription = "HMA AI Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(logoWidthDp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                }
            }

            // 7. 10-Second Corner-Shifting "Made With HMA AI" Watermark
            if (logoCfg.watermarkEnabled) {
                val wmCorner = EditorFilterMath.watermarkCornerForTimeMs(playheadMs)
                val wmAlignment = when (wmCorner) {
                    EditorLogoCorner.TOP_LEFT -> Alignment.TopStart
                    EditorLogoCorner.TOP_RIGHT -> Alignment.TopEnd
                    EditorLogoCorner.BOTTOM_LEFT -> Alignment.BottomStart
                    EditorLogoCorner.BOTTOM_RIGHT -> Alignment.BottomEnd
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.48f),
                    modifier = Modifier
                        .align(wmAlignment)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("editor_watermark_overlay")
                ) {
                    Text(
                        text = "Made With HMA AI",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // 8. Live Unmirrored, Ungraded Burmese Captions
            if (showCaptions && activeCaptionText.isNotBlank()) {
                CaptionOverlayPreviewContent(
                    text = activeCaptionText,
                    settings = exportSettings,
                    baseFontSizeSp = 13.5f,
                    applyPositionPadding = true,
                    modifier = Modifier.clickable(onClick = onTapCaptions)
                )
            }
        }

        // Bottom-right Fullscreen Expand Icon
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.5f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(36.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(onClick = onToggleExpand)
                .testTag("editor_expand_video_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isVideoExpanded) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    contentDescription = "Expand video",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
