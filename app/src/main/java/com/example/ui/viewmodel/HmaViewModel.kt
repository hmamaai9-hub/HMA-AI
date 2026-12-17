package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiRecapService
import com.example.ai.GeminiTtsService
import com.example.ai.TtsFallbackReason
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.AccountDeletionOutcome
import com.example.data.remote.AuthUserProfile
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.FirebaseAuthManager
import com.example.data.remote.GoogleAuthUiState
import com.example.data.remote.GoogleSignInOutcome
import com.example.data.media.AudioWavStitcher
import com.example.data.media.ExternalSubtitleParser
import com.example.data.media.LinkFailureReason
import com.example.data.media.Media3VideoExporter
import com.example.data.media.MediaExportHelper
import com.example.data.media.SocialVideoLinkResolver
import com.example.data.media.SubtitleTimelineSyncer
import com.example.data.media.VideoLinkPlatform
import com.example.data.media.VideoLinkResolutionException
import com.example.data.media.VideoProcessor
import com.example.data.media.WavClipSegment
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.ui.i18n.studioStrings
import com.example.data.model.BatchVoiceState
import com.example.data.model.DetectedSpeakerRoster
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorExportState
import com.example.data.model.ExportLanguageFilter
import com.example.data.model.ExportedVideo
import com.example.data.model.ExternalSubtitleTrack
import com.example.data.model.GeneratedAudioClip
import com.example.data.model.GeneratedRecap
import com.example.data.model.HelpStepCategory
import com.example.data.model.MediaPrepProgress
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapRequestConfig
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.data.model.TimelineClip
import com.example.data.model.VideoSelection
import com.example.data.model.VideoStudioTab
import com.example.data.model.VoicePersona
import com.example.data.repository.RecapRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "HmaViewModel"

sealed interface StudioUiState {
    data object Idle : StudioUiState
    data class PreparingMedia(val status: String) : StudioUiState
    data class Generating(val status: String) : StudioUiState
    data class Success(val recap: GeneratedRecap) : StudioUiState
    data class Error(val message: String) : StudioUiState
}

data class LinkDownloadState(
    val isActive: Boolean = false,
    val platform: VideoLinkPlatform = VideoLinkPlatform.UNKNOWN,
    val resolvedTitle: String? = null,
    val statusText: String = "",
    val progressFraction: Float? = null,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L
)

sealed interface PendingProjectSwitch {
    data object PickGalleryVideo : PendingProjectSwitch
    data class SelectVideoUri(val uri: Uri) : PendingProjectSwitch
    data class ImportLink(val url: String?) : PendingProjectSwitch
    data class HandleSharedLink(val sharedText: String) : PendingProjectSwitch
    data class OpenSavedRecap(
        val recap: GeneratedRecap,
        val onOpenedInStudio: () -> Unit,
        val onFallbackToAudio: () -> Unit
    ) : PendingProjectSwitch
}

