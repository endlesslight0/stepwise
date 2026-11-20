package com.uptimeprep.app.data

import android.content.Context
import com.uptimeprep.app.content.Course
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.Track
import com.uptimeprep.app.engine.Progress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream

@Serializable
data class Settings(
    val dailyGoalXp: Int = 30,
    /** False means unlimited hearts. */
    val heartsEnabled: Boolean = true,
    /** Exercise kinds left out of lessons and practice. */
    @Serializable(with = KnownKindsSerializer::class)
    val disabledKinds: Set<ExerciseKind> = emptySet(),
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
    /** Course shown on the Learn tab; null means the first course. */
    val currentCourseId: String? = null,
    /** Course id -> the track its path shows. */
    val currentTracks: Map<String, String> = emptyMap(),
    /** The track picked before there were courses (≤ 1.0.9); still honoured by its course. */
    val currentTrackId: String? = null,
) {
    /** The track [course]'s path shows: the one last picked in it, else its first. */
    fun trackIn(course: Course): Track {
        val id = currentTracks[course.id] ?: currentTrackId
        return course.tracks.firstOrNull { it.id == id } ?: course.tracks.first()
    }

    fun withTrack(course: Course, trackId: String): Settings = copy(currentTracks = currentTracks + (course.id to trackId))
}

/** Exercise kinds by name; names this version doesn't know (e.g. after a downgrade) are skipped. */
object KnownKindsSerializer : KSerializer<Set<ExerciseKind>> {
    private val names = SetSerializer(String.serializer())
    override val descriptor: SerialDescriptor = names.descriptor
    override fun serialize(encoder: Encoder, value: Set<ExerciseKind>) = names.serialize(encoder, value.mapTo(mutableSetOf()) { it.name })
    override fun deserialize(decoder: Decoder): Set<ExerciseKind> =
        names.deserialize(decoder).mapNotNullTo(mutableSetOf()) { name -> ExerciseKind.entries.firstOrNull { it.name == name } }
}

/** A learner-authored STAR story for the behavioral round. */
@Serializable
data class Story(
    val id: String,
    val title: String,
    val competencies: List<String> = emptyList(),
    val situation: String = "",
    val task: String = "",
    val action: String = "",
    val result: String = "",
    val reflection: String = "",
    val updatedAt: Long = 0L,
    /** Times this story was used in a drill. */
    val drills: Int = 0,
    /** Self-rating (1–5) from the most recent drill. */
    val lastRating: Int? = null,
)

@Serializable
data class SavedState(
    val progress: Progress = Progress(),
    val settings: Settings = Settings(),
    val stories: List<Story> = emptyList(),
)

/** Secrets are kept in their own file so it can be excluded from cloud backup. */
@Serializable
data class Secrets(val anthropicApiKey: String = "")

class AppStore(private val dir: File) {
    constructor(context: Context) : this(context.filesDir)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    /** Serialises writes so saves land in the order they were requested. */
    private val writeLock = Mutex()

    suspend fun loadState(): SavedState = read(File(dir, STATE_FILE), SavedState.serializer()) ?: SavedState()
    suspend fun saveState(state: SavedState) = write(File(dir, STATE_FILE), SavedState.serializer(), state)

    suspend fun loadSecrets(): Secrets = read(File(dir, SECRETS_FILE), Secrets.serializer()) ?: Secrets()
    suspend fun saveSecrets(secrets: Secrets) = write(File(dir, SECRETS_FILE), Secrets.serializer(), secrets)

    /**
     * Null when the file is missing. A file that can't be decoded is renamed aside rather than
     * left to be overwritten by the next save, so the learner's data can still be recovered.
     */
    private suspend fun <T> read(file: File, serializer: KSerializer<T>): T? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching { json.decodeFromString(serializer, file.readText()) }
            .onFailure { file.renameTo(File(file.parentFile, "${file.name}.unreadable-${System.currentTimeMillis()}")) }
            .getOrNull()
    }

    /** Atomic replace: write and sync a temp file, then rename over the target. */
    private suspend fun <T> write(file: File, serializer: KSerializer<T>, value: T) = writeLock.withLock {
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, file.name + ".tmp")
            FileOutputStream(tmp).use { out ->
                out.write(json.encodeToString(serializer, value).toByteArray())
                out.fd.sync()
            }
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
    }

    companion object {
        const val STATE_FILE = "state.json"
        const val SECRETS_FILE = "secrets.json"
    }
}
