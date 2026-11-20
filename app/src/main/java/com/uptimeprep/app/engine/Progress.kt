package com.uptimeprep.app.engine

import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.Track
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Points per exam section in one attempt at a timed test. [day] is an ISO date. */
@Serializable
data class ExamAttempt(val day: String, val points: List<Double>, val max: List<Double>)

/** A missed exercise in the Leitner review deck. [due] is an ISO date. */
@Serializable
data class ReviewCard(val box: Int, val due: String)

/**
 * Everything the learner has earned. Immutable and serializable; every rule that changes it
 * lives here so the persistence and UI layers stay dumb.
 */
@Serializable
data class Progress(
    val totalXp: Int = 0,
    /** ISO date -> XP earned that day. */
    val xpByDay: Map<String, Int> = emptyMap(),
    /** Lesson id -> times completed. */
    val completedLessons: Map<String, Int> = emptyMap(),
    val bestStreak: Int = 0,
    /** Hearts as of [heartsSince]; refill is computed lazily by [heartsAt]. */
    val hearts: Int = MAX_HEARTS,
    val heartsSince: Long = 0L,
    /** Exercise ref -> card. */
    val review: Map<String, ReviewCard> = emptyMap(),
    /** Refs last answered right first time; a miss removes one. Drives the lesson mastery ring. */
    val mastered: Set<String> = emptySet(),
    /** Test step id -> every attempt, oldest first. */
    val examAttempts: Map<String, List<ExamAttempt>> = emptyMap(),
) {
    fun xpOn(day: LocalDate): Int = xpByDay[day.toString()] ?: 0

    fun isCompleted(lessonId: String): Boolean = (completedLessons[lessonId] ?: 0) > 0

    /** The first lesson of a track is always open; each later one needs its predecessor done. */
    fun isUnlocked(track: Track, lessonId: String): Boolean {
        val lessons = track.lessons
        val i = lessons.indexOfFirst { it.id == lessonId }
        return i == 0 || (i > 0 && isCompleted(lessons[i - 1].id))
    }

    /** Consecutive active days ending today, or ending yesterday if today has no activity yet. */
    fun streak(today: LocalDate): Int {
        var day = if (xpOn(today) > 0) today else today.minusDays(1)
        var count = 0
        while (xpOn(day) > 0) {
            count++
            day = day.minusDays(1)
        }
        return count
    }

    /** Completes a lesson or a path step that is played like one (e.g. a mock interview). */
    fun completeLesson(lessonId: String, result: SessionResult, today: LocalDate): Progress =
        addXp(result.xp, today).recordMistakes(result.mistakes, today)
            .copy(mastered = mastered - result.mistakes.toSet() + result.firstTryCorrect)
            .markCompleted(lessonId)

    /**
     * Share of [lesson]'s questions currently mastered (answered right first time, not missed since),
     * counting only the kinds that aren't [disabled] — the questions the learner can actually get.
     */
    fun mastery(lesson: Lesson, disabled: Set<ExerciseKind> = emptySet()): Float {
        val refs = lesson.playableItems(disabled).map { it.ref }
        return if (refs.isEmpty()) 0f else refs.count { it in mastered }.toFloat() / refs.size
    }

    /**
     * A finished timed test: the attempt is kept, its step marked done and its mistakes sent to review.
     * Earns one XP per task answered right, plus [EXAM_PASS_XP] for passing.
     */
    fun completeExam(stepId: String, result: ExamResult, today: LocalDate): Progress {
        val attempt = ExamAttempt(today.toString(), result.sections.map { it.points }, result.sections.map { it.max })
        return addXp(result.correct.size + if (result.passed) EXAM_PASS_XP else 0, today)
            .recordMistakes(result.mistakes, today)
            .copy(
                mastered = mastered - result.mistakes.toSet() + result.correct,
                examAttempts = examAttempts + (stepId to examAttempts[stepId].orEmpty() + attempt),
            )
            .markCompleted(stepId)
    }

    /** A unit's chest pays [CHEST_XP] once. */
    fun openChest(stepId: String, today: LocalDate): Progress =
        if (isCompleted(stepId)) this else addXp(CHEST_XP, today).markCompleted(stepId)

    private fun markCompleted(id: String): Progress =
        copy(completedLessons = completedLessons + (id to (completedLessons[id] ?: 0) + 1))

    /** Missed exercises enter (or restart) the review deck, due today, even from unfinished lessons. */
    fun recordMistakes(refs: List<String>, today: LocalDate): Progress =
        copy(review = review + refs.associateWith { ReviewCard(box = 0, due = today.toString()) }, mastered = mastered - refs.toSet())

    /** A wrong answer in a lesson is charged straight away, so leaving the app can't dodge it. */
    fun recordLessonMiss(ref: String, today: LocalDate, nowMillis: Long, costsHeart: Boolean): Progress =
        (if (costsHeart) spendHearts(1, nowMillis) else this).recordMistakes(listOf(ref), today)

    /**
     * A review (practice) session: promotes due cards answered first time, resets missed ones, earns
     * a heart. Cards that come up before they're due (as practice top-up) keep their schedule.
     * With [stepId] (a unit review on the path), that step is also marked done.
     */
    fun completeReview(result: SessionResult, today: LocalDate, nowMillis: Long, stepId: String? = null): Progress {
        val deck = review.toMutableMap()
        for (ref in result.firstTryCorrect) {
            val card = deck[ref] ?: continue
            if (LocalDate.parse(card.due) > today) continue
            if (card.box >= REVIEW_INTERVAL_DAYS.size) deck.remove(ref)
            else deck[ref] = ReviewCard(card.box + 1, today.plusDays(REVIEW_INTERVAL_DAYS[card.box].toLong()).toString())
        }
        for (ref in result.mistakes) {
            deck[ref] = ReviewCard(0, today.plusDays(REVIEW_INTERVAL_DAYS[0].toLong()).toString())
        }
        val reviewed = addXp(result.xp, today)
            .copy(review = deck, mastered = mastered - result.mistakes.toSet() + result.firstTryCorrect)
            .gainHeart(nowMillis)
        return if (stepId == null) reviewed else reviewed.markCompleted(stepId)
    }

    /** A behavioral story drill from the Story Bank. */
    fun completeDrill(today: LocalDate, xp: Int = DRILL_XP): Progress = addXp(xp, today)

    fun dueReviews(today: LocalDate): List<String> =
        review.filterValues { LocalDate.parse(it.due) <= today }.keys.toList()

    val reviewDeckSize: Int get() = review.size

    /** Drops review cards whose exercise no longer exists (content changed between versions). */
    fun withoutUnknownCards(known: Set<String>): Progress = copy(review = review.filterKeys { it in known })

    fun heartsAt(nowMillis: Long): Int = refilled(nowMillis).hearts

    /** Millis until the next heart refills, or null when full. */
    fun nextHeartIn(nowMillis: Long): Long? {
        val p = refilled(nowMillis)
        return if (p.hearts >= MAX_HEARTS) null else HEART_REFILL_MS - (nowMillis - p.heartsSince)
    }

    fun spendHearts(count: Int, nowMillis: Long): Progress {
        if (count <= 0) return this
        val p = refilled(nowMillis)
        val since = if (p.hearts >= MAX_HEARTS) nowMillis else p.heartsSince
        return p.copy(hearts = (p.hearts - count).coerceAtLeast(0), heartsSince = since)
    }

    fun gainHeart(nowMillis: Long): Progress {
        val p = refilled(nowMillis)
        return p.copy(hearts = (p.hearts + 1).coerceAtMost(MAX_HEARTS))
    }

    /** Applies whole refill intervals elapsed since [heartsSince], keeping partial progress. */
    private fun refilled(nowMillis: Long): Progress {
        if (hearts >= MAX_HEARTS) return this
        // The clock moved backwards: refill rather than stall until it catches up with heartsSince.
        if (nowMillis < heartsSince) return copy(hearts = MAX_HEARTS, heartsSince = nowMillis)
        val ticks = ((nowMillis - heartsSince) / HEART_REFILL_MS).toInt().coerceAtLeast(0)
        if (ticks == 0) return this
        val h = (hearts + ticks).coerceAtMost(MAX_HEARTS)
        return copy(hearts = h, heartsSince = heartsSince + ticks * HEART_REFILL_MS)
    }

    private fun addXp(xp: Int, day: LocalDate): Progress {
        val key = day.toString()
        val p = copy(totalXp = totalXp + xp, xpByDay = xpByDay + (key to (xpByDay[key] ?: 0) + xp))
        return p.copy(bestStreak = maxOf(bestStreak, p.streak(day)))
    }

    companion object {
        const val MAX_HEARTS = 5
        const val DRILL_XP = 5
        const val CHEST_XP = 10
        const val EXAM_PASS_XP = 10
        const val HEART_REFILL_MS = 30 * 60 * 1000L
        /** Days until next review after passing a card in each Leitner box; passing once more graduates it. */
        val REVIEW_INTERVAL_DAYS = listOf(1, 3, 7, 16, 35)
    }
}
