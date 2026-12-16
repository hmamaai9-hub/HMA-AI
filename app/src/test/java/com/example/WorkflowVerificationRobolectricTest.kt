package com.example

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.media.SocialVideoLinkResolver
import com.example.data.media.VideoLinkPlatform
import com.example.data.model.EditorAspectMode
import com.example.data.model.VideoIngestionMode
import com.example.data.model.VideoSelection
import com.example.data.model.VideoStudioTab
import com.example.data.model.VoicePersona
import com.example.ui.viewmodel.HmaViewModel
import com.example.ui.viewmodel.StudioUiState
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkflowVerificationRobolectricTest {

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

    private fun sampleVideo(
        id: String,
        name: String,
        durationMs: Long = 45_000L
    ): VideoSelection = VideoSelection(
        uriString = "file://${application.cacheDir.absolutePath}/$id.mp4",
        displayName = name,
        mimeType = "video/mp4",
        durationMs = durationMs,
        fileSizeBytes = 4_200_000L,
        thumbnail = null,
        filmstripFrames = emptyList(),
        ingestionMode = VideoIngestionMode.DIRECT_VIDEO
    )

    @Test
    fun `startup readiness completes and link input detects supported platforms`() = runBlocking {
        val viewModel = HmaViewModel(application)
        awaitCondition { viewModel.isStartupReady.value }
        assertTrue(viewModel.isStartupReady.value)

        val tiktokUrl = "https://www.tiktok.com/@creator/video/7400000001"
        viewModel.updateLinkInput(tiktokUrl)
        assertEquals(tiktokUrl, viewModel.linkInput.value)
        assertEquals(VideoLinkPlatform.TIKTOK, SocialVideoLinkResolver.detectPlatform(tiktokUrl))
        assertEquals(
            VideoLinkPlatform.FACEBOOK,
            SocialVideoLinkResolver.detectPlatform("https://www.facebook.com/watch/?v=1234567890")
        )
    }

    @Test
    fun `preAttached external subtitle survives first video selection and clears on switching videos`() = runBlocking {
        val viewModel = HmaViewModel(application)
        awaitCondition { viewModel.isStartupReady.value }

        val srtFile = File(application.cacheDir, "pre_attached_test.srt").apply {
            writeText(
                """
                1
                00:00:01,000 --> 00:00:04,000
                [Alex] Look at the signal tower ahead!

                2
                00:00:05,000 --> 00:00:08,500
                [Maya] We only have thirty seconds left.
                """.trimIndent()
            )
        }

        try {
            var noticeToast: String? = null
            viewModel.importExternalSubtitle(Uri.fromFile(srtFile)) { toast ->
                noticeToast = toast
            }

            awaitCondition { viewModel.externalSubtitleTrack.value != null && !viewModel.isImportingSubtitle.value }
            val importedTrack = viewModel.externalSubtitleTrack.value
            assertNotNull(importedTrack)
            assertEquals(2, importedTrack!!.cueCount)
            assertNotNull(noticeToast)
            assertEquals(2, viewModel.detectedSpeakerRoster.value.voiceCount)

            // First video selection when _selectedVideo == null should KEEP the pre-attached subtitle
            val firstVideo = sampleVideo("first_clip", "First_Clip.mp4")
            viewModel.applyNewVideoSelection(firstVideo)
            assertEquals(firstVideo, viewModel.selectedVideo.value)
            assertNotNull(viewModel.externalSubtitleTrack.value)
            assertEquals(2, viewModel.externalSubtitleTrack.value!!.cueCount)
            assertEquals(2, viewModel.detectedSpeakerRoster.value.voiceCount)

            // Switching to a second video while one is already loaded should reset the old subtitle
            val secondVideo = sampleVideo("second_clip", "Second_Clip.mp4")
            viewModel.applyNewVideoSelection(secondVideo)
            assertEquals(secondVideo, viewModel.selectedVideo.value)
            assertNull(viewModel.externalSubtitleTrack.value)
        } finally {
            srtFile.delete()
        }
    }

    @Test
    fun `manual script import, voice line edits, and SRT export work end to end`() = runBlocking {
        val viewModel = HmaViewModel(application)
        awaitCondition { viewModel.isStartupReady.value }

        val video = sampleVideo("action_scene", "Action_Scene.mp4", durationMs = 60_000L)
        viewModel.applyNewVideoSelection(video)

        viewModel.setManualMode(true)
        assertTrue(viewModel.isManualMode.value)

        val prompt = viewModel.buildManualPromptForCurrentVideo()
        assertTrue(prompt.isNotBlank())
        assertTrue(prompt.contains("Action_Scene.mp4"))

        val manualJson = """
            {
              "title": "Action Escape Recap",
              "openingHook": "Only one bridge leads out of the valley.",
              "beats": [
                {
                  "timecode": "00:00 - 00:20",
                  "sourceTimecode": "00:00 - 00:20",
                  "visualCue": "Convoy approaches canyon bridge",
                  "narration": "The convoy races toward the old suspension bridge."
                },
                {
                  "timecode": "00:20 - 00:45",
                  "sourceTimecode": "00:20 - 00:45",
                  "visualCue": "Helicopter spotlights sweep below",
                  "narration": "Searchlights lock onto their truck before dawn."
                }
              ],
              "closingCta": "Follow for part two.",
              "hashtags": ["#recap", "#action"],
              "subtitles": [
                { "startMs": 0, "endMs": 20000, "text": "The convoy races toward the old suspension bridge." },
                { "startMs": 20000, "endMs": 45000, "text": "Searchlights lock onto their truck before dawn." }
              ]
            }
        """.trimIndent()

        var importedCount = 0
        var errorMsg: String? = null
        viewModel.importManualAiAnswer(
            rawText = manualJson,
            onImported = { count -> importedCount = count },
            onEmptyOrError = { err -> errorMsg = err }
        )

        awaitCondition { importedCount > 0 || errorMsg != null }
        assertNull(errorMsg)
        assertEquals(2, importedCount)
        assertNotNull(viewModel.activeRecap.value)
        assertTrue(viewModel.studioUiState.value is StudioUiState.Success)

        // Edit script manually and verify beats + voice lines update
        viewModel.saveManualScriptEdits(
            openingHook = "Edited dramatic opening hook",
            scriptBody = "Line one rewritten narration.\nLine two cliffhanger."
        )
        awaitCondition { viewModel.activeRecap.value?.openingHook == "Edited dramatic opening hook" }
        val editedRecap = viewModel.activeRecap.value
        assertNotNull(editedRecap)
        assertEquals("Edited dramatic opening hook", editedRecap!!.openingHook)
        assertEquals(
            listOf("Line one rewritten narration.", "Line two cliffhanger."),
            viewModel.getVoiceLinesForRecap(editedRecap)
        )

        // Edit from Voices tab editor and export SRT
        viewModel.updateScriptLinesFromVoicesEditor("Voice line alpha.\nVoice line beta.")
        awaitCondition {
            viewModel.activeRecap.value?.beats?.firstOrNull()?.narration == "Voice line alpha."
        }
        val exportable = viewModel.buildExportableSrtRecap()
        assertNotNull(exportable)
        val srtContent = exportable!!.toSrtString()
        assertTrue(srtContent.contains("1\n00:00:"))
        assertTrue(srtContent.contains("Voice line alpha."))
        assertTrue(srtContent.contains("Voice line beta."))
    }

    @Test
    fun `editor timeline rebuild and styling state transitions update cleanly`() = runBlocking {
        val viewModel = HmaViewModel(application)
        awaitCondition { viewModel.isStartupReady.value }

        viewModel.applyNewVideoSelection(sampleVideo("drama_clip", "Drama_Clip.mp4", durationMs = 40_000L))
        viewModel.selectVoicePersona(VoicePersona.THIHA_FREE)
        viewModel.selectPlaybackSpeedForVoice(VoicePersona.THIHA_FREE, 1.25f)
        assertEquals(VoicePersona.THIHA_FREE, viewModel.selectedVoicePersona.value)
        assertEquals(1.25f, viewModel.voiceSpeedMap.value[VoicePersona.THIHA_FREE] ?: 0f, 0.001f)

        viewModel.saveManualScriptEdits(
            openingHook = "Opening beat",
            scriptBody = "Scene A narration.\nScene B narration."
        )
        awaitCondition { viewModel.activeRecap.value != null }

        viewModel.openVideoStudioSheet(VideoStudioTab.EDIT)
        assertTrue(viewModel.showVideoStudioSheet.value)
        assertEquals(VideoStudioTab.EDIT, viewModel.videoStudioTab.value)

        viewModel.rebuildTimelineClips()
        assertTrue(viewModel.timelineClips.value.isNotEmpty())

        val initialCaptions = viewModel.showCaptionsInEditor.value
        viewModel.toggleEditorCaptions()
        assertEquals(!initialCaptions, viewModel.showCaptionsInEditor.value)

        val initialMute = viewModel.muteOriginalVideoAudio.value
        viewModel.toggleEditorMuteOriginal()
        assertEquals(!initialMute, viewModel.muteOriginalVideoAudio.value)

        viewModel.setEditorAspectMode(EditorAspectMode.VERTICAL_9_16)
        assertEquals(EditorAspectMode.VERTICAL_9_16, viewModel.editorAspectMode.value)

        viewModel.openEditorRoom()
        assertTrue(viewModel.showEditorRoom.value)
        assertFalse(viewModel.showVideoStudioSheet.value)

        viewModel.closeEditorRoom()
        assertFalse(viewModel.showEditorRoom.value)
    }
}
