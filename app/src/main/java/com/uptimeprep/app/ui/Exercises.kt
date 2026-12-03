package com.uptimeprep.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.uptimeprep.app.ai.AnswerFeedback
import com.uptimeprep.app.ai.RubricFeedback
import com.uptimeprep.app.audio.Dictation
import com.uptimeprep.app.audio.ScriptPlayer
import com.uptimeprep.app.content.Build
import com.uptimeprep.app.content.Categorize
import com.uptimeprep.app.content.Choice
import com.uptimeprep.app.content.Exercise
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.content.Fill
import com.uptimeprep.app.content.Match
import com.uptimeprep.app.content.MultiChoice
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Order
import com.uptimeprep.app.content.Passage
import com.uptimeprep.app.content.PassageQuestion
import com.uptimeprep.app.content.Rubric
import com.uptimeprep.app.engine.AnswerChecker
import com.uptimeprep.app.engine.Response
import com.uptimeprep.app.engine.Rubrics
import java.util.Locale
import kotlinx.coroutines.launch

/** Short instruction shown above the prompt. */
fun Exercise.instruction(s: Strings = En): String = when (this) {
    is Choice -> s.choose
    is MultiChoice -> s.chooseAll
    is Fill -> s.fillBlank
    is Build -> s.build
    is Order -> s.order
    is Match -> s.match
    is Categorize -> s.categorize
    is OpenAnswer -> if (speak) s.speak else s.openQuestion
    is Passage -> if (audio.isEmpty()) s.read else s.listen
}

/** Settings name and one-line description of an exercise kind. */
fun ExerciseKind.title(): String = when (this) {
    ExerciseKind.Choice -> "Single choice"
    ExerciseKind.Multi -> "Select all"
    ExerciseKind.Fill -> "Fill the blank"
    ExerciseKind.Build -> "Build a command"
    ExerciseKind.Order -> "Order the steps"
    ExerciseKind.Match -> "Match pairs"
    ExerciseKind.Categorize -> "Sort into categories"
    ExerciseKind.Open -> "Open answers"
    ExerciseKind.Read -> "Reading"
    ExerciseKind.Listen -> "Listening"
    ExerciseKind.Speak -> "Speaking"
}

fun ExerciseKind.description(): String = when (this) {
    ExerciseKind.Choice -> "Pick the one correct answer."
    ExerciseKind.Multi -> "Pick every correct answer."
    ExerciseKind.Fill -> "Complete a sentence with the right term."
    ExerciseKind.Build -> "Assemble a command from tokens."
    ExerciseKind.Order -> "Put a procedure's steps in order."
    ExerciseKind.Match -> "Pair terms with their meanings."
    ExerciseKind.Categorize -> "Sort items into groups."
    ExerciseKind.Open -> "Answer in your own words, then check the rubric."
    ExerciseKind.Read -> "Read a text and answer its questions."
    ExerciseKind.Listen -> "Hear a text read aloud, then answer. Switch off when you can't use sound."
    ExerciseKind.Speak -> "Answer out loud; the phone writes it down (or type). Switch off when you can't talk."
}

/** Human-readable correct answer for the feedback panel. */
fun Exercise.correctAnswerText(s: Strings = En): String = when (this) {
    is Choice -> options[answer]
    is Fill -> options[answer]
    is MultiChoice -> answers.sorted().joinToString("\n") { "• ${options[it]}" }
    is Build -> answer.joinToString(" ")
    is Order -> items.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
    is Match -> pairs.joinToString("\n") { "${it.left} → ${it.right}" }
    is Categorize -> items.joinToString("\n") { "${it.text} → ${categories[it.category]}" }
    is OpenAnswer -> s.coverKeyPoints(AnswerChecker.requiredKeyPoints(this), keyPoints.size)
    // Short labels ("(21)", "Text 1") name the question; long ones are replaced by its position.
    is Passage -> questions.mapIndexed { i, q ->
        "${if (q.text.length <= 10) q.text else "${i + 1}."} ${optionsOf(q)[q.answer]}"
    }.joinToString("\n")
}

