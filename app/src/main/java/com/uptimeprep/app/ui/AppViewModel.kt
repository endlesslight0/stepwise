package com.uptimeprep.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.uptimeprep.app.ai.AnswerFeedback
import com.uptimeprep.app.ai.Coach
import com.uptimeprep.app.ai.RubricFeedback
import com.uptimeprep.app.ai.StoryFeedback
import com.uptimeprep.app.content.BehavioralQuestion
import com.uptimeprep.app.content.Course
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.data.AppStore
import com.uptimeprep.app.data.ContentRepository
import com.uptimeprep.app.data.SavedState
import com.uptimeprep.app.data.Secrets
import com.uptimeprep.app.data.Settings
import com.uptimeprep.app.data.Story
import com.uptimeprep.app.engine.LessonSession
import com.uptimeprep.app.engine.Practice
import com.uptimeprep.app.engine.Progress
import com.uptimeprep.app.engine.Response
import com.uptimeprep.app.content.Track
import com.uptimeprep.app.engine.ChestStep
import com.uptimeprep.app.engine.ExamAttempt
import com.uptimeprep.app.engine.ExamResult
import com.uptimeprep.app.engine.ExamSession
import com.uptimeprep.app.engine.TestStep
import com.uptimeprep.app.engine.InterviewStep
import com.uptimeprep.app.engine.Path
import com.uptimeprep.app.engine.PathStep
import com.uptimeprep.app.engine.ReviewStep
import com.uptimeprep.app.engine.SessionItem
import com.uptimeprep.app.engine.SessionStatus
import com.uptimeprep.app.engine.playableItems
import com.uptimeprep.app.engine.sessionItems
import com.uptimeprep.app.engine.withoutKinds
import com.uptimeprep.app.reminder.Reminders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

sealed interface Screen {
    data object Learn : Screen
    data object Stories : Screen
    data object Profile : Screen
    data object Session : Screen
    data class SessionDone(val summary: SessionSummary) : Screen
    data class StoryEditor(val storyId: String?) : Screen
    data class Drill(val question: BehavioralQuestion) : Screen
    data object Settings : Screen
    data object Exam : Screen
    /** After a test's last section: rating the written and spoken answers, off the clock. */
    data object ExamRating : Screen
    data class ExamDone(val summary: ExamSummary) : Screen
}

enum class SessionKind { Lesson, Review, Interview }

data class ActiveSession(
    val kind: SessionKind,
    val title: String,
    /** The path step this session completes (a lesson, unit review or mock interview); null for free practice. */
    val stepId: String?,
    val session: LessonSession,
)

data class SessionSummary(
    val kind: SessionKind,
    val title: String,
    val xp: Int,
    val accuracy: Double,
    val perfect: Boolean,
    val outOfHearts: Boolean,
    val streak: Int,
    val todayXp: Int,
    val dailyGoal: Int,
    val goalJustReached: Boolean,
    val mistakes: Int,
)

/** A timed test in progress; the current section's clock started at [sectionStartedAt]. */
data class ActiveExam(val title: String, val session: ExamSession, val sectionStartedAt: Long)

data class ExamSummary(val title: String, val result: ExamResult, val xp: Int, val streak: Int)

