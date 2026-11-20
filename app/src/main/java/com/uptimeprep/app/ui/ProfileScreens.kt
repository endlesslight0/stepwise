package com.uptimeprep.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.uptimeprep.app.BuildConfig
import com.uptimeprep.app.ai.Coach
import com.uptimeprep.app.content.ExerciseKind
import com.uptimeprep.app.ui.theme.Bad
import com.uptimeprep.app.ui.theme.Flame
import com.uptimeprep.app.ui.theme.Gold
import com.uptimeprep.app.ui.theme.Good
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(state: UiState, vm: AppViewModel) {
    val p = state.progress
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Profile") },
            actions = { IconButton(onClick = { vm.open(Screen.Settings) }) { Icon(Icons.Filled.Settings, "Settings") } },
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(ScreenPadding), verticalArrangement = Gap) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("STREAK", "${p.streak(state.today)}", Flame, Icons.Filled.LocalFireDepartment, Modifier.weight(1f))
                    StatTile("BEST", "${p.bestStreak}", Flame, Icons.Filled.EmojiEvents, Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("TOTAL XP", "${p.totalXp}", Gold, Icons.Filled.Bolt, Modifier.weight(1f))
                    StatTile("TO REVIEW", "${vm.reviewDeckSize()}", MaterialTheme.colorScheme.secondary, Icons.Filled.FitnessCenter, Modifier.weight(1f))
                }
            }
            item {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("XP · last 7 days", style = MaterialTheme.typography.titleMedium)
                        WeekChart(state)
                    }
                }
            }
            for (course in vm.content.courses) {
                item(key = "course:${course.id}") { Text(course.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp)) }
                items(course.tracks.filterNot { it.id == course.mixedTrack }, key = { it.id }) { track ->
                    val goals = track.goals()
                    val done = goals.count(p::isCompleted)
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row {
                                Text(track.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text("$done/${goals.size}", style = MaterialTheme.typography.labelMedium)
                            }
                            ProgressPill(done.toFloat() / goals.size.coerceAtLeast(1), Modifier.fillMaxWidth(), color = parseColor(track.color), height = 10.dp)
                        }
                    }
                }
            }
            item {
                Text(
                    "${state.saved.stories.size} stories in your Story Bank",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Single-series column chart of daily XP with a hairline daily-goal reference. Tap a bar to see its value. */
@Composable
private fun WeekChart(state: UiState) {
    val days = (6 downTo 0).map { state.today.minusDays(it.toLong()) }
    val values = days.map { state.progress.xpOn(it) }
    val goal = state.settings.dailyGoalXp
    val max = maxOf(goal, values.max(), 1) * 1.15f
    var selected by remember { mutableStateOf(6) }
    val bar = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outline
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall
    val valueStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val description = days.zip(values).joinToString { (d, v) -> "${dayLabel(d, state.today)} $v XP" } + ". Daily goal $goal XP."

    Canvas(
        Modifier.fillMaxWidth().height(170.dp)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTapGestures { pos -> selected = (pos.x / (size.width / 7f)).toInt().coerceIn(0, 6) }
            },
    ) {
        val labelH = 18.dp.toPx()
        val top = 20.dp.toPx()
        val plotH = size.height - labelH - top
        val baseline = top + plotH
        val slot = size.width / 7f
        val barW = minOf(24.dp.toPx(), slot * 0.6f)
        val radius = 4.dp.toPx()

        // Baseline and goal reference: solid hairlines, recessive.
        drawLine(grid, Offset(0f, baseline), Offset(size.width, baseline), strokeWidth = 1.dp.toPx())
        val goalY = baseline - plotH * (goal / max)
        drawLine(grid, Offset(0f, goalY), Offset(size.width, goalY), strokeWidth = 1.dp.toPx())
        drawLabel(measurer, "goal $goal", Offset(2.dp.toPx(), goalY - 16.dp.toPx()), labelStyle.copy(color = muted))

        values.forEachIndexed { i, v ->
            val cx = slot * i + slot / 2
            if (v > 0) {
                val h = plotH * (v / max)
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = cx - barW / 2, top = baseline - h, right = cx + barW / 2, bottom = baseline,
                            topLeftCornerRadius = CornerRadius(radius), topRightCornerRadius = CornerRadius(radius),
                        ),
                    )
                }
                drawPath(path, bar.copy(alpha = if (i == selected) 1f else 0.55f))
            }
            if (i == selected) {
                val text = "$v"
                val layout = measurer.measure(text, valueStyle.copy(color = ink))
                val y = baseline - plotH * (v / max) - layout.size.height - 2.dp.toPx()
                drawText(layout, topLeft = Offset(cx - layout.size.width / 2, y.coerceAtLeast(0f)))
            }
            val day = measurer.measure(dayLabel(days[i], state.today), labelStyle.copy(color = if (i == selected) ink else muted))
            drawText(day, topLeft = Offset(cx - day.size.width / 2, baseline + 4.dp.toPx()))
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLabel(
    measurer: TextMeasurer, text: String, at: Offset, style: androidx.compose.ui.text.TextStyle,
) = drawText(measurer.measure(text, style), topLeft = at)

private fun dayLabel(d: LocalDate, today: LocalDate): String =
    if (d == today) "Today" else d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: UiState, vm: AppViewModel) {
    val s = state.settings
    var keyInput by remember { mutableStateOf(state.apiKey) }
    var showKey by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var hourMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateSettings { it.copy(reminderEnabled = granted) }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Daily goal", style = MaterialTheme.typography.titleMedium)
                    val goals = listOf(10 to "Casual", 20 to "Regular", 30 to "Serious", 50 to "Intense")
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        goals.forEachIndexed { i, (xp, _) ->
                            SegmentedButton(
                                selected = s.dailyGoalXp == xp,
                                onClick = { vm.updateSettings { it.copy(dailyGoalXp = xp) } },
                                shape = SegmentedButtonDefaults.itemShape(i, goals.size),
                            ) { Text("$xp") }
                        }
                    }
                    Text(
                        "${goals.firstOrNull { it.first == s.dailyGoalXp }?.second ?: "Custom"}: ${s.dailyGoalXp} XP per day (≈${s.dailyGoalXp / 10} lessons)",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Exercise types", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Switched-off types are skipped in lessons and practice. A lesson made only of switched-off types plays in full.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ExerciseKind.entries.forEach { kind ->
                        SettingSwitch(kind.title(), kind.description(), kind !in s.disabledKinds) { on ->
                            vm.updateSettings { it.copy(disabledKinds = if (on) it.disabledKinds - kind else it.disabledKinds + kind) }
                        }
                    }
                }
            }
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingSwitch(
                        "Unlimited hearts",
                        if (s.heartsEnabled) "Off: wrong answers cost a heart; hearts refill over time." else "On: mistakes never cost a heart.",
                        !s.heartsEnabled,
                    ) { unlimited -> vm.updateSettings { it.copy(heartsEnabled = !unlimited) } }
                    HorizontalDivider()
                    SettingSwitch("Daily reminder", "Notify me if I haven't hit my goal.", s.reminderEnabled) { on ->
                        if (on && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else vm.updateSettings { it.copy(reminderEnabled = on) }
                    }
                    if (s.reminderEnabled) {
                        Box {
                            OutlinedButton(onClick = { hourMenu = true }) { Text("Remind me at %02d:00".format(s.reminderHour)) }
                            DropdownMenu(expanded = hourMenu, onDismissRequest = { hourMenu = false }) {
                                (6..23).forEach { h ->
                                    DropdownMenuItem(text = { Text("%02d:00".format(h)) }, onClick = {
                                        hourMenu = false
                                        vm.updateSettings { it.copy(reminderHour = h) }
                                    })
                                }
                            }
                        }
                    }
                }
            }
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AI coach (optional)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Paste a Claude API key from console.anthropic.com to get interviewer-style feedback on open answers and STAR stories " +
                            "(model ${Coach.MODEL}). Usage is billed to your Anthropic account. The key is stored only on this device and excluded from backups.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        keyInput, { keyInput = it }, Modifier.fillMaxWidth(),
                        label = { Text("Anthropic API key") }, singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Show key")
                            }
                        },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { vm.setApiKey(keyInput) }, enabled = keyInput.trim() != state.apiKey) { Text("Save key") }
                        if (state.apiKey.isNotBlank()) {
                            TextButton(onClick = { keyInput = ""; vm.setApiKey("") }) { Text("Remove", color = Bad) }
                        }
                        Spacer(Modifier.weight(1f))
                        if (state.hasCoach) Tag("ACTIVE", Good)
                    }
                }
            }
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Progress", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { confirmReset = true }) { Text("Reset all progress", color = Bad) }
                    Text(
                        "Stepwise ${BuildConfig.VERSION_NAME} · ${vm.content.refs.size} exercises in ${vm.content.courses.size} courses",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.size(24.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset all progress?") },
            text = { Text("XP, streaks, completed lessons and your review deck will be erased. Your stories and settings are kept.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; vm.resetProgress() }) { Text("Reset", color = Bad) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked, onChange)
    }
}
