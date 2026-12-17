package com.example.data.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.ExternalSubtitleFormat
import com.example.data.model.ExternalSubtitleTrack
import com.example.data.model.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.ceil

private const val MAX_SUBTITLE_BYTES = 10L * 1024L * 1024L

object ExternalSubtitleParser {

    private val ARROW_RANGE_REGEX = Regex(
        """^\s*((?:\d{1,2}:)?\d{1,2}:\d{2}(?:[,.]\d{1,3})?)\s*-->\s*((?:\d{1,2}:)?\d{1,2}:\d{2}(?:[,.]\d{1,3})?).*$"""
    )

    private val BRACKET_RANGE_REGEX = Regex(
        """^\s*[\[(]?\s*((?:\d{1,2}:)?\d{1,2}:\d{2}(?:[,.]\d{1,3})?)\s*(?:-|to|–|~)\s*((?:\d{1,2}:)?\d{1,2}:\d{2}(?:[,.]\d{1,3})?)\s*[\])]?\s*[:|\-–]?\s*(.+)$"""
    )

    private val SINGLE_TIMESTAMP_REGEX = Regex(
        """^\s*[\[(]?\s*((?:\d{1,2}:)?\d{1,2}:\d{2}(?:[,.]\d{1,3})?)\s*[\])]?\s*(?:\||:|\-|–|\s+)\s*(.+)$"""
    )

    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val ASS_OVERRIDE_REGEX = Regex("""\{\\[^}]+\}""")

    suspend fun parseFromUri(
        context: Context,
        uri: Uri
    ): ExternalSubtitleTrack = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val rawBytes = readBytesBounded(context, uri)
            ?: throw IllegalArgumentException("Could not open subtitle file.")

        if (rawBytes.isEmpty()) {
            throw IllegalArgumentException("Selected subtitle file is empty.")
        }

