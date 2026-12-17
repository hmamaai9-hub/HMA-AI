package com.example.ai

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Log
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.GeneratedAudioClip
import com.example.data.model.VoicePersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

private const val TAG = "GeminiTtsService"
private const val TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val TTS_TIMEOUT_MS = 22_000L
private const val TTS_MAX_CHUNK_CHARS = 850
private const val TTS_RETRY_ATTEMPTS = 2
private const val MAX_PREVIEW_CHARS = 220
private const val HD_CACHE_VERSION = "hd_v8"
private const val MAX_HD_CACHE_FILES = 64
private const val TARGET_BROADCAST_RMS = 0.48 // -6.4 dBFS loud broadcast phone-speaker punch
private val RATE_REGEX = Regex("rate=(\\d+)")
private val MYANMAR_SCRIPT_REGEX = Regex("[\\u1000-\\u109F]")
private val MM_TO_LATIN_REGEX = Regex("([\\u1000-\\u109F])([A-Za-z0-9])")
private val LATIN_TO_MM_REGEX = Regex("([A-Za-z0-9])([\\u1000-\\u109F])")
private val TIMECODE_TAG_REGEX = Regex("\\[(?:\\d{1,2}:)?\\d{1,2}:\\d{2}(?:[,.]\\d{1,3})?(?:\\s*-\\s*(?:\\d{1,2}:)?\\d{1,2}:\\d{2}(?:[,.]\\d{1,3})?)?]")
private val MARKDOWN_NOISE_REGEX = Regex("[*_`#•]+")

enum class TtsSourceProvider {
    GEMINI_AI,
    EDGE_NEURAL_FREE,
    ONLINE_BACKUP_FREE,
    OFFLINE_DEVICE_TTS
}

enum class TtsFallbackReason {
    QUOTA_EXCEEDED,
    OFFLINE_NETWORK
}

data class TtsSynthesisOutcome(
    val clip: GeneratedAudioClip,
    val provider: TtsSourceProvider,
    val effectivePersona: VoicePersona,
    val fallbackReason: TtsFallbackReason? = null
)

data class SamplePreviewOutcome(
    val file: File,
    val provider: TtsSourceProvider,
    val effectivePersona: VoicePersona,
    val fallbackReason: TtsFallbackReason? = null
)

private data class MasteredWavResult(
    val wavBytes: ByteArray,
    val provider: TtsSourceProvider,
    val effectivePersona: VoicePersona,
    val fallbackReason: TtsFallbackReason?,
    val allowCache: Boolean
)

internal interface TtsBackendDelegate {
    suspend fun synthesizeGeminiAudio(
        chunkText: String,
        prompt: String,
        persona: VoicePersona,
        engineMode: AiEngineMode
    ): Pair<ByteArray, String>

    suspend fun synthesizeEdgeNeuralPcm(
        chunkText: String,
        persona: VoicePersona,
        engineMode: AiEngineMode
    ): DecodedMonoAudio

    suspend fun synthesizeBackupBurmesePcm(
        chunkText: String
    ): DecodedMonoAudio

    suspend fun synthesizeOfflinePcm(
        chunkText: String,
        persona: VoicePersona
    ): DecodedMonoAudio
}

