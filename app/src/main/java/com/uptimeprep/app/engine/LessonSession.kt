package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Exercise
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.exerciseRef
import com.uptimeprep.app.content.kind

data class SessionItem(val ref: String, val exercise: Exercise)

fun Lesson.sessionItems(): List<SessionItem> = exercises.mapIndexed { i, ex -> SessionItem(exerciseRef(id, i), ex) }

fun List<SessionItem>.withoutKinds(disabled: Set<ExerciseKind>): List<SessionItem> = filter { it.exercise.kind !in disabled }

/** The exercises a lesson plays with [disabled] kinds left out; in full if that would leave none. */
fun Lesson.playableItems(disabled: Set<ExerciseKind>): List<SessionItem> = sessionItems().let { all -> all.withoutKinds(disabled).ifEmpty { all } }

data class Feedback(val correct: Boolean, val item: SessionItem)

enum class SessionStatus { InProgress, Completed, OutOfHearts }

data class SessionResult(
    val xp: Int,
    /** Cleared exercises / attempts. */
    val accuracy: Double,
    /** Refs answered correctly on the first attempt, in play order. */
    val firstTryCorrect: List<String>,
    /** Refs missed at least once, in the order they were first missed. */
    val mistakes: List<String>,
)

/**
 * One play-through of a lesson or review. Immutable: every action returns a new session.
 * Flow per exercise: [submit] (sets [feedback]) then [advance]. A missed exercise costs a
 * heart and is re-queued at the end, so a session completes only once everything is cleared.
 */
data class LessonSession(
    private val queue: List<SessionItem>,
    private val total: Int,
    private val attempts: Int,
    private val mistakes: List<String>,
    private val firstTryCorrect: List<String>,
    private val startHearts: Int?,
    /** Hearts left, or null when hearts are disabled. */
    val hearts: Int?,
    /** Set between [submit] and [advance]. */
    val feedback: Feedback?,
) {
    val current: SessionItem? get() = queue.firstOrNull()

    val status: SessionStatus get() = when {
        hearts != null && hearts <= 0 && feedback == null -> SessionStatus.OutOfHearts
        queue.isEmpty() -> SessionStatus.Completed
        else -> SessionStatus.InProgress
    }

    /** Identifies the exercise attempt on screen; unchanged between [submit] and [advance]. */
    val turn: Int get() = attempts - if (feedback != null) 1 else 0

    val heartsSpent: Int get() = if (startHearts == null || hearts == null) 0 else startHearts - hearts

    val progress: Float get() = if (total == 0) 1f else (total - queue.size).toFloat() / total

    fun submit(response: Response): LessonSession {
        val item = checkNotNull(current) { "No exercise to answer" }
        check(feedback == null) { "Advance before answering again" }
        val correct = AnswerChecker.check(item.exercise, response)
        return copy(
            attempts = attempts + 1,
            feedback = Feedback(correct, item),
            mistakes = if (!correct && item.ref !in mistakes) mistakes + item.ref else mistakes,
            firstTryCorrect = if (correct && item.ref !in mistakes) firstTryCorrect + item.ref else firstTryCorrect,
            hearts = if (!correct && hearts != null) hearts - 1 else hearts,
        )
    }

    fun advance(): LessonSession {
        val fb = feedback ?: return this
        val rest = queue.drop(1)
        return copy(queue = if (fb.correct) rest else rest + fb.item, feedback = null)
    }

    fun result(): SessionResult = SessionResult(
        xp = total + if (mistakes.isEmpty()) PERFECT_BONUS_XP else 0,
        accuracy = if (attempts == 0) 0.0 else (total - queue.size).toDouble() / attempts,
        firstTryCorrect = firstTryCorrect,
        mistakes = mistakes,
    )

    companion object {
        const val PERFECT_BONUS_XP = 5

        fun start(items: List<SessionItem>, hearts: Int?) = LessonSession(
            queue = items, total = items.size, attempts = 0,
            mistakes = emptyList(), firstTryCorrect = emptyList(),
            startHearts = hearts, hearts = hearts, feedback = null,
        )
    }
}