        val text = decodeSubtitleBytes(rawBytes)
        parseText(text = text, fileName = displayName)
    }

    private fun decodeSubtitleBytes(rawBytes: ByteArray): String {
        val hasUtf16LeBom = rawBytes.size >= 2 &&
            rawBytes[0] == 0xFF.toByte() && rawBytes[1] == 0xFE.toByte()
        if (hasUtf16LeBom) {
            return String(rawBytes, 2, rawBytes.size - 2, Charsets.UTF_16LE).removePrefix("\uFEFF")
        }

        val hasUtf16BeBom = rawBytes.size >= 2 &&
            rawBytes[0] == 0xFE.toByte() && rawBytes[1] == 0xFF.toByte()
        if (hasUtf16BeBom) {
            return String(rawBytes, 2, rawBytes.size - 2, Charsets.UTF_16BE).removePrefix("\uFEFF")
        }

        val hasUtf8Bom = rawBytes.size >= 3 &&
            rawBytes[0] == 0xEF.toByte() && rawBytes[1] == 0xBB.toByte() && rawBytes[2] == 0xBF.toByte()
        if (hasUtf8Bom) {
            return String(rawBytes, 3, rawBytes.size - 3, Charsets.UTF_8).removePrefix("\uFEFF")
        }

        val probeLen = rawBytes.size.coerceAtMost(2048)
        var nullByteCount = 0
        var evenNulls = 0
        var oddNulls = 0
        for (i in 0 until probeLen) {
            if (rawBytes[i] == 0.toByte()) {
                nullByteCount++
                if (i % 2 == 0) evenNulls++ else oddNulls++
            }
        }
        if (nullByteCount > 8) {
            return when {
                oddNulls >= probeLen / 5 && evenNulls <= oddNulls / 3 ->
                    String(rawBytes, Charsets.UTF_16LE).removePrefix("\uFEFF")
                evenNulls >= probeLen / 5 && oddNulls <= evenNulls / 3 ->
                    String(rawBytes, Charsets.UTF_16BE).removePrefix("\uFEFF")
                else -> throw IllegalArgumentException(
                    "Binary subtitle files are not supported. Please select a text .srt, .vub, or .vtt file."
                )
            }
        }

        return rawBytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
    }

    fun parseText(
        text: String,
        fileName: String
    ): ExternalSubtitleTrack {
        val detectedFormat = detectFormat(fileName, text)
        val normalized = text
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()

        if (normalized.isEmpty()) {
            throw IllegalArgumentException("Subtitle file has no readable text.")
        }

        val cues = if (ARROW_RANGE_REGEX.containsMatchIn(normalized.replace("\n", "\n"))) {
            // Check line-by-line for SRT/VTT arrows first, then fallback to VUB timed lines
            val arrowCues = parseArrowCues(normalized)
            if (arrowCues.isNotEmpty()) arrowCues else parseTimedTranscriptLines(normalized)
        } else {
            val arrowCues = parseArrowCues(normalized)
            if (arrowCues.isNotEmpty()) arrowCues else parseTimedTranscriptLines(normalized)
        }

        if (cues.isEmpty()) {
            throw IllegalArgumentException(
                "No valid timestamps found in $fileName. Use .srt, .vtt, or timed .vub subtitle text."
            )
        }

        val cleaned = deduplicateAndSort(cues)
        return ExternalSubtitleTrack(
            fileName = fileName,
            format = detectedFormat,
            cues = cleaned,
            offsetMs = 0L
        )
    }

    fun formatDialogueBlockForPrompt(
        cues: List<SubtitleCue>,
        maxChars: Int = 3_600
    ): String {
        if (cues.isEmpty()) return ""
        val selected = if (cues.size <= 70) {
            cues
        } else {
            val step = ceil(cues.size / 70.0).toInt().coerceAtLeast(1)
            cues.filterIndexed { index, _ -> index % step == 0 || index == cues.lastIndex }
        }

        val sb = StringBuilder()
        for (cue in selected) {
            val line = "[${formatCompactTime(cue.startMs)}] ${cue.text.trim()}"
            if (sb.length + line.length + 1 > maxChars) {
                break
            }
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(line)
        }
        return sb.toString()
    }

    fun extractSpeakerHints(cues: List<SubtitleCue>): Pair<Int, String> {
        if (cues.isEmpty()) return 0 to ""
        val namedSpeakers = linkedSetOf<String>()
        val colonPrefixRegex = Regex("""^([A-Za-z\u1000-\u109F][A-Za-z0-9\u1000-\u109F ._-]{1,22}):\s+.+$""")
        val bracketPrefixRegex = Regex("""^[\[(]([A-Za-z\u1000-\u109F][A-Za-z0-9\u1000-\u109F ._-]{1,22})[\])]:?\s+.+$""")
        var turnDashCount = 0

        for (cue in cues) {
            val t = cue.text.trim()
            if (t.startsWith("-") || t.contains(" - ")) {
                turnDashCount++
            }
            val colonMatch = colonPrefixRegex.matchEntire(t)
            if (colonMatch != null) {
                namedSpeakers.add(colonMatch.groupValues[1].trim())
            } else {
                val bracketMatch = bracketPrefixRegex.matchEntire(t)
                if (bracketMatch != null) {
                    namedSpeakers.add(bracketMatch.groupValues[1].trim())
                }
            }
        }

        if (namedSpeakers.isNotEmpty()) {
            val formatted = namedSpeakers.take(6).mapIndexed { index, name ->
                "V${index + 1} = $name"
            }.joinToString("; ")
            return namedSpeakers.size to formatted
        }
        val estimatedVoices = if (turnDashCount >= 2) 2 else 0
        return estimatedVoices to ""
    }

    private fun detectFormat(fileName: String, content: String): ExternalSubtitleFormat {
        val lower = fileName.lowercase(Locale.US)
        return when {
            lower.endsWith(".vub") -> ExternalSubtitleFormat.VUB
            lower.endsWith(".vtt") -> ExternalSubtitleFormat.VTT
            lower.endsWith(".srt") -> ExternalSubtitleFormat.SRT
            content.trimStart().startsWith("WEBVTT", ignoreCase = true) -> ExternalSubtitleFormat.VTT
            SINGLE_TIMESTAMP_REGEX.containsMatchIn(content.lines().firstOrNull { it.isNotBlank() }.orEmpty()) ->
                ExternalSubtitleFormat.VUB
            else -> ExternalSubtitleFormat.SRT
        }
    }

    private fun parseArrowCues(text: String): List<SubtitleCue> {
        val lines = text.lines()
        val result = mutableListOf<SubtitleCue>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.equals("WEBVTT", ignoreCase = true) ||
                line.startsWith("NOTE", ignoreCase = true) ||
                line.startsWith("STYLE", ignoreCase = true) ||
                line.startsWith("REGION", ignoreCase = true)
            ) {
                while (i < lines.size && lines[i].isNotBlank()) i++
                i++
                continue
            }

            val match = ARROW_RANGE_REGEX.matchEntire(line)
            if (match != null) {
                val startMs = parseTimestampMs(match.groupValues[1])
                val endMs = parseTimestampMs(match.groupValues[2])
                i++
                val body = StringBuilder()
                while (i < lines.size && lines[i].isNotBlank()) {
                    val cleanedLine = cleanCueText(lines[i])
                    if (cleanedLine.isNotEmpty()) {
                        if (body.isNotEmpty()) body.append(' ')
                        body.append(cleanedLine)
                    }
                    i++
                }
                val finalText = body.toString().trim()
                if (startMs != null && endMs != null && finalText.isNotEmpty()) {
                    result.add(
                        SubtitleCue(
                            startMs = startMs.coerceAtLeast(0L),
                            endMs = endMs.coerceAtLeast(startMs + 400L),
                            text = finalText
                        )
                    )
                }
            }
            i++
        }
        return result
    }

    private fun parseTimedTranscriptLines(text: String): List<SubtitleCue> {
        val lines = text.lines()
        val pendingSingle = mutableListOf<Pair<Long, String>>()
        val explicitRangeCues = mutableListOf<SubtitleCue>()

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.all { it.isDigit() }) continue

            val rangeMatch = BRACKET_RANGE_REGEX.matchEntire(trimmed)
            if (rangeMatch != null) {
                val startMs = parseTimestampMs(rangeMatch.groupValues[1])
                val endMs = parseTimestampMs(rangeMatch.groupValues[2])
                val body = cleanCueText(rangeMatch.groupValues[3])
                if (startMs != null && endMs != null && body.isNotEmpty()) {
                    explicitRangeCues.add(
                        SubtitleCue(
                            startMs = startMs.coerceAtLeast(0L),
                            endMs = endMs.coerceAtLeast(startMs + 500L),
                            text = body
                        )
                    )
                    continue
                }
            }

            val singleMatch = SINGLE_TIMESTAMP_REGEX.matchEntire(trimmed)
            if (singleMatch != null) {
                val startMs = parseTimestampMs(singleMatch.groupValues[1])
                val body = cleanCueText(singleMatch.groupValues[2])
                if (startMs != null && body.isNotEmpty()) {
                    pendingSingle.add(startMs.coerceAtLeast(0L) to body)
                }
            }
        }

        if (pendingSingle.isNotEmpty()) {
            val sortedSingle = pendingSingle.sortedBy { it.first }
            sortedSingle.forEachIndexed { idx, (startMs, body) ->
                val nextStart = sortedSingle.getOrNull(idx + 1)?.first
                val computedEnd = if (nextStart != null && nextStart > startMs + 400L) {
                    (nextStart - 50L).coerceAtMost(startMs + 6_500L)
                } else {
                    startMs + 3_500L
                }
                explicitRangeCues.add(
                    SubtitleCue(
                        startMs = startMs,
                        endMs = computedEnd.coerceAtLeast(startMs + 800L),
                        text = body
                    )
                )
            }
        }

        return explicitRangeCues
    }

    private fun parseTimestampMs(raw: String): Long? {
        val clean = raw.trim().replace(',', '.')
        val secAndMillis = clean.split('.')
        val hmsParts = secAndMillis[0].split(':')
        if (hmsParts.size !in 2..3) return null

        val nums = hmsParts.map { it.toLongOrNull() ?: return null }
        val (hours, mins, secs) = if (nums.size == 3) {
            Triple(nums[0], nums[1], nums[2])
        } else {
            Triple(0L, nums[0], nums[1])
        }
        val millisRaw = secAndMillis.getOrNull(1)?.take(3)?.padEnd(3, '0')?.toLongOrNull() ?: 0L
        return (hours * 3_600_000L) + (mins * 60_000L) + (secs * 1_000L) + millisRaw
    }

    private fun cleanCueText(raw: String): String {
        return raw
            .replace(ASS_OVERRIDE_REGEX, "")
            .replace(HTML_TAG_REGEX, "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun deduplicateAndSort(cues: List<SubtitleCue>): List<SubtitleCue> {
        val sorted = cues.sortedBy { it.startMs }
        val deduped = mutableListOf<SubtitleCue>()
        for (cue in sorted) {
            val prev = deduped.lastOrNull()
            if (prev != null && prev.text == cue.text && kotlin.math.abs(prev.startMs - cue.startMs) <= 400L) {
                continue
            }
            deduped.add(cue)
        }
        return deduped
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "subtitles.srt"
    }

    private fun readBytesBounded(context: Context, uri: Uri): ByteArray? {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > MAX_SUBTITLE_BYTES) {
                    throw IllegalArgumentException("Subtitle file is larger than 10 MB.")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
    }

    private fun formatCompactTime(ms: Long): String {
        val totalSec = (ms / 1_000L).coerceAtLeast(0L)
        val hours = totalSec / 3_600L
        val mins = (totalSec % 3_600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
