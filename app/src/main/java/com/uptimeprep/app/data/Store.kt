package com.uptimeprep.app.data

import android.content.Context
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.engine.Progress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class Settings(
    val dailyGoalXp: Int = 30,
    /** False means unlimited hearts. */
    val heartsEnabled: Boolean = true,
    /** Exercise kinds left out of lessons and practice. */
    val disabledKinds: Set<ExerciseKind> = emptySet(),
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
)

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

class AppStore(context: Context) {
    private val dir = context.filesDir
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    /** Serialises writes so saves land in the order they were requested. */
    private val writeLock = Mutex()

    suspend fun loadState(): SavedState = read(File(dir, STATE_FILE), SavedState.serializer()) ?: SavedState()
    suspend fun saveState(state: SavedState) = write(File(dir, STATE_FILE), SavedState.serializer(), state)

    suspend fun loadSecrets(): Secrets = read(File(dir, SECRETS_FILE), Secrets.serializer()) ?: Secrets()
    suspend fun saveSecrets(secrets: Secrets) = write(File(dir, SECRETS_FILE), Secrets.serializer(), secrets)

    private suspend fun <T> read(file: File, serializer: KSerializer<T>): T? = withContext(Dispatchers.IO) {
        if (!file.exists()) null
        else runCatching { json.decodeFromString(serializer, file.readText()) }.getOrNull()
    }

    /** Atomic replace: write a temp file, then rename over the target. */
    private suspend fun <T> write(file: File, serializer: KSerializer<T>, value: T) = writeLock.withLock {
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(serializer, value))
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