/**
 * Renders one exercise. Reports the learner's current [Response] via [onResponse]
 * (null while incomplete). [locked] freezes input after the answer was checked.
 */
@Composable
fun ExerciseView(
    exercise: Exercise,
    locked: Boolean,
    hasCoach: Boolean,
    grade: suspend (OpenAnswer, String) -> Result<AnswerFeedback>,
    gradeRubric: suspend (OpenAnswer, String) -> Result<RubricFeedback>,
    onResponse: (Response?) -> Unit,
    /** In a timed test, rated answers are only handed in; they're rated after the test. */
    examMode: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(exercise.instruction(LocalStrings.current), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (exercise !is Fill) PromptText(exercise.prompt)
        when (exercise) {
            is Choice -> ChoiceView(exercise.options, exercise.answer, locked, onResponse)
            is Fill -> FillView(exercise, locked, onResponse)
            is MultiChoice -> MultiView(exercise, locked, onResponse)
            is Build -> TokenBuilder(exercise.answer + exercise.distractors, vertical = false, locked, onResponse)
            is Order -> TokenBuilder(exercise.items, vertical = true, locked, onResponse)
            is Match -> MatchView(exercise, locked, onResponse)
            is Categorize -> CategorizeView(exercise, locked, onResponse)
            is OpenAnswer -> when (val rubric = exercise.grading) {
                null -> OpenAnswerView(exercise, locked, hasCoach, grade, onResponse)
                else -> if (examMode) HandInView(exercise, onResponse) else RubricAnswerView(exercise, rubric, locked, hasCoach, gradeRubric, onResponse)
            }
            is Passage -> PassageView(exercise, locked, onResponse)
        }
    }
}

@Composable
private fun PromptText(prompt: String) {
    // Exam tasks run to a paragraph or more; at title size they'd push the answer off screen.
    val style = if (prompt.length > LONG_PROMPT) MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium) else MaterialTheme.typography.titleLarge
    Text(richText(prompt), style = style)
}

private const val LONG_PROMPT = 160

