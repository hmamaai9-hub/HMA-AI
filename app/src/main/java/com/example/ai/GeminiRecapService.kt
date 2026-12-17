package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.media.ExternalSubtitleParser
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.DetectedSpeakerRoster
import com.example.data.model.ExportLanguageFilter
import com.example.data.model.ExternalSubtitleTrack
import com.example.data.model.FairUsePackage
import com.example.data.model.GeneratedRecap
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapRequestConfig
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.data.model.VideoSelection
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiRecapService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ChapterKeyframeBatch(
    val chapterIndex: Int,
    val totalChapters: Int,
    val startMs: Long,
    val endMs: Long,
    val targetBeats: Int,
    val frames: List<Pair<String, Bitmap>>
)

sealed class VideoPayload {
    data class DirectBytes(val bytes: ByteArray, val mimeType: String) : VideoPayload()
    data class KeyframeSequence(val frames: List<Pair<String, Bitmap>>) : VideoPayload()
    data class ChapteredSequence(val chapters: List<ChapterKeyframeBatch>) : VideoPayload()
}

internal enum class RecapModelSlot(val modelName: String) {
    GEMINI_PRIMARY(PRIMARY_MODEL),
    GEMINI_FALLBACK(FALLBACK_MODEL),
    HMA_PRIMARY(PRIMARY_MODEL),
    HMA_FALLBACK(FALLBACK_MODEL),
    FAIR_USE_PRIMARY(PRIMARY_MODEL),
    FAIR_USE_FALLBACK(FALLBACK_MODEL),
    SPEAKER_ROSTER(FALLBACK_MODEL)
}

internal data class RecapModelRequest(
    val slot: RecapModelSlot,
    val modelName: String,
    val promptSummary: String,
    val keyframeLabels: List<String> = emptyList(),
    val hasDirectMedia: Boolean = false
)

internal fun interface RecapTransport {
    suspend fun streamText(
        request: RecapModelRequest,
        onChunk: suspend (String) -> Unit
    ): String
}

