package com.example.data.local

import android.content.Context
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.ColorFilterPreset
import com.example.data.model.EditorAspectMode
import com.example.data.model.EditorCaptionBoxShape
import com.example.data.model.EditorCaptionFont
import com.example.data.model.EditorCaptionPosition
import com.example.data.model.EditorCaptionSize
import com.example.data.model.EditorCaptionStyle
import com.example.data.model.EditorColorFilterSettings
import com.example.data.model.EditorExportSettings
import com.example.data.model.EditorFrameSettings
import com.example.data.model.EditorFrameThickness
import com.example.data.model.EditorLogoCorner
import com.example.data.model.EditorLogoSettings
import com.example.data.model.EditorLogoSize
import com.example.data.model.EditorTitleSettings
import com.example.data.model.EditorVideoTransformSettings
import com.example.data.model.HelpStepCategory
import com.example.data.model.VoicePersona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.io.File

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hma_ai_prefs")

data class PersistedEditorStylingPreset(
    val aspectMode: EditorAspectMode,
    val settings: EditorExportSettings
)

class UserPreferencesRepository(private val context: Context) {

    private val uiLanguageKey = stringPreferencesKey("ui_language")
    private val isDarkThemeKey = booleanPreferencesKey("is_dark_theme")
    private val completedHelpStepsKey = stringSetPreferencesKey("completed_help_steps")
    private val aiEngineKey = stringPreferencesKey("ai_engine_mode")
    private val defaultVoicePersonaKey = stringPreferencesKey("default_voice_persona")
    private val signedOutManuallyKey = booleanPreferencesKey("has_signed_out_manually")
    private val editorStylingPresetKey = stringPreferencesKey("editor_styling_preset_json")

    private fun speedKeyFor(persona: VoicePersona) =
        floatPreferencesKey("voice_speed_${persona.name.lowercase()}")

