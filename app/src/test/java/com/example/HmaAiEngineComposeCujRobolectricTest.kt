package com.example

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.ai.DecodedMonoAudio
import com.example.ai.GeminiRecapService
import com.example.ai.GeminiTtsService
import com.example.ai.RecapModelSlot
import com.example.ai.RecapTransport
import com.example.ai.TtsBackendDelegate
import com.example.ai.VideoPayload
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.VideoIngestionMode
import com.example.data.model.VideoSelection
import com.example.data.model.VideoStudioTab
import com.example.data.model.VoicePersona
import com.example.ui.components.StudioVoicesTabContent
import com.example.ui.i18n.studioStrings
import com.example.ui.screens.AudioStudioScreen
import com.example.ui.screens.EngineSettingsScreen
import com.example.ui.theme.HmaAiTheme
import com.example.ui.viewmodel.HmaViewModel
import com.example.ui.viewmodel.StudioUiState
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HmaAiEngineComposeCujRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var application: Application
    private var activeViewModelStore: ViewModelStore? = null

    @Before
    fun setup() {
        application = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(application).isEmpty()) {
            FirebaseApp.initializeApp(
                application,
                FirebaseOptions.Builder()
                    .setApplicationId("1:123456789012:android:abcdef123456")
                    .setApiKey("AIzaSyDummyTestKeyForRobolectric123456")
                    .setProjectId("hma-test-project")
                    .build()
            )
        }
        File(application.cacheDir, "hd_tts_cache").deleteRecursively()
        File(application.filesDir, "audio_clips").deleteRecursively()
    }

    @After
    fun tearDown() {
        activeViewModelStore?.clear()
        activeViewModelStore = null
    }

    private fun awaitCondition(
        timeoutMs: Long = 8_000L,
        advanceCompose: Boolean = true,
        predicate: () -> Boolean
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(50L, java.util.concurrent.TimeUnit.MILLISECONDS)
            if (predicate()) {
                if (advanceCompose) {
                    composeTestRule.mainClock.advanceTimeBy(50L)
                    composeTestRule.waitForIdle()
                }
                return
            }
            Thread.sleep(15)
        }
        shadowOf(Looper.getMainLooper()).idleFor(100L, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    private fun syntheticSineSamples(sampleRate: Int = 24_000, durationMs: Int = 280): DoubleArray {
        val count = (sampleRate * durationMs) / 1000
        return DoubleArray(count) { i -> 0.32 * sin(2.0 * PI * 210.0 * i / sampleRate.toDouble()) }
    }

    private fun wavDurationFromHeader(file: File): Long {
        val bytes = file.readBytes()
        if (bytes.size <= 44) return 1_000L
        return ((bytes.size - 44L) * 1000L / 48_000L).coerceAtLeast(300L)
    }

    private fun createOfflineViewModel(
        recapTransport: RecapTransport = defaultRecapTransport(),
        ttsDelegate: TtsBackendDelegate = defaultTtsDelegate(failGeminiWithQuota = false)
    ): HmaViewModel {
        activeViewModelStore?.clear()
        val store = ViewModelStore()
        activeViewModelStore = store
        val geminiService = GeminiRecapService(testTransport = recapTransport)
        val ttsService = GeminiTtsService(
            context = application,
            backendOverride = ttsDelegate,
            durationReaderOverride = ::wavDurationFromHeader
        )
        val vm = ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HmaViewModel(
                        application = application,
                        ttsServiceOverride = ttsService,
                        geminiServiceOverride = geminiService,
                        payloadPreparerOverride = { _, _ ->
                            VideoPayload.KeyframeSequence(
                                frames = listOf(
                                    "00:05" to Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888),
                                    "00:25" to Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
                                )
                            )
                        }
                    ) as T
                }
            }
        )[HmaViewModel::class.java]
        awaitCondition { vm.isStartupReady.value }
        return vm
    }

    private fun defaultRecapTransport(): RecapTransport = RecapTransport { request, onChunk ->
        val reply = when (request.slot) {
            RecapModelSlot.SPEAKER_ROSTER ->
                """{"voiceCount": 2, "characterSummary": "V1 = Hero; V2 = Detective"}"""
            else -> {
                if (request.promptSummary.contains("Sharpen line two", ignoreCase = true)) {
                    """
                        {
                          "title": "HMA E2E Movie Recap",
                          "openingHook": "မထင်မှတ်ထားတဲ့ ဇာတ်ကွက်အစ...",
                          "beats": [
                            { "timecode": "00:00 - 00:20", "sourceTimecode": "00:00 - 00:20", "visualCue": "Intro", "narration": "First scene narration line." },
                            { "timecode": "00:20 - 00:40", "sourceTimecode": "00:20 - 00:40", "visualCue": "Twist", "narration": "Refined explosive twist reveal!" }
                          ],
                          "subtitles": [
                            { "startMs": 0, "endMs": 20000, "text": "First scene narration line." },
                            { "startMs": 20000, "endMs": 40000, "text": "Refined explosive twist reveal!" }
                          ],
                          "closingCta": "Subscribe"
                        }
                    """.trimIndent()
                } else {
                    """
                        {
                          "title": "HMA E2E Movie Recap",
                          "openingHook": "မထင်မှတ်ထားတဲ့ ဇာတ်ကွက်အစ...",
                          "beats": [
                            { "timecode": "00:00 - 00:20", "sourceTimecode": "00:00 - 00:20", "visualCue": "Intro", "narration": "First scene narration line." },
                            { "timecode": "00:20 - 00:40", "sourceTimecode": "00:20 - 00:40", "visualCue": "Twist", "narration": "Original second scene line." }
                          ],
                          "subtitles": [
                            { "startMs": 0, "endMs": 20000, "text": "First scene narration line." },
                            { "startMs": 20000, "endMs": 40000, "text": "Original second scene line." }
                          ],
                          "closingCta": "Subscribe"
                        }
                    """.trimIndent()
                }
            }
        }
        onChunk(reply)
        reply
    }

    private fun defaultTtsDelegate(failGeminiWithQuota: Boolean): TtsBackendDelegate =
        object : TtsBackendDelegate {
            override suspend fun synthesizeGeminiAudio(
                chunkText: String,
                prompt: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): Pair<ByteArray, String> {
                if (failGeminiWithQuota) {
                    throw RuntimeException("HTTP 429 Quota exceeded for Gemini TTS")
                }
                val samples = syntheticSineSamples()
                val bytes = ByteArray(samples.size * 2)
                val buf = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                samples.forEach { s -> buf.putShort((s * 32767.0).toInt().coerceIn(-32768, 32767).toShort()) }
                return bytes to "audio/L16;rate=24000"
            }

            override suspend fun synthesizeEdgeNeuralPcm(
                chunkText: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): DecodedMonoAudio = DecodedMonoAudio(syntheticSineSamples(), 24_000, hasDistinctGenderVoice = true)

            override suspend fun synthesizeBackupBurmesePcm(chunkText: String): DecodedMonoAudio =
                DecodedMonoAudio(syntheticSineSamples(), 24_000, hasDistinctGenderVoice = false)

            override suspend fun synthesizeOfflinePcm(chunkText: String, persona: VoicePersona): DecodedMonoAudio =
                DecodedMonoAudio(syntheticSineSamples(22_050), 22_050, hasDistinctGenderVoice = false)
        }

    private fun testVideo(name: String = "cuj_clip.mp4"): VideoSelection = VideoSelection(
        uriString = "file://${application.cacheDir.absolutePath}/$name",
        displayName = name,
        mimeType = "video/mp4",
        durationMs = 40_000L,
        fileSizeBytes = 1_500_000L,
        thumbnail = null,
        filmstripFrames = emptyList(),
        ingestionMode = VideoIngestionMode.KEYFRAME_SEQUENCE
    )

    @Test
    fun `EngineSettingsScreen toggles HMA and Gemini engines voice persona focus and language interactively`() {
        val viewModel = createOfflineViewModel()

        composeTestRule.setContent {
            val uiLanguage by viewModel.uiLanguage.collectAsStateWithLifecycle()
            val config by viewModel.requestConfig.collectAsStateWithLifecycle()
            val selectedVoice by viewModel.selectedVoicePersona.collectAsStateWithLifecycle()
            val voiceSpeedMap by viewModel.voiceSpeedMap.collectAsStateWithLifecycle()

            HmaAiTheme {
                EngineSettingsScreen(
                    uiLanguage = uiLanguage,
                    strings = studioStrings(uiLanguage),
                    config = config,
                    selectedVoice = selectedVoice,
                    voiceSpeedMap = voiceSpeedMap,
                    onSelectAiEngine = viewModel::setAiEngine,
                    onSelectVoicePersona = viewModel::selectVoicePersona,
                    onSelectVoiceSpeed = viewModel::selectPlaybackSpeedForVoice,
                    onSelectUiLanguage = viewModel::setUiLanguage,
                    onSelectOutputLanguage = viewModel::updateOutputLanguage,
                    onSelectTone = viewModel::updateTone,
                    onSelectLength = viewModel::updateLength,
                    onUpdateFocus = viewModel::updateCustomFocus
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("engine_card_gemini_ai").assertIsDisplayed().performClick()
        awaitCondition { viewModel.requestConfig.value.aiEngine == AiEngineMode.GEMINI_AI }

        composeTestRule.onNodeWithTag("engine_card_hma_ai").performClick()
        awaitCondition { viewModel.requestConfig.value.aiEngine == AiEngineMode.HMA_AI }

        composeTestRule.onNodeWithTag("engine_settings_list")
            .performScrollToNode(hasTestTag("engine_voice_hma_deep"))
        composeTestRule.onNodeWithTag("engine_voice_hma_deep").performClick()
        awaitCondition { viewModel.selectedVoicePersona.value == VoicePersona.HMA_DEEP }

        composeTestRule.onNodeWithTag("engine_settings_list")
            .performScrollToNode(hasTestTag("engine_voice_nilar_free"))
        composeTestRule.onNodeWithTag("engine_voice_nilar_free").performClick()
        awaitCondition { viewModel.selectedVoicePersona.value == VoicePersona.NILAR_FREE }

        composeTestRule.onNodeWithTag("engine_settings_list")
            .performScrollToNode(hasTestTag("ui_lang_en"))
        composeTestRule.onNodeWithTag("ui_lang_en").performClick()
        awaitCondition { viewModel.uiLanguage.value == AppUiLanguage.ENGLISH }

        composeTestRule.onNodeWithTag("engine_settings_list")
            .performScrollToNode(hasTestTag("director_focus_input"))
        composeTestRule.onNodeWithTag("director_focus_input").performTextInput("Highlight secret ending")
        awaitCondition { viewModel.requestConfig.value.customFocus == "Highlight secret ending" }
    }

    @Test
    fun `HmaViewModel E2E recap generation batch voice synthesis with 429 fallback and line preserving refine`() {
        val viewModel = createOfflineViewModel(
            ttsDelegate = defaultTtsDelegate(failGeminiWithQuota = true)
        )

        val srtFile = File(application.cacheDir, "cuj_subtitles.srt").apply {
            writeText(
                """
                1
                00:00:01,000 --> 00:00:04,000
                [Hero]: Stay alert!

                2
                00:00:21,000 --> 00:00:25,000
                [Detective]: We found the key.
                """.trimIndent()
            )
        }

        try {
            viewModel.selectVoicePersona(VoicePersona.HMA_DEEP)
            viewModel.importExternalSubtitle(Uri.fromFile(srtFile))
            awaitCondition { viewModel.externalSubtitleTrack.value?.cueCount == 2 }

            viewModel.applyNewVideoSelection(testVideo())
            viewModel.openVideoStudioSheet(VideoStudioTab.SCRIPT)
            awaitCondition {
                !viewModel.detectedSpeakerRoster.value.isAnalyzing &&
                    viewModel.detectedSpeakerRoster.value.voiceCount == 2
            }

            viewModel.generateRecap()
            awaitCondition {
                viewModel.studioUiState.value is StudioUiState.Success &&
                    viewModel.activeRecap.value != null
            }
            assertEquals(VideoStudioTab.VOICES, viewModel.videoStudioTab.value)
            assertEquals(2, viewModel.activeRecap.value!!.beats.size)

            // Batch voice generation starts on HMA_DEEP -> hits 429 -> falls back to THIHA_FREE & builds timeline -> advances to EDIT tab
            viewModel.generateAllVoiceLines()
            awaitCondition {
                !viewModel.batchVoiceState.value.isBatchRunning &&
                    viewModel.batchVoiceState.value.lineAudioMap.size == 2
            }
            assertEquals(VoicePersona.THIHA_FREE, viewModel.selectedVoicePersona.value)
            assertEquals(2, viewModel.timelineClips.value.size)
            assertEquals(VideoStudioTab.EDIT, viewModel.videoStudioTab.value)

            val firstLineClipPath = viewModel.batchVoiceState.value.lineAudioMap[0]!!.filePath

            // Refine script keeping beat 0 identical and changing beat 1 -> beat 0 audio must be preserved, beat 1 cleared
            viewModel.refineActiveRecap("Sharpen line two")
            awaitCondition {
                !viewModel.isRefining.value &&
                    viewModel.activeRecap.value?.beats?.getOrNull(1)?.narration == "Refined explosive twist reveal!"
            }
            val postRefineMap = viewModel.batchVoiceState.value.lineAudioMap
            assertEquals(firstLineClipPath, postRefineMap[0]?.filePath)
            assertFalse("Edited line 2 should require fresh voice synthesis", postRefineMap.containsKey(1))
        } finally {
            srtFile.delete()
        }
    }

    @Test
    fun `StudioVoicesTabContent and AudioStudioScreen Compose CUJs synthesize and update timeline`() {
        val viewModel = createOfflineViewModel()
        viewModel.applyNewVideoSelection(testVideo("compose_voices.mp4"))
        viewModel.openVideoStudioSheet(VideoStudioTab.VOICES)
        viewModel.generateRecap()
        awaitCondition { viewModel.activeRecap.value != null }

        composeTestRule.setContent {
            val uiLanguage by viewModel.uiLanguage.collectAsStateWithLifecycle()
            val selectedPersona by viewModel.selectedVoicePersona.collectAsStateWithLifecycle()
            val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
            val voiceSpeedMap by viewModel.voiceSpeedMap.collectAsStateWithLifecycle()
            val batchVoiceState by viewModel.batchVoiceState.collectAsStateWithLifecycle()
            val isExportingWav by viewModel.isExportingWav.collectAsStateWithLifecycle()
            val audioError by viewModel.audioError.collectAsStateWithLifecycle()
            val activeRecap by viewModel.activeRecap.collectAsStateWithLifecycle()
            val selectedVideo by viewModel.selectedVideo.collectAsStateWithLifecycle()
            val voiceLines = viewModel.getVoiceLinesForRecap(activeRecap)

            HmaAiTheme {
                StudioVoicesTabContent(
                    uiLanguage = uiLanguage,
                    strings = studioStrings(uiLanguage),
                    voiceLines = voiceLines,
                    videoDurationMs = selectedVideo?.durationMs ?: 40_000L,
                    selectedPersona = selectedPersona,
                    playbackSpeed = playbackSpeed,
                    voiceSpeedMap = voiceSpeedMap,
                    batchVoiceState = batchVoiceState,
                    isExportingWav = isExportingWav,
                    audioError = audioError,
                    onSelectPersona = viewModel::selectVoicePersona,
                    onSelectSpeed = viewModel::selectPlaybackSpeed,
                    onGenerateAllLines = viewModel::generateAllVoiceLines,
                    onGenerateSingleLine = viewModel::generateSingleVoiceLine,
                    onStopBatch = viewModel::stopBatchVoiceGeneration,
                    onResetAllLines = viewModel::resetAllVoiceLines,
                    onExportCombinedWav = {},
                    onUpdateVoiceLines = viewModel::updateScriptLinesFromVoicesEditor,
                    onRequestSample = { p, txt -> viewModel.getOrCreateVoiceSample(p, txt) },
                    onClearPreviewState = viewModel::clearPreviewPersonaState,
                    onGoToScriptTab = {},
                    onShowToast = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("voices_quick_nilar").assertIsDisplayed().performClick()
        awaitCondition { viewModel.selectedVoicePersona.value == VoicePersona.NILAR_FREE }

        composeTestRule.onNodeWithTag("voices_generate_all_button").assertIsDisplayed().performClick()
        awaitCondition {
            !viewModel.batchVoiceState.value.isBatchRunning &&
                viewModel.batchVoiceState.value.lineAudioMap.size == 2
        }
        composeTestRule.onNodeWithTag("voices_stitch_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_line_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_regenerate_line_1").performClick()
        awaitCondition {
            !viewModel.batchVoiceState.value.isBatchRunning &&
                viewModel.batchVoiceState.value.lineAudioMap.containsKey(0)
        }
    }

    @Test
    fun `AudioStudioScreen Compose CUJ synthesizes standalone Burmese voiceover and persists clip`() {
        val viewModel = createOfflineViewModel()

        // Render AudioStudioScreen and synthesize standalone Burmese narration
        composeTestRule.setContent {
            val uiLanguage by viewModel.uiLanguage.collectAsStateWithLifecycle()
            val audioTextInput by viewModel.audioTextInput.collectAsStateWithLifecycle()
            val selectedPersona by viewModel.selectedVoicePersona.collectAsStateWithLifecycle()
            val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
            val voiceSpeedMap by viewModel.voiceSpeedMap.collectAsStateWithLifecycle()
            val isGeneratingAudio by viewModel.isGeneratingAudio.collectAsStateWithLifecycle()
            val isExportingWav by viewModel.isExportingWav.collectAsStateWithLifecycle()
            val audioError by viewModel.audioError.collectAsStateWithLifecycle()
            val audioClips by viewModel.audioClips.collectAsStateWithLifecycle()
            val activeRecap by viewModel.activeRecap.collectAsStateWithLifecycle()
            val batchVoiceState by viewModel.batchVoiceState.collectAsStateWithLifecycle()

            HmaAiTheme {
                AudioStudioScreen(
                    uiLanguage = uiLanguage,
                    strings = studioStrings(uiLanguage),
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
                    useNavigationRail = false,
                    onAudioTextChange = viewModel::updateAudioTextInput,
                    onSelectPersona = viewModel::selectVoicePersona,
                    onSelectSpeed = viewModel::selectPlaybackSpeed,
                    onSelectSpeedForPersona = viewModel::selectPlaybackSpeedForVoice,
                    onGenerateAudio = viewModel::generateVoiceoverAudio,
                    onLoadRecapText = viewModel::loadActiveRecapIntoAudioInput,
                    onDeleteClip = viewModel::deleteAudioClip,
                    onExportWav = {},
                    onExportSrt = {},
                    onRequestSample = { p, txt -> viewModel.getOrCreateVoiceSample(p, txt) },
                    onClearPreviewState = viewModel::clearPreviewPersonaState,
                    onClearError = viewModel::clearAudioError,
                    onShowSnackbar = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        val initialClipCount = viewModel.audioClips.value.size
        composeTestRule.onNodeWithTag("audio_burmese_input")
            .performTextInput("မင်္ဂလာပါ စတူဒီယို အသံစမ်းသပ်ချက်")
        awaitCondition { viewModel.audioTextInput.value.isNotBlank() }

        composeTestRule.onNodeWithTag("generate_audio_button").performClick()
        awaitCondition {
            !viewModel.isGeneratingAudio.value &&
                viewModel.audioTextInput.value.isEmpty() &&
                viewModel.audioClips.value.size > initialClipCount
        }
        assertTrue(File(viewModel.audioClips.value.first().filePath).exists())
    }
}
