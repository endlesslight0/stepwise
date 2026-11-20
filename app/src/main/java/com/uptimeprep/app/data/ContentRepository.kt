package com.uptimeprep.app.data

import android.content.res.AssetManager
import com.uptimeprep.app.content.BehavioralQuestion
import com.uptimeprep.app.content.ContentParser
import com.uptimeprep.app.content.Course
import com.uptimeprep.app.content.Exercise
import com.uptimeprep.app.content.MixedTrack
import com.uptimeprep.app.content.Track
import com.uptimeprep.app.content.exercises
import com.uptimeprep.app.content.testRef
import com.uptimeprep.app.content.withRubrics
import com.uptimeprep.app.engine.sessionItems
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.FileNotFoundException

/** Read access to bundled content: the APK's assets in the app, the source folder in JVM tests. */
interface AssetSource {
    /** Entry names in [dir]; empty when it doesn't exist. */
    fun list(dir: String): List<String>
    /** A file's text, or null when it doesn't exist. */
    fun read(path: String): String?
}

private class AndroidAssets(private val assets: AssetManager) : AssetSource {
    // Robolectric's asset manager lists nested files too ("devops/course.json"); keep direct children.
    override fun list(dir: String): List<String> = assets.list(dir).orEmpty().map { it.substringBefore('/') }.distinct()
    override fun read(path: String): String? = try {
        assets.open(path).bufferedReader().use { it.readText() }
    } catch (e: FileNotFoundException) {
        null
    }
}

/** Bundled, read-only content loaded once from assets: every course and its tracks. */
class ContentRepository(val courses: List<Course>) {
    /** Every track of every course. */
    val tracks: List<Track> = courses.flatMap { it.tracks }

    private val byRef: Map<String, Exercise> =
        tracks.flatMap { it.lessons }.flatMap { it.sessionItems() }.associate { it.ref to it.exercise } +
            tracks.flatMap { it.units }.flatMap { u -> u.test?.exercises.orEmpty().mapIndexed { i, ex -> testRef(u, i) to ex } }

    fun exercise(ref: String): Exercise? = byRef[ref]

    val refs: Set<String> get() = byRef.keys

    fun course(id: String?): Course? = courses.firstOrNull { it.id == id }

    fun courseOfLesson(lessonId: String): Course? = courses.firstOrNull { c -> c.tracks.any { t -> t.lessons.any { it.id == lessonId } } }

    fun trackOfLesson(lessonId: String): Track? = tracks.firstOrNull { t -> t.lessons.any { it.id == lessonId } }

    companion object {
        fun load(assets: AssetManager): ContentRepository = load(AndroidAssets(assets))

        /** Loads `courses/<dir>/course.json` with its `tracks/` and optional `behavioral_questions.json`, in folder order. */
        fun load(assets: AssetSource): ContentRepository = ContentRepository(
            assets.list(COURSES).sorted().map { dir -> loadCourse(assets, "$COURSES/$dir") },
        )

        private fun loadCourse(assets: AssetSource, dir: String): Course {
            val manifest = parse("$dir/course.json") { ContentParser.parseCourse(assets.read("$dir/course.json") ?: error("missing")) }
            val tracks = assets.list("$dir/tracks").filter { it.endsWith(".json") }.sorted().map { name ->
                parse("$dir/tracks/$name") { ContentParser.parseTrack(assets.read("$dir/tracks/$name")!!) }.withRubrics(manifest.rubrics)
            }
            val questions = assets.read("$dir/behavioral_questions.json")?.let { text ->
                parse("$dir/behavioral_questions.json") { Json.decodeFromString(ListSerializer(BehavioralQuestion.serializer()), text) }
            }.orEmpty()
            val mixed = manifest.mixedTrack?.let { MixedTrack.from(tracks, it) }
            return manifest.copy(tracks = tracks + listOfNotNull(mixed), behavioralQuestions = questions)
        }

        /** Names the file in parse errors, so a broken content file is easy to find. */
        private fun <T> parse(path: String, block: () -> T): T =
            try { block() } catch (e: Exception) { throw IllegalStateException("$path: ${e.message}", e) }

        private const val COURSES = "courses"
    }
}
