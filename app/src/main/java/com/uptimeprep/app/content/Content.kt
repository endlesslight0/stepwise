package com.uptimeprep.app.content

import kotlinx.serialization.json.Json

object ContentParser {
    private val json = Json { classDiscriminator = "type" }

    fun parseTrack(text: String): Track = json.decodeFromString(Track.serializer(), text)

    fun parseCourse(text: String): Course = json.decodeFromString(Course.serializer(), text)
}

/** Consistency checks for hand-authored tracks. Each problem names its exercise ref. */
object ContentValidator {
    private const val MIN_EXERCISES = 4

    fun problems(tracks: List<Track>): List<String> {
        val out = mutableListOf<String>()
        val ids = mutableSetOf<String>()
        fun unique(id: String) { if (!ids.add(id)) out += "duplicate id '$id'" }

        for (track in tracks) {
            unique(track.id)
            if (!Regex("#[0-9A-Fa-f]{6}").matches(track.color)) out += "${track.id}: bad color '${track.color}'"
            for (unit in track.units) {
                unique(unit.id)
                if (unit.lessons.isEmpty() && unit.test == null) out += "${unit.id}: no lessons"
                unit.test?.let { exam ->
                    if (exam.sections.isEmpty() || exam.sections.any { it.parts.isEmpty() || it.minutes <= 0 }) out += "${unit.id}: test needs timed sections with parts"
                    if (exam.sections.any { s -> s.parts.any { it.points <= 0 || it.exercises.isEmpty() } }) out += "${unit.id}: test parts need points and exercises"
                    exam.exercises.forEachIndexed { i, ex -> exerciseProblems(ex).forEach { out += "${testRef(unit, i)}: $it" } }
                }
                for (lesson in unit.lessons) {
                    unique(lesson.id)
                    if (lesson.exercises.size < MIN_EXERCISES) out += "${lesson.id}: fewer than $MIN_EXERCISES exercises"
                    lesson.exercises.forEachIndexed { i, ex ->
                        exerciseProblems(ex).forEach { out += "${exerciseRef(lesson.id, i)}: $it" }
                    }
                }
            }
        }
        return out
    }

    /** Course-level checks; track contents are checked by [problems]. */
    fun courseProblems(courses: List<Course>): List<String> = buildList {
        val ids = mutableSetOf<String>()
        for (course in courses) {
            if (!ids.add(course.id)) add("duplicate course id '${course.id}'")
            if (!Regex("#[0-9A-Fa-f]{6}").matches(course.color)) add("${course.id}: bad color '${course.color}'")
            if (course.authoredTracks.isEmpty()) add("${course.id}: no tracks")
            course.mixedTrack?.let { if (!Regex("#[0-9A-Fa-f]{6}").matches(it.color)) add("${course.id}: bad mixed track color '${it.color}'") }
            if (course.storyBank && course.behavioralQuestions.isEmpty()) add("${course.id}: story bank without questions")
            for (track in course.tracks) for (unit in track.units) {
                val exercises = unit.lessons.flatMap { l -> l.exercises.mapIndexed { i, ex -> exerciseRef(l.id, i) to ex } } +
                    unit.test?.exercises.orEmpty().mapIndexed { i, ex -> testRef(unit, i) to ex }
                for ((ref, ex) in exercises) {
                    if (ex is OpenAnswer && ex.rubric != null && ex.rubric !in course.rubrics) add("$ref: unknown rubric '${ex.rubric}'")
                }
            }
            for ((id, rubric) in course.rubrics) {
                if (rubric.criteria.isEmpty() || rubric.criteria.any { it.levels.size < 2 }) add("${course.id}: rubric '$id' needs criteria with at least 2 levels")
                if (rubric.zeroIfLowest.any { it !in rubric.criteria.indices }) add("${course.id}: rubric '$id' zeroIfLowest out of range")
            }
        }
    }

    private fun exerciseProblems(ex: Exercise): List<String> = buildList {
        if (ex.prompt.isBlank()) add("blank prompt")
        if (ex !is OpenAnswer && ex.explain.isBlank()) add("blank explain")
        when (ex) {
            is Choice -> addAll(optionProblems(ex.options, listOf(ex.answer)))
            is Fill -> {
                addAll(optionProblems(ex.options, listOf(ex.answer)))
                if (ex.prompt.split("___").size != 2) add("fill prompt needs exactly one ___ blank")
            }
            is MultiChoice -> {
                addAll(optionProblems(ex.options, ex.answers))
                if (ex.answers.toSet().size != ex.answers.size) add("duplicate answers")
            }
            is Build -> {
                if (ex.answer.size < 2) add("build answer needs at least 2 tokens")
                if (ex.distractors.any { it in ex.answer }) add("distractor also appears in answer")
                if (ex.alternatives.any { it.sorted() != ex.answer.sorted() }) add("alternative uses different tokens")
            }
            is Order -> {
                if (ex.items.size < 3) add("order needs at least 3 items")
                if (ex.items.toSet().size != ex.items.size) add("duplicate order items")
            }
            is Match -> {
                if (ex.pairs.size < 3) add("match needs at least 3 pairs")
                if (ex.pairs.map { it.left }.toSet().size != ex.pairs.size) add("duplicate match left")
                if (ex.pairs.map { it.right }.toSet().size != ex.pairs.size) add("duplicate match right")
            }
            is Categorize -> {
                if (ex.categories.size < 2) add("categorize needs at least 2 categories")
                if (ex.items.size < 3) add("categorize needs at least 3 items")
                if (ex.items.any { it.category !in ex.categories.indices }) add("item category out of range")
            }
            is OpenAnswer -> {
                if (ex.keyPoints.size < 3) add("open needs at least 3 key points")
                if (ex.modelAnswer.isBlank()) add("blank model answer")
            }
            is Passage -> {
                if (ex.audio.isEmpty() && ex.text.isBlank()) add("blank text")
                if (ex.audio.any { it.text.isBlank() }) add("blank line in audio")
                if (ex.audio.isNotEmpty() && ex.plays < 1) add("plays must be at least 1")
                if (ex.questions.isEmpty()) add("no questions")
                ex.questions.forEach { q ->
                    optionProblems(ex.optionsOf(q), listOf(q.answer)).forEach { add("question '${q.text}': $it") }
                }
            }
        }
    }

    private fun optionProblems(options: List<String>, answers: List<Int>): List<String> = buildList {
        if (options.size < 2) add("needs at least 2 options")
        if (options.toSet().size != options.size) add("duplicate options")
        if (answers.isEmpty() || answers.any { it !in options.indices }) add("answer index out of range")
    }
}
