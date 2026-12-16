package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.media.VideoProcessor
import com.example.data.model.ExternalSubtitleFormat
import com.example.data.model.ExternalSubtitleTrack
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun ExternalSubtitleSyncCard(
    track: ExternalSubtitleTrack?,
    isImporting: Boolean,
    errorMessage: String?,
    strings: StudioStrings,
    onImportClick: () -> Unit,
    onUpdateOffsetMs: (Long) -> Unit,
    onRemoveTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    var showSyncControls by remember(track?.fileName) { mutableStateOf(track != null) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = hmaColors.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (track != null) hmaColors.brandAccent.copy(alpha = 0.38f) else hmaColors.cardBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (track == null) {
                // Empty / Import prompt state
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isImporting, onClick = onImportClick)
                        .testTag("import_subtitle_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(hmaColors.softAccentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(
                                color = hmaColors.brandAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Subtitles,
                                contentDescription = strings.importSubtitleTitle,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.importSubtitleTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.importSubtitleHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onImportClick,
                        enabled = !isImporting,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = hmaColors.brandAccent
                        ),
                        border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = strings.importSubtitleAction,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Supported format badges
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExternalSubtitleFormat.entries.forEach { fmt ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = hmaColors.neutralPillBg
                        ) {
                            Text(
                                text = ".${fmt.badge.lowercase(Locale.US)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                // Attached Subtitle Track Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hmaColors.softAccentBg
                    ) {
                        Text(
                            text = track.format.badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            ),
                            color = hmaColors.brandAccent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.fileName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = hmaColors.successInk,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = String.format(
                                    Locale.getDefault(),
                                    strings.subtitleAttachedFormat,
                                    track.format.badge,
                                    track.cueCount,
                                    VideoProcessor.formatTimecode(track.lastCueEndMs)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = hmaColors.successInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onImportClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("replace_subtitle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = strings.subtitleReplaceAction,
                            tint = hmaColors.brandAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = { showSyncControls = !showSyncControls },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_subtitle_offset_button")
                    ) {
                        Icon(
                            imageVector = if (showSyncControls) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = strings.subtitleOffsetLabel,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onRemoveTrack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("remove_subtitle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.subtitleRemoveAction,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = strings.subtitleChapterSyncReady,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Expandable Timing Offset & Live Preview Controls
                AnimatedVisibility(visible = showSyncControls) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val offsetSec = track.offsetMs / 1000.0
                        val offsetFormatted = if (track.offsetMs > 0L) {
                            String.format(Locale.US, "+%.1fs", offsetSec)
                        } else {
                            String.format(Locale.US, "%.1fs", offsetSec)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${strings.subtitleOffsetLabel}: $offsetFormatted",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (track.offsetMs != 0L) {
                                TextButton(
                                    onClick = { onUpdateOffsetMs(0L) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = strings.subtitleResetOffset,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = hmaColors.brandAccent
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = hmaColors.softAccentBg,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { onUpdateOffsetMs(track.offsetMs - 500L) }
                                    .testTag("subtitle_offset_minus")
                            ) {
                                Text(
                                    text = "-0.5s",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = hmaColors.brandAccent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }

                            Slider(
                                value = track.offsetMs.toFloat().coerceIn(-30_000f, 30_000f),
                                onValueChange = { raw ->
                                    val snapped = (raw / 500f).roundToLong() * 500L
                                    onUpdateOffsetMs(snapped)
                                },
                                valueRange = -30_000f..30_000f,
                                colors = SliderDefaults.colors(
                                    thumbColor = hmaColors.brandAccent,
                                    activeTrackColor = hmaColors.brandAccent
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            Surface(
                                shape = CircleShape,
                                color = hmaColors.softAccentBg,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { onUpdateOffsetMs(track.offsetMs + 500L) }
                                    .testTag("subtitle_offset_plus")
                            ) {
                                Text(
                                    text = "+0.5s",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = hmaColors.brandAccent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        val samples = remember(track.cues, track.offsetMs) {
                            track.previewSampleCues(limit = 2)
                        }
                        if (samples.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = hmaColors.inputPillBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = strings.subtitlePreviewLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = hmaColors.brandAccent
                                    )
                                    samples.forEach { cue ->
                                        Text(
                                            text = "[${VideoProcessor.formatTimecode(cue.startMs)}] ${cue.text}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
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

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
