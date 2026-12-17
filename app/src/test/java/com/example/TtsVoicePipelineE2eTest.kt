package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.ai.DecodedMonoAudio
import com.example.ai.GeminiTtsService
import com.example.ai.TtsBackendDelegate
import com.example.ai.TtsFallbackReason
import com.example.ai.TtsSourceProvider
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.VoicePersona
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TtsVoicePipelineE2eTest {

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
        // Clear any leftover HD TTS cache & audio clip files between test cases
        File(application.cacheDir, "hd_tts_cache").deleteRecursively()
        File(application.filesDir, "audio_clips").deleteRecursively()
    }

    private fun syntheticSineSamples(
        sampleRate: Int = 24_000,
        durationMs: Int = 350,
        freqHz: Double = 220.0
    ): DoubleArray {
        val count = (sampleRate * durationMs) / 1000
        return DoubleArray(count) { i ->
            0.35 * sin(2.0 * PI * freqHz * i / sampleRate.toDouble())
        }
    }

    private fun syntheticWavBytes(sampleRate: Int = 24_000, durationMs: Int = 350): ByteArray {
        val samples = syntheticSineSamples(sampleRate = sampleRate, durationMs = durationMs)
        val pcmBytes = ByteArray(samples.size * 2)
        val pcmBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            val v = (s * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            pcmBuf.putShort(v)
        }
        val out = ByteArrayOutputStream(44 + pcmBytes.size)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcmBytes.size)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmBytes.size)
        }
        out.write(header.array())
        out.write(pcmBytes)
        return out.toByteArray()
    }

    private fun wavDurationFromHeader(file: File): Long {
        val bytes = file.readBytes()
        if (bytes.size <= 44) return 1_000L
        return ((bytes.size - 44L) * 1000L / 48_000L).coerceAtLeast(300L)
    }

    private fun assertValidRiffWav(file: File) {
        assertTrue("WAV file must exist: ${file.absolutePath}", file.exists())
        val bytes = file.readBytes()
        assertTrue("WAV file too small: ${bytes.size}", bytes.size > 128)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
    }

    @Test
    fun `Gemini TTS succeeds with broadcast mastering and caches repeat requests`() = runBlocking {
        var geminiCalls = 0
        var capturedPrompt = ""
        val delegate = object : TtsBackendDelegate {
            override suspend fun synthesizeGeminiAudio(
                chunkText: String,
                prompt: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): Pair<ByteArray, String> {
                geminiCalls++
                capturedPrompt = prompt
                return syntheticWavBytes() to "audio/wav"
            }

            override suspend fun synthesizeEdgeNeuralPcm(
                chunkText: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): DecodedMonoAudio = error("Edge should not be called on Gemini success")

            override suspend fun synthesizeBackupBurmesePcm(chunkText: String): DecodedMonoAudio =
                error("Backup should not be called")

            override suspend fun synthesizeOfflinePcm(chunkText: String, persona: VoicePersona): DecodedMonoAudio =
                error("Offline should not be called")
        }

        val service = GeminiTtsService(
            context = application,
            backendOverride = delegate,
            durationReaderOverride = ::wavDurationFromHeader
        )

        val first = service.synthesizeSpeechWithOutcome(
            text = "မင်္ဂလာပါ HMA AI ဇာတ်ကြောင်းပြော စမ်းသပ်ချက် ဖြစ်ပါတယ်။",
            persona = VoicePersona.HMA_DEEP,
            speed = 1.15f,
            engineMode = AiEngineMode.HMA_AI
        )
        assertEquals(TtsSourceProvider.GEMINI_AI, first.provider)
        assertEquals(VoicePersona.HMA_DEEP, first.effectivePersona)
        assertNull(first.fallbackReason)
        assertTrue(capturedPrompt.contains("HMA AI Burmese movie recap"))
        assertValidRiffWav(File(first.clip.filePath))
        assertEquals(1, geminiCalls)

        // Repeat identical conditioned text + engine + persona should hit HD cache
        val second = service.synthesizeSpeechWithOutcome(
            text = "မင်္ဂလာပါ HMA AI ဇာတ်ကြောင်းပြော စမ်းသပ်ချက် ဖြစ်ပါတယ်။",
            persona = VoicePersona.HMA_DEEP,
            speed = 1.30f,
            engineMode = AiEngineMode.HMA_AI
        )
        assertEquals(TtsSourceProvider.GEMINI_AI, second.provider)
        assertEquals(1, geminiCalls)
        assertValidRiffWav(File(second.clip.filePath))
    }

    @Test
    fun `Gemini 429 quota falls back to matching gender Edge Neural free voice and caches under free persona`() = runBlocking {
        var edgeCalls = 0
        val edgePersonasSeen = mutableListOf<VoicePersona>()

        val delegate = object : TtsBackendDelegate {
            override suspend fun synthesizeGeminiAudio(
                chunkText: String,
                prompt: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): Pair<ByteArray, String> {
                throw RuntimeException("HTTP 429 RESOURCE_EXHAUSTED quota limit")
            }

            override suspend fun synthesizeEdgeNeuralPcm(
                chunkText: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): DecodedMonoAudio {
                edgeCalls++
                edgePersonasSeen.add(persona)
                return DecodedMonoAudio(syntheticSineSamples(), 24_000, hasDistinctGenderVoice = true)
            }

            override suspend fun synthesizeBackupBurmesePcm(chunkText: String): DecodedMonoAudio =
                error("Backup should not be called")

            override suspend fun synthesizeOfflinePcm(chunkText: String, persona: VoicePersona): DecodedMonoAudio =
                error("Offline should not be called")
        }

        val service = GeminiTtsService(
            context = application,
            backendOverride = delegate,
            durationReaderOverride = ::wavDurationFromHeader
        )

        // Male studio voice -> THIHA_FREE
        val maleOutcome = service.synthesizeSpeechWithOutcome(
            text = "ဇာတ်လမ်းအစမှာ သူရဲကောင်းရောက်လာတယ်။",
            persona = VoicePersona.HMA_DEEP,
            speed = 1.15f,
            engineMode = AiEngineMode.HMA_AI
        )
        assertEquals(TtsSourceProvider.EDGE_NEURAL_FREE, maleOutcome.provider)
        assertEquals(VoicePersona.THIHA_FREE, maleOutcome.effectivePersona)
        assertEquals(TtsFallbackReason.QUOTA_EXCEEDED, maleOutcome.fallbackReason)
        assertValidRiffWav(File(maleOutcome.clip.filePath))

        // Female studio voice -> NILAR_FREE
        val femaleOutcome = service.synthesizeSpeechWithOutcome(
            text = "မင်းသမီးလေးက လျှို့ဝှက်ချက်ကို ရှာတွေ့သွားတယ်။",
            persona = VoicePersona.HMA_GIRL,
            speed = 1.15f,
            engineMode = AiEngineMode.HMA_AI
        )
        assertEquals(TtsSourceProvider.EDGE_NEURAL_FREE, femaleOutcome.provider)
        assertEquals(VoicePersona.NILAR_FREE, femaleOutcome.effectivePersona)
        assertEquals(TtsFallbackReason.QUOTA_EXCEEDED, femaleOutcome.fallbackReason)
        assertEquals(listOf(VoicePersona.THIHA_FREE, VoicePersona.NILAR_FREE), edgePersonasSeen)
        assertEquals(2, edgeCalls)

        // Repeat with THIHA_FREE hits HD cache written during quota fallback
        val cachedFree = service.synthesizeSpeechWithOutcome(
            text = "ဇာတ်လမ်းအစမှာ သူရဲကောင်းရောက်လာတယ်။",
            persona = VoicePersona.THIHA_FREE,
            speed = 1.15f,
            engineMode = AiEngineMode.HMA_AI
        )
        assertEquals(TtsSourceProvider.EDGE_NEURAL_FREE, cachedFree.provider)
        assertEquals(2, edgeCalls)
    }

    @Test
    fun `Edge failure falls back to Backup then Offline without poisoning HD cache`() = runBlocking {
        var failBackupToo = false
        var edgeAttempts = 0
        var backupAttempts = 0
        var offlineAttempts = 0

        val delegate = object : TtsBackendDelegate {
            override suspend fun synthesizeGeminiAudio(
                chunkText: String,
                prompt: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): Pair<ByteArray, String> = error("Not used for free persona")

            override suspend fun synthesizeEdgeNeuralPcm(
                chunkText: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): DecodedMonoAudio {
                edgeAttempts++
                throw IOException("Edge WebSocket unreachable")
            }

            override suspend fun synthesizeBackupBurmesePcm(chunkText: String): DecodedMonoAudio {
                backupAttempts++
                if (failBackupToo) throw IOException("Backup HTTP unreachable")
                return DecodedMonoAudio(syntheticSineSamples(), 24_000, hasDistinctGenderVoice = false)
            }

            override suspend fun synthesizeOfflinePcm(chunkText: String, persona: VoicePersona): DecodedMonoAudio {
                offlineAttempts++
                return DecodedMonoAudio(syntheticSineSamples(sampleRate = 22_050), 22_050, hasDistinctGenderVoice = false)
            }
        }

        val service = GeminiTtsService(
            context = application,
            backendOverride = delegate,
            durationReaderOverride = ::wavDurationFromHeader
        )

        // Stage 1 fails -> Stage 2 ONLINE_BACKUP_FREE succeeds (allowCache = false)
        val backupFirst = service.synthesizeSpeechWithOutcome(
            text = "Stage 2 fallback test line",
            persona = VoicePersona.THIHA_FREE,
            speed = 1.0f
        )
        assertEquals(TtsSourceProvider.ONLINE_BACKUP_FREE, backupFirst.provider)
        assertValidRiffWav(File(backupFirst.clip.filePath))
        assertEquals(1, edgeAttempts)
        assertEquals(1, backupAttempts)

        // Repeat must NOT hit Stage 1 HD cache (anti-poisoning)
        val backupSecond = service.synthesizeSpeechWithOutcome(
            text = "Stage 2 fallback test line",
            persona = VoicePersona.THIHA_FREE,
            speed = 1.0f
        )
        assertEquals(TtsSourceProvider.ONLINE_BACKUP_FREE, backupSecond.provider)
        assertEquals(2, edgeAttempts)
        assertEquals(2, backupAttempts)

        // Stage 1 & Stage 2 fail -> Stage 3 OFFLINE_DEVICE_TTS succeeds with OFFLINE_NETWORK reason
        failBackupToo = true
        val offlineOutcome = service.synthesizeSpeechWithOutcome(
            text = "Stage 2 fallback test line",
            persona = VoicePersona.THIHA_FREE,
            speed = 1.0f
        )
        assertEquals(TtsSourceProvider.OFFLINE_DEVICE_TTS, offlineOutcome.provider)
        assertEquals(TtsFallbackReason.OFFLINE_NETWORK, offlineOutcome.fallbackReason)
        assertEquals(1, offlineAttempts)
        assertValidRiffWav(File(offlineOutcome.clip.filePath))
    }

    @Test
    fun `non-transient App Check 403 error propagates instead of falling back`() = runBlocking {
        var edgeCalled = false
        val delegate = object : TtsBackendDelegate {
            override suspend fun synthesizeGeminiAudio(
                chunkText: String,
                prompt: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): Pair<ByteArray, String> {
                throw IllegalStateException("HTTP 403 App Check verification failed")
            }

            override suspend fun synthesizeEdgeNeuralPcm(
                chunkText: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): DecodedMonoAudio {
                edgeCalled = true
                return DecodedMonoAudio(syntheticSineSamples(), 24_000)
            }

            override suspend fun synthesizeBackupBurmesePcm(chunkText: String): DecodedMonoAudio =
                error("Unused")

            override suspend fun synthesizeOfflinePcm(chunkText: String, persona: VoicePersona): DecodedMonoAudio =
                error("Unused")
        }

        val service = GeminiTtsService(
            context = application,
            backendOverride = delegate,
            durationReaderOverride = ::wavDurationFromHeader
        )

        var caught403 = false
        try {
            service.synthesizeSpeechWithOutcome(
                text = "Fatal auth test line",
                persona = VoicePersona.HMA_VOICE,
                speed = 1.0f
            )
        } catch (e: IllegalStateException) {
            caught403 = e.message?.contains("403") == true
        }
        assertTrue(caught403)
        assertFalse(edgeCalled)
    }

    @Test
    fun `long narration chunking stitching text conditioning and preview cache isolation work end to end`() = runBlocking {
        val receivedChunks = mutableListOf<String>()
        val enginesSeen = mutableListOf<AiEngineMode>()

        val delegate = object : TtsBackendDelegate {
            override suspend fun synthesizeGeminiAudio(
                chunkText: String,
                prompt: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): Pair<ByteArray, String> = error("Unused")

            override suspend fun synthesizeEdgeNeuralPcm(
                chunkText: String,
                persona: VoicePersona,
                engineMode: AiEngineMode
            ): DecodedMonoAudio {
                receivedChunks.add(chunkText)
                enginesSeen.add(engineMode)
                return DecodedMonoAudio(syntheticSineSamples(durationMs = 200), 24_000, hasDistinctGenderVoice = true)
            }

            override suspend fun synthesizeBackupBurmesePcm(chunkText: String): DecodedMonoAudio =
                error("Unused")

            override suspend fun synthesizeOfflinePcm(chunkText: String, persona: VoicePersona): DecodedMonoAudio =
                error("Unused")
        }

        val service = GeminiTtsService(
            context = application,
            backendOverride = delegate,
            durationReaderOverride = ::wavDurationFromHeader
        )

        // Verify prepareNarrationText removes timecodes, markdown, expands %, and spaces Latin/Burmese transitions
        val conditioned = service.prepareNarrationText("[00:10 - 00:25] **HMA** ဇာတ်ကားမှာ 50% တိုးတက်လာတယ်။")
        assertFalse(conditioned.contains("[00:10"))
        assertFalse(conditioned.contains("**"))
        assertTrue(conditioned.contains("50 ရာခိုင်နှုန်း"))

        // Long text > 850 chars forces multi-chunk synthesis + gap stitching
        val paragraph = "မြန်မာရုပ်ရှင် ဇာတ်ကြောင်းပြောစတူဒီယို အသံထုတ်လုပ်မှု စမ်းသပ်စာပိုဒ် ဖြစ်ပါသည်။ ".repeat(14)
        val longText = "$paragraph\n$paragraph"
        assertTrue(longText.length > 900)

        val longOutcome = service.synthesizeSpeechWithOutcome(
            text = longText,
            persona = VoicePersona.NILAR_FREE,
            speed = 1.15f,
            engineMode = AiEngineMode.HMA_AI
        )
        assertTrue("Expected multi-chunk synthesis (>= 2 chunks), saw ${receivedChunks.size}", receivedChunks.size >= 2)
        assertValidRiffWav(File(longOutcome.clip.filePath))

        // Sample preview cache isolation between HMA_AI and GEMINI_AI
        val hmaSample = service.synthesizeSamplePreviewWithOutcome(
            persona = VoicePersona.THIHA_FREE,
            uiLanguage = AppUiLanguage.BURMESE,
            customPreviewText = null,
            engineMode = AiEngineMode.HMA_AI
        )
        val geminiSample = service.synthesizeSamplePreviewWithOutcome(
            persona = VoicePersona.THIHA_FREE,
            uiLanguage = AppUiLanguage.BURMESE,
            customPreviewText = null,
            engineMode = AiEngineMode.GEMINI_AI
        )
        assertNotEquals(hmaSample.file.absolutePath, geminiSample.file.absolutePath)
        assertValidRiffWav(hmaSample.file)
        assertValidRiffWav(geminiSample.file)
        assertTrue(enginesSeen.contains(AiEngineMode.HMA_AI))
        assertTrue(enginesSeen.contains(AiEngineMode.GEMINI_AI))
    }
}
