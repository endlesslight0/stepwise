package com.uptimeprep.app.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.uptimeprep.app.MainActivity
import com.uptimeprep.app.content.Build
import com.uptimeprep.app.content.Categorize
import com.uptimeprep.app.content.Choice
import com.uptimeprep.app.content.Exercise
import com.uptimeprep.app.content.Fill
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.Match
import com.uptimeprep.app.content.MultiChoice
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Order
import com.uptimeprep.app.content.Passage
import com.uptimeprep.app.data.ContentRepository
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** End-to-end smoke test: real activity, real content, a full lesson played to completion. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], qualifiers = "w456dp-h988dp-xxxhdpi")
class AppFlowTest {
    /** Wipes saved state before the activity (and its ViewModel) is launched by [rule]. */
    @get:Rule(order = 0) val cleanState = object : ExternalResource() {
        override fun before() {
            ApplicationProvider.getApplicationContext<android.app.Application>().filesDir.listFiles()?.forEach(File::deleteRecursively)
        }
    }

    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private val content by lazy {
        ContentRepository.load(ApplicationProvider.getApplicationContext<android.app.Application>().assets)
    }

    private fun waitForText(text: String) = try {
        rule.waitUntil(30_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    } catch (e: Throwable) {
        val roots = rule.onAllNodes(isRoot())
        repeat(roots.fetchSemanticsNodes().size) { println(roots[it].printToString(maxDepth = 30)) }
        throw AssertionError("'$text' never appeared", e)
    }

    /** Path nodes have no visible text; they're found by their content description. */
    private fun waitForDescription(description: String) =
        rule.waitUntil(30_000) { rule.onAllNodesWithContentDescription(description, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun tapDescription(description: String) {
        rule.onAllNodesWithContentDescription(description, substring = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
    }

    private fun tap(text: String) {
        val node = rule.onAllNodesWithText(text).onFirst()
        // Only nodes inside a scrollable container can be scrolled to.
        val _ = runCatching { node.performScrollTo() }
        // Invoke the click action directly: Robolectric's touch injection is unreliable for popups.
        node.performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
    }

    private fun answerCorrectly(ex: Exercise) {
        when (ex) {
            is Choice -> tap(ex.options[ex.answer])
            is Fill -> tap(ex.options[ex.answer])
            is MultiChoice -> ex.answers.forEach { tap(ex.options[it]) }
            is Build -> ex.answer.forEach { tap(it) }
            is Order -> ex.items.forEach { tap(it) }
            is Match -> ex.pairs.forEach { tap(it.left); tap(it.right) }
            is Categorize -> error("not used in the lesson under test")
            is OpenAnswer -> { tap("Self-check"); ex.keyPoints.forEach { tap(it) } }
            // Long shared option lists open under each question; the next unanswered one says "Choose".
            is Passage -> ex.questions.forEach { q -> tap(De.pickOption); tap(ex.optionsOf(q)[q.answer]) }
        }
    }

    /** Opens the first Kubernetes lesson from the home path and starts it. */
    private fun startFirstLesson(): Lesson {
        val lesson = content.tracks.first { it.id == "k8s" }.lessons.first()
        waitForDescription(lesson.title)
        tapDescription(lesson.title)
        waitForText("exercises ·")
        // The path's "START" bubble and the sheet's button share the label; the sheet's is last.
        rule.onAllNodesWithText("START").onLast().performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        return lesson
    }

    @Test fun `learner completes the first Kubernetes lesson flawlessly`() {
        val lesson = startFirstLesson()

        lesson.exercises.forEach { ex ->
            waitForText(ex.instruction())
            answerCorrectly(ex)
            tap(if (ex is OpenAnswer) "SUBMIT SELF-CHECK" else "CHECK")
            tap("CONTINUE")
        }

        waitForText("Flawless!")
        rule.onNodeWithText("Flawless!").assertIsDisplayed()
        tap("CONTINUE")
        waitForDescription("${lesson.title}, done")
    }

    @Test fun `a wrong answer shows the correction, costs a heart and the lesson can be quit`() {
        val lesson = startFirstLesson()

        val first = lesson.exercises.first() as Choice
        waitForText(first.instruction())
        tap(first.options[(first.answer + 1) % first.options.size])
        tap("CHECK")
        waitForText("Not quite")
        rule.onNodeWithText("Correct answer:").assertIsDisplayed()
        rule.onNodeWithText("4").assertIsDisplayed() // hearts: 5 -> 4
        tap("GOT IT")

        rule.onNodeWithContentDescription("Quit").performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Quit this session?")
        tap("Quit")
        waitForDescription("${lesson.title}, next up")
    }

    @Test @Config(qualifiers = "+night")
    fun `lesson text is light on the dark background in dark mode`() {
        val prompt = startFirstLesson().exercises.first().prompt
        waitForText(prompt)
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(prompt).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val color = layouts.single().layoutInput.style.color
        assertTrue("prompt drawn in $color", color.luminance() > 0.5f)
    }

    @Test fun `system back during a lesson asks before quitting`() {
        val lesson = startFirstLesson()
        waitForText(lesson.exercises.first().instruction())

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        waitForText("Quit this session?")
        tap("Keep learning")

        rule.onNodeWithText(lesson.exercises.first().instruction()).assertIsDisplayed()
    }

    @Test fun `a story draft survives the screen being recreated`() {
        waitForText("Learn")
        tap("Stories")
        waitForText("Story Bank")
        tap("NEW STORY")
        rule.onNodeWithText("Title", substring = true).performTextInput("Black Friday outage")

        rule.activityRule.scenario.recreate()

        waitForText("Black Friday outage")
    }

    @Test fun `home is the current track's path, and the switcher changes track`() {
        val k8s = content.tracks.first { it.id == "k8s" }
        val sre = content.tracks.first { it.id == "sre" }
        waitForDescription("${k8s.lessons.first().title}, next up")
        rule.onNodeWithText(k8s.units.first().title).assertIsDisplayed() // pinned unit banner

        tapDescription("Switch course or track")
        waitForText("Tracks")
        tap(sre.title)

        waitForDescription("${sre.lessons.first().title}, next up")
    }

    @Test fun `story bank and profile tabs render`() {
        waitForText("Learn")
        tap("Stories")
        waitForText("Story Bank")
        tap("Profile")
        waitForText("XP · last 7 days")
    }

    @Test fun `the German course hides the Story Bank and plays its lessons in German`() {
        val german = content.course("telc-b1")!!
        val lesson = german.tracks.first().lessons.first()
        waitForText("Learn")
        tapDescription("Switch course or track")
        waitForText("Courses")
        tap(german.title)

        waitForDescription("${lesson.title}, next up")
        assertTrue(rule.onAllNodesWithText("Stories").fetchSemanticsNodes().isEmpty())
        tapDescription(lesson.title)
        waitForText("Aufgaben ·")
        tap("STARTEN")
        lesson.exercises.forEach { ex ->
            waitForText(ex.instruction(De))
            answerCorrectly(ex)
            tap("PRÜFEN")
            tap("WEITER")
        }
        waitForText("Fehlerfrei!")
    }

    @Test fun `a Modelltest runs section by section to a result in exam points`() {
        val german = content.course("telc-b1")!!
        val modelltest = german.tracks.single { it.id == "de-modelltest" }
        val written = modelltest.units.first().test!!
        waitForText("Learn")
        tapDescription("Switch course or track")
        waitForText("Courses")
        tap(german.title)
        tapDescription("Switch course or track")
        waitForText("Tracks")
        tap(modelltest.title)

        waitForDescription("${written.title}, next up")
        tapDescription(written.title)
        waitForText("PRÜFUNG STARTEN")
        tap("PRÜFUNG STARTEN")
        // Skip to the letter, write it and hand it in: it's rated after the clock, not during it.
        repeat(written.sections.sumOf { s -> s.parts.sumOf { it.exercises.size } } - 1) {
            waitForText("Überspringen")
            tap("Überspringen")
        }
        waitForText("Wörter")
        rule.onNode(hasSetTextAction()).performTextInput("Liebe Frau Roth, leider kann ich nicht kommen.")
        tap("WEITER")
        waitForText("Bewerten Sie Ihre Antworten")
        rule.onNodeWithText("Liebe Frau Roth, leider kann ich nicht kommen.").assertIsDisplayed()
        tap("Überspringen")

        waitForText("Nicht bestanden")
        rule.onNodeWithText("bestanden ab 135").assertIsDisplayed()
    }
}
