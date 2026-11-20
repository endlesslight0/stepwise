package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Build
import com.uptimeprep.app.content.Categorize
import com.uptimeprep.app.content.Choice
import com.uptimeprep.app.content.Exercise
import com.uptimeprep.app.content.Fill
import com.uptimeprep.app.content.Match
import com.uptimeprep.app.content.MultiChoice
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Order
import com.uptimeprep.app.content.Passage
import kotlin.math.ceil

object AnswerChecker {
    /** Share of an open answer's key points that must be covered to pass. */
    const val OPEN_PASS_RATIO = 0.6

    fun check(exercise: Exercise, response: Response): Boolean = when (exercise) {
        is Choice -> response is Response.Picked && response.index == exercise.answer
        is Fill -> response is Response.Picked && response.index == exercise.answer
        is MultiChoice -> response is Response.PickedMany && response.indices == exercise.answers.toSet()
        is Build -> response is Response.Sequence &&
            (response.tokens == exercise.answer || response.tokens in exercise.alternatives)
        is Order -> response is Response.Sequence && response.tokens == exercise.items
        is Match -> response is Response.Paired &&
            response.pairs.size == exercise.pairs.size && response.pairs.all { (l, r) -> l == r }
        is Categorize -> response is Response.Categorized &&
            response.categories == exercise.items.map { it.category }
        is OpenAnswer -> when (val rubric = exercise.grading) {
            null -> response is Response.Covered && response.keyPoints.size >= requiredKeyPoints(exercise)
            else -> response is Response.Rated && Rubrics.passed(rubric, response)
        }
        is Passage -> questionsRight(exercise, response) == exercise.questions.size
    }

    /** How many of [passage]'s questions [response] answers correctly. */
    fun questionsRight(passage: Passage, response: Response): Int =
        if (response !is Response.Answers) 0
        else passage.questions.withIndex().count { (i, q) -> response.picks.getOrNull(i) == q.answer }

    fun requiredKeyPoints(open: OpenAnswer): Int = ceil(open.keyPoints.size * OPEN_PASS_RATIO).toInt()
}
