package com.example.data.model

import android.graphics.Bitmap
import java.util.Locale

enum class AppUiLanguage(val code: String, val badge: String) {
    BURMESE("my", "MM"),
    ENGLISH("en", "EN")
}

enum class AiEngineMode(
    val id: String,
    val badgeLabel: String,
    val displayNameMm: String,
    val displayNameEn: String
) {
    GEMINI_AI(
        id = "gemini_ai",
        badgeLabel = "Gemini AI",
        displayNameMm = "Gemini AI အင်ဂျင်",
        displayNameEn = "Gemini AI Engine"
    ),
    HMA_AI(
        id = "hma_ai",
        badgeLabel = "HMA AI",
        displayNameMm = "HMA AI အင်ဂျင်",
        displayNameEn = "HMA AI Engine"
    )
}

enum class HelpStepCategory(
    val stepNumber: Int,
    val labelMm: String,
    val labelEn: String,
    val dotColorHex: Long
) {
    VIDEO(1, "ဗီဒီယို", "Video", 0xFF2563EB),
    SCRIPT(2, "ဇာတ်ညွှန်း", "Script", 0xFF7C3AED),
    VOICES(3, "အသံများ", "Voices", 0xFF0D9488),
    EDIT(4, "တည်းဖြတ်", "Edit", 0xFFDB2777),
    EXPORT(5, "ထုတ်ပြီး", "Export", 0xFFEA6D3C)
}

enum class VideoStudioTab {
    SCRIPT,
    VOICES,
    EDIT
}

data class MediaPrepProgress(
    val progress: Float = 1f,
    val statusText: String = "",
    val isPreparing: Boolean = false,
    val completedParts: Int = 0,
    val targetParts: Int = 7,
    val currentChapter: Int = 0,
    val totalChapters: Int = 0,
    val startedAtMs: Long = 0L
)

enum class VoiceTier {
    LITE,
    STANDARD
}

enum class VoicePersona(
    val displayNameEn: String,
    val displayNameMm: String,
    val geminiVoiceName: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val tier: VoiceTier,
    val genderMm: String,
    val genderEn: String,
    val isFreeTier: Boolean = false,
    val roleTagMm: String = "",
    val roleTagEn: String = ""
) {
    THIHA_FREE(
        displayNameEn = "Thiha (Free)",
        displayNameMm = "သီဟ (Free)",
        geminiVoiceName = "my-MM-ThihaNeural",
        accentHex = 0xFF0EA5E9,
        secondaryHex = 0xFF7DD3FC,
        tier = VoiceTier.LITE,
        genderMm = "အမျိုးသား",
        genderEn = "Male",
        isFreeTier = true,
        roleTagMm = "လူလတ်ပိုင်း ဇာတ်ကြောင်းပြော",
        roleTagEn = "Middle-Aged Narrator"
    ),
    NILAR_FREE(
        displayNameEn = "Nilar (Free)",
        displayNameMm = "နီလာ (Free)",
        geminiVoiceName = "my-MM-NilarNeural",
        accentHex = 0xFFEA6D3C,
        secondaryHex = 0xFFFCA5A5,
        tier = VoiceTier.LITE,
        genderMm = "အမျိုးသမီး",
        genderEn = "Female",
        isFreeTier = true,
        roleTagMm = "ကြည်လင် ချိုသာ",
        roleTagEn = "Clear Female Voice"
    ),
    HMA_VOICE(
        displayNameEn = "HMA Voice",
        displayNameMm = "HMA Voice",
        geminiVoiceName = "KORE",
        accentHex = 0xFF1F7A8C,
        secondaryHex = 0xFF63C5DA,
        tier = VoiceTier.STANDARD,
        genderMm = "အမျိုးသား",
        genderEn = "Male",
        isFreeTier = false,
        roleTagMm = "Studio ဇာတ်ကြောင်း",
        roleTagEn = "Studio Narrator"
    ),
    HMA_DEEP(
        displayNameEn = "HMA Deep",
        displayNameMm = "HMA Deep",
        geminiVoiceName = "FENRIR",
        accentHex = 0xFF9E7B66,
        secondaryHex = 0xFFD9C3B4,
        tier = VoiceTier.STANDARD,
        genderMm = "အမျိုးသား",
        genderEn = "Male",
        isFreeTier = false,
        roleTagMm = "အသံဩဇာ နက်ရှိုင်း",
        roleTagEn = "Deep Dramatic"
    ),
    HMA_GIRL(
        displayNameEn = "HMA Girl",
        displayNameMm = "HMA Girl",
        geminiVoiceName = "AOEDE",
        accentHex = 0xFFB8783A,
        secondaryHex = 0xFFE8BA73,
        tier = VoiceTier.STANDARD,
        genderMm = "အမျိုးသမီး",
        genderEn = "Female",
        isFreeTier = false,
        roleTagMm = "ချိုသာ ဇာတ်ကြောင်း",
        roleTagEn = "Warm Storyteller"
    );

    fun freeFallback(): VoicePersona =
        if (genderEn == "Female") NILAR_FREE else THIHA_FREE

    companion object {
        fun fromStorageName(raw: String): VoicePersona = when (raw) {
            "LITE_VOICE" -> NILAR_FREE
            else -> runCatching { valueOf(raw) }.getOrDefault(THIHA_FREE)
        }
    }
}

