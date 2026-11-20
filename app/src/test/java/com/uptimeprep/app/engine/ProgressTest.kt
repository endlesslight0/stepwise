package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Choice
import com.uptimeprep.app.content.CourseUnit
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProgressTest {
    private val today = LocalDate.of(2026, 11, 18)
    private fun result(xp: Int = 10, firstTry: List<String> = emptyList(), mistakes: List<String> = emptyList()) =
        SessionResult(xp, 1.0, firstTry, mistakes)

    @Test fun `completing a lesson adds XP to the total and to today`() {
        val p = Progress().completeLesson("k8s-1", result(xp = 12), today)
            .completeLesson("k8s-2", result(xp = 8), today)

        assertEquals(20, p.totalXp)
        assertEquals(20, p.xpOn(today))
        assertTrue(p.isCompleted("k8s-1"))
        assertFalse(p.isCompleted("k8s-3"))
    }

    @Test fun `streak counts consecutive active days ending today`() {
        val p = Progress()
            .completeLesson("a", result(), today.minusDays(3))
            .completeLesson("a", result(), today.minusDays(1))
            .completeLesson("a", result(), today)

        assertEquals(2, p.streak(today))
    }

    @Test fun `streak survives until today is over, then breaks`() {
        val p = Progress().completeLesson("a", result(), today.minusDays(2))
            .completeLesson("a", result(), today.minusDays(1))

        assertEquals(2, p.streak(today))
        assertEquals(0, p.streak(today.plusDays(1)))
    }

    @Test fun `best streak is remembered after a break`() {
        val p = Progress().completeLesson("a", result(), today.minusDays(10))
            .completeLesson("a", result(), today.minusDays(9))
            .completeLesson("a", result(), today.minusDays(8))
            .completeLesson("a", result(), today)

        assertEquals(1, p.streak(today))
        assertEquals(3, p.bestStreak)
    }

    @Test fun `hearts refill one per interval up to the maximum`() {
        val t0 = 1_000_000L
        val p = Progress().spendHearts(3, t0)

        assertEquals(Progress.MAX_HEARTS - 3, p.heartsAt(t0))
        assertEquals(Progress.MAX_HEARTS - 2, p.heartsAt(t0 + Progress.HEART_REFILL_MS))
        assertEquals(Progress.MAX_HEARTS, p.heartsAt(t0 + 100 * Progress.HEART_REFILL_MS))
    }

    @Test fun `partial refill progress is kept when more hearts are spent`() {
        val t0 = 1_000_000L
        val half = Progress.HEART_REFILL_MS / 2
        val p = Progress().spendHearts(2, t0).spendHearts(1, t0 + half)

        assertEquals(Progress.MAX_HEARTS - 3, p.heartsAt(t0 + half))
        assertEquals(Progress.MAX_HEARTS - 2, p.heartsAt(t0 + Progress.HEART_REFILL_MS))
    }

    @Test fun `practice earns back a heart`() {
        val p = Progress().spendHearts(2, 0L).completeReview(result(), today, nowMillis = 0L)
        assertEquals(Progress.MAX_HEARTS - 1, p.heartsAt(0L))
    }

    @Test fun `lesson mistakes are due for review the same day`() {
        val p = Progress().completeLesson("a", result(mistakes = listOf("a#2", "a#5")), today)

        assertEquals(listOf("a#2", "a#5"), p.dueReviews(today))
    }

    @Test fun `passing a card on its due day pushes it out by 1, 3, 7, 16, then 35 days`() {
        var p = Progress().completeLesson("a", result(mistakes = listOf("a#2")), today)
        var day = today
        for (gap in listOf(1L, 3L, 7L, 16L, 35L)) {
            p = p.completeReview(result(firstTry = listOf("a#2")), day, nowMillis = 0L)
            assertEquals(emptyList<String>(), p.dueReviews(day.plusDays(gap - 1)))
            day = day.plusDays(gap)
            assertEquals(listOf("a#2"), p.dueReviews(day))
        }
    }

    @Test fun `a card that is not due yet is not promoted when it comes up in practice`() {
        val p = Progress().completeLesson("a", result(mistakes = listOf("a#2")), today)
            .completeReview(result(firstTry = listOf("a#2")), today, 0L)
        val card = p.review.getValue("a#2")

        val again = p.completeReview(result(firstTry = listOf("a#2")), today, 0L)

        assertEquals(card, again.review.getValue("a#2"))
    }

    @Test fun `a lesson miss costs a heart and enters the review deck at once`() {
        val p = Progress().recordLessonMiss("a#3", today, nowMillis = 0L, costsHeart = true)

        assertEquals(Progress.MAX_HEARTS - 1, p.heartsAt(0L))
        assertEquals(listOf("a#3"), p.dueReviews(today))
        assertEquals(Progress.MAX_HEARTS, Progress().recordLessonMiss("a#3", today, 0L, costsHeart = false).heartsAt(0L))
    }

    @Test fun `a missed review resets the card to tomorrow`() {
        var p = Progress().completeLesson("a", result(mistakes = listOf("a#2")), today)
        p = p.completeReview(result(firstTry = listOf("a#2")), today, 0L)
        val later = today.plusDays(10)
        p = p.completeReview(result(mistakes = listOf("a#2")), later, 0L)

        assertEquals(emptyList<String>(), p.dueReviews(later))
        assertEquals(listOf("a#2"), p.dueReviews(later.plusDays(1)))
    }

    @Test fun `a card that passes every box graduates out of the deck`() {
        var p = Progress().completeLesson("a", result(mistakes = listOf("a#2")), today)
        var day = today
        repeat(Progress.REVIEW_INTERVAL_DAYS.size) {
            p = p.completeReview(result(firstTry = listOf("a#2")), day, 0L)
            day = day.plusDays(60)
        }
        assertEquals(1, p.reviewDeckSize)
        p = p.completeReview(result(firstTry = listOf("a#2")), day, 0L)
        assertEquals(0, p.reviewDeckSize)
    }

    @Test fun `a story drill earns XP and keeps the streak alive`() {
        val p = Progress().completeLesson("a", result(), today.minusDays(1)).completeDrill(today)

        assertEquals(5, p.xpOn(today))
        assertEquals(15, p.totalXp)
        assertEquals(2, p.streak(today))
    }

    @Test fun `mistakes from an unfinished lesson still enter the review deck without XP or completion`() {
        val p = Progress().recordMistakes(listOf("a#1"), today)

        assertEquals(listOf("a#1"), p.dueReviews(today))
        assertEquals(0, p.totalXp)
        assertFalse(p.isCompleted("a"))
    }

    @Test fun `missing a promoted card again sends it back to the first box`() {
        val p = Progress().completeLesson("a", result(mistakes = listOf("a#1")), today)
            .completeReview(result(firstTry = listOf("a#1")), today, 0L)
            .recordMistakes(listOf("a#1"), today.plusDays(3))

        assertEquals(ReviewCard(0, today.plusDays(3).toString()), p.review.getValue("a#1"))
    }

    @Test fun `hearts don't stall when the device clock moves backwards`() {
        val day = 24 * 60 * 60 * 1000L
        val spent = Progress().spendHearts(3, nowMillis = 10 * day)

        assertEquals(Progress.MAX_HEARTS, spent.heartsAt(9 * day))
        assertEquals(null, spent.nextHeartIn(9 * day))
    }

    @Test fun `review cards for exercises that no longer exist are dropped`() {
        val p = Progress().recordMistakes(listOf("a#1", "gone#7"), today)

        assertEquals(listOf("a#1"), p.withoutUnknownCards(setOf("a#1", "a#2")).review.keys.toList())
    }

    @Test fun `a chest pays out once`() {
        val opened = Progress().openChest("u1:chest", today)

        assertEquals(Progress.CHEST_XP, opened.totalXp)
        assertTrue(opened.isCompleted("u1:chest"))
        assertEquals(opened, opened.openChest("u1:chest", today))
    }

    @Test fun `mastery counts a lesson's questions answered right first time, and a miss removes one`() {
        val lesson = Lesson("a", "A", listOf(Choice("q0", listOf("x"), 0, ""), Choice("q1", listOf("x"), 0, "")))
        val p = Progress().completeLesson("a", result(firstTry = listOf("a#0", "a#1")), today)

        assertEquals(1f, p.mastery(lesson))
        assertEquals(0.5f, p.recordMistakes(listOf("a#1"), today).mastery(lesson))
    }

    @Test fun `mastery only counts question kinds that are switched on`() {
        val lesson = Lesson("a", "A", listOf(Choice("q0", listOf("x"), 0, ""), OpenAnswer("o", listOf("x", "y", "z"), "m")))
        val p = Progress().completeLesson("a", result(firstTry = listOf("a#0")), today)

        assertEquals(0.5f, p.mastery(lesson))
        assertEquals(1f, p.mastery(lesson, disabled = setOf(ExerciseKind.Open)))
    }

    @Test fun `lessons unlock in order within a track`() {
        fun lesson(id: String) = Lesson(id, id, listOf(Choice("q", listOf("a"), 0, "")))
        val track = Track(
            "k8s", "K8s", "", "#000000", "cloud",
            listOf(CourseUnit("u1", "U1", "", listOf(lesson("a"), lesson("b"))), CourseUnit("u2", "U2", "", listOf(lesson("c")))),
        )
        val p = Progress().completeLesson("a", result(), today)

        assertTrue(p.isUnlocked(track, "a"))
        assertTrue(p.isUnlocked(track, "b"))
        assertFalse(p.isUnlocked(track, "c"))
    }

    @Test fun `an exam attempt is kept, marks its step done and sends mistakes to review`() {
        val outcome = ExamResult(
            sections = listOf(SectionScore("Lesen", listOf(PartScore("Teil 1", 20.0, 25.0)), passPercent = 60)),
            correct = listOf("m1:test#0", "m1:test#1"),
            mistakes = listOf("m1:test#2"),
        )
        val p = Progress().completeExam("m1:test", outcome, today).completeExam("m1:test", outcome, today.plusDays(1))

        assertTrue(p.isCompleted("m1:test"))
        assertEquals(listOf(ExamAttempt("2026-11-18", listOf(20.0), listOf(25.0)), ExamAttempt("2026-11-19", listOf(20.0), listOf(25.0))), p.examAttempts["m1:test"])
        assertEquals(setOf("m1:test#2"), p.dueReviews(today.plusDays(1)).toSet())
        assertEquals(2 * (2 + Progress.EXAM_PASS_XP), p.totalXp)
    }
}
