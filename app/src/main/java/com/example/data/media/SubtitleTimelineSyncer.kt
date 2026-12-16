package com.example.data.media

import com.example.data.model.GeneratedAudioClip
import com.example.data.model.SubtitleCue
import com.example.data.model.TimelineClip
import com.example.data.model.TimelineMetrics
import com.example.data.model.VoicePersona
import kotlin.math.abs
import kotlin.math.roundToInt

object SubtitleTimelineSyncer {

    const val MIN_VIDEO_SPEED = 0.15f
    const val MAX_VIDEO_SPEED = 4.00f
    const val DRIFT_WARNING_THRESHOLD_MS = 120L
    const val SCENE_CHAIN_TOLERANCE_MS = 260L

    private val CLAUSE_SPLIT_REGEX = Regex("""(?<=[။၊.!?;:,—])\s*""")
    private val TIMECODE_TOKEN_REGEX = Regex("""\b(\d{1,2}:\d{2}(?::\d{2})?(?:[.,]\d{1,3})?)\b""")

    fun computeAutoSyncedVideoSpeed(
        sourceDurationMs: Long,
        effectiveAudioDurationMs: Long
    ): Float {
        val safeSource = sourceDurationMs.coerceAtLeast(300L).toFloat()
        val safeAudio = effectiveAudioDurationMs.coerceAtLeast(350L).toFloat()
        val raw = (safeSource / safeAudio).coerceIn(MIN_VIDEO_SPEED, MAX_VIDEO_SPEED)
        return ((raw * 100f).roundToInt() / 100f).coerceIn(MIN_VIDEO_SPEED, MAX_VIDEO_SPEED)
    }

    fun computeExactLockedVideoSpeed(
        sourceDurationMs: Long,
        effectiveAudioDurationMs: Long
    ): Float {
        val safeSource = sourceDurationMs.coerceAtLeast(300L).toFloat()
        val safeAudio = effectiveAudioDurationMs.coerceAtLeast(350L).toFloat()
        return (safeSource / safeAudio).coerceIn(MIN_VIDEO_SPEED, MAX_VIDEO_SPEED)
    }

    fun autoSyncClips(
        clips: List<TimelineClip>,
        totalVideoDurationMs: Long
    ): List<TimelineClip> {
        if (clips.isEmpty()) return emptyList()
        val safeTotalVideo = totalVideoDurationMs.coerceAtLeast(1_000L)

        return clips.map { clip ->
            val targetAudioDur = clip.effectiveAudioDurationMs.coerceAtLeast(400L)
            var startMs = clip.sourceStartMs.coerceIn(0L, (safeTotalVideo - 350L).coerceAtLeast(0L))
            var endMs = clip.sourceEndMs.coerceIn(startMs + 350L, safeTotalVideo)
            var sourceDur = (endMs - startMs).coerceAtLeast(350L)

            val rawNeededSpeed = sourceDur.toFloat() / targetAudioDur.toFloat()
            if (rawNeededSpeed > MAX_VIDEO_SPEED) {
                val maxSourceAllowed = (targetAudioDur * MAX_VIDEO_SPEED).toLong().coerceAtLeast(350L)
                endMs = (startMs + maxSourceAllowed).coerceAtMost(safeTotalVideo)
                sourceDur = (endMs - startMs).coerceAtLeast(350L)
            } else if (rawNeededSpeed < MIN_VIDEO_SPEED) {
                val desiredMinSource = (targetAudioDur * MIN_VIDEO_SPEED).toLong().coerceAtLeast(350L)
                val expandedEnd = (startMs + desiredMinSource).coerceAtMost(safeTotalVideo)
                if (expandedEnd - startMs < desiredMinSource && startMs > 0L) {
                    startMs = (expandedEnd - desiredMinSource).coerceAtLeast(0L)
                }
                endMs = expandedEnd.coerceAtLeast(startMs + 350L)
                sourceDur = (endMs - startMs).coerceAtLeast(350L)
            }

            val syncedSpeed = computeAutoSyncedVideoSpeed(sourceDur, targetAudioDur)
            clip.copy(
                sourceStartMs = startMs,
                sourceEndMs = endMs,
                videoSpeed = syncedSpeed
            )
        }
    }