data class BatchVoiceState(
    val isBatchRunning: Boolean = false,
    val activeLineIndex: Int? = null,
    val lineAudioMap: Map<Int, GeneratedAudioClip> = emptyMap(),
    val previewingPersona: VoicePersona? = null,
    val isLoadingPreview: Boolean = false
)

data class GeneratedAudioClip(
    val id: Long = 0L,
    val text: String,
    val voicePersona: VoicePersona,
    val speed: Float,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long = System.currentTimeMillis()
)

enum class EditorAspectMode(val labelMm: String, val labelEn: String, val ratio: Float?) {
    ORIGINAL("မူရင်း", "Original", null),
    VERTICAL_9_16("9:16 TikTok", "9:16 Vertical", 9f / 16f),
    SQUARE_1_1("1:1 Square", "1:1 Square", 1f),
    LANDSCAPE_16_9("16:9 Wide", "16:9 Wide", 16f / 9f)
}

data class TimelineClip(
    val id: String,
    val orderIndex: Int,
    val text: String,
    val audioFilePath: String,
    val audioDurationMs: Long,
    val sourceStartMs: Long,
    val sourceEndMs: Long,
    val voiceSpeed: Float = 1.0f,
    val videoSpeed: Float = 1.0f,
    val isMuted: Boolean = false,
    val isSplitChild: Boolean = false,
    val audioStartMs: Long = 0L
) {
    val effectiveAudioDurationMs: Long
        get() = ((audioDurationMs.coerceAtLeast(400L)) / voiceSpeed.coerceIn(0.5f, 2.0f)).toLong().coerceAtLeast(400L)

    val sourceDurationMs: Long
        get() = (sourceEndMs - sourceStartMs).coerceAtLeast(300L)

    val actualVideoDurationMs: Long
        get() = (sourceDurationMs.toFloat() / videoSpeed.coerceIn(0.15f, 4.0f)).toLong().coerceAtLeast(250L)

    val syncDriftMs: Long
        get() = actualVideoDurationMs - effectiveAudioDurationMs

    val timelineDurationMs: Long
        get() = effectiveAudioDurationMs
}

data class TimelineMetrics(
    val estimatedMb: Int,
    val cutCount: Int,
    val totalClips: Int,
    val fastCount: Int,
    val slowCount: Int,
    val chainedCount: Int
)

enum class EditorCaptionStyle(val labelMm: String, val labelEn: String) {
    DARK_PILL("အနက် ဘောက်စ်", "Dark Pill"),
    YELLOW_CINEMA("အဝါ ရုပ်ရှင်", "Yellow Cinema"),
    CLEAN_OUTLINE("အဖြူ + အနားသတ်", "Clean Outline"),
    BROADCAST_BAR("တန်းရှည် Bar", "Broadcast Bar")
}

enum class EditorCaptionFont(
    val labelMm: String,
    val labelEn: String,
    val taglineMm: String,
    val taglineEn: String,
    val isBoldWeight: Boolean
) {
    NOTO_SANS("Noto Sans", "Noto Sans", "သန့်ရှင်း Sans", "Modern Sans", false),
    NOTO_SERIF("Noto Serif", "Noto Serif", "စာအုပ် Serif", "Editorial Serif", false),
    PADAUK("ပိတောက် (Padauk)", "Padauk", "ရိုးရာ Padauk", "Classic Padauk", false),
    BOLD_DISPLAY("စာလုံးအထူ", "Bold Display", "ခေါင်းစဉ် အထူ", "Bold Display", true)
}

