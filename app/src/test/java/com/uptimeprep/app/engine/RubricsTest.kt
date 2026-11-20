package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Criterion
import com.uptimeprep.app.content.Level
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Rubric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RubricsTest {
    private fun abcd(vararg points: Int) = points.mapIndexed { i, p -> Level("ABCD"[i].toString(), p, "") }

    /** telc Deutsch B1, Schriftlicher Ausdruck. */
    private val writing = Rubric(
        title = "Schreiben",
        criteria = listOf(
            Criterion("Berücksichtigung der Leitpunkte", abcd(5, 3, 1, 0), fromKeyPoints = true),
            Criterion("Kommunikative Gestaltung", abcd(5, 3, 1, 0)),
            Criterion("Formale Richtigkeit", abcd(5, 3, 1, 0)),
        ),
        bonuses = listOf("Sprachliche Vielfalt", "Umfang"),
        zeroIfLowest = listOf(0, 2),
        multiplier = 3,
    )

    private fun points(vararg levels: Int, bonuses: Set<Int> = emptySet()) =
        Rubrics.points(writing, Response.Rated(levels.toList(), bonuses))

    @Test fun `criterion points are summed and weighted`() {
        assertEquals(45, writing.maxPoints)
        assertEquals(45, points(0, 0, 0))
        assertEquals(39, points(0, 1, 0)) // A B A = 13 × 3
        assertEquals(27, points(1, 1, 1))
    }

    @Test fun `bonus points count only when nothing is rated C or worse, and not on top of full marks`() {
        assertEquals(45, points(0, 1, 0, bonuses = setOf(0, 1))) // (13 + 2) × 3
        assertEquals(45, points(0, 0, 0, bonuses = setOf(0, 1)))
        assertEquals(33, points(0, 2, 0, bonuses = setOf(0, 1))) // a C: no bonus, 11 × 3
    }

    @Test fun `the lowest level in content or accuracy scores the whole text zero`() {
        assertEquals(0, points(3, 0, 0))
        assertEquals(0, points(0, 0, 3))
        assertEquals(30, points(0, 3, 0)) // D in communication alone doesn't
    }

    @Test fun `an answer passes at 60 percent of the maximum`() {
        assertTrue(Rubrics.passed(writing, Response.Rated(listOf(1, 1, 1), emptySet()))) // 27 of 45
        assertFalse(Rubrics.passed(writing, Response.Rated(listOf(2, 1, 1), emptySet()))) // 21
    }

    @Test fun `a key-point criterion's level follows how many key points are missing`() {
        val content = writing.criteria[0]
        assertEquals(listOf(0, 1, 2, 3, 3), (4 downTo 0).map { Rubrics.levelFromKeyPoints(content, covered = it, total = 4) })
    }

    @Test fun `an open answer with a rubric is checked by its points`() {
        val task = OpenAnswer("Schreiben Sie eine E-Mail.", listOf("a", "b", "c", "d"), "Liebe Anna, …", grading = writing)
        assertTrue(AnswerChecker.check(task, Response.Rated(listOf(1, 1, 1), emptySet())))
        assertFalse(AnswerChecker.check(task, Response.Rated(listOf(2, 2, 1), emptySet())))
        assertFalse(AnswerChecker.check(task, Response.Covered(setOf(0, 1, 2, 3))))
    }
}
