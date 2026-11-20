package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Choice
import com.uptimeprep.app.content.CourseUnit
import com.uptimeprep.app.content.Exam
import com.uptimeprep.app.content.ExamPart
import com.uptimeprep.app.content.ExamSection
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class PathTest {
    private val today = LocalDate.of(2026, 11, 20)
    private fun choice(q: String) = Choice(q, listOf("a", "b"), 0, "e")
    private fun open(q: String) = OpenAnswer(q, listOf("x", "y", "z"), "m")

    private val u1 = CourseUnit("u1", "Unit 1", "", listOf(
        Lesson("a", "A", listOf(choice("a0"), choice("a1"), open("a2"))),
        Lesson("b", "B", listOf(choice("b0"), open("b1"))),
    ))
    private val u2 = CourseUnit("u2", "Unit 2", "", listOf(Lesson("c", "C", listOf(choice("c0")))))
    private val track = Track("t", "T", "", "#000000", "x", listOf(u1, u2))
    private val steps = Path.steps(track, disabled = emptySet())
    private fun step(id: String) = steps.single { it.id == id }
    private fun done(vararg ids: String) = ids.fold(Progress()) { p, id -> p.completeLesson(id, SessionResult(1, 1.0, emptyList(), emptyList()), today) }

    @Test fun `each unit runs its lessons, then a review, a mock interview and a chest`() {
        assertEquals(
            listOf("a", "b", "u1:review", "u1:interview", "u1:chest", "c", "u2:review", "u2:chest"),
            steps.map { it.id },
        )
    }

    @Test fun `the mock interview is left out when interview questions are switched off`() {
        val ids = Path.steps(track, disabled = setOf(ExerciseKind.Open)).map { it.id }

        assertFalse(ids.any { it.endsWith(":interview") })
    }

    @Test fun `review and mock interview unlock with the unit's lessons and don't block the next unit`() {
        val afterLessons = done("a", "b")

        assertFalse(Path.isUnlocked(step("u1:review"), track, done("a"), steps))
        assertTrue(Path.isUnlocked(step("u1:review"), track, afterLessons, steps))
        assertTrue(Path.isUnlocked(step("u1:interview"), track, afterLessons, steps))
        assertTrue(Path.isUnlocked(step("c"), track, afterLessons, steps))
    }

    @Test fun `the chest opens after the unit's review and mock interview`() {
        assertFalse(Path.isUnlocked(step("u1:chest"), track, done("a", "b", "u1:review"), steps))
        assertTrue(Path.isUnlocked(step("u1:chest"), track, done("a", "b", "u1:review", "u1:interview"), steps))
    }

    @Test fun `the current step is the first unlocked step not yet done`() {
        assertEquals("a", Path.current(track, Progress(), steps)?.id)
        assertEquals("u1:review", Path.current(track, done("a", "b"), steps)?.id)
        assertEquals("c", Path.current(track, done("a", "b", "u1:review", "u1:interview", "u1:chest"), steps)?.id)
    }

    @Test fun `a unit review serves the unit's missed questions first, then tops up from the unit`() {
        val progress = done("a", "b").recordMistakes(listOf("b#0", "c#0"), today)

        val items = Path.reviewItems(u1, progress, disabled = emptySet(), random = Random(1)).map { it.ref }

        assertEquals("b#0", items.first())
        assertEquals(setOf("b#0", "a#0", "a#1"), items.toSet())
    }

    @Test fun `the mock interview asks up to three of the unit's open questions`() {
        val many = CourseUnit("m", "M", "", (1..5).map { Lesson("l$it", "L", listOf(choice("q"), open("o$it"))) })

        assertEquals(listOf("a#2", "b#1"), Path.interviewItems(u1).map { it.ref })
        assertEquals(Path.INTERVIEW_QUESTIONS, Path.interviewItems(many).size)
    }

    private val tested = u1.copy(id = "u3", lessons = listOf(Lesson("d", "D", listOf(choice("d0"))), Lesson("e", "E", listOf(open("e0")))),
        test = Exam("Prüfungsteil", listOf(ExamSection("S", 20, listOf(ExamPart("P", 25, listOf(choice("t0"))))))))
    private val examOnly = CourseUnit("m1", "Modelltest 1", "", emptyList(), test = tested.test)

    @Test fun `a unit with an exam-format test ends with the test instead of a mock interview`() {
        val testSteps = Path.steps(Track("t2", "T", "", "#000000", "x", listOf(tested)), disabled = emptySet())
        assertEquals(listOf("d", "e", "u3:review", "u3:test", "u3:chest"), testSteps.map { it.id })
        val test = testSteps.single { it.id == "u3:test" }
        val track = Track("t2", "T", "", "#000000", "x", listOf(tested))
        assertFalse(Path.isUnlocked(test, track, Progress(), testSteps))
        val lessonsDone = listOf("d", "e").fold(Progress()) { p, id -> p.completeLesson(id, SessionResult(1, 1.0, emptyList(), emptyList()), today) }
        assertTrue(Path.isUnlocked(test, track, lessonsDone, testSteps))
        val chest = testSteps.last()
        assertFalse(Path.isUnlocked(chest, track, lessonsDone.completeLesson("u3:review", SessionResult(1, 1.0, emptyList(), emptyList()), today), testSteps))
    }

    @Test fun `a unit that is only a test, like a Modelltest, is one step and open from the start`() {
        val track = Track("mt", "Modelltest", "", "#000000", "x", listOf(examOnly))
        val testSteps = Path.steps(track, disabled = emptySet())
        assertEquals(listOf("m1:test"), testSteps.map { it.id })
        assertTrue(Path.isUnlocked(testSteps.single(), track, Progress(), testSteps))
        assertEquals("m1:test", Path.current(track, Progress(), testSteps)?.id)
    }

    @Test fun `answers rated by a rubric, like letters and speaking tasks, make no mock interview`() {
        val rubric = com.uptimeprep.app.content.Rubric("R", listOf(com.uptimeprep.app.content.Criterion("K", listOf(com.uptimeprep.app.content.Level("A", 1, ""), com.uptimeprep.app.content.Level("B", 0, "")))))
        val letters = CourseUnit("w", "W", "", listOf(Lesson("w1", "W1", listOf(choice("w0"), open("w1").copy(rubric = "r", grading = rubric)))))
        assertEquals(listOf("w1", "w:review", "w:chest"), Path.steps(Track("tw", "T", "", "#000000", "x", listOf(letters)), emptySet()).map { it.id })
    }
}