    fun outOfSyncClipCount(
        clips: List<TimelineClip>,
        thresholdMs: Long = DRIFT_WARNING_THRESHOLD_MS
    ): Int = clips.count { abs(it.syncDriftMs) > thresholdMs }

    fun chainedAfterOrderIndex(
        clips: List<TimelineClip>,
        index: Int
    ): Int? {
        if (index <= 0 || index >= clips.size) return null
        val prev = clips[index - 1]
        val curr = clips[index]
        val gapMs = abs(curr.sourceStartMs - prev.sourceEndMs)
        return if (gapMs <= SCENE_CHAIN_TOLERANCE_MS && curr.sourceStartMs >= prev.sourceStartMs - 80L) {
            prev.orderIndex
        } else {
            null
        }
    }

    fun computeTimelineMetrics(
        clips: List<TimelineClip>,
        totalOutputMs: Long,
        sourceDurationMs: Long,
        sourceFileSizeBytes: Long,
        resolutionHeight: Int
    ): TimelineMetrics {
        if (clips.isEmpty()) {
            return TimelineMetrics(
                estimatedMb = 0,
                cutCount = 0,
                totalClips = 0,
                fastCount = 0,
                slowCount = 0,
                chainedCount = 0
            )
        }

        var chainedCount = 0
        var jumpCutCount = if (clips.first().sourceStartMs > SCENE_CHAIN_TOLERANCE_MS) 1 else 0
        for (i in 1 until clips.size) {
            if (chainedAfterOrderIndex(clips, i) != null) {
                chainedCount++
            } else {
                jumpCutCount++
            }
        }
        val splitCuts = clips.count { it.isSplitChild } / 2
        val totalCuts = (jumpCutCount + splitCuts).coerceAtLeast(if (clips.size > 1 && chainedCount == 0) clips.size - 1 else jumpCutCount)

        val fastCount = clips.count { it.videoSpeed > 1.03f || it.voiceSpeed > 1.03f }
        val slowCount = clips.count { it.videoSpeed < 0.97f }

        val srcMb = (sourceFileSizeBytes.coerceAtLeast(1_048_576L) / (1024f * 1024f))
        val durationRatio = (totalOutputMs.coerceAtLeast(1_000L).toFloat() / sourceDurationMs.coerceAtLeast(1_000L).toFloat())
            .coerceIn(0.2f, 4.0f)
        val resScale = when {
            resolutionHeight >= 1080 -> 1.35f
            resolutionHeight <= 480 -> 0.55f
            else -> 0.85f
        }
        val estimatedMb = (srcMb * durationRatio * resScale).roundToInt().coerceAtLeast(2)

        return TimelineMetrics(
            estimatedMb = estimatedMb,
            cutCount = totalCuts,
            totalClips = clips.size,
            fastCount = fastCount,
            slowCount = slowCount,
            chainedCount = chainedCount
        )
    }

    fun parseSequentialSourceRangesMs(
        beats: List<com.example.data.model.RecapBeat>,
        totalVideoMs: Long
    ): List<Pair<Long, Long>> {
        if (beats.isEmpty()) return emptyList()
        val safeTotal = totalVideoMs.coerceAtLeast(beats.size * 400L)
        val minClipSpan = 350L
        var cursorMs = 0L

        return beats.mapIndexed { idx, beat ->
            val rawAnchor = beat.sourceTimecode.ifBlank { beat.timecode }
            val nextRawAnchor = beats.getOrNull(idx + 1)?.let { it.sourceTimecode.ifBlank { it.timecode } }
            val remaining = (beats.size - 1 - idx).coerceAtLeast(0)
            val fallbackSlice = ((safeTotal - cursorMs) / (remaining + 1).coerceAtLeast(1)).coerceAtLeast(minClipSpan)
            val fallbackStart = cursorMs
            val fallbackEnd = (fallbackStart + fallbackSlice).coerceAtMost(safeTotal - remaining * minClipSpan)
                .coerceAtLeast(fallbackStart + minClipSpan)

            val (parsedStart, parsedEnd) = parseBeatSourceRangeMs(
                timecode = rawAnchor,
                nextBeatTimecode = nextRawAnchor,
                fallbackStartMs = fallbackStart,
                fallbackEndMs = fallbackEnd,
                totalVideoMs = safeTotal
            )

            val maxStart = (safeTotal - (remaining + 1) * minClipSpan).coerceAtLeast(cursorMs)
            val s = parsedStart.coerceIn(cursorMs, maxStart)
            val maxEnd = (safeTotal - remaining * minClipSpan).coerceAtLeast(s + minClipSpan)
            val e = parsedEnd.coerceIn(s + minClipSpan, maxEnd)
            cursorMs = e
            s to e
        }
    }

