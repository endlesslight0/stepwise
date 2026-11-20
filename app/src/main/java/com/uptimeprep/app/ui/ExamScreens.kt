package com.uptimeprep.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.engine.Response
import com.uptimeprep.app.ui.theme.Bad
import com.uptimeprep.app.ui.theme.Good
import kotlinx.coroutines.delay

/** Points as the exam prints them: whole numbers, or one decimal for half points. */
fun formatPoints(points: Double): String = if (points % 1.0 == 0.0) points.toInt().toString() else "%.1f".format(points)

/**
 * A timed test: one task after another with no feedback, a clock per section, and the section
 * ending by itself when its time is up.
 */
@Composable
fun ExamScreen(state: UiState, vm: AppViewModel) {
    val exam = state.exam ?: return
    val session = exam.session
    val item = session.current ?: return
    val section = exam.session.exam.sections[session.section]
    val part = section.parts[session.part]
    val s = LocalStrings.current
    var pending by remember(item.ref) { mutableStateOf<Response?>(null) }
    var confirmQuit by remember { mutableStateOf(false) }
    BackHandler { confirmQuit = true }

    val deadline = exam.sectionStartedAt + section.minutes * 60_000L
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // The draft travels with its task, so a draft from the task just left can't be filed under the next.
    val draft by rememberUpdatedState(item.ref to pending)
    LaunchedEffect(deadline) {
        while (true) {
            now = System.currentTimeMillis()
            if (now >= deadline) {
                vm.examTimeUp(draft.first, draft.second)
                break
            }
            delay(1_000)
        }
    }
    val left = ((deadline - now) / 1000).coerceAtLeast(0)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { confirmQuit = true }) { Icon(Icons.Filled.Close, "Quit") }
            ProgressPill(session.progress, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            StatChip(Icons.Filled.Timer, "%d:%02d".format(left / 60, left % 60), if (left < 60) Bad else MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(8.dp))
        }
        Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding, vertical = 8.dp)) {
                Tag("${section.title.uppercase()} · ${part.title.uppercase()}", MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(10.dp))
                key(item.ref) {
                    ExerciseView(
                        exercise = item.exercise,
                        locked = false,
                        hasCoach = state.hasCoach,
                        grade = vm::gradeAnswer,
                        gradeRubric = vm::gradeWithRubric,
                        onResponse = { pending = it },
                        examMode = true,
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        Row(Modifier.padding(ScreenPadding), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = vm::skipExamTask) { Text(s.skip) }
            Spacer(Modifier.width(12.dp))
            ChunkyButton(s.next, enabled = pending != null, onClick = { pending?.let(vm::answerExam) }, modifier = Modifier.weight(1f))
        }
    }

    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = { confirmQuit = false },
            title = { Text(s.examQuitTitle) },
            text = { Text(s.examQuitText) },
            confirmButton = { TextButton(onClick = { confirmQuit = false; vm.quitExam() }) { Text(s.quit, color = Bad) } },
            dismissButton = { TextButton(onClick = { confirmQuit = false }) { Text(s.keepLearning) } },
        )
    }
}

/**
 * After the clock: the learner rates each written or spoken answer they handed in (by the exam's
 * criteria, alone or with the AI coach), one at a time; then the result is shown.
 */
@Composable
fun ExamRatingScreen(state: UiState, vm: AppViewModel) {
    val exam = state.exam ?: return
    val item = exam.session.toRate.firstOrNull() ?: return
    val ex = item.exercise as OpenAnswer
    val s = LocalStrings.current
    var rating by remember(item.ref) { mutableStateOf<Response.Rated?>(null) }
    var confirmQuit by remember { mutableStateOf(false) }
    BackHandler { confirmQuit = true }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding, vertical = 12.dp)) {
            Text(s.rateTitle, style = MaterialTheme.typography.headlineSmall)
            Text(s.rateIntro(exam.session.toRate.size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            key(item.ref) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(richText(ex.prompt), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    RubricAnswerView(
                        ex, ex.grading!!, locked = false, hasCoach = state.hasCoach, grade = vm::gradeWithRubric,
                        onResponse = { rating = it as? Response.Rated },
                        fixedAnswer = exam.session.writtenText(item.ref).orEmpty(),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        Row(Modifier.padding(ScreenPadding), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.leaveExamAnswerUnrated(item.ref) }) { Text(s.skip) }
            Spacer(Modifier.width(12.dp))
            ChunkyButton(s.next, enabled = rating != null, onClick = { rating?.let { vm.rateExamAnswer(item.ref, it) } }, modifier = Modifier.weight(1f))
        }
    }

    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = { confirmQuit = false },
            title = { Text(s.rateQuitTitle) },
            text = { Text(s.rateQuitText) },
            confirmButton = { TextButton(onClick = { confirmQuit = false; vm.finishExamUnrated() }) { Text(s.rateQuitConfirm) } },
            dismissButton = { TextButton(onClick = { confirmQuit = false }) { Text(s.keepRating) } },
        )
    }
}

/** Points per section and part, and whether each section reached its pass mark. */
@Composable
fun ExamResultScreen(summary: ExamSummary, onContinue: () -> Unit) {
    val s = LocalStrings.current
    val result = summary.result
    val tint = if (result.passed) Good else Bad
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().padding(ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Icon(if (result.passed) Icons.Filled.CheckCircle else Icons.Filled.Cancel, null, tint = tint, modifier = Modifier.size(84.dp))
            Text(if (result.passed) s.passed else s.failed, style = MaterialTheme.typography.headlineMedium, color = tint)
            Text(summary.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("${formatPoints(result.points)} / ${formatPoints(result.max)}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            result.passPercent?.let { Text(s.passMark(formatPoints(result.max * it / 100)), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                result.sections.forEach { section ->
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(section.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                if (section.passPercent != null) {
                                    Icon(if (section.passed) Icons.Filled.CheckCircle else Icons.Filled.Cancel, null, tint = if (section.passed) Good else Bad)
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text("${formatPoints(section.points)} / ${formatPoints(section.max)}", fontWeight = FontWeight.Bold)
                            }
                            ProgressPill((section.points / section.max).toFloat(), Modifier.fillMaxWidth(), color = if (section.passPercent == null) MaterialTheme.colorScheme.primary else if (section.passed) Good else Bad)
                            section.passPercent?.let { percent ->
                                Text(
                                    s.passMark(formatPoints(section.max * percent / 100)),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (section.parts.size > 1) {
                                section.parts.forEach { part ->
                                    Row {
                                        Text(part.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Text("${formatPoints(part.points)} / ${formatPoints(part.max)}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("+${summary.xp} XP", style = MaterialTheme.typography.titleMedium, color = com.uptimeprep.app.ui.theme.Gold)
            if (result.mistakes.isNotEmpty()) {
                Text(s.examMistakes(result.mistakes.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ChunkyButton(s.continueLabel, onClick = onContinue)
    }
}
