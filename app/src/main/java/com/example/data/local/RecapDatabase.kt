package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.ExportLanguageFilter
import com.example.data.model.ExportedVideo
import com.example.data.model.FairUsePackage
import com.example.data.model.GeneratedAudioClip
import com.example.data.model.GeneratedRecap
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.data.model.VoicePersona
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "saved_recaps")
data class SavedRecapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val videoName: String,
    val videoUri: String?,
    val outputLanguage: String,
    val tone: String,
    val length: String,
    val estimatedDuration: String,
    val genreTagsJson: String,
    val openingHook: String,
    val beatsJson: String,
    val subtitlesJson: String = "[]",
    val closingCta: String,
    val createdAt: Long
)

@Entity(tableName = "generated_audio_clips")
data class GeneratedAudioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val voicePersona: String,
    val speed: Float,
    val filePath: String,
    val durationMs: Long,
    val createdAt: Long
)

@Entity(tableName = "exported_videos")
data class ExportedVideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val filePath: String,
    val thumbnailPath: String?,
    val languageFlag: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val savedToGallery: Boolean,
    val recapScript: String,
    val fairUseJson: String?,
    val createdAt: Long
)

@Dao
interface RecapDao {
    @Query("SELECT * FROM saved_recaps ORDER BY createdAt DESC")
    fun getAllRecaps(): Flow<List<SavedRecapEntity>>

    @Query("SELECT * FROM saved_recaps WHERE id = :id LIMIT 1")
    suspend fun getRecapById(id: Long): SavedRecapEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecap(entity: SavedRecapEntity): Long

    @Query("DELETE FROM saved_recaps WHERE id = :id")
    suspend fun deleteRecapById(id: Long)
}

@Dao
interface AudioClipDao {
    @Query("SELECT * FROM generated_audio_clips ORDER BY createdAt DESC")
    fun getAllClips(): Flow<List<GeneratedAudioEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClip(entity: GeneratedAudioEntity): Long

    @Query("DELETE FROM generated_audio_clips WHERE id = :id")
    suspend fun deleteClipById(id: Long)
}

@Dao
interface ExportedVideoDao {
    @Query("SELECT * FROM exported_videos ORDER BY createdAt DESC")
    fun getAllExportedVideos(): Flow<List<ExportedVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExportedVideo(entity: ExportedVideoEntity): Long

    @Query("UPDATE exported_videos SET savedToGallery = 1 WHERE id = :id")
    suspend fun markSavedToGallery(id: Long)

    @Query("UPDATE exported_videos SET fairUseJson = :fairUseJson WHERE id = :id")
    suspend fun updateFairUseJson(id: Long, fairUseJson: String)

    @Query("DELETE FROM exported_videos WHERE id = :id")
    suspend fun deleteExportedVideoById(id: Long)
}