@Composable
private fun ChoiceView(options: List<String>, answer: Int, locked: Boolean, onResponse: (Response?) -> Unit) {
    val order = remember { options.indices.shuffled() }
    var selected by remember { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        order.forEach { i ->
            OptionCard(
                selected = selected == i,
                enabled = !locked,
                accent = if (locked && selected == i) (if (i == answer) com.uptimeprep.app.ui.theme.Good else com.uptimeprep.app.ui.theme.Bad) else MaterialTheme.colorScheme.primary,
                onClick = { selected = i; onResponse(Response.Picked(i)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(options[i], style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FillView(ex: Fill, locked: Boolean, onResponse: (Response?) -> Unit) {
    val order = remember { ex.options.indices.shuffled() }
    var selected by remember { mutableStateOf<Int?>(null) }
    val (before, after) = ex.prompt.split("___").let { it[0] to it.getOrElse(1) { "" } }
    val filled = selected?.let { ex.options[it] } ?: "_______"
    Text(
        buildAnnotatedString {
            append(before)
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)) { append(filled) }
            append(after)
        },
        style = MaterialTheme.typography.titleLarge,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        order.forEach { i ->
            OptionCard(selected = selected == i, enabled = !locked, onClick = { selected = i; onResponse(Response.Picked(i)) }) {
                Text(ex.options[i], fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MultiView(ex: MultiChoice, locked: Boolean, onResponse: (Response?) -> Unit) {
    val order = remember { ex.options.indices.shuffled() }
    val selected = remember { mutableStateListOf<Int>() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        order.forEach { i ->
            val on = i in selected
            OptionCard(
                selected = on,
                enabled = !locked,
                onClick = {
                    if (on) selected.remove(i) else selected.add(i)
                    onResponse(if (selected.isEmpty()) null else Response.PickedMany(selected.toSet()))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, null,
                        tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(ex.options[i], style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/** Tap tokens from a shuffled bank to build a sequence (commands) or an ordering (steps). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TokenBuilder(tokens: List<String>, vertical: Boolean, locked: Boolean, onResponse: (Response?) -> Unit) {
    val bank = remember { tokens.indices.shuffled() }
    val picked = remember { mutableStateListOf<Int>() }
    fun report() = onResponse(
        if (picked.isEmpty() || (vertical && picked.size < tokens.size)) null else Response.Sequence(picked.map { tokens[it] }),
    )
    val mono = !vertical

    @Composable
    fun Token(i: Int, inAnswer: Boolean, modifier: Modifier = Modifier) {
        OptionCard(
            selected = inAnswer,
            enabled = !locked,
            onClick = {
                if (inAnswer) picked.remove(i) else picked.add(i)
                report()
            },
            modifier = modifier,
        ) {
            val label = if (vertical && inAnswer) "${picked.indexOf(i) + 1}. ${tokens[i]}" else tokens[i]
            Text(label, fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default, fontWeight = FontWeight.SemiBold)
        }
    }

    // Answer area
    Box(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(14.dp))
            .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        if (picked.isEmpty()) {
            Text(
                if (vertical) LocalStrings.current.tapSteps else LocalStrings.current.tapTokens,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterStart),
            )
        } else if (vertical) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { picked.toList().forEach { Token(it, true, Modifier.fillMaxWidth()) } }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                picked.toList().forEach { Token(it, true) }
            }
        }
    }
    HorizontalDivider()
    val remaining = bank.filter { it !in picked }
    if (vertical) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { remaining.forEach { Token(it, false, Modifier.fillMaxWidth()) } }
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            remaining.forEach { Token(it, false) }
        }
    }
}

private val PairColors = listOf(
    Color(0xFF6366F1), Color(0xFF0EA5A4), Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF10B981),
)

@Composable
private fun MatchView(ex: Match, locked: Boolean, onResponse: (Response?) -> Unit) {
    val rightOrder = remember { ex.pairs.indices.shuffled() }
    val pairs = remember { mutableStateMapOf<Int, Int>() } // left index -> right index
    var pendingLeft by remember { mutableStateOf<Int?>(null) }
    fun colorOf(left: Int): Color = PairColors[pairs.keys.sorted().indexOf(left) % PairColors.size]
    fun report() = onResponse(if (pairs.size == ex.pairs.size) Response.Paired(pairs.toMap()) else null)

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ex.pairs.forEachIndexed { l, pair ->
                val paired = l in pairs
                OptionCard(
                    selected = paired || pendingLeft == l,
                    enabled = !locked,
                    accent = if (paired) colorOf(l) else MaterialTheme.colorScheme.primary,
                    onClick = {
                        if (paired) { pairs.remove(l); report() } else pendingLeft = if (pendingLeft == l) null else l
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(pair.left, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rightOrder.forEach { r ->
                val owner = pairs.entries.firstOrNull { it.value == r }?.key
                OptionCard(
                    selected = owner != null,
                    enabled = !locked,
                    accent = owner?.let { colorOf(it) } ?: MaterialTheme.colorScheme.primary,
                    onClick = {
                        when {
                            owner != null -> pairs.remove(owner)
                            pendingLeft != null -> { pairs[pendingLeft!!] = r; pendingLeft = null }
                        }
                        report()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(ex.pairs[r].right, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
    if (!locked) {
        Text(
            if (pendingLeft != null) LocalStrings.current.matchNext else LocalStrings.current.matchHint,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorizeView(ex: Categorize, locked: Boolean, onResponse: (Response?) -> Unit) {
    val chosen = remember { mutableStateMapOf<Int, Int>() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ex.items.forEachIndexed { i, item ->
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.text, style = MaterialTheme.typography.bodyLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ex.categories.forEachIndexed { c, name ->
                            OptionCard(
                                selected = chosen[i] == c,
                                enabled = !locked,
                                onClick = {
                                    chosen[i] = c
                                    onResponse(if (chosen.size == ex.items.size) Response.Categorized(ex.items.indices.map { chosen[it]!! }) else null)
                                },
                            ) { Text(name, style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenAnswerView(
    ex: OpenAnswer,
    locked: Boolean,
    hasCoach: Boolean,
    grade: suspend (OpenAnswer, String) -> Result<AnswerFeedback>,
    onResponse: (Response?) -> Unit,
) {
    var answer by rememberSaveable { mutableStateOf("") }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<AnswerFeedback?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val covered = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) { mutableStateListOf<Int>() }
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    fun report() = onResponse(if (revealed) Response.Covered(covered.toSet()) else null)

    LaunchedEffect(revealed) { report() }

    AnswerField(answer, { answer = it }, enabled = !locked && !revealed, speak = ex.speak, minHeight = 140.dp)
    if (!revealed) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Self-check waits for a coach request in flight, so the coach can't overwrite a rating later.
            OutlinedButton(onClick = { revealed = true }, enabled = !loading, modifier = Modifier.weight(1f)) { Text(s.selfCheck) }
            if (hasCoach) {
                OutlinedButton(
                    enabled = answer.isNotBlank() && !loading,
                    onClick = {
                        loading = true; error = null
                        scope.launch {
                            grade(ex, answer)
                                .onSuccess { fb ->
                                    feedback = fb
                                    covered.clear(); covered.addAll(fb.covered)
                                    revealed = true
                                    report()
                                }
                                .onFailure { error = it.message ?: s.coachUnavailable }
                            loading = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else { Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(s.coachButton) }
                }
            }
        }
        if (loading) Text(s.coachReading, style = MaterialTheme.typography.bodySmall)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
    AnimatedVisibility(revealed) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            feedback?.let { fb ->
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(6.dp))
                            Text(s.coachScore(fb.score), style = MaterialTheme.typography.titleMedium)
                        }
                        Text("👍 ${fb.strengths}", style = MaterialTheme.typography.bodyMedium)
                        Text("🎯 ${fb.improvements}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Text(
                s.tickKeyPoints(AnswerChecker.requiredKeyPoints(ex)),
                style = MaterialTheme.typography.titleMedium,
            )
            ex.keyPoints.forEachIndexed { i, point ->
                val on = i in covered
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !locked) { if (on) covered.remove(i) else covered.add(i); report() }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        if (on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, null,
                        tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(point, style = MaterialTheme.typography.bodyMedium)
                }
            }
            var showModel by remember { mutableStateOf(false) }
            TextButton(onClick = { showModel = !showModel }) { Text(if (showModel) s.hideModel else s.showModel) }
            AnimatedVisibility(showModel) {
                Text(
                    richText(ex.modelAnswer),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/**
 * A text and its questions. Short option lists (richtig/falsch, a/b/c) are chips; long shared ones
 * (headlines, ads, a word bank) open inline under the question, so the text stays in view.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PassageView(ex: Passage, locked: Boolean, onResponse: (Response?) -> Unit) {
    val picks = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        MutableList<Int?>(ex.questions.size) { null }.toMutableStateList()
    }
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    // Partial answers are reported too (-1 = blank): a lesson only checks complete ones, but a test
    // whose time runs out keeps them.
    fun report() = onResponse(if (picks.all { it == null }) null else Response.Answers(picks.map { it ?: -1 }))
    // Picks restored after the activity is recreated must reach the screen's pending answer again.
    LaunchedEffect(Unit) { report() }

    if (ex.audio.isEmpty()) {
        TextCard(ex.text)
    } else {
        ListenPanel(ex, locked)
    }
    ex.questions.forEachIndexed { i, q ->
        val options = ex.optionsOf(q)
        val pick = picks[i]
        val accent = when {
            !locked || pick == null -> MaterialTheme.colorScheme.primary
            pick == q.answer -> com.uptimeprep.app.ui.theme.Good
            else -> com.uptimeprep.app.ui.theme.Bad
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Content numbers its own questions ("1. …", "(21)") the way the exam does.
            if (q.text.isNotBlank()) Text(richText(q.text), style = MaterialTheme.typography.titleMedium)
            if (isShortList(options)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEachIndexed { o, option ->
                        OptionCard(
                            selected = pick == o, enabled = !locked, accent = if (pick == o) accent else MaterialTheme.colorScheme.primary,
                            onClick = { picks[i] = o; report() },
                        ) { Text(option, fontWeight = FontWeight.SemiBold) }
                    }
                }
            } else {
                OptionCard(
                    selected = pick != null, enabled = !locked, accent = accent,
                    onClick = { open = if (open == i) null else i },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(pick?.let { options[it] } ?: LocalStrings.current.pickOption, style = MaterialTheme.typography.bodyLarge) }
                AnimatedVisibility(open == i && !locked) {
                    Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        options.forEachIndexed { o, option ->
                            OptionCard(
                                selected = pick == o,
                                onClick = { picks[i] = o; open = null; report() },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(option, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        }
    }
}

/** Options short enough to sit side by side as chips. */
private fun isShortList(options: List<String>): Boolean = options.size <= 4 && options.all { it.length <= 24 }

@Composable
private fun TextCard(text: String, title: String? = null) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (title != null) Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(richText(text), style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * Plays a listening script up to its play limit. The script itself stays hidden until the answer is
 * checked (or, without a usable voice, until the learner chooses to read it).
 */
@Composable
private fun ListenPanel(ex: Passage, locked: Boolean) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var ready by remember { mutableStateOf<Boolean?>(null) }
    var playing by remember { mutableStateOf(false) }
    var played by rememberSaveable { mutableIntStateOf(0) }
    var readInstead by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val player = remember { ScriptPlayer(context, Locale.forLanguageTag(s.language)) { ready = it } }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(locked) { if (locked) { player.stop(); playing = false } }
    // Leaving the app (Home, screen off, a call) stops the script rather than reading on in the
    // background, and the interrupted play doesn't count.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (playing) {
            player.stop()
            playing = false
            played--
        }
    }

    val left = ex.plays - played
    if (!locked && !readInstead && left <= 0 && !playing) {
        Text(s.noPlaysLeft, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else if (!locked && !readInstead) {
        ChunkyButton(
            text = if (playing) s.playing else s.play(left),
            enabled = ready == true && !playing,
            color = MaterialTheme.colorScheme.secondary,
            onClick = {
                if (player.play(ex.audio) { playing = false }) {
                    played++
                    playing = true
                    failed = false
                } else {
                    failed = true
                }
            },
        )
        if (ready == false || failed) {
            Text(if (failed) s.playFailed else s.ttsMissing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { readInstead = true }) { Text(s.showTranscript) }
        }
    }
    if (locked || readInstead) {
        TextCard(ex.audio.joinToString("\n") { if (it.speaker.isBlank()) it.text else "**${it.speaker}:** ${it.text}" }, s.transcript)
    }
}

/**
 * An open answer graded like the exam: the learner (or the AI coach) ticks the key points covered,
 * which set the content criterion, and picks a level for each other criterion; the points and the
 * pass mark update as they go.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RubricAnswerView(
    ex: OpenAnswer,
    rubric: Rubric,
    locked: Boolean,
    hasCoach: Boolean,
    grade: suspend (OpenAnswer, String) -> Result<RubricFeedback>,
    onResponse: (Response?) -> Unit,
    /** An answer already handed in (in a test), to be rated but not changed. */
    fixedAnswer: String? = null,
) {
    val s = LocalStrings.current
    var answer by rememberSaveable { mutableStateOf(fixedAnswer.orEmpty()) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<RubricFeedback?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val intListSaver = listSaver<MutableList<Int>, Int>(save = { it.toList() }, restore = { it.toMutableStateList() })
    val covered = rememberSaveable(saver = intListSaver) { mutableStateListOf() }
    val bonuses = rememberSaveable(saver = intListSaver) { mutableStateListOf() }
    // -1 = not rated yet.
    val levels = rememberSaveable(saver = intListSaver) { MutableList(rubric.criteria.size) { -1 }.toMutableStateList() }
    val scope = rememberCoroutineScope()

    fun rating(): Response.Rated? {
        val all = rubric.criteria.mapIndexed { i, c ->
            if (c.fromKeyPoints) Rubrics.levelFromKeyPoints(c, covered.size, ex.keyPoints.size) else levels[i]
        }
        return if (all.any { it < 0 }) null else Response.Rated(all, bonuses.toSet())
    }
    fun report() = onResponse(if (revealed) rating() else null)
    LaunchedEffect(revealed) { report() }

    AnswerField(answer, { answer = it }, enabled = fixedAnswer == null && !locked && !revealed, speak = ex.speak, minHeight = 220.dp, countWords = true)
    if (!revealed) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Self-check waits for a coach request in flight, so the coach can't overwrite a rating later.
            OutlinedButton(onClick = { revealed = true }, enabled = !loading, modifier = Modifier.weight(1f)) { Text(s.selfCheck) }
            if (hasCoach) {
                OutlinedButton(
                    enabled = answer.isNotBlank() && !loading,
                    onClick = {
                        loading = true; error = null
                        scope.launch {
                            grade(ex, answer)
                                .onSuccess { fb ->
                                    feedback = fb
                                    covered.clear(); covered.addAll(fb.covered)
                                    bonuses.clear(); bonuses.addAll(fb.bonuses)
                                    fb.levels.forEachIndexed { i, l -> if (i in levels.indices && l >= 0) levels[i] = l }
                                    revealed = true
                                    report() // the rating on screen is the one handed in, even if already revealed
                                }
                                .onFailure { error = it.message ?: s.coachUnavailable }
                            loading = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else { Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(s.coachButton) }
                }
            }
        }
        if (loading) Text(s.coachReading, style = MaterialTheme.typography.bodySmall)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
    AnimatedVisibility(revealed) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            feedback?.let { fb ->
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("👍 ${fb.strengths}", style = MaterialTheme.typography.bodyMedium)
                        Text("🎯 ${fb.improvements}", style = MaterialTheme.typography.bodyMedium)
                        if (fb.corrections.isNotEmpty()) {
                            Text(s.correctionsTitle, style = MaterialTheme.typography.titleSmall)
                            fb.corrections.forEach { c ->
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = com.uptimeprep.app.ui.theme.Bad)) { append(c.original) }
                                        append(" → ")
                                        withStyle(SpanStyle(color = com.uptimeprep.app.ui.theme.Good, fontWeight = FontWeight.SemiBold)) { append(c.corrected) }
                                        if (c.note.isNotBlank()) append("  (${c.note})")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
            Text(s.rateYourself, style = MaterialTheme.typography.titleMedium)
            rubric.criteria.forEachIndexed { i, criterion ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(criterion.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (criterion.fromKeyPoints) {
                        Text(s.keyPointsTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ex.keyPoints.forEachIndexed { k, point ->
                            CheckRow(point, k in covered, enabled = !locked) { on ->
                                if (on) covered.add(k) else covered.remove(k)
                                report()
                            }
                        }
                        val level = criterion.levels[Rubrics.levelFromKeyPoints(criterion, covered.size, ex.keyPoints.size)]
                        Text("→ ${level.label}: ${level.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            criterion.levels.forEachIndexed { l, level ->
                                OptionCard(selected = levels[i] == l, enabled = !locked, onClick = { levels[i] = l; report() }) {
                                    Text(level.label, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        criterion.levels.getOrNull(levels[i])?.let {
                            Text(it.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (rubric.criteria.none { it.fromKeyPoints }) {
                // Not scored directly, but a quick check before rating the task's fulfilment.
                Text(s.checklistTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                ex.keyPoints.forEachIndexed { k, point ->
                    CheckRow(point, k in covered, enabled = !locked) { on -> if (on) covered.add(k) else covered.remove(k) }
                }
            }
            if (rubric.bonuses.isNotEmpty()) {
                Text(s.bonusTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                rubric.bonuses.forEachIndexed { b, bonus ->
                    CheckRow(bonus, b in bonuses, enabled = !locked) { on ->
                        if (on) bonuses.add(b) else bonuses.remove(b)
                        report()
                    }
                }
            }
            rating()?.let { r ->
                val points = Rubrics.points(rubric, r)
                val pass = (rubric.maxPoints * rubric.passPercent + 99) / 100
                Text(
                    s.rubricPoints(points, rubric.maxPoints, pass),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (points >= pass) com.uptimeprep.app.ui.theme.Good else com.uptimeprep.app.ui.theme.Bad,
                )
            }
            var showModel by remember { mutableStateOf(false) }
            TextButton(onClick = { showModel = !showModel }) { Text(if (showModel) s.hideModel else s.showModel) }
            AnimatedVisibility(showModel) { TextCard(ex.modelAnswer) }
        }
    }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = enabled) { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            if (checked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * The text field for open answers. For speaking tasks it has a microphone: dictated words are
 * appended to what is already there, so the learner can speak in several goes and fix things by typing.
 */
@Composable
private fun AnswerField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    speak: Boolean,
    minHeight: Dp,
    countWords: Boolean = false,
    placeholder: String? = null,
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val dictation = remember(speak) { if (speak) Dictation(context, s.speechTag) else null }
    DisposableEffect(dictation) { onDispose { dictation?.release() } }
    var listening by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(value)
    var base by remember { mutableStateOf("") }

    val active by rememberUpdatedState(enabled)
    fun listen() {
        base = current.trimEnd()
        listening = true
        dictation?.start(
            // Results that arrive after the answer was handed in are dropped.
            onText = { text, _ -> if (active) onValueChange(listOf(base, text).filter { it.isNotBlank() }.joinToString(" ")) },
            onEnd = { listening = false },
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) listen()
    }
    LaunchedEffect(enabled) { if (!enabled && listening) dictation?.stop() }
    // The microphone is only for the visible app: leaving it ends dictation, keeping what was heard.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (listening) dictation?.stop() }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        // While dictating, the recognizer owns the text; typing resumes when it stops.
        enabled = enabled && !listening,
        modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
        placeholder = { Text(placeholder ?: if (speak) s.speakPlaceholder else s.openPlaceholder) },
        supportingText = if (countWords) ({ Text(s.words(value.split(Regex("\\s+")).count { it.isNotBlank() })) }) else null,
    )
    if (speak && enabled) {
        when {
            dictation?.available != true -> Text(s.noRecognizer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                ChunkyButton(
                    text = if (listening) s.micListening else s.micStart,
                    color = if (listening) com.uptimeprep.app.ui.theme.Bad else MaterialTheme.colorScheme.secondary,
                    onClick = {
                        when {
                            listening -> dictation.stop()
                            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> listen()
                            else -> permission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                )
                if (denied) Text(s.micDenied, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** A rated task in a timed test: write or dictate the answer and hand it in; rating comes after the test. */
@Composable
private fun HandInView(ex: OpenAnswer, onResponse: (Response?) -> Unit) {
    var answer by rememberSaveable { mutableStateOf("") }
    // A text restored after the activity is recreated is handed in again.
    LaunchedEffect(Unit) { if (answer.isNotBlank()) onResponse(Response.Written(answer)) }
    AnswerField(
        answer,
        { answer = it; onResponse(if (it.isBlank()) null else Response.Written(it)) },
        enabled = true, speak = ex.speak, minHeight = 220.dp, countWords = true,
        placeholder = if (ex.speak) LocalStrings.current.speakPlaceholder else LocalStrings.current.handInPlaceholder,
    )
}
