package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.media.SubtitleTimelineSyncer
import com.example.data.media.VideoProcessor
import com.example.data.model.AppUiLanguage
import com.example.data.model.TimelineClip
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import com.example.ui.theme.WarmAmber
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipInspectorBottomSheet(
    clip: TimelineClip,
    outputStartMs: Long = 0L,
    totalVideoDurationMs: Long,
    canRemove: Boolean,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onSave: (
        newText: String,
        newVoiceSpeed: Float,
        newVideoSpeed: Float,
        isMuted: Boolean,
        newSourceStartMs: Long,
        newSourceEndMs: Long
    ) -> Unit,
    onSplit: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hmaColors = LocalHmaColors.current
    val safeVideoTotal = totalVideoDurationMs.coerceAtLeast(clip.sourceEndMs).coerceAtLeast(1_000L)

    var textDraft by remember(clip.id) { mutableStateOf(clip.text) }
    var voiceSpeedDraft by remember(clip.id) { mutableFloatStateOf(clip.voiceSpeed) }
    var videoSpeedDraft by remember(clip.id) { mutableFloatStateOf(clip.videoSpeed) }
    var mutedDraft by remember(clip.id) { mutableStateOf(clip.isMuted) }
    var sourceStartDraft by remember(clip.id) {
        mutableLongStateOf(clip.sourceStartMs.coerceIn(0L, (safeVideoTotal - 400L).coerceAtLeast(0L)))
    }
    var sourceEndDraft by remember(clip.id) {
        mutableLongStateOf(clip.sourceEndMs.coerceIn(sourceStartDraft + 400L, safeVideoTotal))
    }

    val draftSourceDuration = (sourceEndDraft - sourceStartDraft).coerceAtLeast(350L)
    val draftEffectiveAudioDuration = ((clip.audioDurationMs.coerceAtLeast(400L)) / voiceSpeedDraft.coerceIn(0.5f, 2.0f))
        .toLong().coerceAtLeast(400L)
    val draftActualVideoDuration = (draftSourceDuration.toFloat() / videoSpeedDraft.coerceIn(
        SubtitleTimelineSyncer.MIN_VIDEO_SPEED,
        SubtitleTimelineSyncer.MAX_VIDEO_SPEED
    )).toLong().coerceAtLeast(250L)
    val draftDriftMs = draftActualVideoDuration - draftEffectiveAudioDuration
    val isDraftSynced = abs(draftDriftMs) <= SubtitleTimelineSyncer.DRIFT_WARNING_THRESHOLD_MS

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${strings.editorClipInspectorTitle} #${clip.orderIndex}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val outEndMs = outputStartMs + draftEffectiveAudioDuration
                    Text(
                        text = if (uiLanguage == AppUiLanguage.BURMESE) {
                            "Recap အချိန်: ${VideoProcessor.formatTimecode(outputStartMs)} – ${VideoProcessor.formatTimecode(outEndMs)}"
                        } else {
                            "Output Time: ${VideoProcessor.formatTimecode(outputStartMs)} – ${VideoProcessor.formatTimecode(outEndMs)}"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = hmaColors.brandAccent
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("clip_inspector_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.closeLabel
                    )
                }
            }

            OutlinedTextField(
                value = textDraft,
                onValueChange = { textDraft = it },
                label = { Text(strings.editorClipTextLabel) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clip_inspector_text_input")
            )

            // Sync Status + Match Scene to Voice
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDraftSynced) hmaColors.successSoftBg else WarmAmber.copy(alpha = 0.14f),
                border = BorderStroke(
                    1.dp,
                    if (isDraftSynced) hmaColors.successInk.copy(alpha = 0.3f) else WarmAmber.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isDraftSynced) Icons.Filled.Check else Icons.Filled.SyncProblem,
                        contentDescription = null,
                        tint = if (isDraftSynced) hmaColors.successInk else WarmAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isDraftSynced) {
                            strings.editorClipDriftOkLabel
                        } else {
                            String.format(Locale.getDefault(), strings.editorClipDriftWarnFormat, draftDriftMs)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isDraftSynced) hmaColors.successInk else WarmAmber,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hmaColors.brandAccent,
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                videoSpeedDraft = SubtitleTimelineSyncer.computeAutoSyncedVideoSpeed(
                                    sourceDurationMs = draftSourceDuration,
                                    effectiveAudioDurationMs = draftEffectiveAudioDuration
                                )
                            }
                            .testTag("clip_match_scene_voice_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = strings.editorMatchSceneToVoiceButton,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Source Video Scene Trim Range Slider
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.editorSceneTrimLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "${VideoProcessor.formatTimecode(sourceStartDraft)} – ${VideoProcessor.formatTimecode(sourceEndDraft)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = hmaColors.brandAccent
                        )
                    }
                    val totalF = safeVideoTotal.toFloat().coerceAtLeast(1000f)
                    RangeSlider(
                        value = sourceStartDraft.toFloat().coerceIn(0f, totalF - 400f)..sourceEndDraft.toFloat().coerceIn(400f, totalF),
                        onValueChange = { range ->
                            val minGap = 400f
                            val s = range.start.coerceIn(0f, (totalF - minGap).coerceAtLeast(0f))
                            val e = range.endInclusive.coerceIn(s + minGap, totalF)
                            sourceStartDraft = s.roundToLong()
                            sourceEndDraft = e.roundToLong()
                        },
                        valueRange = 0f..totalF,
                        colors = SliderDefaults.colors(
                            thumbColor = hmaColors.brandAccent,
                            activeTrackColor = hmaColors.brandAccent
                        ),
                        modifier = Modifier.testTag("clip_scene_trim_slider")
                    )
                }
            }

            // Voiceover & Video Speed Sliders
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.editorVoiceSpeedLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = String.format(Locale.US, "%.2fx", voiceSpeedDraft),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = hmaColors.brandAccent
                        )
                    }
                    Slider(
                        value = voiceSpeedDraft,
                        onValueChange = { voiceSpeedDraft = (it * 20).toInt() / 20f },
                        valueRange = 0.50f..2.00f,
                        colors = SliderDefaults.colors(
                            thumbColor = hmaColors.brandAccent,
                            activeTrackColor = hmaColors.brandAccent
                        ),
                        modifier = Modifier.testTag("clip_voice_speed_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.editorVideoSpeedLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = String.format(Locale.US, "%.2fx", videoSpeedDraft),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = hmaColors.brandAccent
                        )
                    }
                    Slider(
                        value = videoSpeedDraft.coerceIn(
                            SubtitleTimelineSyncer.MIN_VIDEO_SPEED,
                            SubtitleTimelineSyncer.MAX_VIDEO_SPEED
                        ),
                        onValueChange = { videoSpeedDraft = (it * 20).toInt() / 20f },
                        valueRange = SubtitleTimelineSyncer.MIN_VIDEO_SPEED..SubtitleTimelineSyncer.MAX_VIDEO_SPEED,
                        colors = SliderDefaults.colors(
                            thumbColor = hmaColors.brandAccent,
                            activeTrackColor = hmaColors.brandAccent
                        ),
                        modifier = Modifier.testTag("clip_video_speed_slider")
                    )
                }
            }

            // Mute Clip Switch
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = hmaColors.cardSurface,
                border = BorderStroke(1.dp, hmaColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.editorMuteClipLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = mutedDraft,
                        onCheckedChange = { mutedDraft = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = hmaColors.brandAccent
                        ),
                        modifier = Modifier.testTag("clip_mute_switch")
                    )
                }
            }

            // Split & Remove Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onSplit()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("clip_split_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCut,
                        contentDescription = null,
                        tint = hmaColors.brandAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.editorSplitClipButton)
                }

                OutlinedButton(
                    onClick = {
                        onRemove()
                        onDismiss()
                    },
                    enabled = canRemove,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("clip_remove_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.editorRemoveClipButton,
                        color = if (canRemove) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    onSave(
                        textDraft,
                        voiceSpeedDraft,
                        videoSpeedDraft,
                        mutedDraft,
                        sourceStartDraft,
                        sourceEndDraft
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = hmaColors.brandAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("clip_save_button")
            ) {
                Text(
                    text = if (uiLanguage == AppUiLanguage.BURMESE) "သိမ်းမည်" else "Apply Changes",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