enum class EditorCaptionBoxShape(val labelMm: String, val labelEn: String) {
    NONE("မထည့်", "None"),
    PILL("Pill ဘဲဥ", "Pill"),
    ROUNDED_CARD("ကတ်ဘောက်စ်", "Card"),
    FULL_BAR("တန်းအပြည့်", "Full Bar")
}

enum class EditorCaptionPosition(val labelMm: String, val labelEn: String) {
    BOTTOM("အောက်ခြေ", "Bottom"),
    MID_LOW("အောက်အလယ်", "Mid-Low"),
    TOP("အပေါ်", "Top")
}

enum class EditorCaptionSize(
    val labelMm: String,
    val labelEn: String,
    val scaleFactor: Float
) {
    COMPACT("သေး", "Small", 0.85f),
    STANDARD("ပုံမှန်", "Medium", 1.0f),
    LARGE("ကြီး", "Large", 1.22f)
}

data class CaptionColorOption(
    val nameMm: String,
    val nameEn: String,
    val argb: Int
)

object CaptionCustomizationPalette {
    val textColors: List<CaptionColorOption> = listOf(
        CaptionColorOption("အဖြူ", "White", 0xFFFFFFFF.toInt()),
        CaptionColorOption("ရွှေဝါ", "Cinema Gold", 0xFFFFD54F.toInt()),
        CaptionColorOption("မိုးပြာ", "Ice Cyan", 0xFF64DFDF.toInt()),
        CaptionColorOption("ပန်းဆီ", "Coral Rose", 0xFFFF758F.toInt()),
        CaptionColorOption("စိမ်းနု", "Mint Lime", 0xFF80ED99.toInt()),
        CaptionColorOption("အနက်", "Obsidian Ink", 0xFF141418.toInt())
    )

    val outlineColors: List<CaptionColorOption> = listOf(
        CaptionColorOption("အနက်စစ်", "Pitch Black", 0xFF000000.toInt()),
        CaptionColorOption("နက်ပြာ", "Deep Navy", 0xFF0F172A.toInt()),
        CaptionColorOption("ကြက်သွေး", "Crimson", 0xFF991B1B.toInt()),
        CaptionColorOption("လိမ္မော်ရင့်", "Amber", 0xFFC2410C.toInt()),
        CaptionColorOption("အဖြူ", "Pure White", 0xFFFFFFFF.toInt())
    )

    val boxColors: List<CaptionColorOption> = listOf(
        CaptionColorOption("အနက်", "Obsidian", 0xFF0C0E12.toInt()),
        CaptionColorOption("မီးခိုးပြာ", "Slate", 0xFF1E293B.toInt()),
        CaptionColorOption("ဝိုင်နီ", "Burgundy", 0xFF4C0519.toInt()),
        CaptionColorOption("စိမ်းရင့်", "Forest", 0xFF052E16.toInt()),
        CaptionColorOption("ရွှေညို", "Warm Amber", 0xFFD97706.toInt()),
        CaptionColorOption("အဖြူ", "Frost White", 0xFFF8FAFC.toInt())
    )

    val vividSwatches: List<CaptionColorOption> = listOf(
        CaptionColorOption("အဖြူ", "White", 0xFFFFFFFF.toInt()),
        CaptionColorOption("အဝါ", "Yellow", 0xFFFDE047.toInt()),
        CaptionColorOption("လိမ္မော်", "Orange", 0xFFFB923C.toInt()),
        CaptionColorOption("အစိမ်း", "Green", 0xFF4ADE80.toInt()),
        CaptionColorOption("အပြာ", "Sky Blue", 0xFF60A5FA.toInt()),
        CaptionColorOption("ပန်းရောင်", "Pink", 0xFFF472B6.toInt()),
        CaptionColorOption("အနက်", "Black", 0xFF000000.toInt())
    )

