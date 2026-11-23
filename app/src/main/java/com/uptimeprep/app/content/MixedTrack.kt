package com.uptimeprep.app.content

import kotlin.random.Random

/**
 * The "Mixed" track: every exercise of every track (except kinds the course leaves out), shuffled
 * into lessons that interleave topics like a real interview loop. It is built from the bundled
 * tracks with a fixed seed, so a lesson's questions stay the same between launches, and exercises
 * keep their original refs so the review deck treats them as the same cards.
 */
object MixedTrack {
    const val LESSON_SIZE = 8
    private const val LESSONS_PER_UNIT = 6
    private const val SEED = 2026

    fun from(tracks: List<Track>, config: MixedTrackConfig): Track {
        val id = config.id
        val random = Random(SEED)
        // Spread each track's shuffled exercises evenly over the whole sequence (item i of n sits at
        // (i + 0.5) / n), so every lesson gets a share of every track instead of runs of one topic.
        val sequence = tracks.flatMap { track ->
            val items = track.lessons.flatMap { it.exerciseRefs().zip(it.exercises) }
                .filterNot { it.second.kind in config.leaveOut }.shuffled(random)
            items.mapIndexed { i, item -> (i + 0.5) / items.size to item }
        }.sortedBy { it.first }.map { it.second }

        val lessonCount = (sequence.size + LESSON_SIZE - 1) / LESSON_SIZE
        val lessons = evenChunks(sequence, lessonCount).mapIndexed { i, items ->
            Lesson(id = "$id-${i + 1}", title = "${config.lessonTitle} ${i + 1}", exercises = items.map { it.second }, refs = items.map { it.first })
        }
        val units = lessons.chunked(LESSONS_PER_UNIT).mapIndexed { i, unitLessons ->
            CourseUnit(
                id = "$id-round-${i + 1}",
                title = "${config.unitTitle} ${i + 1}",
                description = config.unitDescription,
                lessons = unitLessons,
            )
        }
        return Track(
            id = id,
            title = config.title,
            subtitle = config.subtitle,
            color = config.color,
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