data class UiState(
    val loaded: Boolean = false,
    val saved: SavedState = SavedState(),
    val apiKey: String = "",
    val backStack: List<Screen> = listOf(Screen.Learn),
    val active: ActiveSession? = null,
    val exam: ActiveExam? = null,
    val now: Long = System.currentTimeMillis(),
) {
    val screen: Screen get() = backStack.last()
    val progress: Progress get() = saved.progress
    val settings: Settings get() = saved.settings
    val today: LocalDate get() = LocalDate.now()
    val hearts: Int get() = progress.heartsAt(now)
    val hasCoach: Boolean get() = apiKey.isNotBlank()
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = AppStore(app)
    lateinit var content: ContentRepository
        private set

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            content = withContext(Dispatchers.IO) { ContentRepository.load(app.assets) }
            val loaded = store.loadState()
            val saved = loaded.copy(progress = loaded.progress.withoutUnknownCards(content.refs))
            val secrets = store.loadSecrets()
            _state.update { it.copy(loaded = true, saved = saved, apiKey = secrets.anthropicApiKey) }
            // Restores the reminder job after a backup restore or an update from the periodic-job version.
            if (saved.settings.reminderEnabled) Reminders.schedule(app, enabled = true, saved.settings.reminderHour)
        }
        // Keeps heart refill timers and "today" fresh while the app is open.
        viewModelScope.launch {
            while (true) {
                delay(15_000)
                _state.update { it.copy(now = System.currentTimeMillis()) }
            }
        }
    }

    // ---- navigation ----

    fun selectTab(tab: Screen) = _state.update { it.copy(backStack = listOf(tab)) }

    fun open(screen: Screen) = _state.update { it.copy(backStack = it.backStack + screen) }

    /** Returns false when there is nowhere to go back to (let the system handle it). */
    fun back(): Boolean {
        val s = _state.value
        if (s.backStack.size <= 1) return false
        _state.update { it.copy(backStack = it.backStack.dropLast(1)) }
        return true
    }

    // ---- lessons & practice ----

    fun canStartLesson(): Boolean = !_state.value.settings.heartsEnabled || _state.value.hearts > 0

    fun startLesson(lessonId: String) {
        val lesson = content.trackOfLesson(lessonId)?.lessons?.first { it.id == lessonId } ?: return
        val state = _state.value
        val hearts = if (state.settings.heartsEnabled) state.hearts else null
        begin(ActiveSession(SessionKind.Lesson, lesson.title, lesson.id, LessonSession.start(lessonItems(lesson), hearts)))
    }

    /** The exercises [lesson] plays with the learner's enabled exercise kinds. */
    fun lessonItems(lesson: Lesson): List<SessionItem> = lesson.playableItems(_state.value.settings.disabledKinds)

    /** Share of [lesson]'s playable questions mastered; drives the ring and gold nodes. */
    fun mastery(lesson: Lesson): Float = _state.value.progress.mastery(lesson, _state.value.settings.disabledKinds)

    /** The current course's due review cards of enabled kinds. */
    fun dueReviewCount(): Int = _state.value.let { Practice.due(currentCourse(), it.progress, it.today).withoutKinds(it.settings.disabledKinds).size }

    /** The current course's cards in the review deck, due or not. */
    fun reviewDeckSize(): Int = Practice.deckSize(currentCourse(), _state.value.progress)

    fun practiceItemCount(): Int = buildPractice().size

    // ---- path ----

    // ---- courses ----

    /** The course shown on the Learn tab. */
    fun currentCourse(): Course = content.course(_state.value.settings.currentCourseId) ?: content.courses.first()

    /** The track the current course's path shows. */
    fun currentTrack(): Track = _state.value.settings.trackIn(currentCourse())

    // Saved directly: updateSettings would also reschedule the reminder, which switching doesn't need.
    fun selectCourse(courseId: String) {
        updateSaved { it.copy(settings = it.settings.copy(currentCourseId = courseId)) }
        // The Story Bank tab disappears with a course that doesn't use it.
        if (_state.value.screen == Screen.Stories && !currentCourse().storyBank) selectTab(Screen.Learn)
    }

    fun selectTrack(trackId: String) = updateSaved { it.copy(settings = it.settings.withTrack(currentCourse(), trackId)) }

    fun pathSteps(track: Track): List<PathStep> = Path.steps(track, _state.value.settings.disabledKinds)

    fun reviewItemCount(step: ReviewStep): Int = reviewItems(step).size

    private fun reviewItems(step: ReviewStep): List<SessionItem> {
        val state = _state.value
        return Path.reviewItems(step.unit, state.progress, state.settings.disabledKinds)
    }

    fun startReview(step: ReviewStep) {
        val items = reviewItems(step)
        if (items.isEmpty()) return
        begin(ActiveSession(SessionKind.Review, "${step.unit.title} review", step.id, LessonSession.start(items, hearts = null)))
    }

    fun startInterview(step: InterviewStep) {
        val items = Path.interviewItems(step.unit)
        if (items.isEmpty()) return
        begin(ActiveSession(SessionKind.Interview, "${step.unit.title} mock interview", step.id, LessonSession.start(items, hearts = null)))
    }

    // ---- timed tests ----

    fun startTest(step: TestStep) {
        val exam = ActiveExam(step.exam.title, ExamSession.start(step.exam, step.id), System.currentTimeMillis())
        _state.update { it.copy(exam = exam, backStack = it.backStack + Screen.Exam) }
    }

    fun answerExam(response: Response) = moveExam { it.answer(response) }

    fun skipExamTask() = moveExam { it.skip() }

    /** The section's time is up; the task on screen keeps what was answered so far ([draft]). */
    fun examTimeUp(ref: String, draft: Response?) = moveExam { it.timeUp(ref, draft) }

    /** Leaving the rating step keeps the exam: answers not yet rated score nothing. */
    fun finishExamUnrated() = moveExam { it.leaveAllUnrated() }

    fun rateExamAnswer(ref: String, rating: Response.Rated) = moveExam { it.rate(ref, rating) }

    fun leaveExamAnswerUnrated(ref: String) = moveExam { it.leaveUnrated(ref) }

    /** Leaving a test early keeps nothing: no attempt, no XP. */
    fun quitExam() = _state.update { it.copy(exam = null, backStack = it.backStack.dropLast(1)) }

    /** The last attempt at [step], if any. */
    fun lastAttempt(step: TestStep): ExamAttempt? = _state.value.progress.examAttempts[step.id]?.lastOrNull()

    private fun moveExam(move: (ExamSession) -> ExamSession) {
        val exam = _state.value.exam ?: return
        val next = move(exam.session)
        if (next.finished && next.toRate.isEmpty()) return finishExam(exam, next)
        if (next.finished && _state.value.screen == Screen.Exam) {
            _state.update { it.copy(exam = exam.copy(session = next), backStack = it.backStack.dropLast(1) + Screen.ExamRating) }
            return
        }
        val restartClock = next.section != exam.session.section
        _state.update {
            it.copy(exam = exam.copy(session = next, sectionStartedAt = if (restartClock) System.currentTimeMillis() else exam.sectionStartedAt))
        }
    }

    private fun finishExam(exam: ActiveExam, session: ExamSession) {
        val state = _state.value
        val result = session.result()
        val before = state.progress
        val after = before.completeExam(session.stepId, result, state.today)
        persist { after }
        val summary = ExamSummary(exam.title, result, after.totalXp - before.totalXp, after.streak(state.today))
        _state.update { it.copy(exam = null, backStack = it.backStack.dropLast(1) + Screen.ExamDone(summary)) }
    }

    /** Opens a unit's chest; returns the XP it paid (0 if it was already open). */
    fun openChest(step: ChestStep): Int {
        val before = _state.value.progress.totalXp
        persist { it.openChest(step.id, _state.value.today) }
        return _state.value.progress.totalXp - before
    }

    fun startPractice() {
        val items = buildPractice()
        if (items.isEmpty()) return
        begin(ActiveSession(SessionKind.Review, "Practice", null, LessonSession.start(items, hearts = null)))
    }

    private fun buildPractice(): List<SessionItem> =
        _state.value.let { Practice.forCourse(currentCourse(), it.progress, it.today, it.settings.disabledKinds) }

    private fun begin(active: ActiveSession) =
        _state.update { it.copy(active = active, backStack = it.backStack + Screen.Session) }

    fun submit(response: Response) {
        val state = _state.value
        val active = state.active ?: return
        if (active.session.feedback != null) return // already answered (double tap)
        val session = active.session.submit(response)
        _state.update { it.copy(active = active.copy(session = session)) }
        val feedback = session.feedback
        if (active.kind == SessionKind.Lesson && feedback != null && !feedback.correct) {
            val ref = feedback.item.ref
            persist { it.recordLessonMiss(ref, state.today, System.currentTimeMillis(), costsHeart = state.settings.heartsEnabled) }
        }
    }

    fun advance() {
        val active = _state.value.active ?: return
        val next = active.copy(session = active.session.advance())
        when (next.session.status) {
            SessionStatus.InProgress -> _state.update { it.copy(active = next) }
            SessionStatus.Completed, SessionStatus.OutOfHearts -> finish(next)
        }
    }

    /** Leaving early earns nothing; lesson misses were already charged as they happened. */
    fun quitSession() {
        val active = _state.value.active ?: return
        persist { it.recordUnfinished(active, _state.value.today) }
        _state.update { it.copy(active = null, backStack = it.backStack.dropLast(1)) }
    }

    private fun Progress.recordUnfinished(active: ActiveSession, today: LocalDate): Progress =
        recordMistakes(active.session.result().mistakes, today)

    private fun finish(active: ActiveSession) {
        val state = _state.value
        val now = System.currentTimeMillis()
        val today = state.today
        val session = active.session
        val outOfHearts = session.status == SessionStatus.OutOfHearts
        val result = session.result()
        val before = state.progress
        val after = when {
            outOfHearts -> before.recordUnfinished(active, today)
            active.kind == SessionKind.Review -> before.completeReview(result, today, now, active.stepId)
            else -> before.completeLesson(active.stepId!!, result, today)
        }
        val goal = state.settings.dailyGoalXp
        val summary = SessionSummary(
            kind = active.kind,
            title = active.title,
            xp = after.totalXp - before.totalXp,
            accuracy = result.accuracy,
            perfect = result.mistakes.isEmpty(),
            outOfHearts = outOfHearts,
            streak = after.streak(today),
            todayXp = after.xpOn(today),
            dailyGoal = goal,
            goalJustReached = before.xpOn(today) < goal && after.xpOn(today) >= goal,
            mistakes = result.mistakes.size,
        )
        persist { after }
        _state.update {
            it.copy(active = null, backStack = it.backStack.dropLast(1) + Screen.SessionDone(summary))
        }
    }

    // ---- stories & drills ----

    fun saveStory(story: Story) {
        val stamped = story.copy(id = story.id.ifBlank { UUID.randomUUID().toString() }, updatedAt = System.currentTimeMillis())
        updateSaved { s ->
            val exists = s.stories.any { it.id == stamped.id }
            s.copy(stories = if (exists) s.stories.map { if (it.id == stamped.id) stamped else it } else s.stories + stamped)
        }
    }

    fun deleteStory(id: String) = updateSaved { s -> s.copy(stories = s.stories.filterNot { it.id == id }) }

    fun randomQuestion(): BehavioralQuestion = currentCourse().behavioralQuestions.random()

    /** Records a finished drill and the learner's 1–5 [rating] (if any) on the story used; returns the XP awarded. */
    fun completeDrill(storyId: String?, rating: Int?): Int {
        val today = _state.value.today
        updateSaved { saved ->
            saved.copy(
                progress = saved.progress.completeDrill(today),
                stories = saved.stories.map {
                    if (it.id == storyId) it.copy(drills = it.drills + 1, lastRating = rating ?: it.lastRating) else it
                },
            )
        }
        return Progress.DRILL_XP
    }

    // ---- AI coach ----

    suspend fun gradeAnswer(exercise: OpenAnswer, answer: String): Result<AnswerFeedback> =
        coach { gradeAnswer(exercise, answer) }

    suspend fun gradeWithRubric(exercise: OpenAnswer, answer: String): Result<RubricFeedback> =
        coach { gradeWithRubric(exercise, answer, currentCourse().language) }

    suspend fun reviewStory(story: Story, question: String?): Result<StoryFeedback> =
        coach { reviewStory(story, question) }

    /** Like runCatching, but lets cancellation (leaving the screen) propagate and stop the request. */
    private suspend fun <T> coach(call: suspend Coach.() -> T): Result<T> =
        try {
            Result.success(Coach(_state.value.apiKey, role = currentCourse().coachRole).call())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    // ---- settings ----

    fun updateSettings(transform: (Settings) -> Settings) {
        updateSaved { it.copy(settings = transform(it.settings)) }
        val settings = _state.value.settings
        Reminders.schedule(getApplication(), settings.reminderEnabled, settings.reminderHour)
    }

    fun setApiKey(key: String) {
        _state.update { it.copy(apiKey = key.trim()) }
        viewModelScope.launch { store.saveSecrets(Secrets(key.trim())) }
    }

    fun resetProgress() = updateSaved { it.copy(progress = Progress()) }

    private fun persist(transform: (Progress) -> Progress) = updateSaved { it.copy(progress = transform(it.progress)) }

    private fun updateSaved(transform: (SavedState) -> SavedState) {
        _state.update { it.copy(saved = transform(it.saved), now = System.currentTimeMillis()) }
        val snapshot = _state.value.saved
        viewModelScope.launch { store.saveState(snapshot) }
    }

    companion object {
        /** Takes the Application from the caller's creation extras rather than the process-wide cached factory. */
        val Factory = viewModelFactory {
            initializer { AppViewModel(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!) }
        }

    }
}
