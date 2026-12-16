package com.example.data.media

import android.content.Context
import android.net.Uri
import com.example.ai.DecodedMonoAudio
import com.example.ai.EdgeNeuralTtsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

data class WavClipSegment(
    val file: File,
    val speed: Float = 1.0f
)

object AudioWavStitcher {

    suspend fun exportSegmentsToUri(
        context: Context,
        destinationUri: Uri,
        segments: List<WavClipSegment>,
        interClipGapMs: Long = 140L
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val valid = segments.filter { it.file.exists() && it.file.length() > 44L }
            require(valid.isNotEmpty()) { "No playable audio files available to export." }

            val targetSampleRate: Int
            val monoParts = ArrayList<DoubleArray>(valid.size)

            val firstDecoded = decodeAnyToMonoPcm(valid.first().file)
            targetSampleRate = firstDecoded.sampleRate.coerceIn(8_000, 96_000)

            valid.forEachIndexed { idx, seg ->
                val decoded = if (idx == 0) firstDecoded else decodeAnyToMonoPcm(seg.file)
                var samples = decoded.samples
                if (decoded.sampleRate != targetSampleRate) {
                    samples = resampleMonoLinear(samples, decoded.sampleRate, targetSampleRate)
                }
                val spd = seg.speed.coerceIn(0.5f, 2.0f)
                if (abs(spd - 1.0f) > 0.02f) {
                    samples = applyWsolaTimeScale(samples, targetSampleRate, spd.toDouble())
                }
                if (samples.isNotEmpty()) {
                    applyEdgeDeClick(samples, targetSampleRate, edgeMs = 4.0)
                    monoParts.add(samples)
                }
            }

            require(monoParts.isNotEmpty()) { "Decoded audio contained no samples." }

            val combined = stitchMonoSegments(monoParts, targetSampleRate, interClipGapMs)
            val pcmBytes = encodeFloatToPcm16(combined)
            val wavBytes = wrapPcmAsWav(pcmBytes, sampleRate = targetSampleRate, channels = 1, bitsPerSample = 16)

            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                out.write(wavBytes)
                out.flush()
            } ?: throw IOException("Unable to open destination file for writing.")
            Unit
        }
    }

    private fun decodeAnyToMonoPcm(file: File): DecodedMonoAudio {
        parseDirectWavIfSimplePcm16(file)?.let { return it }
        return EdgeNeuralTtsProvider.decodeAudioFileToMonoPcm(file)
    }

    private fun parseDirectWavIfSimplePcm16(file: File): DecodedMonoAudio? {
        return runCatching {
            if (file.length() > 64L * 1024L * 1024L) return null
            val bytes = file.readBytes()
            if (bytes.size < 44) return null
            if (bytes[0] != 'R'.code.toByte() ||
                bytes[1] != 'I'.code.toByte() ||
                bytes[2] != 'F'.code.toByte() ||
                bytes[3] != 'F'.code.toByte() ||
                bytes[8] != 'W'.code.toByte() ||
                bytes[9] != 'A'.code.toByte() ||
                bytes[10] != 'V'.code.toByte() ||
                bytes[11] != 'E'.code.toByte()
            ) {
                return null
            }

            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            var offset = 12
            var audioFormat = 1
            var channels = 1
            var sampleRate = 24_000
            var bitsPerSample = 16
            var dataStart = -1
            var dataSize = 0

            while (offset + 8 <= bytes.size) {
                val id = String(bytes, offset, 4, Charsets.US_ASCII)
                val size = buf.getInt(offset + 4)
                val payload = offset + 8
                if (size < 0 || payload + size > bytes.size) break
                when (id) {
                    "fmt " -> if (size >= 16) {
                        audioFormat = buf.getShort(payload).toInt() and 0xFFFF
                        channels = (buf.getShort(payload + 2).toInt() and 0xFFFF).coerceAtLeast(1)
                        sampleRate = buf.getInt(payload + 4).coerceIn(8_000, 96_000)
                        bitsPerSample = buf.getShort(payload + 14).toInt() and 0xFFFF
                    }
                    "data" -> {
                        dataStart = payload
                        dataSize = size
                    }
                }
                offset = payload + size + (size and 1)
            }

            if (audioFormat != 1 || bitsPerSample != 16 || dataStart < 0 || dataSize <= 0) {
                return null
            }

            val frameBytes = 2 * channels
            val totalFrames = (dataSize.coerceAtMost(bytes.size - dataStart)) / frameBytes
            if (totalFrames <= 0) return null

            val mono = DoubleArray(totalFrames)
            for (frame in 0 until totalFrames) {
                var sum = 0.0
                for (c in 0 until channels) {
                    sum += buf.getShort(dataStart + frame * frameBytes + c * 2).toDouble() / 32768.0
                }
                mono[frame] = sum / channels.toDouble()
            }
            DecodedMonoAudio(samples = mono, sampleRate = sampleRate)
        }.getOrNull()
    }

    /**
     * Time-preserving WSOLA time-scale modification: adjusts speaking tempo by [speed] (0.5x..2.0x)
     * while keeping vocal pitch and formants unchanged.
     */
    private fun applyWsolaTimeScale(
        input: DoubleArray,
        sampleRate: Int,
        speed: Double
    ): DoubleArray {
        val clampedSpeed = speed.coerceIn(0.5, 2.0)
        if (abs(clampedSpeed - 1.0) < 0.02) return input

        val stretch = 1.0 / clampedSpeed
        var winLen = (sampleRate * 0.030).toInt().coerceAtLeast(256)
        if (winLen % 2 != 0) winLen++
        val halfWin = winLen / 2
        if (input.size < winLen * 2) return input

        val searchRadius = (sampleRate * 0.008).toInt().coerceIn(32, halfWin)
        val hann = DoubleArray(winLen) { i ->
            0.5 * (1.0 - cos(2.0 * Math.PI * i.toDouble() / winLen.toDouble()))
        }

        val outLen = (input.size.toDouble() * stretch).toInt().coerceAtLeast(winLen)
        val out = DoubleArray(outLen + winLen)

        for (k in 0 until winLen) {
            out[k] = input[k] * hann[k]
        }
        var prevTailStart = halfWin
        var posS = halfWin

        while (posS + winLen <= outLen) {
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
                val norm = sqrt((eRef * eCand).coerceAtLeast(1e-12))
                val score = dot / norm
                if (score > bestCorr) {
                    bestCorr = score
                    bestCand = cand
                }
            }

            for (k in 0 until winLen) {
                out[posS + k] += input[bestCand + k] * hann[k]
            }
            prevTailStart = (bestCand + halfWin).coerceIn(0, input.size - halfWin)
            posS += halfWin
        }

        return out.copyOf(outLen)
    }

    private fun resampleMonoLinear(input: DoubleArray, srcRate: Int, dstRate: Int): DoubleArray {
        if (srcRate == dstRate || input.size < 2) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = (input.size.toDouble() / ratio).toInt().coerceAtLeast(1)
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

    private fun applyEdgeDeClick(samples: DoubleArray, sampleRate: Int, edgeMs: Double) {
        val fadeSamples = ((sampleRate * edgeMs / 1000.0).toInt()).coerceIn(1, samples.size / 4)
        for (i in 0 until fadeSamples) {
            val ramp = i.toDouble() / fadeSamples.toDouble()
            samples[i] *= ramp
            samples[samples.lastIndex - i] *= ramp
        }
    }

    private fun stitchMonoSegments(
        segments: List<DoubleArray>,
        sampleRate: Int,
        gapMs: Long
    ): DoubleArray {
        if (segments.size == 1) return segments.first()
        val gapSamples = ((sampleRate * (gapMs.coerceAtLeast(0L) / 1000.0)).toInt()).coerceAtLeast(0)
        val totalLen = segments.sumOf { it.size } + gapSamples * (segments.size - 1)
        val out = DoubleArray(totalLen)
        var cursor = 0
        segments.forEachIndexed { idx, seg ->
            System.arraycopy(seg, 0, out, cursor, seg.size)
            cursor += seg.size
            if (idx < segments.lastIndex) {
                cursor += gapSamples
            }
        }
        return out
    }

    private fun encodeFloatToPcm16(samples: DoubleArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            val q = (s.coerceIn(-0.99, 0.99) * 32767.0).toInt().toShort()
            buf.putShort(q)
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
            putInt(16)
            putShort(1.toShort())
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
