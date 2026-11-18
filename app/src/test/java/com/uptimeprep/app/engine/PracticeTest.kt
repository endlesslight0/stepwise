package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Choice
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

        val queue = Practice.queue(due, pool, Random(1))

        assertEquals(Practice.SIZE, queue.size)
        assertEquals(due.toSet(), queue.take(3).toSet())
        assertTrue(queue.drop(3).all { it.ref.startsWith("pool#") })
    }

    @Test fun `top-up skips open answers and cards already due`() {
        val due = listOf(choice("a#1"))
        val pool = listOf(choice("a#1"), open("a#2"), choice("a#3"))

        assertEquals(listOf("a#1", "a#3"), Practice.queue(due, pool, Random(1)).map { it.ref })
    }

    @Test fun `at most SIZE due cards are served at once`() {
        val due = (1..25).map { choice("due#$it") }
        assertEquals(Practice.SIZE, Practice.queue(due, emptyList(), Random(1)).size)
    }
}
