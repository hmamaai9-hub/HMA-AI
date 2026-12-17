package com.example

import android.app.Application
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.ai.ChapterKeyframeBatch
import com.example.ai.GeminiRecapService
import com.example.ai.RecapModelRequest
import com.example.ai.RecapModelSlot
import com.example.ai.RecapTransport
import com.example.ai.VideoPayload
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.DetectedSpeakerRoster
import com.example.data.model.ExportLanguageFilter
import com.example.data.model.ExternalSubtitleFormat
import com.example.data.model.ExternalSubtitleTrack
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapRequestConfig
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.data.model.VideoIngestionMode
import com.example.data.model.VideoSelection
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeminiScriptAndHmaEngineE2eTest {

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

    private fun testVideo(
        name: String = "vault_heist.mp4",
        durationMs: Long = 90_000L,
        mode: VideoIngestionMode = VideoIngestionMode.KEYFRAME_SEQUENCE
    ): VideoSelection = VideoSelection(
        uriString = "file:///tmp/$name",
        displayName = name,
        mimeType = "video/mp4",
        durationMs = durationMs,
        fileSizeBytes = 4_000_000L,
        thumbnail = null,
        filmstripFrames = emptyList(),
        ingestionMode = mode
    )

    private fun dummyFrame(): Bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)

    @Test
    fun `HMA_AI and GEMINI_AI engines route to distinct slots directives and stream progress`() = runBlocking {
        val capturedRequests = mutableListOf<RecapModelRequest>()
        val progressParts = mutableListOf<Int>()

        val transport = RecapTransport { request, onChunk ->
            capturedRequests.add(request)
            val json = """
                {
                  "title": "မြို့တော်လျှို့ဝှက်ချက်",
                  "estimatedDuration": "1m 30s",
                  "genreTags": ["Thriller", "Drama"],
                  "openingHook": "မထင်မှတ်ထားတဲ့ ညသန်းခေါင် ဖြစ်ရပ်တစ်ခု...",
                  "beats": [
                    { "timecode": "00:00 - 00:30", "visualCue": "Rainy alley", "narration": "ပထမဆုံး မိုးရွာညမှာ စတင်ခဲ့ပါတယ်။" },
                    { "timecode": "00:30 - 01:00", "visualCue": "Hidden door", "narration": "လျှို့ဝှက်တံခါးနောက်ကွယ်မှာ အမှန်တရားရှိနေတယ်။" },
                    { "timecode": "01:00 - 01:30", "visualCue": "Final standoff", "narration": "နောက်ဆုံးမှာတော့ အားလုံးရှင်းလင်းသွားပါတော့တယ်။" }
                  ],
                  "subtitles": [
                    { "startMs": 0, "endMs": 30000, "text": "ပထမဆုံး မိုးရွာညမှာ စတင်ခဲ့ပါတယ်။" },
                    { "startMs": 30000, "endMs": 60000, "text": "လျှို့ဝှက်တံခါးနောက်ကွယ်မှာ အမှန်တရားရှိနေတယ်။" },
                    { "startMs": 60000, "endMs": 90000, "text": "နောက်ဆုံးမှာတော့ အားလုံးရှင်းလင်းသွားပါတော့တယ်။" }
                  ],
                  "closingCta": "Subscribe လုပ်ထားပါ"
                }
            """.trimIndent()
            // Stream in chunks splitting each beat cleanly so completedParts increments progressively
            val step = (json.length / 4).coerceAtLeast(1)
            var idx = 0
            while (idx < json.length) {
                val end = (idx + step).coerceAtMost(json.length)
                onChunk(json.substring(idx, end))
                idx = end
            }
            json
        }

        val service = GeminiRecapService(testTransport = transport)
        val payload = VideoPayload.KeyframeSequence(
            frames = listOf("00:05" to dummyFrame(), "00:45" to dummyFrame(), "01:20" to dummyFrame())
        )
        val video = testVideo()

        val hmaRecap = service.generateRecap(
            video = video,
            payload = payload,
            config = RecapRequestConfig(aiEngine = AiEngineMode.HMA_AI, length = RecapLength.SHORT),
            onStatusProgress = { _, parts, _, _ -> progressParts.add(parts) }
        )

        val geminiRecap = service.generateRecap(
            video = video,
            payload = payload,
            config = RecapRequestConfig(aiEngine = AiEngineMode.GEMINI_AI, length = RecapLength.SHORT),
            onStatusProgress = { _, _, _, _ -> }
        )

        assertEquals(2, capturedRequests.size)
        assertEquals(RecapModelSlot.HMA_PRIMARY, capturedRequests[0].slot)
        assertEquals("gemini-4-hydrogen", capturedRequests[0].modelName)
        assertTrue(capturedRequests[0].promptSummary.contains("Engine Profile (HMA AI)"))
        assertEquals(listOf("00:05", "00:45", "01:20"), capturedRequests[0].keyframeLabels)
        assertFalse(capturedRequests[0].hasDirectMedia)

        assertEquals(RecapModelSlot.GEMINI_PRIMARY, capturedRequests[1].slot)
        assertEquals("gemini-4-hydrogen", capturedRequests[1].modelName)
        assertTrue(capturedRequests[1].promptSummary.contains("Engine Profile (Gemini AI)"))

        assertEquals(3, hmaRecap.beats.size)
        assertEquals(3, hmaRecap.subtitles.size)
        assertTrue("Expected progressive streaming beat updates, saw $progressParts", progressParts.any { it >= 1 } && progressParts.last() == 3)
        assertEquals("မြို့တော်လျှို့ဝှက်ချက်", geminiRecap.title)
    }

    @Test
    fun `DirectBytes payload sets direct media flag and normalizes beats and subtitles`() = runBlocking {
        var recordedRequest: RecapModelRequest? = null
        val transport = RecapTransport { request, onChunk ->
            recordedRequest = request
            val json = """
                {
                  "title": "Direct Clip Recap",
                  "estimatedDuration": "0m 45s",
                  "genreTags": ["Action"],
                  "openingHook": "",
                  "beats": [
                    { "timecode": "00:00 - 00:20", "visualCue": "Intro", "narration": "Opening line from video." },
                    { "timecode": "00:20 - 00:45", "visualCue": "Outro", "narration": "Ending line from video." }
                  ],
                  "subtitles": [],
                  "closingCta": "Follow for part 2"
                }
            """.trimIndent()
            onChunk(json)
            json
        }

        val service = GeminiRecapService(testTransport = transport)
        val recap = service.generateRecap(
            video = testVideo(name = "direct.mp4", durationMs = 45_000L, mode = VideoIngestionMode.DIRECT_VIDEO),
            payload = VideoPayload.DirectBytes(bytes = byteArrayOf(1, 2, 3, 4), mimeType = "video/mp4"),
            config = RecapRequestConfig(aiEngine = AiEngineMode.HMA_AI, outputLanguage = RecapOutputLanguage.ENGLISH),
            onStatusProgress = { _, _, _, _ -> }
        )

        assertTrue(recordedRequest?.hasDirectMedia == true)
        assertEquals("Opening line from video.", recap.openingHook)
        assertEquals(2, recap.beats.size)
        assertEquals(2, recap.subtitles.size)
        assertEquals(0L, recap.subtitles[0].startMs)
        assertEquals(20_000L, recap.subtitles[0].endMs)
        assertEquals(20_000L, recap.subtitles[1].startMs)
        assertEquals(45_000L, recap.subtitles[1].endMs)
    }

    @Test
    fun `primary timeout automatically recovers via fallback model while non-transient 403 propagates`() = runBlocking {
        val slotsCalled = mutableListOf<RecapModelSlot>()
        val timeoutThenRecoverTransport = RecapTransport { request, onChunk ->
            slotsCalled.add(request.slot)
            if (request.slot == RecapModelSlot.HMA_PRIMARY) {
                delay(400L) // exceeds primaryTimeoutMs = 120L
            }
            val json = """
                {
                  "title": "Fallback Success",
                  "openingHook": "Recovered hook",
                  "beats": [
                    { "timecode": "00:00 - 00:30", "visualCue": "Cut 1", "narration": "Recovered via flash-lite." }
                  ],
                  "subtitles": [
                    { "startMs": 0, "endMs": 30000, "text": "Recovered via flash-lite." }
                  ],
                  "closingCta": "Done"
                }
            """.trimIndent()
            onChunk(json)
            json
        }

        val service = GeminiRecapService(
            testTransport = timeoutThenRecoverTransport,
            primaryTimeoutMs = 120L,
            fallbackTimeoutMs = 2_000L
        )
        val recap = service.generateRecap(
            video = testVideo(durationMs = 30_000L),
            payload = VideoPayload.DirectBytes(byteArrayOf(9, 8), "video/mp4"),
            config = RecapRequestConfig(aiEngine = AiEngineMode.HMA_AI),
            onStatusProgress = { _, _, _, _ -> }
        )

        assertEquals(listOf(RecapModelSlot.HMA_PRIMARY, RecapModelSlot.HMA_FALLBACK), slotsCalled)
        assertEquals("Fallback Success", recap.title)

        // Now verify IOException fallback on GEMINI_AI
        val ioFallbackSlots = mutableListOf<RecapModelSlot>()
        val ioService = GeminiRecapService(
            testTransport = RecapTransport { request, onChunk ->
                ioFallbackSlots.add(request.slot)
                if (request.slot == RecapModelSlot.GEMINI_PRIMARY) {
                    throw IOException("HTTP 503 backend overloaded")
                }
                val json = """
                    {
                      "title": "IO Recovered",
                      "openingHook": "Hook",
                      "beats": [{ "timecode": "00:00 - 00:20", "visualCue": "V", "narration": "Line" }],
                      "subtitles": [{ "startMs": 0, "endMs": 20000, "text": "Line" }],
                      "closingCta": ""
                    }
                """.trimIndent()
                onChunk(json)
                json
            }
        )
        val ioRecap = ioService.generateRecap(
            video = testVideo(durationMs = 20_000L),
            payload = VideoPayload.DirectBytes(byteArrayOf(1), "video/mp4"),
            config = RecapRequestConfig(aiEngine = AiEngineMode.GEMINI_AI),
            onStatusProgress = { _, _, _, _ -> }
        )
        assertEquals(listOf(RecapModelSlot.GEMINI_PRIMARY, RecapModelSlot.GEMINI_FALLBACK), ioFallbackSlots)
        assertEquals("IO Recovered", ioRecap.title)

        // Verify non-transient 403 / AppCheck error stops immediately without calling fallback
        val fatalSlots = mutableListOf<RecapModelSlot>()
        val fatalService = GeminiRecapService(
            testTransport = RecapTransport { request, _ ->
                fatalSlots.add(request.slot)
                throw IllegalStateException("HTTP 403 App Check token rejected")
            }
        )
        var threwFatal = false
        try {
            fatalService.generateRecap(
                video = testVideo(durationMs = 20_000L),
                payload = VideoPayload.DirectBytes(byteArrayOf(1), "video/mp4"),
                config = RecapRequestConfig(aiEngine = AiEngineMode.HMA_AI),
                onStatusProgress = { _, _, _, _ -> }
            )
        } catch (e: IllegalStateException) {
            threwFatal = e.message?.contains("403") == true
        }
        assertTrue("Expected 403 App Check failure to propagate cleanly", threwFatal)
        assertEquals(listOf(RecapModelSlot.HMA_PRIMARY), fatalSlots)
    }

    @Test
    fun `chaptered sequence windows external subtitles carries continuity and shifts relative timecodes`() = runBlocking {
        val promptsByChapter = mutableListOf<String>()
        val transport = RecapTransport { request, onChunk ->
            promptsByChapter.add(request.promptSummary)
            val isChapterOne = request.promptSummary.contains("Chapter 1 of 2")
            val json = if (isChapterOne) {
                """
                    {
                      "title": "Long Cinema Epic",
                      "genreTags": ["Mystery"],
                      "openingHook": "In chapter one the detective arrives.",
                      "beats": [
                        { "timecode": "00:00 - 05:00", "visualCue": "Train station", "narration": "Chapter 1 beat one happens." },
                        { "timecode": "05:00 - 10:00", "visualCue": "Police office", "narration": "Detective finds the encrypted key." }
                      ],
                      "subtitles": [
                        { "startMs": 0, "endMs": 300000, "text": "Chapter 1 beat one happens." },
                        { "startMs": 300000, "endMs": 600000, "text": "Detective finds the encrypted key." }
                      ],
                      "closingCta": "Continue to chapter 2"
                    }
                """.trimIndent()
            } else {
                // Deliberately return chapter-relative timecodes (00:10 - 00:50) to verify transposition
                """
                    {
                      "title": "Ignored Ch2 Title",
                      "genreTags": ["Suspense"],
                      "openingHook": "Bridge",
                      "beats": [
                        { "timecode": "00:10 - 00:50", "visualCue": "Vault door", "narration": "Chapter 2 unlocks the secret vault." }
                      ],
                      "subtitles": [
                        { "startMs": 10000, "endMs": 50000, "text": "Chapter 2 unlocks the secret vault." }
                      ],
                      "closingCta": "Final Subscribe CTA"
                    }
                """.trimIndent()
            }
            onChunk(json)
            json
        }

        val service = GeminiRecapService(testTransport = transport)
        val chapters = listOf(
            ChapterKeyframeBatch(
                chapterIndex = 1,
                totalChapters = 2,
                startMs = 0L,
                endMs = 600_000L,
                targetBeats = 2,
                frames = listOf("01:00" to dummyFrame(), "08:00" to dummyFrame())
            ),
            ChapterKeyframeBatch(
                chapterIndex = 2,
                totalChapters = 2,
                startMs = 600_000L,
                endMs = 1_200_000L,
                targetBeats = 1,
                frames = listOf("12:00" to dummyFrame())
            )
        )
        val subtitleTrack = ExternalSubtitleTrack(
            fileName = "movie.srt",
            format = ExternalSubtitleFormat.SRT,
            cues = listOf(
                SubtitleCue(startMs = 15_000L, endMs = 20_000L, text = "First act clue at station"),
                SubtitleCue(startMs = 700_000L, endMs = 710_000L, text = "Open vault code 4421")
            )
        )
        val roster = DetectedSpeakerRoster(voiceCount = 2, characterSummary = "V1 = Detective; V2 = Guard")

        val recap = service.generateRecap(
            video = testVideo(name = "epic.mp4", durationMs = 1_200_000L),
            payload = VideoPayload.ChapteredSequence(chapters),
            config = RecapRequestConfig(
                aiEngine = AiEngineMode.HMA_AI,
                outputLanguage = RecapOutputLanguage.ENGLISH,
                length = RecapLength.LONG_MOVIE
            ),
            externalSubtitleTrack = subtitleTrack,
            speakerRoster = roster,
            onStatusProgress = { _, _, _, _ -> }
        )

        assertEquals(2, promptsByChapter.size)
        // Chapter 1 gets cue 1, Chapter 2 gets cue 2 + continuity summary from Chapter 1
        assertTrue(promptsByChapter[0].contains("First act clue at station"))
        assertFalse(promptsByChapter[0].contains("Open vault code 4421"))
        assertTrue(promptsByChapter[1].contains("Open vault code 4421"))
        assertTrue(promptsByChapter[1].contains("Detective finds the encrypted key."))
        assertTrue(promptsByChapter[1].contains("V1 = Detective; V2 = Guard"))

        assertEquals("Long Cinema Epic", recap.title)
        assertEquals("In chapter one the detective arrives.", recap.openingHook)
        assertEquals("Final Subscribe CTA", recap.closingCta)
        assertEquals(3, recap.beats.size)
        assertEquals("10:10 - 20:00", recap.beats[2].timecode)
        assertEquals("10:10 - 20:00", recap.beats[2].sourceTimecode)
        assertEquals(610_000L, recap.subtitles[2].startMs)
        assertEquals(650_000L, recap.subtitles[2].endMs)
    }

    @Test
    fun `refineRecap fairUsePackage and speakerRoster execute cleanly with fallbacks`() = runBlocking {
        val recorded = mutableListOf<RecapModelRequest>()
        val transport = RecapTransport { request, onChunk ->
            recorded.add(request)
            when (request.slot) {
                RecapModelSlot.HMA_PRIMARY -> throw IOException("Temporary socket reset")
                RecapModelSlot.HMA_FALLBACK -> {
                    val refined = """
                        {
                          "title": "Refined Vault Story",
                          "estimatedDuration": "1m 10s",
                          "genreTags": ["Action", "Thriller"],
                          "openingHook": "Sharper opening hook!",
                          "beats": [
                            { "timecode": "00:00 - 00:25", "visualCue": "Gate", "narration": "First line unchanged." },
                            { "timecode": "00:25 - 00:55", "visualCue": "Escape", "narration": "Second line tightened for pacing." }
                          ],
                          "subtitles": [
                            { "startMs": 0, "endMs": 25000, "text": "First line unchanged." },
                            { "startMs": 25000, "endMs": 55000, "text": "Second line tightened for pacing." }
                          ],
                          "closingCta": "Like and share"
                        }
                    """.trimIndent()
                    onChunk(refined)
                    refined
                }
                RecapModelSlot.FAIR_USE_PRIMARY -> {
                    val pack = """
                        {
                          "transformedTitle": "ဗီဒီယို သုံးသပ်ချက် အထူး",
                          "hashtags": ["#movierecap", "#fairuse", "#burmeserecap"],
                          "descriptionHook": "Transformative Burmese commentary and analysis.",
                          "disclaimerText": "Section 107 Fair Use transformative commentary."
                        }
                    """.trimIndent()
                    onChunk(pack)
                    pack
                }
                RecapModelSlot.SPEAKER_ROSTER -> {
                    """{"voiceCount": 2, "characterSummary": "V1 = Thiha; V2 = Nilar"}"""
                }
                else -> error("Unexpected slot ${request.slot}")
            }
        }

        val service = GeminiRecapService(testTransport = transport)
        val initialRecap = service.parseRecapJson(
            jsonString = """
                {
                  "title": "Draft",
                  "openingHook": "Draft hook",
                  "beats": [
                    { "timecode": "00:00 - 00:25", "sourceTimecode": "01:05 - 01:30", "visualCue": "Gate", "narration": "First line unchanged." },
                    { "timecode": "00:25 - 00:55", "sourceTimecode": "01:30 - 02:00", "visualCue": "Escape", "narration": "Old second line." }
                  ],
                  "subtitles": [
                    { "startMs": 0, "endMs": 25000, "text": "First line unchanged." },
                    { "startMs": 25000, "endMs": 55000, "text": "Old second line." }
                  ],
                  "closingCta": "Bye"
                }
            """.trimIndent(),
            videoName = "vault.mp4",
            videoUri = null,
            outputLanguage = RecapOutputLanguage.ENGLISH,
            tone = RecapTone.STORY_NARRATION,
            length = RecapLength.SHORT
        ).copy(createdAt = 1_700_000_000_000L)

        val refined = service.refineRecap(
            current = initialRecap,
            instruction = "Tighten the second line",
            aiEngine = AiEngineMode.HMA_AI,
            onStatusProgress = {}
        )
        assertEquals(1_700_000_000_000L, refined.createdAt)
        assertEquals("01:05 - 01:30", refined.beats[0].sourceTimecode)
        assertEquals("Second line tightened for pacing.", refined.beats[1].narration)

        val fairUse = service.generateFairUsePackage(
            title = refined.title,
            recapScript = refined.toPlainScript(),
            languageFlag = ExportLanguageFilter.BURMESE,
            aiEngine = AiEngineMode.HMA_AI
        )
        assertEquals("ဗီဒီယို သုံးသပ်ချက် အထူး", fairUse.transformedTitle)
        assertEquals(3, fairUse.hashtags.size)
        assertTrue(fairUse.disclaimerText.contains("Section 107"))

        val subtitleTrack = ExternalSubtitleTrack(
            fileName = "dialog.srt",
            format = ExternalSubtitleFormat.SRT,
            cues = listOf(
                SubtitleCue(0L, 2_000L, "[Thiha]: Ready?"),
                SubtitleCue(2_000L, 4_000L, "[Nilar]: Let's go.")
            )
        )
        val roster = service.analyzeSpeakerRoster(
            video = testVideo(),
            quickFrames = listOf("00:01" to dummyFrame()),
            externalSubtitleTrack = subtitleTrack,
            uiLanguage = AppUiLanguage.BURMESE,
            aiEngine = AiEngineMode.HMA_AI
        )
        assertEquals(2, roster.voiceCount)
        assertEquals("V1 = Thiha; V2 = Nilar", roster.characterSummary)

        // Verify subtitle speaker hint fallback when SPEAKER_ROSTER throws IOException
        val failingRosterService = GeminiRecapService(
            testTransport = RecapTransport { _, _ -> throw IOException("Network offline") }
        )
        val fallbackRoster = failingRosterService.analyzeSpeakerRoster(
            video = testVideo(),
            quickFrames = listOf("00:01" to dummyFrame()),
            externalSubtitleTrack = subtitleTrack,
            uiLanguage = AppUiLanguage.ENGLISH,
            aiEngine = AiEngineMode.GEMINI_AI
        )
        assertEquals(2, fallbackRoster.voiceCount)
        assertTrue(fallbackRoster.characterSummary.contains("Thiha"))
    }
}
