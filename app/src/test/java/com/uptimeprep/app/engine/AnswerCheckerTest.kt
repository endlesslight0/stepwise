package com.uptimeprep.app.engine

import com.uptimeprep.app.content.Build
import com.uptimeprep.app.content.Categorize
import com.uptimeprep.app.content.CategorizedItem
import com.uptimeprep.app.content.Choice
import com.uptimeprep.app.content.Match
import com.uptimeprep.app.content.MatchPair
import com.uptimeprep.app.content.MultiChoice
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Order
import com.uptimeprep.app.content.Passage
import com.uptimeprep.app.content.PassageQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerCheckerTest {
    private val choice = Choice("Which probe restarts a container?", listOf("readiness", "liveness", "startup"), 1, "")

    @Test fun `choice is correct only for the answer index`() {
        assertTrue(AnswerChecker.check(choice, Response.Picked(1)))
        assertFalse(AnswerChecker.check(choice, Response.Picked(0)))
    }

    @Test fun `multi choice requires exactly the correct set`() {
        val multi = MultiChoice("Golden signals?", listOf("Latency", "Traffic", "Cost", "Errors", "Saturation"), listOf(0, 1, 3, 4), "")
        assertTrue(AnswerChecker.check(multi, Response.PickedMany(setOf(4, 3, 1, 0))))
        assertFalse(AnswerChecker.check(multi, Response.PickedMany(setOf(0, 1, 3))))
        assertFalse(AnswerChecker.check(multi, Response.PickedMany(setOf(0, 1, 2, 3, 4))))
    }

    @Test fun `build accepts the answer or a listed alternative`() {
        val build = Build(
            prompt = "Logs of the previous container",
            answer = listOf("kubectl", "logs", "web", "--previous"),
            distractors = listOf("describe"),
            alternatives = listOf(listOf("kubectl", "logs", "--previous", "web")),
            explain = "",
        )
        assertTrue(AnswerChecker.check(build, Response.Sequence(listOf("kubectl", "logs", "web", "--previous"))))
        assertTrue(AnswerChecker.check(build, Response.Sequence(listOf("kubectl", "logs", "--previous", "web"))))
        assertFalse(AnswerChecker.check(build, Response.Sequence(listOf("kubectl", "describe", "web"))))
    }

    @Test fun `order must match the listed order`() {
        val order = Order("Incident flow", listOf("Detect", "Triage", "Mitigate", "Resolve"), "")
        assertTrue(AnswerChecker.check(order, Response.Sequence(listOf("Detect", "Triage", "Mitigate", "Resolve"))))
        assertFalse(AnswerChecker.check(order, Response.Sequence(listOf("Detect", "Mitigate", "Triage", "Resolve"))))
    }

    @Test fun `match requires every left paired with its own right`() {
        val match = Match("Match", listOf(MatchPair("SLI", "measure"), MatchPair("SLO", "target"), MatchPair("SLA", "contract")), "")
        assertTrue(AnswerChecker.check(match, Response.Paired(mapOf(0 to 0, 1 to 1, 2 to 2))))
        assertFalse(AnswerChecker.check(match, Response.Paired(mapOf(0 to 1, 1 to 0, 2 to 2))))
        assertFalse(AnswerChecker.check(match, Response.Paired(mapOf(0 to 0, 1 to 1))))
    }

    @Test fun `categorize requires every item in its category`() {
        val cat = Categorize(
            "STAR", listOf("Situation", "Action"),
            listOf(CategorizedItem("Prod was down", 0), CategorizedItem("I rolled back", 1)), "",
        )
        assertTrue(AnswerChecker.check(cat, Response.Categorized(listOf(0, 1))))
        assertFalse(AnswerChecker.check(cat, Response.Categorized(listOf(1, 1))))
    }

    @Test fun `open answer passes when at least 60 percent of key points are covered`() {
        val open = OpenAnswer("Explain error budgets", listOf("a", "b", "c", "d", "e"), "model")
        assertTrue(AnswerChecker.check(open, Response.Covered(setOf(0, 1, 2))))
        assertFalse(AnswerChecker.check(open, Response.Covered(setOf(0, 1))))
    }

    @Test fun `a response of the wrong kind is incorrect`() {
        assertFalse(AnswerChecker.check(choice, Response.Sequence(listOf("liveness"))))
    }

    private val passage = Passage(
        prompt = "Lesen Sie die Anzeigen. Welche passt?",
        text = "a) Sprachkurs am Abend\nb) Fahrradverleih\nc) Kinderbetreuung",
        options = listOf("a", "b", "c", "x"),
        questions = listOf(
            PassageQuestion("Sie möchten abends Deutsch lernen.", answer = 0),
            PassageQuestion("Sie suchen einen Babysitter.", answer = 2),
            PassageQuestion("Ist der Kurs kostenlos?", options = listOf("richtig", "falsch"), answer = 1),
        ),
        explain = "",
    )

    @Test fun `a passage is right only when every question is`() {
        assertTrue(AnswerChecker.check(passage, Response.Answers(listOf(0, 2, 1))))
        assertFalse(AnswerChecker.check(passage, Response.Answers(listOf(0, 2, 0))))
        assertFalse(AnswerChecker.check(passage, Response.Answers(listOf(0, 2))))
    }

    @Test fun `a passage reports how many of its questions were right`() {
        assertEquals(2, AnswerChecker.questionsRight(passage, Response.Answers(listOf(0, 1, 1))))
        assertEquals(0, AnswerChecker.questionsRight(passage, Response.Picked(0)))
    }

    @Test fun `a passage question offers the passage's shared options unless it has its own`() {
        assertEquals(listOf("a", "b", "c", "x"), passage.optionsOf(passage.questions[0]))
        assertEquals(listOf("richtig", "falsch"), passage.optionsOf(passage.questions[2]))
    }
}