class GeminiRecapService internal constructor(
    private val testTransport: RecapTransport? = null,
    private val primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
    private val fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS
) {
    constructor() : this(
        testTransport = null,
        primaryTimeoutMs = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs = FALLBACK_TIMEOUT_MS
    )

    private val beatSchema = Schema.obj(
        properties = mapOf(
            "timecode" to Schema.string(description = "Exact source video MM:SS - MM:SS start and end timestamp of the visible scene action matching this narration line"),
            "visualCue" to Schema.string(description = "Specific visual action, character expression, or scene cut occurring within this exact timecode window"),
            "narration" to Schema.string(description = "Voiceover script describing strictly what happens inside this exact scene window")
        )
    )

    private val subtitleSchema = Schema.obj(
        properties = mapOf(
            "startMs" to Schema.integer(description = "Start time in milliseconds within the video duration"),
            "endMs" to Schema.integer(description = "End time in milliseconds within the video duration"),
            "text" to Schema.string(description = "Short, readable subtitle line matching this segment")
        )
    )

    private val recapSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy recap title suitable for YouTube/TikTok/Reels"),
            "estimatedDuration" to Schema.string(description = "Estimated voiceover length such as 1m 20s"),
            "genreTags" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concise mood or genre tags"
            ),
            "openingHook" to Schema.string(description = "Scroll-stopping opening hook line for the first 3 seconds"),
            "beats" to Schema.array(
                items = beatSchema,
                description = "Ordered scene-by-scene narration beats"
            ),
            "subtitles" to Schema.array(
                items = subtitleSchema,
                description = "Chronological timecoded subtitle cues aligned with the video timeline"
            ),
            "closingCta" to Schema.string(description = "Closing line or viewer call-to-action")
        )
    )

    private val fairUseSchema = Schema.obj(
        properties = mapOf(
            "transformedTitle" to Schema.string(description = "Engaging Fair Use transformative movie recap title"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "5 to 8 relevant viral recap hashtags starting with #"
            ),
            "descriptionHook" to Schema.string(description = "2-sentence transformative commentary summary for video caption/description"),
            "disclaimerText" to Schema.string(description = "Clear Fair Use Copyright Section 107 transformative commentary disclaimer")
        )
    )

    private val speakerRosterSchema = Schema.obj(
        properties = mapOf(
            "voiceCount" to Schema.integer(description = "Estimated count of distinct speakers or speaking characters (0 if purely silent/music)"),
            "characterSummary" to Schema.string(description = "Concise semicolon-separated character roster such as V1 = ...; V2 = ... grounded only in observed visuals or subtitle cues, or empty string if unknown")
        )
    )

    private val systemInstructionContent = content {
        text(
            "You are Gemini AI, an accurate, balanced multimodal movie/video recap analyst and subtitle generator. " +
                "Observe the provided video or sequential keyframes objectively, track visual continuity, character actions, " +
                "and turning points, and produce clear, well-structured voiceover beats plus clean timecoded SRT subtitle cues. " +
                "Keep subtitle lines concise (1-2 short sentences per cue) and strictly ordered within the video's duration."
        )
    }

    private val hmaSystemInstructionContent = content {
        text(
            "You are HMA AI Engine, a specialized Burmese & English Movie Recap Studio Director. " +
                "Observe every keyframe, dialogue cue, and facial expression closely to craft high-retention movie recap scripts " +
                "tailored for Burmese audiences: open with a magnetic 3-second hook, keep spoken Burmese phrasing lively, vivid, " +
                "and natural for broadcast narration, spotlight emotional turning points and twists clearly, and output crisp timecoded SRT subtitle cues."
        )
    }

    private fun recapGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = recapSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryRecapModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = recapGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = systemInstructionContent
        )
    }

    private val fallbackRecapModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = recapGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstructionContent
        )
    }

    private val hmaPrimaryRecapModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = recapGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = hmaSystemInstructionContent
        )
    }

    private val hmaFallbackRecapModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = recapGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = hmaSystemInstructionContent
        )
    }

    private fun modelsForEngine(engine: AiEngineMode): Pair<GenerativeModel, GenerativeModel> =
        if (engine == AiEngineMode.HMA_AI) {
            hmaPrimaryRecapModel to hmaFallbackRecapModel
        } else {
            primaryRecapModel to fallbackRecapModel
        }

    private fun buildEngineDirective(engine: AiEngineMode): String =
        if (engine == AiEngineMode.HMA_AI) {
            "Engine Profile (HMA AI): Prioritize high-retention Burmese movie recap storytelling—deliver a scroll-stopping openingHook, emotionally engaging beat transitions, vivid spoken Burmese narration suited for voiceover delivery, and clean 1-line subtitle phrasing."
        } else {
            "Engine Profile (Gemini AI): Prioritize balanced, clean, faithful multimodal recap structure—deliver an objective openingHook, clear scene-by-scene narration, and crisp readable subtitles."
        }

    private fun fairUseConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = fairUseSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryFairUseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = fairUseConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackFairUseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = fairUseConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val speakerRosterModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = speakerRosterSchema
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun modelSlotsForEngine(engine: AiEngineMode): Pair<RecapModelSlot, RecapModelSlot> =
        if (engine == AiEngineMode.HMA_AI) {
            RecapModelSlot.HMA_PRIMARY to RecapModelSlot.HMA_FALLBACK
        } else {
            RecapModelSlot.GEMINI_PRIMARY to RecapModelSlot.GEMINI_FALLBACK
        }

    private fun resolveModelForSlot(slot: RecapModelSlot): GenerativeModel = when (slot) {
        RecapModelSlot.GEMINI_PRIMARY -> primaryRecapModel
        RecapModelSlot.GEMINI_FALLBACK -> fallbackRecapModel
        RecapModelSlot.HMA_PRIMARY -> hmaPrimaryRecapModel
        RecapModelSlot.HMA_FALLBACK -> hmaFallbackRecapModel
        RecapModelSlot.FAIR_USE_PRIMARY -> primaryFairUseModel
        RecapModelSlot.FAIR_USE_FALLBACK -> fallbackFairUseModel
        RecapModelSlot.SPEAKER_ROSTER -> speakerRosterModel
    }

    internal fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException ||
            e is java.io.IOException || e.cause is java.io.IOException
        ) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primarySlot: RecapModelSlot,
        fallbackSlot: RecapModelSlot,
        block: suspend (RecapModelSlot) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primarySlot) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallbackSlot) }
    }

    private suspend fun streamSlotText(
        slot: RecapModelSlot,
        inputContent: Content?,
        textPrompt: String?,
        promptSummary: String,
        keyframeLabels: List<String> = emptyList(),
        hasDirectMedia: Boolean = false,
        onChunk: suspend (String) -> Unit
    ): String {
        val transport = testTransport
        if (transport != null) {
            return transport.streamText(
                RecapModelRequest(
                    slot = slot,
                    modelName = slot.modelName,
                    promptSummary = promptSummary,
                    keyframeLabels = keyframeLabels,
                    hasDirectMedia = hasDirectMedia
                ),
                onChunk
            )
        }
        val model = resolveModelForSlot(slot)
        val buffer = StringBuilder()
        val flow = if (inputContent != null) {
            model.generateContentStream(inputContent)
        } else {
            model.generateContentStream(requireNotNull(textPrompt))
        }
        flow.collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onChunk(delta)
            }
        }
        return buffer.toString()
    }

    suspend fun analyzeSpeakerRoster(
        video: VideoSelection,
        quickFrames: List<Pair<String, Bitmap>>,
        externalSubtitleTrack: ExternalSubtitleTrack?,
        uiLanguage: AppUiLanguage,
        aiEngine: AiEngineMode = AiEngineMode.HMA_AI
    ): DetectedSpeakerRoster {
        val subtitleCues = externalSubtitleTrack?.adjustedCues().orEmpty()
        val (subHintCount, subHintSummary) = ExternalSubtitleParser.extractSpeakerHints(subtitleCues)
        val dialoguePreview = ExternalSubtitleParser.formatDialogueBlockForPrompt(
            cues = subtitleCues.take(45),
            maxChars = 2_400
        )

        if (quickFrames.isEmpty() && dialoguePreview.isBlank()) {
            return DetectedSpeakerRoster(
                voiceCount = subHintCount,
                characterSummary = subHintSummary,
                isAnalyzing = false
            )
        }

        val labelStyle = if (uiLanguage == AppUiLanguage.BURMESE) {
            if (aiEngine == AiEngineMode.HMA_AI) {
                "Write expressive Burmese recap character role labels in characterSummary like 'V1 = ကောင်မလေး (အဓိက); V2 = အမေ' (include brief visual/relationship cue if clear). Never guess beyond what is shown."
            } else {
                "Write concise Burmese role labels in characterSummary like 'V1 = ကောင်မလေး; V2 = အမေ' (or actual character names if clear). Never guess beyond what is shown."
            }
        } else {
            if (aiEngine == AiEngineMode.HMA_AI) {
                "Write concise recap role labels with relationship context in characterSummary like 'V1 = Lead Girl; V2 = Mother' (or character names if clear). Never guess beyond what is shown."
            } else {
                "Write concise English role labels in characterSummary like 'V1 = Young Woman; V2 = Mother' (or actual character names if clear). Never guess beyond what is shown."
            }
        }

        val prompt = buildString {
            appendLine("Identify the distinct speaking characters or voices in \"${video.displayName}\" (${formatMsLabel(video.durationMs)}).")
            appendLine(labelStyle)
            appendLine("Format characterSummary strictly as V1 = ...; V2 = ... (max 4 entries). Set voiceCount to the realistic integer count of speaking voices.")
            if (dialoguePreview.isNotBlank()) {
                appendLine("\nSubtitle cues (${subtitleCues.size} total):")
                appendLine(dialoguePreview)
            }
            if (subHintSummary.isNotBlank()) {
                appendLine("\nSubtitle speaker tags found: $subHintSummary")
            }
        }

        val requestContent: Content? = if (testTransport == null) {
            content {
                quickFrames.forEach { (ts, bmp) ->
                    text("Frame at $ts:")
                    image(bmp)
                }
                text(prompt)
            }
        } else {
            null
        }

        return try {
            val raw = withTimeout(15_000L) {
                val transport = testTransport
                if (transport != null) {
                    transport.streamText(
                        RecapModelRequest(
                            slot = RecapModelSlot.SPEAKER_ROSTER,
                            modelName = RecapModelSlot.SPEAKER_ROSTER.modelName,
                            promptSummary = prompt,
                            keyframeLabels = quickFrames.map { it.first },
                            hasDirectMedia = false
                        )
                    ) {}
                } else {
                    speakerRosterModel.generateContent(requireNotNull(requestContent)).text.orEmpty()
                }
            }
            if (raw.isBlank()) {
                DetectedSpeakerRoster(voiceCount = subHintCount, characterSummary = subHintSummary)
            } else {
                val obj = JSONObject(raw)
                val count = obj.optInt("voiceCount", subHintCount).coerceIn(0, 20)
                val summary = obj.optString("characterSummary").trim().ifBlank { subHintSummary }
                val finalCount = if (count == 0 && subHintCount > 0) subHintCount else count
                DetectedSpeakerRoster(
                    voiceCount = finalCount,
                    characterSummary = summary,
                    isAnalyzing = false
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Speaker roster inspection skipped cleanly", e)
            DetectedSpeakerRoster(
                voiceCount = subHintCount,
                characterSummary = subHintSummary,
                isAnalyzing = false
            )
        }
    }

    suspend fun generateRecap(
        video: VideoSelection,
        payload: VideoPayload,
        config: RecapRequestConfig,
        externalSubtitleTrack: ExternalSubtitleTrack? = null,
        speakerRoster: DetectedSpeakerRoster? = null,
        onStatusProgress: (status: String, completedParts: Int, currentChapter: Int, totalChapters: Int) -> Unit
    ): GeneratedRecap {
        if (payload is VideoPayload.ChapteredSequence) {
            return generateChapteredRecap(
                video = video,
                payload = payload,
                config = config,
                externalSubtitleTrack = externalSubtitleTrack,
                speakerRoster = speakerRoster,
                onStatusProgress = onStatusProgress
            )
        }

        val promptText = buildRecapPrompt(
            video = video,
            config = config,
            isKeyframeSequence = payload is VideoPayload.KeyframeSequence,
            externalSubtitleTrack = externalSubtitleTrack,
            speakerRoster = speakerRoster
        )
        val inputContent: Content = when (payload) {
            is VideoPayload.DirectBytes -> content {
                inlineData(payload.bytes, payload.mimeType)
                text(promptText)
            }
            is VideoPayload.KeyframeSequence -> content {
                payload.frames.forEach { (timestampLabel, bitmap) ->
                    text("Keyframe at $timestampLabel:")
                    image(bitmap)
                }
                text(promptText)
            }
            is VideoPayload.ChapteredSequence -> error("Handled above")
        }

        val (primarySlot, fallbackSlot) = modelSlotsForEngine(config.aiEngine)
        val engineName = config.aiEngine.badgeLabel
        val keyframeLabels = (payload as? VideoPayload.KeyframeSequence)?.frames?.map { it.first }.orEmpty()
        val hasDirectMedia = payload is VideoPayload.DirectBytes

        val jsonString = runWithFallback(
            primarySlot = primarySlot,
            fallbackSlot = fallbackSlot
        ) { slot ->
            onStatusProgress("$engineName က ဗီဒီယိုအခန်းများကို ဖတ်နေသည်...", 0, 1, 1)
            val buffer = StringBuilder()
            var emittedFirstText = false
            var lastReportedBeats = 0
            val targetBeats = config.length.targetBeats
            streamSlotText(
                slot = slot,
                inputContent = inputContent,
                textPrompt = null,
                promptSummary = promptText,
                keyframeLabels = keyframeLabels,
                hasDirectMedia = hasDirectMedia
            ) { delta ->
                buffer.append(delta)
                val currentBeats = countCompletedBeatsInStream(buffer, targetBeats)
                if (!emittedFirstText || currentBeats > lastReportedBeats) {
                    emittedFirstText = true
                    lastReportedBeats = currentBeats
                    onStatusProgress("$engineName က အပိုင်းများနှင့် စာတန်းများကို ရေးသားနေသည်...", currentBeats, 1, 1)
                }
            }
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }

        val parsed = parseRecapJson(
            jsonString = jsonString,
            videoName = video.displayName,
            videoUri = video.uriString,
            outputLanguage = config.outputLanguage,
            tone = config.tone,
            length = config.length
        )
        val safeEndMs = video.durationMs.coerceAtLeast(10_000L)
        val alignedBeats = if (parsed.beats.isNotEmpty()) {
            normalizeChapterBeats(parsed.beats, 0L, safeEndMs)
        } else {
            parsed.subtitles.mapIndexed { idx, cue ->
                RecapBeat(
                    timecode = "${formatMsLabel(cue.startMs)} - ${formatMsLabel(cue.endMs)}",
                    visualCue = "Scene ${idx + 1}",
                    narration = cue.text
                )
            }
        }
        val alignedSubs = normalizeChapterSubtitles(
            rawSubs = parsed.subtitles,
            fallbackBeats = alignedBeats,
            chapterStartMs = 0L,
            chapterEndMs = safeEndMs
        )
        return parsed.copy(
            openingHook = parsed.openingHook.ifBlank { alignedBeats.firstOrNull()?.narration.orEmpty() },
            beats = alignedBeats,
            subtitles = alignedSubs
        )
    }

    private suspend fun generateChapteredRecap(
        video: VideoSelection,
        payload: VideoPayload.ChapteredSequence,
        config: RecapRequestConfig,
        externalSubtitleTrack: ExternalSubtitleTrack?,
        speakerRoster: DetectedSpeakerRoster?,
        onStatusProgress: (status: String, completedParts: Int, currentChapter: Int, totalChapters: Int) -> Unit
    ): GeneratedRecap {
        val chapters = payload.chapters
        val totalChapters = chapters.size.coerceAtLeast(1)
        val totalTargetBeats = chapters.sumOf { it.targetBeats }.coerceAtLeast(config.length.targetBeats)

        var resolvedTitle = ""
        var resolvedHook = ""
        var resolvedCta = ""
        val mergedTags = linkedSetOf<String>()
        val mergedBeats = mutableListOf<RecapBeat>()
        val mergedSubtitles = mutableListOf<SubtitleCue>()
        var continuitySummary = ""

        for (chapter in chapters) {
            currentCoroutineContext().ensureActive()
            val chapterStartLabel = formatMsLabel(chapter.startMs)
            val chapterEndLabel = formatMsLabel(chapter.endMs)
            val completedBefore = mergedBeats.size

            val chapterCues = externalSubtitleTrack?.cuesForWindow(chapter.startMs, chapter.endMs).orEmpty()
            val chapterDialogueBlock = ExternalSubtitleParser.formatDialogueBlockForPrompt(chapterCues, maxChars = 3_600)

            val chapterPrompt = buildChapterPrompt(
                video = video,
                chapter = chapter,
                config = config,
                continuitySummary = continuitySummary,
                totalMovieDurationMs = video.durationMs,
                chapterDialogueBlock = chapterDialogueBlock,
                chapterCueCount = chapterCues.size,
                subtitleFileName = externalSubtitleTrack?.fileName,
                speakerRoster = speakerRoster
            )

            val chapterInput = content {
                chapter.frames.forEach { (timestampLabel, bitmap) ->
                    text("Keyframe at $timestampLabel:")
                    image(bitmap)
                }
                text(chapterPrompt)
            }

            val engineName = config.aiEngine.badgeLabel
            val (primarySlot, fallbackSlot) = modelSlotsForEngine(config.aiEngine)
            val readStatus = if (chapterCues.isNotEmpty()) {
                "$engineName · အခန်း ${chapter.chapterIndex}/$totalChapters ($chapterStartLabel-$chapterEndLabel) · စာတန်း ${chapterCues.size} ကြောင်းနှင့် ဖတ်နေသည်..."
            } else {
                "$engineName · အခန်း ${chapter.chapterIndex}/$totalChapters ($chapterStartLabel - $chapterEndLabel) ကို ဖတ်နေသည်..."
            }

            val chapterJson = runWithFallback(
                primarySlot = primarySlot,
                fallbackSlot = fallbackSlot
            ) { slot ->
                onStatusProgress(
                    readStatus,
                    completedBefore,
                    chapter.chapterIndex,
                    totalChapters
                )
                val buffer = StringBuilder()
                var emittedFirst = false
                var lastChapterBeats = 0
                streamSlotText(
                    slot = slot,
                    inputContent = chapterInput,
                    textPrompt = null,
                    promptSummary = chapterPrompt,
                    keyframeLabels = chapter.frames.map { it.first },
                    hasDirectMedia = false
                ) { delta ->
                    buffer.append(delta)
                    val chapterBeats = countCompletedBeatsInStream(buffer, chapter.targetBeats)
                    if (!emittedFirst || chapterBeats > lastChapterBeats) {
                        emittedFirst = true
                        lastChapterBeats = chapterBeats
                        val combinedCompleted = (completedBefore + chapterBeats).coerceIn(0, totalTargetBeats)
                        onStatusProgress(
                            "$engineName · အခန်း ${chapter.chapterIndex}/$totalChapters ($chapterStartLabel - $chapterEndLabel) ရေးသားနေသည်...",
                            combinedCompleted,
                            chapter.chapterIndex,
                            totalChapters
                        )
                    }
                }
            }

            if (chapterJson.isBlank()) {
                throw IllegalStateException("AI returned an empty response for chapter ${chapter.chapterIndex}.")
            }

            val parsed = parseRecapJson(
                jsonString = chapterJson,
                videoName = video.displayName,
                videoUri = video.uriString,
                outputLanguage = config.outputLanguage,
                tone = config.tone,
                length = config.length
            )

            if (chapter.chapterIndex == 1) {
                resolvedTitle = parsed.title
                resolvedHook = parsed.openingHook
            }
            if (chapter.chapterIndex == totalChapters && parsed.closingCta.isNotBlank()) {
                resolvedCta = parsed.closingCta
            }
            mergedTags.addAll(parsed.genreTags)

            val alignedBeats = normalizeChapterBeats(parsed.beats, chapter.startMs, chapter.endMs)
            mergedBeats.addAll(alignedBeats)

            val alignedSubs = normalizeChapterSubtitles(
                rawSubs = parsed.subtitles,
                fallbackBeats = alignedBeats,
                chapterStartMs = chapter.startMs,
                chapterEndMs = chapter.endMs
            )
            mergedSubtitles.addAll(alignedSubs)

            val recentNarration = alignedBeats.takeLast(3).joinToString(" ") { it.narration.trim() }
            if (recentNarration.isNotBlank()) {
                continuitySummary = recentNarration.take(700)
            }

            if (chapter.chapterIndex < totalChapters) {
                kotlinx.coroutines.delay(250L)
            }
        }

        val sortedSubtitles = mergedSubtitles.sortedBy { it.startMs }
        val estSec = (mergedBeats.size * 11).coerceAtLeast(30)
        val estDuration = "${estSec / 60}m ${estSec % 60}s"

        return GeneratedRecap(
            title = resolvedTitle.ifBlank { video.displayName },
            videoName = video.displayName,
            videoUri = video.uriString,
            outputLanguage = config.outputLanguage,
            tone = config.tone,
            length = config.length,
            estimatedDuration = estDuration,
            genreTags = mergedTags.take(4),
            openingHook = resolvedHook.ifBlank { mergedBeats.firstOrNull()?.narration.orEmpty() },
            beats = mergedBeats,
            subtitles = sortedSubtitles,
            closingCta = resolvedCta
        )
    }

    private fun buildChapterPrompt(
        video: VideoSelection,
        chapter: ChapterKeyframeBatch,
        config: RecapRequestConfig,
        continuitySummary: String,
        totalMovieDurationMs: Long,
        chapterDialogueBlock: String,
        chapterCueCount: Int,
        subtitleFileName: String?,
        speakerRoster: DetectedSpeakerRoster? = null
    ): String {
        val startStr = formatMsLabel(chapter.startMs)
        val endStr = formatMsLabel(chapter.endMs)
        val totalStr = formatMsLabel(totalMovieDurationMs.coerceAtLeast(chapter.endMs))
        val focusNote = if (config.customFocus.isNotBlank()) {
            "\nAdditional director focus: ${config.customFocus.trim()}"
        } else {
            ""
        }
        val prevNote = if (continuitySummary.isNotBlank()) {
            "\nStory context from previous chapter (maintain character names & plot continuity, do NOT repeat earlier scenes): $continuitySummary"
        } else {
            ""
        }
        val speakerNote = if (speakerRoster != null && speakerRoster.voiceCount > 0) {
            val mapSuffix = if (speakerRoster.characterSummary.isNotBlank()) {
                " (${speakerRoster.characterSummary})"
            } else ""
            "\nDetected speakers/characters (${speakerRoster.voiceCount} voices)$mapSuffix: preserve who is speaking to whom."
        } else {
            ""
        }
        val dialogueNote = if (chapterDialogueBlock.isNotBlank()) {
            val sourceLabel = subtitleFileName ?: "external subtitles"
            """

            Synchronized Chapter Dialogue ($chapterCueCount cues from $sourceLabel covering $startStr to $endStr):
            Combine what you see in the keyframes with these spoken character lines so character names, motives, humor, and plot twists are completely accurate:
            $chapterDialogueBlock
            """.trimIndent().prependIndent("            ").trimStart()
        } else {
            ""
        }
        val hookNote = if (chapter.chapterIndex == 1) {
            "Provide an attention-grabbing openingHook for the beginning of the movie."
        } else {
            "Set openingHook to a short 1-line transition continuation from the previous act."
        }
        val ctaNote = if (chapter.chapterIndex == chapter.totalChapters) {
            "Provide a strong closingCta wrapping up the ending."
        } else {
            "Keep closingCta brief as a bridge to the next chapter."
        }

        return """
            You are writing Chapter ${chapter.chapterIndex} of ${chapter.totalChapters} for a long movie recap of "${video.displayName}" (total movie length: $totalStr).
            This chapter covers $startStr to $endStr (${chapter.startMs}ms to ${chapter.endMs}ms).$prevNote$speakerNote

            Requirements:
            - ${buildEngineDirective(config.aiEngine)}
            - Output Language: ${config.outputLanguage.promptInstruction}
            - Tone & Style: ${config.tone.promptInstruction}
            - Produce exactly ${chapter.targetBeats} chronological narration beats covering the keyframes and dialogue in this chapter ($startStr to $endStr).
            - STRICT SCENE-TO-STORY LOCK: Every beat's timecode (MM:SS - MM:SS) MUST mark the actual visible start and end of that scene action in the keyframes (use natural variable scene lengths matching real cuts—never split time blindly into equal chunks, and keep beats strictly non-overlapping and chronological from $startStr to $endStr).
            - Produce ${chapter.targetBeats} synchronized subtitle cues with startMs and endMs strictly between ${chapter.startMs} and ${chapter.endMs}, aligned 1-to-1 with each beat.
            - $hookNote
            - $ctaNote$focusNote
            $dialogueNote
        """.trimIndent()
    }

    internal fun normalizeChapterBeats(
        beats: List<RecapBeat>,
        chapterStartMs: Long,
        chapterEndMs: Long
    ): List<RecapBeat> {
        if (beats.isEmpty()) return emptyList()
        val safeEnd = chapterEndMs.coerceAtLeast(chapterStartMs + beats.size * 500L)
        val minStep = 400L

        val rawTokens = beats.map { parseBeatRangeTokensMs(it.timecode) }
        val chapterSpan = (safeEnd - chapterStartMs).coerceAtLeast(1_000L)
        val maxParsed = rawTokens.flatMap { listOfNotNull(it?.first, it?.second) }.maxOrNull()
        val isChapterRelative = chapterStartMs > 0L &&
            maxParsed != null &&
            maxParsed < chapterStartMs &&
            maxParsed <= chapterSpan + 20_000L

        val parsedTokens = if (isChapterRelative) {
            rawTokens.map { pair ->
                pair?.let { (s, e) -> (s + chapterStartMs) to e?.let { it + chapterStartMs } }
            }
        } else {
            rawTokens
        }

        var cursorMs = chapterStartMs
        val lastIdx = beats.lastIndex

        return beats.mapIndexed { idx, beat ->
            val remainingCount = (beats.size - 1 - idx).coerceAtLeast(0)
            val maxStartAllowed = (safeEnd - (remainingCount + 1) * minStep).coerceAtLeast(cursorMs)
            val parsed = parsedTokens[idx]

            val startMs = if (parsed != null) {
                parsed.first.coerceIn(cursorMs, maxStartAllowed)
            } else {
                cursorMs.coerceAtMost(maxStartAllowed)
            }

            val fallbackSlice = ((safeEnd - startMs) / (remainingCount + 1).coerceAtLeast(1)).coerceAtLeast(minStep)
            val nextParsedStart = parsedTokens.getOrNull(idx + 1)?.first
                ?.takeIf { it in (startMs + minStep)..(safeEnd - remainingCount * minStep) }

            val rawEnd = when {
                idx == lastIdx -> safeEnd
                parsed?.second != null && parsed.second!! > startMs + minStep -> parsed.second!!
                nextParsedStart != null -> nextParsedStart
                else -> startMs + fallbackSlice
            }

            val maxEndAllowed = if (idx == lastIdx) safeEnd else (safeEnd - remainingCount * minStep).coerceAtLeast(startMs + minStep)
            val endMs = if (idx == lastIdx) {
                safeEnd.coerceAtLeast(startMs + minStep)
            } else {
                rawEnd.coerceIn(startMs + minStep, maxEndAllowed)
            }

            cursorMs = endMs
            val normalizedTc = "${formatMsLabel(startMs)} - ${formatMsLabel(endMs)}"
            val resolvedSourceTc = if (isChapterRelative) {
                normalizedTc
            } else {
                beat.sourceTimecode.ifBlank { normalizedTc }
            }
            beat.copy(
                timecode = normalizedTc,
                sourceTimecode = resolvedSourceTc
            )
        }
    }

    private fun parseBeatRangeTokensMs(rawTimecode: String): Pair<Long, Long?>? {
        val matches = Regex("""\b(\d{1,2}:\d{2}(?::\d{2})?)\b""").findAll(rawTimecode)
            .mapNotNull { parseCompactTimestampMs(it.groupValues[1]) }
            .toList()
        if (matches.isEmpty()) return null
        return matches[0] to matches.getOrNull(1)
    }

    internal fun normalizeChapterSubtitles(
        rawSubs: List<SubtitleCue>,
        fallbackBeats: List<RecapBeat>,
        chapterStartMs: Long,
        chapterEndMs: Long
    ): List<SubtitleCue> {
        val span = (chapterEndMs - chapterStartMs).coerceAtLeast(2_000L)
        if (rawSubs.isNotEmpty()) {
            val maxRaw = rawSubs.maxOf { maxOf(it.startMs, it.endMs) }
            val isChapterRelative = chapterStartMs > 0L &&
                maxRaw < chapterStartMs &&
                maxRaw <= span + 20_000L
            val shiftedSubs = if (isChapterRelative) {
                rawSubs.map { cue ->
                    cue.copy(
                        startMs = cue.startMs + chapterStartMs,
                        endMs = cue.endMs + chapterStartMs
                    )
                }
            } else {
                rawSubs
            }
            val step = span / shiftedSubs.size.coerceAtLeast(1)
            return shiftedSubs.mapIndexed { idx, cue ->
                val rawStart = cue.startMs
                val inRange = rawStart in chapterStartMs until chapterEndMs
                val start = if (inRange) rawStart else (chapterStartMs + idx * step)
                val end = if (inRange && cue.endMs > start) {
                    cue.endMs.coerceAtMost(chapterEndMs)
                } else {
                    (start + step).coerceAtMost(chapterEndMs).coerceAtLeast(start + 800L)
                }
                cue.copy(startMs = start, endMs = end)
            }
        }
        return deriveSubtitlesFromBeatTimecodes(
            beats = fallbackBeats,
            rangeStartMs = chapterStartMs,
            rangeEndMs = chapterEndMs
        )
    }

    private fun deriveSubtitlesFromBeatTimecodes(
        beats: List<RecapBeat>,
        rangeStartMs: Long,
        rangeEndMs: Long
    ): List<SubtitleCue> {
        if (beats.isEmpty()) return emptyList()
        val safeEnd = rangeEndMs.coerceAtLeast(rangeStartMs + beats.size * 800L)
        val span = (safeEnd - rangeStartMs).coerceAtLeast(2_000L)
        val step = span / beats.size.coerceAtLeast(1)
        var cursor = rangeStartMs
        return beats.mapIndexedNotNull { idx, beat ->
            val text = beat.narration.trim()
            if (text.isEmpty()) return@mapIndexedNotNull null
            val parsed = parseBeatRangeTokensMs(beat.sourceTimecode.ifBlank { beat.timecode })
            val defaultStart = (rangeStartMs + idx * step).coerceAtLeast(cursor)
            val start = (parsed?.first ?: defaultStart).coerceIn(cursor, (safeEnd - 500L).coerceAtLeast(cursor))
            val defaultEnd = (start + step).coerceAtMost(safeEnd).coerceAtLeast(start + 800L)
            val nextStart = beats.getOrNull(idx + 1)
                ?.let { parseBeatRangeTokensMs(it.sourceTimecode.ifBlank { it.timecode })?.first }
                ?.takeIf { it > start + 400L }
            val end = (parsed?.second?.takeIf { it > start + 400L } ?: nextStart ?: defaultEnd)
                .coerceIn(start + 400L, safeEnd)
            cursor = end
            SubtitleCue(startMs = start, endMs = end, text = text)
        }
    }

    private fun formatMsLabel(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }
    }

    suspend fun refineRecap(
        current: GeneratedRecap,
        instruction: String,
        aiEngine: AiEngineMode = AiEngineMode.HMA_AI,
        onStatusProgress: (String) -> Unit
    ): GeneratedRecap {
        val currentJson = serializeRecapToPromptJson(current)
        val (primarySlot, fallbackSlot) = modelSlotsForEngine(aiEngine)
        val engineName = aiEngine.badgeLabel
        val refinePrompt = """
            ${buildEngineDirective(aiEngine)}
            Refine both the voiceover script beats and the timecoded subtitles in the following JSON based on this instruction:
            "$instruction"

            Keep the JSON schema identical, preserve accurate timecodes and sourceTimecode anchors, and update both beats and subtitles consistently.

            Current recap JSON:
            $currentJson
        """.trimIndent()

        val jsonString = runWithFallback(
            primarySlot = primarySlot,
            fallbackSlot = fallbackSlot
        ) { slot ->
            onStatusProgress("$engineName ဖြင့် ပြန်လည်ပြင်ဆင်နေသည်...")
            streamSlotText(
                slot = slot,
                inputContent = null,
                textPrompt = refinePrompt,
                promptSummary = refinePrompt
            ) {}
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty refinement response.")
        }

        val parsed = parseRecapJson(
            jsonString = jsonString,
            videoName = current.videoName,
            videoUri = current.videoUri,
            outputLanguage = current.outputLanguage,
            tone = current.tone,
            length = current.length,
            existingId = current.id
        )
        if (parsed.beats.isEmpty() && parsed.subtitles.isEmpty()) {
            throw IllegalStateException("AI returned an incomplete refined script. Please try again.")
        }

        val ensuredBeats = if (parsed.beats.isNotEmpty()) {
            parsed.beats.mapIndexed { idx, beat ->
                val inheritedSource = current.beats.getOrNull(idx)?.let {
                    it.sourceTimecode.ifBlank { it.timecode }
                }.orEmpty()
                val preservedSource = when {
                    beat.sourceTimecode.isNotBlank() && beat.sourceTimecode != beat.timecode -> beat.sourceTimecode
                    inheritedSource.isNotBlank() -> inheritedSource
                    else -> beat.sourceTimecode.ifBlank { beat.timecode }
                }
                beat.copy(sourceTimecode = preservedSource)
            }
        } else {
            parsed.subtitles.mapIndexed { idx, cue ->
                val tc = "${formatMsLabel(cue.startMs)} - ${formatMsLabel(cue.endMs)}"
                RecapBeat(
                    timecode = tc,
                    visualCue = "Scene ${idx + 1}",
                    narration = cue.text,
                    sourceTimecode = tc
                )
            }
        }

        val maxSubEnd = parsed.subtitles.maxOfOrNull { it.endMs }
            ?: current.subtitles.maxOfOrNull { it.endMs }
            ?: (ensuredBeats.size * 6_000L).coerceAtLeast(10_000L)
        val ensuredSubs = parsed.subtitles.ifEmpty {
            deriveSubtitlesFromBeatTimecodes(ensuredBeats, 0L, maxSubEnd)
        }

        return parsed.copy(
            openingHook = parsed.openingHook.ifBlank { ensuredBeats.firstOrNull()?.narration.orEmpty() },
            beats = ensuredBeats,
            subtitles = ensuredSubs,
            createdAt = current.createdAt
        )
    }

    suspend fun generateFairUsePackage(
        title: String,
        recapScript: String,
        languageFlag: ExportLanguageFilter,
        aiEngine: AiEngineMode = AiEngineMode.HMA_AI
    ): FairUsePackage {
        val langNote = when (languageFlag) {
            ExportLanguageFilter.BURMESE -> "Write transformedTitle and descriptionHook in vivid Burmese (Myanmar Unicode), keep disclaimer clear in Burmese + English Fair Use Section 107 terms."
            ExportLanguageFilter.THAI -> "Write transformedTitle and descriptionHook in Thai with standard Fair Use disclaimer."
            ExportLanguageFilter.JAPANESE -> "Write transformedTitle and descriptionHook in Japanese with standard Fair Use disclaimer."
            else -> "Write transformedTitle, descriptionHook, and Fair Use Section 107 disclaimer in crisp English."
        }
        val engineAngle = if (aiEngine == AiEngineMode.HMA_AI) {
            "Engine Style (HMA AI): Craft a punchy, viral Burmese-first movie recap title and hook highlighting storytelling critique and commentary."
        } else {
            "Engine Style (Gemini AI): Craft a clear, balanced transformative movie commentary title and summary."
        }
        val prompt = """
            Generate a Fair Use publishing pack for a transformative movie recap video.
            Video title: "$title"
            Recap narration excerpt:
            ${recapScript.take(1800)}

            Instructions:
            - $engineAngle
            - $langNote
            - Provide 6 concise hashtags starting with # (e.g. #movierecap #fairuse #cinema).
            - Emphasize commentary, critique, and transformative storytelling in descriptionHook & disclaimerText.
        """.trimIndent()

        val jsonStr = runWithFallback(
            primarySlot = RecapModelSlot.FAIR_USE_PRIMARY,
            fallbackSlot = RecapModelSlot.FAIR_USE_FALLBACK
        ) { slot ->
            streamSlotText(
                slot = slot,
                inputContent = null,
                textPrompt = prompt,
                promptSummary = prompt
            ) {}
        }
        if (jsonStr.isBlank()) {
            throw IllegalStateException("Fair Use generator returned an empty response.")
        }
        val normalizedJson = sanitizeTrailingCommas(extractJsonCandidate(jsonStr) ?: jsonStr)
        val obj = try {
            JSONObject(normalizedJson)
        } catch (e: Exception) {
            throw IllegalStateException("Fair Use generator returned invalid JSON. Please retry.", e)
        }
        val tagsArray = obj.optJSONArray("hashtags") ?: JSONArray()
        val tags = (0 until tagsArray.length()).mapNotNull { idx ->
            tagsArray.optString(idx).trim().takeIf { it.isNotEmpty() }
        }.ifEmpty { listOf("#movierecap", "#fairuse", "#filmcommentary", "#hmaai") }

        return FairUsePackage(
            transformedTitle = obj.optString("transformedTitle").ifBlank { title },
            hashtags = tags,
            descriptionHook = obj.optString("descriptionHook"),
            disclaimerText = obj.optString("disclaimerText").ifBlank {
                "Copyright Disclaimer under Section 107 of the Copyright Act 1976: allowance is made for fair use for commentary, criticism, and transformative storytelling."
            }
        )
    }

    fun buildManualCopyPrompt(
        video: VideoSelection,
        config: RecapRequestConfig,
        externalSubtitleTrack: ExternalSubtitleTrack?,
        speakerRoster: DetectedSpeakerRoster?
    ): String {
        val durationMs = video.durationMs.coerceAtLeast(5_000L)
        val totalLabel = formatMsLabel(durationMs)
        val syncedCues = externalSubtitleTrack?.adjustedCues().orEmpty()
        val dialogueBlock = ExternalSubtitleParser.formatDialogueBlockForPrompt(syncedCues, maxChars = 10_000)

        return buildString {
            if (config.aiEngine == AiEngineMode.HMA_AI) {
                appendLine("You are HMA AI Director, an expert Burmese & English movie recap storyteller.")
                appendLine("Focus on scroll-stopping 3-second Burmese hooks, vivid spoken narration flow, emotional twists, and crisp 1-line subtitles.")
            } else {
                appendLine("You are Gemini AI, an expert Burmese & English movie recap scriptwriter.")
            }
            appendLine("Video: \"${video.displayName}\" (0:00-$totalLabel, ${config.length.targetBeats} parts)")
            appendLine("Output Language: ${config.outputLanguage.promptInstruction}")
            appendLine("Narration Style: ${config.tone.promptInstruction}")
            if (config.customFocus.isNotBlank()) {
                appendLine("Additional Focus: ${config.customFocus.trim()}")
            }
            if (speakerRoster != null && speakerRoster.voiceCount > 0) {
                val mapText = speakerRoster.characterSummary.ifBlank { "${speakerRoster.voiceCount} voices" }
                appendLine("Detected Speakers (${speakerRoster.voiceCount} voices): $mapText")
            }
            if (dialogueBlock.isNotBlank() && externalSubtitleTrack != null) {
                appendLine()
                appendLine("Synchronized Dialogue (${syncedCues.size} cues from ${externalSubtitleTrack.fileName}):")
                appendLine(dialogueBlock)
            }
            appendLine()
            appendLine("Task:")
            appendLine("Write ${config.length.targetBeats} chronological voiceover parts spanning 0:00 to $totalLabel.")
            appendLine("Lock each part's timecode strictly to the visible scene action in the video (variable scene durations, sequential & non-overlapping).")
            appendLine("Either return clean JSON with {\"title\":..., \"openingHook\":..., \"beats\":[{\"timecode\":\"00:00 - 00:15\",\"visualCue\":\"...\",\"narration\":\"...\"}], \"subtitles\":[{\"startMs\":0,\"endMs\":15000,\"text\":\"...\"}], \"closingCta\":\"...\"} OR numbered lines with timecodes like:")
            appendLine("1. [00:00 - 00:15] Narration text...")
        }.trim()
    }

    fun parseManualAiResponse(
        rawText: String,
        video: VideoSelection,
        config: RecapRequestConfig
    ): GeneratedRecap {
        val cleaned = rawText.trim()
        require(cleaned.isNotBlank()) { "Manual answer is empty." }

        val durationMs = video.durationMs.coerceAtLeast(10_000L)

        // 1. Try fenced JSON or raw JSON object cleanly without leaking broken JSON syntax into voice lines
        val looksLikeJson = cleaned.startsWith("{") ||
            cleaned.contains("```json", ignoreCase = true) ||
            (cleaned.contains("\"beats\"") && cleaned.contains(":")) ||
            (cleaned.contains("\"subtitles\"") && cleaned.contains(":"))
        val candidateJson = extractJsonCandidate(cleaned)
        if (candidateJson != null) {
            val sanitized = sanitizeTrailingCommas(candidateJson)
            val parsedResult = runCatching {
                parseRecapJson(
                    jsonString = sanitized,
                    videoName = video.displayName,
                    videoUri = video.uriString,
                    outputLanguage = config.outputLanguage,
                    tone = config.tone,
                    length = config.length
                )
            }
            val parsed = parsedResult.getOrNull()
            if (parsed != null && (parsed.beats.isNotEmpty() || parsed.subtitles.isNotEmpty())) {
                val ensuredBeats = parsed.beats.ifEmpty {
                    parsed.subtitles.mapIndexed { idx, cue ->
                        val tc = "${formatMsLabel(cue.startMs)} - ${formatMsLabel(cue.endMs)}"
                        RecapBeat(
                            timecode = tc,
                            visualCue = "Part ${idx + 1}",
                            narration = cue.text,
                            sourceTimecode = tc
                        )
                    }
                }
                val ensuredSubs = parsed.subtitles.ifEmpty {
                    deriveSubtitlesFromBeatTimecodes(ensuredBeats, 0L, durationMs)
                }
                return parsed.copy(
                    openingHook = parsed.openingHook.ifBlank { ensuredBeats.firstOrNull()?.narration.orEmpty() },
                    beats = ensuredBeats,
                    subtitles = ensuredSubs,
                    estimatedDuration = formatMsLabel(durationMs)
                )
            }
            if (looksLikeJson) {
                throw IllegalArgumentException(
                    "Invalid or incomplete JSON in manual answer. Please paste valid recap JSON or numbered lines."
                )
            }
        } else if (looksLikeJson) {
            throw IllegalArgumentException(
                "Incomplete JSON detected in manual answer. Please copy the full JSON output and retry."
            )
        }

        // 2. Parse timestamped lines or numbered / plain paragraph lines
        val timestampRangeRegex = Regex(
            """^\s*(?:\d+[.):]\s*)?[\[(]?\s*((?:\d{1,2}:)?\d{1,2}:\d{2})\s*(?:-|–|to|-->)\s*((?:\d{1,2}:)?\d{1,2}:\d{2})\s*[\])]?\s*[:\-–]?\s*(.+)$"""
        )
        val singleTimestampRegex = Regex(
            """^\s*(?:\d+[.):]\s*)?[\[(]?\s*((?:\d{1,2}:)?\d{1,2}:\d{2})\s*[\])]?\s*[:\-–]?\s*(.+)$"""
        )
        val numberedPrefixRegex = Regex("""^\s*(?:\d+[.)]|[-•*])\s+(.+)$""")

        val rawLines = cleaned.lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.startsWith("```") &&
                    !line.startsWith("{") &&
                    !line.startsWith("}")
            }

        val parsedBeats = mutableListOf<RecapBeat>()
        val parsedSubs = mutableListOf<SubtitleCue>()

        for ((idx, line) in rawLines.withIndex()) {
            val rangeMatch = timestampRangeRegex.matchEntire(line)
            if (rangeMatch != null) {
                val sMs = parseCompactTimestampMs(rangeMatch.groupValues[1]) ?: 0L
                val eMs = (parseCompactTimestampMs(rangeMatch.groupValues[2]) ?: (sMs + 3_000L))
                    .coerceAtLeast(sMs + 500L)
                val body = rangeMatch.groupValues[3].trim()
                if (body.isNotEmpty()) {
                    parsedBeats.add(
                        RecapBeat(
                            timecode = "${formatMsLabel(sMs)} - ${formatMsLabel(eMs)}",
                            visualCue = "Part ${parsedBeats.size + 1}",
                            narration = body
                        )
                    )
                    parsedSubs.add(SubtitleCue(startMs = sMs, endMs = eMs, text = body))
                    continue
                }
            }

            val singleMatch = singleTimestampRegex.matchEntire(line)
            if (singleMatch != null) {
                val sMs = parseCompactTimestampMs(singleMatch.groupValues[1]) ?: 0L
                val body = singleMatch.groupValues[2].trim()
                if (body.isNotEmpty()) {
                    parsedBeats.add(
                        RecapBeat(
                            timecode = formatMsLabel(sMs),
                            visualCue = "Part ${parsedBeats.size + 1}",
                            narration = body
                        )
                    )
                    parsedSubs.add(
                        SubtitleCue(
                            startMs = sMs,
                            endMs = (sMs + 3_500L).coerceAtMost(durationMs.coerceAtLeast(sMs + 800L)),
                            text = body
                        )
                    )
                    continue
                }
            }

            val stripped = numberedPrefixRegex.matchEntire(line)?.groupValues?.get(1)?.trim() ?: line
            if (stripped.isNotEmpty()) {
                val step = (durationMs / rawLines.size.coerceAtLeast(1)).coerceAtLeast(800L)
                val sMs = idx * step
                val eMs = ((idx + 1) * step).coerceAtMost(durationMs).coerceAtLeast(sMs + 800L)
                parsedBeats.add(
                    RecapBeat(
                        timecode = "${formatMsLabel(sMs)} - ${formatMsLabel(eMs)}",
                        visualCue = "Part ${parsedBeats.size + 1}",
                        narration = stripped
                    )
                )
                parsedSubs.add(SubtitleCue(startMs = sMs, endMs = eMs, text = stripped))
            }
        }

        // Fix single-timestamp cue end times cleanly so they don't overlap
        val finalizedSubs = parsedSubs.mapIndexed { idx, cue ->
            val nextStart = parsedSubs.getOrNull(idx + 1)?.startMs
            if (nextStart != null && nextStart > cue.startMs + 400L && cue.endMs > nextStart) {
                cue.copy(endMs = (nextStart - 50L).coerceAtLeast(cue.startMs + 400L))
            } else {
                cue
            }
        }

        return GeneratedRecap(
            title = video.displayName,
            videoName = video.displayName,
            videoUri = video.uriString,
            outputLanguage = config.outputLanguage,
            tone = config.tone,
            length = config.length,
            estimatedDuration = formatMsLabel(durationMs),
            genreTags = listOf("Manual"),
            openingHook = parsedBeats.firstOrNull()?.narration.orEmpty(),
            beats = parsedBeats,
            subtitles = finalizedSubs,
            closingCta = ""
        )
    }

    private fun extractJsonCandidate(raw: String): String? {
        val fenced = Regex("""```(?:json)?\s*([\s\S]*?)```""", RegexOption.IGNORE_CASE).find(raw)
        if (fenced != null) {
            val inner = fenced.groupValues[1].trim()
            if (inner.startsWith("{")) return inner
        }
        val firstBrace = raw.indexOf('{')
        val lastBrace = raw.lastIndexOf('}')
        if (firstBrace != -1 && lastBrace > firstBrace) {
            return raw.substring(firstBrace, lastBrace + 1)
        }
        return null
    }

    private fun sanitizeTrailingCommas(rawJson: String): String =
        rawJson.replace(Regex(",\\s*([}\\]])"), "$1").trim()

    private fun parseCompactTimestampMs(raw: String): Long? {
        val parts = raw.trim().split(':').map { it.toLongOrNull() ?: return null }
        return when (parts.size) {
            2 -> (parts[0] * 60_000L) + (parts[1] * 1_000L)
            3 -> (parts[0] * 3_600_000L) + (parts[1] * 60_000L) + (parts[2] * 1_000L)
            else -> null
        }
    }

    private fun buildRecapPrompt(
        video: VideoSelection,
        config: RecapRequestConfig,
        isKeyframeSequence: Boolean,
        externalSubtitleTrack: ExternalSubtitleTrack? = null,
        speakerRoster: DetectedSpeakerRoster? = null
    ): String {
        val durationMs = video.durationMs.coerceAtLeast(5_000L)
        val durationSec = (durationMs / 1000L).coerceAtLeast(1L)
        val focusNote = if (config.customFocus.isNotBlank()) {
            "\nAdditional director focus: ${config.customFocus.trim()}"
        } else {
            ""
        }
        val mediaNote = if (isKeyframeSequence) {
            "You are given chronological keyframes sampled from a ${durationSec}s (${durationMs}ms) video named \"${video.displayName}\"."
        } else {
            "Analyze the full ${durationSec}s (${durationMs}ms) video named \"${video.displayName}\"."
        }
        val speakerNote = if (speakerRoster != null && speakerRoster.voiceCount > 0) {
            val rosterDetail = if (speakerRoster.characterSummary.isNotBlank()) {
                " (${speakerRoster.characterSummary})"
            } else ""
            "\nDetected Speakers: ${speakerRoster.voiceCount} voices$rosterDetail. Maintain clear who-speaks-to-whom accuracy."
        } else {
            ""
        }
        val syncedCues = externalSubtitleTrack?.cuesForWindow(0L, durationMs).orEmpty()
        val dialogueBlock = ExternalSubtitleParser.formatDialogueBlockForPrompt(syncedCues, maxChars = 4_000)
        val dialogueSection = if (dialogueBlock.isNotBlank() && externalSubtitleTrack != null) {
            """

            Synchronized External Dialogue Transcript (${externalSubtitleTrack.fileName}, ${externalSubtitleTrack.format.badge}):
            Use these timecoded lines alongside the video frames so spoken dialogue, names, and plot turns are accurate:
            $dialogueBlock
            """.trimIndent()
        } else {
            ""
        }

        return """
            $mediaNote$speakerNote
            ${buildEngineDirective(config.aiEngine)}
            Create both a structured movie/video recap voiceover script AND synchronized timecoded subtitles:
            - Output Language: ${config.outputLanguage.promptInstruction}
            - Tone & Style: ${config.tone.promptInstruction}
            - Pacing & Length: ${config.length.promptInstruction} (aim for roughly ${config.length.targetBeats} beats)
            - Strict Scene-to-Story Lock: Anchor each beat's MM:SS - MM:SS timecode strictly to the exact visible scene action and dialogue occurring on screen (natural variable scene lengths covering 00:00 to ${formatMsLabel(durationMs)} chronologically without overlapping).
            - Subtitles: Generate chronological subtitle cues matching each beat between 0ms and ${durationMs}ms so viewers can follow along 1-to-1 and export as .srt.$focusNote

            Ensure every beat has an accurate scene timecode range within ${durationSec}s, a visual cue, and voiceover narration strictly matching what happens in that scene.
            $dialogueSection
        """.trimIndent()
    }

    internal fun parseRecapJson(
        jsonString: String,
        videoName: String,
        videoUri: String?,
        outputLanguage: RecapOutputLanguage,
        tone: RecapTone,
        length: RecapLength,
        existingId: Long = 0L
    ): GeneratedRecap {
        val normalized = sanitizeTrailingCommas(extractJsonCandidate(jsonString) ?: jsonString)
        val json = try {
            JSONObject(normalized)
        } catch (e: Exception) {
            throw IllegalStateException("AI response JSON was incomplete or malformed. Please retry.", e)
        }
        val title = json.optString("title").ifBlank { videoName }
        val estimatedDuration = json.optString("estimatedDuration").ifBlank { "1m 30s" }
        val openingHook = json.optString("openingHook")
        val closingCta = json.optString("closingCta")

        val tagsArray = json.optJSONArray("genreTags") ?: JSONArray()
        val genreTags = (0 until tagsArray.length()).mapNotNull { idx ->
            tagsArray.optString(idx).takeIf { it.isNotBlank() }
        }

        val beatsArray = json.optJSONArray("beats") ?: JSONArray()
        val beats = (0 until beatsArray.length()).mapNotNull { idx ->
            val obj = beatsArray.optJSONObject(idx) ?: return@mapNotNull null
            val timecode = obj.optString("timecode").ifBlank { "00:00" }
            val sourceTimecode = obj.optString("sourceTimecode").ifBlank { timecode }
            RecapBeat(
                timecode = timecode,
                visualCue = obj.optString("visualCue"),
                narration = obj.optString("narration"),
                sourceTimecode = sourceTimecode
            )
        }

        val subsArray = json.optJSONArray("subtitles") ?: JSONArray()
        val subtitles = (0 until subsArray.length()).mapNotNull { idx ->
            val obj = subsArray.optJSONObject(idx) ?: return@mapNotNull null
            val text = obj.optString("text").trim()
            if (text.isEmpty()) return@mapNotNull null
            val start = obj.optLong("startMs", 0L).coerceAtLeast(0L)
            val end = obj.optLong("endMs", start + 3_000L).coerceAtLeast(start + 500L)
            SubtitleCue(startMs = start, endMs = end, text = text)
        }.sortedBy { it.startMs }

        return GeneratedRecap(
            id = existingId,
            title = title,
            videoName = videoName,
            videoUri = videoUri,
            outputLanguage = outputLanguage,
            tone = tone,
            length = length,
            estimatedDuration = estimatedDuration,
            genreTags = genreTags,
            openingHook = openingHook,
            beats = beats,
            subtitles = subtitles,
            closingCta = closingCta
        )
    }

    internal fun serializeRecapToPromptJson(recap: GeneratedRecap): String {
        val root = JSONObject()
        root.put("title", recap.title)
        root.put("estimatedDuration", recap.estimatedDuration)
        root.put("genreTags", JSONArray(recap.genreTags))
        root.put("openingHook", recap.openingHook)
        val beatsArray = JSONArray()
        recap.beats.forEach { beat ->
            beatsArray.put(
                JSONObject().apply {
                    put("timecode", beat.timecode)
                    put("sourceTimecode", beat.sourceTimecode.ifBlank { beat.timecode })
                    put("visualCue", beat.visualCue)
                    put("narration", beat.narration)
                }
            )
        }
        root.put("beats", beatsArray)
        val subsArray = JSONArray()
        recap.subtitles.forEach { cue ->
            subsArray.put(
                JSONObject().apply {
                    put("startMs", cue.startMs)
                    put("endMs", cue.endMs)
                    put("text", cue.text)
                }
            )
        }
        root.put("subtitles", subsArray)
        root.put("closingCta", recap.closingCta)
        return root.toString()
    }

    private fun countCompletedBeatsInStream(buffer: StringBuilder, maxBeats: Int): Int {
        val text = buffer.toString()
        val marker = "\"narration\""
        var count = 0
        var searchIndex = 0
        while (true) {
            val found = text.indexOf(marker, searchIndex)
            if (found == -1) break
            count++
            searchIndex = found + marker.length
        }
        return count.coerceIn(0, maxBeats)
    }
}
