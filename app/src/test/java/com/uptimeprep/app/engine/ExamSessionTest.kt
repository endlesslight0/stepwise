package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Choice
import com.uptimeprep.app.content.Criterion
import com.uptimeprep.app.content.Exam
import com.uptimeprep.app.content.ExamPart
import com.uptimeprep.app.content.ExamSection
import com.uptimeprep.app.content.Level
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Passage
import com.uptimeprep.app.content.PassageQuestion
import com.uptimeprep.app.content.Rubric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamSessionTest {
    private fun passage(questions: Int) = Passage("p", "t", options = listOf("a", "b"), questions = List(questions) { PassageQuestion("$it", answer = 0) }, explain = "e")
    private fun picks(right: Int, of: Int) = Response.Answers(List(of) { if (it < right) 0 else 1 })
    private val letter = OpenAnswer(
        "Schreiben Sie.", listOf("a", "b", "c", "d"), "m",
        grading = Rubric("Schreiben", List(3) { Criterion("K$it", listOf(Level("A", 5, ""), Level("B", 3, ""), Level("C", 1, ""), Level("D", 0, ""))) }, multiplier = 3),
    )

    private val exam = Exam("Modelltest", listOf(
        ExamSection("Lesen", minutes = 90, parts = listOf(
            ExamPart("Teil 1", points = 25, exercises = listOf(passage(5))),
            ExamPart("Teil 3", points = 25, exercises = listOf(passage(10))),
        )),
        ExamSection("Schreiben", minutes = 30, parts = listOf(ExamPart("E-Mail", points = 45, exercises = listOf(letter)))),
    ))

    @Test fun `answers move through the parts and sections in order`() {
        var s = ExamSession.start(exam, "m1:test")
        assertEquals(Triple(0, 0, "m1:test#0"), Triple(s.section, s.part, s.current?.ref))
        s = s.answer(picks(5, 5))
        assertEquals(Triple(0, 1, "m1:test#1"), Triple(s.section, s.part, s.current?.ref))
        s = s.answer(picks(10, 10))
        assertEquals(Triple(1, 0, "m1:test#2"), Triple(s.section, s.part, s.current?.ref))
        s = s.answer(Response.Rated(listOf(0, 0, 0), emptySet()))
        assertTrue(s.finished)
    }

    @Test fun `parts are scored in exam points, to the half point`() {
        val result = ExamSession.start(exam, "m1:test")
            .answer(picks(4, 5)).answer(picks(7, 10)).answer(Response.Rated(listOf(1, 1, 1), emptySet()))
            .result()

        assertEquals(listOf(20.0, 17.5), result.sections[0].parts.map { it.points })
        assertEquals(27.0, result.sections[1].points, 0.0)
        assertEquals(64.5, result.points, 0.0)
        assertEquals(95.0, result.max, 0.0)
    }

    @Test fun `each section must reach its pass mark`() {
        val passedBoth = ExamSession.start(exam, "m1:test")
            .answer(picks(3, 5)).answer(picks(6, 10)).answer(Response.Rated(listOf(1, 1, 1), emptySet())).result()
        assertEquals(listOf(true, true), passedBoth.sections.map { it.passed }) // 15 + 15 = 30 of 50; 27 of 45
        assertTrue(passedBoth.passed)

        val failedWriting = ExamSession.start(exam, "m1:test")
            .answer(picks(5, 5)).answer(picks(10, 10)).answer(Response.Rated(listOf(2, 1, 1), emptySet())).result()
        assertEquals(listOf(true, false), failedWriting.sections.map { it.passed })
        assertFalse(failedWriting.passed)
    }

    @Test fun `when a section's time runs out, its unanswered tasks score nothing and count as mistakes`() {
        val s = ExamSession.start(exam, "m1:test").answer(picks(5, 5)).endSection()

        assertEquals(1, s.section)
        val result = s.answer(Response.Rated(listOf(0, 0, 0), emptySet())).result()
        assertEquals(listOf(25.0, 0.0), result.sections[0].parts.map { it.points })
        assertEquals(listOf("m1:test#1"), result.mistakes)
        assertEquals(listOf("m1:test#0", "m1:test#2"), result.correct)
    }

    @Test fun `a task with a single right answer scores all or nothing`() {
        val quiz = Exam("Quiz", listOf(ExamSection("S", 10, listOf(ExamPart("P", 10, List(4) { Choice("q$it", listOf("a", "b"), 0, "e") })))))
        val result = ExamSession.start(quiz, "q:test")
            .answer(Response.Picked(0)).answer(Response.Picked(1)).answer(Response.Picked(0)).answer(Response.Picked(0)).result()

        assertEquals(7.5, result.points, 0.0)
    }

    @Test fun `a skipped task is left unanswered`() {
        val result = ExamSession.start(exam, "m1:test").skip().answer(picks(10, 10)).answer(Response.Rated(listOf(0, 0, 0), emptySet())).result()

        assertEquals(listOf(0.0, 25.0), result.sections[0].parts.map { it.points })
        assertEquals(listOf("m1:test#0"), result.mistakes)
    }

    @Test fun `an exam with an overall pass mark passes on its total, like telc's written exam`() {
        val written = exam.copy(passPercent = 60, sections = exam.sections.map { it.copy(passPercent = null) })
        val result = ExamSession.start(written, "m1:test")
            .answer(picks(5, 5)).answer(picks(10, 10)).answer(Response.Rated(listOf(2, 2, 2), emptySet())).result()

        assertEquals(listOf(true, true), result.sections.map { it.passed }) // no section mark of their own
        assertTrue(result.passed) // 50 + 9 = 59 of 95 ≥ 57
        val weak = ExamSession.start(written, "m1:test").answer(picks(2, 5)).answer(picks(4, 10)).answer(Response.Rated(listOf(1, 1, 1), emptySet())).result()
        assertFalse(weak.passed) // 10 + 10 + 27 = 47 of 95
    }

    @Test fun `when time runs out, the task on screen keeps what was answered so far`() {
        val s = ExamSession.start(exam, "m1:test").timeUp("m1:test#0", Response.Answers(listOf(0, 0, 0, -1, -1)))

        assertEquals(1, s.section)
        assertEquals(15.0, s.result().sections[0].parts[0].points, 0.0) // 3 of 5 questions
    }

    @Test fun `written answers are collected during the exam and rated after it, off the clock`() {
        val written = ExamSession.start(exam, "m1:test").answer(picks(5, 5)).answer(picks(10, 10)).answer(Response.Written("Liebe Frau Roth, …"))

        assertTrue(written.finished)
        assertEquals(listOf("m1:test#2"), written.toRate.map { it.ref })
        assertEquals(0.0, written.result().sections[1].points, 0.0) // not rated yet

        val rated = written.rate("m1:test#2", Response.Rated(listOf(1, 1, 1), emptySet()))
        assertEquals(emptyList<SessionItem>(), rated.toRate)
        assertEquals(27.0, rated.result().sections[1].points, 0.0)
    }

    @Test fun `a blank written answer is not waiting for a rating`() {
        val s = ExamSession.start(exam, "m1:test").answer(picks(5, 5)).answer(picks(10, 10)).answer(Response.Written("  "))
        assertEquals(emptyList<SessionItem>(), s.toRate)
    }

    @Test fun `a draft left over from the previous task is not filed under the next one`() {
        // Next was tapped just before the deadline: the screen's last draft still belongs to task #0.
        val s = ExamSession.start(exam, "m1:test").answer(picks(5, 5)).timeUp("m1:test#0", Response.Answers(List(5) { 0 }))

        assertEquals(1, s.section)
        assertEquals(listOf(25.0, 0.0), s.result().sections[0].parts.map { it.points })
    }

    @Test fun `leaving the rating step keeps the exam, with unrated answers at zero`() {
        val s = ExamSession.start(exam, "m1:test").answer(picks(5, 5)).answer(picks(10, 10)).answer(Response.Written("Liebe …"))
            .leaveAllUnrated()

        assertEquals(emptyList<SessionItem>(), s.toRate)
        assertEquals(listOf(50.0, 0.0), s.result().sections.map { it.points })
        assertEquals(listOf("m1:test#2"), s.result().mistakes)
    }
}
