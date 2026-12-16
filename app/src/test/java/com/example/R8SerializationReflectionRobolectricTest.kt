package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.ai.GeminiRecapService
import com.example.data.local.AppDatabase
import com.example.data.local.ExportedVideoEntity
import com.example.data.local.GeneratedAudioEntity
import com.example.data.local.SavedRecapEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.fairUseFromJson
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.local.toJsonString
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.ColorFilterPreset
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorCaptionBoxShape
import com.example.data.model.EditorCaptionFont
import com.example.data.model.EditorCaptionPosition
import com.example.data.model.EditorCaptionSize
import com.example.data.model.EditorCaptionStyle
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorFrameThickness
import com.example.data.model.EditorLogoCorner
import com.example.data.model.EditorLogoSize
import com.example.data.model.ExportLanguageFilter
import com.example.data.model.FairUsePackage
import com.example.data.model.GeneratedRecap
import com.example.data.model.HelpStepCategory
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.data.model.VoicePersona
import com.example.data.remote.CloudBeatDoc
import com.example.data.remote.CloudSubtitleDoc
import com.example.data.remote.SavedRecapDoc
import com.example.data.remote.UserProfileDoc
import com.example.data.remote.toCloudPreferencesSnapshot
import com.example.data.remote.toDomain
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class R8SerializationReflectionRobolectricTest {

    @Test
    fun `firestore document models retain runtime annotations zero-arg constructors fields and getters`() {
        val modelSpecs = listOf(
            UserProfileDoc::class.java to listOf("getId", "getUserId", "getUiLanguage", "getVoiceSpeedMap", "getCompletedHelpSteps"),
            SavedRecapDoc::class.java to listOf("getId", "getUserId", "getClientKey", "getTitle", "getBeats", "getSubtitles"),
            CloudBeatDoc::class.java to listOf("getTimecode", "getVisualCue", "getNarration", "getSourceTimecode"),
            CloudSubtitleDoc::class.java to listOf("getStartMs", "getEndMs", "getText")
        )

        modelSpecs.forEach { (clazz, expectedGetters) ->
            assertNotNull(
                "${clazz.simpleName} must retain @IgnoreExtraProperties",
                clazz.getAnnotation(IgnoreExtraProperties::class.java)
            )
            val noArgCtor = clazz.getDeclaredConstructor()
            val instance = noArgCtor.newInstance()
            assertNotNull("${clazz.simpleName} zero-arg constructor failed", instance)

            val methodNames = clazz.methods.map { it.name }.toSet()
            expectedGetters.forEach { getter ->
                assertTrue("${clazz.simpleName} missing getter $getter", getter in methodNames)
            }
        }

        // Verify field-level Firestore runtime annotations are preserved for toObject() mapping
        assertNotNull(UserProfileDoc::class.java.getDeclaredField("id").getAnnotation(DocumentId::class.java))
        assertNotNull(UserProfileDoc::class.java.getDeclaredField("createdAt").getAnnotation(ServerTimestamp::class.java))
        assertNotNull(SavedRecapDoc::class.java.getDeclaredField("id").getAnnotation(DocumentId::class.java))
        assertNotNull(SavedRecapDoc::class.java.getDeclaredField("updatedAt").getAnnotation(ServerTimestamp::class.java))
    }

    @Test
    fun `firestore document to domain mappers convert cloud models accurately`() {
        val profileDoc = UserProfileDoc(
            id = "uid_123",
            userId = "uid_123",
            displayName = "HMA Creator",
            email = "creator@example.com",
            uiLanguage = AppUiLanguage.ENGLISH.name,
            darkThemeEnabled = true,
            selectedAiEngine = AiEngineMode.GEMINI_AI.name,
            defaultVoicePersona = VoicePersona.HMA_VOICE.name,
            voiceSpeedMap = mapOf(VoicePersona.HMA_VOICE.name to 1.35, "UNKNOWN_VOICE" to 1.0),
            completedHelpSteps = listOf(HelpStepCategory.VIDEO.name, "OBSOLETE_STEP")
        )

        val snapshot = profileDoc.toCloudPreferencesSnapshot(
            fallbackUiLanguage = AppUiLanguage.BURMESE,
            fallbackDarkTheme = false,
            fallbackAiEngine = AiEngineMode.HMA_AI,
            fallbackPersona = VoicePersona.THIHA_FREE,
            fallbackSpeeds = emptyMap(),
            fallbackSteps = setOf(HelpStepCategory.SCRIPT)
        )
        assertEquals(AppUiLanguage.ENGLISH, snapshot.uiLanguage)
        assertTrue(snapshot.darkThemeEnabled)
        assertEquals(AiEngineMode.GEMINI_AI, snapshot.selectedAiEngine)
        assertEquals(VoicePersona.HMA_VOICE, snapshot.defaultVoicePersona)
        assertEquals(1.35f, snapshot.voiceSpeedMap[VoicePersona.HMA_VOICE] ?: 0f, 0.001f)
        assertEquals(setOf(HelpStepCategory.SCRIPT, HelpStepCategory.VIDEO), snapshot.completedHelpSteps)

        val recapDoc = SavedRecapDoc(
            id = "recap_1",
            userId = "uid_123",
            clientKey = "recap_100_abc",
            title = "မြန်မာ Recap",
            videoName = "film.mp4",
            videoUri = "content://video/1",
            outputLanguage = RecapOutputLanguage.BILINGUAL.name,
            tone = RecapTone.RAW_NARRATION.name,
            length = RecapLength.LONG_MOVIE.name,
            estimatedDuration = "10m 00s",
            genreTags = listOf("Thriller", "Mystery"),
            openingHook = "Watch closely",
            beats = listOf(CloudBeatDoc("00:00 - 00:10", "Intro", "He runs.", "00:05 - 00:15")),
            subtitles = listOf(CloudSubtitleDoc(0L, 2_500L, "He runs.")),
            closingCta = "Subscribe",
            recapCreatedAtMs = 1_700_000_000_000L
        )
        val domainRecap = recapDoc.toDomain()
        assertEquals("မြန်မာ Recap", domainRecap.title)
        assertEquals(RecapOutputLanguage.BILINGUAL, domainRecap.outputLanguage)
        assertEquals(RecapTone.RAW_NARRATION, domainRecap.tone)
        assertEquals(RecapLength.LONG_MOVIE, domainRecap.length)
        assertEquals("00:05 - 00:15", domainRecap.beats.single().sourceTimecode)
        assertEquals(2_500L, domainRecap.subtitles.single().endMs)
    }

    @Test
    fun `all 18 domain and editor enums preserve values and valueOf lookup`() {
        val enumClasses: List<Class<out Enum<*>>> = listOf(
            AppUiLanguage::class.java,
            AiEngineMode::class.java,
            HelpStepCategory::class.java,
            VoicePersona::class.java,
            EditorAspectMode::class.java,
            EditorCaptionStyle::class.java,
            EditorCaptionFont::class.java,
            EditorCaptionBoxShape::class.java,
            EditorCaptionPosition::class.java,
            EditorCaptionSize::class.java,
            EditorLogoCorner::class.java,
            EditorLogoSize::class.java,
            EditorFrameThickness::class.java,
            ColorFilterPreset::class.java,
            ExportLanguageFilter::class.java,
            RecapOutputLanguage::class.java,
            RecapTone::class.java,
            RecapLength::class.java
        )

        assertEquals(18, enumClasses.size)
        enumClasses.forEach { enumClass ->
            val valuesMethod = enumClass.getMethod("values")
            val valueOfMethod = enumClass.getMethod("valueOf", String::class.java)
            @Suppress("UNCHECKED_CAST")
            val constants = valuesMethod.invoke(null) as Array<Enum<*>>
            assertTrue("${enumClass.simpleName} must have constants", constants.isNotEmpty())
            constants.forEach { constant ->
                val resolved = valueOfMethod.invoke(null, constant.name)
                assertEquals(constant, resolved)
            }
        }
        assertEquals(VoicePersona.NILAR_FREE, VoicePersona.fromStorageName("LITE_VOICE"))
        assertEquals(VoicePersona.THIHA_FREE, VoicePersona.fromStorageName("NONEXISTENT"))
    }

    @Test
    fun `room database and entities preserve generated impl and full CRUD serialization`() = runBlocking {
        assertTrue(RoomDatabase::class.java.isAssignableFrom(AppDatabase::class.java))
        val generatedImplClass = Class.forName("com.example.data.local.AppDatabase_Impl")
        assertTrue(AppDatabase::class.java.isAssignableFrom(generatedImplClass))

        listOf(
            SavedRecapEntity::class.java,
            GeneratedAudioEntity::class.java,
            ExportedVideoEntity::class.java
        ).forEach { entityClass ->
            assertTrue("${entityClass.simpleName} must have declared fields", entityClass.declaredFields.isNotEmpty())
            assertTrue("${entityClass.simpleName} must have constructors", entityClass.declaredConstructors.isNotEmpty())
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val recap = GeneratedRecap(
                title = "Room Serialization Test",
                videoName = "demo.mp4",
                videoUri = null,
                outputLanguage = RecapOutputLanguage.BURMESE,
                tone = RecapTone.DIALOGUE_STYLE,
                length = RecapLength.STANDARD,
                estimatedDuration = "01:45",
                genreTags = listOf("Drama"),
                openingHook = "မင်္ဂလာပါ",
                beats = listOf(RecapBeat("00:00 - 00:08", "Close-up", "ဇာတ်လမ်းစပြီ", "00:01 - 00:09")),
                subtitles = listOf(SubtitleCue(0L, 4_000L, "ဇာတ်လမ်းစပြီ")),
                closingCta = "Like ပေးပါ",
                createdAt = 1_700_000_555_000L
            )
            val id = db.recapDao().insertRecap(recap.toEntity())
            val fetched = db.recapDao().getRecapById(id)?.toDomain()
            assertNotNull(fetched)
            assertEquals("မင်္ဂလာပါ", fetched!!.openingHook)
            assertEquals("00:01 - 00:09", fetched.beats.single().sourceTimecode)

            db.recapDao().deleteRecapById(id)
            assertNull(db.recapDao().getRecapById(id))
        } finally {
            db.close()
        }
    }

    @Test
    fun `json serialization round-trips gemini recap prompt json fair use and datastore presets`() = runBlocking {
        val service = GeminiRecapService()
        val original = GeneratedRecap(
            title = "မြန်မာဇာတ်ကား Recap",
            videoName = "movie.mp4",
            videoUri = "content://media/99",
            outputLanguage = RecapOutputLanguage.BURMESE,
            tone = RecapTone.STORY_NARRATION,
            length = RecapLength.SHORT,
            estimatedDuration = "01:00",
            genreTags = listOf("Action", "Mystery"),
            openingHook = "အစကတည်းက ထူးဆန်းနေခဲ့တယ်",
            beats = listOf(
                RecapBeat("00:00 - 00:15", "Dark alley", "ဇာတ်ကောင် ထွက်ပြေးလာတယ်"),
                RecapBeat("00:15 - 00:35", "Roof jump", "နောက်က လိုက်ဖမ်းကြတယ်")
            ),
            subtitles = listOf(
                SubtitleCue(5_000L, 8_000L, "နောက်က လိုက်ဖမ်းကြတယ်"),
                SubtitleCue(0L, 4_500L, "ဇာတ်ကောင် ထွက်ပြေးလာတယ်")
            ),
            closingCta = "Subscribe လုပ်ထားပါ"
        )

        val jsonStr = service.serializeRecapToPromptJson(original)
        val reparsed = service.parseRecapJson(
            jsonString = jsonStr,
            videoName = original.videoName,
            videoUri = original.videoUri,
            outputLanguage = original.outputLanguage,
            tone = original.tone,
            length = original.length,
            existingId = 42L
        )
        assertEquals(42L, reparsed.id)
        assertEquals(original.title, reparsed.title)
        assertEquals(2, reparsed.beats.size)
        // Ensures cues are sorted chronologically during JSON parsing
        assertEquals(0L, reparsed.subtitles[0].startMs)
        assertEquals(5_000L, reparsed.subtitles[1].startMs)

        // FairUse JSON serialization & malformed JSON resilience
        val fairUse = FairUsePackage(
            transformedTitle = "HMA Fair Use Breakdown",
            hashtags = listOf("#HmaAi", "#Recap"),
            descriptionHook = "Commentary summary",
            disclaimerText = "Section 107"
        )
        assertEquals(fairUse, fairUseFromJson(fairUse.toJsonString()))
        assertNull(fairUseFromJson("{not-valid-json"))

        // DataStore styling preset JSON persistence
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferencesRepository(context)
        prefs.saveEditorStylingPreset(
            EditorAspectMode.SQUARE_1_1,
            EditorExportSettings(resolutionHeight = 480, burnCaptions = false)
        )
        val restored = prefs.editorStylingPreset.first()
        assertNotNull(restored)
        assertEquals(EditorAspectMode.SQUARE_1_1, restored!!.aspectMode)
        assertEquals(480, restored.settings.resolutionHeight)
        assertEquals(false, restored.settings.burnCaptions)
    }
}
