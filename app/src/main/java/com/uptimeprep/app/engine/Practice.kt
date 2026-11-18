package com.uptimeprep.app.engine

import com.uptimeprep.app.content.OpenAnswer
import kotlin.random.Random

/** Builds practice (review) sessions: due review cards first, topped up from completed lessons. */
object Practice {
    const val SIZE = 10

    /**
     * [due] are exercises whose review cards are due; [pool] is every exercise of completed
     * lessons. Open answers are left out of the top-up because they're slow to re-answer.
     */
    fun queue(due: List<SessionItem>, pool: List<SessionItem>, random: Random = Random.Default): List<SessionItem> {
        val picked = due.shuffled(random).take(SIZE)
        val pickedRefs = picked.map { it.ref }.toSet()
        val topUp = pool
            .filter { it.ref !in pickedRefs && it.exercise !is OpenAnswer }
            .shuffled(random)
            .take(SIZE - picked.size)
        return picked + topUp
    }
}
