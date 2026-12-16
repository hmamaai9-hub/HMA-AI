package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.fairUseFromJson
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.local.toJsonString
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.ColorFilterPreset
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorCaptionPosition
import com.example.data.model.EditorCaptionStyle
import com.example.data.model.EditorColorFilterSettings
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorFrameSettings
import com.example.data.model.EditorFrameThickness
import com.example.data.model.EditorLogoCorner
import com.example.data.model.EditorLogoSettings
import com.example.data.model.EditorTitleSettings
import com.example.data.model.EditorVideoTransformSettings
import com.example.data.model.ExportLanguageFilter
import com.example.data.model.ExportedVideo
import com.example.data.model.FairUsePackage
import com.example.data.model.GeneratedAudioClip
import com.example.data.model.GeneratedRecap
import com.example.data.model.HelpStepCategory
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.data.model.VoicePersona
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StorageAndPreferencesRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `userPreferencesRepository persists language theme voice speed and styling preset`() = runBlocking {
        val repo = UserPreferencesRepository(context)

        repo.setUiLanguage(AppUiLanguage.ENGLISH)
        repo.setDarkTheme(true)
        repo.setAiEngineMode(AiEngineMode.GEMINI_AI)
        repo.setDefaultVoicePersona(VoicePersona.NILAR_FREE)
        repo.setVoiceSpeed(VoicePersona.NILAR_FREE, 2.5f) // should clamp to 2.0f
        repo.markHelpStepCompleted(HelpStepCategory.SCRIPT)

        assertEquals(AppUiLanguage.ENGLISH, repo.uiLanguage.first())
        assertTrue(repo.isDarkTheme.first())
        assertEquals(AiEngineMode.GEMINI_AI, repo.aiEngineMode.first())
        assertEquals(VoicePersona.NILAR_FREE, repo.defaultVoicePersona.first())
        assertEquals(2.0f, repo.voiceSpeedMap.first()[VoicePersona.NILAR_FREE] ?: 0f, 0.001f)
        assertTrue(HelpStepCategory.SCRIPT in repo.completedHelpSteps.first())

        val preset = EditorExportSettings(
            resolutionHeight = 1080,
            captionStyle = EditorCaptionStyle.YELLOW_CINEMA,
            captionPosition = EditorCaptionPosition.TOP,
            titleSettings = EditorTitleSettings(enabled = true, hasBackground = false),
            logoSettings = EditorLogoSettings(
                enabled = true,
                presetId = "custom",
                customUriString = "file:///nonexistent/missing_logo.png",
                corner = EditorLogoCorner.BOTTOM_LEFT,
                watermarkEnabled = true
            ),
            videoTransform = EditorVideoTransformSettings(scale = 1.4f, isMirrored = true, blurBoxEnabled = true),
            frameSettings = EditorFrameSettings(enabled = true, thickness = EditorFrameThickness.MEDIUM),
            colorFilter = EditorColorFilterSettings(preset = ColorFilterPreset.CINEMATIC, intensity = 0.75f)
        )

        repo.saveEditorStylingPreset(EditorAspectMode.VERTICAL_9_16, preset)
        val restored = repo.editorStylingPreset.first()
        assertNotNull(restored)
        assertEquals(EditorAspectMode.VERTICAL_9_16, restored!!.aspectMode)
        assertEquals(1080, restored.settings.resolutionHeight)
        assertEquals(EditorCaptionStyle.YELLOW_CINEMA, restored.settings.captionStyle)
        assertEquals(EditorCaptionPosition.TOP, restored.settings.captionPosition)
        assertTrue(restored.settings.titleSettings.enabled)
        assertFalse(restored.settings.titleSettings.hasBackground)
        // Missing local file logo gracefully falls back to bundled preset
        assertEquals("hma_ai", restored.settings.logoSettings.presetId)
        assertNull(restored.settings.logoSettings.customUriString)
        assertTrue(restored.settings.logoSettings.watermarkEnabled)
        assertTrue(restored.settings.videoTransform.isMirrored)
        assertEquals(ColorFilterPreset.CINEMATIC, restored.settings.colorFilter.preset)
        assertEquals(0.75f, restored.settings.colorFilter.intensity, 0.001f)
    }

    @Test
    fun `room entities and DAOs round-trip recaps audio clips and exported videos`() = runBlocking {
        val recap = GeneratedRecap(
            title = "Cloud & Local Sync",
            videoName = "trailer.mp4",
            videoUri = "content://media/video/42",
            outputLanguage = RecapOutputLanguage.BILINGUAL,
            tone = RecapTone.RAW_DIALOGUE,
            length = RecapLength.DETAILED,
            estimatedDuration = "02:30",
            genreTags = listOf("Action", "Sci-Fi"),
            openingHook = "In a distant orbit...",
            beats = listOf(RecapBeat("00:00 - 00:20", "Spaceship", "The crew wakes up.", "00:10 - 00:30")),
            subtitles = listOf(SubtitleCue(0L, 3_000L, "The crew wakes up.")),
            closingCta = "Like & Follow",
            createdAt = 1_700_000_000_000L
        )

        val insertedRecapId = db.recapDao().insertRecap(recap.toEntity())
        val loadedRecap = db.recapDao().getRecapById(insertedRecapId)?.toDomain()
        assertNotNull(loadedRecap)
        assertEquals(recap.title, loadedRecap!!.title)
        assertEquals(RecapOutputLanguage.BILINGUAL, loadedRecap.outputLanguage)
        assertEquals(RecapTone.RAW_DIALOGUE, loadedRecap.tone)
        assertEquals(listOf("Action", "Sci-Fi"), loadedRecap.genreTags)
        assertEquals(1, loadedRecap.beats.size)
        assertEquals("00:10 - 00:30", loadedRecap.beats.first().sourceTimecode)
        assertEquals(1, loadedRecap.subtitles.size)

        // Legacy tone fallback check
        val legacyEntity = recap.toEntity().copy(tone = "FAST_HOOK")
        assertEquals(RecapTone.DIALOGUE_STYLE, legacyEntity.toDomain().tone)

        val clipId = db.audioClipDao().insertClip(
            GeneratedAudioClip(
                text = "Test voice line",
                voicePersona = VoicePersona.HMA_DEEP,
                speed = 1.15f,
                filePath = "/tmp/test.wav",
                durationMs = 2_400L,
                createdAt = 1_700_000_001_000L
            ).toEntity()
        )
        val clips = db.audioClipDao().getAllClips().first()
        assertEquals(1, clips.size)
        assertEquals(clipId, clips.first().id)
        assertEquals(VoicePersona.HMA_DEEP, clips.first().toDomain().voicePersona)

        val fairUse = FairUsePackage(
            transformedTitle = "Explained in Burmese",
            hashtags = listOf("#movierecap", "#hmaai"),
            descriptionHook = "Full breakdown",
            disclaimerText = "Transformative commentary"
        )
        val restoredFairUse = fairUseFromJson(fairUse.toJsonString())
        assertEquals(fairUse, restoredFairUse)

        val exportedId = db.exportedVideoDao().insertExportedVideo(
            ExportedVideo(
                title = "Final Cut",
                filePath = "/tmp/final.mp4",
                thumbnailPath = null,
                languageFlag = ExportLanguageFilter.BURMESE,
                durationMs = 60_000L,
                fileSizeBytes = 12_500_000L,
                savedToGallery = false,
                recapScript = "Script body",
                fairUse = fairUse,
                createdAt = 1_700_000_002_000L
            ).toEntity()
        )
        db.exportedVideoDao().markSavedToGallery(exportedId)
        val exported = db.exportedVideoDao().getAllExportedVideos().first().single().toDomain()
        assertTrue(exported.savedToGallery)
        assertEquals(fairUse, exported.fairUse)
    }
}
