package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.media.SocialVideoLinkResolver
import com.example.data.media.VideoLinkPlatform
import com.example.data.media.VideoProcessor
import com.example.data.model.AppUiLanguage
import com.example.data.model.ExternalSubtitleTrack
import com.example.data.model.GeneratedRecap
import com.example.data.model.HelpStepCategory
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapRequestConfig
import com.example.data.model.RecapTone
import com.example.data.model.VideoSelection
import com.example.ui.components.ExternalSubtitleSyncCard
import com.example.ui.components.HeroBannerCarousel
import com.example.ui.components.LiveSubtitleVideoPlayerCard
import com.example.ui.components.StudioProcessingCard
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.LocalHmaColors
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.LinkDownloadState
import com.example.ui.viewmodel.StudioUiState

@Composable
fun VideoHomeScreen(
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    linkInput: String,
    detectedPlatform: VideoLinkPlatform,
    clipboardCandidateUrl: String?,
    linkDownloadState: LinkDownloadState,
    selectedVideo: VideoSelection?,
    activeRecap: GeneratedRecap?,
    isInspectingVideo: Boolean,
    config: RecapRequestConfig,
    studioUiState: StudioUiState,
    externalSubtitleTrack: ExternalSubtitleTrack?,
    isImportingSubtitle: Boolean,
    subtitleImportError: String?,
    onLinkInputChange: (String) -> Unit,
    onPasteFromClipboard: () -> Unit,
    onQuickDownloadClipboard: (String) -> Unit,
    onDismissClipboardCandidate: () -> Unit,
    onDownloadLink: () -> Unit,
    onCancelDownload: () -> Unit,
    onPickVideo: () -> Unit,
    onImportSubtitle: () -> Unit,
    onUpdateSubtitleOffset: (Long) -> Unit,
    onRemoveSubtitle: () -> Unit,
    onSelectOutputLanguage: (RecapOutputLanguage) -> Unit,
    onSelectTone: (RecapTone) -> Unit,
    onGenerateRecap: () -> Unit,
    onOpenStudio: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    val isBusy = studioUiState is StudioUiState.PreparingMedia ||
        studioUiState is StudioUiState.Generating ||
        isInspectingVideo ||
        linkDownloadState.isActive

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
                bottom = 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Cinema Editorial Hero Carousel
            item {
                HeroBannerCarousel(strings = strings)
            }

            // 2. Unified Media Import Dock Card (Paste, Platform Detection, Download, Folder)
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = hmaColors.cardSurface,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = hmaColors.inputPillBg,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 14.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (linkInput.isNotBlank() && detectedPlatform != VideoLinkPlatform.UNKNOWN) {
                                        PlatformBadgePill(
                                            platform = detectedPlatform,
                                            uiLanguage = uiLanguage
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (linkInput.isEmpty()) {
                                            Text(
                                                text = strings.pasteLinkHint,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = linkInput,
                                            onValueChange = onLinkInputChange,
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            cursorBrush = SolidColor(hmaColors.brandAccent),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("link_input_field")
                                        )
                                    }

                                    // Inline Paste / Clear button
                                    if (linkInput.isEmpty()) {
                                        IconButton(
                                            onClick = onPasteFromClipboard,
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("paste_link_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentPaste,
                                                contentDescription = strings.pasteFromClipboardAction,
                                                tint = hmaColors.brandAccent,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { onLinkInputChange("") },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("clear_link_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Clear link",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Circular Download Link Button
                            val downloadActive = linkInput.isNotBlank() && !isBusy
                            Surface(
                                shape = CircleShape,
                                color = if (downloadActive) hmaColors.brandAccent else hmaColors.brandSecondary,
                                modifier = Modifier
                                    .size(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(enabled = !isBusy) {
                                        if (linkInput.isNotBlank()) {
                                            onDownloadLink()
                                        } else {
                                            onPickVideo()
                                        }
                                    }
                                    .testTag("download_link_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = "Download link",
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }

                            // Circular Folder Picker Button
                            Surface(
                                shape = CircleShape,
                                color = hmaColors.softAccentBg,
                                border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .size(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(enabled = !isBusy, onClick = onPickVideo)
                                    .testTag("select_video_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Folder,
                                        contentDescription = strings.pickFromFolder,
                                        tint = hmaColors.brandAccent,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }

                        // Supported Platform Indicators (compact badges)
                        if (linkInput.isBlank() && clipboardCandidateUrl == null && !isBusy) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(
                                    VideoLinkPlatform.TIKTOK,
                                    VideoLinkPlatform.FACEBOOK,
                                    VideoLinkPlatform.INSTAGRAM,
                                    VideoLinkPlatform.DIRECT
                                ).forEach { platform ->
                                    PlatformBadgePill(
                                        platform = platform,
                                        uiLanguage = uiLanguage
                                    )
                                }
                            }
                        }

                        Text(
                            text = strings.linkOwnershipHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 6.dp)
                                .testTag("link_ownership_hint")
                        )

                        // Inline Warning for Unsupported Hosts (e.g. YouTube)
                        AnimatedVisibility(
                            visible = detectedPlatform == VideoLinkPlatform.UNSUPPORTED && linkInput.isNotBlank() && !isBusy
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("unsupported_link_notice")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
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
                                        text = strings.unsupportedLinkBannerHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Smart Clipboard Quick-Download Chip
                        AnimatedVisibility(visible = !clipboardCandidateUrl.isNullOrBlank() && !isBusy) {
                            val candidate = clipboardCandidateUrl.orEmpty()
                            val candidatePlatform = SocialVideoLinkResolver.detectPlatform(candidate)
                            val candidatePlatformLabel = if (uiLanguage == AppUiLanguage.BURMESE) {
                                candidatePlatform.labelMm
                            } else {
                                candidatePlatform.labelEn
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = hmaColors.softAccentBg,
                                border = BorderStroke(1.dp, hmaColors.brandAccent.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onQuickDownloadClipboard(candidate) }
                                    .testTag("clipboard_quick_download_chip")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Link,
                                        contentDescription = null,
                                        tint = hmaColors.brandAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "$candidatePlatformLabel ${strings.clipboardDetectedPrefix} · ${strings.clipboardTapToDownload}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = hmaColors.brandAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = candidate,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = onDismissClipboardCandidate,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Dismiss clipboard link",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Error Banner if any
            if (studioUiState is StudioUiState.Error) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = studioUiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            if (linkInput.isNotBlank()) {
                                TextButton(
                                    onClick = onDownloadLink,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(strings.retryButton, color = hmaColors.brandAccent)
                                }
                            } else if (selectedVideo != null) {
                                TextButton(
                                    onClick = onGenerateRecap,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(strings.retryButton, color = hmaColors.brandAccent)
                                }
                            }
                            IconButton(
                                onClick = onDismissError,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss error",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 4. Busy / Live Link Download Card
            item {
                AnimatedVisibility(visible = linkDownloadState.isActive) {
                    LinkDownloadProgressCard(
                        state = linkDownloadState,
                        uiLanguage = uiLanguage,
                        strings = strings,
                        onCancel = onCancelDownload
                    )
                }
                AnimatedVisibility(visible = isBusy && !linkDownloadState.isActive) {
                    val statusMsg = when (studioUiState) {
                        is StudioUiState.PreparingMedia -> studioUiState.status
                        is StudioUiState.Generating -> studioUiState.status
                        else -> strings.preparingMediaStatus
                    }
                    StudioProcessingCard(statusMessage = statusMsg)
                }
            }

            // 5. Studio Starter Card (Empty State) OR Active Video Player + Quick Controls
            if (selectedVideo == null && !isBusy) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = hmaColors.cardSurface,
                        border = BorderStroke(1.dp, hmaColors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(hmaColors.softAccentBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Movie,
                                    contentDescription = null,
                                    tint = hmaColors.brandAccent,
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = strings.emptyVideoTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = strings.emptyVideoTip,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }

                            // 5-Step Workflow Preview Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                            ) {
                                HelpStepCategory.entries.forEach { step ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = hmaColors.inputPillBg,
                                        border = BorderStroke(1.dp, hmaColors.cardBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = "${step.stepNumber}.",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = hmaColors.brandAccent
                                            )
                                            Text(
                                                text = if (uiLanguage == AppUiLanguage.BURMESE) step.labelMm else step.labelEn,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = onPickVideo,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = hmaColors.brandAccent,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("empty_pick_video_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.pickFromFolder,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            } else if (selectedVideo != null) {
                item {
                    val matchingSubtitles = if (activeRecap?.videoUri == selectedVideo.uriString && activeRecap.subtitles.isNotEmpty()) {
                        activeRecap.subtitles
                    } else {
                        externalSubtitleTrack?.adjustedCues() ?: emptyList()
                    }
                    LiveSubtitleVideoPlayerCard(
                        video = selectedVideo,
                        subtitles = matchingSubtitles,
                        strings = strings,
                        onChangeVideo = onPickVideo
                    )
                }

                // Quick Language & Tone Chips
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RecapOutputLanguage.entries.forEach { lang ->
                                val selected = config.outputLanguage == lang
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectOutputLanguage(lang) },
                                    label = {
                                        Text(
                                            if (uiLanguage == AppUiLanguage.BURMESE) lang.labelMm else lang.labelEn
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = hmaColors.softAccentBg,
                                        selectedLabelColor = hmaColors.brandAccent
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RecapTone.entries.forEach { tone ->
                                val selected = config.tone == tone
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectTone(tone) },
                                    label = {
                                        Text(
                                            if (uiLanguage == AppUiLanguage.BURMESE) tone.labelMm else tone.labelEn
                                        )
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

                // External SRT / VUB Subtitle Import & Offset Card
                item {
                    ExternalSubtitleSyncCard(
                        track = externalSubtitleTrack,
                        isImporting = isImportingSubtitle,
                        errorMessage = subtitleImportError,
                        strings = strings,
                        onImportClick = onImportSubtitle,
                        onUpdateOffsetMs = onUpdateSubtitleOffset,
                        onRemoveTrack = onRemoveSubtitle
                    )
                }

                // Primary Open Studio CTA
                item {
                    val ctaBrush = Brush.horizontalGradient(
                        listOf(hmaColors.brandAccent, WarmAmber)
                    )
                    Button(
                        onClick = onOpenStudio,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(0.dp),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(ctaBrush)
                            .testTag("open_video_studio_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.openStudioButton,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformBadgePill(
    platform: VideoLinkPlatform,
    uiLanguage: AppUiLanguage,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    val (bgColor, fgColor) = when (platform) {
        VideoLinkPlatform.TIKTOK -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        VideoLinkPlatform.FACEBOOK -> hmaColors.softAccentBg to hmaColors.brandDeep
        VideoLinkPlatform.INSTAGRAM -> hmaColors.softAccentBg to hmaColors.brandAccent
        VideoLinkPlatform.DIRECT -> hmaColors.successSoftBg to hmaColors.successInk
        VideoLinkPlatform.UNSUPPORTED -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f) to MaterialTheme.colorScheme.error
        VideoLinkPlatform.UNKNOWN -> hmaColors.neutralPillBg to MaterialTheme.colorScheme.onSurfaceVariant
    }

    val label = if (uiLanguage == AppUiLanguage.BURMESE) platform.labelMm else platform.labelEn
    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            ),
            color = fgColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun LinkDownloadProgressCard(
    state: LinkDownloadState,
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = hmaColors.cardSurface,
        border = BorderStroke(1.5.dp, hmaColors.brandAccent.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PlatformBadgePill(
                        platform = state.platform,
                        uiLanguage = uiLanguage
                    )
                    Text(
                        text = state.statusText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cancel_link_download_button")
                ) {
                    Text(
                        text = strings.cancelDownloadButton,
                        color = hmaColors.brandAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!state.resolvedTitle.isNullOrBlank()) {
                Text(
                    text = state.resolvedTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val fraction = state.progressFraction
            if (fraction != null) {
                LinearProgressIndicator(
                    progress = { fraction },
                    color = hmaColors.brandAccent,
                    trackColor = hmaColors.softAccentBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
            } else {
                LinearProgressIndicator(
                    color = hmaColors.brandAccent,
                    trackColor = hmaColors.softAccentBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            if (state.bytesDownloaded > 0L) {
                val downloadedText = VideoProcessor.formatFileSize(state.bytesDownloaded)
                val sizeInfo = if (state.totalBytes > 0L) {
                    val totalText = VideoProcessor.formatFileSize(state.totalBytes)
                    val pct = ((fraction ?: 0f) * 100f).toInt().coerceIn(0, 100)
                    "$downloadedText / $totalText · $pct%"
                } else {
                    downloadedText
                }
                Text(
                    text = sizeInfo,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