@Database(
    entities = [SavedRecapEntity::class, GeneratedAudioEntity::class, ExportedVideoEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recapDao(): RecapDao
    abstract fun audioClipDao(): AudioClipDao
    abstract fun exportedVideoDao(): ExportedVideoDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "hma_ai_studio.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

fun GeneratedAudioClip.toEntity() = GeneratedAudioEntity(
    id = id,
    text = text,
    voicePersona = voicePersona.name,
    speed = speed,
    filePath = filePath,
    durationMs = durationMs,
    createdAt = createdAt
)

fun GeneratedAudioEntity.toDomain() = GeneratedAudioClip(
    id = id,
    text = text,
    voicePersona = VoicePersona.fromStorageName(voicePersona),
    speed = speed,
    filePath = filePath,
    durationMs = durationMs,
    createdAt = createdAt
)

fun GeneratedRecap.toEntity(): SavedRecapEntity {
    val tagsArray = JSONArray(genreTags)
    val beatsArray = JSONArray()
    beats.forEach { beat ->
        beatsArray.put(
            JSONObject().apply {
                put("timecode", beat.timecode)
                put("visualCue", beat.visualCue)
                put("narration", beat.narration)
                if (beat.sourceTimecode.isNotBlank()) {
                    put("sourceTimecode", beat.sourceTimecode)
                }
            }
        )
    }
    val subtitlesArray = JSONArray()
    subtitles.forEach { cue ->
        subtitlesArray.put(
            JSONObject().apply {
                put("startMs", cue.startMs)
                put("endMs", cue.endMs)
                put("text", cue.text)
            }
        )
    }
    return SavedRecapEntity(
        id = id,
        title = title,
        videoName = videoName,
        videoUri = videoUri,
        outputLanguage = outputLanguage.name,
        tone = tone.name,
        length = length.name,
        estimatedDuration = estimatedDuration,
        genreTagsJson = tagsArray.toString(),
        openingHook = openingHook,
        beatsJson = beatsArray.toString(),
        subtitlesJson = subtitlesArray.toString(),
        closingCta = closingCta,
        createdAt = createdAt
    )
}

fun SavedRecapEntity.toDomain(): GeneratedRecap {
    val tagsArray = runCatching { JSONArray(genreTagsJson) }.getOrNull() ?: JSONArray()
    val tags = (0 until tagsArray.length()).mapNotNull { idx ->
        tagsArray.optString(idx).takeIf { it.isNotBlank() }
    }
    val beatsArray = runCatching { JSONArray(beatsJson) }.getOrNull() ?: JSONArray()
    val beats = (0 until beatsArray.length()).mapNotNull { idx ->
        val obj = beatsArray.optJSONObject(idx) ?: return@mapNotNull null
        RecapBeat(
            timecode = obj.optString("timecode"),
            visualCue = obj.optString("visualCue"),
            narration = obj.optString("narration"),
            sourceTimecode = obj.optString("sourceTimecode", "")
        )
    }
    val subsArray = runCatching { JSONArray(subtitlesJson) }.getOrNull() ?: JSONArray()
    val subtitles = (0 until subsArray.length()).mapNotNull { idx ->
        val obj = subsArray.optJSONObject(idx) ?: return@mapNotNull null
        SubtitleCue(
            startMs = obj.optLong("startMs", 0L),
            endMs = obj.optLong("endMs", 0L),
            text = obj.optString("text")
        )
    }
    return GeneratedRecap(
        id = id,
        title = title,
        videoName = videoName,
        videoUri = videoUri,
        outputLanguage = runCatching { RecapOutputLanguage.valueOf(outputLanguage) }
            .getOrDefault(RecapOutputLanguage.BURMESE),
        tone = when (tone) {
            "DIALOGUE_STYLE", "FAST_HOOK" -> RecapTone.DIALOGUE_STYLE
            "RAW_NARRATION", "COMEDY" -> RecapTone.RAW_NARRATION
            "RAW_DIALOGUE" -> RecapTone.RAW_DIALOGUE
            else -> runCatching { RecapTone.valueOf(tone) }.getOrDefault(RecapTone.STORY_NARRATION)
        },
        length = runCatching { RecapLength.valueOf(length) }
            .getOrDefault(RecapLength.STANDARD),
        estimatedDuration = estimatedDuration,
        genreTags = tags,
        openingHook = openingHook,
        beats = beats,
        subtitles = subtitles,
        closingCta = closingCta,
        createdAt = createdAt
    )
}

fun FairUsePackage.toJsonString(): String = JSONObject().apply {
    put("transformedTitle", transformedTitle)
    put("hashtags", JSONArray(hashtags))
    put("descriptionHook", descriptionHook)
    put("disclaimerText", disclaimerText)
}.toString()

fun fairUseFromJson(raw: String?): FairUsePackage? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        val obj = JSONObject(raw)
        val tagsArr = obj.optJSONArray("hashtags") ?: JSONArray()
        val tags = (0 until tagsArr.length()).mapNotNull { i ->
            tagsArr.optString(i).takeIf { it.isNotBlank() }
        }
        FairUsePackage(
            transformedTitle = obj.optString("transformedTitle"),
            hashtags = tags,
            descriptionHook = obj.optString("descriptionHook"),
            disclaimerText = obj.optString("disclaimerText")
        )
    }.getOrNull()
}

fun ExportedVideo.toEntity() = ExportedVideoEntity(
    id = id,
    title = title,
    filePath = filePath,
    thumbnailPath = thumbnailPath,
    languageFlag = languageFlag.name,
    durationMs = durationMs,
    fileSizeBytes = fileSizeBytes,
    savedToGallery = savedToGallery,
    recapScript = recapScript,
    fairUseJson = fairUse?.toJsonString(),
    createdAt = createdAt
)

fun ExportedVideoEntity.toDomain() = ExportedVideo(
    id = id,
    title = title,
    filePath = filePath,
    thumbnailPath = thumbnailPath,
    languageFlag = runCatching { ExportLanguageFilter.valueOf(languageFlag) }
        .getOrDefault(ExportLanguageFilter.BURMESE),
    durationMs = durationMs,
    fileSizeBytes = fileSizeBytes,
    savedToGallery = savedToGallery,
    recapScript = recapScript,
    fairUse = fairUseFromJson(fairUseJson),
    createdAt = createdAt
)