    val hasSignedOutManually: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[signedOutManuallyKey] ?: false
    }

    val uiLanguage: Flow<AppUiLanguage> = context.dataStore.data.map { prefs ->
        val raw = prefs[uiLanguageKey] ?: AppUiLanguage.BURMESE.code
        AppUiLanguage.entries.firstOrNull { it.code == raw } ?: AppUiLanguage.BURMESE
    }

    val isDarkTheme: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[isDarkThemeKey] ?: false
    }

    val completedHelpSteps: Flow<Set<HelpStepCategory>> = context.dataStore.data.map { prefs ->
        val rawSet = prefs[completedHelpStepsKey] ?: emptySet()
        rawSet.mapNotNull { name ->
            HelpStepCategory.entries.firstOrNull { it.name == name }
        }.toSet()
    }

    val aiEngineMode: Flow<AiEngineMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[aiEngineKey] ?: AiEngineMode.HMA_AI.id
        AiEngineMode.entries.firstOrNull { it.id == raw } ?: AiEngineMode.HMA_AI
    }

    val defaultVoicePersona: Flow<VoicePersona> = context.dataStore.data.map { prefs ->
        val raw = prefs[defaultVoicePersonaKey] ?: VoicePersona.THIHA_FREE.name
        VoicePersona.fromStorageName(raw)
    }

    val voiceSpeedMap: Flow<Map<VoicePersona, Float>> = context.dataStore.data.map { prefs ->
        VoicePersona.entries.associateWith { persona ->
            (prefs[speedKeyFor(persona)] ?: 1.15f).coerceIn(0.5f, 2.0f)
        }
    }

    val editorStylingPreset: Flow<PersistedEditorStylingPreset?> = context.dataStore.data.map { prefs ->
        decodeEditorStylingPreset(prefs[editorStylingPresetKey])
    }

    suspend fun saveEditorStylingPreset(
        aspectMode: EditorAspectMode,
        settings: EditorExportSettings
    ) {
        val encoded = encodeEditorStylingPreset(aspectMode, settings)
        context.dataStore.edit { prefs ->
            prefs[editorStylingPresetKey] = encoded
        }
    }

    suspend fun setHasSignedOutManually(signedOut: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[signedOutManuallyKey] = signedOut
        }
    }

    suspend fun setUiLanguage(language: AppUiLanguage) {
        context.dataStore.edit { prefs ->
            prefs[uiLanguageKey] = language.code
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[isDarkThemeKey] = isDark
        }
    }

    suspend fun setAiEngineMode(mode: AiEngineMode) {
        context.dataStore.edit { prefs ->
            prefs[aiEngineKey] = mode.id
        }
    }

    suspend fun setDefaultVoicePersona(persona: VoicePersona) {
        context.dataStore.edit { prefs ->
            prefs[defaultVoicePersonaKey] = persona.name
        }
    }

    suspend fun setVoiceSpeed(persona: VoicePersona, speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        context.dataStore.edit { prefs ->
            prefs[speedKeyFor(persona)] = clamped
        }
    }

    suspend fun toggleHelpStep(step: HelpStepCategory) {
        context.dataStore.edit { prefs ->
            val current = prefs[completedHelpStepsKey] ?: emptySet()
            prefs[completedHelpStepsKey] = if (step.name in current) {
                current - step.name
            } else {
                current + step.name
            }
        }
    }

    suspend fun markHelpStepCompleted(step: HelpStepCategory) {
        context.dataStore.edit { prefs ->
            val current = prefs[completedHelpStepsKey] ?: emptySet()
            if (step.name !in current) {
                prefs[completedHelpStepsKey] = current + step.name
            }
        }
    }

    suspend fun applyCloudPreferences(
        uiLanguage: AppUiLanguage,
        darkTheme: Boolean,
        aiEngine: AiEngineMode,
        defaultPersona: VoicePersona,
        voiceSpeeds: Map<VoicePersona, Float>,
        completedSteps: Set<HelpStepCategory>
    ) {
        context.dataStore.edit { prefs ->
            prefs[uiLanguageKey] = uiLanguage.code
            prefs[isDarkThemeKey] = darkTheme
            prefs[aiEngineKey] = aiEngine.id
            prefs[defaultVoicePersonaKey] = defaultPersona.name
            voiceSpeeds.forEach { (persona, speed) ->
                prefs[speedKeyFor(persona)] = speed.coerceIn(0.5f, 2.0f)
            }
            val mergedSteps = (prefs[completedHelpStepsKey] ?: emptySet()) + completedSteps.map { it.name }
            prefs[completedHelpStepsKey] = mergedSteps
        }
    }

    private fun encodeEditorStylingPreset(
        aspectMode: EditorAspectMode,
        settings: EditorExportSettings
    ): String {
        val titleJson = JSONObject().apply {
            put("enabled", settings.titleSettings.enabled)
            put("font", settings.titleSettings.font.name)
            put("size", settings.titleSettings.size.name)
            put("colorArgb", settings.titleSettings.colorArgb)
            put("hasBackground", settings.titleSettings.hasBackground)
            put("boxColorArgb", settings.titleSettings.boxColorArgb)
            put("boxOpacity", settings.titleSettings.boxOpacity.toDouble())
            put("normalizedX", settings.titleSettings.normalizedX.toDouble())
            put("normalizedY", settings.titleSettings.normalizedY.toDouble())
        }
        val logoJson = JSONObject().apply {
            put("enabled", settings.logoSettings.enabled)
            put("presetId", settings.logoSettings.presetId)
            put("customUriString", settings.logoSettings.customUriString ?: "")
            put("size", settings.logoSettings.size.name)
            put("opacity", settings.logoSettings.opacity.toDouble())
            put("corner", settings.logoSettings.corner.name)
            put("normalizedX", settings.logoSettings.normalizedX.toDouble())
            put("normalizedY", settings.logoSettings.normalizedY.toDouble())
            put("watermarkEnabled", settings.logoSettings.watermarkEnabled)
        }
        val transformJson = JSONObject().apply {
            put("scale", settings.videoTransform.scale.toDouble())
            put("isMirrored", settings.videoTransform.isMirrored)
            put("blurredBackgroundEnabled", settings.videoTransform.blurredBackgroundEnabled)
            put("blurBoxEnabled", settings.videoTransform.blurBoxEnabled)
            put("blurBoxX", settings.videoTransform.blurBoxX.toDouble())
            put("blurBoxY", settings.videoTransform.blurBoxY.toDouble())
            put("blurBoxWidth", settings.videoTransform.blurBoxWidth.toDouble())
            put("blurBoxHeight", settings.videoTransform.blurBoxHeight.toDouble())
        }
        val frameJson = JSONObject().apply {
            put("enabled", settings.frameSettings.enabled)
            put("thickness", settings.frameSettings.thickness.name)
            put("colorArgb", settings.frameSettings.colorArgb)
        }
        val colorJson = JSONObject().apply {
            put("preset", settings.colorFilter.preset.name)
            put("intensity", settings.colorFilter.intensity.toDouble())
        }
        return JSONObject().apply {
            put("aspectMode", aspectMode.name)
            put("resolutionHeight", settings.resolutionHeight)
            put("burnCaptions", settings.burnCaptions)
            put("includeOriginalAudio", settings.includeOriginalAudio)
            put("originalAudioVolume", settings.originalAudioVolume.toDouble())
            put("captionStyle", settings.captionStyle.name)
            put("captionPosition", settings.captionPosition.name)
            put("captionSize", settings.captionSize.name)
            put("captionFont", settings.captionFont.name)
            put("textColorArgb", settings.textColorArgb)
            put("outlineWidthDp", settings.outlineWidthDp.toDouble())
            put("outlineColorArgb", settings.outlineColorArgb)
            put("boxShape", settings.boxShape.name)
            put("boxColorArgb", settings.boxColorArgb)
            put("boxOpacity", settings.boxOpacity.toDouble())
            put("titleSettings", titleJson)
            put("logoSettings", logoJson)
            put("videoTransform", transformJson)
            put("frameSettings", frameJson)
            put("colorFilter", colorJson)
        }.toString()
    }

    private fun decodeEditorStylingPreset(raw: String?): PersistedEditorStylingPreset? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val defaults = EditorExportSettings()
            val aspectMode = enumOrDefault(obj.optString("aspectMode"), EditorAspectMode.ORIGINAL)

            val titleObj = obj.optJSONObject("titleSettings")
            val titleDefaults = defaults.titleSettings
            val titleSettings = if (titleObj != null) {
                EditorTitleSettings(
                    enabled = titleObj.optBoolean("enabled", titleDefaults.enabled),
                    text = "",
                    font = enumOrDefault(titleObj.optString("font"), titleDefaults.font),
                    size = enumOrDefault(titleObj.optString("size"), titleDefaults.size),
                    colorArgb = titleObj.optInt("colorArgb", titleDefaults.colorArgb),
                    hasBackground = titleObj.optBoolean("hasBackground", titleDefaults.hasBackground),
                    boxColorArgb = titleObj.optInt("boxColorArgb", titleDefaults.boxColorArgb),
                    boxOpacity = titleObj.optDouble("boxOpacity", titleDefaults.boxOpacity.toDouble()).toFloat().coerceIn(0f, 1f),
                    normalizedX = titleObj.optDouble("normalizedX", titleDefaults.normalizedX.toDouble()).toFloat().coerceIn(0.05f, 0.95f),
                    normalizedY = titleObj.optDouble("normalizedY", titleDefaults.normalizedY.toDouble()).toFloat().coerceIn(0.05f, 0.95f)
                )
            } else {
                titleDefaults
            }

            val logoObj = obj.optJSONObject("logoSettings")
            val logoDefaults = defaults.logoSettings
            val logoSettings = if (logoObj != null) {
                val rawCustomUri = logoObj.optString("customUriString").takeIf { it.isNotBlank() }
                val validCustomUri = rawCustomUri?.takeIf { uriStr ->
                    val parsed = runCatching { uriStr.toUri() }.getOrNull()
                    if (parsed?.scheme == "file") {
                        val path = parsed.path
                        !path.isNullOrBlank() && File(path).exists()
                    } else {
                        true
                    }
                }
                val rawPresetId = logoObj.optString("presetId", logoDefaults.presetId).ifBlank { logoDefaults.presetId }
                val safePresetId = if (rawPresetId == "custom" && validCustomUri == null) "hma_ai" else rawPresetId
                EditorLogoSettings(
                    enabled = logoObj.optBoolean("enabled", logoDefaults.enabled),
                    presetId = safePresetId,
                    customUriString = validCustomUri,
                    size = enumOrDefault(logoObj.optString("size"), logoDefaults.size),
                    opacity = logoObj.optDouble("opacity", logoDefaults.opacity.toDouble()).toFloat().coerceIn(0.1f, 1f),
                    corner = enumOrDefault(logoObj.optString("corner"), logoDefaults.corner),
                    normalizedX = logoObj.optDouble("normalizedX", logoDefaults.normalizedX.toDouble()).toFloat().coerceIn(0.05f, 0.95f),
                    normalizedY = logoObj.optDouble("normalizedY", logoDefaults.normalizedY.toDouble()).toFloat().coerceIn(0.05f, 0.95f),
                    watermarkEnabled = logoObj.optBoolean("watermarkEnabled", logoDefaults.watermarkEnabled)
                )
            } else {
                logoDefaults
            }

            val transformObj = obj.optJSONObject("videoTransform")
            val transformDefaults = defaults.videoTransform
            val videoTransform = if (transformObj != null) {
                EditorVideoTransformSettings(
                    scale = transformObj.optDouble("scale", transformDefaults.scale.toDouble()).toFloat().coerceIn(0.5f, 2.5f),
                    isMirrored = transformObj.optBoolean("isMirrored", transformDefaults.isMirrored),
                    blurredBackgroundEnabled = transformObj.optBoolean("blurredBackgroundEnabled", transformDefaults.blurredBackgroundEnabled),
                    removeUnusedGaps = false,
                    blurBoxEnabled = transformObj.optBoolean("blurBoxEnabled", transformDefaults.blurBoxEnabled),
                    blurBoxX = transformObj.optDouble("blurBoxX", transformDefaults.blurBoxX.toDouble()).toFloat().coerceIn(0f, 0.95f),
                    blurBoxY = transformObj.optDouble("blurBoxY", transformDefaults.blurBoxY.toDouble()).toFloat().coerceIn(0f, 0.95f),
                    blurBoxWidth = transformObj.optDouble("blurBoxWidth", transformDefaults.blurBoxWidth.toDouble()).toFloat().coerceIn(0.1f, 1f),
                    blurBoxHeight = transformObj.optDouble("blurBoxHeight", transformDefaults.blurBoxHeight.toDouble()).toFloat().coerceIn(0.05f, 0.8f)
                )
            } else {
                transformDefaults
            }

            val frameObj = obj.optJSONObject("frameSettings")
            val frameDefaults = defaults.frameSettings
            val frameSettings = if (frameObj != null) {
                EditorFrameSettings(
                    enabled = frameObj.optBoolean("enabled", frameDefaults.enabled),
                    thickness = enumOrDefault(frameObj.optString("thickness"), frameDefaults.thickness),
                    colorArgb = frameObj.optInt("colorArgb", frameDefaults.colorArgb)
                )
            } else {
                frameDefaults
            }

            val colorObj = obj.optJSONObject("colorFilter")
            val colorDefaults = defaults.colorFilter
            val colorFilter = if (colorObj != null) {
                EditorColorFilterSettings(
                    preset = enumOrDefault(colorObj.optString("preset"), colorDefaults.preset),
                    intensity = colorObj.optDouble("intensity", colorDefaults.intensity.toDouble()).toFloat().coerceIn(0f, 1f)
                )
            } else {
                colorDefaults
            }

            val settings = EditorExportSettings(
                resolutionHeight = obj.optInt("resolutionHeight", defaults.resolutionHeight).takeIf { it in listOf(480, 720, 1080) } ?: defaults.resolutionHeight,
                burnCaptions = obj.optBoolean("burnCaptions", defaults.burnCaptions),
                includeOriginalAudio = obj.optBoolean("includeOriginalAudio", defaults.includeOriginalAudio),
                originalAudioVolume = obj.optDouble("originalAudioVolume", defaults.originalAudioVolume.toDouble()).toFloat().coerceIn(0f, 1f),
                captionStyle = enumOrDefault(obj.optString("captionStyle"), defaults.captionStyle),
                captionPosition = enumOrDefault(obj.optString("captionPosition"), defaults.captionPosition),
                captionSize = enumOrDefault(obj.optString("captionSize"), defaults.captionSize),
                captionFont = enumOrDefault(obj.optString("captionFont"), defaults.captionFont),
                textColorArgb = obj.optInt("textColorArgb", defaults.textColorArgb),
                outlineWidthDp = obj.optDouble("outlineWidthDp", defaults.outlineWidthDp.toDouble()).toFloat().coerceIn(0f, 12f),
                outlineColorArgb = obj.optInt("outlineColorArgb", defaults.outlineColorArgb),
                boxShape = enumOrDefault(obj.optString("boxShape"), defaults.boxShape),
                boxColorArgb = obj.optInt("boxColorArgb", defaults.boxColorArgb),
                boxOpacity = obj.optDouble("boxOpacity", defaults.boxOpacity.toDouble()).toFloat().coerceIn(0f, 1f),
                titleSettings = titleSettings,
                logoSettings = logoSettings,
                videoTransform = videoTransform,
                frameSettings = frameSettings,
                colorFilter = colorFilter
            )
            PersistedEditorStylingPreset(aspectMode = aspectMode, settings = settings)
        }.getOrNull()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return enumValues<T>().firstOrNull { it.name == raw } ?: default
    }
}