    val customColorChoices: List<Int> = listOf(
        0xFFFFFFFF.toInt(), 0xFFFFD54F.toInt(), 0xFFFB923C.toInt(), 0xFFEA580C.toInt(),
        0xFFEF4444.toInt(), 0xFFF472B6.toInt(), 0xFFA855F7.toInt(), 0xFF6366F1.toInt(),
        0xFF3B82F6.toInt(), 0xFF06B6D4.toInt(), 0xFF10B981.toInt(), 0xFF84CC16.toInt(),
        0xFF1E293B.toInt(), 0xFF000000.toInt()
    )
}

enum class EditorStylingTab(val labelMm: String, val labelEn: String) {
    CAPTIONS("စာတန်း", "Captions"),
    TITLE("ခေါင်းစဉ်", "Title"),
    LOGO("လိုဂို", "Logo"),
    VIDEO("ဗီဒီယို", "Video"),
    FRAME("ဘောင်", "Frame"),
    COLOR("အရောင်", "Color")
}

enum class EditorLogoCorner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

enum class EditorLogoSize(
    val labelMm: String,
    val labelEn: String,
    val widthFraction: Float
) {
    SMALL("သေး", "Small", 0.14f),
    MEDIUM("လတ်", "Medium", 0.20f),
    LARGE("ကြီး", "Large", 0.27f)
}

enum class EditorFrameThickness(
    val labelMm: String,
    val labelEn: String,
    val strokeFraction: Float
) {
    THIN("သေး", "Thin", 0.008f),
    MEDIUM("ပုံမှန်", "Medium", 0.018f),
    THICK("ကြီး", "Large", 0.032f)
}

enum class ColorFilterPreset(val labelMm: String, val labelEn: String) {
    ORIGINAL("မူရင်း", "Original"),
    VIVID("တောက်ပ", "Vivid"),
    WARM("နွေးထွေး", "Warm"),
    COOL("အေးမြ", "Cool"),
    CINEMATIC("ရုပ်ရှင်", "Cinematic")
}

data class EditorTitleSettings(
    val enabled: Boolean = false,
    val text: String = "",
    val font: EditorCaptionFont = EditorCaptionFont.NOTO_SANS,
    val size: EditorCaptionSize = EditorCaptionSize.STANDARD,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val hasBackground: Boolean = true,
    val boxColorArgb: Int = 0xFF0C0E12.toInt(),
    val boxOpacity: Float = 0.72f,
    val normalizedX: Float = 0.50f,
    val normalizedY: Float = 0.11f
)

data class EditorLogoSettings(
    val enabled: Boolean = false,
    val presetId: String = "hma_ai",
    val customUriString: String? = null,
    val size: EditorLogoSize = EditorLogoSize.SMALL,
    val opacity: Float = 0.90f,
    val corner: EditorLogoCorner = EditorLogoCorner.TOP_RIGHT,
    val normalizedX: Float = 0.85f,
    val normalizedY: Float = 0.12f,
    val watermarkEnabled: Boolean = false
)

data class EditorVideoTransformSettings(
    val scale: Float = 1.0f,
    val isMirrored: Boolean = false,
    val blurredBackgroundEnabled: Boolean = true,
    val removeUnusedGaps: Boolean = false,
    val blurBoxEnabled: Boolean = false,
    val blurBoxX: Float = 0.06f,
    val blurBoxY: Float = 0.72f,
    val blurBoxWidth: Float = 0.88f,
    val blurBoxHeight: Float = 0.12f
)

data class EditorFrameSettings(
    val enabled: Boolean = false,
    val thickness: EditorFrameThickness = EditorFrameThickness.THICK,
    val colorArgb: Int = 0xFFFFFFFF.toInt()
)

data class EditorColorFilterSettings(
    val preset: ColorFilterPreset = ColorFilterPreset.ORIGINAL,
    val intensity: Float = 1.0f
)

