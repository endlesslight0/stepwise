package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Choice
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.OpenAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LessonSessionTest {
    private fun q(n: Int) = SessionItem("l1#$n", Choice("Q$n", listOf("right", "wrong"), 0, "why"))
    private val right = Response.Picked(0)
    private val wrong = Response.Picked(1)

    @Test fun `answering everything right completes the session with a perfect bonus`() {
        var s = LessonSession.start(listOf(q(0), q(1), q(2)), hearts = 5)
        repeat(3) { s = s.submit(right).advance() }

        assertEquals(SessionStatus.Completed, s.status)
        val result = s.result()
        assertEquals(3 + LessonSession.PERFECT_BONUS_XP, result.xp)
        assertEquals(1.0, result.accuracy, 0.0)
        assertEquals(listOf("l1#0", "l1#1", "l1#2"), result.firstTryCorrect)
        assertEquals(emptyList<String>(), result.mistakes)
    }

    @Test fun `submitting shows feedback before advancing`() {
        val s = LessonSession.start(listOf(q(0), q(1)), hearts = 5).submit(wrong)

        assertEquals(Feedback(correct = false, item = q(0)), s.feedback)
        assertEquals(q(0), s.current)
        assertNull(s.advance().feedback)
    }

    @Test fun `a missed exercise costs a heart and comes back at the end`() {
        var s = LessonSession.start(listOf(q(0), q(1)), hearts = 5)
        s = s.submit(wrong).advance()

        assertEquals(4, s.hearts)
        assertEquals(q(1), s.current)
        s = s.submit(right).advance()
        assertEquals(q(0), s.current)
        s = s.submit(right).advance()

        assertEquals(SessionStatus.Completed, s.status)
        val result = s.result()
        assertEquals(2, result.xp)
        assertEquals(2.0 / 3.0, result.accuracy, 1e-9)
        assertEquals(listOf("l1#0"), result.mistakes)
        assertEquals(listOf("l1#1"), result.firstTryCorrect)
    }

    @Test fun `progress counts cleared exercises`() {
        val s = LessonSession.start(listOf(q(0), q(1), q(2), q(3)), hearts = 5).submit(right).advance()
        assertEquals(0.25f, s.progress, 0f)
    }

    @Test fun `running out of hearts ends the session`() {
        var s = LessonSession.start(listOf(q(0), q(1)), hearts = 2)
        s = s.submit(wrong).advance()
        s = s.submit(wrong).advance()

        assertEquals(SessionStatus.OutOfHearts, s.status)
        assertEquals(0, s.hearts)
    }

    @Test fun `without hearts mistakes never end the session`() {
        var s = LessonSession.start(listOf(q(0)), hearts = null)
        repeat(10) { s = s.submit(wrong).advance() }

        assertEquals(SessionStatus.InProgress, s.status)
        assertNull(s.hearts)
    }

    @Test fun `turn identifies each attempt and stays stable while feedback is shown`() {
        val s0 = LessonSession.start(listOf(q(0), q(1)), hearts = 5)
        val shown = s0.submit(wrong)

        assertEquals(s0.turn, shown.turn)
        val next = shown.advance()
        assertEquals(s0.turn + 1, next.turn)
    }

    @Test fun `hearts spent counts every miss, and nothing when hearts are off`() {
        var s = LessonSession.start(listOf(q(0), q(1)), hearts = 5)
        s = s.submit(wrong).advance().submit(wrong).advance()
        assertEquals(2, s.heartsSpent)

        assertEquals(0, LessonSession.start(listOf(q(0)), hearts = null).submit(wrong).advance().heartsSpent)
    }

    @Test fun `mistakes so far are available before the session ends`() {
        val s = LessonSession.start(listOf(q(0), q(1)), hearts = 5).submit(wrong).advance()
        assertEquals(listOf("l1#0"), s.result().mistakes)
    }

    private val mixed = Lesson(
        "l2", "Mixed",
        listOf(Choice("C", listOf("a", "b"), 0, "e"), OpenAnswer("O", listOf("x"), "m"), Choice("C2", listOf("a", "b"), 1, "e")),
    )

    @Test fun `a lesson plays only exercises of enabled kinds, keeping their refs`() {
        val items = mixed.playableItems(disabled = setOf(ExerciseKind.Open))

        assertEquals(listOf("l2#0", "l2#2"), items.map { it.ref })
    }

    @Test fun `a lesson with no exercise of an enabled kind plays in full`() {
        val items = mixed.playableItems(disabled = setOf(ExerciseKind.Choice, ExerciseKind.Open))

        assertEquals(listOf("l2#0", "l2#1", "l2#2"), items.map { it.ref })
    }
}
