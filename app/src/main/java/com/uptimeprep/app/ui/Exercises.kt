package com.uptimeprep.app.ui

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.uptimeprep.app.ai.AnswerFeedback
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
import com.uptimeprep.app.engine.AnswerChecker
import com.uptimeprep.app.engine.Response
import kotlinx.coroutines.launch

/** Short instruction shown above the prompt. */
fun Exercise.instruction(): String = when (this) {
    is Choice -> "Select the correct answer"
    is MultiChoice -> "Select all that apply"
    is Fill -> "Fill in the blank"
    is Build -> "Build the answer"
    is Order -> "Put these in the right order"
    is Match -> "Tap the matching pairs"
    is Categorize -> "Sort each item"
    is OpenAnswer -> "Interview question"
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
    ExerciseKind.Open -> "Interview questions"
}

fun ExerciseKind.description(): String = when (this) {
    ExerciseKind.Choice -> "Pick the one correct answer."
    ExerciseKind.Multi -> "Pick every correct answer."
    ExerciseKind.Fill -> "Complete a sentence with the right term."
    ExerciseKind.Build -> "Assemble a command from tokens."
    ExerciseKind.Order -> "Put a procedure's steps in order."
    ExerciseKind.Match -> "Pair terms with their meanings."
    ExerciseKind.Categorize -> "Sort items into groups."
    ExerciseKind.Open -> "Answer as in an interview, then check the rubric."
}

/** Human-readable correct answer for the feedback panel. */
fun Exercise.correctAnswerText(): String = when (this) {
    is Choice -> options[answer]
    is Fill -> options[answer]
    is MultiChoice -> answers.sorted().joinToString("\n") { "• ${options[it]}" }
    is Build -> answer.joinToString(" ")
    is Order -> items.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
    is Match -> pairs.joinToString("\n") { "${it.left} → ${it.right}" }
    is Categorize -> items.joinToString("\n") { "${it.text} → ${categories[it.category]}" }
    is OpenAnswer -> "Cover at least ${AnswerChecker.requiredKeyPoints(this)} of ${keyPoints.size} key points."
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
    onResponse: (Response?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(exercise.instruction(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (exercise !is Fill) PromptText(exercise.prompt)
        when (exercise) {
            is Choice -> ChoiceView(exercise.options, exercise.answer, locked, onResponse)
            is Fill -> FillView(exercise, locked, onResponse)
            is MultiChoice -> MultiView(exercise, locked, onResponse)
            is Build -> TokenBuilder(exercise.answer + exercise.distractors, vertical = false, locked, onResponse)
            is Order -> TokenBuilder(exercise.items, vertical = true, locked, onResponse)
            is Match -> MatchView(exercise, locked, onResponse)
            is Categorize -> CategorizeView(exercise, locked, onResponse)
            is OpenAnswer -> OpenAnswerView(exercise, locked, hasCoach, grade, onResponse)
        }
    }
}

@Composable
private fun PromptText(prompt: String) {
    Text(richText(prompt), style = MaterialTheme.typography.titleLarge)
}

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
                if (vertical) "Tap steps below in order" else "Tap tokens below",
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
            if (pendingLeft != null) "Now tap its match on the right" else "Tap a term on the left, then its match. Tap a pair to undo.",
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
    fun report() = onResponse(if (revealed) Response.Covered(covered.toSet()) else null)

    LaunchedEffect(revealed) { report() }

    OutlinedTextField(
        value = answer,
        onValueChange = { answer = it },
        enabled = !locked && !revealed,
        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
        placeholder = { Text("Type your answer, or answer out loud and then reveal the rubric…") },
    )
    if (!revealed) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { revealed = true }, modifier = Modifier.weight(1f)) { Text("Self-check") }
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
                                }
                                .onFailure { error = it.message ?: "Coach unavailable" }
                            loading = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else { Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("AI coach") }
                }
            }
        }
        if (loading) Text("Your interviewer is reading your answer…", style = MaterialTheme.typography.bodySmall)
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
                            Text("Coach score: ${fb.score}/100", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("👍 ${fb.strengths}", style = MaterialTheme.typography.bodyMedium)
                        Text("🎯 ${fb.improvements}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Text(
                "Tick the key points your answer covered (need ${AnswerChecker.requiredKeyPoints(ex)}):",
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
            TextButton(onClick = { showModel = !showModel }) { Text(if (showModel) "Hide model answer" else "Show model answer") }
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
