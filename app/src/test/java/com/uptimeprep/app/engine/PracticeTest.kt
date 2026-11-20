package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Choice
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.Fill
import com.uptimeprep.app.content.OpenAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PracticeTest {
    private fun choice(ref: String) = SessionItem(ref, Choice(ref, listOf("a", "b"), 0, "e"))
    private fun open(ref: String) = SessionItem(ref, OpenAnswer(ref, listOf("x", "y", "z"), "m"))

    @Test fun `due cards come first and the rest is topped up from the pool`() {
        val due = (1..3).map { choice("due#$it") }
        val pool = (1..20).map { choice("pool#$it") }

        val queue = Practice.queue(due, pool, random = Random(1))

        assertEquals(Practice.SIZE, queue.size)
        assertEquals(due.toSet(), queue.take(3).toSet())
        assertTrue(queue.drop(3).all { it.ref.startsWith("pool#") })
    }

    @Test fun `top-up skips open answers and cards already due`() {
        val due = listOf(choice("a#1"))
        val pool = listOf(choice("a#1"), open("a#2"), choice("a#3"))

        assertEquals(listOf("a#1", "a#3"), Practice.queue(due, pool, random = Random(1)).map { it.ref })
    }

    @Test fun `at most SIZE due cards are served at once`() {
        val due = (1..25).map { choice("due#$it") }
        assertEquals(Practice.SIZE, Practice.queue(due, emptyList(), random = Random(1)).size)
    }

    @Test fun `disabled kinds are left out of due cards and top-up`() {
        val fill = SessionItem("f#1", Fill("___", listOf("a", "b"), 0, "e"))
        val due = listOf(fill, choice("c#1"))
        val pool = listOf(SessionItem("f#2", Fill("___", listOf("a", "b"), 0, "e")), choice("c#2"))

        val queue = Practice.queue(due, pool, disabled = setOf(ExerciseKind.Fill), random = Random(1))

        assertEquals(listOf("c#1", "c#2"), queue.map { it.ref })
    }

    @Test fun `an exercise reachable from two completed lessons is served once`() {
        val pool = listOf(choice("a#1"), choice("a#1"), choice("a#2"))

        assertEquals(listOf("a#1", "a#2"), Practice.queue(emptyList(), pool, random = Random(1)).map { it.ref }.sorted())
    }

    private val today = java.time.LocalDate.of(2026, 11, 20)
    private fun course(id: String) = com.uptimeprep.app.content.Course(
        id, id, "", "#000000", "",
        tracks = listOf(com.uptimeprep.app.content.Track("$id-t", "", "", "#000000", "", listOf(
            com.uptimeprep.app.content.CourseUnit("$id-u", "", "", listOf(
                com.uptimeprep.app.content.Lesson("$id-l1", "", List(4) { Choice("$id q$it", listOf("a", "b"), 0, "e") }),
                com.uptimeprep.app.content.Lesson("$id-l2", "", List(4) { Choice("$id r$it", listOf("a", "b"), 0, "e") }),
            )),
        ))),
    )

    @Test fun `practice and the review deck belong to the current course`() {
        val devops = course("devops")
        val german = course("telc")
        val done = SessionResult(1, 1.0, emptyList(), emptyList())
        val progress = Progress()
            .completeLesson("devops-l1", done, today).completeLesson("telc-l1", done, today)
            .recordMistakes(listOf("devops-l2#0", "telc-l2#1", "telc-l2#2"), today)

        assertEquals(listOf("telc-l2#1", "telc-l2#2"), Practice.due(german, progress, today).map { it.ref }.sorted())
        assertEquals(2, Practice.deckSize(german, progress))
        assertEquals(1, Practice.deckSize(devops, progress))
        val session = Practice.forCourse(german, progress, today, random = Random(1))
        assertTrue(session.all { it.ref.startsWith("telc-") })
        assertEquals(setOf("telc-l2#1", "telc-l2#2"), session.take(2).map { it.ref }.toSet())
    }
}
