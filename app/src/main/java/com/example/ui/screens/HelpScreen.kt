package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppUiLanguage
import com.example.data.model.HelpStepCategory
import com.example.ui.components.HmaTab
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors

private data class HelpStepItem(
    val category: HelpStepCategory,
    val title: String,
    val description: String,
    val actionLabel: String,
    val targetTab: HmaTab
)

@Composable
fun HelpScreen(
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    completedSteps: Set<HelpStepCategory>,
    onToggleStep: (HelpStepCategory) -> Unit,
    onMarkStepAndNavigate: (HelpStepCategory, HmaTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    var selectedFilter by remember { mutableStateOf<HelpStepCategory?>(null) }

    val allSteps = remember(uiLanguage, strings) {
        listOf(
            HelpStepItem(
                category = HelpStepCategory.VIDEO,
                title = strings.helpStepVideoTitle,
                description = strings.helpStepVideoDesc,
                actionLabel = strings.helpOpenVideoTab,
                targetTab = HmaTab.VIDEO
            ),
            HelpStepItem(
                category = HelpStepCategory.SCRIPT,
                title = strings.helpStepScriptTitle,
                description = strings.helpStepScriptDesc,
                actionLabel = strings.helpOpenVideoTab,
                targetTab = HmaTab.VIDEO
            ),
            HelpStepItem(
                category = HelpStepCategory.VOICES,
                title = strings.helpStepVoicesTitle,
                description = strings.helpStepVoicesDesc,
                actionLabel = strings.helpOpenAudioTab,
                targetTab = HmaTab.AUDIO
            ),
            HelpStepItem(
                category = HelpStepCategory.EDIT,
                title = strings.helpStepEditTitle,
                description = strings.helpStepEditDesc,
                actionLabel = strings.helpOpenEngineTab,
                targetTab = HmaTab.ENGINE
            ),
            HelpStepItem(
                category = HelpStepCategory.EXPORT,
                title = strings.helpStepExportTitle,
                description = strings.helpStepExportDesc,
                actionLabel = strings.helpOpenExportedTab,
                targetTab = HmaTab.EXPORTED
            )
        )
    }

    val visibleSteps = remember(allSteps, selectedFilter) {
        if (selectedFilter == null) allSteps else allSteps.filter { it.category == selectedFilter }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 116.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Category Filter Pills matching Screenshot 4
            item {
                HelpCategoryFilterRow(
                    uiLanguage = uiLanguage,
                    allLabel = strings.filterAll,
                    selectedFilter = selectedFilter,
                    onSelectFilter = { selectedFilter = it }
                )
            }

            // Dark Espresso-to-Amber 5-Step Progress Hero Card ("ပထမဆုံး ဗီဒီယို 5 ဆင့်")
            item {
                FiveStepProgressCard(
                    uiLanguage = uiLanguage,
                    strings = strings,
                    completedSteps = completedSteps,
                    onTapNode = { category ->
                        onToggleStep(category)
                    }
                )
            }

            // Interactive Checklist Cards jumping to each corresponding Studio tab
            items(visibleSteps, key = { it.category.name }) { step ->
                val isDone = step.category in completedSteps
                InteractiveStepChecklistCard(
                    step = step,
                    uiLanguage = uiLanguage,
                    strings = strings,
                    isDone = isDone,
                    onToggleDone = { onToggleStep(step.category) },
                    onJumpToTab = { onMarkStepAndNavigate(step.category, step.targetTab) }
                )
            }
        }
    }
}

