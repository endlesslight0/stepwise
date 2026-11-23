package com.uptimeprep.app.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * A course: one subject (e.g. interview prep, a language exam) with its own tracks and features.
 * Read from `courses/<dir>/course.json`; [tracks] and [behavioralQuestions] are loaded alongside.
 */
@Serializable
data class Course(
    val id: String,
    val title: String,
    val subtitle: String,
    /** Hex colour, e.g. "#0EA5A4". */
    val color: String,
    /** Name of a Material icon, mapped in the UI layer. */
    val icon: String,
    /** Language of the course's content (BCP 47, e.g. "de"); session screens are shown in it. */
    val language: String = "en",
    /** Whether the course uses the Story Bank (STAR stories and behavioral drills). */
    val storyBank: Boolean = false,
    /** A generated track interleaving all the others ([MixedTrack]); null for none. */
    val mixedTrack: MixedTrackConfig? = null,
    /** Rubrics its open answers can be graded by, by id. */
    val rubrics: Map<String, Rubric> = emptyMap(),
    /** Who the AI coach plays when grading this course's answers; null for the interview coach. */
    val coachRole: String? = null,
    @Transient val tracks: List<Track> = emptyList(),
    @Transient val behavioralQuestions: List<BehavioralQuestion> = emptyList(),
) {
    /** Every exercise of the course by its review-deck ref, unit tests included; built once. */
    val exercisesByRef: Map<String, Exercise> by lazy {
        tracks.flatMap { t ->
            t.lessons.flatMap { l -> l.exerciseRefs().zip(l.exercises) } +
                t.units.flatMap { u -> u.test?.exercises.orEmpty().mapIndexed { i, ex -> testRef(u, i) to ex } }
        }.toMap()
    }

    /** Review-deck refs of every exercise in the course. */
    val refs: Set<String> get() = exercisesByRef.keys

    /** The course's own tracks, without the generated mixed track (which repeats their exercises). */
    val authoredTracks: List<Track> get() = tracks.filterNot { it.id == mixedTrack?.id }
}

/** How a course's [MixedTrack] is titled, in the course's language, and which kinds it leaves out. */
@Serializable
data class MixedTrackConfig(
    val id: String,
    val title: String,
    val subtitle: String,
    /** Hex colour, e.g. "#14B8A6". */
    val color: String,
    /** Units are called this plus a number ("Round" → "Round 1"). */
    val unitTitle: String,
    val unitDescription: String,
    /** Lessons are called this plus a number ("Mix" → "Mix 1"). */
    val lessonTitle: String,
    /** Exercise kinds not mixed in, e.g. long writing and speaking tasks. */
    val leaveOut: Set<ExerciseKind> = emptySet(),
)

@Serializable
data class Track(
    val id: String,
    val title: String,
    val subtitle: String,
    /** Hex colour, e.g. "#0EA5A4". */
    val color: String,
    /** Name of a Material icon, mapped in the UI layer. */
    val icon: String,
    val units: List<CourseUnit>,
) {
    /** All lessons of the track in play order. */
    val lessons: List<Lesson> get() = units.flatMap { it.lessons }
}

@Serializable
data class CourseUnit(
    val id: String,
    val title: String,
    val description: String,
    val lessons: List<Lesson>,
    /** A timed task in the exam's format that ends the unit; a unit of only a test is a full mock exam. */
    val test: Exam? = null,
)

/** A timed exam simulation: sections run one after another, each with its own time limit. */
@Serializable
data class Exam(
    val title: String,
    val sections: List<ExamSection>,
    /** Share of all the exam's points needed to pass (telc's written exam); null when only sections count. */
    val passPercent: Int? = null,
)

@Serializable
data class ExamSection(
    val title: String,
    val minutes: Int,
    val parts: List<ExamPart>,
    /** Share of the section's points needed to pass it; null when the section has no pass mark of its own. */
    val passPercent: Int? = 60,
)

