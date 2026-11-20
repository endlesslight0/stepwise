package com.uptimeprep.app.engine

import com.uptimeprep.app.content.CourseUnit
import com.uptimeprep.app.content.Exam
import com.uptimeprep.app.content.testStepId
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Track
import kotlin.random.Random

/** One node on a track's path. Lesson steps keep the lesson's id; the unit extras derive theirs from the unit. */
sealed interface PathStep {
    val id: String
    val unit: CourseUnit
}

data class LessonStep(override val unit: CourseUnit, val lesson: Lesson) : PathStep {
    override val id: String get() = lesson.id
}

/** Practice of the unit's own questions, missed ones first. */
data class ReviewStep(override val unit: CourseUnit) : PathStep {
    override val id: String get() = "${unit.id}:review"
}

/** A timed round of the unit's open interview questions. */
data class InterviewStep(override val unit: CourseUnit) : PathStep {
    override val id: String get() = "${unit.id}:interview"
}

/** The unit's timed task in the exam's format (or, in a unit of nothing else, a full mock exam). */
data class TestStep(override val unit: CourseUnit) : PathStep {
    override val id: String get() = testStepId(unit)
    val exam: Exam get() = unit.test!!
}

/** Bonus XP for finishing everything else in the unit. */
data class ChestStep(override val unit: CourseUnit) : PathStep {
    override val id: String get() = "${unit.id}:chest"
}

/**
 * A track's path: each unit's lessons, then a review, a mock interview and a chest. The extras unlock
 * once the unit's lessons are done but never block the next unit, so lesson unlocking is unchanged.
 */
object Path {
    const val INTERVIEW_QUESTIONS = 3

    fun steps(track: Track, disabled: Set<ExerciseKind>): List<PathStep> = track.units.flatMap { unit ->
        when {
            unit.lessons.isEmpty() -> listOfNotNull(unit.test?.let { TestStep(unit) })
            else -> unit.lessons.map { LessonStep(unit, it) } +
                ReviewStep(unit) +
                listOfNotNull(
                    if (unit.test != null) TestStep(unit)
                    else InterviewStep(unit).takeIf { ExerciseKind.Open !in disabled && interviewItems(unit).isNotEmpty() },
                ) +
                ChestStep(unit)
        }
    }

    fun isUnlocked(step: PathStep, track: Track, progress: Progress, steps: List<PathStep>): Boolean {
        val lessonsDone = step.unit.lessons.all { progress.isCompleted(it.id) }
        return when (step) {
            is LessonStep -> progress.isUnlocked(track, step.lesson.id)
            is ReviewStep, is InterviewStep, is TestStep -> lessonsDone
            is ChestStep -> lessonsDone && steps
                .filter { it.unit.id == step.unit.id && (it is ReviewStep || it is InterviewStep || it is TestStep) }
                .all { progress.isCompleted(it.id) }
        }
    }

    /** The first unlocked step not yet done, or null when the whole track is complete. */
    fun current(track: Track, progress: Progress, steps: List<PathStep>): PathStep? =
        steps.firstOrNull { !progress.isCompleted(it.id) && isUnlocked(it, track, progress, steps) }

    /** The unit's questions in the review deck (due or not) first, topped up from the rest of the unit. */
    fun reviewItems(unit: CourseUnit, progress: Progress, disabled: Set<ExerciseKind>, random: Random = Random.Default): List<SessionItem> {
        val items = unit.lessons.flatMap { it.sessionItems() }
        return Practice.queue(items.filter { it.ref in progress.review }, items, disabled, random)
    }

    /** The unit's interview questions: open answers checked by key points (rubric-rated tasks are exam practice). */
    fun interviewItems(unit: CourseUnit): List<SessionItem> =
        unit.lessons.flatMap { it.sessionItems() }.filter { (it.exercise as? OpenAnswer)?.rubric == null && it.exercise is OpenAnswer }.take(INTERVIEW_QUESTIONS)
}
