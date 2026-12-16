package com.example.ui.screens

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.media.VideoProcessor
import com.example.data.model.AppUiLanguage
import com.example.data.model.ExportLanguageFilter
import com.example.data.model.ExportedVideo
import com.example.data.model.GeneratedRecap
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExportedScreen(
    allExportedCount: Int,
    exportedVideos: List<ExportedVideo>,
    totalExportedBytes: Long,
    selectedFlagFilter: ExportLanguageFilter,
    allRecapsCount: Int,
    recaps: List<GeneratedRecap>,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onSelectFlagFilter: (ExportLanguageFilter) -> Unit,
    onOpenFairUse: (ExportedVideo) -> Unit,
    onSaveToGallery: (ExportedVideo) -> Unit,
    onShareVideo: (ExportedVideo) -> Unit,
    onDeleteVideo: (ExportedVideo) -> Unit,
    onOpenRecap: (GeneratedRecap) -> Unit,
    onExportSrt: (GeneratedRecap) -> Unit,
    onDeleteRecap: (Long) -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    val clipboardManager = LocalClipboardManager.current
    val dateFormatter = remember { SimpleDateFormat("d/M/yyyy", Locale.getDefault()) }
    var previewingVideo by remember { mutableStateOf<ExportedVideo?>(null) }

    if (allExportedCount == 0 && allRecapsCount == 0) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 32.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.padding(bottom = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(hmaColors.inputPillBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.FileUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = strings.emptyExportedMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val totalMbDouble = totalExportedBytes / (1024.0 * 1024.0)
    val totalMbLabel = if (totalMbDouble in 0.01..9.99) {
        String.format(Locale.US, "%.1f", totalMbDouble)
    } else {
        String.format(Locale.US, "%.0f", totalMbDouble)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top horizontal flag filter bar
            Surface(
                shape = RoundedCornerShape(50),
                color = hmaColors.neutralPillBg,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExportLanguageFilter.entries.forEach { flag ->
                        val selected = selectedFlagFilter == flag
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) hmaColors.cardSurface else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, hmaColors.cardBorder) else null,
                            shadowElevation = if (selected && !hmaColors.isDark) 2.dp else 0.dp,
                            modifier = Modifier
                                .height(42.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectFlagFilter(flag) }
                                .testTag("export_flag_filter_${flag.name}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (flag == ExportLanguageFilter.ALL) {
                                        strings.filterAll
                                    } else {
                                        flag.flagEmoji
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = if (flag == ExportLanguageFilter.ALL) 14.sp else 18.sp
                                    ),
                                    color = if (selected && flag == ExportLanguageFilter.ALL) {
                                        hmaColors.brandAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Storage summary badge pill
            Surface(
                shape = RoundedCornerShape(50),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder)
            ) {
                Text(
                    text = String.format(Locale.getDefault(), strings.exportedStorageFormat, totalMbLabel),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(exportedVideos, key = { "video_${it.id}" }) { video ->
                    ExportedMp4Card(
                        video = video,
                        dateLabel = dateFormatter.format(Date(video.createdAt)),
                        strings = strings,
                        onPlayPreview = { previewingVideo = video },
                        onOpenFairUse = { onOpenFairUse(video) },
                        onSaveToGallery = { onSaveToGallery(video) },
                        onShareVideo = { onShareVideo(video) },
                        onDeleteVideo = { onDeleteVideo(video) }
                    )
                }

                if (recaps.isNotEmpty()) {
                    item(key = "scripts_section_header") {
                        Text(
                            text = strings.exportedScriptsSection,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                    }

                    items(recaps, key = { "recap_${it.id}" }) { item ->
                        SavedRecapSrtCard(
                            item = item,
                            uiLanguage = uiLanguage,
                            strings = strings,
                            onOpenRecap = { onOpenRecap(item) },
                            onCopySrt = {
                                clipboardManager.setText(AnnotatedString(item.toSrtString()))
                                onShowSnackbar(strings.copiedSrtToast)
                            },
                            onExportSrt = { onExportSrt(item) },
                            onDeleteRecap = { onDeleteRecap(item.id) }
                        )
                    }
                }
            }
        }
    }

    val targetPreview = previewingVideo
    if (targetPreview != null) {
        ExportedVideoPreviewDialog(
            video = targetPreview,
            strings = strings,
            onDismiss = { previewingVideo = null }
        )
    }
}

@Composable
private fun ExportedMp4Card(
    video: ExportedVideo,
    dateLabel: String,
    strings: StudioStrings,
    onPlayPreview: () -> Unit,
    onOpenFairUse: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShareVideo: () -> Unit,
    onDeleteVideo: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val coralAccent = hmaColors.brandAccent
    val softPeachBg = hmaColors.softAccentBg
    val circleBtnBg = hmaColors.neutralPillBg
    val savedGreenBg = hmaColors.successSoftBg

    val thumbBitmap by produceState<android.graphics.Bitmap?>(initialValue = null, video.thumbnailPath) {
        value = withContext(Dispatchers.IO) {
            val path = video.thumbnailPath
            if (!path.isNullOrBlank() && File(path).exists()) {
                BitmapFactory.decodeFile(path)
            } else {
                null
            }
        }
    }

    val mbDouble = video.fileSizeBytes / (1024.0 * 1024.0)
    val mbText = if (mbDouble in 0.01..9.99) {
        String.format(Locale.US, "%.1f MB", mbDouble)
    } else {
        String.format(Locale.US, "%.0f MB", mbDouble)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = hmaColors.cardSurface,
        border = BorderStroke(1.dp, hmaColors.cardBorder),
        shadowElevation = if (hmaColors.isDark) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exported_video_card_${video.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Playable Thumbnail Box
                Box(
                    modifier = Modifier
                        .width(104.dp)
                        .height(70.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                            )
                        )
                        .clickable(onClick = onPlayPreview)
                        .testTag("exported_video_play_${video.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap!!.asImageBitmap(),
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.25f))
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play exported video",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = VideoProcessor.formatTimecode(video.durationMs),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (video.languageFlag.flagEmoji.isNotBlank()) {
                            Text(
                                text = video.languageFlag.flagEmoji,
                                fontSize = 16.sp
                            )
                        }
                        Text(
                            text = VideoProcessor.formatTimecode(video.durationMs),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = mbText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // Bottom Action Row: [ ✨ Recap Fair Use ]  [ Gallery ]  [ Share ]  [ Delete ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = softPeachBg,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenFairUse)
                        .testTag("fair_use_button_${video.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = coralAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.recapFairUseButton,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            ),
                            color = coralAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Gallery Save Circle
                Surface(
                    shape = CircleShape,
                    color = if (video.savedToGallery) savedGreenBg else circleBtnBg,
                    modifier = Modifier
                        .size(46.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onSaveToGallery)
                        .testTag("save_gallery_button_${video.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (video.savedToGallery) Icons.Filled.Check else Icons.Filled.Image,
                            contentDescription = strings.savedToGalleryToast,
                            tint = if (video.savedToGallery) hmaColors.successInk else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Share Circle
                Surface(
                    shape = CircleShape,
                    color = circleBtnBg,
                    modifier = Modifier
                        .size(46.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onShareVideo)
                        .testTag("share_video_button_${video.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = strings.exportShareButton,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Delete Circle
                Surface(
                    shape = CircleShape,
                    color = circleBtnBg,
                    modifier = Modifier
                        .size(46.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onDeleteVideo)
                        .testTag("delete_video_button_${video.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete video",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ExportedVideoPreviewDialog(
    video: ExportedVideo,
    strings: StudioStrings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val player = remember(video.filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(video.filePath))))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(video.filePath) {
        onDispose {
            runCatching { player.release() }
        }
    }

    val videoAspectRatio by produceState(initialValue = 16f / 9f, key1 = video.filePath) {
        value = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(video.filePath)
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (w != null && h != null && w > 0 && h > 0) {
                    val (effW, effH) = if (rot == 90 || rot == 270) h to w else w to h
                    (effW.toFloat() / effH.toFloat()).coerceIn(0.4f, 2.5f)
                } else {
                    16f / 9f
                }
            } catch (_: Exception) {
                16f / 9f
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Black,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.closeLabel,
                            tint = Color.White
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val playerModifier = if (videoAspectRatio < 1f) {
                        Modifier
                            .heightIn(max = maxHeight)
                            .aspectRatio(videoAspectRatio, matchHeightConstraintsFirst = true)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(videoAspectRatio)
                    }
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                this.player = player
                                useController = true
                            }
                        },
                        modifier = playerModifier
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedRecapSrtCard(
    item: GeneratedRecap,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onOpenRecap: () -> Unit,
    onCopySrt: () -> Unit,
    onExportSrt: () -> Unit,
    onDeleteRecap: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = hmaColors.cardSurface,
        border = BorderStroke(1.dp, hmaColors.cardBorder),
        shadowElevation = if (hmaColors.isDark) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenRecap)
            .testTag("exported_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = hmaColors.softAccentBg
                        ) {
                            Text(
                                text = if (uiLanguage == AppUiLanguage.BURMESE) {
                                    item.outputLanguage.labelMm
                                } else {
                                    item.outputLanguage.labelEn
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = hmaColors.brandAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "${item.beats.size} ${strings.beatsUnit} · ${item.subtitles.size} ${strings.cuesUnit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDeleteRecap,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_recap_button_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete project",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopySrt,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = hmaColors.brandAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.copySrtButton)
                }
                Button(
                    onClick = onExportSrt,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = hmaColors.brandAccent,
                        contentColor = Color.White
                    ),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SaveAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.exportSrtButton)
                }
            }
        }
    }
}
