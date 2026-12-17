package com.example.ai

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.model.VoicePersona
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val OFFLINE_TAG = "AndroidOfflineTts"

class AndroidOfflineTtsProvider(private val context: Context) {

    suspend fun synthesizeToMonoPcm(
        text: String,
        persona: VoicePersona
    ): DecodedMonoAudio {
        var tts: TextToSpeech? = null
        val tempWav = File(context.cacheDir, "offline_tts_${UUID.randomUUID()}.wav")

        try {
            val initDeferred = CompletableDeferred<Int>()
            val instance = withContext(Dispatchers.Main) {
                TextToSpeech(context.applicationContext) { status ->
                    initDeferred.complete(status)
                }
            }
            tts = instance

            val status = withTimeout(6_000L) { initDeferred.await() }
            if (status != TextToSpeech.SUCCESS) {
                throw IOException("Device offline TextToSpeech engine failed to initialize.")
            }

            val matchedGender = withContext(Dispatchers.Main) {
                configureMyanmarVoice(instance, persona)
            }

            val utteranceId = "hma_offline_${UUID.randomUUID()}"
            withTimeout(22_000L) {
                synthesizeToTempWav(instance, text, tempWav, utteranceId)
            }

            if (!tempWav.exists() || tempWav.length() <= 44L) {
                throw IOException("Offline TextToSpeech produced no audio data.")
            }

            return withContext(Dispatchers.IO) {
                EdgeNeuralTtsProvider.decodeAudioFileToMonoPcm(tempWav)
                    .copy(hasDistinctGenderVoice = matchedGender)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(OFFLINE_TAG, "Offline Android TTS fallback failed", e)
            throw IOException("Offline device voice synthesis unavailable: ${e.localizedMessage}", e)
        } finally {
            runCatching { tempWav.delete() }
            val toShutdown = tts
            if (toShutdown != null) {
                withContext(NonCancellable + Dispatchers.Main) {
                    runCatching {
                        toShutdown.stop()
                        toShutdown.shutdown()
                    }
                }
            }
        }
    }

    private fun configureMyanmarVoice(tts: TextToSpeech, persona: VoicePersona): Boolean {
        val mmFull = Locale.forLanguageTag("my-MM")
        val mmLang = Locale.forLanguageTag("my")
        val availability = tts.isLanguageAvailable(mmFull)
        val targetLocale = when {
            availability >= TextToSpeech.LANG_AVAILABLE -> mmFull
            tts.isLanguageAvailable(mmLang) >= TextToSpeech.LANG_AVAILABLE -> mmLang
            else -> throw IOException("Burmese offline voice pack (my-MM) is not installed on this device.")
        }
        tts.language = targetLocale

        var matchedGenderVoice = false
        val wantFemale = persona.genderEn == "Female"
        runCatching {
            val voices = tts.voices.orEmpty()
            val burmeseVoices = voices.filter { v ->
                v.locale.language.equals("my", ignoreCase = true) ||
                    v.name.contains("my-mm", ignoreCase = true) ||
                    v.name.contains("burmese", ignoreCase = true)
            }
            val candidate = burmeseVoices
                .sortedByDescending { v ->
                    var score = 0
                    if (!v.isNetworkConnectionRequired) score += 2
                    val lower = v.name.lowercase()
                    if (wantFemale && (lower.contains("female") || lower.contains("nilar") || lower.contains("-a") || lower.contains("-c"))) {
                        score += 3
                    } else if (!wantFemale && (lower.contains("male") || lower.contains("thiha") || lower.contains("-b") || lower.contains("-d"))) {
                        score += 3
                    }
                    score
                }
                .firstOrNull()
            if (candidate != null) {
                tts.voice = candidate
                val lower = candidate.name.lowercase()
                matchedGenderVoice = if (wantFemale) {
                    lower.contains("female") || lower.contains("nilar") || lower.contains("-a") || lower.contains("-c")
                } else {
                    lower.contains("male") || lower.contains("thiha") || lower.contains("-b") || lower.contains("-d")
                }
            }
        }

        if (wantFemale) {
            tts.setPitch(1.04f)
        } else if (matchedGenderVoice) {
            tts.setPitch(0.94f)
        } else {
            // Leave offline pitch neutral so WSOLA DSP handles clean baritone Male shift without double-lowering
            tts.setPitch(1.0f)
        }
        tts.setSpeechRate(if (wantFemale) 1.0f else 0.93f)
        return matchedGenderVoice
    }

    private suspend fun synthesizeToTempWav(
        tts: TextToSpeech,
        text: String,
        outFile: File,
        utteranceId: String
    ) = suspendCancellableCoroutine<Unit> { cont ->
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit

            override fun onDone(id: String?) {
                if (id == utteranceId && cont.isActive) {
                    cont.resume(Unit)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId && cont.isActive) {
                    cont.resumeWithException(IOException("Offline TextToSpeech synthesis error."))
                }
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId && cont.isActive) {
                    cont.resumeWithException(IOException("Offline TextToSpeech synthesis failed (code $errorCode)."))
                }
            }
        })

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val enqueueStatus = tts.synthesizeToFile(text, params, outFile, utteranceId)
        if (enqueueStatus != TextToSpeech.SUCCESS && cont.isActive) {
            cont.resumeWithException(IOException("Unable to queue offline TextToSpeech request."))
        }

        cont.invokeOnCancellation {
            runCatching { tts.stop() }
        }
    }
}
