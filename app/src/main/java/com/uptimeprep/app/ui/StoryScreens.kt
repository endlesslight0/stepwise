package com.uptimeprep.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uptimeprep.app.ai.StoryFeedback
import com.uptimeprep.app.content.BehavioralQuestion
import com.uptimeprep.app.data.Story
import com.uptimeprep.app.ui.theme.Bad
import com.uptimeprep.app.ui.theme.Gold
import com.uptimeprep.app.ui.theme.Good
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/** Competencies a senior candidate should have at least one story for. */
private fun coreCompetencies(vm: AppViewModel): List<String> =
    vm.currentCourse().behavioralQuestions.flatMap { it.competencies }
        .filterNot { it in setOf("Intro", "Motivation") }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoriesScreen(state: UiState, vm: AppViewModel) {
    val stories = state.saved.stories.sortedByDescending { it.updatedAt }
    val competencies = coreCompetencies(vm)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(ScreenPadding), verticalArrangement = Gap) {
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Story Bank", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Behavioral rounds reward prepared, specific STAR stories. Write 8–12 stories, tag their competencies, then drill them against real interview questions.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChunkyButton("Drill", onClick = { vm.open(Screen.Drill(vm.randomQuestion())) }, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary)
                        ChunkyButton("New story", onClick = { vm.open(Screen.StoryEditor(null)) }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Competency coverage", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        competencies.forEach { c ->
                            val n = stories.count { c in it.competencies }
                            Tag(if (n > 0) "$c · $n" else c, if (n > 0) Good else Bad)
                        }
                    }
                    Text(
                        "Red = no story yet. Aim for at least one story per competency.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (stories.isEmpty()) {
            item {
                Text(
                    "No stories yet. Start with your proudest project, your hardest incident, and a time you failed.",
                    style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(8.dp),
                )
            }
        }
        items(stories, key = { it.id }) { story ->
            SectionCard(Modifier.clickable { vm.open(Screen.StoryEditor(story.id)) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(story.title.ifBlank { "Untitled story" }, style = MaterialTheme.typography.titleMedium)
                    if (story.situation.isNotBlank()) {
                        Text(story.situation, maxLines = 2, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        story.competencies.forEach { Tag(it) }
                        if (story.drills > 0) Tag("${story.drills} drills", Gold)
                        story.lastRating?.let { Tag("last ★$it", Gold) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoryEditorScreen(storyId: String?, state: UiState, vm: AppViewModel) {
    val existing = state.saved.stories.firstOrNull { it.id == storyId }
    var draft by rememberSaveable(storyId, stateSaver = jsonSaver<Story>()) { mutableStateOf(existing ?: Story(id = "", title = "")) }
    var confirmDelete by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<StoryFeedback?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun save() { vm.saveStory(draft); vm.back() }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            title = { Text(if (existing == null) "New story" else "Edit story") },
            navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                if (existing != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
                TextButton(onClick = ::save, enabled = draft.title.isNotBlank()) { Text("SAVE", fontWeight = FontWeight.ExtraBold) }
            },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                draft.title, { draft = draft.copy(title = it) }, Modifier.fillMaxWidth(),
                label = { Text("Title (e.g. \"Black Friday checkout outage\")") }, singleLine = true,
            )
            Text("Competencies", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                coreCompetencies(vm).forEach { c ->
                    val on = c in draft.competencies
                    FilterChip(
                        selected = on,
                        onClick = { draft = draft.copy(competencies = if (on) draft.competencies - c else draft.competencies + c) },
                        label = { Text(c) },
                    )
                }
            }
            StarField("Situation", "Context and stakes in 1–2 sentences.", draft.situation) { draft = draft.copy(situation = it) }
            StarField("Task", "What were YOU responsible for?", draft.task) { draft = draft.copy(task = it) }
            StarField("Action", "What YOU did, step by step, and why. Trade-offs. Use \"I\".", draft.action, minHeight = 160) { draft = draft.copy(action = it) }
            StarField("Result", "Quantified outcome: before → after, timeframe, scope.", draft.result) { draft = draft.copy(result = it) }
            StarField("Reflection", "What you learned or would do differently.", draft.reflection) { draft = draft.copy(reflection = it) }

            if (state.hasCoach) {
                OutlinedButton(
                    onClick = {
                        loading = true; error = null
                        scope.launch {
                            vm.reviewStory(draft, null).onSuccess { feedback = it }.onFailure { error = it.message }
                            loading = false
                        }
                    },
                    enabled = !loading && draft.action.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else { Icon(Icons.Filled.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Get AI coach feedback") }
                }
            } else {
                Text(
                    "Tip: add a Claude API key in Profile → Settings to get AI feedback on your stories.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            feedback?.let { StoryFeedbackCard(it) }
            ChunkyButton("Save story", onClick = ::save, enabled = draft.title.isNotBlank())
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this story?") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.deleteStory(draft.id); vm.back() }) { Text("Delete", color = Bad) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StarField(label: String, hint: String, value: String, minHeight: Int = 100, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth().heightIn(min = minHeight.dp),
        label = { Text(label) }, placeholder = { Text(hint) },
    )
}

@Composable
fun StoryFeedbackCard(fb: StoryFeedback) {
    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(6.dp))
                Text("Coach feedback", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Stars(fb.overall)
            }
            listOf(
                "Situation" to fb.scores.situation, "Task" to fb.scores.task, "Action" to fb.scores.action,
                "Result" to fb.scores.result, "Reflection" to fb.scores.reflection,
            ).forEach { (name, score) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.width(90.dp), style = MaterialTheme.typography.bodyMedium)
                    ProgressPill(score / 5f, Modifier.weight(1f), color = if (score >= 4) Good else if (score >= 3) Gold else Bad, height = 10.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("$score/5", style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(fb.feedback, style = MaterialTheme.typography.bodyMedium)
            if (fb.followUps.isNotEmpty()) {
                Text("Likely follow-up questions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                fb.followUps.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@Composable
private fun Stars(n: Int, onSelect: ((Int) -> Unit)? = null) {
    Row {
        (1..5).forEach { i ->
            Icon(
                if (i <= n) Icons.Filled.Star else Icons.Filled.StarBorder, null, tint = Gold,
                modifier = Modifier.size(if (onSelect != null) 40.dp else 20.dp)
                    .let { m -> if (onSelect != null) m.clickable { onSelect(i) } else m },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrillScreen(initial: BehavioralQuestion, state: UiState, vm: AppViewModel) {
    var question by rememberSaveable(stateSaver = jsonSaver<BehavioralQuestion>()) { mutableStateOf(initial) }
    var storyId by rememberSaveable { mutableStateOf<String?>(null) }
    var remaining by rememberSaveable { mutableLongStateOf(DRILL_MS) }
    var running by rememberSaveable { mutableStateOf(false) }
    var rating by rememberSaveable { mutableIntStateOf(0) }
    var done by rememberSaveable { mutableStateOf<Int?>(null) }
    var feedback by remember { mutableStateOf<StoryFeedback?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun nextQuestion() {
        question = vm.randomQuestion(); remaining = DRILL_MS; running = false
        rating = 0; feedback = null; error = null; storyId = null; done = null
    }

    LaunchedEffect(running) {
        while (running && remaining > 0) {
            delay(250)
            remaining -= 250
        }
        if (remaining <= 0) running = false
    }

    val stories = state.saved.stories.sortedByDescending { s -> s.competencies.count { it in question.competencies } }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Behavioral drill") },
            navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                IconButton(onClick = ::nextQuestion) { Icon(Icons.Filled.Shuffle, "New question") }
            },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("INTERVIEWER ASKS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Text("“${question.question}”", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { question.competencies.forEach { Tag(it, MaterialTheme.colorScheme.secondary) } }
                }
            }
            Text("1 · Pick the story you'll tell", style = MaterialTheme.typography.titleMedium)
            if (stories.isEmpty()) {
                Text("Your Story Bank is empty — you can still practise answering, then capture the story afterwards.", style = MaterialTheme.typography.bodyMedium)
            }
            stories.forEach { s ->
                val matches = s.competencies.count { it in question.competencies }
                OptionCard(selected = storyId == s.id, onClick = { storyId = s.id }, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        if (matches > 0) Tag("fits", Good)
                    }
                }
            }
            Text("2 · Answer out loud (aim for ~2 minutes)", style = MaterialTheme.typography.titleMedium)
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        formatDuration(remaining), style = MaterialTheme.typography.headlineMedium,
                        color = if (remaining <= 0) Bad else MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { if (remaining > 0) running = !running }) {
                        Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Start/pause", Modifier.size(36.dp))
                    }
                    IconButton(onClick = { running = false; remaining = DRILL_MS }) { Icon(Icons.Filled.Refresh, "Reset") }
                }
            }
            Text(
                "Structure: Situation (15s) → Task (10s) → Action (60s+) → Result with numbers (20s) → Reflection.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val story = state.saved.stories.firstOrNull { it.id == storyId }
            if (story != null) {
                var showNotes by remember(storyId) { mutableStateOf(false) }
                TextButton(onClick = { showNotes = !showNotes }) { Text(if (showNotes) "Hide story notes" else "Peek at story notes") }
                if (showNotes) {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("S" to story.situation, "T" to story.task, "A" to story.action, "R" to story.result, "Reflection" to story.reflection)
                                .filter { it.second.isNotBlank() }
                                .forEach { (k, v) -> Text("$k: $v", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
                if (state.hasCoach) {
                    OutlinedButton(
                        onClick = {
                            loading = true; error = null
                            scope.launch {
                                vm.reviewStory(story, question.question).onSuccess { feedback = it }.onFailure { error = it.message }
                                loading = false
                            }
                        },
                        enabled = !loading, modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else { Icon(Icons.Filled.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Ask coach: does this story fit?") }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                feedback?.let { StoryFeedbackCard(it) }
            }
            Text(
                if (state.hasCoach) "3 · Rate your delivery (or use the coach above)" else "3 · Rate your delivery",
                style = MaterialTheme.typography.titleMedium,
            )
            Stars(rating) { rating = it }
            if (done == null) {
                ChunkyButton(
                    "Finish drill",
                    enabled = rating > 0 || feedback != null,
                    onClick = { running = false; done = vm.completeDrill(storyId, rating.takeIf { it > 0 }) },
                )
            } else {
                Text("+$done XP · Nice rep. Repetition makes stories sound natural, not memorised.", color = Good, fontWeight = FontWeight.Bold)
                ChunkyButton("Next question", color = MaterialTheme.colorScheme.secondary, onClick = ::nextQuestion)
            }
        }
    }
}

private const val DRILL_MS = 2 * 60 * 1000L

/** Saves a serializable value as JSON so it survives activity recreation and process death. */
private inline fun <reified T> jsonSaver(): Saver<T, String> =
    Saver(save = { Json.encodeToString(serializer<T>(), it) }, restore = { Json.decodeFromString(serializer<T>(), it) })
