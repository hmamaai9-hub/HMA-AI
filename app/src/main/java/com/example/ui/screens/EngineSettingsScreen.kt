package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapRequestConfig
import com.example.data.model.RecapTone
import com.example.data.model.VoicePersona
import com.example.ui.components.VoiceAvatarOrb
import com.example.ui.components.VoiceSpeedSliderControl
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LocalHmaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngineSettingsScreen(
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    config: RecapRequestConfig,
    selectedVoice: VoicePersona,
    voiceSpeedMap: Map<VoicePersona, Float>,
    onSelectAiEngine: (AiEngineMode) -> Unit,
    onSelectVoicePersona: (VoicePersona) -> Unit,
    onSelectVoiceSpeed: (VoicePersona, Float) -> Unit,
    onSelectUiLanguage: (AppUiLanguage) -> Unit,
    onSelectOutputLanguage: (RecapOutputLanguage) -> Unit,
    onSelectTone: (RecapTone) -> Unit,
    onSelectLength: (RecapLength) -> Unit,
    onUpdateFocus: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("engine_settings_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.engineTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = strings.engineSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Dual AI Engine Selector Cards (HMA AI Engine vs Gemini AI Engine)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.engineSelectorTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    AiEngineOptionCard(
                        mode = AiEngineMode.HMA_AI,
                        title = strings.engineHmaTitle,
                        subtitleTag = strings.engineHmaTag,
                        description = strings.engineHmaDesc,
                        workflowBadge = strings.engineWorkflowChips,
                        activeBadge = strings.engineActiveBadge,
                        icon = Icons.Filled.AutoAwesome,
                        accentColor = hmaColors.brandAccent,
                        selected = config.aiEngine == AiEngineMode.HMA_AI,
                        onClick = { onSelectAiEngine(AiEngineMode.HMA_AI) },
                        modifier = Modifier.testTag("engine_card_hma_ai")
                    )

                    AiEngineOptionCard(
                        mode = AiEngineMode.GEMINI_AI,
                        title = strings.engineGeminiTitle,
                        subtitleTag = strings.engineGeminiTag,
                        description = strings.engineGeminiDesc,
                        workflowBadge = strings.engineWorkflowChips,
                        activeBadge = strings.engineActiveBadge,
                        icon = Icons.Filled.Memory,
                        accentColor = ElectricCyan,
                        selected = config.aiEngine == AiEngineMode.GEMINI_AI,
                        onClick = { onSelectAiEngine(AiEngineMode.GEMINI_AI) },
                        modifier = Modifier.testTag("engine_card_gemini_ai")
                    )
                }
            }

            // Default Narration Voice Card (Free Thiha Male & Nilar Female ready from launch)
            item {
                EngineSectionCard(title = strings.engineDefaultVoiceTitle) {
                    Text(
                        text = strings.engineDefaultVoiceDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            Triple(VoicePersona.THIHA_FREE, strings.voiceQuickMaleChip, Color(0xFF0EA5E9)),
                            Triple(VoicePersona.NILAR_FREE, strings.voiceQuickFemaleChip, hmaColors.brandAccent)
                        ).forEach { (persona, label, accent) ->
                            val isSelected = selectedVoice == persona
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (isSelected) {
                                    accent.copy(alpha = if (hmaColors.isDark) 0.18f else 0.10f)
                                } else {
                                    hmaColors.neutralPillBg
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.6.dp else 1.dp,
                                    color = if (isSelected) accent else hmaColors.cardBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onSelectVoicePersona(persona) }
                                    .testTag("engine_voice_${persona.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        VoiceAvatarOrb(persona = persona, size = 32.dp)
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color(0xFF10B981).copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = strings.voiceFreeBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                ),
                                                color = Color(0xFF059669),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isSelected) strings.engineActiveBadge else strings.voiceBurmeseClarityBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VoicePersona.entries.filter { !it.isFreeTier }.forEach { persona ->
                            val selected = selectedVoice == persona
                            val label = if (uiLanguage == AppUiLanguage.BURMESE) {
                                "${persona.displayNameMm} (${persona.genderMm})"
                            } else {
                                "${persona.displayNameEn} (${persona.genderEn})"
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectVoicePersona(persona) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = hmaColors.softAccentBg,
                                    selectedLabelColor = hmaColors.brandAccent
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("engine_voice_${persona.name.lowercase()}")
                            )
                        }
                    }

                    // Per-Voice 0.5x – 2.0x Speed Sliders (Thiha Male, Nilar Female, and optional selected Gemini voice)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VoiceSpeedSliderControl(
                            title = "${strings.voiceQuickMaleChip} · ${strings.speedLabel}",
                            speed = voiceSpeedMap[VoicePersona.THIHA_FREE] ?: 1.15f,
                            resetLabel = strings.voiceSpeedResetLabel,
                            accentColor = Color(0xFF0EA5E9),
                            onSpeedChange = { speed -> onSelectVoiceSpeed(VoicePersona.THIHA_FREE, speed) },
                            compact = true,
                            showPresets = false,
                            testTagPrefix = "engine_thiha_speed"
                        )

                        VoiceSpeedSliderControl(
                            title = "${strings.voiceQuickFemaleChip} · ${strings.speedLabel}",
                            speed = voiceSpeedMap[VoicePersona.NILAR_FREE] ?: 1.15f,
                            resetLabel = strings.voiceSpeedResetLabel,
                            accentColor = hmaColors.brandAccent,
                            onSpeedChange = { speed -> onSelectVoiceSpeed(VoicePersona.NILAR_FREE, speed) },
                            compact = true,
                            showPresets = false,
                            testTagPrefix = "engine_nilar_speed"
                        )

                        if (!selectedVoice.isFreeTier) {
                            val activeVoiceLabel = if (uiLanguage == AppUiLanguage.BURMESE) {
                                selectedVoice.displayNameMm
                            } else {
                                selectedVoice.displayNameEn
                            }
                            VoiceSpeedSliderControl(
                                title = "$activeVoiceLabel · ${strings.speedLabel}",
                                speed = voiceSpeedMap[selectedVoice] ?: 1.15f,
                                resetLabel = strings.voiceSpeedResetLabel,
                                accentColor = Color(selectedVoice.accentHex),
                                onSpeedChange = { speed -> onSelectVoiceSpeed(selectedVoice, speed) },
                                compact = true,
                                showPresets = false,
                                testTagPrefix = "engine_active_voice_speed"
                            )
                        }
                    }
                }
            }

            // UI Language Card
            item {
                EngineSectionCard(title = strings.uiLanguageTitle) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppUiLanguage.entries.forEach { lang ->
                            val selected = uiLanguage == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectUiLanguage(lang) },
                                label = {
                                    Text(if (lang == AppUiLanguage.BURMESE) "မြန်မာ (MM)" else "English (EN)")
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = hmaColors.softAccentBg,
                                    selectedLabelColor = hmaColors.brandAccent
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ui_lang_${lang.code}")
                            )
                        }
                    }
                }
            }

            // Output Language Card
            item {
                EngineSectionCard(title = strings.outputLanguageTitle) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RecapOutputLanguage.entries.forEach { lang ->
                            val selected = config.outputLanguage == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectOutputLanguage(lang) },
                                label = {
                                    Text(if (uiLanguage == AppUiLanguage.BURMESE) lang.labelMm else lang.labelEn)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = hmaColors.softAccentBg,
                                    selectedLabelColor = hmaColors.brandAccent
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            // Recap Tone Card
            item {
                EngineSectionCard(title = strings.toneTitle) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RecapTone.entries.forEach { tone ->
                            val selected = config.tone == tone
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectTone(tone) },
                                label = {
                                    Text(if (uiLanguage == AppUiLanguage.BURMESE) tone.labelMm else tone.labelEn)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = hmaColors.softAccentBg,
                                    selectedLabelColor = hmaColors.brandAccent
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            // Script Length Card
            item {
                EngineSectionCard(title = strings.lengthTitle) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RecapLength.entries.forEach { len ->
                            val selected = config.length == len
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLength(len) },
                                label = {
                                    Text(if (uiLanguage == AppUiLanguage.BURMESE) len.labelMm else len.labelEn)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = hmaColors.softAccentBg,
                                    selectedLabelColor = hmaColors.brandAccent
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            // Custom Director Focus
            item {
                EngineSectionCard(title = strings.directorFocusLabel) {
                    OutlinedTextField(
                        value = config.customFocus,
                        onValueChange = onUpdateFocus,
                        placeholder = { Text(strings.directorFocusPlaceholder) },
                        minLines = 2,
                        maxLines = 4,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = hmaColors.brandAccent,
                            unfocusedBorderColor = hmaColors.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("director_focus_input")
                    )
                }
            }
        }
    }
}

@Composable
private fun AiEngineOptionCard(
    mode: AiEngineMode,
    title: String,
    subtitleTag: String,
    description: String,
    workflowBadge: String,
    activeBadge: String,
    icon: ImageVector,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    val containerBg = if (selected) {
        accentColor.copy(alpha = if (hmaColors.isDark) 0.14f else 0.08f)
    } else {
        hmaColors.cardSurface
    }
    val borderStroke = BorderStroke(
        width = if (selected) 1.8.dp else 1.dp,
        color = if (selected) accentColor else hmaColors.cardBorder
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = containerBg,
        border = borderStroke,
        shadowElevation = if (hmaColors.isDark || !selected) 0.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitleTag,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (selected) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = activeBadge,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = activeBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = Color.White
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(hmaColors.neutralPillBg)
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) accentColor.copy(alpha = 0.12f) else hmaColors.neutralPillBg
            ) {
                Text(
                    text = "${mode.badgeLabel} · $workflowBadge",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EngineSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = hmaColors.cardSurface,
        border = BorderStroke(1.dp, hmaColors.cardBorder),
        shadowElevation = if (hmaColors.isDark) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}
