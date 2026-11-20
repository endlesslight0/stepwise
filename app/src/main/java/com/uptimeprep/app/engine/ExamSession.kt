package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Exam
import com.uptimeprep.app.content.ExamPart
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Passage
import kotlin.math.roundToInt

data class PartScore(val title: String, val points: Double, val max: Double)

data class SectionScore(val title: String, val parts: List<PartScore>, val passPercent: Int?) {
    val points: Double get() = parts.sumOf { it.points }
    val max: Double get() = parts.sumOf { it.max }
    val passed: Boolean get() = passPercent == null || points * 100 >= max * passPercent
}

data class ExamResult(
    val sections: List<SectionScore>,
    /** Refs of tasks answered fully right. */
    val correct: List<String>,
    /** Refs of tasks answered wrong or not at all. */
    val mistakes: List<String>,
    /** The whole exam's pass mark, if it has one. */
    val passPercent: Int? = null,
) {
    val points: Double get() = sections.sumOf { it.points }
    val max: Double get() = sections.sumOf { it.max }
    /** Every section with a pass mark has to reach it, and so does the total when the exam has one. */
    val passed: Boolean get() = sections.all { it.passed } && (passPercent == null || points * 100 >= max * passPercent)
}

/**
 * One run of a timed [Exam]: tasks are answered in order without feedback or second tries, and a
 * section ends early when its time runs out. Immutable; every action returns a new session.
 */
data class ExamSession(
    val exam: Exam,
    val stepId: String,
    val section: Int,
    val part: Int,
    private val index: Int,
    private val answers: Map<String, Response>,
) {
    /** Items per section, per part, with refs numbered across the whole exam. */
    private val items: List<List<List<SessionItem>>> by lazy {
        var n = 0
        exam.sections.map { s -> s.parts.map { p -> p.exercises.map { SessionItem("$stepId#${n++}", it) } } }
    }

    val finished: Boolean get() = section >= exam.sections.size

    val current: SessionItem? get() = if (finished) null else items[section][part][index]

    /** Share of the exam's tasks behind the learner. */
    val progress: Float get() {
        val all = items.flatten().flatten()
        val done = if (finished) all.size else all.indexOf(current)
        return done.toFloat() / all.size.coerceAtLeast(1)
    }

    fun answer(response: Response): ExamSession {
        val item = current ?: return this
        return copy(answers = answers + (item.ref to response)).next()
    }

    /**
     * Time is up: the task on screen keeps what was answered so far ([draft], made for task [ref]), and the
     * section ends. A draft for another task (the screen hadn't caught up yet) is ignored.
     */
    fun timeUp(ref: String, draft: Response?): ExamSession {
        val item = current ?: return this
        val kept = if (draft != null && ref == item.ref) copy(answers = answers + (item.ref to draft)) else this
        return kept.endSection()
    }

    /** Ends the rating step: whatever is still waiting for a rating scores nothing. */
    fun leaveAllUnrated(): ExamSession = toRate.fold(this) { s, item -> s.leaveUnrated(item.ref) }

    /** Written and spoken answers handed in, waiting to be rated (as telc's examiners do, after the exam). */
    val toRate: List<SessionItem> get() = items.flatten().flatten().filter { (answers[it.ref] as? Response.Written)?.text?.isNotBlank() == true }

    fun rate(ref: String, rating: Response.Rated): ExamSession = copy(answers = answers + (ref to rating))

    /** The learner chose not to rate [ref]: it scores nothing. */
    fun leaveUnrated(ref: String): ExamSession = copy(answers = answers - ref)

    /** The text handed in for [ref], if any. */
    fun writtenText(ref: String): String? = (answers[ref] as? Response.Written)?.text

    /** Moves on, leaving the current task unanswered. */
    fun skip(): ExamSession = if (finished) this else next()

    /** The section's time is up: whatever is unanswered stays unanswered. */
    fun endSection(): ExamSession = if (finished) this else copy(section = section + 1, part = 0, index = 0)

    private fun next(): ExamSession = when {
        index + 1 < items[section][part].size -> copy(index = index + 1)
        part + 1 < items[section].size -> copy(part = part + 1, index = 0)
        else -> endSection()
    }

    fun result(): ExamResult {
        val scored = items.flatten().flatten().map { it to answers[it.ref] }
        return ExamResult(
            sections = exam.sections.mapIndexed { s, section ->
                SectionScore(section.title, section.parts.mapIndexed { p, part -> score(part, items[s][p]) }, section.passPercent)
            },
            correct = scored.filter { (item, r) -> r != null && AnswerChecker.check(item.exercise, r) }.map { it.first.ref },
            mistakes = scored.filter { (item, r) -> r == null || !AnswerChecker.check(item.exercise, r) }.map { it.first.ref },
            passPercent = exam.passPercent,
        )
    }

    /** A part's points: its share of everything its tasks could earn, rounded to the half point. */
    private fun score(part: ExamPart, partItems: List<SessionItem>): PartScore {
        var earned = 0.0
        var max = 0.0
        for (item in partItems) {
            val (e, m) = earned(item, answers[item.ref])
            earned += e
            max += m
        }
        val points = if (max == 0.0) 0.0 else (part.points * earned / max * 2).roundToInt() / 2.0
        return PartScore(part.title, points, part.points.toDouble())
    }

    /** What one task earned and could earn: per question, per rubric point, or all or nothing. */
    private fun earned(item: SessionItem, response: Response?): Pair<Double, Double> {
        val ex = item.exercise
        val grading = (ex as? OpenAnswer)?.grading
        return when {
            ex is Passage -> (response?.let { AnswerChecker.questionsRight(ex, it) } ?: 0).toDouble() to ex.questions.size.toDouble()
            grading != null -> ((response as? Response.Rated)?.let { Rubrics.points(grading, it) } ?: 0).toDouble() to grading.maxPoints.toDouble()
            else -> (if (response != null && AnswerChecker.check(ex, response)) 1.0 else 0.0) to 1.0
        }
    }

    companion object {
        fun start(exam: Exam, stepId: String) = ExamSession(exam, stepId, section = 0, part = 0, index = 0, answers = emptyMap())
    }
}