    fun remapRecapBeatsAndSubtitlesFromClips(
        recap: com.example.data.model.GeneratedRecap,
        clips: List<TimelineClip>
    ): com.example.data.model.GeneratedRecap {
        if (clips.isEmpty()) return recap
        val existingBeats = recap.beats
        var outputCursorMs = 0L

        val remappedBeats = clips.mapIndexed { idx, clip ->
            val durMs = clip.timelineDurationMs.coerceAtLeast(400L)
            val outStartMs = outputCursorMs
            val outEndMs = outStartMs + durMs
            outputCursorMs = outEndMs

            val originalIndex = clip.id.removePrefix("clip_").substringBefore('_').toIntOrNull()
            val matchedBeat = originalIndex?.let { existingBeats.getOrNull(it) }
                ?: existingBeats.getOrNull(idx)
                ?: existingBeats.firstOrNull { it.narration.trim() == clip.text.trim() }

            val sourceTc = "${VideoProcessor.formatTimecode(clip.sourceStartMs)} - ${VideoProcessor.formatTimecode(clip.sourceEndMs)}"
            val outputTc = "${VideoProcessor.formatTimecode(outStartMs)} - ${VideoProcessor.formatTimecode(outEndMs)}"
            val fallbackCue = if (clip.isSplitChild) {
                matchedBeat?.visualCue?.takeIf { it.isNotBlank() } ?: "Scene ${clip.orderIndex}"
            } else {
                matchedBeat?.visualCue?.takeIf { it.isNotBlank() } ?: "Scene ${idx + 1}"
            }

            com.example.data.model.RecapBeat(
                timecode = outputTc,
                visualCue = fallbackCue,
                narration = clip.text,
                sourceTimecode = sourceTc
            )
        }

        val syncedCues = buildSyncedSubtitlesFromClips(clips, splitLongLines = true)
        return recap.copy(
            estimatedDuration = VideoProcessor.formatTimecode(outputCursorMs),
            beats = remappedBeats,
            subtitles = if (syncedCues.isNotEmpty()) syncedCues else recap.subtitles
        )
    }

    fun parseBeatSourceRangeMs(
        timecode: String,
        nextBeatTimecode: String?,
        fallbackStartMs: Long,
        fallbackEndMs: Long,
        totalVideoMs: Long
    ): Pair<Long, Long> {
        val safeTotal = totalVideoMs.coerceAtLeast(1_000L)
        val tokens = TIMECODE_TOKEN_REGEX.findAll(timecode).mapNotNull { parseTimecodeTokenMs(it.groupValues[1]) }.toList()
        if (tokens.size >= 2) {
            val s = tokens[0].coerceIn(0L, (safeTotal - 350L).coerceAtLeast(0L))
            val e = tokens[1].coerceIn(s + 350L, safeTotal)
            return s to e
        }
        if (tokens.size == 1) {
            val s = tokens[0].coerceIn(0L, (safeTotal - 350L).coerceAtLeast(0L))
            val nextTokenStart = nextBeatTimecode?.let {
                TIMECODE_TOKEN_REGEX.find(it)?.groupValues?.getOrNull(1)?.let(::parseTimecodeTokenMs)
            }
            val candidateEnd = if (nextTokenStart != null && nextTokenStart > s + 350L) {
                nextTokenStart
            } else {
                fallbackEndMs.coerceAtLeast(s + 1_200L)
            }
            return s to candidateEnd.coerceIn(s + 350L, safeTotal)
        }
        val s = fallbackStartMs.coerceIn(0L, (safeTotal - 350L).coerceAtLeast(0L))
        val e = fallbackEndMs.coerceIn(s + 350L, safeTotal)
        return s to e
    }

