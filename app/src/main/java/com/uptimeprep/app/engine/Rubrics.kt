package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Criterion
import com.uptimeprep.app.content.Rubric

/** Scores answers rated against a [Rubric]: level per criterion, bonuses, weighting, pass mark. */
object Rubrics {
    fun points(rubric: Rubric, rating: Response.Rated): Int {
        val levels = rubric.criteria.indices.map { rating.levels.getOrElse(it) { rubric.criteria[it].levels.lastIndex } }
        if (rubric.zeroIfLowest.any { i -> levels[i] == rubric.criteria[i].levels.lastIndex }) return 0
        val sum = rubric.criteria.indices.sumOf { i -> rubric.criteria[i].levels[levels[i]].points }
        val allBest = levels.all { it == 0 }
        val bonus = if (!allBest && levels.all { it <= 1 }) rating.bonuses.count { it in rubric.bonuses.indices } else 0
        return ((sum + bonus) * rubric.multiplier).coerceAtMost(rubric.maxPoints)
    }

    fun passed(rubric: Rubric, rating: Response.Rated): Boolean = points(rubric, rating) * 100 >= rubric.maxPoints * rubric.passPercent

    /** The level of a [Criterion.fromKeyPoints] criterion: one level down per key point missed. */
    fun levelFromKeyPoints(criterion: Criterion, covered: Int, total: Int): Int =
        (total - covered).coerceIn(0, criterion.levels.lastIndex)
}
