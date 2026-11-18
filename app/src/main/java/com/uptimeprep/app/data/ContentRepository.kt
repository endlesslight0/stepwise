package com.uptimeprep.app.data

import android.content.res.AssetManager
import com.uptimeprep.app.content.BehavioralQuestion
import com.uptimeprep.app.content.ContentParser
import com.uptimeprep.app.content.Exercise
import com.uptimeprep.app.content.MixedTrack
import com.uptimeprep.app.content.Track
import com.uptimeprep.app.engine.sessionItems
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Bundled, read-only content loaded once from assets. */
class ContentRepository(
    val tracks: List<Track>,
    val behavioralQuestions: List<BehavioralQuestion>,
) {
    private val byRef: Map<String, Exercise> =
        tracks.flatMap { it.lessons }.flatMap { it.sessionItems() }.associate { it.ref to it.exercise }

    fun exercise(ref: String): Exercise? = byRef[ref]

    val refs: Set<String> get() = byRef.keys

    fun trackOfLesson(lessonId: String): Track? = tracks.firstOrNull { t -> t.lessons.any { it.id == lessonId } }

    companion object {
        fun load(assets: AssetManager): ContentRepository {
            val tracks = assets.list("tracks").orEmpty().sorted()
                .map { name -> ContentParser.parseTrack(assets.open("tracks/$name").bufferedReader().use { it.readText() }) }
            val questions = Json.decodeFromString(
                ListSerializer(BehavioralQuestion.serializer()),
                assets.open("behavioral_questions.json").bufferedReader().use { it.readText() },
            )
            return ContentRepository(tracks + MixedTrack.from(tracks), questions)
        }
    }
}
