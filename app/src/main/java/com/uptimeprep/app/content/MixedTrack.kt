package com.uptimeprep.app.content

import kotlin.random.Random

/**
 * The "Mixed" track: every exercise of every track, shuffled into lessons that interleave topics
 * like a real interview loop. It is built from the bundled tracks with a fixed seed, so a lesson's
 * questions stay the same between launches, and exercises keep their original refs so the review
 * deck treats them as the same cards.
 */
object MixedTrack {
    const val ID = "mixed"
    const val LESSON_SIZE = 8
    private const val LESSONS_PER_UNIT = 6
    private const val SEED = 2026

    fun from(tracks: List<Track>): Track {
        val random = Random(SEED)
        // Spread each track's shuffled exercises evenly over the whole sequence (item i of n sits at
        // (i + 0.5) / n), so every lesson gets a share of every track instead of runs of one topic.
        val sequence = tracks.flatMap { track ->
            val items = track.lessons.flatMap { it.exerciseRefs().zip(it.exercises) }.shuffled(random)
            items.mapIndexed { i, item -> (i + 0.5) / items.size to item }
        }.sortedBy { it.first }.map { it.second }

        val lessonCount = (sequence.size + LESSON_SIZE - 1) / LESSON_SIZE
        val lessons = evenChunks(sequence, lessonCount).mapIndexed { i, items ->
            Lesson(id = "$ID-${i + 1}", title = "Mix ${i + 1}", exercises = items.map { it.second }, refs = items.map { it.first })
        }
        val units = lessons.chunked(LESSONS_PER_UNIT).mapIndexed { i, unitLessons ->
            CourseUnit(
                id = "$ID-round-${i + 1}",
                title = "Round ${i + 1}",
                description = "Questions from every track, interleaved like a real interview loop.",
                lessons = unitLessons,
            )
        }
        return Track(
            id = ID,
            title = "Mixed: All Topics",
            subtitle = "Every track interleaved, like a real interview loop",
            color = "#14B8A6",
            icon = "mixed",
            units = units,
        )
    }

    /** Splits [items] into [count] consecutive chunks whose sizes differ by at most one. */
    private fun <T> evenChunks(items: List<T>, count: Int): List<List<T>> {
        val base = items.size / count
        val bigger = items.size % count
        var start = 0
        return List(count) { i ->
            val size = base + if (i < bigger) 1 else 0
            items.subList(start, start + size).also { start += size }
        }
    }
}