    private fun parseTimecodeTokenMs(token: String): Long? {
        val parts = token.trim().split(":")
        if (parts.size !in 2..3) return null
        val secPart = parts.last().replace(',', '.')
        val secVal = secPart.toDoubleOrNull() ?: return null
        val secMs = (secVal * 1000.0).roundToInt().toLong()
        return if (parts.size == 2) {
            val mins = parts[0].toLongOrNull() ?: return null
            mins * 60_000L + secMs
        } else {
            val hrs = parts[0].toLongOrNull() ?: return null
            val mins = parts[1].toLongOrNull() ?: return null
            hrs * 3_600_000L + mins * 60_000L + secMs
        }
    }

    fun buildSyncedSubtitlesFromClips(
        clips: List<TimelineClip>,
        splitLongLines: Boolean = true
    ): List<SubtitleCue> {
        if (clips.isEmpty()) return emptyList()
        val cues = mutableListOf<SubtitleCue>()
        var cursorMs = 0L

        for (clip in clips) {
            val clipDur = clip.timelineDurationMs.coerceAtLeast(400L)
            val clipEndMs = cursorMs + clipDur
            val cleanText = clip.text.trim()
            if (cleanText.isNotEmpty()) {
                appendDistributedCues(
                    out = cues,
                    rawText = cleanText,
                    windowStartMs = cursorMs,
                    windowEndMs = clipEndMs,
                    splitLongLines = splitLongLines
                )
            }
            cursorMs = clipEndMs
        }
        return cues
    }

    fun buildSyncedSubtitlesFromVoicesOrScript(
        lines: List<String>,
        lineAudioMap: Map<Int, GeneratedAudioClip>,
        voiceSpeedMap: Map<VoicePersona, Float>,
        fallbackSpeed: Float,
        fallbackVideoDurationMs: Long,
        splitLongLines: Boolean = true
    ): List<SubtitleCue> {
        if (lines.isEmpty()) return emptyList()
        val cues = mutableListOf<SubtitleCue>()

        if (lineAudioMap.isNotEmpty()) {
            var cursorMs = 0L
            lines.forEachIndexed { idx, line ->
                val audio = lineAudioMap[idx]
                val effectiveDur = if (audio != null) {
                    val spd = (voiceSpeedMap[audio.voicePersona] ?: audio.speed).coerceIn(0.5f, 2.0f)
                    ((audio.durationMs.coerceAtLeast(400L)) / spd).toLong().coerceAtLeast(400L)
                } else {
                    estimateReadingDurationMs(line, fallbackSpeed)
                }
                val endMs = cursorMs + effectiveDur
                if (line.isNotBlank()) {
                    appendDistributedCues(
                        out = cues,
                        rawText = line.trim(),
                        windowStartMs = cursorMs,
                        windowEndMs = endMs,
                        splitLongLines = splitLongLines
                    )
                }
                cursorMs = endMs
            }
            return cues
        }

        val totalMs = fallbackVideoDurationMs.coerceAtLeast(lines.size * 1_800L)
        val totalWeight = lines.sumOf { it.trim().length.coerceAtLeast(8) }.coerceAtLeast(1)
        var cursorMs = 0L
        lines.forEachIndexed { idx, line ->
            val weight = line.trim().length.coerceAtLeast(8)
            val sliceDur = if (idx == lines.lastIndex) {
                (totalMs - cursorMs).coerceAtLeast(600L)
            } else {
                ((totalMs * weight.toLong()) / totalWeight.toLong()).coerceAtLeast(600L)
            }
            val endMs = (cursorMs + sliceDur).coerceAtLeast(cursorMs + 500L)
            if (line.isNotBlank()) {
                appendDistributedCues(
                    out = cues,
                    rawText = line.trim(),
                    windowStartMs = cursorMs,
                    windowEndMs = endMs,
                    splitLongLines = splitLongLines
                )
            }
            cursorMs = endMs
        }
        return cues
    }

    fun splitLineForReadableCaptions(
        rawText: String,
        maxCharsPerCue: Int = 44
    ): List<String> {
        val clean = rawText.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= maxCharsPerCue) return listOf(clean)

        val clauseParts = clean.split(CLAUSE_SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val mergedClauses = mutableListOf<String>()
        for (part in clauseParts) {
            val prev = mergedClauses.lastOrNull()
            if (prev != null && prev.length + 1 + part.length <= maxCharsPerCue) {
                mergedClauses[mergedClauses.lastIndex] = "$prev $part"
            } else {
                mergedClauses.add(part)
            }
        }

        val result = mutableListOf<String>()
        for (segment in mergedClauses) {
            if (segment.length <= maxCharsPerCue) {
                result.add(segment)
            } else {
                result.addAll(splitOversizedSegment(segment, maxCharsPerCue))
            }
        }
        return result.ifEmpty { listOf(clean) }
    }

