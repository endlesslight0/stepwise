package com.uptimeprep.app.engine

/** What the learner submitted for an exercise. */
sealed interface Response {
    /** For [com.uptimeprep.app.content.Choice] and [com.uptimeprep.app.content.Fill]. */
    data class Picked(val index: Int) : Response

    /** For [com.uptimeprep.app.content.MultiChoice]. */
    data class PickedMany(val indices: Set<Int>) : Response

    /** For [com.uptimeprep.app.content.Build] and [com.uptimeprep.app.content.Order]. */
    data class Sequence(val tokens: List<String>) : Response

    /** For [com.uptimeprep.app.content.Match]: left index -> right index (original pair indices). */
    data class Paired(val pairs: Map<Int, Int>) : Response

    /** For [com.uptimeprep.app.content.Categorize]: chosen category per item, in item order. */
    data class Categorized(val categories: List<Int>) : Response

    /** For [com.uptimeprep.app.content.OpenAnswer]: indices of the key points the answer covered. */
    data class Covered(val keyPoints: Set<Int>) : Response

    /** For [com.uptimeprep.app.content.Passage]: the chosen option per question, in question order. */
    data class Answers(val picks: List<Int>) : Response

    /** For an [com.uptimeprep.app.content.OpenAnswer] with a rubric: level per criterion (0 = best) and bonuses earned. */
    data class Rated(val levels: List<Int>, val bonuses: Set<Int>) : Response
}
