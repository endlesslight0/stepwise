package com.uptimeprep.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrackChanges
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uptimeprep.app.content.Exercise
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.engine.Response
import com.uptimeprep.app.ui.theme.Bad
import com.uptimeprep.app.ui.theme.Flame
import com.uptimeprep.app.ui.theme.Gold
import com.uptimeprep.app.ui.theme.Good
import com.uptimeprep.app.ui.theme.Heart
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun SessionScreen(state: UiState, vm: AppViewModel) {
    val active = state.active ?: return
    val session = active.session
    val item = session.current ?: return
    val feedback = session.feedback
    var pending by remember(item.ref, session.turn) { mutableStateOf<Response?>(null) }
    var confirmQuit by remember { mutableStateOf(false) }
    BackHandler { confirmQuit = true }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(feedback) {
        if (feedback != null) haptics.performHapticFeedback(
            if (feedback.correct) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress,
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { confirmQuit = true }) { Icon(Icons.Filled.Close, "Quit") }
            ProgressPill(session.progress, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            if (active.kind == SessionKind.Interview) AnswerTimer(session.turn) else HeartsChip(session.hearts)
            Spacer(Modifier.width(8.dp))
        }
        Box(Modifier.weight(1f)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding, vertical = 8.dp),
            ) {
                val tag = when (active.kind) {
                    SessionKind.Review -> "PRACTICE"
                    SessionKind.Interview -> "MOCK INTERVIEW"
                    SessionKind.Lesson -> null
                }
                if (tag != null) {
                    Tag(tag, MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(10.dp))
                }
                key(item.ref, session.turn) {
                    ExerciseView(
                        exercise = item.exercise,
                        locked = feedback != null,
                        hasCoach = state.hasCoach,
                        grade = vm::gradeAnswer,
                        onResponse = { pending = it },
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        if (feedback == null) {
            Box(Modifier.padding(ScreenPadding)) {
                ChunkyButton(
                    text = if (item.exercise is OpenAnswer) "Submit self-check" else "Check",
                    enabled = pending != null,
                    onClick = { pending?.let(vm::submit) },
                )
            }
        }
        AnimatedVisibility(feedback != null, enter = slideInVertically { it }) {
            feedback?.let { fb -> FeedbackPanel(fb.correct, item.exercise, onContinue = vm::advance) }
        }
    }

    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = { confirmQuit = false },
            title = { Text("Quit this session?") },
            text = { Text("You'll lose your progress in this lesson. Hearts you've spent stay spent.") },
            confirmButton = { TextButton(onClick = { confirmQuit = false; vm.quitSession() }) { Text("Quit", color = Bad) } },
            dismissButton = { TextButton(onClick = { confirmQuit = false }) { Text("Keep learning") } },
        )
    }
}

@Composable
private fun FeedbackPanel(correct: Boolean, exercise: Exercise, onContinue: () -> Unit) {
    val color = if (correct) Good else Bad
    val title = remember(correct) { if (correct) listOf("Nice!", "Correct!", "Great job!", "Spot on!").random() else "Not quite" }
    Column(
        Modifier.fillMaxWidth()
            .background(color.copy(alpha = 0.14f).compositeOver(MaterialTheme.colorScheme.surface))
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (correct) Icons.Filled.CheckCircle else Icons.Filled.Cancel, null, tint = color, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = color)
        }
        // Capped and scrollable so the button always stays on screen.
        Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
            if (!correct && exercise !is OpenAnswer) {
                Text("Correct answer:", fontWeight = FontWeight.Bold, color = color)
                Text(exercise.correctAnswerText(), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
            }
            if (exercise.explain.isNotBlank()) Text(richText(exercise.explain), style = MaterialTheme.typography.bodyMedium)
            if (!correct) {
                Spacer(Modifier.height(6.dp))
                Text("You'll see this one again at the end.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ChunkyButton(if (correct) "Continue" else "Got it", onClick = onContinue, color = color)
    }
}

@Composable
fun SummaryScreen(summary: SessionSummary, onContinue: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val scale by animateFloatAsState(if (started) 1f else 0.4f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "scale")

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()
            .padding(ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        val (icon, tint, title) = when {
            summary.outOfHearts -> Triple(Icons.Filled.HeartBroken, Heart, "Out of hearts")
            summary.perfect -> Triple(Icons.Filled.EmojiEvents, Gold, "Flawless!")
            summary.kind == SessionKind.Review -> Triple(Icons.Filled.Bolt, MaterialTheme.colorScheme.secondary, "Practice complete!")
            summary.kind == SessionKind.Interview -> Triple(Icons.Filled.RecordVoiceOver, MaterialTheme.colorScheme.secondary, "Mock interview done!")
            else -> Triple(Icons.Filled.EmojiEvents, MaterialTheme.colorScheme.primary, "Lesson complete!")
        }
        Box(
            Modifier.size(140.dp).scale(scale).clip(CircleShape).background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = tint, modifier = Modifier.size(84.dp)) }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = tint, textAlign = TextAlign.Center)
        Text(summary.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (summary.outOfHearts) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Hearts refill over time. Practise your past mistakes to earn hearts back — practice never costs hearts.",
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("TOTAL XP", "+${summary.xp}", Gold, Icons.Filled.Bolt, Modifier.weight(1f))
                StatTile("ACCURACY", "${(summary.accuracy * 100).roundToInt()}%", Good, Icons.Filled.TrackChanges, Modifier.weight(1f))
                StatTile("STREAK", "${summary.streak}", Flame, Icons.Filled.LocalFireDepartment, Modifier.weight(1f))
            }
            Spacer(Modifier.height(20.dp))
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (summary.goalJustReached) "🎉 Daily goal reached!" else "Daily goal",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    ProgressPill(summary.todayXp.toFloat() / summary.dailyGoal, Modifier.fillMaxWidth(), color = Gold)
                    Text("${summary.todayXp} / ${summary.dailyGoal} XP today", style = MaterialTheme.typography.bodyMedium)
                    if (summary.mistakes > 0) {
                        Text(
                            "${summary.mistakes} missed ${if (summary.mistakes == 1) "question was" else "questions were"} added to your practice deck.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        ChunkyButton("Continue", onClick = onContinue)
    }
}

@Composable
fun StatTile(label: String, value: String, color: Color, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(color)
            .padding(start = 2.dp, end = 2.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            Text(value, color = color, style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Counts down a mock-interview answer's time budget; it only warns, it never cuts the answer off. */
@Composable
private fun AnswerTimer(turn: Int) {
    var left by remember(turn) { mutableIntStateOf(ANSWER_SECONDS) }
    LaunchedEffect(turn) {
        while (true) {
            delay(1_000)
            left -= 1
        }
    }
    val over = left < 0
    StatChip(
        Icons.Filled.Timer,
        if (over) "+%d:%02d".format(-left / 60, -left % 60) else "%d:%02d".format(left / 60, left % 60),
        if (over) Heart else MaterialTheme.colorScheme.secondary,
    )
}

private const val ANSWER_SECONDS = 180
