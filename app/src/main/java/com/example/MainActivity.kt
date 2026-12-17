package com.example

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.animation.doOnEnd
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.ai.configureAppCheck
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.EditorExportState
import com.example.data.model.GeneratedAudioClip
import com.example.data.model.GeneratedRecap
import com.example.data.model.VideoStudioTab
import com.example.ui.components.FairUseBottomSheet
import com.example.ui.components.HmaFloatingBottomBar
import com.example.ui.components.HmaProfileDialog
import com.example.ui.components.HmaTab
import com.example.ui.components.HmaTopBar
import com.example.ui.components.MinimizedExportOverlayBar
import com.example.ui.components.TimelineEditorScreen
import com.example.ui.components.VideoStudioBottomSheet
import com.example.ui.i18n.studioStrings
import com.example.ui.screens.AudioStudioScreen
import com.example.ui.screens.EngineSettingsScreen
import com.example.ui.screens.ExportedScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.VideoHomeScreen
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.HmaAiTheme
import com.example.ui.theme.LightBackground
import com.example.ui.theme.LocalHmaColors
import com.example.ui.viewmodel.HmaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val hmaViewModel: HmaViewModel by viewModels()
    private val incomingSharedLink = MutableStateFlow<Pair<Long, String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check strictly before UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        captureSharedIntent(intent)

        splashScreen.setKeepOnScreenCondition { !hmaViewModel.isStartupReady.value }
        splashScreen.setOnExitAnimationListener { splashProvider ->
            val splashView = splashProvider.view
            val alpha = ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f)
            val scaleX = ObjectAnimator.ofFloat(splashView, View.SCALE_X, 1f, 1.04f)
            val scaleY = ObjectAnimator.ofFloat(splashView, View.SCALE_Y, 1f, 1.04f)
            AnimatorSet().apply {
                playTogether(alpha, scaleX, scaleY)
                duration = 280L
                interpolator = DecelerateInterpolator()
                doOnEnd { splashProvider.remove() }
                start()
            }
        }

        enableEdgeToEdge()

        setContent {
            val isDarkTheme by hmaViewModel.isDarkTheme.collectAsStateWithLifecycle()

            SideEffect {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(DarkBackground.toArgb())
                } else {
                    SystemBarStyle.light(LightBackground.toArgb(), LightBackground.toArgb())
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            HmaAiTheme(darkTheme = isDarkTheme) {
                HmaStudioApp(
                    viewModel = hmaViewModel,
                    isDarkTheme = isDarkTheme,
                    incomingSharedLink = incomingSharedLink.asStateFlow(),
                    onConsumeSharedLink = { incomingSharedLink.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureSharedIntent(intent)
    }

    private fun captureSharedIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
            if (!sharedText.isNullOrBlank()) {
                incomingSharedLink.value = System.currentTimeMillis() to sharedText
            }
        }
    }
}

@Composable
fun HmaStudioApp(
    viewModel: HmaViewModel,
    isDarkTheme: Boolean,
    incomingSharedLink: StateFlow<Pair<Long, String>?>,
    onConsumeSharedLink: () -> Unit
) {
    var currentTab by remember { mutableStateOf(HmaTab.VIDEO) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var pendingExportRecap by remember { mutableStateOf<GeneratedRecap?>(null) }
    var pendingExportAudio by remember { mutableStateOf<GeneratedAudioClip?>(null) }
    var pendingCombinedVoiceExport by remember { mutableStateOf(false) }

    val uiLanguage by viewModel.uiLanguage.collectAsStateWithLifecycle()
    val selectedAiEngine by viewModel.selectedAiEngine.collectAsStateWithLifecycle()
    val strings = studioStrings(uiLanguage)
    val linkInput by viewModel.linkInput.collectAsStateWithLifecycle()
    val detectedLinkPlatform by viewModel.detectedLinkPlatform.collectAsStateWithLifecycle()
    val clipboardCandidateUrl by viewModel.clipboardCandidateUrl.collectAsStateWithLifecycle()
    val linkDownloadState by viewModel.linkDownloadState.collectAsStateWithLifecycle()
    val selectedVideo by viewModel.selectedVideo.collectAsStateWithLifecycle()
    val isInspectingVideo by viewModel.isInspectingVideo.collectAsStateWithLifecycle()
    val requestConfig by viewModel.requestConfig.collectAsStateWithLifecycle()
    val studioUiState by viewModel.studioUiState.collectAsStateWithLifecycle()
    val activeRecap by viewModel.activeRecap.collectAsStateWithLifecycle()
    val audioTextInput by viewModel.audioTextInput.collectAsStateWithLifecycle()
    val selectedPersona by viewModel.selectedVoicePersona.collectAsStateWithLifecycle()
    val voiceSpeedMap by viewModel.voiceSpeedMap.collectAsStateWithLifecycle()
    val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
    val isGeneratingAudio by viewModel.isGeneratingAudio.collectAsStateWithLifecycle()
    val audioError by viewModel.audioError.collectAsStateWithLifecycle()
    val audioClips by viewModel.audioClips.collectAsStateWithLifecycle()
    val exportedVideos by viewModel.exportedVideos.collectAsStateWithLifecycle()
    val filteredExportedVideos by viewModel.filteredExportedVideos.collectAsStateWithLifecycle()
    val exportFlagFilter by viewModel.exportFlagFilter.collectAsStateWithLifecycle()
    val totalExportedBytes by viewModel.totalExportedBytes.collectAsStateWithLifecycle()
    val fairUseTargetVideo by viewModel.fairUseTargetVideo.collectAsStateWithLifecycle()
    val isGeneratingFairUse by viewModel.isGeneratingFairUse.collectAsStateWithLifecycle()
    val fairUseError by viewModel.fairUseError.collectAsStateWithLifecycle()
    val savedRecaps by viewModel.savedRecaps.collectAsStateWithLifecycle()
    val completedHelpSteps by viewModel.completedHelpSteps.collectAsStateWithLifecycle()
    val showVideoStudioSheet by viewModel.showVideoStudioSheet.collectAsStateWithLifecycle()
    val videoStudioTab by viewModel.videoStudioTab.collectAsStateWithLifecycle()
    val isManualMode by viewModel.isManualMode.collectAsStateWithLifecycle()
    val prepProgress by viewModel.prepProgress.collectAsStateWithLifecycle()
    val batchVoiceState by viewModel.batchVoiceState.collectAsStateWithLifecycle()
    val isExportingWav by viewModel.isExportingWav.collectAsStateWithLifecycle()
    val showEditorRoom by viewModel.showEditorRoom.collectAsStateWithLifecycle()
    val timelineClips by viewModel.timelineClips.collectAsStateWithLifecycle()
    val showCaptionsInEditor by viewModel.showCaptionsInEditor.collectAsStateWithLifecycle()
    val muteOriginalVideoAudio by viewModel.muteOriginalVideoAudio.collectAsStateWithLifecycle()
    val editorAspectMode by viewModel.editorAspectMode.collectAsStateWithLifecycle()
    val editorSettings by viewModel.editorSettings.collectAsStateWithLifecycle()
    val unusedGapTrimmedCount by viewModel.unusedGapTrimmedCount.collectAsStateWithLifecycle()
    val preTrimTimelineMs by viewModel.preTrimTimelineMs.collectAsStateWithLifecycle()
    val editorExportState by viewModel.editorExportState.collectAsStateWithLifecycle()
    val isExportModalMinimized by viewModel.isExportModalMinimized.collectAsStateWithLifecycle()
    val externalSubtitleTrack by viewModel.externalSubtitleTrack.collectAsStateWithLifecycle()
    val subtitleImportError by viewModel.subtitleImportError.collectAsStateWithLifecycle()
    val isImportingSubtitle by viewModel.isImportingSubtitle.collectAsStateWithLifecycle()
    val speakerRoster by viewModel.detectedSpeakerRoster.collectAsStateWithLifecycle()
    val googleAuthState by viewModel.googleAuthState.collectAsStateWithLifecycle()
    val isRefining by viewModel.isRefining.collectAsStateWithLifecycle()
    val refineError by viewModel.refineError.collectAsStateWithLifecycle()
    val pendingProjectSwitch by viewModel.pendingProjectSwitch.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val sharedLinkEvent by incomingSharedLink.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.trySilentAutoSignIn(context)
    }

    val switchAiEngine: (AiEngineMode) -> Unit = { mode ->
        if (selectedAiEngine != mode) {
            viewModel.setAiEngine(mode)
            val engineName = if (uiLanguage == AppUiLanguage.BURMESE) {
                mode.displayNameMm
            } else {
                mode.displayNameEn
            }
            scope.launch {
                snackbarHostState.showSnackbar(
                    String.format(Locale.getDefault(), strings.engineSwitchedToastFormat, engineName)
                )
            }
        }
    }

    val readClipboardText: () -> String? = remember(context) {
        {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val hasText = cm?.hasPrimaryClip() == true &&
                cm.primaryClipDescription?.let { desc ->
                    desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
                        desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
                } == true
            if (hasText) {
                cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
            } else {
                null
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.voiceStatusEvents.collect { notice ->
            if (!showVideoStudioSheet && !showEditorRoom) {
                snackbarHostState.showSnackbar(notice)
            }
        }
    }

    LaunchedEffect(sharedLinkEvent) {
        val event = sharedLinkEvent ?: return@LaunchedEffect
        currentTab = HmaTab.VIDEO
        viewModel.handleSharedText(event.second) { toastMsg ->
            scope.launch { snackbarHostState.showSnackbar(toastMsg) }
        }
        onConsumeSharedLink()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshClipboardCandidate(readClipboardText())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (currentTab != HmaTab.VIDEO) {
        BackHandler {
            currentTab = HmaTab.VIDEO
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onVideoSelected(uri)
        }
    }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomLogoFromUri(uri)
        }
    }

    val srtExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val target = pendingExportRecap
        pendingExportRecap = null
        if (uri != null && target != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(target.toSrtString().toByteArray(Charsets.UTF_8))
                        }
                    }
                }.onSuccess {
                    if (showEditorRoom || showVideoStudioSheet) {
                        viewModel.notifyVoiceStatus(strings.exportedSrtToast)
                    } else {
                        snackbarHostState.showSnackbar(strings.exportedSrtToast)
                    }
                }.onFailure { err ->
                    val errMsg = err.localizedMessage ?: "Export failed"
                    if (showEditorRoom || showVideoStudioSheet) {
                        viewModel.notifyVoiceStatus(errMsg)
                    } else {
                        snackbarHostState.showSnackbar(errMsg)
                    }
                }
            }
        }
    }

    val wavExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        val target = pendingExportAudio
        val isCombined = pendingCombinedVoiceExport
        pendingExportAudio = null
        pendingCombinedVoiceExport = false
        if (uri != null) {
            when {
                isCombined -> {
                    viewModel.exportCombinedVoiceLinesWavToUri(uri) { _, msg ->
                        if (showVideoStudioSheet) {
                            viewModel.notifyVoiceStatus(msg)
                        } else {
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    }
                }
                target != null -> {
                    viewModel.exportSingleAudioClipWavToUri(target, uri) { _, msg ->
                        if (showVideoStudioSheet || showEditorRoom) {
                            viewModel.notifyVoiceStatus(msg)
                        } else {
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    }
                }
            }
        }
    }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importExternalSubtitle(uri) { toastMsg ->
                if (!toastMsg.isNullOrBlank()) {
                    if (showVideoStudioSheet || showEditorRoom) {
                        viewModel.notifyVoiceStatus(toastMsg)
                    } else {
                        scope.launch { snackbarHostState.showSnackbar(toastMsg) }
                    }
                }
            }
        }
    }

    val openPicker: () -> Unit = {
        viewModel.requestPickGalleryVideo {
            videoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
        }
    }

    val openSubtitlePicker: () -> Unit = {
        subtitlePickerLauncher.launch(arrayOf("*/*"))
    }

    val startExportSrt: (GeneratedRecap) -> Unit = { recap ->
        viewModel.markHelpStepDone(com.example.data.model.HelpStepCategory.EXPORT)
        pendingExportRecap = recap
        val safeTitle = recap.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "hma_recap" }
        srtExportLauncher.launch("${safeTitle}.srt")
    }

    val startExportWav: (GeneratedAudioClip) -> Unit = { clip ->
        viewModel.markHelpStepDone(com.example.data.model.HelpStepCategory.EXPORT)
        pendingCombinedVoiceExport = false
        pendingExportAudio = clip
        wavExportLauncher.launch("hma_voice_${clip.id}.wav")
    }

    val startExportCombinedVoicesWav: () -> Unit = {
        viewModel.markHelpStepDone(com.example.data.model.HelpStepCategory.EXPORT)
        pendingExportAudio = null
        pendingCombinedVoiceExport = true
        val safeTitle = (activeRecap?.title ?: selectedVideo?.displayName ?: "hma_narration")
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .ifBlank { "hma_narration" }
        wavExportLauncher.launch("${safeTitle}_voiceover.wav")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                HmaTopBar(
                    uiLanguage = uiLanguage,
                    strings = strings,
                    selectedEngine = selectedAiEngine,
                    isDarkTheme = isDarkTheme,
                    authUser = googleAuthState.user,
                    onSelectEngine = switchAiEngine,
                    onToggleTheme = viewModel::toggleTheme,
                    onOpenProfile = { showProfileDialog = true }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            listOf(
                                Triple(HmaTab.VIDEO, strings.tabVideo, Icons.Filled.Movie),
                                Triple(HmaTab.AUDIO, strings.tabAudio, Icons.Filled.GraphicEq),
                                Triple(HmaTab.EXPORTED, strings.tabExported, Icons.Filled.FileUpload),
                                Triple(HmaTab.ENGINE, strings.tabEngine, Icons.Filled.Memory),
                                Triple(HmaTab.HELP, strings.tabHelp, Icons.AutoMirrored.Filled.HelpOutline)
                            ).forEach { (tab, label, icon) ->
                                NavigationRailItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            HmaTab.VIDEO -> VideoHomeScreen(
                                uiLanguage = uiLanguage,
                                strings = strings,
                                linkInput = linkInput,
                                detectedPlatform = detectedLinkPlatform,
                                clipboardCandidateUrl = clipboardCandidateUrl,
                                linkDownloadState = linkDownloadState,
                                selectedVideo = selectedVideo,
                                activeRecap = activeRecap,
                                isInspectingVideo = isInspectingVideo,
                                config = requestConfig,
                                studioUiState = studioUiState,
                                externalSubtitleTrack = externalSubtitleTrack,
                                isImportingSubtitle = isImportingSubtitle,
                                subtitleImportError = subtitleImportError,
                                onLinkInputChange = viewModel::updateLinkInput,
                                onPasteFromClipboard = {
                                    val pasted = readClipboardText()?.trim()
                                    if (!pasted.isNullOrBlank()) {
                                        viewModel.updateLinkInput(pasted)
                                        viewModel.refreshClipboardCandidate(null)
                                    }
                                },
                                onQuickDownloadClipboard = { candidate ->
                                    viewModel.updateLinkInput(candidate)
                                    viewModel.importVideoFromLink(candidate) { toastMsg ->
                                        scope.launch { snackbarHostState.showSnackbar(toastMsg) }
                                    }
                                },
                                onDismissClipboardCandidate = viewModel::dismissClipboardCandidate,
                                onDownloadLink = {
                                    viewModel.importVideoFromLink { toastMsg ->
                                        scope.launch { snackbarHostState.showSnackbar(toastMsg) }
                                    }
                                },
                                onCancelDownload = viewModel::cancelLinkDownload,
                                onPickVideo = openPicker,
                                onImportSubtitle = openSubtitlePicker,
                                onUpdateSubtitleOffset = viewModel::updateSubtitleOffsetMs,
                                onRemoveSubtitle = viewModel::clearExternalSubtitle,
                                onSelectOutputLanguage = viewModel::updateOutputLanguage,
                                onSelectTone = viewModel::updateTone,
                                onGenerateRecap = {
                                    viewModel.generateRecap {
                                        viewModel.openVideoStudioSheet(VideoStudioTab.VOICES)
                                    }
                                },
                                onOpenStudio = { viewModel.openVideoStudioSheet() },
                                onDismissError = viewModel::clearStudioError
                            )

                            HmaTab.AUDIO -> AudioStudioScreen(
                                uiLanguage = uiLanguage,
                                strings = strings,
                                audioTextInput = audioTextInput,
                                selectedPersona = selectedPersona,
                                playbackSpeed = playbackSpeed,
                                voiceSpeedMap = voiceSpeedMap,
                                isGeneratingAudio = isGeneratingAudio,
                                isExportingWav = isExportingWav,
                                audioError = audioError,
                                audioClips = audioClips,
                                activeRecap = activeRecap,
                                batchVoiceState = batchVoiceState,
                                useNavigationRail = useNavigationRail,
                                onAudioTextChange = viewModel::updateAudioTextInput,
                                onSelectPersona = viewModel::selectVoicePersona,
                                onSelectSpeed = viewModel::selectPlaybackSpeed,
                                onSelectSpeedForPersona = viewModel::selectPlaybackSpeedForVoice,
                                onGenerateAudio = viewModel::generateVoiceoverAudio,
                                onLoadRecapText = viewModel::loadActiveRecapIntoAudioInput,
                                onDeleteClip = viewModel::deleteAudioClip,
                                onExportWav = startExportWav,
                                onExportSrt = { fallbackRecap ->
                                    startExportSrt(viewModel.buildExportableSrtRecap() ?: fallbackRecap)
                                },
                                onRequestSample = { persona, previewText ->
                                    viewModel.getOrCreateVoiceSample(persona, previewText)
                                },
                                onClearPreviewState = viewModel::clearPreviewPersonaState,
                                onClearError = viewModel::clearAudioError,
                                onShowSnackbar = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )

                            HmaTab.EXPORTED -> ExportedScreen(
                                allExportedCount = exportedVideos.size,
                                exportedVideos = filteredExportedVideos,
                                totalExportedBytes = totalExportedBytes,
                                selectedFlagFilter = exportFlagFilter,
                                allRecapsCount = savedRecaps.size,
                                recaps = savedRecaps,
                                uiLanguage = uiLanguage,
                                strings = strings,
                                onSelectFlagFilter = viewModel::setExportFlagFilter,
                                onOpenFairUse = viewModel::openFairUseSheet,
                                onSaveToGallery = { video ->
                                    viewModel.saveExportedVideoToGallery(video) { ok, err ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (ok) strings.savedToGalleryToast else (err ?: "Save failed")
                                            )
                                        }
                                    }
                                },
                                onShareVideo = { video ->
                                    viewModel.shareExportedVideo(video) { err ->
                                        scope.launch { snackbarHostState.showSnackbar(err) }
                                    }
                                },
                                onDeleteVideo = viewModel::deleteExportedVideo,
                                onOpenRecap = { recap ->
                                    viewModel.openSavedRecap(
                                        recap = recap,
                                        onOpenedInStudio = { currentTab = HmaTab.VIDEO },
                                        onFallbackToAudio = { currentTab = HmaTab.AUDIO }
                                    )
                                },
                                onExportSrt = startExportSrt,
                                onDeleteRecap = viewModel::deleteSavedRecap,
                                onShowSnackbar = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )

                            HmaTab.ENGINE -> EngineSettingsScreen(
                                uiLanguage = uiLanguage,
                                strings = strings,
                                config = requestConfig,
                                selectedVoice = selectedPersona,
                                voiceSpeedMap = voiceSpeedMap,
                                onSelectAiEngine = switchAiEngine,
                                onSelectVoicePersona = viewModel::selectVoicePersona,
                                onSelectVoiceSpeed = viewModel::selectPlaybackSpeedForVoice,
                                onSelectUiLanguage = viewModel::setUiLanguage,
                                onSelectOutputLanguage = viewModel::updateOutputLanguage,
                                onSelectTone = viewModel::updateTone,
                                onSelectLength = viewModel::updateLength,
                                onUpdateFocus = viewModel::updateCustomFocus
                            )

                            HmaTab.HELP -> HelpScreen(
                                uiLanguage = uiLanguage,
                                strings = strings,
                                completedSteps = completedHelpSteps,
                                onToggleStep = viewModel::toggleHelpStep,
                                onMarkStepAndNavigate = { step, targetTab ->
                                    viewModel.markHelpStepDone(step)
                                    currentTab = targetTab
                                }
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MinimizedExportOverlayBar(
                        visible = !showEditorRoom && editorExportState !is EditorExportState.Idle,
                        exportState = editorExportState,
                        strings = strings,
                        onReopenEditor = viewModel::restoreExportInEditorRoom,
                        onCancelExport = viewModel::cancelMergedMp4Export,
                        onOpenExportedTab = {
                            viewModel.completeExportAndOpenExportedTab {
                                currentTab = HmaTab.EXPORTED
                            }
                        },
                        onDismiss = viewModel::clearExportState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .padding(horizontal = 14.dp)
                            .let { mod ->
                                if (useNavigationRail) {
                                    mod.windowInsetsPadding(WindowInsets.navigationBars)
                                        .padding(bottom = 12.dp)
                                } else {
                                    mod
                                }
                            }
                    )

                    if (!useNavigationRail) {
                        HmaFloatingBottomBar(
                            currentTab = currentTab,
                            strings = strings,
                            onSelectTab = { currentTab = it }
                        )
                    }
                }
            }
        }
    }

    val activeVideo = selectedVideo
    if (showVideoStudioSheet && activeVideo != null) {
        val voiceLines = remember(activeRecap) {
            viewModel.getVoiceLinesForRecap(activeRecap)
        }
        VideoStudioBottomSheet(
            video = activeVideo,
            activeTab = videoStudioTab,
            uiLanguage = uiLanguage,
            strings = strings,
            config = requestConfig,
            studioUiState = studioUiState,
            prepProgress = prepProgress,
            externalSubtitleTrack = externalSubtitleTrack,
            isImportingSubtitle = isImportingSubtitle,
            subtitleImportError = subtitleImportError,
            speakerRoster = speakerRoster,
            isManualMode = isManualMode,
            activeRecap = activeRecap,
            isRefining = isRefining,
            refineError = refineError,
            voiceLines = voiceLines,
            selectedPersona = selectedPersona,
            playbackSpeed = playbackSpeed,
            voiceSpeedMap = voiceSpeedMap,
            batchVoiceState = batchVoiceState,
            timelineClips = timelineClips,
            isExportingWav = isExportingWav,
            audioError = audioError,
            onDismiss = viewModel::closeVideoStudioSheet,
            onOpenHelp = {
                viewModel.closeVideoStudioSheet()
                currentTab = HmaTab.HELP
            },
            onSelectTab = viewModel::selectVideoStudioTab,
            onSelectAiEngine = switchAiEngine,
            onSelectUiLanguage = viewModel::setUiLanguage,
            onImportSubtitle = openSubtitlePicker,
            onUpdateSubtitleOffset = viewModel::updateSubtitleOffsetMs,
            onRemoveSubtitle = viewModel::clearExternalSubtitle,
            onSelectOutputLanguage = viewModel::updateOutputLanguage,
            onSelectTone = viewModel::updateTone,
            onSelectLength = viewModel::updateLength,
            onUpdateCustomFocus = viewModel::updateCustomFocus,
            onToggleManualMode = viewModel::setManualMode,
            onAutoGenerate = { viewModel.generateRecap() },
            onCancelGeneration = viewModel::cancelActiveGeneration,
            onBuildManualPrompt = viewModel::buildManualPromptForCurrentVideo,
            onImportManualAnswer = { rawAnswer, onResult ->
                viewModel.importManualAiAnswer(
                    rawText = rawAnswer,
                    onImported = { count ->
                        val msg = String.format(
                            java.util.Locale.getDefault(),
                            strings.manualAnswerAppliedToastFormat,
                            count
                        )
                        onResult(true, msg)
                    },
                    onEmptyOrError = { errMsg ->
                        onResult(false, errMsg)
                    }
                )
            },
            onOpenExternalAi = { provider, onError ->
                openExternalAiApp(context, provider, onError)
            },
            onSaveManualScript = viewModel::saveManualScriptEdits,
            onRefineRecap = viewModel::refineActiveRecap,
            onClearRefineError = viewModel::clearRefineError,
            onSelectPersona = viewModel::selectVoicePersona,
            onSelectSpeed = viewModel::selectPlaybackSpeed,
            onGenerateAllLines = viewModel::generateAllVoiceLines,
            onGenerateSingleLine = viewModel::generateSingleVoiceLine,
            onStopBatch = viewModel::stopBatchVoiceGeneration,
            onResetAllLines = viewModel::resetAllVoiceLines,
            onExportCombinedWav = startExportCombinedVoicesWav,
            onUpdateVoiceLines = viewModel::updateScriptLinesFromVoicesEditor,
            onRequestSample = { persona, previewText ->
                viewModel.getOrCreateVoiceSample(persona, previewText)
            },
            onClearPreviewState = viewModel::clearPreviewPersonaState,
            onOpenEditorRoom = viewModel::openEditorRoom,
            onAutoGenerateSubtitles = {
                viewModel.autoGenerateSyncedSubtitles { msg ->
                    viewModel.notifyVoiceStatus(msg)
                }
            },
            onExportSrt = { fallbackRecap ->
                startExportSrt(viewModel.buildExportableSrtRecap() ?: fallbackRecap)
            },
            voiceStatusEvents = viewModel.voiceStatusEvents,
            onShowToast = { msg ->
                viewModel.notifyVoiceStatus(msg)
            }
        )
    }

    if (showEditorRoom && activeVideo != null) {
        TimelineEditorScreen(
            video = activeVideo,
            clips = timelineClips,
            uiLanguage = uiLanguage,
            strings = strings,
            showCaptions = showCaptionsInEditor,
            muteOriginalAudio = muteOriginalVideoAudio,
            aspectMode = editorAspectMode,
            exportSettings = editorSettings,
            exportState = editorExportState,
            isExportMinimized = isExportModalMinimized,
            defaultTitleFallback = activeRecap?.title?.ifBlank { activeVideo.displayName } ?: activeVideo.displayName,
            unusedGapCount = unusedGapTrimmedCount,
            preTrimTotalMs = preTrimTimelineMs.takeIf { it > 0L }
                ?: timelineClips.sumOf { it.timelineDurationMs }.coerceAtLeast(1_000L),
            onToggleCaptions = viewModel::toggleEditorCaptions,
            onToggleMuteOriginal = viewModel::toggleEditorMuteOriginal,
            onSelectAspectMode = viewModel::setEditorAspectMode,
            onUpdateSettings = viewModel::updateEditorExportSettings,
            onToggleRemoveUnused = viewModel::toggleRemoveUnusedGaps,
            onPickCustomLogo = {
                logoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onUpdateClip = { clipId, newText, voiceSpd, videoSpd, muted, srcStart, srcEnd ->
                viewModel.updateTimelineClip(
                    clipId = clipId,
                    newText = newText,
                    newVoiceSpeed = voiceSpd,
                    newVideoSpeed = videoSpd,
                    isMuted = muted,
                    newSourceStartMs = srcStart,
                    newSourceEndMs = srcEnd
                )
            },
            onAutoSyncAll = {
                viewModel.autoSyncTimelineAndSubtitles { msg ->
                    viewModel.notifyVoiceStatus(msg)
                }
            },
            onExportSrt = {
                viewModel.buildExportableSrtRecap()?.let(startExportSrt)
            },
            onSplitClip = viewModel::splitTimelineClip,
            onRemoveClip = viewModel::removeTimelineClip,
            onExportMp4 = viewModel::startMergedMp4Export,
            onMinimizeExport = {
                viewModel.minimizeExportModal()
                viewModel.notifyVoiceStatus(strings.exportBackgroundHint)
            },
            onCancelExport = viewModel::cancelMergedMp4Export,
            onShareExported = { exported ->
                viewModel.shareExportedVideo(exported) { err ->
                    viewModel.notifyVoiceStatus(err)
                }
            },
            onDoneExport = {
                viewModel.completeExportAndOpenExportedTab {
                    currentTab = HmaTab.EXPORTED
                }
            },
            onClearExportError = viewModel::clearExportState,
            editorStatusEvents = viewModel.voiceStatusEvents,
            onShowToast = { msg ->
                viewModel.notifyVoiceStatus(msg)
            },
            onBack = viewModel::closeEditorRoom
        )
    }

    val activeFairUseVideo = fairUseTargetVideo
    if (activeFairUseVideo != null) {
        FairUseBottomSheet(
            video = activeFairUseVideo,
            isGenerating = isGeneratingFairUse,
            error = fairUseError,
            strings = strings,
            activeEngine = selectedAiEngine,
            onRegenerate = viewModel::regenerateFairUse,
            onShowToast = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onDismiss = viewModel::dismissFairUseSheet
        )
    }

    if (showProfileDialog) {
        HmaProfileDialog(
            uiLanguage = uiLanguage,
            strings = strings,
            authState = googleAuthState,
            onSelectUiLanguage = viewModel::setUiLanguage,
            onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
            onSignOut = { viewModel.signOutGoogle(context) },
            onDeleteCloudData = {
                viewModel.deleteCloudAccountData(context) { notice ->
                    showProfileDialog = false
                    scope.launch { snackbarHostState.showSnackbar(notice) }
                }
            },
            onSyncNow = viewModel::syncCloudNow,
            onDismissError = viewModel::clearAuthError,
            onDismiss = {
                viewModel.clearAuthError()
                showProfileDialog = false
            }
        )
    }

    if (pendingProjectSwitch != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingProjectSwitch,
            title = { Text(strings.exportSwitchGuardTitle) },
            text = { Text(strings.exportSwitchGuardBody) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.confirmCancelExportAndProceed(
                            launchGalleryPicker = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            onLinkToast = { toastMsg ->
                                scope.launch { snackbarHostState.showSnackbar(toastMsg) }
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("export_switch_guard_confirm")
                ) {
                    Text(strings.exportSwitchGuardConfirm)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissPendingProjectSwitch,
                    modifier = Modifier.testTag("export_switch_guard_keep")
                ) {
                    Text(strings.exportSwitchGuardKeep)
                }
            }
        )
    }
}

private fun openExternalAiApp(
    context: Context,
    provider: String,
    onError: (String) -> Unit
) {
    val (packageName, fallbackUrl) = when (provider.lowercase()) {
        "gemini" -> "com.google.android.apps.bard" to "https://gemini.google.com"
        else -> "com.openai.chat" to "https://chatgpt.com"
    }
    try {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            return
        }
    } catch (_: Exception) {
        // Fall through to HTTPS browser launch
    }
    runCatching {
        val webIntent = Intent(Intent.ACTION_VIEW, fallbackUrl.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(webIntent)
    }.onFailure { err ->
        onError(err.localizedMessage ?: "Unable to open $fallbackUrl")
    }
}