@Composable
private fun HelpCategoryFilterRow(
    uiLanguage: AppUiLanguage,
    allLabel: String,
    selectedFilter: HelpStepCategory?,
    onSelectFilter: (HelpStepCategory?) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val activePillBg = MaterialTheme.colorScheme.onBackground
    val activePillText = MaterialTheme.colorScheme.background

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // "အားလုံး" (All) Pill
        val allSelected = selectedFilter == null
        Surface(
            shape = RoundedCornerShape(50),
            color = if (allSelected) activePillBg else hmaColors.cardSurface,
            border = if (!allSelected) BorderStroke(1.dp, hmaColors.cardBorder) else null,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(50))
                .clickable { onSelectFilter(null) }
                .testTag("help_filter_all")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = allLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (allSelected) activePillText else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Colored Dot Category Pills ("ဗီဒီယို", "ဇာတ်ညွှန်း", "အသံများ", "တည်းဖြတ်", "ထုတ်ပြီး")
        HelpStepCategory.entries.forEach { category ->
            val isSelected = selectedFilter == category
            val label = if (uiLanguage == AppUiLanguage.BURMESE) category.labelMm else category.labelEn
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isSelected) activePillBg else hmaColors.cardSurface,
                border = if (!isSelected) BorderStroke(1.dp, hmaColors.cardBorder) else null,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        onSelectFilter(if (isSelected) null else category)
                    }
                    .testTag("help_filter_${category.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(category.dotColorHex))
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (isSelected) activePillText else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun FiveStepProgressCard(
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    completedSteps: Set<HelpStepCategory>,
    onTapNode: (HelpStepCategory) -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val completedCount = completedSteps.size
    val subtitleText = if (completedCount >= HelpStepCategory.entries.size) {
        strings.helpHeroAllWatched
    } else if (uiLanguage == AppUiLanguage.BURMESE) {
        "$completedCount / 5 ${strings.helpHeroProgressPrefix}"
    } else {
        "$completedCount ${strings.helpHeroProgressPrefix}"
    }

    val heroGradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF17110E),
            Color(0xFF281812),
            Color(0xFF471F10)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(heroGradient)
            .border(1.dp, hmaColors.brandAccent.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
            .padding(horizontal = 20.dp, vertical = 20.dp)
            .testTag("help_five_step_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = strings.helpHeroTitle,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                ),
                color = Color.White
            )
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFBDB2AC)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Connected 5-Step Nodes Row
            val steps = HelpStepCategory.entries
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.forEachIndexed { index, category ->
                        val isDone = category in completedSteps
                        val nodeBg by animateColorAsState(
                            targetValue = if (isDone) hmaColors.brandAccent else Color.White.copy(alpha = 0.14f),
                            label = "nodeBg"
                        )

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onTapNode(category) }
                                .testTag("help_stepper_node_${category.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(nodeBg)
                                    .then(
                                        if (!isDone) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = Color.White.copy(alpha = 0.35f),
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = strings.helpDoneBadge,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text(
                                        text = category.stepNumber.toString(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }

                        if (index < steps.lastIndex) {
                            val nextDone = steps[index + 1] in completedSteps
                            val connectorColor by animateColorAsState(
                                targetValue = if (isDone && nextDone) {
                                    hmaColors.brandAccent
                                } else if (isDone) {
                                    hmaColors.brandAccent.copy(alpha = 0.65f)
                                } else {
                                    Color.White.copy(alpha = 0.22f)
                                },
                                label = "connector"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.5.dp)
                                    .background(connectorColor)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    steps.forEach { category ->
                        val label = if (uiLanguage == AppUiLanguage.BURMESE) category.labelMm else category.labelEn
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (category in completedSteps) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (category in completedSteps) Color.White else Color(0xFFC8BDB7),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(56.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveStepChecklistCard(
    step: HelpStepItem,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    isDone: Boolean,
    onToggleDone: () -> Unit,
    onJumpToTab: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    val categoryLabel = if (uiLanguage == AppUiLanguage.BURMESE) step.category.labelMm else step.category.labelEn
    val dotColor = Color(step.category.dotColorHex)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = hmaColors.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDone) hmaColors.brandAccent.copy(alpha = 0.45f) else hmaColors.cardBorder
        ),
        shadowElevation = if (hmaColors.isDark) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onJumpToTab)
            .testTag("help_step_card_${step.category.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = dotColor.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = categoryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = dotColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (isDone) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = hmaColors.softAccentBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = hmaColors.brandAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = strings.helpDoneBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = hmaColors.brandAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = step.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleDone,
                    border = BorderStroke(
                        1.dp,
                        if (isDone) hmaColors.brandAccent else hmaColors.cardBorder
                    ),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("help_toggle_done_${step.category.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = strings.helpMarkDone,
                        tint = if (isDone) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isDone) strings.helpDoneBadge else strings.helpMarkDone,
                        color = if (isDone) hmaColors.brandAccent else MaterialTheme.colorScheme.onSurface
                    )
                }

                Button(
                    onClick = onJumpToTab,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = hmaColors.brandAccent,
                        contentColor = if (hmaColors.isDark) Color(0xFF0A0D14) else Color.White
                    ),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("help_jump_tab_${step.category.name.lowercase()}")
                ) {
                    Text(
                        text = step.actionLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