class GeminiTtsService internal constructor(
    private val context: Context,
    private val backendOverride: TtsBackendDelegate? = null,
    private val durationReaderOverride: ((File) -> Long)? = null,
    private val chunkTimeoutMs: Long = TTS_TIMEOUT_MS
) {
    constructor(context: Context) : this(
        context = context,
        backendOverride = null,
        durationReaderOverride = null,
        chunkTimeoutMs = TTS_TIMEOUT_MS
    )

    private val edgeNeuralProvider by lazy { EdgeNeuralTtsProvider(context) }
    private val offlineTtsProvider by lazy { AndroidOfflineTtsProvider(context) }

    suspend fun synthesizeSpeechWithOutcome(
        text: String,
        persona: VoicePersona,
        speed: Float,
        engineMode: AiEngineMode = AiEngineMode.HMA_AI
    ): TtsSynthesisOutcome = withContext(Dispatchers.IO) {
        val conditionedText = prepareNarrationText(text)
        require(conditionedText.isNotEmpty()) { "Please enter text to synthesize." }

        purgeLegacyLowVolumeCaches()

        val cachedWav = resolveHdCacheFile(
            engineMode = engineMode,
            persona = persona,
            conditionedText = conditionedText
        )
        if (cachedWav.exists() && cachedWav.length() > 128L) {
            cachedWav.setLastModified(System.currentTimeMillis())
            val outputDir = File(context.filesDir, "audio_clips").apply { mkdirs() }
            val outFile = File(outputDir, "hma_voice_${System.currentTimeMillis()}.wav")
            cachedWav.copyTo(outFile, overwrite = true)
            val cachedDur = readAudioDurationMs(outFile).takeIf { it > 0L }
                ?: ((outFile.length() - 44L).coerceAtLeast(1_000L) * 1000L / 48_000L).coerceAtLeast(1_000L)
            Log.d(TAG, "HD Cache hit (${engineMode.badgeLabel}, ${persona.name}, ${cachedDur}ms)")
            return@withContext TtsSynthesisOutcome(
                clip = GeneratedAudioClip(
                    text = text.trim(),
                    voicePersona = persona,
                    speed = speed,
                    filePath = outFile.absolutePath,
                    durationMs = cachedDur
                ),
                provider = if (persona.isFreeTier) TtsSourceProvider.EDGE_NEURAL_FREE else TtsSourceProvider.GEMINI_AI,
                effectivePersona = persona
            )
        }

        val masteredResult = synthesizeWithSmartFallback(
            conditionedText = conditionedText,
            requestedPersona = persona,
            engineMode = engineMode
        )

        if (masteredResult.allowCache) {
            val cacheTarget = resolveHdCacheFile(
                engineMode = engineMode,
                persona = masteredResult.effectivePersona,
                conditionedText = conditionedText
            )
            writeAtomicCacheFile(cacheTarget, masteredResult.wavBytes)
            pruneHdCacheDirectory()
        }

        val outputDir = File(context.filesDir, "audio_clips").apply { mkdirs() }
        val outFile = File(outputDir, "hma_voice_${System.currentTimeMillis()}.wav")
        FileOutputStream(outFile).use { it.write(masteredResult.wavBytes) }

        val durationMs = readAudioDurationMs(outFile).takeIf { it > 0L }
            ?: ((masteredResult.wavBytes.size.toLong().coerceAtLeast(44L) - 44L) * 1000L / 48_000L).coerceAtLeast(1_000L)

        Log.d(
            TAG,
            "Synthesized [${masteredResult.provider}] ${masteredResult.effectivePersona.name} -6.4 dBFS Broadcast WAV (${durationMs}ms)"
        )

        TtsSynthesisOutcome(
            clip = GeneratedAudioClip(
                text = text.trim(),
                voicePersona = masteredResult.effectivePersona,
                speed = speed,
                filePath = outFile.absolutePath,
                durationMs = durationMs
            ),
            provider = masteredResult.provider,
            effectivePersona = masteredResult.effectivePersona,
            fallbackReason = masteredResult.fallbackReason
        )
    }

    private suspend fun synthesizeWithSmartFallback(
        conditionedText: String,
        requestedPersona: VoicePersona,
        engineMode: AiEngineMode
    ): MasteredWavResult {
        if (requestedPersona.isFreeTier) {
            return synthesizeFreeWithOfflineFallback(
                conditionedText = conditionedText,
                freePersona = requestedPersona,
                engineMode = engineMode,
                inheritedQuotaFallback = false
            )
        }

        return try {
            val geminiWav = synthesizeGeminiMasteredWavBytes(
                conditionedText = conditionedText,
                persona = requestedPersona,
                engineMode = engineMode
            )
            MasteredWavResult(
                wavBytes = geminiWav,
                provider = TtsSourceProvider.GEMINI_AI,
                effectivePersona = requestedPersona,
                fallbackReason = null,
                allowCache = true
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Gemini TTS timed out; falling back to Free Neural / Offline voice", e)
                val freeTarget = requestedPersona.freeFallback()
                synthesizeFreeWithOfflineFallback(
                    conditionedText = conditionedText,
                    freePersona = freeTarget,
                    engineMode = engineMode,
                    inheritedQuotaFallback = true
                )
            } else {
                throw e
            }
        } catch (e: Exception) {
            when {
                isQuotaExceededError(e) -> {
                    Log.w(TAG, "Gemini TTS quota exceeded for ${requestedPersona.name}; switching to Free fallback", e)
                    val freeTarget = requestedPersona.freeFallback()
                    synthesizeFreeWithOfflineFallback(
                        conditionedText = conditionedText,
                        freePersona = freeTarget,
                        engineMode = engineMode,
                        inheritedQuotaFallback = true
                    )
                }
                isNetworkOrOfflineError(e) || isTransientTtsFailure(e) -> {
                    Log.w(TAG, "Gemini TTS transient/offline error; attempting Free/Offline fallback", e)
                    val freeTarget = requestedPersona.freeFallback()
                    synthesizeFreeWithOfflineFallback(
                        conditionedText = conditionedText,
                        freePersona = freeTarget,
                        engineMode = engineMode,
                        inheritedQuotaFallback = false
                    )
                }
                else -> throw e
            }
        }
    }

    private suspend fun synthesizeFreeWithOfflineFallback(
        conditionedText: String,
        freePersona: VoicePersona,
        engineMode: AiEngineMode,
        inheritedQuotaFallback: Boolean
    ): MasteredWavResult {
        // Check if Free persona already has an HD cache hit when triggered via Gemini quota fallback
        if (inheritedQuotaFallback) {
            val freeCache = resolveHdCacheFile(
                engineMode = engineMode,
                persona = freePersona,
                conditionedText = conditionedText
            )
            if (freeCache.exists() && freeCache.length() > 128L) {
                freeCache.setLastModified(System.currentTimeMillis())
                return MasteredWavResult(
                    wavBytes = freeCache.readBytes(),
                    provider = TtsSourceProvider.EDGE_NEURAL_FREE,
                    effectivePersona = freePersona,
                    fallbackReason = TtsFallbackReason.QUOTA_EXCEEDED,
                    allowCache = false
                )
            }
        }

        return try {
            val edgeWav = synthesizeEdgeNeuralMasteredWavBytes(
                conditionedText = conditionedText,
                persona = freePersona,
                engineMode = engineMode
            )
            MasteredWavResult(
                wavBytes = edgeWav,
                provider = TtsSourceProvider.EDGE_NEURAL_FREE,
                effectivePersona = freePersona,
                fallbackReason = if (inheritedQuotaFallback) TtsFallbackReason.QUOTA_EXCEEDED else null,
                allowCache = true
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                fallbackBackupThenOffline(conditionedText, freePersona, inheritedQuotaFallback, e)
            } else {
                throw e
            }
        } catch (e: Exception) {
            fallbackBackupThenOffline(conditionedText, freePersona, inheritedQuotaFallback, e)
        }
    }

    private suspend fun fallbackBackupThenOffline(
        conditionedText: String,
        freePersona: VoicePersona,
        inheritedQuotaFallback: Boolean,
        stage1Error: Throwable
    ): MasteredWavResult {
        Log.w(TAG, "Stage 1 Edge Neural TTS unavailable for ${freePersona.name}; trying Stage 2 online Burmese backup", stage1Error)
        try {
            val backupWav = synthesizeBackupBurmeseMasteredWavBytes(
                conditionedText = conditionedText,
                persona = freePersona
            )
            return MasteredWavResult(
                wavBytes = backupWav,
                provider = TtsSourceProvider.ONLINE_BACKUP_FREE,
                effectivePersona = freePersona,
                fallbackReason = if (inheritedQuotaFallback) TtsFallbackReason.QUOTA_EXCEEDED else null,
                allowCache = false
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Stage 2 online Burmese backup timed out; falling back to Stage 3 device TTS", e)
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.w(TAG, "Stage 2 online Burmese backup unavailable; falling back to Stage 3 device TTS", e)
        }

        val offlineWav = synthesizeOfflineMasteredWavBytes(conditionedText, freePersona)
        return MasteredWavResult(
            wavBytes = offlineWav,
            provider = TtsSourceProvider.OFFLINE_DEVICE_TTS,
            effectivePersona = freePersona,
            fallbackReason = TtsFallbackReason.OFFLINE_NETWORK,
            allowCache = false
        )
    }

    private suspend fun synthesizeBackupBurmeseMasteredWavBytes(
        conditionedText: String,
        persona: VoicePersona
    ): ByteArray {
        val chunks = splitLongNarrationChunks(conditionedText, 180)
        val monoSegments = mutableListOf<DoubleArray>()
        var targetSampleRate = 24_000

        for ((chunkIdx, chunkText) in chunks.withIndex()) {
            currentCoroutineContext().ensureActive()
            val decoded = backendOverride?.synthesizeBackupBurmesePcm(chunkText)
                ?: edgeNeuralProvider.synthesizeBackupBurmeseToMonoPcm(chunkText)
            if (decoded.samples.isNotEmpty()) {
                if (monoSegments.isEmpty()) {
                    targetSampleRate = decoded.sampleRate
                }
                val resampled = if (decoded.sampleRate != targetSampleRate) {
                    resampleMonoLinear(decoded.samples, decoded.sampleRate, targetSampleRate)
                } else {
                    decoded.samples
                }
                if (resampled.isNotEmpty()) {
                    monoSegments.add(resampled)
                }
            }
            if (chunkIdx < chunks.lastIndex) {
                delay(90L)
            }
        }

        if (monoSegments.isEmpty()) {
            throw IOException("Online Burmese backup TTS produced empty audio.")
        }

        val combinedMono = stitchMonoSegments(monoSegments, targetSampleRate)
        val genderedMono = if (persona.genderEn != "Female") {
            // Online Burmese backup provides a single female voice; apply time-preserving -6.5 semitone mature Male storyteller shift
            applyWsolaPitchShift(combinedMono, targetSampleRate, semitones = -6.5)
        } else {
            combinedMono
        }
        val mastered = applyStudioClarityChain(genderedMono, targetSampleRate, persona)
        val masteredPcm = encodeFloatToPcm16(mastered)
        return wrapPcmAsWav(masteredPcm, sampleRate = targetSampleRate, channels = 1, bitsPerSample = 16)
    }

    private suspend fun synthesizeEdgeNeuralMasteredWavBytes(
        conditionedText: String,
        persona: VoicePersona,
        engineMode: AiEngineMode
    ): ByteArray {
        val chunks = splitLongNarrationChunks(conditionedText, TTS_MAX_CHUNK_CHARS)
        val monoSegments = mutableListOf<DoubleArray>()
        var targetSampleRate = 24_000

        for ((chunkIdx, chunkText) in chunks.withIndex()) {
            currentCoroutineContext().ensureActive()
            val decoded = backendOverride?.synthesizeEdgeNeuralPcm(
                chunkText = chunkText,
                persona = persona,
                engineMode = engineMode
            ) ?: edgeNeuralProvider.synthesizeToMonoPcm(
                text = chunkText,
                persona = persona,
                engineMode = engineMode
            )
            if (decoded.samples.isNotEmpty()) {
                if (monoSegments.isEmpty()) {
                    targetSampleRate = decoded.sampleRate
                }
                val resampled = if (decoded.sampleRate != targetSampleRate) {
                    resampleMonoLinear(decoded.samples, decoded.sampleRate, targetSampleRate)
                } else {
                    decoded.samples
                }
                if (resampled.isNotEmpty()) {
                    monoSegments.add(resampled)
                }
            }
            if (chunkIdx < chunks.lastIndex) {
                delay(120L)
            }
        }

        if (monoSegments.isEmpty()) {
            throw IOException("Edge Neural TTS produced empty audio.")
        }

        val combinedMono = stitchMonoSegments(monoSegments, targetSampleRate)
        val maturedMono = if (persona.genderEn != "Female") {
            // Deepen Thiha into an authoritative, warm middle-aged movie-recap baritone
            applyWsolaPitchShift(combinedMono, targetSampleRate, semitones = -1.5)
        } else {
            combinedMono
        }
        val mastered = applyStudioClarityChain(maturedMono, targetSampleRate, persona)
        val masteredPcm = encodeFloatToPcm16(mastered)
        return wrapPcmAsWav(masteredPcm, sampleRate = targetSampleRate, channels = 1, bitsPerSample = 16)
    }

    private suspend fun synthesizeOfflineMasteredWavBytes(
        conditionedText: String,
        persona: VoicePersona
    ): ByteArray {
        val chunks = splitLongNarrationChunks(conditionedText, 600)
        val monoSegments = mutableListOf<DoubleArray>()
        var targetSampleRate = 22_050
        var hasDistinctGender = true

        for ((chunkIdx, chunkText) in chunks.withIndex()) {
            currentCoroutineContext().ensureActive()
            val decoded = backendOverride?.synthesizeOfflinePcm(
                chunkText = chunkText,
                persona = persona
            ) ?: offlineTtsProvider.synthesizeToMonoPcm(
                text = chunkText,
                persona = persona
            )
            if (!decoded.hasDistinctGenderVoice) {
                hasDistinctGender = false
            }
            if (decoded.samples.isNotEmpty()) {
                if (monoSegments.isEmpty()) {
                    targetSampleRate = decoded.sampleRate
                }
                val resampled = if (decoded.sampleRate != targetSampleRate) {
                    resampleMonoLinear(decoded.samples, decoded.sampleRate, targetSampleRate)
                } else {
                    decoded.samples
                }
                if (resampled.isNotEmpty()) {
                    monoSegments.add(resampled)
                }
            }
            if (chunkIdx < chunks.lastIndex) {
                delay(80L)
            }
        }

        if (monoSegments.isEmpty()) {
            throw IOException("Offline TextToSpeech produced empty audio.")
        }

        val combinedMono = stitchMonoSegments(monoSegments, targetSampleRate)
        val genderedMono = if (!hasDistinctGender && persona.genderEn != "Female") {
            applyWsolaPitchShift(combinedMono, targetSampleRate, semitones = -6.5)
        } else {
            combinedMono
        }
        val mastered = applyStudioClarityChain(genderedMono, targetSampleRate, persona)
        val masteredPcm = encodeFloatToPcm16(mastered)
        return wrapPcmAsWav(masteredPcm, sampleRate = targetSampleRate, channels = 1, bitsPerSample = 16)
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeGeminiMasteredWavBytes(
        conditionedText: String,
        persona: VoicePersona,
        engineMode: AiEngineMode
    ): ByteArray {
        val model: GenerativeModel? = if (backendOverride == null) {
            Firebase.ai.generativeModel(
                modelName = TTS_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(Voice(persona.geminiVoiceName))
                }
            )
        } else {
            null
        }

        val chunks = splitLongNarrationChunks(conditionedText, TTS_MAX_CHUNK_CHARS)
        val monoSegments = mutableListOf<DoubleArray>()
        var targetSampleRate = 24_000

        for ((chunkIdx, chunkText) in chunks.withIndex()) {
            currentCoroutineContext().ensureActive()
            val prompt = buildTtsPrompt(chunkText = chunkText, persona = persona, engineMode = engineMode)

            val (rawBytes, mime) = synthesizeChunkWithRetry(
                model = model,
                prompt = prompt,
                chunkText = chunkText,
                persona = persona,
                engineMode = engineMode
            )
            val hintRate = RATE_REGEX.find(mime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24_000
            val parsed = if (mime.contains("wav") || isRiffWave(rawBytes)) {
                parseWavPcm(rawBytes, hintRate)
            } else {
                ParsedPcm(pcmBytes = rawBytes, sampleRate = hintRate, channels = 1, bitsPerSample = 16)
            }

            if (parsed != null && parsed.bitsPerSample == 16 && parsed.pcmBytes.size >= 4) {
                if (monoSegments.isEmpty()) {
                    targetSampleRate = parsed.sampleRate
                }
                var mono = extractMonoFloatSamples(parsed.pcmBytes, parsed.channels)
                if (mono.isNotEmpty() && parsed.sampleRate != targetSampleRate) {
                    mono = resampleMonoLinear(mono, parsed.sampleRate, targetSampleRate)
                }
                if (mono.isNotEmpty()) {
                    monoSegments.add(mono)
                }
            } else if (chunks.size == 1) {
                return if (isRiffWave(rawBytes)) rawBytes else wrapPcmAsWav(rawBytes, hintRate, 1, 16)
            }

            if (chunkIdx < chunks.lastIndex) {
                delay(180L)
            }
        }

        if (monoSegments.isEmpty()) {
            throw IllegalStateException("AI TTS did not return playable audio data. Please try again.")
        }

        val combinedMono = stitchMonoSegments(monoSegments, targetSampleRate)
        val mastered = applyStudioClarityChain(combinedMono, targetSampleRate, persona)
        val masteredPcm = encodeFloatToPcm16(mastered)
        return wrapPcmAsWav(masteredPcm, sampleRate = targetSampleRate, channels = 1, bitsPerSample = 16)
    }

    private fun stitchMonoSegments(monoSegments: List<DoubleArray>, sampleRate: Int): DoubleArray {
        if (monoSegments.size == 1) return monoSegments.first()
        val gapSamples = ((sampleRate * 0.14).toInt()).coerceAtLeast(100)
        val totalLength = monoSegments.sumOf { it.size } + gapSamples * (monoSegments.size - 1)
        val stitched = DoubleArray(totalLength)
        var cursor = 0
        monoSegments.forEachIndexed { idx, seg ->
            System.arraycopy(seg, 0, stitched, cursor, seg.size)
            cursor += seg.size
            if (idx < monoSegments.lastIndex) {
                cursor += gapSamples
            }
        }
        return stitched
    }

    fun prepareNarrationText(rawText: String): String {
        val base = rawText
            .replace(TIMECODE_TAG_REGEX, " ")
            .replace(MARKDOWN_NOISE_REGEX, "")
            .replace("—", " ")
            .replace("–", " ")
            .replace(MM_TO_LATIN_REGEX, "$1 $2")
            .replace(LATIN_TO_MM_REGEX, "$1 $2")
            .replace("၊", "၊ ")
            .replace("။", "။ ")

        val hasBurmese = MYANMAR_SCRIPT_REGEX.containsMatchIn(base)
        val withPercent = if (hasBurmese) {
            base.replace(Regex("(\\d+)\\s*%"), "$1 ရာခိုင်နှုန်း ")
        } else {
            base
        }

        return withPercent
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun trimForQuickPreview(rawText: String, maxChars: Int = MAX_PREVIEW_CHARS): String {
        val clean = prepareNarrationText(rawText)
        if (clean.length <= maxChars) return clean
        val slice = clean.substring(0, maxChars)
        val sentenceCut = maxOf(
            slice.lastIndexOf('။'),
            slice.lastIndexOf('.'),
            slice.lastIndexOf('!'),
            slice.lastIndexOf('?')
        )
        if (sentenceCut >= maxChars / 3) {
            return slice.substring(0, sentenceCut + 1).trim()
        }
        val spaceCut = slice.lastIndexOf(' ')
        return if (spaceCut >= maxChars / 2) {
            slice.substring(0, spaceCut).trim()
        } else {
            slice.trim()
        }
    }

    private fun buildTtsPrompt(
        chunkText: String,
        persona: VoicePersona,
        engineMode: AiEngineMode = AiEngineMode.HMA_AI
    ): String {
        val hasBurmese = MYANMAR_SCRIPT_REGEX.containsMatchIn(chunkText)
        val personaDirection = if (persona.genderEn != "Female") {
            "Speak as a seasoned, warm, middle-aged (around 38-45 years old) movie-recap storyteller with authoritative baritone chest resonance and measured, engaging narrative cadence."
        } else {
            "Speak with a crystal-clear, bright, expressive female storyteller vocal tone."
        }
        val engineCadence = if (engineMode == AiEngineMode.HMA_AI) {
            "Deliver with charismatic HMA AI Burmese movie recap storytelling energy—engaging vocal inflections, punchy hook emphasis, and confident narrative presence."
        } else {
            "Deliver with clean, balanced Gemini AI studio narrator pacing—steady, objective, and polished vocal clarity."
        }
        val languageGuidance = if (hasBurmese) {
            """
            Speak standard, broadcast-quality Myanmar (Burmese) pronunciation with crystal-clear syllable separation, accurate tones, and distinct initial/final consonants (including aspirated vs unaspirated sounds).
            Pause briefly at '၊' and breathe naturally at '။'. Speak embedded English terms and numbers smoothly and clearly.
            """.trimIndent()
        } else {
            "Speak in crisp, articulate, broadcast-clarity pronunciation with clean syllable separation and steady vocal energy."
        }
        return """
            Broadcast studio close-mic narration recording: dry vocal booth acoustics, zero reverb, zero room echo, zero background noise.
            Project your voice strongly and confidently at loud broadcast volume from start to finish — never whisper, mumble, rush, or trail off softly at sentence endings.
            $personaDirection
            $engineCadence
            $languageGuidance

            Text to narrate:
            $chunkText
        """.trimIndent()
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeChunkWithRetry(
        model: GenerativeModel?,
        prompt: String,
        chunkText: String,
        persona: VoicePersona,
        engineMode: AiEngineMode
    ): Pair<ByteArray, String> {
        var lastError: Exception? = null
        val retryDelaysMs = longArrayOf(1_000L)

        for (attempt in 0 until TTS_RETRY_ATTEMPTS) {
            currentCoroutineContext().ensureActive()
            try {
                return withTimeout(chunkTimeoutMs) {
                    val override = backendOverride
                    if (override != null) {
                        override.synthesizeGeminiAudio(chunkText, prompt, persona, engineMode)
                    } else {
                        val response = requireNotNull(model).generateContent(prompt)
                        val audioPart = response.inlineDataParts.firstOrNull {
                            it.mimeType.startsWith("audio/", ignoreCase = true)
                        } ?: throw IllegalStateException("AI TTS did not return audio data. Please try again.")
                        audioPart.inlineData to audioPart.mimeType.lowercase()
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastError = e
                } else {
                    throw e
                }
            } catch (e: Exception) {
                lastError = e
                if (!isTransientTtsFailure(e)) {
                    throw e
                }
            }

            if (attempt < retryDelaysMs.size) {
                Log.w(TAG, "TTS attempt ${attempt + 1} failed transiently; retrying in ${retryDelaysMs[attempt]}ms", lastError)
                delay(retryDelaysMs[attempt])
            }
        }
        throw lastError ?: IllegalStateException("AI TTS failed after $TTS_RETRY_ATTEMPTS attempts.")
    }

    internal fun isTransientTtsFailure(e: Exception): Boolean {
        if (isQuotaExceededError(e)) return false
        if (e is RequestTimeoutException || e is IOException) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) {
                return false
            }
            return Regex("\\b(?:503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "timeout", "deadline").any { it in msg }
        }
        return false
    }

    internal fun isQuotaExceededError(e: Throwable): Boolean {
        if (e is QuotaExceededException) return true
        val msg = e.message.orEmpty().lowercase()
        return Regex("\\b429\\b").containsMatchIn(msg) ||
            listOf("quota", "rate limit", "rate-limit", "free_tier_requests", "resource exhausted")
                .any { it in msg }
    }

    internal fun isNetworkOrOfflineError(e: Throwable): Boolean {
        if (e is IOException) return true
        val msg = e.message.orEmpty().lowercase()
        return listOf("unable to resolve host", "failed to connect", "network", "offline", "socket", "timeout")
            .any { it in msg }
    }

    private fun splitLongNarrationChunks(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val chunks = mutableListOf<String>()
        val paragraphs = text.split(Regex("\\n+"))
        val current = StringBuilder()

        fun flushCurrent() {
            val s = current.toString().trim()
            if (s.isNotEmpty()) chunks.add(s)
            current.setLength(0)
        }

        for (para in paragraphs) {
            val trimmedPara = para.trim()
            if (trimmedPara.isEmpty()) continue
            if (current.isNotEmpty() && current.length + 1 + trimmedPara.length <= maxChars) {
                current.append('\n').append(trimmedPara)
                continue
            }
            if (trimmedPara.length <= maxChars) {
                flushCurrent()
                current.append(trimmedPara)
                continue
            }
            // Split oversized paragraph by Burmese '။' or English sentence boundaries
            val sentences = trimmedPara.split(Regex("(?<=[။.!?])\\s*"))
            for (sentence in sentences) {
                val s = sentence.trim()
                if (s.isEmpty()) continue
                if (current.isNotEmpty() && current.length + 1 + s.length > maxChars) {
                    flushCurrent()
                }
                if (s.length <= maxChars) {
                    if (current.isNotEmpty()) current.append(' ')
                    current.append(s)
                } else {
                    flushCurrent()
                    var start = 0
                    while (start < s.length) {
                        val end = (start + maxChars).coerceAtMost(s.length)
                        chunks.add(s.substring(start, end))
                        start = end
                    }
                }
            }
        }
        flushCurrent()
        return chunks.ifEmpty { listOf(text) }
    }

    private fun resampleMonoLinear(input: DoubleArray, srcRate: Int, dstRate: Int): DoubleArray {
        if (srcRate == dstRate || input.size < 2) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = ((input.size.toDouble() / ratio).toInt()).coerceAtLeast(1)
        val out = DoubleArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(input.lastIndex)
            val frac = srcPos - idx0
            out[i] = input[idx0] * (1.0 - frac) + input[idx1] * frac
        }
        return out
    }

    suspend fun synthesizeSamplePreviewWithOutcome(
        persona: VoicePersona,
        uiLanguage: AppUiLanguage,
        customPreviewText: String? = null,
        engineMode: AiEngineMode = AiEngineMode.HMA_AI
    ): SamplePreviewOutcome = withContext(Dispatchers.IO) {
        purgeLegacyLowVolumeCaches()

        val customSnippet = customPreviewText
            ?.takeIf { it.isNotBlank() }
            ?.let { trimForQuickPreview(it, MAX_PREVIEW_CHARS) }
            ?.takeIf { it.isNotBlank() }

        val pronounMm = if (persona.genderEn == "Female") "ကျွန်မက" else "ကျွန်တော်က"
        val studioBrand = engineMode.badgeLabel
        val defaultGreeting = if (uiLanguage == AppUiLanguage.BURMESE) {
            "မင်္ဂလာပါ၊ $pronounMm $studioBrand စတူဒီယိုရဲ့ ${persona.displayNameMm} ပါ။ ဗီဒီယိုနဲ့ စာသားအတွက် ကြည်လင်ပြတ်သားတဲ့ မြန်မာအသံ ထုတ်ပေးပါ့မယ်။"
        } else {
            "Hello, I am ${persona.displayNameEn} on $studioBrand, crystal clear studio voice for your next video recap and narration."
        }

        val targetText = customSnippet ?: defaultGreeting
        val conditionedText = prepareNarrationText(targetText)
        val sampleFile = resolveHdCacheFile(
            engineMode = engineMode,
            persona = persona,
            conditionedText = conditionedText
        )
        if (sampleFile.exists() && sampleFile.length() > 128L) {
            sampleFile.setLastModified(System.currentTimeMillis())
            return@withContext SamplePreviewOutcome(
                file = sampleFile,
                provider = if (persona.isFreeTier) TtsSourceProvider.EDGE_NEURAL_FREE else TtsSourceProvider.GEMINI_AI,
                effectivePersona = persona
            )
        }

        val masteredResult = synthesizeWithSmartFallback(
            conditionedText = conditionedText,
            requestedPersona = persona,
            engineMode = engineMode
        )

        val targetFile = if (masteredResult.allowCache) {
            val cacheTarget = resolveHdCacheFile(
                engineMode = engineMode,
                persona = masteredResult.effectivePersona,
                conditionedText = conditionedText
            )
            writeAtomicCacheFile(cacheTarget, masteredResult.wavBytes)
            pruneHdCacheDirectory()
            cacheTarget
        } else {
            val transientFile = File(context.cacheDir, "offline_preview_${System.currentTimeMillis()}.wav")
            writeAtomicCacheFile(transientFile, masteredResult.wavBytes)
            transientFile
        }

        SamplePreviewOutcome(
            file = targetFile,
            provider = masteredResult.provider,
            effectivePersona = masteredResult.effectivePersona,
            fallbackReason = masteredResult.fallbackReason
        )
    }

    internal fun resolveHdCacheFile(
        engineMode: AiEngineMode,
        persona: VoicePersona,
        conditionedText: String
    ): File {
        val dir = File(context.cacheDir, "hd_tts_cache").apply { mkdirs() }
        val key = sha256Hex("$HD_CACHE_VERSION|${engineMode.id}|${persona.name}|$conditionedText")
        return File(dir, "tts_${HD_CACHE_VERSION}_${engineMode.id}_${persona.name.lowercase()}_$key.wav")
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }

    private fun writeAtomicCacheFile(target: File, bytes: ByteArray) {
        val temp = File(target.parentFile, "${target.name}.tmp")
        runCatching {
            FileOutputStream(temp).use { it.write(bytes) }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }.onFailure {
            runCatching { temp.delete() }
        }
    }

    private fun pruneHdCacheDirectory() {
        runCatching {
            val dir = File(context.cacheDir, "hd_tts_cache")
            val cached = dir.listFiles { _, name ->
                name.startsWith("tts_") && name.endsWith(".wav")
            }?.sortedByDescending { it.lastModified() }.orEmpty()
            cached.drop(MAX_HD_CACHE_FILES).forEach { oldFile -> runCatching { oldFile.delete() } }
        }
    }

    private fun purgeLegacyLowVolumeCaches() {
        runCatching {
            context.cacheDir.listFiles { _, name ->
                name.startsWith("hma_sample_") && name.endsWith(".wav")
            }?.forEach { oldFile -> runCatching { oldFile.delete() } }
            val hdDir = File(context.cacheDir, "hd_tts_cache")
            if (hdDir.exists()) {
                hdDir.listFiles { _, name ->
                    name.startsWith("tts_") && name.endsWith(".wav") && !name.startsWith("tts_${HD_CACHE_VERSION}_")
                }?.forEach { staleFile -> runCatching { staleFile.delete() } }
            }
        }
    }

    private fun readAudioDurationMs(file: File): Long {
        durationReaderOverride?.let { return it(file) }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            retriever.release()
        }
    }

    private data class ParsedPcm(
        val pcmBytes: ByteArray,
        val sampleRate: Int,
        val channels: Int,
        val bitsPerSample: Int
    )

    private fun isRiffWave(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()
    }

    private fun parseWavPcm(wavBytes: ByteArray, fallbackSampleRate: Int): ParsedPcm? {
        if (!isRiffWave(wavBytes)) return null
        val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12
        var channels = 1
        var sampleRate = fallbackSampleRate
        var bitsPerSample = 16
        var audioFormat = 1
        var dataStart = -1
        var dataSize = 0

        while (offset + 8 <= wavBytes.size) {
            val chunkId = String(wavBytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(offset + 4)
            val payloadStart = offset + 8
            if (chunkSize < 0 || payloadStart + chunkSize > wavBytes.size) break
            when (chunkId) {
                "fmt " -> if (chunkSize >= 16) {
                    audioFormat = buf.getShort(payloadStart).toInt() and 0xFFFF
                    channels = (buf.getShort(payloadStart + 2).toInt() and 0xFFFF).coerceAtLeast(1)
                    sampleRate = buf.getInt(payloadStart + 4).coerceIn(8_000, 96_000)
                    bitsPerSample = (buf.getShort(payloadStart + 14).toInt() and 0xFFFF)
                }
                "data" -> {
                    dataStart = payloadStart
                    dataSize = chunkSize
                }
            }
            offset = payloadStart + chunkSize + (chunkSize and 1)
        }

        if (audioFormat != 1 || dataStart < 0 || dataSize <= 0) return null
        val pcm = wavBytes.copyOfRange(dataStart, (dataStart + dataSize).coerceAtMost(wavBytes.size))
        return ParsedPcm(pcmBytes = pcm, sampleRate = sampleRate, channels = channels, bitsPerSample = bitsPerSample)
    }

    private fun extractMonoFloatSamples(pcmBytes: ByteArray, channels: Int): DoubleArray {
        val ch = channels.coerceAtLeast(1)
        val totalFrames = pcmBytes.size / (2 * ch)
        if (totalFrames <= 0) return DoubleArray(0)
        val out = DoubleArray(totalFrames)
        val buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (frame in 0 until totalFrames) {
            var sum = 0.0
            for (c in 0 until ch) {
                val sampleIdx = (frame * ch + c) * 2
                sum += buf.getShort(sampleIdx).toDouble() / 32768.0
            }
            out[frame] = sum / ch.toDouble()
        }
        return out
    }

    private fun applyStudioClarityChain(
        rawSamples: DoubleArray,
        sampleRate: Int,
        persona: VoicePersona
    ): DoubleArray {
        if (rawSamples.size < 32) return rawSamples

        val isFemale = persona.genderEn == "Female"

        // 1. DC Offset Removal
        var mean = 0.0
        for (s in rawSamples) mean += s
        mean /= rawSamples.size.toDouble()
        val dcClean = DoubleArray(rawSamples.size) { i -> rawSamples[i] - mean }

        // 2. Gender-tuned 2-Pole Butterworth High-Pass Filter (Male 95 Hz for baritone body / Female 100 Hz)
        val hpOut = applyButterworthHighPass(
            input = dcClean,
            sampleRate = sampleRate,
            cutoffHz = if (isFemale) 100.0 else 95.0
        )

        // 3. Edge Silence Trimming (leave 45ms cushion so Previews play instantaneously)
        val trimmed = trimLeadingTrailingSilence(hpOut, sampleRate)
        val n = trimmed.size
        if (n < 32) return trimmed

        // 4. Soft Downward Pause Noise Gate (-47 dB floor attenuation so silence stays clean)
        val gated = applySoftPauseNoiseGate(trimmed, sampleRate)

        // 5. Gender-Tuned Burmese Storyteller Vocal Clarity & Speaker-Punch EQ
        val eqOut = if (isFemale) {
            val mudCut = applyPeakingEq(gated, sampleRate, freqHz = 210.0, q = 1.2, gainDb = -1.4)
            val presenceMid = applyPeakingEq(mudCut, sampleRate, freqHz = 1450.0, q = 0.9, gainDb = 2.6)
            val airShelf = applyHighShelfEq(presenceMid, sampleRate, freqHz = 3800.0, gainDb = 4.6)
            // Gentle de-sibilance notch so bright Burmese fricatives sound silky & crisp
            applyPeakingEq(airShelf, sampleRate, freqHz = 6500.0, q = 1.4, gainDb = -2.0)
        } else {
            val chestWarmth = applyPeakingEq(gated, sampleRate, freqHz = 135.0, q = 1.0, gainDb = 2.8)
            val deBox = applyPeakingEq(chestWarmth, sampleRate, freqHz = 280.0, q = 1.2, gainDb = -2.4)
            val storyPresence = applyPeakingEq(deBox, sampleRate, freqHz = 1150.0, q = 0.9, gainDb = 2.0)
            // High-shelf crisp articulation for Burmese storytelling on phone speakers
            applyHighShelfEq(storyPresence, sampleRate, freqHz = 2800.0, gainDb = 3.6)
        }

        // 6. Broadcast Dynamic Voice Compressor (4.2:1 above threshold 0.09) for strong phone-speaker loudness
        val compressed = DoubleArray(n)
        val attackCoeff = Math.exp(-1.0 / (0.005 * sampleRate))
        val releaseCoeff = Math.exp(-1.0 / (0.070 * sampleRate))
        var env = 0.0
        val compThreshold = 0.09
        val ratio = 4.2
        val envTrack = DoubleArray(n)

        for (i in 0 until n) {
            val absS = kotlin.math.abs(eqOut[i])
            env = if (absS > env) {
                attackCoeff * env + (1.0 - attackCoeff) * absS
            } else {
                releaseCoeff * env + (1.0 - releaseCoeff) * absS
            }
            envTrack[i] = env
            val gainComp = if (env > compThreshold) {
                val targetEnv = compThreshold + (env - compThreshold) / ratio
                (targetEnv / env).coerceIn(0.28, 1.0)
            } else {
                1.0
            }
            compressed[i] = eqOut[i] * gainComp
        }

        // 7. Active-Speech Gated Loudness Maximizer to -6.4 dBFS (0.48 RMS)
        var activeSumSq = 0.0
        var activeCount = 0
        for (i in 0 until n) {
            if (envTrack[i] >= 0.045) {
                val v = compressed[i]
                activeSumSq += v * v
                activeCount++
            }
        }
        val activeRms = if (activeCount >= n / 24) {
            kotlin.math.sqrt(activeSumSq / activeCount.toDouble())
        } else {
            var fullSumSq = 0.0
            for (v in compressed) fullSumSq += v * v
            kotlin.math.sqrt(fullSumSq / n.toDouble())
        }.coerceAtLeast(1e-5)

        val broadcastGain = (TARGET_BROADCAST_RMS / activeRms).coerceIn(0.90, 10.0)

        // 8. Warm Soft-Knee Broadcast Peak Limiter (-0.3 dBFS ceiling = 0.968)
        val finalOut = DoubleArray(n)
        val kneeThreshold = 0.72
        for (i in 0 until n) {
            val amplified = compressed[i] * broadcastGain
            val absV = kotlin.math.abs(amplified)
            val limited = if (absV <= kneeThreshold) {
                amplified
            } else {
                val excess = absV - kneeThreshold
                val shaped = kneeThreshold + 0.245 * kotlin.math.tanh(excess / 0.34)
                if (amplified >= 0.0) shaped else -shaped
            }
            finalOut[i] = limited.coerceIn(-0.968, 0.968)
        }

        // 9. 8ms De-Click Fade-In and Fade-Out
        val fadeSamples = ((sampleRate * 0.008).toInt()).coerceIn(1, n / 4)
        for (i in 0 until fadeSamples) {
            val ramp = i.toDouble() / fadeSamples.toDouble()
            finalOut[i] *= ramp
            finalOut[n - 1 - i] *= ramp
        }

        return finalOut
    }

    /**
     * Time-preserving WSOLA pitch shifter: stretches duration by 1/pitchRatio via waveform-aligned
     * overlap-add and resamples cleanly back to the exact original length, shifting vocal F0 & formants
     * without changing speaking tempo.
     */
    private fun applyWsolaPitchShift(
        input: DoubleArray,
        sampleRate: Int,
        semitones: Double
    ): DoubleArray {
        if (kotlin.math.abs(semitones) < 0.05) return input
        val pitchRatio = Math.pow(2.0, semitones / 12.0).coerceIn(0.60, 1.50)
        val stretch = 1.0 / pitchRatio

        var winLen = (sampleRate * 0.030).toInt().coerceAtLeast(256)
        if (winLen % 2 != 0) winLen++
        val halfWin = winLen / 2
        if (input.size < winLen * 2) return input

        val searchRadius = (sampleRate * 0.008).toInt().coerceIn(32, halfWin)
        val hann = DoubleArray(winLen) { i ->
            0.5 * (1.0 - Math.cos(2.0 * Math.PI * i.toDouble() / winLen.toDouble()))
        }

        val stretchedLen = (input.size.toDouble() * stretch).toInt().coerceAtLeast(winLen)
        val stretched = DoubleArray(stretchedLen + winLen)

        // Seed initial frame
        for (k in 0 until winLen) {
            stretched[k] = input[k] * hann[k]
        }
        var prevTailStart = halfWin

        var posS = halfWin
        while (posS + winLen <= stretchedLen) {
            val nomA = (posS.toDouble() / stretch).toInt().coerceIn(0, input.size - winLen)
            val minCand = (nomA - searchRadius).coerceAtLeast(0)
            val maxCand = (nomA + searchRadius).coerceAtMost(input.size - winLen)

            var bestCand = nomA
            var bestCorr = -1e18
            for (cand in minCand..maxCand step 2) {
                var dot = 0.0
                var eRef = 0.0
                var eCand = 0.0
                var k = 0
                while (k < halfWin) {
                    val r = input[prevTailStart + k]
                    val c = input[cand + k]
                    dot += r * c
                    eRef += r * r
                    eCand += c * c
                    k += 2
                }
                val norm = kotlin.math.sqrt((eRef * eCand).coerceAtLeast(1e-12))
                val score = dot / norm
                if (score > bestCorr) {
                    bestCorr = score
                    bestCand = cand
                }
            }

            for (k in 0 until winLen) {
                stretched[posS + k] += input[bestCand + k] * hann[k]
            }
            prevTailStart = (bestCand + halfWin).coerceIn(0, input.size - halfWin)
            posS += halfWin
        }

        // Resample stretched buffer back down to exact input.size (restores 1:1 speed with shifted pitch)
        val out = DoubleArray(input.size)
        val scale = (stretchedLen - 1).toDouble() / (input.size - 1).coerceAtLeast(1).toDouble()
        for (i in out.indices) {
            val srcPos = i * scale
            val idx0 = srcPos.toInt().coerceIn(0, stretchedLen - 1)
            val idx1 = (idx0 + 1).coerceAtMost(stretchedLen - 1)
            val frac = srcPos - idx0
            out[i] = stretched[idx0] * (1.0 - frac) + stretched[idx1] * frac
        }
        return out
    }

    private fun trimLeadingTrailingSilence(samples: DoubleArray, sampleRate: Int): DoubleArray {
        val threshold = 0.008
        var firstSpeech = 0
        while (firstSpeech < samples.size && kotlin.math.abs(samples[firstSpeech]) < threshold) {
            firstSpeech++
        }
        var lastSpeech = samples.lastIndex
        while (lastSpeech > firstSpeech && kotlin.math.abs(samples[lastSpeech]) < threshold) {
            lastSpeech--
        }
        val margin = (sampleRate * 0.05).toInt()
        val startIdx = (firstSpeech - margin).coerceAtLeast(0)
        val endIdx = (lastSpeech + margin).coerceAtMost(samples.lastIndex)
        if (endIdx - startIdx < (sampleRate * 0.25).toInt()) {
            return samples
        }
        return samples.copyOfRange(startIdx, endIdx + 1)
    }

    private fun applySoftPauseNoiseGate(input: DoubleArray, sampleRate: Int): DoubleArray {
        val gateThreshold = 0.0045
        val floorGain = 0.22
        val envAttack = Math.exp(-1.0 / (0.004 * sampleRate))
        val envRelease = Math.exp(-1.0 / (0.060 * sampleRate))
        val gainSmooth = Math.exp(-1.0 / (0.012 * sampleRate))
        var env = 0.0
        var gain = 1.0
        val out = DoubleArray(input.size)
        for (i in input.indices) {
            val absS = kotlin.math.abs(input[i])
            env = if (absS > env) {
                envAttack * env + (1.0 - envAttack) * absS
            } else {
                envRelease * env + (1.0 - envRelease) * absS
            }
            val targetGain = if (env >= gateThreshold) 1.0 else floorGain
            gain = gainSmooth * gain + (1.0 - gainSmooth) * targetGain
            out[i] = input[i] * gain
        }
        return out
    }

    private fun applyButterworthHighPass(
        input: DoubleArray,
        sampleRate: Int,
        cutoffHz: Double
    ): DoubleArray {
        val w0 = 2.0 * Math.PI * cutoffHz.coerceAtMost(sampleRate * 0.3) / sampleRate.toDouble()
        val cosW0 = Math.cos(w0)
        val alpha = Math.sin(w0) / Math.sqrt(2.0) // Butterworth Q = 1/sqrt(2)
        val b0 = (1.0 + cosW0) / 2.0
        val b1 = -(1.0 + cosW0)
        val b2 = (1.0 + cosW0) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha
        return runBiquad(input, b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun applyPeakingEq(
        input: DoubleArray,
        sampleRate: Int,
        freqHz: Double,
        q: Double,
        gainDb: Double
    ): DoubleArray {
        val a = Math.pow(10.0, gainDb / 40.0)
        val w0 = 2.0 * Math.PI * freqHz.coerceAtMost(sampleRate * 0.4) / sampleRate.toDouble()
        val cosW0 = Math.cos(w0)
        val alpha = Math.sin(w0) / (2.0 * q)
        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a
        return runBiquad(input, b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun applyHighShelfEq(
        input: DoubleArray,
        sampleRate: Int,
        freqHz: Double,
        gainDb: Double
    ): DoubleArray {
        val a = Math.pow(10.0, gainDb / 40.0)
        val w0 = 2.0 * Math.PI * freqHz.coerceAtMost(sampleRate * 0.42) / sampleRate.toDouble()
        val cosW0 = Math.cos(w0)
        val sinW0 = Math.sin(w0)
        val slope = 0.85
        val alpha = (sinW0 / 2.0) * Math.sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * Math.sqrt(a) * alpha
        val b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
        return runBiquad(input, b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun runBiquad(
        input: DoubleArray,
        b0: Double,
        b1: Double,
        b2: Double,
        a1: Double,
        a2: Double
    ): DoubleArray {
        val out = DoubleArray(input.size)
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        for (i in input.indices) {
            val x0 = input[i]
            val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            out[i] = y0
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
        }
        return out
    }

    private fun encodeFloatToPcm16(samples: DoubleArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            val quantized = (s.coerceIn(-0.99, 0.99) * 32767.0).toInt().toShort()
            buf.putShort(quantized)
        }
        return bytes
    }

    private fun wrapPcmAsWav(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val totalDataLen = 36 + dataSize

        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk size
            putShort(1.toShort()) // AudioFormat = 1 (PCM)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        out.write(header.array())
        out.write(pcmData)
        return out.toByteArray()
    }
}