/** One part of an exam section, worth [points] in the exam's scoring. */
@Serializable
data class ExamPart(val title: String, val points: Int, val exercises: List<Exercise>)

/** Every exercise of the exam, in order. */
val Exam.exercises: List<Exercise> get() = sections.flatMap { s -> s.parts.flatMap { it.exercises } }

@Serializable
data class Lesson(
    val id: String,
    val title: String,
    val exercises: List<Exercise>,
    /** Refs of exercises borrowed from other lessons (the mixed track); null for a lesson's own. */
    val refs: List<String>? = null,
)

/** A question for Story Bank drills. */
@Serializable
data class BehavioralQuestion(val question: String, val competencies: List<String>)

/** Stable reference to an exercise: "<lessonId>#<index>". Used by the review deck. */
fun exerciseRef(lessonId: String, index: Int) = "$lessonId#$index"

/** The path step id of a unit's test. */
fun testStepId(unit: CourseUnit) = "${unit.id}:test"

/** Ref of the [index]th exercise of a unit's test: "<unit id>:test#<index>". */
fun testRef(unit: CourseUnit, index: Int) = "${testStepId(unit)}#$index"

/** The review-deck ref of each exercise in this lesson, in order. */
fun Lesson.exerciseRefs(): List<String> = refs ?: exercises.indices.map { exerciseRef(id, it) }

@Serializable
sealed interface Exercise {
    val prompt: String
    /** Shown after answering, right or wrong. */
    val explain: String
}

/** The kinds of exercise, which the learner can switch on and off in Settings. */
enum class ExerciseKind { Choice, Multi, Fill, Build, Order, Match, Categorize, Open, Read, Listen, Speak }

val Exercise.kind: ExerciseKind
    get() = when (this) {
        is Choice -> ExerciseKind.Choice
        is MultiChoice -> ExerciseKind.Multi
        is Fill -> ExerciseKind.Fill
        is Build -> ExerciseKind.Build
        is Order -> ExerciseKind.Order
        is Match -> ExerciseKind.Match
        is Categorize -> ExerciseKind.Categorize
        is OpenAnswer -> if (speak) ExerciseKind.Speak else ExerciseKind.Open
        is Passage -> if (audio.isEmpty()) ExerciseKind.Read else ExerciseKind.Listen
    }

@Serializable
@SerialName("choice")
data class Choice(
    override val prompt: String,
    val options: List<String>,
    val answer: Int,
    override val explain: String,
) : Exercise

@Serializable
@SerialName("multi")
data class MultiChoice(
    override val prompt: String,
    val options: List<String>,
    val answers: List<Int>,
    override val explain: String,
) : Exercise

/** [prompt] contains a single "___" blank, filled by one of [options]. */
@Serializable
@SerialName("fill")
data class Fill(
    override val prompt: String,
    val options: List<String>,
    val answer: Int,
    override val explain: String,
) : Exercise

/** Assemble [answer] (e.g. a command) from a shuffled bank of its tokens plus [distractors]. */
@Serializable
@SerialName("build")
data class Build(
    override val prompt: String,
    val answer: List<String>,
    val distractors: List<String> = emptyList(),
    /** Other token sequences that are also correct (e.g. different flag order). */
    val alternatives: List<List<String>> = emptyList(),
    override val explain: String,
) : Exercise

/** Put [items] (listed in the correct order) back in order. */
@Serializable
@SerialName("order")
data class Order(
    override val prompt: String,
    val items: List<String>,
    override val explain: String,
) : Exercise

@Serializable
data class MatchPair(val left: String, val right: String)

@Serializable
@SerialName("match")
data class Match(
    override val prompt: String,
    val pairs: List<MatchPair>,
    override val explain: String,
) : Exercise

@Serializable
data class CategorizedItem(val text: String, val category: Int)

@Serializable
@SerialName("categorize")
data class Categorize(
    override val prompt: String,
    val categories: List<String>,
    val items: List<CategorizedItem>,
    override val explain: String,
) : Exercise

