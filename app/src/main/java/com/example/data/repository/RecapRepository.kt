package com.example.data.repository

import com.example.ai.GeminiRecapService
import com.example.ai.VideoPayload
import com.example.data.local.AudioClipDao
import com.example.data.local.ExportedVideoDao
import com.example.data.local.RecapDao
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.local.toJsonString
import com.example.data.model.AiEngineMode
import com.example.data.model.ExportLanguageFilter
import com.example.data.model.ExportedVideo
import com.example.data.model.ExternalSubtitleTrack
import com.example.data.model.FairUsePackage
import com.example.data.model.GeneratedAudioClip
import com.example.data.model.GeneratedRecap
import com.example.data.model.RecapRequestConfig
import com.example.data.model.VideoSelection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class RecapRepository(
    private val recapDao: RecapDao,
    private val audioClipDao: AudioClipDao,
    private val exportedVideoDao: ExportedVideoDao,
    private val geminiService: GeminiRecapService
) {
    val savedRecaps: Flow<List<GeneratedRecap>> = recapDao.getAllRecaps().map { list ->
        list.map { it.toDomain() }
    }

    val audioClips: Flow<List<GeneratedAudioClip>> = audioClipDao.getAllClips().map { list ->
        list.map { it.toDomain() }
    }

    val exportedVideos: Flow<List<ExportedVideo>> = exportedVideoDao.getAllExportedVideos().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun generateRecap(
        video: VideoSelection,
        payload: VideoPayload,
        config: RecapRequestConfig,
        externalSubtitleTrack: ExternalSubtitleTrack? = null,
        speakerRoster: com.example.data.model.DetectedSpeakerRoster? = null,
        onStatusProgress: (String, Int, Int, Int) -> Unit
    ): GeneratedRecap {
        val generated = geminiService.generateRecap(
            video = video,
            payload = payload,
            config = config,
            externalSubtitleTrack = externalSubtitleTrack,
            speakerRoster = speakerRoster,
            onStatusProgress = onStatusProgress
        )
        val savedId = recapDao.insertRecap(generated.toEntity())
        return generated.copy(id = savedId)
    }

    suspend fun refineRecap(
        current: GeneratedRecap,
        instruction: String,
        aiEngine: AiEngineMode = AiEngineMode.HMA_AI,
        onStatusProgress: (String) -> Unit
    ): GeneratedRecap {
        val refined = geminiService.refineRecap(current, instruction, aiEngine, onStatusProgress)
        val savedId = recapDao.insertRecap(refined.toEntity())
        return refined.copy(id = savedId)
    }

    suspend fun saveManualRecap(recap: GeneratedRecap): GeneratedRecap {
        val savedId = recapDao.insertRecap(recap.toEntity())
        return recap.copy(id = savedId)
    }

    suspend fun deleteRecap(id: Long) {
        recapDao.deleteRecapById(id)
    }

    suspend fun saveAudioClip(clip: GeneratedAudioClip): GeneratedAudioClip {
        val id = audioClipDao.insertClip(clip.toEntity())
        return clip.copy(id = id)
    }

    suspend fun deleteAudioClip(clip: GeneratedAudioClip) {
        audioClipDao.deleteClipById(clip.id)
        runCatching { File(clip.filePath).delete() }
    }

    suspend fun saveExportedVideo(video: ExportedVideo): ExportedVideo {
        val id = exportedVideoDao.insertExportedVideo(video.toEntity())
        return video.copy(id = id)
    }

    suspend fun markExportedVideoSavedToGallery(id: Long) {
        exportedVideoDao.markSavedToGallery(id)
    }

    suspend fun generateAndSaveFairUse(
        video: ExportedVideo,
        aiEngine: AiEngineMode = AiEngineMode.HMA_AI
    ): FairUsePackage {
        val generated = geminiService.generateFairUsePackage(
            title = video.title,
            recapScript = video.recapScript,
            languageFlag = video.languageFlag,
            aiEngine = aiEngine
        )
        exportedVideoDao.updateFairUseJson(video.id, generated.toJsonString())
        return generated
    }

    suspend fun analyzeSpeakerRoster(
        video: com.example.data.model.VideoSelection,
        quickFrames: List<Pair<String, android.graphics.Bitmap>>,
        externalSubtitleTrack: com.example.data.model.ExternalSubtitleTrack?,
        uiLanguage: com.example.data.model.AppUiLanguage,
        aiEngine: AiEngineMode = AiEngineMode.HMA_AI
    ): com.example.data.model.DetectedSpeakerRoster = geminiService.analyzeSpeakerRoster(
        video = video,
        quickFrames = quickFrames,
        externalSubtitleTrack = externalSubtitleTrack,
        uiLanguage = uiLanguage,
        aiEngine = aiEngine
    )

    fun buildManualCopyPrompt(
        video: com.example.data.model.VideoSelection,
        config: com.example.data.model.RecapRequestConfig,
        externalSubtitleTrack: com.example.data.model.ExternalSubtitleTrack?,
        speakerRoster: com.example.data.model.DetectedSpeakerRoster?
    ): String = geminiService.buildManualCopyPrompt(
        video = video,
        config = config,
        externalSubtitleTrack = externalSubtitleTrack,
        speakerRoster = speakerRoster
    )

    fun parseManualAiResponse(
        rawText: String,
        video: com.example.data.model.VideoSelection,
        config: com.example.data.model.RecapRequestConfig
    ): GeneratedRecap = geminiService.parseManualAiResponse(
        rawText = rawText,
        video = video,
        config = config
    )

    suspend fun deleteExportedVideo(video: ExportedVideo) {
        exportedVideoDao.deleteExportedVideoById(video.id)
        runCatching { File(video.filePath).delete() }
        video.thumbnailPath?.let { thumb -> runCatching { File(thumb).delete() } }
    }
}