    private fun appendDistributedCues(
        out: MutableList<SubtitleCue>,
        rawText: String,
        windowStartMs: Long,
        windowEndMs: Long,
        splitLongLines: Boolean
    ) {
        val parts = if (splitLongLines) {
            splitLineForReadableCaptions(rawText)
        } else {
            listOf(rawText.trim())
        }.filter { it.isNotBlank() }

        if (parts.isEmpty()) return
        val totalWindow = (windowEndMs - windowStartMs).coerceAtLeast(350L)

        if (parts.size == 1 || totalWindow < 900L) {
            out.add(SubtitleCue(startMs = windowStartMs, endMs = windowEndMs, text = rawText.trim()))
            return
        }

        val totalChars = parts.sumOf { it.length.coerceAtLeast(4) }.coerceAtLeast(1)
        var partStart = windowStartMs
        parts.forEachIndexed { idx, part ->
            val isLast = idx == parts.lastIndex
            val rawSlice = ((totalWindow * part.length.coerceAtLeast(4).toLong()) / totalChars.toLong())
                .coerceAtLeast(350L)
            val partEnd = if (isLast) {
                windowEndMs.coerceAtLeast(partStart + 250L)
            } else {
                (partStart + rawSlice).coerceAtMost(windowEndMs - ((parts.size - 1 - idx) * 280L))
                    .coerceAtLeast(partStart + 280L)
            }
            val displayEnd = if (!isLast && partEnd - partStart > 550L) partEnd - 20L else partEnd
            out.add(SubtitleCue(startMs = partStart, endMs = displayEnd, text = part))
            partStart = partEnd
        }
    }

    private fun splitOversizedSegment(
        segment: String,
        maxChars: Int
    ): List<String> {
        val chunks = mutableListOf<String>()
        var cursor = 0
        while (cursor < segment.length) {
            val remaining = segment.length - cursor
            if (remaining <= maxChars) {
                chunks.add(segment.substring(cursor).trim())
                break
            }

            val limitIdx = (cursor + maxChars).coerceAtMost(segment.length)
            var splitIdx = findSafeBreakIndex(segment, cursor, limitIdx)
            if (splitIdx <= cursor) {
                splitIdx = limitIdx
            }
            val piece = segment.substring(cursor, splitIdx).trim()
            if (piece.isNotEmpty()) {
                chunks.add(piece)
            }
            cursor = splitIdx
            while (cursor < segment.length && segment[cursor].isWhitespace()) {
                cursor++
            }
        }
        return chunks
    }

    private fun findSafeBreakIndex(
        text: String,
        start: Int,
        preferredEnd: Int
    ): Int {
        val minAllowed = (start + (preferredEnd - start) / 2).coerceAtLeast(start + 1)

        // 1. Prefer whitespace breaks
        for (i in preferredEnd downTo minAllowed) {
            if (i < text.length && text[i].isWhitespace()) {
                return i
            }
        }

        // 2. For continuous Burmese text without spaces, avoid cutting mid-cluster (before marks/vowels/virama/asat)
        for (i in preferredEnd downTo minAllowed) {
            if (i < text.length && !isCombiningOrDependentMyanmarChar(text[i])) {
                return i
            }
        }
        return preferredEnd
    }

    private fun isCombiningOrDependentMyanmarChar(ch: Char): Boolean {
        val code = ch.code
        val type = Character.getType(ch)
        if (type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt()
        ) {
            return true
        }
        // Myanmar dependent signs, medials, virama (0x1039), asat (0x103A), tone marks, punctuation
        return code in 0x102B..0x103E || code in 0x104A..0x104F || code in 0x1056..0x1059
    }

    private fun estimateReadingDurationMs(line: String, speed: Float): Long {
        val charCount = line.trim().length.coerceAtLeast(8)
        val baseMs = (charCount * 115L).coerceIn(1_600L, 6_500L)
        return (baseMs / speed.coerceIn(0.5f, 2.0f)).toLong().coerceAtLeast(800L)
    }
}