/**
 * Open question (an interview answer, a letter), self-checked or graded by the AI coach. Graded by
 * covering [keyPoints], or, when the course gives it a [rubric], by that rubric's criteria.
 */
@Serializable
@SerialName("open")
data class OpenAnswer(
    override val prompt: String,
    val keyPoints: List<String>,
    val modelAnswer: String,
    override val explain: String = "",
    /** Id of one of the course's [Course.rubrics]. */
    val rubric: String? = null,
    /** Answered aloud and transcribed (typing still works). */
    val speak: Boolean = false,
    /** The resolved [rubric], filled in when the course loads. */
    @Transient val grading: Rubric? = null,
) : Exercise

/** One level of a rubric criterion, best first (e.g. A = 5 points … D = 0). */
@Serializable
data class Level(val label: String, val points: Int, val description: String)

@Serializable
data class Criterion(
    val name: String,
    val levels: List<Level>,
    /** Rated by key points covered: all → first level, one missing → second, and so on. */
    val fromKeyPoints: Boolean = false,
    /** Only the learner can rate it (pronunciation can't be judged from a transcript); the AI coach leaves it. */
    val selfRated: Boolean = false,
)

/**
 * How an exam rates open answers (telc's criteria for writing and speaking). Bonus points (one each)
 * count only when no criterion is below its second level and not every criterion is at its best.
 */
@Serializable
data class Rubric(
    val title: String,
    val criteria: List<Criterion>,
    val bonuses: List<String> = emptyList(),
    /** Criteria whose lowest level scores the whole answer zero. */
    val zeroIfLowest: List<Int> = emptyList(),
    /** The raw sum is multiplied by this (telc weights writing × 3). */
    val multiplier: Int = 1,
    val passPercent: Int = 60,
) {
    val maxPoints: Int get() = criteria.sumOf { c -> c.levels.maxOf { it.points } } * multiplier
}

/** One question about a [Passage]: pick one of its [options], or of the passage's shared ones. */
@Serializable
data class PassageQuestion(
    val text: String,
    val options: List<String> = emptyList(),
    val answer: Int,
)

/** One line of a listening script, read aloud in [speaker]'s voice. */
@Serializable
data class Line(val speaker: String = "", val text: String)

/**
 * A text with several questions: the exam's reading tasks (match headlines or ads, a/b/c on a
 * longer text) and multi-gap cloze texts, whose gaps are numbered in [text]. With an [audio]
 * script it is a listening task instead: the script is spoken up to [plays] times and shown only
 * after answering. Right when every question is right.
 */
@Serializable
@SerialName("passage")
data class Passage(
    override val prompt: String,
    val text: String = "",
    val audio: List<Line> = emptyList(),
    /** How often the learner may play [audio] (the exam plays some parts once, others twice). */
    val plays: Int = 2,
    /** Options shared by every question that has none of its own (e.g. the headlines a–j). */
    val options: List<String> = emptyList(),
    val questions: List<PassageQuestion>,
    override val explain: String,
) : Exercise {
    fun optionsOf(question: PassageQuestion): List<String> = question.options.ifEmpty { options }
}

/** Fills in each open answer's [OpenAnswer.grading] from the course's [rubrics]. */
fun Track.withRubrics(rubrics: Map<String, Rubric>): Track {
    fun Exercise.graded() = if (this is OpenAnswer && rubric != null) copy(grading = rubrics[rubric]) else this
    return copy(units = units.map { unit ->
        unit.copy(
            lessons = unit.lessons.map { lesson -> lesson.copy(exercises = lesson.exercises.map { it.graded() }) },
            test = unit.test?.let { exam ->
                exam.copy(sections = exam.sections.map { s -> s.copy(parts = s.parts.map { p -> p.copy(exercises = p.exercises.map { it.graded() }) }) })
            },
        )
    })
}