data class EditorExportSettings(
    val resolutionHeight: Int = 720,
    val burnCaptions: Boolean = true,
    val includeOriginalAudio: Boolean = false,
    val originalAudioVolume: Float = 0.15f,
    val captionStyle: EditorCaptionStyle = EditorCaptionStyle.DARK_PILL,
    val captionPosition: EditorCaptionPosition = EditorCaptionPosition.BOTTOM,
    val captionSize: EditorCaptionSize = EditorCaptionSize.STANDARD,
    val captionFont: EditorCaptionFont = EditorCaptionFont.NOTO_SANS,
    val textColorArgb: Int = 0xFFFFFFFF.toInt(),
    val outlineWidthDp: Float = 1.8f,
    val outlineColorArgb: Int = 0xFF000000.toInt(),
    val boxShape: EditorCaptionBoxShape = EditorCaptionBoxShape.PILL,
    val boxColorArgb: Int = 0xFF0C0E12.toInt(),
    val boxOpacity: Float = 0.78f,
    val titleSettings: EditorTitleSettings = EditorTitleSettings(),
    val logoSettings: EditorLogoSettings = EditorLogoSettings(),
    val videoTransform: EditorVideoTransformSettings = EditorVideoTransformSettings(),
    val frameSettings: EditorFrameSettings = EditorFrameSettings(),
    val colorFilter: EditorColorFilterSettings = EditorColorFilterSettings()
) {
    fun withPreset(style: EditorCaptionStyle): EditorExportSettings = when (style) {
        EditorCaptionStyle.DARK_PILL -> copy(
            captionStyle = style,
            textColorArgb = 0xFFFFFFFF.toInt(),
            outlineWidthDp = 1.8f,
            outlineColorArgb = 0xFF000000.toInt(),
            boxShape = EditorCaptionBoxShape.PILL,
            boxColorArgb = 0xFF0C0E12.toInt(),
            boxOpacity = 0.78f
        )
        EditorCaptionStyle.YELLOW_CINEMA -> copy(
            captionStyle = style,
            textColorArgb = 0xFFFFD54F.toInt(),
            outlineWidthDp = 3.0f,
            outlineColorArgb = 0xFF000000.toInt(),
            boxShape = EditorCaptionBoxShape.ROUNDED_CARD,
            boxColorArgb = 0xFF0A0C10.toInt(),
            boxOpacity = 0.68f
        )
        EditorCaptionStyle.CLEAN_OUTLINE -> copy(
            captionStyle = style,
            textColorArgb = 0xFFFFFFFF.toInt(),
            outlineWidthDp = 5.5f,
            outlineColorArgb = 0xFF000000.toInt(),
            boxShape = EditorCaptionBoxShape.NONE,
            boxColorArgb = 0xFF0C0E12.toInt(),
            boxOpacity = 0.0f
        )
        EditorCaptionStyle.BROADCAST_BAR -> copy(
            captionStyle = style,
            textColorArgb = 0xFFFFFFFF.toInt(),
            outlineWidthDp = 2.0f,
            outlineColorArgb = 0xFF000000.toInt(),
            boxShape = EditorCaptionBoxShape.FULL_BAR,
            boxColorArgb = 0xFF1E293B.toInt(),
            boxOpacity = 0.86f
        )
    }
}

enum class ExportLanguageFilter(
    val flagEmoji: String,
    val labelMm: String,
    val labelEn: String
) {
    ALL("", "အားလုံး", "All"),
    BURMESE("🇲🇲", "မြန်မာ", "Burmese"),
    ENGLISH("🇬🇧", "အင်္ဂလိပ်", "English"),
    THAI("🇹🇭", "ထိုင်း", "Thai"),
    JAPANESE("🇯🇵", "ဂျပန်", "Japanese")
}

data class FairUsePackage(
    val transformedTitle: String,
    val hashtags: List<String>,
    val descriptionHook: String,
    val disclaimerText: String
)

data class ExportedVideo(
    val id: Long = 0L,
    val title: String,
    val filePath: String,
    val thumbnailPath: String? = null,
    val languageFlag: ExportLanguageFilter = ExportLanguageFilter.BURMESE,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val savedToGallery: Boolean = false,
    val recapScript: String = "",
    val fairUse: FairUsePackage? = null,
    val createdAt: Long = System.currentTimeMillis()
)

sealed interface EditorExportState {
    data object Idle : EditorExportState
    data class Exporting(
        val progressPercent: Int,
        val elapsedSec: Int = 0,
        val detailText: String = "",
        val isPaused: Boolean = false,
        val totalClips: Int = 0
    ) : EditorExportState
    data class Completed(
        val exportedVideo: ExportedVideo,
        val elapsedSec: Int,
        val clipCount: Int
    ) : EditorExportState
    data class Error(val message: String) : EditorExportState
}

