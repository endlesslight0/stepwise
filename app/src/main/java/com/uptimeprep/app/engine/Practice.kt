package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Course
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.OpenAnswer
import java.time.LocalDate
import kotlin.random.Random

/**
 * Builds practice (review) sessions: due review cards first, topped up from completed lessons.
 * A session draws on one course only.
 */
object Practice {
    const val SIZE = 10

    /**
     * [due] are exercises whose review cards are due; [pool] is every exercise of completed
     * lessons. Open answers are left out of the top-up because they're slow to re-answer, and
     * [disabled] kinds are left out entirely (their cards stay in the deck until re-enabled).
     */
    fun queue(
        due: List<SessionItem>,
        pool: List<SessionItem>,
        disabled: Set<ExerciseKind> = emptySet(),
        random: Random = Random.Default,
    ): List<SessionItem> {
        val picked = due.withoutKinds(disabled).shuffled(random).take(SIZE)
        val pickedRefs = picked.map { it.ref }.toSet()
        val topUp = pool.withoutKinds(disabled)
            .distinctBy { it.ref } // the mixed track borrows exercises from the other tracks
            .filter { it.ref !in pickedRefs && it.exercise !is OpenAnswer }
            .shuffled(random)
            .take(SIZE - picked.size)
        return picked + topUp
    }

    /** The [course]'s review cards that are due, as playable items. */
    fun due(course: Course, progress: Progress, today: LocalDate): List<SessionItem> =
        progress.dueReviews(today).mapNotNull { ref -> course.exercisesByRef[ref]?.let { SessionItem(ref, it) } }

    /** How many of the [course]'s exercises are in the review deck, due or not. */
    fun deckSize(course: Course, progress: Progress): Int = progress.review.keys.count { it in course.exercisesByRef }

    /** A practice session for one course: its due cards, topped up from its completed lessons. */
    fun forCourse(
        course: Course,
        progress: Progress,
        today: LocalDate,
        disabled: Set<ExerciseKind> = emptySet(),
        random: Random = Random.Default,
    ): List<SessionItem> {
        val pool = course.tracks.flatMap { it.lessons }.filter { progress.isCompleted(it.id) }.flatMap { it.sessionItems() }
        return queue(due(course, progress, today), pool, disabled, random)
    }
}
