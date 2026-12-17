package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.ai.GeminiRecapService
import com.example.ai.GeminiTtsService
import com.example.ai.configureAppCheck
import com.example.data.local.AppDatabase
import com.example.data.local.toEntity
import com.example.data.model.AiEngineMode
import com.example.data.model.GeneratedAudioClip
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapRequestConfig
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.data.model.VideoIngestionMode
import com.example.data.model.VideoSelection
import com.example.data.model.VoicePersona
import com.example.ui.viewmodel.HmaViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiWorkflowAuditRobolectricTest {

    private lateinit var application: Application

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
    }

    private fun awaitCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    private fun sampleVideo(id: String, durationMs: Long = 60_000L): VideoSelection = VideoSelection(
        uriString = "file://${application.cacheDir.absolutePath}/$id.mp4",
        displayName = "$id.mp4",
        mimeType = "video/mp4",
        durationMs = durationMs,
        fileSizeBytes = 2_000_000L,
        thumbnail = null,
        filmstripFrames = emptyList(),
        ingestionMode = VideoIngestionMode.DIRECT_VIDEO
    )

    @Test
    fun `configureAppCheck commits debug token synchronously into persistenceKey store`() {
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val storeName = "com.google.firebase.appcheck.debug.store.$persistenceKey"
        val prefs = application.getSharedPreferences(storeName, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val launchIntent = Intent().apply {
            putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "debug-token-1234-abcd")
        }
        configureAppCheck(application, launchIntent)

        // Read back immediately without pumping background looper to verify synchronous commit()
        val stored = prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
        if (BuildConfig.DEBUG) {
            assertEquals("debug-token-1234-abcd", stored)
        }
    }

    @Test
    fun `chapter normalization transposes chapter-relative timestamps and preserves sourceTimecode`() {
        val service = GeminiRecapService()
        val chapterStartMs = 600_000L // 10:00
        val chapterEndMs = 1_200_000L // 20:00

        val relativeBeats = listOf(
            RecapBeat(
                timecode = "00:05 - 00:35",
                visualCue = "Hero enters vault",
                narration = "First beat inside chapter two.",
                sourceTimecode = "00:05 - 00:35"
            ),
            RecapBeat(
                timecode = "00:35 - 02:10",
                visualCue = "Alarm rings",
                narration = "Second beat inside chapter two.",
                sourceTimecode = "00:35 - 02:10"
            )
        )

        val normalizedBeats = service.normalizeChapterBeats(
            beats = relativeBeats,
            chapterStartMs = chapterStartMs,
            chapterEndMs = chapterEndMs
        )

        assertEquals("10:05 - 10:35", normalizedBeats[0].timecode)
        assertEquals("10:05 - 10:35", normalizedBeats[0].sourceTimecode)
        assertEquals("10:35 - 20:00", normalizedBeats[1].timecode)
        assertEquals("10:35 - 20:00", normalizedBeats[1].sourceTimecode)

        // Empty subtitles should derive directly from beat timecodes inside chapter bounds
        val derivedSubs = service.normalizeChapterSubtitles(
            rawSubs = emptyList(),
            fallbackBeats = normalizedBeats,
            chapterStartMs = chapterStartMs,
            chapterEndMs = chapterEndMs
        )
        assertEquals(2, derivedSubs.size)
        assertEquals(605_000L, derivedSubs[0].startMs)
        assertEquals(635_000L, derivedSubs[0].endMs)
        assertEquals(635_000L, derivedSubs[1].startMs)
        assertEquals(1_200_000L, derivedSubs[1].endMs)

        // Chapter-relative subtitle cues should also shift cleanly by chapterStartMs
        val shiftedSubs = service.normalizeChapterSubtitles(
            rawSubs = listOf(
                SubtitleCue(startMs = 5_000L, endMs = 35_000L, text = "Line 1"),
                SubtitleCue(startMs = 35_000L, endMs = 95_000L, text = "Line 2")
            ),
            fallbackBeats = normalizedBeats,
            chapterStartMs = chapterStartMs,
            chapterEndMs = chapterEndMs
        )
        assertEquals(605_000L, shiftedSubs[0].startMs)
        assertEquals(635_000L, shiftedSubs[0].endMs)
        assertEquals(635_000L, shiftedSubs[1].startMs)
        assertEquals(695_000L, shiftedSubs[1].endMs)
    }

    @Test
    fun `parseManualAiResponse rejects broken JSON and derives subtitles from beat timecodes when missing`() {
        val service = GeminiRecapService()
        val video = sampleVideo("manual_audit", durationMs = 60_000L)
        val config = RecapRequestConfig()

        val truncatedJson = """
            {
              "title": "Broken Export",
              "beats": [
                { "timecode": "00:00 - 00:15", "narration": "Cut off mid-stream"
        """.trimIndent()

        var rejectedBrokenJson = false
        try {
            service.parseManualAiResponse(truncatedJson, video, config)
        } catch (e: IllegalArgumentException) {
            rejectedBrokenJson = true
        }
        assertTrue("Truncated JSON should throw IllegalArgumentException instead of creating syntax voice lines", rejectedBrokenJson)

        val validJsonNoSubsTrailingComma = """
            ```json
            {
              "title": "Clean Trail Comma Recap",
              "openingHook": "Watch what happens next.",
              "beats": [
                {
                  "timecode": "00:00 - 00:12",
                  "visualCue": "Door opens",
                  "narration": "Line A."
                },
                {
                  "timecode": "00:12 - 00:50",
                  "visualCue": "Chase begins",
                  "narration": "Line B."
                },
              ],
            }
            ```
        """.trimIndent()

        val parsed = service.parseManualAiResponse(validJsonNoSubsTrailingComma, video, config)
        assertEquals(2, parsed.beats.size)
        assertEquals(2, parsed.subtitles.size)
        assertEquals(0L, parsed.subtitles[0].startMs)
        assertEquals(12_000L, parsed.subtitles[0].endMs)
        assertEquals(12_000L, parsed.subtitles[1].startMs)
        assertEquals(50_000L, parsed.subtitles[1].endMs)
    }

    @Test
    fun `recap JSON prompt round-trip preserves sourceTimecode anchors`() {
        val service = GeminiRecapService()
        val input = service.parseRecapJson(
            jsonString = """
                {
                  "title": "Round Trip",
                  "estimatedDuration": "1m",
                  "genreTags": ["Action"],
                  "openingHook": "Opening",
                  "beats": [
                    {
                      "timecode": "00:00 - 00:10",
                      "sourceTimecode": "01:15 - 01:25",
                      "visualCue": "Vault scene",
                      "narration": "They breach the vault."
                    }
                  ],
                  "subtitles": [
                    { "startMs": 0, "endMs": 10000, "text": "They breach the vault." }
                  ],
                  "closingCta": "Subscribe"
                }
            """.trimIndent(),
            videoName = "clip.mp4",
            videoUri = null,
            outputLanguage = RecapOutputLanguage.ENGLISH,
            tone = RecapTone.STORY_NARRATION,
            length = RecapLength.SHORT
        )

        assertEquals("01:15 - 01:25", input.beats.first().sourceTimecode)
        val reserialized = service.serializeRecapToPromptJson(input)
        val roundTripped = service.parseRecapJson(
            jsonString = reserialized,
            videoName = "clip.mp4",
            videoUri = null,
            outputLanguage = RecapOutputLanguage.ENGLISH,
            tone = RecapTone.STORY_NARRATION,
            length = RecapLength.SHORT
        )
        assertEquals("01:15 - 01:25", roundTripped.beats.first().sourceTimecode)
    }

    @Test
    fun `saveManualScriptEdits preserves matched voice durations in synced subtitles`() = runBlocking {
        val db = AppDatabase.getInstance(application)
        val dummyWav = File(application.cacheDir, "audit_voice_line.wav").apply {
            writeBytes(ByteArray(256) { 0x11 })
        }
        val videoFile = File(application.cacheDir, "voice_sync_video.mp4").apply {
            writeBytes(ByteArray(512) { 0x22 })
        }

        val viewModelStore = ViewModelStore()
        try {
            val clipDurationOne = 14_000L
            db.audioClipDao().insertClip(
                GeneratedAudioClip(
                    text = "Unchanged first line.",
                    voicePersona = VoicePersona.THIHA_FREE,
                    speed = 1.0f,
                    filePath = dummyWav.absolutePath,
                    durationMs = clipDurationOne
                ).toEntity()
            )

            val viewModel = ViewModelProvider(
                viewModelStore,
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return HmaViewModel(application) as T
                    }
                }
            )[HmaViewModel::class.java]
            awaitCondition { viewModel.isStartupReady.value }

            val video = sampleVideo("voice_sync_video", durationMs = 60_000L)
            viewModel.applyNewVideoSelection(video)

            val initialJson = """
                {
                  "title": "Sync Audit",
                  "openingHook": "Opening hook",
                  "beats": [
                    { "timecode": "00:00 - 00:14", "visualCue": "Scene 1", "narration": "Unchanged first line." },
                    { "timecode": "00:14 - 00:40", "visualCue": "Scene 2", "narration": "Second line before edit." }
                  ],
                  "subtitles": [
                    { "startMs": 0, "endMs": 14000, "text": "Unchanged first line." },
                    { "startMs": 14000, "endMs": 40000, "text": "Second line before edit." }
                  ]
                }
            """.trimIndent()

            var imported = 0
            viewModel.importManualAiAnswer(
                rawText = initialJson,
                onImported = { imported = it },
                onEmptyOrError = { }
            )
            awaitCondition { imported == 2 && viewModel.activeRecap.value != null }
            val savedRecap = viewModel.activeRecap.value!!

            // Restore saved audio clips from Room so lineAudioMap[0] is populated for the active recap
            val restored = viewModel.restoreSavedVoiceClipsForRecap(savedRecap)
            assertTrue(restored.containsKey(0))
            assertTrue(viewModel.batchVoiceState.value.lineAudioMap.containsKey(0))
            val expectedDurationMs = (clipDurationOne / (viewModel.voiceSpeedMap.value[VoicePersona.THIHA_FREE] ?: 1.15f)).toLong()

            viewModel.saveManualScriptEdits(
                openingHook = "Opening hook",
                scriptBody = "Unchanged first line.\nRewritten shorter ending."
            )
            awaitCondition {
                viewModel.activeRecap.value?.beats?.getOrNull(1)?.narration == "Rewritten shorter ending."
            }

            val updatedSubs = viewModel.activeRecap.value!!.subtitles
            assertEquals(2, updatedSubs.size)
            // First subtitle should stay anchored to speed-adjusted voice clip duration (~12,173ms) rather than resetting to 30,000ms uniform split
            assertEquals(0L, updatedSubs[0].startMs)
            assertEquals(expectedDurationMs, updatedSubs[0].endMs)
            assertNotEquals(30_000L, updatedSubs[0].endMs)
        } finally {
            viewModelStore.clear()
            dummyWav.delete()
            videoFile.delete()
        }
    }

    @Test
    fun `tts transient classification and cache paths isolate personas and engines`() {
        val ttsService = GeminiTtsService(application)

        assertTrue(ttsService.isTransientTtsFailure(IOException("Socket reset")))
        assertFalse(ttsService.isTransientTtsFailure(IllegalArgumentException("Bad API key 403")))
        assertTrue(ttsService.isNetworkOrOfflineError(RuntimeException("network unavailable")))
        assertTrue(ttsService.isQuotaExceededError(RuntimeException("HTTP 429 Too Many Requests")))
        assertFalse(ttsService.isQuotaExceededError(IllegalArgumentException("Bad API key 403")))

        val thihaHmaCache = ttsService.resolveHdCacheFile(
            engineMode = AiEngineMode.HMA_AI,
            persona = VoicePersona.THIHA_FREE,
            conditionedText = "မင်္ဂလာပါ"
        )
        val thihaGeminiCache = ttsService.resolveHdCacheFile(
            engineMode = AiEngineMode.GEMINI_AI,
            persona = VoicePersona.THIHA_FREE,
            conditionedText = "မင်္ဂလာပါ"
        )
        val nilarHmaCache = ttsService.resolveHdCacheFile(
            engineMode = AiEngineMode.HMA_AI,
            persona = VoicePersona.NILAR_FREE,
            conditionedText = "မင်္ဂလာပါ"
        )

        assertNotEquals(thihaHmaCache.name, thihaGeminiCache.name)
        assertNotEquals(thihaHmaCache.name, nilarHmaCache.name)
        assertNotNull(thihaHmaCache.parentFile)
    }
}
