package com.example.ai

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import com.example.data.model.AiEngineMode
import com.example.data.model.VoicePersona
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val EDGE_TAG = "EdgeNeuralTtsProvider"
private const val TRUSTED_CLIENT_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
private const val WIN_EPOCH_SECONDS = 11_644_473_600L
private const val TICKS_PER_SECOND = 10_000_000L
private const val FIVE_MINUTES_IN_TICKS = 3_000_000_000L
private const val EDGE_ORIGIN = "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold"
private const val EDGE_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.3650.75"
private const val MOBILE_BACKUP_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
private const val DECODE_TIMEOUT_MS = 18_000L

private data class EdgeEndpointTarget(
    val hostUrl: String,
    val gecVersion: String
)

data class DecodedMonoAudio(
    val samples: DoubleArray,
    val sampleRate: Int,
    val hasDistinctGenderVoice: Boolean = true
)

class EdgeNeuralTtsProvider(private val context: Context) {

    @Volatile
    private var clockSkewMs: Long = 0L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(24, TimeUnit.SECONDS)
            .writeTimeout(24, TimeUnit.SECONDS)
            .build()
    }

    suspend fun synthesizeToMonoPcm(
        text: String,
        persona: VoicePersona,
        engineMode: AiEngineMode
    ): DecodedMonoAudio = withContext(Dispatchers.IO) {
        val voiceName = when {
            persona == VoicePersona.THIHA_FREE -> "my-MM-ThihaNeural"
            persona == VoicePersona.NILAR_FREE -> "my-MM-NilarNeural"
            persona.genderEn == "Female" -> "my-MM-NilarNeural"
            else -> "my-MM-ThihaNeural"
        }
        val rate = when {
            persona == VoicePersona.THIHA_FREE || persona.genderEn != "Female" -> "-6%"
            engineMode == AiEngineMode.HMA_AI -> "+2%"
            else -> "+0%"
        }

        val endpoints = listOf(
            EdgeEndpointTarget(
                hostUrl = "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1",
                gecVersion = "1-143.0.3650.75"
            ),
            EdgeEndpointTarget(
                hostUrl = "wss://api.msedgeservices.com/tts/cognitiveservices/websocket/v1",
                gecVersion = "1-143.0.3650.75"
            ),
            EdgeEndpointTarget(
                hostUrl = "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1",
                gecVersion = "1-130.0.2849.68"
            )
        )
        var lastErr: Exception? = null
        var mp3Bytes: ByteArray? = null

        for (target in endpoints) {
            val attemptsForTarget = if (clockSkewMs != 0L) 1 else 2
            for (attempt in 0 until attemptsForTarget) {
                try {
                    mp3Bytes = withTimeout(22_000L) {
                        fetchEdgeAudioMp3(
                            text = text,
                            voiceName = voiceName,
                            rate = rate,
                            target = target
                        )
                    }
                    if (mp3Bytes.isNotEmpty()) break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastErr = e
                    Log.w(EDGE_TAG, "Edge Neural TTS failed on ${target.hostUrl} (${target.gecVersion})", e)
                    if (e.message?.contains("403") != true || attempt >= attemptsForTarget - 1) {
                        break
                    }
                }
            }
            if (mp3Bytes?.isNotEmpty() == true) break
        }

        val audioData = mp3Bytes?.takeIf { it.isNotEmpty() }
            ?: throw (lastErr ?: IOException("Unable to reach Edge Neural TTS server."))

        val decoded = withTimeout(DECODE_TIMEOUT_MS + 2_000L) {
            runInterruptible(Dispatchers.IO) {
                decodeMp3BytesToMonoPcm(audioData)
            }
        }
        decoded.copy(hasDistinctGenderVoice = true)
    }

    suspend fun synthesizeBackupBurmeseToMonoPcm(
        text: String
    ): DecodedMonoAudio = withContext(Dispatchers.IO) {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "Empty text for online Burmese backup TTS." }
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val url = "https://translate.google.com/translate_tts?ie=UTF-8&q=$encoded&tl=my&client=tw-ob"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", MOBILE_BACKUP_UA)
            .header("Referer", "https://translate.google.com/")
            .build()

        val mp3Bytes = withTimeout(18_000L) {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Online Burmese backup TTS HTTP ${response.code}")
                }
                val bytes = response.body?.bytes()
                    ?: throw IOException("Empty body from online Burmese backup TTS.")
                if (bytes.size < 128) {
                    throw IOException("Invalid audio payload from online Burmese backup TTS.")
                }
                bytes
            }
        }
        val decoded = withTimeout(DECODE_TIMEOUT_MS + 2_000L) {
            runInterruptible(Dispatchers.IO) {
                decodeMp3BytesToMonoPcm(mp3Bytes)
            }
        }
        decoded.copy(hasDistinctGenderVoice = false)
    }

    private suspend fun fetchEdgeAudioMp3(
        text: String,
        voiceName: String,
        rate: String,
        target: EdgeEndpointTarget
    ): ByteArray = suspendCancellableCoroutine { cont ->
        val connectionId = UUID.randomUUID().toString().replace("-", "")
        val secMsGec = generateSecMsGec()
        val url = "${target.hostUrl}" +
            "?TrustedClientToken=$TRUSTED_CLIENT_TOKEN" +
            "&Sec-MS-GEC=$secMsGec" +
            "&Sec-MS-GEC-Version=${target.gecVersion}" +
            "&ConnectionId=$connectionId"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", EDGE_USER_AGENT)
            .header("Origin", EDGE_ORIGIN)
            .header("Pragma", "no-cache")
            .header("Cache-Control", "no-cache")
            .build()

        val audioOut = ByteArrayOutputStream()
        var settled = false

        val webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val timestamp = formatEdgeTimestamp()
                val configPayload = buildSpeechConfigMessage(timestamp)
                val ssmlPayload = buildSsmlMessage(
                    requestId = connectionId,
                    timestamp = timestamp,
                    voiceName = voiceName,
                    rate = rate,
                    text = text
                )
                webSocket.send(configPayload)
                webSocket.send(ssmlPayload)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text.contains("Path:turn.end")) {
                    if (!settled && cont.isActive) {
                        settled = true
                        val collected = audioOut.toByteArray()
                        runCatching { webSocket.close(1000, "done") }
                        if (collected.isNotEmpty()) {
                            cont.resume(collected)
                        } else {
                            cont.resumeWithException(IOException("Edge Neural TTS returned empty audio stream."))
                        }
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val raw = bytes.toByteArray()
                if (raw.size < 2) return
                val headerLen = ((raw[0].toInt() and 0xFF) shl 8) or (raw[1].toInt() and 0xFF)
                val payloadStart = 2 + headerLen
                if (payloadStart <= raw.size) {
                    val header = String(raw, 2, headerLen, Charsets.UTF_8)
                    if (header.contains("Path:audio", ignoreCase = true) && payloadStart < raw.size) {
                        audioOut.write(raw, payloadStart, raw.size - payloadStart)
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                syncClockSkewFromResponse(response)
                if (!settled && cont.isActive) {
                    settled = true
                    val statusInfo = response?.let { " (HTTP ${it.code})" }.orEmpty()
                    cont.resumeWithException(
                        IOException("Edge Neural TTS error$statusInfo: ${t.message}", t)
                    )
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!settled && cont.isActive) {
                    settled = true
                    val collected = audioOut.toByteArray()
                    if (collected.isNotEmpty()) {
                        cont.resume(collected)
                    } else {
                        cont.resumeWithException(IOException("Edge Neural TTS closed prematurely ($code: $reason)"))
                    }
                }
            }
        })

        cont.invokeOnCancellation {
            runCatching { webSocket.cancel() }
        }
    }

    private fun syncClockSkewFromResponse(response: Response?) {
        val dateHeader = response?.header("Date") ?: return
        runCatching {
            val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US)
            val parsed = fmt.parse(dateHeader) ?: return
            val skew = parsed.time - System.currentTimeMillis()
            if (kotlin.math.abs(skew) > 5_000L) {
                clockSkewMs = skew
                Log.w(EDGE_TAG, "Adjusted Edge TTS clock skew by ${skew}ms from HTTP Date")
            }
        }
    }

    private fun generateSecMsGec(): String {
        val unixSeconds = (System.currentTimeMillis() + clockSkewMs) / 1000L
        val ticksTotal = (unixSeconds + WIN_EPOCH_SECONDS) * TICKS_PER_SECOND
        val roundedTicks = ticksTotal - (ticksTotal % FIVE_MINUTES_IN_TICKS)
        val raw = "$roundedTicks$TRUSTED_CLIENT_TOKEN"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.US_ASCII))
        return digest.joinToString("") { "%02X".format(it) }
    }

    private fun formatEdgeTimestamp(): String {
        val sdf = SimpleDateFormat("EEE MMM dd yyyy HH:mm:ss 'GMT+0000 (Coordinated Universal Time)'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(System.currentTimeMillis() + clockSkewMs))
    }

    private fun buildSpeechConfigMessage(timestamp: String): String =
        "X-Timestamp:$timestamp\r\n" +
            "Content-Type:application/json; charset=utf-8\r\n" +
            "Path:speech.config\r\n\r\n" +
            """{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":"false","wordBoundaryEnabled":"false"},"outputFormat":"audio-24khz-96kbitrate-mono-mp3"}}}}"""

    private fun buildSsmlMessage(
        requestId: String,
        timestamp: String,
        voiceName: String,
        rate: String,
        text: String
    ): String {
        val escaped = escapeSsml(text)
        val isThiha = voiceName.contains("Thiha", ignoreCase = true)
        val pitchTag = if (isThiha) "-14Hz" else "+2Hz"
        val commaBreakMs = if (isThiha) 140 else 90
        val periodBreakMs = if (isThiha) 260 else 180
        val withPauses = escaped
            .replace("၊", "၊<break time='${commaBreakMs}ms'/>")
            .replace("။", "။<break time='${periodBreakMs}ms'/>")
        val ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='my-MM'>" +
            "<voice name='$voiceName'><prosody pitch='$pitchTag' rate='$rate' volume='+0%'>$withPauses</prosody></voice>" +
            "</speak>"
        return "X-RequestId:$requestId\r\n" +
            "Content-Type:application/ssml+xml\r\n" +
            "X-Timestamp:$timestamp\r\n" +
            "Path:ssml\r\n\r\n" +
            ssml
    }

    private fun escapeSsml(raw: String): String {
        val sb = StringBuilder(raw.length + 16)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\t') {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private fun decodeMp3BytesToMonoPcm(mp3Bytes: ByteArray): DecodedMonoAudio {
        val tempMp3 = File(context.cacheDir, "edge_tmp_${UUID.randomUUID()}.mp3")
        try {
            FileOutputStream(tempMp3).use { it.write(mp3Bytes) }
            return decodeAudioFileToMonoPcm(tempMp3)
        } finally {
            runCatching { tempMp3.delete() }
        }
    }

    companion object {
        fun decodeAudioFileToMonoPcm(audioFile: File): DecodedMonoAudio {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(audioFile.absolutePath)
                var audioTrackIndex = -1
                var inputFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        inputFormat = fmt
                        break
                    }
                }
                if (audioTrackIndex < 0 || inputFormat == null) {
                    throw IOException("No audio track found in decoded file.")
                }

                extractor.selectTrack(audioTrackIndex)
                val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
                var sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else {
                    24_000
                }
                var channels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                } else {
                    1
                }

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(inputFormat, null, null, 0)
                codec.start()

                val pcmOut = ByteArrayOutputStream()
                val info = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false
                val deadlineNs = System.nanoTime() + DECODE_TIMEOUT_MS * 1_000_000L

                while (!sawOutputEos) {
                    if (Thread.currentThread().isInterrupted) {
                        throw IOException("Audio decode was interrupted.")
                    }
                    if (System.nanoTime() > deadlineNs) {
                        throw IOException("Audio decode timed out after ${DECODE_TIMEOUT_MS}ms.")
                    }
                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val chunk = ByteArray(info.size)
                                outBuf.get(chunk)
                                pcmOut.write(chunk)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEos = true
                            }
                        }
                    }
                }

                val rawPcm = pcmOut.toByteArray()
                val totalFrames = rawPcm.size / (2 * channels)
                if (totalFrames <= 0) {
                    throw IOException("Decoded audio stream was empty.")
                }
                val mono = DoubleArray(totalFrames)
                val buf = ByteBuffer.wrap(rawPcm).order(ByteOrder.LITTLE_ENDIAN)
                for (frame in 0 until totalFrames) {
                    var sum = 0.0
                    for (c in 0 until channels) {
                        sum += buf.getShort((frame * channels + c) * 2).toDouble() / 32768.0
                    }
                    mono[frame] = sum / channels.toDouble()
                }
                return DecodedMonoAudio(samples = mono, sampleRate = sampleRate)
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }
    }
}
