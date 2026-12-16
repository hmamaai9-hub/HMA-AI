package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.model.AiEngineMode
import com.example.data.model.AppUiLanguage
import com.example.data.model.GeneratedRecap
import com.example.data.model.HelpStepCategory
import com.example.data.model.RecapBeat
import com.example.data.model.RecapLength
import com.example.data.model.RecapOutputLanguage
import com.example.data.model.RecapTone
import com.example.data.model.SubtitleCue
import com.example.data.model.VoicePersona
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "CloudSyncRepository"

enum class OperationType(val label: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    GET("get"),
    LIST("list"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String
) {
    val auth = Firebase.auth
    val user = auth.currentUser
    val payload = JSONObject().apply {
        put("error", exception.localizedMessage ?: exception.toString())
        put("operationType", operationType.label)
        put("path", path)
        put("authInfo", JSONObject().apply {
            put("userId", user?.uid ?: JSONObject.NULL)
            put("email", user?.email ?: JSONObject.NULL)
            put("emailVerified", user?.isEmailVerified ?: false)
            put("isAnonymous", user?.isAnonymous ?: false)
            val providers = JSONArray()
            user?.providerData?.forEach { info ->
                providers.put(JSONObject().apply {
                    put("providerId", info.providerId)
                    put("displayName", info.displayName ?: JSONObject.NULL)
                    put("email", info.email ?: JSONObject.NULL)
                    put("photoUrl", info.photoUrl?.toString() ?: JSONObject.NULL)
                })
            }
            put("providerInfo", providers)
        })
    }
    Log.e("FirestoreError", payload.toString(), exception)
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val uiLanguage: String = AppUiLanguage.BURMESE.name,
    val darkThemeEnabled: Boolean = false,
    val selectedAiEngine: String = AiEngineMode.HMA_AI.name,
    val defaultVoicePersona: String = VoicePersona.THIHA_FREE.name,
    val voiceSpeedMap: Map<String, Double> = emptyMap(),
    val completedHelpSteps: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBeatDoc(
    val timecode: String = "",
    val visualCue: String = "",
    val narration: String = "",
    val sourceTimecode: String = ""
)

@Keep
@IgnoreExtraProperties
data class CloudSubtitleDoc(
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val text: String = ""
)

@Keep
@IgnoreExtraProperties
data class SavedRecapDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clientKey: String = "",
    val title: String = "",
    val videoName: String = "",
    val videoUri: String? = null,
    val outputLanguage: String = RecapOutputLanguage.BURMESE.name,
    val tone: String = RecapTone.STORY_NARRATION.name,
    val length: String = RecapLength.STANDARD.name,
    val estimatedDuration: String = "",
    val genreTags: List<String> = emptyList(),
    val openingHook: String = "",
    val beats: List<CloudBeatDoc> = emptyList(),
    val subtitles: List<CloudSubtitleDoc> = emptyList(),
    val closingCta: String = "",
    val recapCreatedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CloudPreferencesSnapshot(
    val uiLanguage: AppUiLanguage,
    val darkThemeEnabled: Boolean,
    val selectedAiEngine: AiEngineMode,
    val defaultVoicePersona: VoicePersona,
    val voiceSpeedMap: Map<VoicePersona, Float>,
    val completedHelpSteps: Set<HelpStepCategory>
)

class CloudSyncRepository(context: Context) {

    private val db: FirebaseFirestore =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

    private fun userDocRef(uid: String) = db.collection("users").document(uid)

    private fun recapsCollection(uid: String) = userDocRef(uid).collection("recaps")

    fun computeRecapClientKey(recap: GeneratedRecap): String {
        val anchor = recap.videoName.ifBlank { recap.title }.ifBlank { "hma_recap" }
        val hashHex = anchor.hashCode().toUInt().toString(16)
        val safeTs = recap.createdAt.coerceAtLeast(1L)
        return "recap_${safeTs}_${hashHex}".take(128)
    }

    suspend fun syncUserProfileOnSignIn(
        user: AuthUserProfile,
        localUiLanguage: AppUiLanguage,
        localDarkTheme: Boolean,
        localAiEngine: AiEngineMode,
        localDefaultPersona: VoicePersona,
        localVoiceSpeeds: Map<VoicePersona, Float>,
        localCompletedHelpSteps: Set<HelpStepCategory>
    ): Result<CloudPreferencesSnapshot> {
        val uid = user.uid.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        val path = "users/$uid"
        return try {
            val snapshot = userDocRef(uid).get().await()
            if (!snapshot.exists()) {
                val createPayload = buildUserProfileCreateMap(
                    user = user,
                    uiLanguage = localUiLanguage,
                    darkThemeEnabled = localDarkTheme,
                    selectedAiEngine = localAiEngine,
                    defaultVoicePersona = localDefaultPersona,
                    voiceSpeeds = localVoiceSpeeds,
                    completedHelpSteps = localCompletedHelpSteps
                )
                userDocRef(uid).set(createPayload).await()
                Result.success(
                    CloudPreferencesSnapshot(
                        uiLanguage = localUiLanguage,
                        darkThemeEnabled = localDarkTheme,
                        selectedAiEngine = localAiEngine,
                        defaultVoicePersona = localDefaultPersona,
                        voiceSpeedMap = localVoiceSpeeds,
                        completedHelpSteps = localCompletedHelpSteps
                    )
                )
            } else {
                val remote = snapshot.toObject(
                    UserProfileDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val hydrated = if (remote != null) {
                    remote.toCloudPreferencesSnapshot(
                        fallbackUiLanguage = localUiLanguage,
                        fallbackDarkTheme = localDarkTheme,
                        fallbackAiEngine = localAiEngine,
                        fallbackPersona = localDefaultPersona,
                        fallbackSpeeds = localVoiceSpeeds,
                        fallbackSteps = localCompletedHelpSteps
                    )
                } else {
                    CloudPreferencesSnapshot(
                        uiLanguage = localUiLanguage,
                        darkThemeEnabled = localDarkTheme,
                        selectedAiEngine = localAiEngine,
                        defaultVoicePersona = localDefaultPersona,
                        voiceSpeedMap = localVoiceSpeeds,
                        completedHelpSteps = localCompletedHelpSteps
                    )
                }

                // Refresh account metadata + merged help steps without overwriting createdAt.
                val accountUpdate = mutableMapOf<String, Any?>(
                    "displayName" to user.displayName?.take(120),
                    "email" to user.email?.take(200),
                    "photoUrl" to user.photoUrl?.take(800),
                    "completedHelpSteps" to hydrated.completedHelpSteps.map { it.name }.take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userDocRef(uid).update(accountUpdate).await()
                Result.success(hydrated)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushPreferenceFields(
        user: AuthUserProfile,
        uiLanguage: AppUiLanguage,
        darkThemeEnabled: Boolean,
        selectedAiEngine: AiEngineMode,
        defaultVoicePersona: VoicePersona,
        voiceSpeeds: Map<VoicePersona, Float>,
        completedHelpSteps: Set<HelpStepCategory>
    ): Result<Unit> {
        val uid = user.uid.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        val path = "users/$uid"
        return try {
            val docRef = userDocRef(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val createPayload = buildUserProfileCreateMap(
                    user = user,
                    uiLanguage = uiLanguage,
                    darkThemeEnabled = darkThemeEnabled,
                    selectedAiEngine = selectedAiEngine,
                    defaultVoicePersona = defaultVoicePersona,
                    voiceSpeeds = voiceSpeeds,
                    completedHelpSteps = completedHelpSteps
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "uiLanguage" to uiLanguage.name,
                    "darkThemeEnabled" to darkThemeEnabled,
                    "selectedAiEngine" to selectedAiEngine.name,
                    "defaultVoicePersona" to defaultVoicePersona.name,
                    "voiceSpeedMap" to encodeVoiceSpeeds(voiceSpeeds),
                    "completedHelpSteps" to completedHelpSteps.map { it.name }.take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncRecapsBidirectional(
        uid: String,
        localRecaps: List<GeneratedRecap>,
        onImportCloudRecap: suspend (GeneratedRecap) -> Unit
    ): Result<Int> {
        if (uid.isBlank()) return Result.failure(IllegalStateException("User must be signed in."))
        val colPath = "users/$uid/recaps"
        return try {
            val querySnap = recapsCollection(uid)
                .orderBy("recapCreatedAtMs", Query.Direction.DESCENDING)
                .get()
                .await()

            val remoteMap = LinkedHashMap<String, SavedRecapDoc>()
            querySnap.documents.forEach { doc ->
                val obj = runCatching {
                    doc.toObject(
                        SavedRecapDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.getOrNull()
                if (obj != null) {
                    val key = obj.clientKey.ifBlank { doc.id }
                    remoteMap[key] = obj
                }
            }

            val localKeys = HashSet<String>()
            localRecaps.forEach { local ->
                val key = computeRecapClientKey(local)
                localKeys += key
                if (!remoteMap.containsKey(key)) {
                    upsertCloudRecap(uid, local)
                }
            }

            remoteMap.forEach { (key, remoteDoc) ->
                if (key !in localKeys) {
                    onImportCloudRecap(remoteDoc.toDomain())
                }
            }

            val finalCount = maxOf(remoteMap.size, localKeys.size)
            Result.success(finalCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, colPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCloudRecap(uid: String, recap: GeneratedRecap): Result<Unit> {
        if (uid.isBlank()) return Result.failure(IllegalStateException("User must be signed in."))
        val clientKey = computeRecapClientKey(recap)
        val path = "users/$uid/recaps/$clientKey"
        return try {
            val docRef = recapsCollection(uid).document(clientKey)
            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val createPayload = buildRecapCreateMap(uid, clientKey, recap)
                docRef.set(createPayload).await()
            } else {
                val updatePayload = buildRecapUpdateMap(clientKey, recap)
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudRecap(uid: String, recap: GeneratedRecap): Result<Unit> {
        if (uid.isBlank()) return Result.failure(IllegalStateException("User must be signed in."))
        val clientKey = computeRecapClientKey(recap)
        val path = "users/$uid/recaps/$clientKey"
        return try {
            recapsCollection(uid).document(clientKey).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserCloudData(uid: String): Result<Unit> {
        if (uid.isBlank()) return Result.failure(IllegalStateException("User must be signed in."))
        val userPath = "users/$uid"
        return try {
            val snapshot = recapsCollection(uid).get().await()
            snapshot.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            userDocRef(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userPath)
            Result.failure(e)
        }
    }

    fun observeCloudRecaps(uid: String): Flow<Result<List<GeneratedRecap>>> {
        val colPath = "users/$uid/recaps"
        return recapsCollection(uid)
            .orderBy("recapCreatedAtMs", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            SavedRecapDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.toDomain()
                    }.getOrNull()
                }
                Result.success(list)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (error is CancellationException && firestoreError == null) {
                    throw error
                }
                val rootError = firestoreError ?: error
                handleFirestoreError(rootError, OperationType.LIST, colPath)
                emit(Result.failure(rootError))
            }
    }

    private fun buildUserProfileCreateMap(
        user: AuthUserProfile,
        uiLanguage: AppUiLanguage,
        darkThemeEnabled: Boolean,
        selectedAiEngine: AiEngineMode,
        defaultVoicePersona: VoicePersona,
        voiceSpeeds: Map<VoicePersona, Float>,
        completedHelpSteps: Set<HelpStepCategory>
    ): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to user.uid,
            "displayName" to user.displayName?.take(120),
            "email" to user.email?.take(200),
            "photoUrl" to user.photoUrl?.take(800),
            "uiLanguage" to uiLanguage.name,
            "darkThemeEnabled" to darkThemeEnabled,
            "selectedAiEngine" to selectedAiEngine.name,
            "defaultVoicePersona" to defaultVoicePersona.name,
            "voiceSpeedMap" to encodeVoiceSpeeds(voiceSpeeds),
            "completedHelpSteps" to completedHelpSteps.map { it.name }.take(10),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun buildRecapCreateMap(
        uid: String,
        clientKey: String,
        recap: GeneratedRecap
    ): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "clientKey" to clientKey,
            "title" to recap.title.ifBlank { recap.videoName }.ifBlank { "Untitled Recap" }.take(300),
            "videoName" to recap.videoName.take(300),
            "videoUri" to recap.videoUri?.take(1000),
            "outputLanguage" to recap.outputLanguage.name,
            "tone" to recap.tone.name,
            "length" to recap.length.name,
            "estimatedDuration" to recap.estimatedDuration.take(80),
            "genreTags" to recap.genreTags.map { it.take(40) }.take(20),
            "openingHook" to recap.openingHook.take(2000),
            "beats" to encodeBeats(recap.beats),
            "subtitles" to encodeSubtitles(recap.subtitles),
            "closingCta" to recap.closingCta.take(1000),
            "recapCreatedAtMs" to recap.createdAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun buildRecapUpdateMap(
        clientKey: String,
        recap: GeneratedRecap
    ): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "clientKey" to clientKey,
            "title" to recap.title.ifBlank { recap.videoName }.ifBlank { "Untitled Recap" }.take(300),
            "videoName" to recap.videoName.take(300),
            "videoUri" to recap.videoUri?.take(1000),
            "outputLanguage" to recap.outputLanguage.name,
            "tone" to recap.tone.name,
            "length" to recap.length.name,
            "estimatedDuration" to recap.estimatedDuration.take(80),
            "genreTags" to recap.genreTags.map { it.take(40) }.take(20),
            "openingHook" to recap.openingHook.take(2000),
            "beats" to encodeBeats(recap.beats),
            "subtitles" to encodeSubtitles(recap.subtitles),
            "closingCta" to recap.closingCta.take(1000),
            "recapCreatedAtMs" to recap.createdAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun encodeVoiceSpeeds(speeds: Map<VoicePersona, Float>): Map<String, Double> {
        return speeds.entries.take(10).associate { (persona, speed) ->
            persona.name to speed.coerceIn(0.5f, 2.0f).toDouble()
        }
    }

    private fun encodeBeats(beats: List<RecapBeat>): List<Map<String, String>> {
        return beats.take(200).map { beat ->
            mapOf(
                "timecode" to beat.timecode.take(64),
                "visualCue" to beat.visualCue.take(500),
                "narration" to beat.narration.take(2000),
                "sourceTimecode" to beat.sourceTimecode.take(64)
            )
        }
    }

    private fun encodeSubtitles(subtitles: List<SubtitleCue>): List<Map<String, Any>> {
        return subtitles.take(600).map { cue ->
            mapOf(
                "startMs" to cue.startMs.coerceAtLeast(0L),
                "endMs" to cue.endMs.coerceAtLeast(0L),
                "text" to cue.text.take(500)
            )
        }
    }
}

internal fun UserProfileDoc.toCloudPreferencesSnapshot(
    fallbackUiLanguage: AppUiLanguage,
    fallbackDarkTheme: Boolean,
    fallbackAiEngine: AiEngineMode,
    fallbackPersona: VoicePersona,
    fallbackSpeeds: Map<VoicePersona, Float>,
    fallbackSteps: Set<HelpStepCategory>
): CloudPreferencesSnapshot {
    val lang = enumValues<AppUiLanguage>().firstOrNull { it.name == uiLanguage } ?: fallbackUiLanguage
    val engine = enumValues<AiEngineMode>().firstOrNull { it.name == selectedAiEngine } ?: fallbackAiEngine
    val persona = enumValues<VoicePersona>().firstOrNull { it.name == defaultVoicePersona } ?: fallbackPersona
    val mergedSpeeds = fallbackSpeeds.toMutableMap()
    voiceSpeedMap.forEach { (key, value) ->
        val parsedPersona = enumValues<VoicePersona>().firstOrNull { it.name == key }
        if (parsedPersona != null) {
            mergedSpeeds[parsedPersona] = value.toFloat().coerceIn(0.5f, 2.0f)
        }
    }
    val remoteSteps = completedHelpSteps.mapNotNull { raw ->
        enumValues<HelpStepCategory>().firstOrNull { it.name == raw }
    }.toSet()
    return CloudPreferencesSnapshot(
        uiLanguage = lang,
        darkThemeEnabled = darkThemeEnabled,
        selectedAiEngine = engine,
        defaultVoicePersona = persona,
        voiceSpeedMap = mergedSpeeds,
        completedHelpSteps = fallbackSteps + remoteSteps
    )
}

internal fun SavedRecapDoc.toDomain(): GeneratedRecap {
    val parsedLang = enumValues<RecapOutputLanguage>().firstOrNull { it.name == outputLanguage }
        ?: RecapOutputLanguage.BURMESE
    val parsedTone = enumValues<RecapTone>().firstOrNull { it.name == tone }
        ?: RecapTone.STORY_NARRATION
    val parsedLength = enumValues<RecapLength>().firstOrNull { it.name == length }
        ?: RecapLength.STANDARD
    return GeneratedRecap(
        id = 0L,
        title = title,
        videoName = videoName,
        videoUri = videoUri,
        outputLanguage = parsedLang,
        tone = parsedTone,
        length = parsedLength,
        estimatedDuration = estimatedDuration,
        genreTags = genreTags,
        openingHook = openingHook,
        beats = beats.map {
            RecapBeat(
                timecode = it.timecode,
                visualCue = it.visualCue,
                narration = it.narration,
                sourceTimecode = it.sourceTimecode
            )
        },
        subtitles = subtitles.map {
            SubtitleCue(
                startMs = it.startMs,
                endMs = it.endMs,
                text = it.text
            )
        },
        closingCta = closingCta,
        createdAt = recapCreatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
    )
}
