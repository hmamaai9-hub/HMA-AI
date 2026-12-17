package com.example.ui.components

import android.widget.VideoView
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.media.VideoProcessor
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.EditorExportState
import com.example.data.model.SubtitleCue
import com.example.data.model.VideoIngestionMode
import com.example.data.model.VideoSelection
import com.example.data.remote.AuthUserProfile
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LocalHmaColors
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.delay

enum class HmaTab(val route: String) {
    VIDEO("video"),
    AUDIO("audio"),
    EXPORTED("exported"),
    ENGINE("engine"),
    HELP("help")
}

@Composable
fun HmaTopBar(
    uiLanguage: AppUiLanguage,
    strings: StudioStrings,
    selectedEngine: AiEngineMode,
    isDarkTheme: Boolean,
    authUser: AuthUserProfile? = null,
    onSelectEngine: (AiEngineMode) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val hmaColors = LocalHmaColors.current
    var showEngineMenu by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Custom HMA AI Brand Logo + Wordmark
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .testTag("hma_top_bar_logo")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_hma_ai_logo),
                        contentDescription = "HMA AI",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy((-2).dp)) {
                    Text(
                        text = "HMA AI",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "RECAP STUDIO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = hmaColors.brandAccent
                    )
                }
            }

            // Right: Live AI Engine Badge Switcher + Theme Toggle Circle + Profile Circle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val engineColor = if (selectedEngine == AiEngineMode.HMA_AI) {
                    hmaColors.brandAccent
                } else {
                    ElectricCyan
                }

                Box {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = engineColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, engineColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { showEngineMenu = true }
                            .testTag("top_bar_engine_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(engineColor)
                            )
                            Text(
                                text = selectedEngine.badgeLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = engineColor,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = strings.engineSwitcherTooltip,
                                tint = engineColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showEngineMenu,
                        onDismissRequest = { showEngineMenu = false }
                    ) {
                        AiEngineMode.entries.forEach { mode ->
                            val isSelected = selectedEngine == mode
                            val itemColor = if (mode == AiEngineMode.HMA_AI) hmaColors.brandAccent else ElectricCyan
                            val itemTitle = if (uiLanguage == AppUiLanguage.BURMESE) mode.displayNameMm else mode.displayNameEn
                            val itemTag = if (mode == AiEngineMode.HMA_AI) strings.engineHmaTag else strings.engineGeminiTag

                            DropdownMenuItem(
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = itemTitle,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                            ),
                                            color = if (isSelected) itemColor else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = itemTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (mode == AiEngineMode.HMA_AI) Icons.Filled.AutoAwesome else Icons.Filled.Memory,
                                        contentDescription = null,
                                        tint = itemColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = strings.engineActiveBadge,
                                            tint = itemColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    onSelectEngine(mode)
                                    showEngineMenu = false
                                }
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = hmaColors.cardSurface,
                    border = BorderStroke(1.dp, hmaColors.cardBorder),
                    modifier = Modifier
                        .size(42.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onToggleTheme)
                        .testTag("theme_toggle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("profile_button")
                ) {
                    if (authUser != null) {
                        UserProfileAvatar(
                            user = authUser,
                            sizeDp = 42,
                            modifier = Modifier.clickable(onClick = onOpenProfile)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(hmaColors.successInk)
                                .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = hmaColors.cardSurface,
                            border = BorderStroke(1.dp, hmaColors.cardBorder),
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .clickable(onClick = onOpenProfile)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PersonOutline,
                                    contentDescription = "Profile & language",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HmaFloatingBottomBar(
    currentTab: HmaTab,
    strings: StudioStrings,
    onSelectTab: (HmaTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current

    val items = listOf(
        Triple(HmaTab.VIDEO, strings.tabVideo, Icons.Filled.Movie),
        Triple(HmaTab.AUDIO, strings.tabAudio, Icons.Filled.GraphicEq),
        Triple(HmaTab.EXPORTED, strings.tabExported, Icons.Filled.FileUpload),
        Triple(HmaTab.ENGINE, strings.tabEngine, Icons.Filled.Memory),
        Triple(HmaTab.HELP, strings.tabHelp, Icons.AutoMirrored.Filled.HelpOutline)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(34.dp),
            color = hmaColors.floatingNavBg,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                items.forEach { (tab, label, icon) ->
                    val selected = currentTab == tab
                    val contentColor = if (selected) {
                        hmaColors.floatingNavActiveText
                    } else {
                        hmaColors.floatingNavInactiveText
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                if (selected) hmaColors.floatingNavActivePill else Color.Transparent
                            )
                            .clickable { onSelectTab(tab) }
                            .testTag("nav_${tab.route}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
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
fun HeroBannerCarousel(
    strings: StudioStrings,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { 3 })

    LaunchedEffect(Unit) {
        while (true) {
            delay(4800L)
            val next = (pagerState.currentPage + 1) % 3
            pagerState.animateScrollToPage(next)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(24.dp))
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            BannerSlide(page = page, strings = strings)
        }

        // Animated capsule indicators
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { idx ->
                val active = pagerState.currentPage == idx
                val dotWidth by animateDpAsState(
                    targetValue = if (active) 20.dp else 6.dp,
                    animationSpec = spring(),
                    label = "hero_dot_width"
                )
                Box(
                    modifier = Modifier
                        .width(dotWidth)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) Color.White else Color.White.copy(alpha = 0.45f)
                        )
                )
            }
        }
    }
}

@Composable
private fun BannerSlide(page: Int, strings: StudioStrings) {
    val (title, subtitle) = when (page) {
        0 -> strings.banner1Title to strings.banner1Subtitle
        1 -> strings.banner2Title to strings.banner2Subtitle
        else -> strings.banner3Title to strings.banner3Subtitle
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (page == 0) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero_1796516197135),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xD9161210),
                                Color(0x992D1710)
                            )
                        )
                    )
            )
        } else {
            val gradientColors = if (page == 1) {
                listOf(Color(0xFF1A1513), Color(0xFF421C11))
            } else {
                listOf(Color(0xFF111824), Color(0xFF2B1B18))
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(gradientColors))
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.85f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .testTag("hero_banner_logo_${page}")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_hma_ai_logo),
                    contentDescription = "HMA AI",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun LiveSubtitleVideoPlayerCard(
    video: VideoSelection,
    subtitles: List<SubtitleCue>,
    strings: StudioStrings,
    onChangeVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    var hasStartedPlayback by remember(video.uriString) { mutableStateOf(false) }
    var isPrepared by remember(video.uriString) { mutableStateOf(false) }
    var isPlaying by remember(video.uriString) { mutableStateOf(false) }
    var currentPosMs by remember(video.uriString) { mutableIntStateOf(0) }
    var videoViewRef by remember(video.uriString) { mutableStateOf<VideoView?>(null) }

    DisposableEffect(video.uriString) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            videoViewRef = null
        }
    }

    LaunchedEffect(isPlaying, videoViewRef, isPrepared) {
        while (isPlaying) {
            videoViewRef?.let { view ->
                if (isPrepared && view.isPlaying) {
                    currentPosMs = view.currentPosition
                }
            }
            delay(150L)
        }
    }

    val activeSubtitle = remember(currentPosMs, subtitles) {
        val pos = currentPosMs.toLong()
        subtitles.firstOrNull { pos in it.startMs..it.endMs }?.text
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = hmaColors.cardSurface,
        border = BorderStroke(1.dp, hmaColors.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color(0xFF0A0D14))
                    .clickable {
                        if (!hasStartedPlayback) {
                            hasStartedPlayback = true
                            isPlaying = true
                        } else {
                            if (isPlaying) {
                                videoViewRef?.let { view ->
                                    if (isPrepared) {
                                        currentPosMs = view.currentPosition
                                    }
                                    if (view.isPlaying) {
                                        view.pause()
                                    }
                                }
                            }
                            isPlaying = !isPlaying
                        }
                    }
                    .testTag("video_preview_box"),
                contentAlignment = Alignment.Center
            ) {
                if (hasStartedPlayback) {
                    key(video.uriString) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(video.uriString.toUri())
                                    setOnPreparedListener { mp ->
                                        isPrepared = true
                                        mp.isLooping = false
                                        val targetMs = currentPosMs
                                        if (targetMs > 0) {
                                            seekTo(targetMs)
                                        }
                                        if (isPlaying) {
                                            start()
                                        }
                                    }
                                    setOnCompletionListener {
                                        isPlaying = false
                                        currentPosMs = 0
                                        runCatching { seekTo(0) }
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        isPlaying = false
                                        isPrepared = false
                                        hasStartedPlayback = false
                                        true
                                    }
                                    videoViewRef = this
                                }
                            },
                            update = { view ->
                                videoViewRef = view
                                if (isPrepared) {
                                    if (isPlaying && !view.isPlaying) {
                                        if (currentPosMs > 0 &&
                                            kotlin.math.abs(view.currentPosition - currentPosMs) > 600
                                        ) {
                                            view.seekTo(currentPosMs)
                                        }
                                        view.start()
                                    } else if (!isPlaying && view.isPlaying) {
                                        currentPosMs = view.currentPosition
                                        view.pause()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else if (video.thumbnail != null) {
                    Image(
                        bitmap = video.thumbnail.asImageBitmap(),
                        contentDescription = video.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Movie,
                        contentDescription = null,
                        tint = hmaColors.brandAccent,
                        modifier = Modifier.size(48.dp)
                    )
                }

                // Play/Pause center badge
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = if (isPlaying) 0.35f else 0.72f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Live Subtitle Overlay
                if (!activeSubtitle.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = activeSubtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Top-left ingestion mode badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (video.ingestionMode == VideoIngestionMode.DIRECT_VIDEO) {
                            strings.directVideoBadge
                        } else {
                            strings.keyframeModeBadge
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = hmaColors.telemetryAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Bottom-right duration / elapsed timestamp badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    val totalText = VideoProcessor.formatTimecode(video.durationMs)
                    val timeLabel = if (hasStartedPlayback && currentPosMs > 0) {
                        "${VideoProcessor.formatTimecode(currentPosMs.toLong())} / $totalText"
                    } else {
                        totalText
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (video.filmstripFrames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    video.filmstripFrames.forEach { frame ->
                        Image(
                            bitmap = frame.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(0.5.dp, hmaColors.cardBorder, RoundedCornerShape(6.dp))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${VideoProcessor.formatTimecode(video.durationMs)} · ${
                            VideoProcessor.formatFileSize(video.fileSizeBytes)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onChangeVideo,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("change_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = hmaColors.brandAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.changeVideo,
                        color = hmaColors.brandAccent
                    )
                }
            }
        }
    }
}

@Composable
fun StudioProcessingCard(
    statusMessage: String,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "studio_pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = hmaColors.cardSurface,
        border = BorderStroke(1.5.dp, hmaColors.brandAccent.copy(alpha = alpha * 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = hmaColors.brandAccent,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp)
                )
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = hmaColors.brandAccent.copy(alpha = alpha),
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = "HMA AI",
                    style = MaterialTheme.typography.labelMedium,
                    color = hmaColors.brandAccent
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun MinimizedExportOverlayBar(
    visible: Boolean,
    exportState: EditorExportState,
    strings: StudioStrings,
    onReopenEditor: () -> Unit,
    onCancelExport: () -> Unit,
    onOpenExportedTab: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hmaColors = LocalHmaColors.current

    AnimatedVisibility(
        visible = visible && exportState !is EditorExportState.Idle,
        enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { it / 2 }),
        exit = fadeOut(tween(150)) + slideOutVertically(targetOffsetY = { it / 2 }),
        modifier = modifier
    ) {
        val borderColor = when (exportState) {
            is EditorExportState.Completed -> hmaColors.successInk.copy(alpha = 0.55f)
            is EditorExportState.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            else -> hmaColors.brandAccent.copy(alpha = 0.45f)
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = hmaColors.cardSurface,
            border = BorderStroke(1.2.dp, borderColor),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("floating_export_bar")
        ) {
            when (exportState) {
                is EditorExportState.Exporting -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onReopenEditor)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(hmaColors.softAccentBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FileUpload,
                                    contentDescription = strings.editorExportTitle,
                                    tint = hmaColors.brandAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${strings.exportRenderingTitle} ${exportState.progressPercent}%",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = exportState.detailText.ifBlank {
                                        "${exportState.totalClips} clips · ${exportState.elapsedSec}s"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = hmaColors.softAccentBg,
                                modifier = Modifier
                                    .height(36.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onReopenEditor)
                                    .testTag("floating_export_reopen_button")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.exportFloatingReopenLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = hmaColors.brandAccent,
                                        maxLines = 1
                                    )
                                }
                            }

                            IconButton(
                                onClick = onCancelExport,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("floating_export_cancel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = strings.exportCancelButton,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (exportState.progressPercent / 100f).coerceIn(0.02f, 1f) },
                            color = hmaColors.brandAccent,
                            trackColor = hmaColors.cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }

                is EditorExportState.Completed -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenExportedTab)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(hmaColors.successSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = strings.exportReadyTitle,
                                tint = hmaColors.successInk,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.exportReadyTitle,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = exportState.exportedVideo.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = hmaColors.successInk,
                            modifier = Modifier
                                .height(36.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onOpenExportedTab)
                                .testTag("floating_export_view_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.exportFloatingOpenExportedLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("floating_export_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.closeLabel,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                is EditorExportState.Error -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onReopenEditor)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = strings.exportFloatingErrorLabel,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.exportFloatingErrorLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1
                            )
                            Text(
                                text = exportState.message,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = hmaColors.neutralPillBg,
                            modifier = Modifier
                                .height(36.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onReopenEditor)
                                .testTag("floating_export_retry_reopen_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.exportFloatingReopenLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("floating_export_error_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.closeLabel,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                EditorExportState.Idle -> Unit
            }
        }
    }
}
