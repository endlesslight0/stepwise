package com.uptimeprep.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.Track
import com.uptimeprep.app.engine.LessonSession
import com.uptimeprep.app.ui.theme.Gold
import com.uptimeprep.app.ui.theme.Heart
import com.uptimeprep.app.ui.theme.Locked
import kotlin.math.sin

@Composable
fun StatsBar(state: UiState) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Uptime", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StreakChip(state.progress.streak(state.today))
            StatChip(Icons.Filled.Bolt, "${state.progress.totalXp}", Gold)
            HeartsChip(if (state.settings.heartsEnabled) state.hearts else null)
        }
    }
}

@Composable
fun LearnScreen(state: UiState, vm: AppViewModel) {
    val p = state.progress
    val due = p.dueReviews(state.today).size
    val practiceCount = vm.practiceItemCount()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(ScreenPadding),
        verticalArrangement = Gap,
    ) {
        item { DailyGoalCard(state) }
        item {
            SectionCard(Modifier.clickable(enabled = practiceCount > 0) { vm.startPractice() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.FitnessCenter, null, tint = MaterialTheme.colorScheme.secondary) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Practice", style = MaterialTheme.typography.titleMedium)
                        Text(
                            when {
                                due > 0 -> "$due missed ${if (due == 1) "question is" else "questions are"} due for review"
                                practiceCount > 0 -> "Sharpen what you've learned. Earns a heart back."
                                else -> "Complete a lesson to unlock practice"
                            },
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (due > 0) Tag("$due DUE", MaterialTheme.colorScheme.secondary)
                }
            }
        }
        item { Text("Tracks", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp)) }
        items(vm.content.tracks, key = { it.id }) { track -> TrackCard(track, state, onClick = { vm.open(Screen.Track(track.id)) }) }
    }
}

@Composable
private fun DailyGoalCard(state: UiState) {
    val today = state.progress.xpOn(state.today)
    val goal = state.settings.dailyGoalXp
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily goal", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("$today / $goal XP", style = MaterialTheme.typography.titleMedium, color = Gold)
            }
            ProgressPill(today.toFloat() / goal, Modifier.fillMaxWidth(), color = Gold)
            val streak = state.progress.streak(state.today)
            Text(
                when {
                    today >= goal -> "Goal complete. Your future interviewer thanks you."
                    today > 0 -> "Keep going: ${goal - today} XP to go."
                    streak > 0 -> "Practise today to keep your $streak-day streak."
                    else -> "One short lesson a day adds up fast."
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TrackCard(track: Track, state: UiState, onClick: () -> Unit) {
    val color = parseColor(track.color)
    val lessons = track.lessons
    val done = lessons.count { state.progress.isCompleted(it.id) }
    SectionCard(Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(color),
                contentAlignment = Alignment.Center,
            ) { Icon(trackIcon(track.icon), null, tint = Color.White, modifier = Modifier.size(30.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(track.title, style = MaterialTheme.typography.titleMedium)
                Text(track.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressPill(done.toFloat() / lessons.size, Modifier.weight(1f), color = color, height = 10.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("$done/${lessons.size}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackScreen(trackId: String, state: UiState, vm: AppViewModel) {
    val track = vm.content.tracks.first { it.id == trackId }
    val color = parseColor(track.color)
    var selected by remember { mutableStateOf<Lesson?>(null) }
    var outOfHearts by remember { mutableStateOf(false) }
    val firstOpen = track.lessons.firstOrNull { !state.progress.isCompleted(it.id) && state.progress.isUnlocked(track, it.id) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(track.title) },
            navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = color, titleContentColor = Color.White, navigationIconContentColor = Color.White),
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            track.units.forEachIndexed { u, unit ->
                item(key = unit.id) {
                    Column(
                        Modifier.fillMaxWidth().padding(ScreenPadding).clip(RoundedCornerShape(16.dp)).background(color.darker(0.1f)).padding(16.dp),
                    ) {
                        Text("UNIT ${u + 1}", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge)
                        Text(unit.title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                        Text(unit.description, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                val offsetBase = track.lessons.indexOf(unit.lessons.first())
                unit.lessons.forEachIndexed { i, lesson ->
                    item(key = lesson.id) {
                        val completed = state.progress.isCompleted(lesson.id)
                        val unlocked = state.progress.isUnlocked(track, lesson.id)
                        val shift = (sin((offsetBase + i) * 1.1) * 70).dp
                        LessonNode(
                            lesson = lesson,
                            color = color,
                            completed = completed,
                            unlocked = unlocked,
                            current = lesson == firstOpen,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).offset(x = shift),
                            onClick = { selected = lesson },
                        )
                    }
                }
            }
        }
    }

    selected?.let { lesson ->
        val unlocked = state.progress.isUnlocked(track, lesson.id)
        val completed = state.progress.isCompleted(lesson.id)
        ModalBottomSheet(onDismissRequest = { selected = null }) {
            Column(Modifier.padding(horizontal = ScreenPadding).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(lesson.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (unlocked) "${lesson.exercises.size} exercises · up to ${lesson.exercises.size + LessonSession.PERFECT_BONUS_XP} XP"
                    else "Complete the previous lesson to unlock this one.",
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (unlocked) {
                    ChunkyButton(
                        if (completed) "Practice again" else "Start",
                        color = color,
                        onClick = {
                            selected = null
                            if (vm.canStartLesson()) vm.startLesson(lesson.id) else outOfHearts = true
                        },
                    )
                }
            }
        }
    }

    if (outOfHearts) {
        val next = state.progress.nextHeartIn(state.now)
        AlertDialog(
            onDismissRequest = { outOfHearts = false },
            icon = { Icon(Icons.Filled.Lock, null, tint = Heart) },
            title = { Text("You're out of hearts") },
            text = {
                Text(
                    "Next heart in ${next?.let(::formatDuration) ?: "a moment"}. Practice never costs hearts, and finishing a practice session earns one back." +
                        "\n\nYou can also turn hearts off in Settings.",
                )
            },
            confirmButton = {
                TextButton(enabled = vm.practiceItemCount() > 0, onClick = { outOfHearts = false; vm.startPractice() }) { Text("Practice") }
            },
            dismissButton = { TextButton(onClick = { outOfHearts = false }) { Text("Later") } },
        )
    }
}

@Composable
private fun LessonNode(
    lesson: Lesson,
    color: Color,
    completed: Boolean,
    unlocked: Boolean,
    current: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val face = when {
        completed -> Gold
        unlocked -> color
        else -> Locked.copy(alpha = 0.5f)
    }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(1f, if (current) 1.08f else 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "s")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        if (current) {
            Text(
                "START",
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                color = color, style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.height(6.dp))
        }
        Box(Modifier.size(78.dp).scale(scale), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.size(72.dp).offset(y = 6.dp).clip(CircleShape).background(face.darker()))
            Box(Modifier.size(72.dp).clip(CircleShape).background(face), contentAlignment = Alignment.Center) {
                Icon(
                    when {
                        completed -> Icons.Filled.Check
                        current -> Icons.Filled.Star
                        unlocked -> Icons.Filled.PlayArrow
                        else -> Icons.Filled.Lock
                    },
                    null, tint = Color.White, modifier = Modifier.size(36.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            lesson.title, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
            color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        }
    }
}