enum class RecapOutputLanguage(
    val labelEn: String,
    val labelMm: String,
    val promptInstruction: String
) {
    BURMESE(
        labelEn = "Burmese",
        labelMm = "မြန်မာ",
        promptInstruction = "Write the title, opening hook, all scene narrations, subtitles, and closing CTA in vivid, natural spoken Burmese (Myanmar Unicode) suitable for a Burmese movie recap YouTube/TikTok narrator."
    ),
    BILINGUAL(
        labelEn = "Bilingual",
        labelMm = "မြန်မာ + EN",
        promptInstruction = "Write the opening hook, scene narrations, and subtitles in natural Burmese (Myanmar Unicode) paired with concise English lines underneath each beat."
    ),
    ENGLISH(
        labelEn = "English",
        labelMm = "အင်္ဂလိပ်",
        promptInstruction = "Write the title, opening hook, scene narrations, subtitles, and closing CTA in crisp, engaging English suitable for a movie recap voiceover."
    )
}

enum class RecapTone(
    val labelEn: String,
    val labelMm: String,
    val promptInstruction: String
) {
    STORY_NARRATION(
        labelEn = "Story Narration",
        labelMm = "ဇာတ်ကြောင်းပြောပုံစံ",
        promptInstruction = "Write a vivid, cohesive third-person Burmese movie recap narrator script (ဇာတ်ကြောင်းပြောပုံစံ), explaining plot progression, character motives, emotional stakes, and twists naturally."
    ),
    DIALOGUE_STYLE(
        labelEn = "Dialogue Style",
        labelMm = "စကားပြောပုံစံ",
        promptInstruction = "Write in natural spoken Burmese conversational dialogue style (စကားပြောပုံစံ), preserving character-to-character exchanges, natural spoken phrasing, and who is speaking to whom."
    ),
    RAW_NARRATION(
        labelEn = "Raw Narration",
        labelMm = "အရိုင်းဇာတ်ကြောင်းပြော",
        promptInstruction = "Write a bold, punchy, unfiltered colloquial Burmese street-style recap narration (အရိုင်းဇာတ်ကြောင်းပြော) with candid everyday reactions, snappy hooks, and sharp commentary."
    ),
    RAW_DIALOGUE(
        labelEn = "Raw Dialogue",
        labelMm = "အရိုင်းစကားပြော",
        promptInstruction = "Write in raw, candid, colloquial Burmese spoken dialogue (အရိုင်းစကားပြော) with realistic everyday slang, informal pronouns, and lively banter between characters."
    )
}

enum class RecapLength(
    val labelEn: String,
    val labelMm: String,
    val promptInstruction: String,
    val targetBeats: Int,
    val chapterCount: Int = 1
) {
    SHORT(
        labelEn = "Quick (60s)",
        labelMm = "အတို (၆၀ စက္ကန့်)",
        promptInstruction = "Concise 45-60 second recap with 4 to 5 tight beats.",
        targetBeats = 5,
        chapterCount = 1
    ),
    STANDARD(
        labelEn = "Standard",
        labelMm = "ပုံမှန်",
        promptInstruction = "Well-paced 2-3 minute recap script with 6 to 8 structured beats.",
        targetBeats = 7,
        chapterCount = 1
    ),
    DETAILED(
        labelEn = "Detailed",
        labelMm = "အသေးစိတ်",
        promptInstruction = "Comprehensive scene-by-scene recap with 9 to 12 rich beats covering visual transitions and character arcs.",
        targetBeats = 10,
        chapterCount = 1
    ),
    LONG_MOVIE(
        labelEn = "Long Movie (10-30m)",
        labelMm = "ဇာတ်လမ်းရှည် (၂၀ ပိုင်း)",
        promptInstruction = "Deep chapter-by-chapter movie recap (10-30 min film) with rich storytelling, character motives, and turning points.",
        targetBeats = 20,
        chapterCount = 3
    ),
    FULL_CINEMA(
        labelEn = "Full Cinema (30m-2h+)",
        labelMm = "ရုပ်ရှင်အပြည့် (၃၆ ပိုင်း)",
        promptInstruction = "Full-length feature film recap (30 min to 2+ hours) analyzing every major act, plot twist, emotional climax, and ending.",
        targetBeats = 36,
        chapterCount = 5
    )
}