class HmaViewModel internal constructor(
    application: Application,
    private val ttsServiceOverride: GeminiTtsService? = null,
    private val geminiServiceOverride: GeminiRecapService? = null,
    private val payloadPreparerOverride: (suspend (VideoSelection, RecapLength) -> com.example.ai.VideoPayload)? = null
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        ttsServiceOverride = null,
        geminiServiceOverride = null,
        payloadPreparerOverride = null
    )

    private val videoProcessor = VideoProcessor(application)
    private val ttsService = ttsServiceOverride ?: GeminiTtsService(application)
    private val media3Exporter = Media3VideoExporter(application)
    private val preferencesRepo = UserPreferencesRepository(application)
    private val db = AppDatabase.getInstance(application)
    private val authManager = FirebaseAuthManager()
    private val cloudSyncRepo = CloudSyncRepository(application)
    private val recapRepository = RecapRepository(
        recapDao = db.recapDao(),
        audioClipDao = db.audioClipDao(),
        exportedVideoDao = db.exportedVideoDao(),
        geminiService = geminiServiceOverride ?: GeminiRecapService()
    )

    private val _googleAuthState = MutableStateFlow(GoogleAuthUiState())
    val googleAuthState: StateFlow<GoogleAuthUiState> = _googleAuthState.asStateFlow()

    private var cloudRecapsListenerJob: Job? = null
    private var currentSyncedUid: String? = null
    private var autoSignInAttempted = false
    @Volatile
    private var suppressPreferenceSync = false

    private val _isStartupReady = MutableStateFlow(false)
    val isStartupReady: StateFlow<Boolean> = _isStartupReady.asStateFlow()

    val uiLanguage: StateFlow<AppUiLanguage> = preferencesRepo.uiLanguage.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiLanguage.BURMESE
    )

    val isDarkTheme: StateFlow<Boolean> = preferencesRepo.isDarkTheme.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false
    )

    val completedHelpSteps: StateFlow<Set<HelpStepCategory>> = preferencesRepo.completedHelpSteps.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptySet()
    )

    val selectedAiEngine: StateFlow<AiEngineMode> = preferencesRepo.aiEngineMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiEngineMode.HMA_AI
    )

    private val _linkInput = MutableStateFlow("")
    val linkInput: StateFlow<String> = _linkInput.asStateFlow()

    val detectedLinkPlatform: StateFlow<VideoLinkPlatform> = _linkInput.map { input ->
        SocialVideoLinkResolver.detectPlatform(input)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VideoLinkPlatform.UNKNOWN
    )

    private val _clipboardCandidateUrl = MutableStateFlow<String?>(null)
    val clipboardCandidateUrl: StateFlow<String?> = _clipboardCandidateUrl.asStateFlow()

    private val _dismissedClipboardUrl = MutableStateFlow<String?>(null)

    private val _linkDownloadState = MutableStateFlow(LinkDownloadState())
    val linkDownloadState: StateFlow<LinkDownloadState> = _linkDownloadState.asStateFlow()

    private var linkDownloadJob: Job? = null
    private var videoInspectJob: Job? = null

    private val _selectedVideo = MutableStateFlow<VideoSelection?>(null)
    val selectedVideo: StateFlow<VideoSelection?> = _selectedVideo.asStateFlow()

    private val _isInspectingVideo = MutableStateFlow(false)
    val isInspectingVideo: StateFlow<Boolean> = _isInspectingVideo.asStateFlow()

    private val _requestConfig = MutableStateFlow(RecapRequestConfig())
    val requestConfig: StateFlow<RecapRequestConfig> = _requestConfig.asStateFlow()

    private val _voiceSpeedMap = MutableStateFlow(VoicePersona.entries.associateWith { 1.15f })
    val voiceSpeedMap: StateFlow<Map<VoicePersona, Float>> = _voiceSpeedMap.asStateFlow()

    init {
        viewModelScope.launch {
            withTimeoutOrNull(450L) {
                preferencesRepo.isDarkTheme.first()
                preferencesRepo.uiLanguage.first()
            }
            _isStartupReady.value = true
        }
        viewModelScope.launch {
            val savedVoice = preferencesRepo.defaultVoicePersona.first()
            _selectedVoicePersona.value = savedVoice
        }
        viewModelScope.launch {
            val savedSpeeds = preferencesRepo.voiceSpeedMap.first()
            _voiceSpeedMap.value = savedSpeeds
        }
        viewModelScope.launch {
            val savedPreset = preferencesRepo.editorStylingPreset.first()
            if (savedPreset != null && !hasUserModifiedEditorStyling) {
                _editorAspectMode.value = savedPreset.aspectMode
                _editorSettings.update { current ->
                    val preservedTitle = current.titleSettings.text
                    savedPreset.settings.copy(
                        titleSettings = savedPreset.settings.titleSettings.copy(text = preservedTitle),
                        videoTransform = savedPreset.settings.videoTransform.copy(removeUnusedGaps = false)
                    )
                }
                _showCaptionsInEditor.value = savedPreset.settings.burnCaptions
                _muteOriginalVideoAudio.value = !savedPreset.settings.includeOriginalAudio
            }
        }
        viewModelScope.launch {
            preferencesRepo.aiEngineMode.collect { mode ->
                _requestConfig.update { current ->
                    if (current.aiEngine == mode) current else current.copy(aiEngine = mode)
                }
            }
        }
        viewModelScope.launch {
            authManager.observeAuthUser().collect { user ->
                if (user == null) {
                    cloudRecapsListenerJob?.cancel()
                    cloudRecapsListenerJob = null
                    currentSyncedUid = null
                    _googleAuthState.update { state ->
                        GoogleAuthUiState(
                            isSignedIn = false,
                            isSigningIn = false,
                            isSyncing = false,
                            user = null,
                            cloudRecapCount = 0,
                            lastSyncedAtMs = null,
                            errorMessage = state.errorMessage
                        )
                    }
                } else {
                    _googleAuthState.update { state ->
                        state.copy(
                            isSignedIn = true,
                            isSigningIn = false,
                            user = user,
                            errorMessage = null
                        )
                    }
                    if (currentSyncedUid != user.uid) {
                        currentSyncedUid = user.uid
                        startCloudSessionForUser(user)
                    }
                }
            }
        }
    }

    private val _studioUiState = MutableStateFlow<StudioUiState>(StudioUiState.Idle)
    val studioUiState: StateFlow<StudioUiState> = _studioUiState.asStateFlow()

    private val _activeRecap = MutableStateFlow<GeneratedRecap?>(null)
    val activeRecap: StateFlow<GeneratedRecap?> = _activeRecap.asStateFlow()

    // Auto-opening Video Studio Bottom Sheet states
    private val _showVideoStudioSheet = MutableStateFlow(false)
    val showVideoStudioSheet: StateFlow<Boolean> = _showVideoStudioSheet.asStateFlow()

    private val _videoStudioTab = MutableStateFlow(VideoStudioTab.SCRIPT)
    val videoStudioTab: StateFlow<VideoStudioTab> = _videoStudioTab.asStateFlow()

    private val _isManualMode = MutableStateFlow(false)
    val isManualMode: StateFlow<Boolean> = _isManualMode.asStateFlow()

    private val _prepProgress = MutableStateFlow(MediaPrepProgress())
    val prepProgress: StateFlow<MediaPrepProgress> = _prepProgress.asStateFlow()

    private val _externalSubtitleTrack = MutableStateFlow<ExternalSubtitleTrack?>(null)
    val externalSubtitleTrack: StateFlow<ExternalSubtitleTrack?> = _externalSubtitleTrack.asStateFlow()

    private val _subtitleImportError = MutableStateFlow<String?>(null)
    val subtitleImportError: StateFlow<String?> = _subtitleImportError.asStateFlow()

    private val _isImportingSubtitle = MutableStateFlow(false)
    val isImportingSubtitle: StateFlow<Boolean> = _isImportingSubtitle.asStateFlow()

    private val _detectedSpeakerRoster = MutableStateFlow(DetectedSpeakerRoster())
    val detectedSpeakerRoster: StateFlow<DetectedSpeakerRoster> = _detectedSpeakerRoster.asStateFlow()

    private var speakerScanJob: Job? = null
    private var activeGenerationJob: Job? = null

    private val _isRefining = MutableStateFlow(false)
    val isRefining: StateFlow<Boolean> = _isRefining.asStateFlow()

    private val _refineError = MutableStateFlow<String?>(null)
    val refineError: StateFlow<String?> = _refineError.asStateFlow()

    // Audio Studio states (Free Thiha default to eliminate 10/day Gemini TTS quota limit)
    private val _audioTextInput = MutableStateFlow("")
    val audioTextInput: StateFlow<String> = _audioTextInput.asStateFlow()

    private val _selectedVoicePersona = MutableStateFlow(VoicePersona.THIHA_FREE)
    val selectedVoicePersona: StateFlow<VoicePersona> = _selectedVoicePersona.asStateFlow()

    val playbackSpeed: StateFlow<Float> = combine(
        _selectedVoicePersona,
        _voiceSpeedMap
    ) { persona, speeds ->
        (speeds[persona] ?: 1.15f).coerceIn(0.5f, 2.0f)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 1.15f
    )

    private val _isGeneratingAudio = MutableStateFlow(false)
    val isGeneratingAudio: StateFlow<Boolean> = _isGeneratingAudio.asStateFlow()

    private val _audioError = MutableStateFlow<String?>(null)
    val audioError: StateFlow<String?> = _audioError.asStateFlow()

    private val _batchVoiceState = MutableStateFlow(BatchVoiceState())
    val batchVoiceState: StateFlow<BatchVoiceState> = _batchVoiceState.asStateFlow()

    private val _isExportingWav = MutableStateFlow(false)
    val isExportingWav: StateFlow<Boolean> = _isExportingWav.asStateFlow()

    private val _voiceStatusEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val voiceStatusEvents = _voiceStatusEvents.asSharedFlow()

    private var batchVoiceJob: Job? = null

    // Full-Screen Timeline Video Editor state
    private val _showEditorRoom = MutableStateFlow(false)
    val showEditorRoom: StateFlow<Boolean> = _showEditorRoom.asStateFlow()

    private val _timelineClips = MutableStateFlow<List<TimelineClip>>(emptyList())
    val timelineClips: StateFlow<List<TimelineClip>> = _timelineClips.asStateFlow()

    private val _showCaptionsInEditor = MutableStateFlow(true)
    val showCaptionsInEditor: StateFlow<Boolean> = _showCaptionsInEditor.asStateFlow()

    private val _muteOriginalVideoAudio = MutableStateFlow(true)
    val muteOriginalVideoAudio: StateFlow<Boolean> = _muteOriginalVideoAudio.asStateFlow()

    private val _editorAspectMode = MutableStateFlow(EditorAspectMode.ORIGINAL)
    val editorAspectMode: StateFlow<EditorAspectMode> = _editorAspectMode.asStateFlow()

    private val _editorSettings = MutableStateFlow(EditorExportSettings())
    val editorSettings: StateFlow<EditorExportSettings> = _editorSettings.asStateFlow()

    private val _untouchedTimelineClipsBackup = MutableStateFlow<List<TimelineClip>>(emptyList())

    private val _unusedGapTrimmedCount = MutableStateFlow(0)
    val unusedGapTrimmedCount: StateFlow<Int> = _unusedGapTrimmedCount.asStateFlow()

    private val _preTrimTimelineMs = MutableStateFlow(0L)
    val preTrimTimelineMs: StateFlow<Long> = _preTrimTimelineMs.asStateFlow()

    private val _editorExportState = MutableStateFlow<EditorExportState>(EditorExportState.Idle)
    val editorExportState: StateFlow<EditorExportState> = _editorExportState.asStateFlow()

    private val _isExportModalMinimized = MutableStateFlow(false)
    val isExportModalMinimized: StateFlow<Boolean> = _isExportModalMinimized.asStateFlow()

    private val _pendingProjectSwitch = MutableStateFlow<PendingProjectSwitch?>(null)
    val pendingProjectSwitch: StateFlow<PendingProjectSwitch?> = _pendingProjectSwitch.asStateFlow()

    @Volatile
    private var hasUserModifiedEditorStyling = false

    private var exportMp4Job: Job? = null

    val audioClips: StateFlow<List<GeneratedAudioClip>> = recapRepository.audioClips.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    // Exported tab states
    private val _exportFlagFilter = MutableStateFlow(ExportLanguageFilter.ALL)
    val exportFlagFilter: StateFlow<ExportLanguageFilter> = _exportFlagFilter.asStateFlow()

    val exportedVideos: StateFlow<List<ExportedVideo>> = recapRepository.exportedVideos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val filteredExportedVideos: StateFlow<List<ExportedVideo>> = combine(
        exportedVideos,
        _exportFlagFilter
    ) { videos, flagFilter ->
        if (flagFilter == ExportLanguageFilter.ALL) videos
        else videos.filter { it.languageFlag == flagFilter }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val totalExportedBytes: StateFlow<Long> = exportedVideos.map { list ->
        list.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0L
    )

    private val _fairUseTargetId = MutableStateFlow<Long?>(null)
    val fairUseTargetVideo: StateFlow<ExportedVideo?> = combine(
        exportedVideos,
        _fairUseTargetId
    ) { videos, targetId ->
        targetId?.let { id -> videos.firstOrNull { it.id == id } }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    private val _isGeneratingFairUse = MutableStateFlow(false)
    val isGeneratingFairUse: StateFlow<Boolean> = _isGeneratingFairUse.asStateFlow()

    private val _fairUseError = MutableStateFlow<String?>(null)
    val fairUseError: StateFlow<String?> = _fairUseError.asStateFlow()

    val savedRecaps: StateFlow<List<GeneratedRecap>> = recapRepository.savedRecaps.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun toggleTheme() {
        val next = !isDarkTheme.value
        viewModelScope.launch {
            preferencesRepo.setDarkTheme(next)
            pushPreferencesToCloudAsync(darkThemeOverride = next)
        }
    }

    fun setUiLanguage(language: AppUiLanguage) {
        viewModelScope.launch {
            preferencesRepo.setUiLanguage(language)
            pushPreferencesToCloudAsync(uiLanguageOverride = language)
        }
    }

    fun setAiEngine(mode: AiEngineMode) {
        _requestConfig.update { it.copy(aiEngine = mode) }
        viewModelScope.launch {
            preferencesRepo.setAiEngineMode(mode)
            pushPreferencesToCloudAsync(aiEngineOverride = mode)
        }
    }

    fun updateLinkInput(value: String) {
        _linkInput.value = value
    }

    fun toggleHelpStep(step: HelpStepCategory) {
        viewModelScope.launch {
            preferencesRepo.toggleHelpStep(step)
            pushPreferencesToCloudAsync()
        }
    }

    fun markHelpStepDone(step: HelpStepCategory) {
        viewModelScope.launch {
            preferencesRepo.markHelpStepCompleted(step)
            pushPreferencesToCloudAsync()
        }
    }

    fun trySilentAutoSignIn(context: Context) {
        if (autoSignInAttempted) return
        autoSignInAttempted = true
        viewModelScope.launch {
            if (authManager.currentUserProfile() != null) return@launch
            val manualSignOut = preferencesRepo.hasSignedOutManually.first()
            if (!manualSignOut) {
                authManager.attemptAutoSignIn(context)
            }
        }
    }

    fun signInWithGoogle(context: Context) {
        if (_googleAuthState.value.isSigningIn) return
        _googleAuthState.update { it.copy(isSigningIn = true, errorMessage = null) }
        viewModelScope.launch {
            when (val outcome = authManager.signInWithGoogle(context)) {
                is GoogleSignInOutcome.Success -> {
                    preferencesRepo.setHasSignedOutManually(false)
                    _googleAuthState.update {
                        it.copy(
                            isSignedIn = true,
                            isSigningIn = false,
                            user = outcome.user,
                            errorMessage = null
                        )
                    }
                    if (currentSyncedUid != outcome.user.uid) {
                        currentSyncedUid = outcome.user.uid
                        startCloudSessionForUser(outcome.user)
                    }
                }
                is GoogleSignInOutcome.Cancelled -> {
                    _googleAuthState.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = outcome.diagnosticMessage
                        )
                    }
                }
                is GoogleSignInOutcome.Failure -> {
                    _googleAuthState.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = outcome.message
                        )
                    }
                }
            }
        }
    }

    fun signOutGoogle(context: Context) {
        viewModelScope.launch {
            preferencesRepo.setHasSignedOutManually(true)
            authManager.signOut(
                context = context,
                onBeforeFirebaseSignOut = {
                    cloudRecapsListenerJob?.cancel()
                    cloudRecapsListenerJob = null
                    currentSyncedUid = null
                }
            )
            _googleAuthState.value = GoogleAuthUiState()
        }
    }

    fun deleteCloudAccountData(
        context: Context,
        onDeletedNotice: (String) -> Unit
    ) {
        if (_googleAuthState.value.isDeletingCloudData) return
        val user = authManager.currentUserProfile() ?: return
        _googleAuthState.update { it.copy(isDeletingCloudData = true, errorMessage = null) }
        viewModelScope.launch {
            cloudRecapsListenerJob?.cancel()
            cloudRecapsListenerJob = null
            currentSyncedUid = null

            val wipeResult = cloudSyncRepo.deleteAllUserCloudData(user.uid)
            if (wipeResult.isFailure) {
                val errMsg = wipeResult.exceptionOrNull()?.localizedMessage
                    ?: "Unable to delete cloud data. Please check your connection and try again."
                _googleAuthState.update {
                    it.copy(
                        isDeletingCloudData = false,
                        errorMessage = errMsg
                    )
                }
                currentSyncedUid = user.uid
                startCloudSessionForUser(user)
                return@launch
            }

            preferencesRepo.setHasSignedOutManually(true)
            val outcome = authManager.deleteCurrentUserAndClearSession(context = context)
            _googleAuthState.value = GoogleAuthUiState()
            val strings = studioStrings(uiLanguage.value)
            val message = when (outcome) {
                AccountDeletionOutcome.AccountDeleted -> strings.deleteCloudSuccessToast
                AccountDeletionOutcome.SignedOutAfterCloudWipe -> strings.deleteCloudPartialReauthToast
            }
            onDeletedNotice(message)
        }
    }

    fun clearAuthError() {
        _googleAuthState.update { it.copy(errorMessage = null) }
    }

    fun syncCloudNow() {
        val user = authManager.currentUserProfile() ?: return
        viewModelScope.launch {
            performFullCloudSync(user)
        }
    }

    private fun startCloudSessionForUser(user: AuthUserProfile) {
        viewModelScope.launch {
            performFullCloudSync(user)
        }
        cloudRecapsListenerJob?.cancel()
        cloudRecapsListenerJob = viewModelScope.launch {
            cloudSyncRepo.observeCloudRecaps(user.uid).collect { result ->
                result.onSuccess { cloudRecaps ->
                    _googleAuthState.update { state ->
                        if (state.user?.uid == user.uid) {
                            state.copy(cloudRecapCount = cloudRecaps.size)
                        } else state
                    }
                    mergeRemoteRecapsIntoLocal(cloudRecaps)
                }.onFailure { err ->
                    Log.w(TAG, "Cloud recap listener error", err)
                }
            }
        }
    }

    private suspend fun performFullCloudSync(user: AuthUserProfile) {
        if (user.uid.isBlank()) return
        _googleAuthState.update { it.copy(isSyncing = true, errorMessage = null) }
        val localUiLang = preferencesRepo.uiLanguage.first()
        val localDark = preferencesRepo.isDarkTheme.first()
        val localEngine = preferencesRepo.aiEngineMode.first()
        val localPersona = preferencesRepo.defaultVoicePersona.first()
        val localSpeeds = preferencesRepo.voiceSpeedMap.first()
        val localHelp = preferencesRepo.completedHelpSteps.first()

        val profileResult = cloudSyncRepo.syncUserProfileOnSignIn(
            user = user,
            localUiLanguage = localUiLang,
            localDarkTheme = localDark,
            localAiEngine = localEngine,
            localDefaultPersona = localPersona,
            localVoiceSpeeds = localSpeeds,
            localCompletedHelpSteps = localHelp
        )

        profileResult.onSuccess { hydrated ->
            suppressPreferenceSync = true
            try {
                preferencesRepo.applyCloudPreferences(
                    uiLanguage = hydrated.uiLanguage,
                    darkTheme = hydrated.darkThemeEnabled,
                    aiEngine = hydrated.selectedAiEngine,
                    defaultPersona = hydrated.defaultVoicePersona,
                    voiceSpeeds = hydrated.voiceSpeedMap,
                    completedSteps = hydrated.completedHelpSteps
                )
                _selectedVoicePersona.value = hydrated.defaultVoicePersona
                _voiceSpeedMap.value = hydrated.voiceSpeedMap
            } finally {
                suppressPreferenceSync = false
            }
        }.onFailure { err ->
            _googleAuthState.update { state ->
                state.copy(errorMessage = err.localizedMessage)
            }
        }

        val localRecaps = recapRepository.savedRecaps.first()
        val recapsResult = cloudSyncRepo.syncRecapsBidirectional(
            uid = user.uid,
            localRecaps = localRecaps,
            onImportCloudRecap = { cloudRecap ->
                mergeRemoteRecapsIntoLocal(listOf(cloudRecap))
            }
        )

        recapsResult.onSuccess { syncedCount ->
            _googleAuthState.update {
                it.copy(
                    isSyncing = false,
                    cloudRecapCount = syncedCount,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
        }.onFailure { err ->
            _googleAuthState.update {
                it.copy(
                    isSyncing = false,
                    errorMessage = err.localizedMessage ?: it.errorMessage
                )
            }
        }
    }

    private suspend fun mergeRemoteRecapsIntoLocal(remoteRecaps: List<GeneratedRecap>) {
        if (remoteRecaps.isEmpty()) return
        val localRecaps = recapRepository.savedRecaps.first()
        val localByKey = localRecaps.associateBy { cloudSyncRepo.computeRecapClientKey(it) }
        remoteRecaps.forEach { remote ->
            val key = cloudSyncRepo.computeRecapClientKey(remote)
            val existingLocal = localByKey[key]
            if (existingLocal == null) {
                recapRepository.saveManualRecap(remote.copy(id = 0L))
            } else if (
                existingLocal.title != remote.title ||
                existingLocal.openingHook != remote.openingHook ||
                existingLocal.beats.size != remote.beats.size ||
                existingLocal.subtitles.size != remote.subtitles.size
            ) {
                recapRepository.saveManualRecap(
                    remote.copy(
                        id = existingLocal.id,
                        videoUri = existingLocal.videoUri ?: remote.videoUri
                    )
                )
            }
        }
    }

    private fun pushPreferencesToCloudAsync(
        uiLanguageOverride: AppUiLanguage? = null,
        darkThemeOverride: Boolean? = null,
        aiEngineOverride: AiEngineMode? = null,
        defaultPersonaOverride: VoicePersona? = null,
        voiceSpeedsOverride: Map<VoicePersona, Float>? = null
    ) {
        if (suppressPreferenceSync) return
        val user = authManager.currentUserProfile() ?: return
        viewModelScope.launch {
            val lang = uiLanguageOverride ?: preferencesRepo.uiLanguage.first()
            val dark = darkThemeOverride ?: preferencesRepo.isDarkTheme.first()
            val engine = aiEngineOverride ?: preferencesRepo.aiEngineMode.first()
            val persona = defaultPersonaOverride ?: preferencesRepo.defaultVoicePersona.first()
            val speeds = voiceSpeedsOverride ?: preferencesRepo.voiceSpeedMap.first()
            val steps = preferencesRepo.completedHelpSteps.first()
            cloudSyncRepo.pushPreferenceFields(
                user = user,
                uiLanguage = lang,
                darkThemeEnabled = dark,
                selectedAiEngine = engine,
                defaultVoicePersona = persona,
                voiceSpeeds = speeds,
                completedHelpSteps = steps
            ).onSuccess {
                _googleAuthState.update { state ->
                    if (state.user?.uid == user.uid) {
                        state.copy(lastSyncedAtMs = System.currentTimeMillis())
                    } else state
                }
            }
        }
    }

    private fun pushRecapToCloudAsync(recap: GeneratedRecap) {
        val uid = authManager.currentUserProfile()?.uid?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            cloudSyncRepo.upsertCloudRecap(uid, recap).onSuccess {
                _googleAuthState.update { state ->
                    if (state.user?.uid == uid) {
                        state.copy(lastSyncedAtMs = System.currentTimeMillis())
                    } else state
                }
            }
        }
    }

    private fun deleteRecapFromCloudAsync(recap: GeneratedRecap) {
        val uid = authManager.currentUserProfile()?.uid?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            cloudSyncRepo.deleteCloudRecap(uid, recap)
        }
    }

    fun openVideoStudioSheet(tab: VideoStudioTab = VideoStudioTab.SCRIPT) {
        if (_selectedVideo.value != null) {
            _videoStudioTab.value = tab
            _showVideoStudioSheet.value = true
        }
    }

    fun closeVideoStudioSheet() {
        _showVideoStudioSheet.value = false
    }

    fun selectVideoStudioTab(tab: VideoStudioTab) {
        _videoStudioTab.value = tab
    }

    fun setManualMode(enabled: Boolean) {
        _isManualMode.value = enabled
    }

    fun cancelActiveGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
        if (_studioUiState.value is StudioUiState.PreparingMedia ||
            _studioUiState.value is StudioUiState.Generating
        ) {
            _studioUiState.value = StudioUiState.Idle
        }
    }

    fun refreshClipboardCandidate(clipboardText: String?) {
        val raw = clipboardText?.trim().orEmpty()
        if (raw.isEmpty() || !SocialVideoLinkResolver.isSupportedClipboardCandidate(raw)) {
            _clipboardCandidateUrl.value = null
            return
        }
        val extracted = SocialVideoLinkResolver.extractFirstUrl(raw)
        if (extracted == null ||
            extracted == _linkInput.value.trim() ||
            extracted == _dismissedClipboardUrl.value
        ) {
            _clipboardCandidateUrl.value = null
            return
        }
        _clipboardCandidateUrl.value = extracted
    }

    fun dismissClipboardCandidate() {
        _dismissedClipboardUrl.value = _clipboardCandidateUrl.value
        _clipboardCandidateUrl.value = null
    }

    fun cancelLinkDownload() {
        linkDownloadJob?.cancel()
        linkDownloadJob = null
        _isInspectingVideo.value = false
        _linkDownloadState.value = LinkDownloadState()
        _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
    }

    fun isMp4ExportRunning(): Boolean = _editorExportState.value is EditorExportState.Exporting

    fun requestPickGalleryVideo(launchPicker: () -> Unit) {
        if (isMp4ExportRunning()) {
            _pendingProjectSwitch.value = PendingProjectSwitch.PickGalleryVideo
        } else {
            launchPicker()
        }
    }

    fun dismissPendingProjectSwitch() {
        _pendingProjectSwitch.value = null
    }

    fun confirmCancelExportAndProceed(
        launchGalleryPicker: () -> Unit,
        onLinkToast: (String) -> Unit
    ) {
        val action = _pendingProjectSwitch.value ?: return
        _pendingProjectSwitch.value = null
        cancelMergedMp4Export()
        when (action) {
            PendingProjectSwitch.PickGalleryVideo -> launchGalleryPicker()
            is PendingProjectSwitch.SelectVideoUri -> onVideoSelectedInternal(action.uri)
            is PendingProjectSwitch.ImportLink -> importVideoFromLinkInternal(action.url, onLinkToast)
            is PendingProjectSwitch.HandleSharedLink -> handleSharedTextInternal(action.sharedText, onLinkToast)
            is PendingProjectSwitch.OpenSavedRecap -> openSavedRecapInternal(
                recap = action.recap,
                onOpenedInStudio = action.onOpenedInStudio,
                onFallbackToAudio = action.onFallbackToAudio
            )
        }
    }

    fun handleSharedText(
        sharedText: String,
        onDownloadedNotice: (String) -> Unit = {}
    ) {
        val extracted = SocialVideoLinkResolver.extractFirstUrl(sharedText) ?: sharedText.trim()
        if (extracted.isBlank()) return
        if (isMp4ExportRunning()) {
            _pendingProjectSwitch.value = PendingProjectSwitch.HandleSharedLink(extracted)
            return
        }
        handleSharedTextInternal(extracted, onDownloadedNotice)
    }

    private fun handleSharedTextInternal(
        extracted: String,
        onDownloadedNotice: (String) -> Unit
    ) {
        _showEditorRoom.value = false
        _showVideoStudioSheet.value = false
        _fairUseTargetId.value = null
        _linkInput.value = extracted
        _clipboardCandidateUrl.value = null
        importVideoFromLinkInternal(overrideUrl = extracted, onDownloadedNotice = onDownloadedNotice)
    }

    fun importVideoFromLink(
        overrideUrl: String? = null,
        onDownloadedNotice: (String) -> Unit = {}
    ) {
        val raw = (overrideUrl ?: _linkInput.value).trim()
        if (raw.isEmpty()) return
        if (isMp4ExportRunning()) {
            _pendingProjectSwitch.value = PendingProjectSwitch.ImportLink(overrideUrl)
            return
        }
        importVideoFromLinkInternal(overrideUrl, onDownloadedNotice)
    }

    private fun importVideoFromLinkInternal(
        overrideUrl: String? = null,
        onDownloadedNotice: (String) -> Unit = {}
    ) {
        val raw = (overrideUrl ?: _linkInput.value).trim()
        if (raw.isEmpty()) return

        val strings = studioStrings(uiLanguage.value)
        val initialPlatform = SocialVideoLinkResolver.detectPlatform(raw)
        if (initialPlatform == VideoLinkPlatform.UNSUPPORTED) {
            _clipboardCandidateUrl.value = null
            _studioUiState.value = StudioUiState.Error(strings.linkErrorUnsupported)
            return
        }
        val platformName = if (uiLanguage.value == AppUiLanguage.BURMESE) {
            initialPlatform.labelMm
        } else {
            initialPlatform.labelEn
        }

        videoInspectJob?.cancel()
        videoInspectJob = null
        linkDownloadJob?.cancel()
        linkDownloadJob = viewModelScope.launch {
            _isInspectingVideo.value = true
            _studioUiState.value = StudioUiState.Idle
            _clipboardCandidateUrl.value = null
            _dismissedClipboardUrl.value = SocialVideoLinkResolver.extractFirstUrl(raw) ?: raw

            _linkDownloadState.value = LinkDownloadState(
                isActive = true,
                platform = initialPlatform,
                statusText = String.format(strings.resolvingLinkStatus, platformName),
                progressFraction = null
            )
            _prepProgress.value = MediaPrepProgress(
                progress = 0.15f,
                statusText = String.format(strings.resolvingLinkStatus, platformName),
                isPreparing = true
            )

            try {
                val resolved = SocialVideoLinkResolver.resolve(raw)
                val resolvedPlatformName = if (uiLanguage.value == AppUiLanguage.BURMESE) {
                    resolved.platform.labelMm
                } else {
                    resolved.platform.labelEn
                }
                val downloadLabel = String.format(strings.downloadingVideoStatus, resolvedPlatformName)
                _linkDownloadState.value = LinkDownloadState(
                    isActive = true,
                    platform = resolved.platform,
                    resolvedTitle = resolved.title,
                    statusText = downloadLabel,
                    progressFraction = 0.05f
                )

                val downloaded = videoProcessor.downloadResolvedVideo(resolved) { read, total ->
                    val fraction = if (total > 0L) (read.toFloat() / total.toFloat()).coerceIn(0.02f, 0.99f) else null
                    _linkDownloadState.value = LinkDownloadState(
                        isActive = true,
                        platform = resolved.platform,
                        resolvedTitle = resolved.title,
                        statusText = downloadLabel,
                        progressFraction = fraction,
                        bytesDownloaded = read,
                        totalBytes = total
                    )
                    _prepProgress.value = _prepProgress.value.copy(
                        progress = fraction?.let { 0.20f + 0.60f * it } ?: 0.45f,
                        statusText = downloadLabel
                    )
                }

                _linkDownloadState.value = _linkDownloadState.value.copy(
                    statusText = strings.savingDownloadedGalleryStatus,
                    progressFraction = 0.92f
                )
                val galleryTitle = downloaded.resolvedTitle
                    ?: "${resolved.platform.labelEn}_${System.currentTimeMillis()}"
                MediaExportHelper.saveMp4ToGallery(
                    context = getApplication(),
                    sourceFile = downloaded.file,
                    displayTitle = galleryTitle
                )

                _linkDownloadState.value = _linkDownloadState.value.copy(
                    statusText = strings.preparingMediaStatus,
                    progressFraction = 0.96f
                )
                val inspected = videoProcessor.inspectVideo(downloaded.localUri)
                val finalSelection = if (!downloaded.resolvedTitle.isNullOrBlank()) {
                    inspected.copy(displayName = downloaded.resolvedTitle)
                } else {
                    inspected
                }

                applyNewVideoSelection(finalSelection)
                _linkInput.value = ""
                _linkDownloadState.value = LinkDownloadState()
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                _videoStudioTab.value = VideoStudioTab.SCRIPT
                _showVideoStudioSheet.value = true
                preferencesRepo.markHelpStepCompleted(HelpStepCategory.VIDEO)
                onDownloadedNotice(strings.downloadedAndStudioToast)
            } catch (e: CancellationException) {
                _linkDownloadState.value = LinkDownloadState()
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                throw e
            } catch (e: VideoLinkResolutionException) {
                Log.e(TAG, "Video link resolution failed", e)
                val platLabel = if (uiLanguage.value == AppUiLanguage.BURMESE) {
                    e.platform.labelMm
                } else {
                    e.platform.labelEn
                }
                val friendlyMsg = when {
                    e.platform == VideoLinkPlatform.UNSUPPORTED -> strings.linkErrorUnsupported
                    e.reason == LinkFailureReason.INVALID_URL -> strings.linkErrorInvalid
                    e.reason == LinkFailureReason.PRIVATE_OR_LOGIN_REQUIRED -> String.format(strings.linkErrorPrivate, platLabel)
                    e.reason == LinkFailureReason.FILE_TOO_LARGE -> strings.linkErrorTooLarge
                    else -> e.message ?: strings.linkErrorNetwork
                }
                _linkDownloadState.value = LinkDownloadState()
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                _studioUiState.value = StudioUiState.Error(friendlyMsg)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to download video from link", e)
                _linkDownloadState.value = LinkDownloadState()
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                _studioUiState.value = StudioUiState.Error(
                    e.localizedMessage ?: strings.linkErrorNetwork
                )
            } finally {
                _isInspectingVideo.value = false
            }
        }
    }

    fun onVideoSelected(uri: Uri) {
        if (isMp4ExportRunning()) {
            _pendingProjectSwitch.value = PendingProjectSwitch.SelectVideoUri(uri)
            return
        }
        onVideoSelectedInternal(uri)
    }

    private fun onVideoSelectedInternal(uri: Uri) {
        linkDownloadJob?.cancel()
        linkDownloadJob = null
        _linkDownloadState.value = LinkDownloadState()
        videoInspectJob?.cancel()
        videoInspectJob = viewModelScope.launch {
            _isInspectingVideo.value = true
            _studioUiState.value = StudioUiState.Idle
            _prepProgress.value = MediaPrepProgress(
                progress = 0.35f,
                statusText = if (uiLanguage.value == AppUiLanguage.BURMESE) {
                    "ဗီဒီယိုဖရိန်များကို စစ်ဆေးနေသည်..."
                } else {
                    "Inspecting video frames..."
                },
                isPreparing = true
            )
            try {
                val selection = videoProcessor.inspectVideo(uri)
                videoProcessor.pruneImportedDownloads(keepFile = null)
                applyNewVideoSelection(selection)
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                _videoStudioTab.value = VideoStudioTab.SCRIPT
                _showVideoStudioSheet.value = true
                preferencesRepo.markHelpStepCompleted(HelpStepCategory.VIDEO)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to inspect selected video", e)
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                _studioUiState.value = StudioUiState.Error(
                    e.localizedMessage ?: "Unable to read the selected video file."
                )
            } finally {
                _isInspectingVideo.value = false
            }
        }
    }

    fun updateOutputLanguage(lang: RecapOutputLanguage) {
        _requestConfig.update { it.copy(outputLanguage = lang) }
    }

    fun updateTone(tone: RecapTone) {
        _requestConfig.update { it.copy(tone = tone) }
    }

    fun updateLength(length: RecapLength) {
        _requestConfig.update { it.copy(length = length) }
    }

    fun updateCustomFocus(focus: String) {
        _requestConfig.update { it.copy(customFocus = focus) }
    }

    fun importExternalSubtitle(
        uri: Uri,
        onImportedNotice: (String?) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isImportingSubtitle.value = true
            _subtitleImportError.value = null
            try {
                val track = ExternalSubtitleParser.parseFromUri(getApplication(), uri)
                _externalSubtitleTrack.value = track
                val activeVideo = _selectedVideo.value
                if (activeVideo != null) {
                    triggerSpeakerRosterAnalysis(activeVideo, track)
                } else {
                    val (hintCount, hintSummary) = ExternalSubtitleParser.extractSpeakerHints(track.adjustedCues())
                    _detectedSpeakerRoster.value = DetectedSpeakerRoster(
                        voiceCount = hintCount,
                        characterSummary = hintSummary,
                        isAnalyzing = false
                    )
                }
                val strings = studioStrings(uiLanguage.value)
                onImportedNotice(
                    String.format(
                        java.util.Locale.getDefault(),
                        strings.subtitleImportedToastFormat,
                        track.fileName,
                        track.cueCount
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to import external subtitle file", e)
                _subtitleImportError.value = e.localizedMessage ?: "Unable to parse subtitle file."
            } finally {
                _isImportingSubtitle.value = false
            }
        }
    }

    fun updateSubtitleOffsetMs(offsetMs: Long) {
        val clamped = offsetMs.coerceIn(-30_000L, 30_000L)
        _externalSubtitleTrack.update { track ->
            track?.copy(offsetMs = clamped)
        }
    }

    fun clearExternalSubtitle() {
        _externalSubtitleTrack.value = null
        _subtitleImportError.value = null
        val activeVideo = _selectedVideo.value
        if (activeVideo != null) {
            triggerSpeakerRosterAnalysis(activeVideo, null)
        } else {
            speakerScanJob?.cancel()
            _detectedSpeakerRoster.value = DetectedSpeakerRoster()
        }
    }

    private fun triggerSpeakerRosterAnalysis(
        video: VideoSelection,
        subtitleTrack: ExternalSubtitleTrack?
    ) {
        val (hintCount, hintSummary) = ExternalSubtitleParser.extractSpeakerHints(
            subtitleTrack?.adjustedCues().orEmpty()
        )
        _detectedSpeakerRoster.value = DetectedSpeakerRoster(
            voiceCount = hintCount,
            characterSummary = hintSummary,
            isAnalyzing = true
        )

        speakerScanJob?.cancel()
        speakerScanJob = viewModelScope.launch {
            try {
                val quickFrames = if (payloadPreparerOverride != null) {
                    emptyList()
                } else {
                    runCatching {
                        videoProcessor.extractQuickRosterFrames(
                            uri = video.uriString.toUri(),
                            durationMs = video.durationMs
                        )
                    }.getOrDefault(emptyList())
                }
                val result = recapRepository.analyzeSpeakerRoster(
                    video = video,
                    quickFrames = quickFrames,
                    externalSubtitleTrack = subtitleTrack,
                    uiLanguage = uiLanguage.value,
                    aiEngine = _requestConfig.value.aiEngine
                )
                if (_selectedVideo.value?.uriString == video.uriString) {
                    _detectedSpeakerRoster.value = result.copy(isAnalyzing = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Speaker roster analysis failed cleanly", e)
                if (_selectedVideo.value?.uriString == video.uriString) {
                    _detectedSpeakerRoster.update { it.copy(isAnalyzing = false) }
                }
            }
        }
    }

    internal fun applyNewVideoSelection(selection: VideoSelection) {
        val shouldPreserveSubtitle = _selectedVideo.value == null && _externalSubtitleTrack.value != null
        val preAttachedSubtitle = if (shouldPreserveSubtitle) _externalSubtitleTrack.value else null
        resetProjectStateForNewVideo(preservePreAttachedSubtitle = shouldPreserveSubtitle)
        _selectedVideo.value = selection
        autoSuggestLongLengthIfNeeded(selection)
        triggerSpeakerRosterAnalysis(selection, preAttachedSubtitle)
    }

    private fun resetProjectStateForNewVideo(preservePreAttachedSubtitle: Boolean = false) {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        batchVoiceJob?.cancel()
        batchVoiceJob = null
        speakerScanJob?.cancel()
        speakerScanJob = null
        _activeRecap.value = null
        _batchVoiceState.value = BatchVoiceState()
        _timelineClips.value = emptyList()
        if (!preservePreAttachedSubtitle) {
            _externalSubtitleTrack.value = null
            _subtitleImportError.value = null
        }
        _detectedSpeakerRoster.value = DetectedSpeakerRoster()
        _isRefining.value = false
        _refineError.value = null
        clearUnusedGapTrimState()
        _editorSettings.update {
            it.copy(titleSettings = it.titleSettings.copy(text = ""))
        }
    }

    private fun autoSuggestLongLengthIfNeeded(selection: VideoSelection) {
        val currentLen = _requestConfig.value.length
        if (selection.durationMs >= 30L * 60_000L && currentLen.chapterCount == 1) {
            _requestConfig.update { it.copy(length = RecapLength.FULL_CINEMA) }
        } else if (selection.durationMs >= 10L * 60_000L && currentLen.chapterCount == 1 && currentLen != RecapLength.DETAILED) {
            _requestConfig.update { it.copy(length = RecapLength.LONG_MOVIE) }
        }
    }

    fun generateRecap(onGenerated: () -> Unit = {}) {
        val video = _selectedVideo.value ?: return
        val config = _requestConfig.value
        val expectedChapters = when {
            config.length.chapterCount > 1 -> config.length.chapterCount
            video.durationMs >= 30L * 60_000L && config.length.targetBeats >= 10 -> 5
            video.durationMs >= 8L * 60_000L && config.length.targetBeats >= 10 -> 3
            else -> 1
        }
        val targetParts = config.length.targetBeats.coerceAtLeast(
            if (expectedChapters >= 5) 36 else if (expectedChapters > 1) 20 else 1
        )
        val startedAt = System.currentTimeMillis()

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            val prepMsg = if (uiLanguage.value == AppUiLanguage.BURMESE) {
                "ဗီဒီယိုအခန်းများကို AI အတွက် ပြင်ဆင်နေသည်..."
            } else {
                "Preparing video scenes for AI..."
            }
            _studioUiState.value = StudioUiState.PreparingMedia(prepMsg)
            _prepProgress.value = MediaPrepProgress(
                progress = 0.06f,
                statusText = prepMsg,
                isPreparing = true,
                completedParts = 0,
                targetParts = targetParts,
                currentChapter = if (expectedChapters > 1) 1 else 0,
                totalChapters = expectedChapters,
                startedAtMs = startedAt
            )
            try {
                val payload = payloadPreparerOverride?.invoke(video, config.length)
                    ?: videoProcessor.preparePayload(video, config.length)
                val engineLabel = config.aiEngine.badgeLabel
                val connectMsg = if (uiLanguage.value == AppUiLanguage.BURMESE) {
                    "$engineLabel က အပိုင်း 1-$targetParts ၏ အခန်းများကို ဖတ်နေသည်..."
                } else {
                    "$engineLabel is reading scenes 1-$targetParts..."
                }
                _studioUiState.value = StudioUiState.Generating(connectMsg)
                _prepProgress.value = MediaPrepProgress(
                    progress = 0.16f,
                    statusText = connectMsg,
                    isPreparing = true,
                    completedParts = 0,
                    targetParts = targetParts,
                    currentChapter = if (expectedChapters > 1) 1 else 0,
                    totalChapters = expectedChapters,
                    startedAtMs = startedAt
                )
                val recap = recapRepository.generateRecap(
                    video = video,
                    payload = payload,
                    config = config,
                    externalSubtitleTrack = _externalSubtitleTrack.value,
                    speakerRoster = _detectedSpeakerRoster.value,
                    onStatusProgress = { status, streamedBeats, chapterIdx, totalChaps ->
                        val capped = streamedBeats.coerceIn(0, targetParts)
                        val fraction = capped.toFloat() / targetParts.toFloat()
                        val computedProgress = (0.16f + (0.80f * fraction)).coerceIn(0.16f, 0.96f)
                        _studioUiState.value = StudioUiState.Generating(status)
                        _prepProgress.value = MediaPrepProgress(
                            progress = computedProgress,
                            statusText = status,
                            isPreparing = true,
                            completedParts = capped,
                            targetParts = targetParts,
                            currentChapter = chapterIdx,
                            totalChapters = totalChaps,
                            startedAtMs = startedAt
                        )
                    }
                )
                _activeRecap.value = recap
                _batchVoiceState.value = BatchVoiceState()
                _timelineClips.value = emptyList()
                clearUnusedGapTrimState()
                _studioUiState.value = StudioUiState.Success(recap)
                _prepProgress.value = MediaPrepProgress(
                    progress = 1f,
                    statusText = "",
                    isPreparing = false,
                    completedParts = recap.beats.size,
                    targetParts = recap.beats.size.coerceAtLeast(targetParts),
                    currentChapter = expectedChapters,
                    totalChapters = expectedChapters,
                    startedAtMs = startedAt
                )
                if (_showVideoStudioSheet.value) {
                    _videoStudioTab.value = VideoStudioTab.VOICES
                }
                preferencesRepo.markHelpStepCompleted(HelpStepCategory.SCRIPT)
                pushRecapToCloudAsync(recap)
                onGenerated()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Recap generation timed out", e)
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                _studioUiState.value = StudioUiState.Error(
                    "AI generation timed out. Try a shorter clip or tap Retry."
                )
            } catch (e: CancellationException) {
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Recap generation failed", e)
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                _studioUiState.value = StudioUiState.Error(
                    e.localizedMessage ?: "Failed to generate recap script."
                )
            }
        }
    }

    fun buildManualPromptForCurrentVideo(): String {
        val video = _selectedVideo.value ?: return ""
        return recapRepository.buildManualCopyPrompt(
            video = video,
            config = _requestConfig.value,
            externalSubtitleTrack = _externalSubtitleTrack.value,
            speakerRoster = _detectedSpeakerRoster.value
        )
    }

    fun importManualAiAnswer(
        rawText: String,
        onImported: (Int) -> Unit,
        onEmptyOrError: (String) -> Unit
    ) {
        val video = _selectedVideo.value ?: return
        val strings = studioStrings(uiLanguage.value)
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            onEmptyOrError(strings.manualAnswerEmptyToast)
            return
        }

        viewModelScope.launch {
            try {
                val parsed = recapRepository.parseManualAiResponse(
                    rawText = trimmed,
                    video = video,
                    config = _requestConfig.value
                )
                if (parsed.beats.isEmpty()) {
                    onEmptyOrError(strings.manualAnswerEmptyToast)
                    return@launch
                }
                val saved = recapRepository.saveManualRecap(parsed)
                _activeRecap.value = saved
                _batchVoiceState.value = BatchVoiceState()
                _timelineClips.value = emptyList()
                _studioUiState.value = StudioUiState.Success(saved)
                preferencesRepo.markHelpStepCompleted(HelpStepCategory.SCRIPT)
                pushRecapToCloudAsync(saved)
                onImported(saved.beats.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse manual AI answer", e)
                onEmptyOrError(e.localizedMessage ?: strings.manualAnswerEmptyToast)
            }
        }
    }

    fun saveManualScriptEdits(openingHook: String, scriptBody: String) {
        val video = _selectedVideo.value ?: return
        val existing = _activeRecap.value
        val rawLines = scriptBody.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val lines = if (rawLines.isNotEmpty()) {
            rawLines
        } else {
            listOfNotNull(openingHook.trim().takeIf { it.isNotEmpty() })
        }
        val durationMs = video.durationMs.coerceAtLeast(10_000L)

        val beats = if (lines.isNotEmpty()) {
            val stepMs = durationMs / lines.size.coerceAtLeast(1)
            val existingBeats = existing?.beats.orEmpty()
            val canReuseBeatOrder = existingBeats.size == lines.size
            lines.mapIndexed { idx, line ->
                val matchedBeat = if (canReuseBeatOrder) {
                    existingBeats.getOrNull(idx)
                } else {
                    existingBeats.firstOrNull { it.narration.trim() == line.trim() }
                }
                val startSec = VideoProcessor.formatTimecode(idx * stepMs)
                val endSec = VideoProcessor.formatTimecode(((idx + 1) * stepMs).coerceAtMost(durationMs))
                val resolvedSourceTc = matchedBeat?.sourceTimecode?.takeIf { it.isNotBlank() }
                    ?: matchedBeat?.timecode?.takeIf { it.isNotBlank() }
                    ?: "$startSec - $endSec"
                RecapBeat(
                    timecode = matchedBeat?.timecode?.takeIf { it.isNotBlank() } ?: "$startSec - $endSec",
                    visualCue = matchedBeat?.visualCue ?: "Scene ${idx + 1}",
                    narration = line,
                    sourceTimecode = resolvedSourceTc
                )
            }
        } else {
            existing?.beats ?: emptyList()
        }

        val previousLines = getVoiceLinesForRecap(existing)
        val preserved = remapLineAudioForEditedLines(
            oldLines = previousLines,
            oldMap = _batchVoiceState.value.lineAudioMap,
            newLines = lines
        )

        val subtitles = when {
            lines.isNotEmpty() && preserved.isNotEmpty() -> {
                SubtitleTimelineSyncer.buildSyncedSubtitlesFromVoicesOrScript(
                    lines = lines,
                    lineAudioMap = preserved,
                    voiceSpeedMap = _voiceSpeedMap.value,
                    fallbackSpeed = playbackSpeed.value,
                    fallbackVideoDurationMs = durationMs,
                    splitLongLines = true
                )
            }
            lines.isNotEmpty() && beats.size == lines.size -> {
                val ranges = SubtitleTimelineSyncer.parseSequentialSourceRangesMs(beats, durationMs)
                lines.mapIndexed { idx, line ->
                    val (startMs, endMs) = ranges.getOrElse(idx) {
                        val stepMs = durationMs / lines.size.coerceAtLeast(1)
                        (idx * stepMs) to (((idx + 1) * stepMs).coerceAtMost(durationMs))
                    }
                    SubtitleCue(
                        startMs = startMs,
                        endMs = endMs.coerceAtLeast(startMs + 800L),
                        text = line
                    )
                }
            }
            lines.isNotEmpty() -> {
                val stepMs = durationMs / lines.size.coerceAtLeast(1)
                lines.mapIndexed { idx, line ->
                    val startMs = idx * stepMs
                    val endMs = ((idx + 1) * stepMs).coerceAtMost(durationMs).coerceAtLeast(startMs + 800L)
                    SubtitleCue(startMs = startMs, endMs = endMs, text = line)
                }
            }
            else -> existing?.subtitles ?: emptyList()
        }

        val updated = GeneratedRecap(
            id = existing?.id ?: 0L,
            title = existing?.title ?: video.displayName,
            videoName = video.displayName,
            videoUri = video.uriString,
            outputLanguage = _requestConfig.value.outputLanguage,
            tone = _requestConfig.value.tone,
            length = _requestConfig.value.length,
            estimatedDuration = VideoProcessor.formatTimecode(durationMs),
            genreTags = existing?.genreTags ?: listOf("Manual"),
            openingHook = openingHook.trim().ifBlank { lines.firstOrNull().orEmpty() },
            beats = beats,
            subtitles = subtitles,
            closingCta = existing?.closingCta.orEmpty(),
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )

        viewModelScope.launch {
            val saved = recapRepository.saveManualRecap(updated)
            _activeRecap.value = saved
            _batchVoiceState.update { state ->
                state.copy(
                    lineAudioMap = preserved,
                    isBatchRunning = false,
                    activeLineIndex = null
                )
            }
            if (_timelineClips.value.isNotEmpty()) {
                rebuildTimelineClips()
            }
            _studioUiState.value = StudioUiState.Success(saved)
            preferencesRepo.markHelpStepCompleted(HelpStepCategory.SCRIPT)
            pushRecapToCloudAsync(saved)
        }
    }

    fun openSavedRecap(
        recap: GeneratedRecap,
        onOpenedInStudio: () -> Unit = {},
        onFallbackToAudio: () -> Unit = {}
    ) {
        if (isMp4ExportRunning()) {
            _pendingProjectSwitch.value = PendingProjectSwitch.OpenSavedRecap(
                recap = recap,
                onOpenedInStudio = onOpenedInStudio,
                onFallbackToAudio = onFallbackToAudio
            )
            return
        }
        openSavedRecapInternal(recap, onOpenedInStudio, onFallbackToAudio)
    }

    private fun openSavedRecapInternal(
        recap: GeneratedRecap,
        onOpenedInStudio: () -> Unit = {},
        onFallbackToAudio: () -> Unit = {}
    ) {
        linkDownloadJob?.cancel()
        linkDownloadJob = null
        videoInspectJob?.cancel()
        videoInspectJob = null
        _linkDownloadState.value = LinkDownloadState()
        resetProjectStateForNewVideo()
        _activeRecap.value = recap
        _studioUiState.value = StudioUiState.Success(recap)
        _requestConfig.update { current ->
            current.copy(
                outputLanguage = recap.outputLanguage,
                tone = recap.tone,
                length = recap.length
            )
        }

        val rawUri = recap.videoUri?.trim().orEmpty()
        if (rawUri.isEmpty()) {
            _selectedVideo.value = null
            _isInspectingVideo.value = false
            _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
            viewModelScope.launch {
                restoreSavedVoiceClipsForRecap(recap)
            }
            onFallbackToAudio()
            _voiceStatusEvents.tryEmit(studioStrings(uiLanguage.value).savedProjectVideoMissingNotice)
            return
        }

        videoInspectJob = viewModelScope.launch {
            _isInspectingVideo.value = true
            _prepProgress.value = MediaPrepProgress(
                progress = 0.4f,
                statusText = studioStrings(uiLanguage.value).preparingMediaStatus,
                isPreparing = true
            )
            val restoredVoices = restoreSavedVoiceClipsForRecap(recap)
            try {
                val selection = videoProcessor.inspectVideo(rawUri.toUri())
                _selectedVideo.value = selection
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                _isInspectingVideo.value = false
                if (restoredVoices.isNotEmpty()) {
                    rebuildTimelineClips()
                    _voiceStatusEvents.tryEmit(
                        String.format(
                            Locale.getDefault(),
                            studioStrings(uiLanguage.value).savedVoicesRestoredFormat,
                            restoredVoices.size
                        )
                    )
                }
                triggerSpeakerRosterAnalysis(selection, null)
                _videoStudioTab.value = VideoStudioTab.SCRIPT
                _showVideoStudioSheet.value = true
                onOpenedInStudio()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Saved recap source video could not be reopened: $rawUri", e)
                _selectedVideo.value = null
                _prepProgress.value = MediaPrepProgress(progress = 1f, statusText = "", isPreparing = false)
                _isInspectingVideo.value = false
                onFallbackToAudio()
                _voiceStatusEvents.tryEmit(studioStrings(uiLanguage.value).savedProjectVideoMissingNotice)
            }
        }
    }

    internal suspend fun restoreSavedVoiceClipsForRecap(recap: GeneratedRecap): Map<Int, GeneratedAudioClip> {
        val lines = getVoiceLinesForRecap(recap)
        if (lines.isEmpty()) return emptyMap()
        val allSavedClips = runCatching { recapRepository.audioClips.first() }.getOrDefault(emptyList())
        if (allSavedClips.isEmpty()) return emptyMap()

        val validClips = allSavedClips.filter { clip ->
            val file = File(clip.filePath)
            file.exists() && file.length() > 44L
        }
        if (validClips.isEmpty()) return emptyMap()

        val normalizeLine: (String) -> String = { raw ->
            raw.trim().replace(Regex("\\s+"), " ")
        }
        val clipsByText = validClips.groupBy { normalizeLine(it.text) }
        val activePersona = _selectedVoicePersona.value
        val usedClipIds = hashSetOf<Long>()
        val restoredMap = linkedMapOf<Int, GeneratedAudioClip>()

        lines.forEachIndexed { index, rawLine ->
            val candidates = clipsByText[normalizeLine(rawLine)] ?: return@forEachIndexed
            val unused = candidates.filterNot { it.id in usedClipIds }
            val chosen = unused.firstOrNull { it.voicePersona == activePersona }
                ?: unused.firstOrNull()
                ?: candidates.firstOrNull { it.voicePersona == activePersona }
                ?: candidates.firstOrNull()
            if (chosen != null) {
                val appliedSpeed = (_voiceSpeedMap.value[chosen.voicePersona] ?: chosen.speed).coerceIn(0.5f, 2.0f)
                restoredMap[index] = chosen.copy(speed = appliedSpeed)
                usedClipIds.add(chosen.id)
            }
        }

        if (restoredMap.isNotEmpty()) {
            _batchVoiceState.update { state ->
                state.copy(
                    lineAudioMap = restoredMap,
                    isBatchRunning = false,
                    activeLineIndex = null
                )
            }
        }
        return restoredMap
    }

    fun clearRefineError() {
        _refineError.value = null
    }

    fun refineActiveRecap(instruction: String) {
        val current = _activeRecap.value ?: return
        val trimmed = instruction.trim()
        if (trimmed.isEmpty() || _isRefining.value) return

        val previousLines = getVoiceLinesForRecap(current)
        val previousAudioMap = _batchVoiceState.value.lineAudioMap

        viewModelScope.launch {
            _isRefining.value = true
            _refineError.value = null
            try {
                val updated = recapRepository.refineRecap(
                    current = current,
                    instruction = trimmed,
                    aiEngine = _requestConfig.value.aiEngine,
                    onStatusProgress = {}
                )
                val newLines = getVoiceLinesForRecap(updated)
                val preservedAudio = remapLineAudioForEditedLines(
                    oldLines = previousLines,
                    oldMap = previousAudioMap,
                    newLines = newLines
                )
                _activeRecap.value = updated
                _studioUiState.value = StudioUiState.Success(updated)
                _batchVoiceState.update { state ->
                    state.copy(
                        lineAudioMap = preservedAudio,
                        isBatchRunning = false,
                        activeLineIndex = null
                    )
                }
                if (_timelineClips.value.isNotEmpty()) {
                    rebuildTimelineClips()
                }
                pushRecapToCloudAsync(updated)
                val strings = studioStrings(uiLanguage.value)
                val notice = if (previousAudioMap.isNotEmpty() && preservedAudio.isNotEmpty()) {
                    String.format(Locale.getDefault(), strings.refineSuccessToastFormat, preservedAudio.size)
                } else {
                    strings.refineSuccessSimpleToast
                }
                _voiceStatusEvents.tryEmit(notice)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Refinement timed out", e)
                _refineError.value = "Refinement timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Refinement failed", e)
                _refineError.value = e.localizedMessage ?: "Unable to refine script."
            } finally {
                _isRefining.value = false
            }
        }
    }

    fun deleteSavedRecap(id: Long) {
        viewModelScope.launch {
            val targetRecap = savedRecaps.value.firstOrNull { it.id == id }
                ?: _activeRecap.value?.takeIf { it.id == id }
            recapRepository.deleteRecap(id)
            if (targetRecap != null) {
                deleteRecapFromCloudAsync(targetRecap)
            }
            if (_activeRecap.value?.id == id) {
                _activeRecap.value = null
                _batchVoiceState.value = BatchVoiceState()
                _timelineClips.value = emptyList()
            }
        }
    }

    fun updateAudioTextInput(text: String) {
        _audioTextInput.value = text
    }

    fun selectVoicePersona(persona: VoicePersona) {
        _selectedVoicePersona.value = persona
        viewModelScope.launch {
            preferencesRepo.setDefaultVoicePersona(persona)
            pushPreferencesToCloudAsync(defaultPersonaOverride = persona)
        }
    }

    fun selectPlaybackSpeed(speed: Float) {
        selectPlaybackSpeedForVoice(_selectedVoicePersona.value, speed)
    }

    fun selectPlaybackSpeedForVoice(persona: VoicePersona, speed: Float) {
        val snapped = (Math.round(speed.coerceIn(0.5f, 2.0f) * 20f) / 20f).coerceIn(0.5f, 2.0f)
        val updatedSpeeds = _voiceSpeedMap.value + (persona to snapped)
        _voiceSpeedMap.value = updatedSpeeds
        _batchVoiceState.update { state ->
            if (state.lineAudioMap.isEmpty()) return@update state
            val updatedMap = state.lineAudioMap.mapValues { (_, clip) ->
                if (clip.voicePersona == persona) clip.copy(speed = snapped) else clip
            }
            state.copy(lineAudioMap = updatedMap)
        }
        val audioMap = _batchVoiceState.value.lineAudioMap
        _timelineClips.update { list ->
            applyVoiceSpeedToClips(list, audioMap, persona, snapped)
        }
        _untouchedTimelineClipsBackup.update { backup ->
            applyVoiceSpeedToClips(backup, audioMap, persona, snapped)
        }
        if (_timelineClips.value.isNotEmpty()) {
            persistSyncedSubtitlesFromCurrentClips()
        }
        viewModelScope.launch {
            preferencesRepo.setVoiceSpeed(persona, snapped)
            pushPreferencesToCloudAsync(voiceSpeedsOverride = updatedSpeeds)
        }
    }

    fun loadActiveRecapIntoAudioInput() {
        val recap = _activeRecap.value ?: return
        val hook = recap.openingHook.trim()
        val firstBeat = recap.beats.firstOrNull()?.narration?.trim().orEmpty()
        val normalize: (String) -> String = { raw ->
            raw.trim().trimEnd('.', '။', ',', '!', '?').lowercase(Locale.ROOT)
        }
        val includeHook = hook.isNotEmpty() &&
            (firstBeat.isEmpty() || normalize(hook) != normalize(firstBeat))
        val combined = buildString {
            if (includeHook) {
                append(hook)
            }
            recap.beats.forEach { beat ->
                val narration = beat.narration.trim()
                if (narration.isNotEmpty()) {
                    if (isNotEmpty()) append("\n")
                    append(narration)
                }
            }
        }.trim()
        _audioTextInput.value = combined
    }

    private fun emitVoiceFallbackNotice(reason: TtsFallbackReason?, effectivePersona: VoicePersona) {
        if (reason == null) return
        val lang = uiLanguage.value
        val strings = studioStrings(lang)
        val personaLabel = if (lang == AppUiLanguage.BURMESE) {
            effectivePersona.displayNameMm
        } else {
            effectivePersona.displayNameEn
        }
        val msg = when (reason) {
            TtsFallbackReason.QUOTA_EXCEEDED -> String.format(
                Locale.getDefault(),
                strings.voiceQuotaFallbackNoticeFormat,
                personaLabel
            )
            TtsFallbackReason.OFFLINE_NETWORK -> String.format(
                Locale.getDefault(),
                strings.voiceOfflineFallbackNoticeFormat,
                personaLabel
            )
        }
        _voiceStatusEvents.tryEmit(msg)
    }

    fun notifyVoiceStatus(message: String) {
        if (message.isNotBlank()) {
            _voiceStatusEvents.tryEmit(message)
        }
    }

    fun generateVoiceoverAudio() {
        val text = _audioTextInput.value.trim()
        if (text.isEmpty() || _isGeneratingAudio.value) return

        viewModelScope.launch {
            _isGeneratingAudio.value = true
            _audioError.value = null
            try {
                val outcome = ttsService.synthesizeSpeechWithOutcome(
                    text = text,
                    persona = _selectedVoicePersona.value,
                    speed = playbackSpeed.value,
                    engineMode = _requestConfig.value.aiEngine
                )
                if (outcome.fallbackReason == TtsFallbackReason.QUOTA_EXCEEDED) {
                    _selectedVoicePersona.value = outcome.effectivePersona
                }
                emitVoiceFallbackNotice(outcome.fallbackReason, outcome.effectivePersona)
                recapRepository.saveAudioClip(outcome.clip)
                preferencesRepo.markHelpStepCompleted(HelpStepCategory.VOICES)
                _audioTextInput.value = ""
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Audio synthesis timed out", e)
                _audioError.value = "Voice generation timed out. Please try shorter text or retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio synthesis failed", e)
                _audioError.value = e.localizedMessage ?: "Failed to generate voiceover audio."
            } finally {
                _isGeneratingAudio.value = false
            }
        }
    }

    fun deleteAudioClip(clip: GeneratedAudioClip) {
        viewModelScope.launch {
            recapRepository.deleteAudioClip(clip)
            _batchVoiceState.update { state ->
                val filteredMap = state.lineAudioMap.filterValues { mapped ->
                    mapped.id != clip.id && mapped.filePath != clip.filePath
                }
                if (filteredMap.size == state.lineAudioMap.size) state
                else state.copy(lineAudioMap = filteredMap)
            }
            var touchedTimeline = false
            _timelineClips.update { list ->
                if (list.isEmpty()) return@update list
                list.map { item ->
                    if (item.audioFilePath == clip.filePath) {
                        touchedTimeline = true
                        item.copy(audioFilePath = "", isMuted = true)
                    } else {
                        item
                    }
                }
            }
            _untouchedTimelineClipsBackup.update { backup ->
                if (backup.isEmpty()) return@update backup
                backup.map { item ->
                    if (item.audioFilePath == clip.filePath) {
                        item.copy(audioFilePath = "", isMuted = true)
                    } else {
                        item
                    }
                }
            }
            if (touchedTimeline && _timelineClips.value.isNotEmpty()) {
                persistSyncedSubtitlesFromCurrentClips()
            }
        }
    }

    fun clearAudioError() {
        _audioError.value = null
    }

    fun getVoiceLinesForRecap(recap: GeneratedRecap?): List<String> {
        if (recap == null) return emptyList()
        val beatLines = recap.beats.map { it.narration.trim() }.filter { it.isNotEmpty() }
        if (beatLines.isNotEmpty()) return beatLines
        return recap.subtitles.map { it.text.trim() }.filter { it.isNotEmpty() }
    }

    fun generateAllVoiceLines() {
        val lines = getVoiceLinesForRecap(_activeRecap.value)
        if (lines.isEmpty()) return

        batchVoiceJob?.cancel()
        batchVoiceJob = viewModelScope.launch {
            _audioError.value = null
            _batchVoiceState.update { it.copy(isBatchRunning = true) }
            var activeBatchPersona = _selectedVoicePersona.value
            var fallbackNotified = false
            try {
                for ((index, text) in lines.withIndex()) {
                    if (index in _batchVoiceState.value.lineAudioMap) continue
                    _batchVoiceState.update { it.copy(activeLineIndex = index) }
                    val outcome = ttsService.synthesizeSpeechWithOutcome(
                        text = text,
                        persona = activeBatchPersona,
                        speed = _voiceSpeedMap.value[activeBatchPersona] ?: playbackSpeed.value,
                        engineMode = _requestConfig.value.aiEngine
                    )
                    if (outcome.fallbackReason == TtsFallbackReason.QUOTA_EXCEEDED &&
                        activeBatchPersona != outcome.effectivePersona
                    ) {
                        activeBatchPersona = outcome.effectivePersona
                        _selectedVoicePersona.value = outcome.effectivePersona
                    }
                    if (outcome.fallbackReason != null && !fallbackNotified) {
                        fallbackNotified = true
                        emitVoiceFallbackNotice(outcome.fallbackReason, outcome.effectivePersona)
                    }
                    val saved = recapRepository.saveAudioClip(outcome.clip)
                    _batchVoiceState.update { state ->
                        state.copy(lineAudioMap = state.lineAudioMap + (index to saved))
                    }
                    syncTimelineClipForVoiceLine(index = index, savedClip = saved)
                    preferencesRepo.markHelpStepCompleted(HelpStepCategory.VOICES)
                    if (index < lines.lastIndex) {
                        delay(200L)
                    }
                }
                val allDone = lines.indices.all { it in _batchVoiceState.value.lineAudioMap }
                if (allDone) {
                    if (_timelineClips.value.isEmpty()) {
                        rebuildTimelineClips()
                    }
                    if (_showVideoStudioSheet.value) {
                        _videoStudioTab.value = VideoStudioTab.EDIT
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Batch voice generation failed", e)
                _audioError.value = e.localizedMessage ?: "Voice generation stopped due to an error."
            } finally {
                _batchVoiceState.update { it.copy(isBatchRunning = false, activeLineIndex = null) }
            }
        }
    }

    fun generateSingleVoiceLine(index: Int, text: String) {
        if (text.isBlank()) return
        batchVoiceJob?.cancel()
        batchVoiceJob = viewModelScope.launch {
            _audioError.value = null
            _batchVoiceState.update { it.copy(isBatchRunning = true, activeLineIndex = index) }
            try {
                val outcome = ttsService.synthesizeSpeechWithOutcome(
                    text = text,
                    persona = _selectedVoicePersona.value,
                    speed = _voiceSpeedMap.value[_selectedVoicePersona.value] ?: playbackSpeed.value,
                    engineMode = _requestConfig.value.aiEngine
                )
                if (outcome.fallbackReason == TtsFallbackReason.QUOTA_EXCEEDED) {
                    _selectedVoicePersona.value = outcome.effectivePersona
                }
                emitVoiceFallbackNotice(outcome.fallbackReason, outcome.effectivePersona)
                val saved = recapRepository.saveAudioClip(outcome.clip)
                _batchVoiceState.update { state ->
                    state.copy(lineAudioMap = state.lineAudioMap + (index to saved))
                }
                syncTimelineClipForVoiceLine(index = index, savedClip = saved)
                preferencesRepo.markHelpStepCompleted(HelpStepCategory.VOICES)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Single voice line synthesis failed", e)
                _audioError.value = e.localizedMessage ?: "Unable to generate audio for line ${index + 1}."
            } finally {
                _batchVoiceState.update { it.copy(isBatchRunning = false, activeLineIndex = null) }
            }
        }
    }

    fun stopBatchVoiceGeneration() {
        batchVoiceJob?.cancel()
        batchVoiceJob = null
        _batchVoiceState.update { it.copy(isBatchRunning = false, activeLineIndex = null) }
    }

    fun resetAllVoiceLines() {
        batchVoiceJob?.cancel()
        batchVoiceJob = null
        _audioError.value = null
        _batchVoiceState.value = BatchVoiceState()
        _timelineClips.value = emptyList()
        clearUnusedGapTrimState()
    }

    fun updateScriptLinesFromVoicesEditor(newScriptBody: String) {
        val cleanedLines = newScriptBody.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanedLines.isEmpty()) return

        batchVoiceJob?.cancel()
        batchVoiceJob = null

        val oldLines = getVoiceLinesForRecap(_activeRecap.value)
        val oldMap = _batchVoiceState.value.lineAudioMap
        val preserved = remapLineAudioForEditedLines(
            oldLines = oldLines,
            oldMap = oldMap,
            newLines = cleanedLines
        )

        val previousHook = _activeRecap.value?.openingHook?.trim().orEmpty()
        val oldFirstLine = oldLines.firstOrNull()?.trim().orEmpty()
        val hook = if (previousHook.isEmpty() || previousHook == oldFirstLine) {
            cleanedLines.firstOrNull().orEmpty()
        } else {
            previousHook
        }
        saveManualScriptEdits(hook, cleanedLines.joinToString("\n"))

        val strings = studioStrings(uiLanguage.value)
        val notice = if (oldMap.isNotEmpty() && preserved.isNotEmpty()) {
            String.format(Locale.getDefault(), strings.voiceLinesPreservedToastFormat, preserved.size)
        } else {
            strings.sheetSavedManualToast
        }
        _voiceStatusEvents.tryEmit(notice)
    }

    private fun remapLineAudioForEditedLines(
        oldLines: List<String>,
        oldMap: Map<Int, GeneratedAudioClip>,
        newLines: List<String>
    ): Map<Int, GeneratedAudioClip> {
        if (oldMap.isEmpty() || newLines.isEmpty()) return emptyMap()
        val result = linkedMapOf<Int, GeneratedAudioClip>()
        val usedOldIndices = hashSetOf<Int>()

        // Pass 1: exact same index & text
        for (newIdx in newLines.indices) {
            val newText = newLines[newIdx].trim()
            val oldText = oldLines.getOrNull(newIdx)?.trim()
            val existingClip = oldMap[newIdx]
            if (oldText == newText && existingClip != null && File(existingClip.filePath).exists()) {
                result[newIdx] = existingClip
                usedOldIndices.add(newIdx)
            }
        }

        // Pass 2: match shifted unchanged lines (e.g. after inserting/removing a line)
        val poolByText = mutableMapOf<String, ArrayDeque<Pair<Int, GeneratedAudioClip>>>()
        oldLines.forEachIndexed { oldIdx, oldText ->
            if (oldIdx !in usedOldIndices) {
                val clip = oldMap[oldIdx]
                if (clip != null && File(clip.filePath).exists()) {
                    poolByText.getOrPut(oldText.trim()) { ArrayDeque() }.addLast(oldIdx to clip)
                }
            }
        }
        for (newIdx in newLines.indices) {
            if (newIdx in result) continue
            val queue = poolByText[newLines[newIdx].trim()] ?: continue
            if (queue.isNotEmpty()) {
                val (_, clip) = queue.removeFirst()
                result[newIdx] = clip
            }
        }
        return result
    }

    fun exportCombinedVoiceLinesWavToUri(
        uri: Uri,
        onComplete: (Boolean, String) -> Unit
    ) {
        val lines = getVoiceLinesForRecap(_activeRecap.value)
        val audioMap = _batchVoiceState.value.lineAudioMap
        val segments = lines.indices.mapNotNull { idx ->
            val clip = audioMap[idx] ?: return@mapNotNull null
            val file = File(clip.filePath)
            if (!file.exists() || file.length() <= 44L) return@mapNotNull null
            val spd = (_voiceSpeedMap.value[clip.voicePersona] ?: clip.speed).coerceIn(0.5f, 2.0f)
            WavClipSegment(file = file, speed = spd)
        }
        val strings = studioStrings(uiLanguage.value)
        if (segments.isEmpty()) {
            onComplete(false, strings.voiceNoLinesYet)
            return
        }

        viewModelScope.launch {
            _isExportingWav.value = true
            try {
                val result = AudioWavStitcher.exportSegmentsToUri(
                    context = getApplication(),
                    destinationUri = uri,
                    segments = segments,
                    interClipGapMs = 140L
                )
                result.onSuccess {
                    preferencesRepo.markHelpStepCompleted(HelpStepCategory.EXPORT)
                    onComplete(true, strings.voiceCombinedWavToast)
                }.onFailure { err ->
                    onComplete(false, err.localizedMessage ?: "Audio export failed")
                }
            } finally {
                _isExportingWav.value = false
            }
        }
    }

    fun exportSingleAudioClipWavToUri(
        clip: GeneratedAudioClip,
        uri: Uri,
        onComplete: (Boolean, String) -> Unit
    ) {
        val file = File(clip.filePath)
        val strings = studioStrings(uiLanguage.value)
        if (!file.exists() || file.length() <= 44L) {
            onComplete(false, "Audio file not found")
            return
        }
        val effectiveSpeed = (_voiceSpeedMap.value[clip.voicePersona] ?: clip.speed).coerceIn(0.5f, 2.0f)

        viewModelScope.launch {
            _isExportingWav.value = true
            try {
                val result = AudioWavStitcher.exportSegmentsToUri(
                    context = getApplication(),
                    destinationUri = uri,
                    segments = listOf(WavClipSegment(file = file, speed = effectiveSpeed)),
                    interClipGapMs = 0L
                )
                result.onSuccess {
                    preferencesRepo.markHelpStepCompleted(HelpStepCategory.EXPORT)
                    onComplete(true, strings.exportedWavToast)
                }.onFailure { err ->
                    onComplete(false, err.localizedMessage ?: "Audio export failed")
                }
            } finally {
                _isExportingWav.value = false
            }
        }
    }

    fun resolvePreviewScriptLine(): String? {
        val recap = _activeRecap.value ?: return null
        val lines = getVoiceLinesForRecap(recap)
        if (lines.isEmpty()) return null
        val audioMap = _batchVoiceState.value.lineAudioMap
        val firstPending = lines.indices.firstOrNull { it !in audioMap }
        return if (firstPending != null) lines[firstPending] else lines.firstOrNull()
    }

    suspend fun getOrCreateVoiceSample(
        persona: VoicePersona,
        customPreviewText: String? = null
    ): File? {
        return try {
            _audioError.value = null
            _batchVoiceState.update { it.copy(previewingPersona = persona, isLoadingPreview = true) }
            val resolvedText = customPreviewText?.takeIf { it.isNotBlank() }
            val outcome = ttsService.synthesizeSamplePreviewWithOutcome(
                persona = persona,
                uiLanguage = uiLanguage.value,
                customPreviewText = resolvedText,
                engineMode = _requestConfig.value.aiEngine
            )
            emitVoiceFallbackNotice(outcome.fallbackReason, outcome.effectivePersona)
            _batchVoiceState.update { it.copy(isLoadingPreview = false) }
            outcome.file
        } catch (e: CancellationException) {
            _batchVoiceState.update { it.copy(previewingPersona = null, isLoadingPreview = false) }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate voice sample", e)
            _audioError.value = e.localizedMessage ?: "Unable to preview voice."
            _batchVoiceState.update { it.copy(previewingPersona = null, isLoadingPreview = false) }
            null
        }
    }

    fun clearPreviewPersonaState() {
        _batchVoiceState.update { it.copy(previewingPersona = null, isLoadingPreview = false) }
    }

    fun rebuildTimelineClips() {
        val recap = _activeRecap.value ?: return
        val video = _selectedVideo.value ?: return
        clearUnusedGapTrimState()
        val lines = getVoiceLinesForRecap(recap)
        if (lines.isEmpty()) {
            _timelineClips.value = emptyList()
            return
        }

        val totalVideoMs = video.durationMs.coerceAtLeast(10_000L)
        val audioMap = _batchVoiceState.value.lineAudioMap
        val beats = recap.beats
        val fallbackCues = recap.subtitles
        val sliceMs = (totalVideoMs / lines.size.coerceAtLeast(1)).coerceAtLeast(400L)
        val sequentialBeatRanges = if (beats.size == lines.size) {
            SubtitleTimelineSyncer.parseSequentialSourceRangesMs(beats, totalVideoMs)
        } else {
            emptyList()
        }

        val built = lines.mapIndexed { index, text ->
            val audioClip = audioMap[index]
            val audioDur = (audioClip?.durationMs ?: 2_200L).coerceAtLeast(500L)
            val fallbackStart = index * sliceMs
            val fallbackEnd = ((index + 1) * sliceMs).coerceAtMost(totalVideoMs).coerceAtLeast(fallbackStart + 350L)

            val (srcStart, srcEnd) = sequentialBeatRanges.getOrNull(index) ?: run {
                val beat = beats.getOrNull(index)
                if (beat != null) {
                    val rawAnchor = beat.sourceTimecode.ifBlank { beat.timecode }
                    val nextRawAnchor = beats.getOrNull(index + 1)?.let { it.sourceTimecode.ifBlank { it.timecode } }
                    SubtitleTimelineSyncer.parseBeatSourceRangeMs(
                        timecode = rawAnchor,
                        nextBeatTimecode = nextRawAnchor,
                        fallbackStartMs = fallbackStart,
                        fallbackEndMs = fallbackEnd,
                        totalVideoMs = totalVideoMs
                    )
                } else {
                    val cue = fallbackCues.getOrNull(index)
                    val s = (cue?.startMs ?: fallbackStart).coerceIn(0L, (totalVideoMs - 400L).coerceAtLeast(0L))
                    val e = (cue?.endMs ?: fallbackEnd).coerceIn(s + 350L, totalVideoMs)
                    s to e
                }
            }

            val sourceDur = (srcEnd - srcStart).coerceAtLeast(350L)
            val voiceSpd = (audioClip?.speed ?: playbackSpeed.value).coerceIn(0.5f, 2.0f)
            val effectiveAudioDur = (audioDur / voiceSpd).toLong().coerceAtLeast(400L)
            val syncedVideoSpeed = SubtitleTimelineSyncer.computeAutoSyncedVideoSpeed(
                sourceDurationMs = sourceDur,
                effectiveAudioDurationMs = effectiveAudioDur
            )

            TimelineClip(
                id = "clip_${index}_${audioClip?.id ?: 0L}",
                orderIndex = index + 1,
                text = text,
                audioFilePath = audioClip?.filePath.orEmpty(),
                audioDurationMs = audioDur,
                sourceStartMs = srcStart,
                sourceEndMs = srcEnd,
                voiceSpeed = voiceSpd,
                videoSpeed = syncedVideoSpeed,
                isMuted = audioClip == null,
                isSplitChild = false,
                audioStartMs = 0L
            )
        }
        _timelineClips.value = built
        persistSyncedSubtitlesFromCurrentClips(built)
    }

    fun autoSyncTimelineAndSubtitles(onComplete: (String) -> Unit = {}) {
        val video = _selectedVideo.value ?: return
        if (_timelineClips.value.isEmpty()) {
            rebuildTimelineClips()
        }
        val currentClips = _timelineClips.value
        if (currentClips.isEmpty()) return

        val syncedClips = SubtitleTimelineSyncer.autoSyncClips(
            clips = currentClips,
            totalVideoDurationMs = video.durationMs
        )
        _timelineClips.value = syncedClips
        _untouchedTimelineClipsBackup.update { backup ->
            if (backup.isEmpty()) backup
            else SubtitleTimelineSyncer.autoSyncClips(
                clips = backup,
                totalVideoDurationMs = video.durationMs
            )
        }
        val syncedCues = persistSyncedSubtitlesFromCurrentClips(syncedClips)
        val strings = studioStrings(uiLanguage.value)
        onComplete(
            String.format(
                Locale.getDefault(),
                strings.editorAutoSyncedToastFormat,
                syncedClips.size,
                syncedCues.size
            )
        )
    }

    fun autoGenerateSyncedSubtitles(onComplete: (String) -> Unit = {}) {
        val recap = _activeRecap.value ?: return
        val strings = studioStrings(uiLanguage.value)
        val currentClips = _timelineClips.value
        val syncedCues = if (currentClips.isNotEmpty()) {
            SubtitleTimelineSyncer.buildSyncedSubtitlesFromClips(currentClips, splitLongLines = true)
        } else {
            val lines = getVoiceLinesForRecap(recap)
            val fallbackDuration = _selectedVideo.value?.durationMs?.coerceAtLeast(8_000L) ?: 30_000L
            SubtitleTimelineSyncer.buildSyncedSubtitlesFromVoicesOrScript(
                lines = lines,
                lineAudioMap = _batchVoiceState.value.lineAudioMap,
                voiceSpeedMap = _voiceSpeedMap.value,
                fallbackSpeed = playbackSpeed.value,
                fallbackVideoDurationMs = fallbackDuration,
                splitLongLines = true
            )
        }
        if (syncedCues.isEmpty()) return

        val updated = recap.copy(subtitles = syncedCues)
        _activeRecap.value = updated
        viewModelScope.launch {
            runCatching { recapRepository.saveManualRecap(updated) }
            pushRecapToCloudAsync(updated)
        }
        onComplete(
            String.format(
                Locale.getDefault(),
                strings.editorSubtitlesSyncedToastFormat,
                syncedCues.size
            )
        )
    }

    fun buildExportableSrtRecap(): GeneratedRecap? {
        val recap = _activeRecap.value ?: return null
        val currentClips = _timelineClips.value
        val syncedCues = when {
            currentClips.isNotEmpty() -> SubtitleTimelineSyncer.buildSyncedSubtitlesFromClips(
                clips = currentClips,
                splitLongLines = true
            )
            _batchVoiceState.value.lineAudioMap.isNotEmpty() -> {
                val lines = getVoiceLinesForRecap(recap)
                val fallbackDuration = _selectedVideo.value?.durationMs?.coerceAtLeast(8_000L) ?: 30_000L
                SubtitleTimelineSyncer.buildSyncedSubtitlesFromVoicesOrScript(
                    lines = lines,
                    lineAudioMap = _batchVoiceState.value.lineAudioMap,
                    voiceSpeedMap = _voiceSpeedMap.value,
                    fallbackSpeed = playbackSpeed.value,
                    fallbackVideoDurationMs = fallbackDuration,
                    splitLongLines = true
                )
            }
            else -> recap.subtitles
        }
        return if (syncedCues.isNotEmpty()) recap.copy(subtitles = syncedCues) else recap
    }

    private fun persistSyncedSubtitlesFromCurrentClips(
        clipsOverride: List<TimelineClip>? = null
    ): List<SubtitleCue> {
        val clips = clipsOverride ?: _timelineClips.value
        val recap = _activeRecap.value ?: return emptyList()
        if (clips.isEmpty()) return recap.subtitles
        val remapped = SubtitleTimelineSyncer.remapRecapBeatsAndSubtitlesFromClips(recap, clips)
        _activeRecap.value = remapped
        viewModelScope.launch {
            runCatching { recapRepository.saveManualRecap(remapped) }
            pushRecapToCloudAsync(remapped)
        }
        return remapped.subtitles
    }

    fun openEditorRoom() {
        val activeVideo = _selectedVideo.value ?: return
        if (_timelineClips.value.isEmpty()) {
            rebuildTimelineClips()
        }
        if (_editorSettings.value.titleSettings.text.isBlank()) {
            val defaultTitle = _activeRecap.value?.title?.ifBlank { activeVideo.displayName }
                ?: activeVideo.displayName
            _editorSettings.update { cur ->
                cur.copy(titleSettings = cur.titleSettings.copy(text = defaultTitle))
            }
        }
        if (_editorExportState.value is EditorExportState.Exporting) {
            _isExportModalMinimized.value = false
        }
        _showVideoStudioSheet.value = false
        _showEditorRoom.value = true
        viewModelScope.launch {
            preferencesRepo.markHelpStepCompleted(HelpStepCategory.EDIT)
        }
    }

    fun restoreExportInEditorRoom() {
        _isExportModalMinimized.value = false
        if (_selectedVideo.value != null) {
            if (_timelineClips.value.isEmpty()) {
                rebuildTimelineClips()
            }
            _showVideoStudioSheet.value = false
            _showEditorRoom.value = true
        }
    }

    fun closeEditorRoom() {
        _showEditorRoom.value = false
        if (_selectedVideo.value != null) {
            _videoStudioTab.value = VideoStudioTab.EDIT
            _showVideoStudioSheet.value = true
        }
    }

    private fun persistEditorStylingPresetAsync(
        aspectModeOverride: EditorAspectMode = _editorAspectMode.value,
        settingsOverride: EditorExportSettings = _editorSettings.value
    ) {
        hasUserModifiedEditorStyling = true
        viewModelScope.launch {
            preferencesRepo.saveEditorStylingPreset(
                aspectMode = aspectModeOverride,
                settings = settingsOverride
            )
        }
    }

    fun toggleEditorCaptions() {
        val nextShow = !_showCaptionsInEditor.value
        _showCaptionsInEditor.value = nextShow
        val nextSettings = _editorSettings.value.copy(burnCaptions = nextShow)
        _editorSettings.value = nextSettings
        persistEditorStylingPresetAsync(settingsOverride = nextSettings)
    }

    fun toggleEditorMuteOriginal() {
        val nextMute = !_muteOriginalVideoAudio.value
        _muteOriginalVideoAudio.value = nextMute
        val nextSettings = _editorSettings.value.copy(includeOriginalAudio = !nextMute)
        _editorSettings.value = nextSettings
        persistEditorStylingPresetAsync(settingsOverride = nextSettings)
    }

    fun setEditorAspectMode(mode: EditorAspectMode) {
        _editorAspectMode.value = mode
        persistEditorStylingPresetAsync(aspectModeOverride = mode)
    }

    fun updateEditorExportSettings(settings: EditorExportSettings) {
        _editorSettings.value = settings
        _showCaptionsInEditor.value = settings.burnCaptions
        _muteOriginalVideoAudio.value = !settings.includeOriginalAudio
        persistEditorStylingPresetAsync(settingsOverride = settings)
    }

    fun toggleRemoveUnusedGaps(enabled: Boolean) {
        _editorSettings.update {
            it.copy(videoTransform = it.videoTransform.copy(removeUnusedGaps = enabled))
        }
        if (enabled) {
            val source = if (_untouchedTimelineClipsBackup.value.isNotEmpty()) {
                _untouchedTimelineClipsBackup.value
            } else {
                _timelineClips.value
            }
            if (source.isEmpty()) return
            if (_untouchedTimelineClipsBackup.value.isEmpty()) {
                _untouchedTimelineClipsBackup.value = source
            }
            _preTrimTimelineMs.value = source.sumOf { it.timelineDurationMs }.coerceAtLeast(1_000L)

            val mutedCount = source.count { it.isMuted || it.audioFilePath.isBlank() }
            val interClipGapCount = (if ((source.firstOrNull()?.sourceStartMs ?: 0L) > 500L) 1 else 0) +
                (1 until source.size).count { idx ->
                    (source[idx].sourceStartMs - source[idx - 1].sourceEndMs) > 500L
                }

            val voiced = source.filter { !it.isMuted && it.audioFilePath.isNotBlank() }
            val baseList = voiced.ifEmpty { source }
            var tailTrimCount = 0
            val tightened = baseList.mapIndexed { idx, clip ->
                val maxMatchedSourceMs = (clip.effectiveAudioDurationMs * 1.15f).toLong().coerceAtLeast(450L)
                val trimmedEndMs = if (clip.sourceDurationMs > maxMatchedSourceMs) {
                    tailTrimCount++
                    (clip.sourceStartMs + maxMatchedSourceMs).coerceIn(clip.sourceStartMs + 350L, clip.sourceEndMs)
                } else {
                    clip.sourceEndMs
                }
                val newSourceDur = (trimmedEndMs - clip.sourceStartMs).coerceAtLeast(350L)
                val newVideoSpeed = SubtitleTimelineSyncer.computeAutoSyncedVideoSpeed(
                    sourceDurationMs = newSourceDur,
                    effectiveAudioDurationMs = clip.effectiveAudioDurationMs
                )
                clip.copy(
                    orderIndex = idx + 1,
                    sourceEndMs = trimmedEndMs,
                    videoSpeed = newVideoSpeed
                )
            }

            _unusedGapTrimmedCount.value = (mutedCount + interClipGapCount + tailTrimCount).coerceAtLeast(
                if (tightened.size < source.size || tailTrimCount > 0) 1 else 0
            )
            _timelineClips.value = tightened
            persistSyncedSubtitlesFromCurrentClips(tightened)
        } else {
            val backup = _untouchedTimelineClipsBackup.value
            if (backup.isNotEmpty()) {
                _timelineClips.value = backup
                _untouchedTimelineClipsBackup.value = emptyList()
                _unusedGapTrimmedCount.value = 0
                _preTrimTimelineMs.value = 0L
                persistSyncedSubtitlesFromCurrentClips(backup)
            } else {
                _unusedGapTrimmedCount.value = 0
                _preTrimTimelineMs.value = 0L
            }
        }
    }

    fun setCustomLogoFromUri(uri: Uri) {
        viewModelScope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val logoDir = File(app.filesDir, "custom_logos").apply { mkdirs() }
                    val destFile = File(logoDir, "logo_${System.currentTimeMillis()}.png")
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    destFile.takeIf { it.exists() && it.length() > 0L }
                }.getOrNull()
            }
            if (savedFile != null) {
                var updatedSettings: EditorExportSettings? = null
                _editorSettings.update { cur ->
                    val next = cur.copy(
                        logoSettings = cur.logoSettings.copy(
                            enabled = true,
                            presetId = "custom",
                            customUriString = Uri.fromFile(savedFile).toString()
                        )
                    )
                    updatedSettings = next
                    next
                }
                updatedSettings?.let { persistEditorStylingPresetAsync(settingsOverride = it) }
            }
        }
    }

    private fun clearUnusedGapTrimState() {
        _untouchedTimelineClipsBackup.value = emptyList()
        _unusedGapTrimmedCount.value = 0
        _preTrimTimelineMs.value = 0L
        _editorSettings.update {
            if (it.videoTransform.removeUnusedGaps) {
                it.copy(videoTransform = it.videoTransform.copy(removeUnusedGaps = false))
            } else {
                it
            }
        }
    }

    private fun applyVoiceSpeedToClips(
        list: List<TimelineClip>,
        audioMap: Map<Int, GeneratedAudioClip>,
        persona: VoicePersona,
        snappedSpeed: Float
    ): List<TimelineClip> {
        if (list.isEmpty()) return list
        return list.map { clip ->
            val lineIdx = clip.id.removePrefix("clip_").substringBefore('_').toIntOrNull()
            val mappedAudio = lineIdx?.let { audioMap[it] }
            if (mappedAudio != null && mappedAudio.voicePersona == persona) {
                val effectiveAudioDur = (clip.audioDurationMs / snappedSpeed).toLong().coerceAtLeast(400L)
                val newVideoSpeed = SubtitleTimelineSyncer.computeAutoSyncedVideoSpeed(
                    sourceDurationMs = clip.sourceDurationMs,
                    effectiveAudioDurationMs = effectiveAudioDur
                )
                clip.copy(voiceSpeed = snappedSpeed, videoSpeed = newVideoSpeed)
            } else {
                clip
            }
        }
    }

    private fun applyVoiceLineToClips(
        list: List<TimelineClip>,
        index: Int,
        savedClip: GeneratedAudioClip
    ): Pair<List<TimelineClip>, Boolean> {
        if (list.isEmpty()) return list to false
        val prefix = "clip_${index}_"
        val matchingCount = list.count { it.id.startsWith(prefix) }
        if (matchingCount == 0) return list to false
        val perPartAudioDur = if (matchingCount <= 1) {
            savedClip.durationMs.coerceAtLeast(500L)
        } else {
            (savedClip.durationMs / matchingCount).coerceAtLeast(450L)
        }
        val syncedSpeed = savedClip.speed.coerceIn(0.5f, 2.0f)
        var matchedSoFar = 0
        val updated = list.map { clip ->
            if (clip.id.startsWith(prefix)) {
                val isLast = matchedSoFar == matchingCount - 1
                val partAudioStart = if (matchingCount <= 1) 0L else matchedSoFar * perPartAudioDur
                val partAudioDur = if (matchingCount <= 1) {
                    perPartAudioDur
                } else if (isLast) {
                    (savedClip.durationMs - partAudioStart).coerceAtLeast(450L)
                } else {
                    perPartAudioDur
                }
                matchedSoFar++
                val effectiveAudioDur = (partAudioDur / syncedSpeed).toLong().coerceAtLeast(400L)
                val newVideoSpeed = SubtitleTimelineSyncer.computeAutoSyncedVideoSpeed(
                    sourceDurationMs = clip.sourceDurationMs,
                    effectiveAudioDurationMs = effectiveAudioDur
                )
                clip.copy(
                    audioFilePath = savedClip.filePath,
                    audioDurationMs = partAudioDur,
                    voiceSpeed = syncedSpeed,
                    videoSpeed = newVideoSpeed,
                    isMuted = false,
                    audioStartMs = partAudioStart
                )
            } else {
                clip
            }
        }
        return updated to true
    }

    private fun syncTimelineClipForVoiceLine(index: Int, savedClip: GeneratedAudioClip) {
        var updatedAny = false
        _timelineClips.update { list ->
            val (updated, changed) = applyVoiceLineToClips(list, index, savedClip)
            if (changed) updatedAny = true
            updated
        }
        _untouchedTimelineClipsBackup.update { backup ->
            applyVoiceLineToClips(backup, index, savedClip).first
        }
        if (updatedAny) {
            persistSyncedSubtitlesFromCurrentClips()
        }
    }

    fun updateTimelineClip(
        clipId: String,
        newText: String,
        newVoiceSpeed: Float,
        newVideoSpeed: Float,
        isMuted: Boolean,
        newSourceStartMs: Long? = null,
        newSourceEndMs: Long? = null
    ) {
        val totalVideoMs = (_selectedVideo.value?.durationMs ?: Long.MAX_VALUE).coerceAtLeast(1_000L)
        _timelineClips.update { list ->
            list.map { clip ->
                if (clip.id == clipId) {
                    val startMs = (newSourceStartMs ?: clip.sourceStartMs)
                        .coerceIn(0L, (totalVideoMs - 350L).coerceAtLeast(0L))
                    val endMs = (newSourceEndMs ?: clip.sourceEndMs)
                        .coerceIn(startMs + 350L, totalVideoMs)
                    clip.copy(
                        text = newText.trim().ifBlank { clip.text },
                        voiceSpeed = newVoiceSpeed.coerceIn(0.5f, 2.0f),
                        videoSpeed = newVideoSpeed.coerceIn(
                            SubtitleTimelineSyncer.MIN_VIDEO_SPEED,
                            SubtitleTimelineSyncer.MAX_VIDEO_SPEED
                        ),
                        sourceStartMs = startMs,
                        sourceEndMs = endMs,
                        isMuted = isMuted
                    )
                } else {
                    clip
                }
            }
        }
        clearUnusedGapTrimState()
        persistSyncedSubtitlesFromCurrentClips()
    }

    fun splitTimelineClip(clipId: String) {
        clearUnusedGapTrimState()
        _timelineClips.update { list ->
            val idx = list.indexOfFirst { it.id == clipId }
            if (idx < 0) return@update list
            val target = list[idx]
            val midSource = target.sourceStartMs + ((target.sourceEndMs - target.sourceStartMs) / 2L)
            val halfAudioDur = (target.audioDurationMs / 2L).coerceAtLeast(450L)
            val secondAudioDur = (target.audioDurationMs - halfAudioDur).coerceAtLeast(450L)
            val effectiveHalfAudioDur = (halfAudioDur / target.voiceSpeed.coerceIn(0.5f, 2.0f)).toLong().coerceAtLeast(400L)
            val effectiveSecondAudioDur = (secondAudioDur / target.voiceSpeed.coerceIn(0.5f, 2.0f)).toLong().coerceAtLeast(400L)
            val words = target.text.trim().split(Regex("\\s+"))
            val (part1Text, part2Text) = if (words.size >= 2) {
                val midWord = words.size / 2
                words.take(midWord).joinToString(" ") to words.drop(midWord).joinToString(" ")
            } else {
                val midChar = (target.text.length / 2).coerceAtLeast(1)
                target.text.take(midChar) to target.text.drop(midChar).ifBlank { target.text }
            }

            val end1 = midSource.coerceAtLeast(target.sourceStartMs + 350L)
            val start2 = midSource.coerceAtMost((target.sourceEndMs - 350L).coerceAtLeast(target.sourceStartMs))
            val speed1 = SubtitleTimelineSyncer.computeAutoSyncedVideoSpeed(
                sourceDurationMs = (end1 - target.sourceStartMs).coerceAtLeast(350L),
                effectiveAudioDurationMs = effectiveHalfAudioDur
            )
            val speed2 = SubtitleTimelineSyncer.computeAutoSyncedVideoSpeed(
                sourceDurationMs = (target.sourceEndMs - start2).coerceAtLeast(350L),
                effectiveAudioDurationMs = effectiveSecondAudioDur
            )

            val firstHalf = target.copy(
                id = "${target.id}_a_${System.nanoTime()}",
                text = part1Text,
                audioDurationMs = halfAudioDur,
                sourceEndMs = end1,
                videoSpeed = speed1,
                isSplitChild = true,
                audioStartMs = target.audioStartMs
            )
            val secondHalf = target.copy(
                id = "${target.id}_b_${System.nanoTime()}",
                text = part2Text,
                audioDurationMs = secondAudioDur,
                sourceStartMs = start2,
                videoSpeed = speed2,
                isSplitChild = true,
                audioStartMs = target.audioStartMs + halfAudioDur
            )

            buildList {
                addAll(list.subList(0, idx))
                add(firstHalf)
                add(secondHalf)
                addAll(list.subList(idx + 1, list.size))
            }.mapIndexed { newPos, item -> item.copy(orderIndex = newPos + 1) }
        }
        persistSyncedSubtitlesFromCurrentClips()
    }

    fun removeTimelineClip(clipId: String) {
        clearUnusedGapTrimState()
        _timelineClips.update { list ->
            if (list.size <= 1) return@update list
            list.filterNot { it.id == clipId }
                .mapIndexed { newPos, item -> item.copy(orderIndex = newPos + 1) }
        }
        persistSyncedSubtitlesFromCurrentClips()
    }

    fun startMergedMp4Export() {
        if (_editorExportState.value is EditorExportState.Exporting) {
            _isExportModalMinimized.value = false
            return
        }
        val video = _selectedVideo.value ?: return
        val clips = _timelineClips.value
        if (clips.isEmpty()) return

        exportMp4Job?.cancel()
        exportMp4Job = viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val settings = _editorSettings.value.copy(
                burnCaptions = _showCaptionsInEditor.value,
                includeOriginalAudio = !_muteOriginalVideoAudio.value
            )
            val detailStr = "${settings.resolutionHeight}p MP4 · ${clips.size} clips · files/exported_videos/"
            _isExportModalMinimized.value = false
            _editorExportState.value = EditorExportState.Exporting(
                progressPercent = 1,
                elapsedSec = 0,
                detailText = detailStr,
                totalClips = clips.size
            )

            val tickerJob = launch {
                while (true) {
                    delay(1_000L)
                    val cur = _editorExportState.value
                    if (cur is EditorExportState.Exporting) {
                        val secs = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
                        _editorExportState.value = cur.copy(elapsedSec = secs)
                    } else {
                        break
                    }
                }
            }

            try {
                val result = media3Exporter.exportMergedMp4(
                    videoUriString = video.uriString,
                    clips = clips,
                    aspectMode = _editorAspectMode.value,
                    settings = settings,
                    onProgress = { pct ->
                        val secs = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
                        _editorExportState.value = EditorExportState.Exporting(
                            progressPercent = pct,
                            elapsedSec = secs,
                            detailText = detailStr,
                            totalClips = clips.size
                        )
                    }
                )
                tickerJob.cancel()
                result.onSuccess { file ->
                    val elapsedSec = ((System.currentTimeMillis() - startedAt) / 1000L).toInt().coerceAtLeast(1)
                    val thumbPath = MediaExportHelper.extractMp4Thumbnail(getApplication(), file)
                    val totalDurationMs = clips.sumOf { it.timelineDurationMs }.coerceAtLeast(1_000L)
                    val langFlag = when (_requestConfig.value.outputLanguage) {
                        RecapOutputLanguage.ENGLISH -> ExportLanguageFilter.ENGLISH
                        RecapOutputLanguage.BURMESE,
                        RecapOutputLanguage.BILINGUAL -> ExportLanguageFilter.BURMESE
                    }
                    val draftTitle = _activeRecap.value?.title?.ifBlank { video.displayName } ?: video.displayName
                    val scriptText = _activeRecap.value?.toPlainScript()
                        ?: clips.joinToString("\n") { it.text }

                    val savedVideo = recapRepository.saveExportedVideo(
                        ExportedVideo(
                            title = draftTitle,
                            filePath = file.absolutePath,
                            thumbnailPath = thumbPath,
                            languageFlag = langFlag,
                            durationMs = totalDurationMs,
                            fileSizeBytes = file.length(),
                            savedToGallery = false,
                            recapScript = scriptText
                        )
                    )
                    preferencesRepo.markHelpStepCompleted(HelpStepCategory.EXPORT)
                    _isExportModalMinimized.value = false
                    _editorExportState.value = EditorExportState.Completed(
                        exportedVideo = savedVideo,
                        elapsedSec = elapsedSec,
                        clipCount = clips.size
                    )
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    _isExportModalMinimized.value = false
                    _editorExportState.value = EditorExportState.Error(
                        err.localizedMessage ?: "MP4 export failed."
                    )
                }
            } finally {
                tickerJob.cancel()
            }
        }
    }

    fun minimizeExportModal() {
        _isExportModalMinimized.value = true
    }

    fun cancelMergedMp4Export() {
        exportMp4Job?.cancel()
        exportMp4Job = null
        _isExportModalMinimized.value = false
        _editorExportState.value = EditorExportState.Idle
    }

    fun completeExportAndOpenExportedTab(onNavigateToExported: () -> Unit) {
        _editorExportState.value = EditorExportState.Idle
        _isExportModalMinimized.value = false
        _showEditorRoom.value = false
        _showVideoStudioSheet.value = false
        onNavigateToExported()
    }

    fun clearExportState() {
        _isExportModalMinimized.value = false
        _editorExportState.value = EditorExportState.Idle
    }

    fun setExportFlagFilter(filter: ExportLanguageFilter) {
        _exportFlagFilter.value = filter
    }

    fun saveExportedVideoToGallery(
        video: ExportedVideo,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            val result = MediaExportHelper.saveMp4ToGallery(
                context = getApplication(),
                sourceFile = File(video.filePath),
                displayTitle = video.title
            )
            result.onSuccess {
                recapRepository.markExportedVideoSavedToGallery(video.id)
                onResult(true, null)
            }.onFailure { err ->
                onResult(false, err.localizedMessage ?: "Failed to save to Gallery.")
            }
        }
    }

    fun shareExportedVideo(
        video: ExportedVideo,
        onError: (String) -> Unit
    ) {
        MediaExportHelper.shareExportedMp4(
            context = getApplication(),
            file = File(video.filePath),
            shareTitle = video.title
        ).onFailure { err ->
            onError(err.localizedMessage ?: "Unable to share exported video.")
        }
    }

    fun deleteExportedVideo(video: ExportedVideo) {
        viewModelScope.launch {
            if (_fairUseTargetId.value == video.id) {
                dismissFairUseSheet()
            }
            recapRepository.deleteExportedVideo(video)
        }
    }

    fun openFairUseSheet(video: ExportedVideo) {
        _fairUseTargetId.value = video.id
        _fairUseError.value = null
        if (video.fairUse == null) {
            generateFairUseFor(video)
        }
    }

    fun regenerateFairUse() {
        val target = fairUseTargetVideo.value ?: return
        generateFairUseFor(target)
    }

    private fun generateFairUseFor(video: ExportedVideo) {
        viewModelScope.launch {
            _isGeneratingFairUse.value = true
            _fairUseError.value = null
            try {
                recapRepository.generateAndSaveFairUse(
                    video = video,
                    aiEngine = _requestConfig.value.aiEngine
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Fair Use generation failed", e)
                _fairUseError.value = e.localizedMessage ?: "Failed to generate Fair Use package."
            } finally {
                _isGeneratingFairUse.value = false
            }
        }
    }

    fun dismissFairUseSheet() {
        _fairUseTargetId.value = null
        _fairUseError.value = null
        _isGeneratingFairUse.value = false
    }

    fun clearStudioError() {
        if (_studioUiState.value is StudioUiState.Error) {
            _studioUiState.value = StudioUiState.Idle
        }
    }
}