enum class VideoIngestionMode {
    DIRECT_VIDEO,
    KEYFRAME_SEQUENCE
}

data class VideoSelection(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val thumbnail: Bitmap?,
    val filmstripFrames: List<Bitmap>,
    val ingestionMode: VideoIngestionMode
)

data class RecapRequestConfig(
    val aiEngine: AiEngineMode = AiEngineMode.HMA_AI,
    val outputLanguage: RecapOutputLanguage = RecapOutputLanguage.BURMESE,
    val tone: RecapTone = RecapTone.STORY_NARRATION,
    val length: RecapLength = RecapLength.STANDARD,
    val customFocus: String = ""
)

data class DetectedSpeakerRoster(
    val voiceCount: Int = 0,
    val characterSummary: String = "",
    val isAnalyzing: Boolean = false
)

data class RecapBeat(
    val timecode: String,
    val visualCue: String,
    val narration: String,
    val sourceTimecode: String = ""
)

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

enum class ExternalSubtitleFormat(val badge: String) {
    SRT("SRT"),
    VUB("VUB"),
    VTT("VTT")
}

data class ExternalSubtitleTrack(
    val fileName: String,
    val format: ExternalSubtitleFormat,
    val cues: List<SubtitleCue>,
    val offsetMs: Long = 0L
) {
    val cueCount: Int
        get() = cues.size

    val lastCueEndMs: Long
        get() = ((cues.maxOfOrNull { it.endMs } ?: 0L) + offsetMs).coerceAtLeast(0L)

    fun adjustedCues(): List<SubtitleCue> {
        if (offsetMs == 0L) return cues
        return cues.mapNotNull { cue ->
            if (cue.text.isBlank()) return@mapNotNull null
            val shiftedStart = cue.startMs + offsetMs
            val shiftedEnd = cue.endMs + offsetMs
            if (shiftedEnd <= 0L) return@mapNotNull null
            val start = shiftedStart.coerceAtLeast(0L)
            val end = shiftedEnd.coerceAtLeast(start + 300L)
            cue.copy(startMs = start, endMs = end)
        }
    }

    fun cuesForWindow(startMs: Long, endMs: Long): List<SubtitleCue> {
        return adjustedCues().filter { cue ->
            cue.endMs >= startMs && cue.startMs <= endMs && cue.text.isNotBlank()
        }
    }

    fun previewSampleCues(limit: Int = 2): List<SubtitleCue> {
        val adj = adjustedCues()
        if (adj.size <= limit || limit <= 1) return adj.take(limit)
        return listOf(adj.first(), adj[adj.size / 2])
    }
}

data class GeneratedRecap(
    val id: Long = 0L,
    val title: String,
    val videoName: String,
    val videoUri: String?,
    val outputLanguage: RecapOutputLanguage,
    val tone: RecapTone,
    val length: RecapLength,
    val estimatedDuration: String,
    val genreTags: List<String>,
    val openingHook: String,
    val beats: List<RecapBeat>,
    val subtitles: List<SubtitleCue> = emptyList(),
    val closingCta: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toSrtString(): String = buildString {
        subtitles.forEachIndexed { index, cue ->
            appendLine(index + 1)
            appendLine("${formatSrtTime(cue.startMs)} --> ${formatSrtTime(cue.endMs)}")
            appendLine(cue.text.trim())
            appendLine()
        }
    }.trim()

    fun toPlainScript(): String = buildString {
        appendLine(title)
        appendLine()
        appendLine("[HOOK] $openingHook")
        appendLine()
        beats.forEach { beat ->
            appendLine("[${beat.timecode}] (${beat.visualCue})")
            appendLine(beat.narration)
            appendLine()
        }
        appendLine("[OUTRO] $closingCta")
    }.trim()

    companion object {
        fun formatSrtTime(ms: Long): String {
            val safe = ms.coerceAtLeast(0L)
            val hours = safe / 3_600_000L
            val minutes = (safe % 3_600_000L) / 60_000L
            val seconds = (safe % 60_000L) / 1_000L
            val millis = safe % 1_000L
            return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
        }

        fun formatShortTime(ms: Long): String {
            val totalSec = (ms / 1_000L).coerceAtLeast(0L)
            val mins = totalSec / 60L
            val secs = totalSec % 60L
            return String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
