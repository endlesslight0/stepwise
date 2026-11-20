package com.uptimeprep.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uptimeprep.app.content.Course
import com.uptimeprep.app.content.CourseUnit
import com.uptimeprep.app.content.Lesson
import com.uptimeprep.app.content.Track
import com.uptimeprep.app.content.testStepId
import com.uptimeprep.app.engine.ChestStep
import com.uptimeprep.app.engine.InterviewStep
import com.uptimeprep.app.engine.LessonSession
import com.uptimeprep.app.engine.LessonStep
import com.uptimeprep.app.engine.Path
import com.uptimeprep.app.engine.PathStep
import com.uptimeprep.app.engine.Progress
import com.uptimeprep.app.engine.ReviewStep
import com.uptimeprep.app.engine.TestStep
import com.uptimeprep.app.ui.theme.Gold
import com.uptimeprep.app.ui.theme.Heart
import kotlin.math.roundToInt
import kotlin.math.sin

/** A row of the path list: a divider that introduces a unit, or one step. */
private sealed interface PathRow {
    val key: String
    val unitIndex: Int
}

private data class UnitDivider(override val unitIndex: Int, val unit: CourseUnit) : PathRow {
    override val key: String get() = "unit-${unit.id}"
}

private data class StepRow(override val unitIndex: Int, val step: PathStep, val position: Int) : PathRow {
    override val key: String get() = step.id
}

private enum class NodeState { Done, Current, Open, Locked }

/** The Learn tab: the current track's path, opened at the next step. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnScreen(state: UiState, vm: AppViewModel) {
    val course = vm.currentCourse()
    val track = vm.currentTrack()
    val color = parseColor(track.color)
    val progress = state.progress
    val steps = remember(track.id, state.settings.disabledKinds) { vm.pathSteps(track) }
    val current = Path.current(track, progress, steps)
    val rows = remember(steps) { pathRows(track, steps) }
    val listState = rememberLazyListState()
    var switching by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<PathStep?>(null) }
    var outOfHearts by remember { mutableStateOf(false) }
    var chestXp by remember { mutableStateOf<Int?>(null) }
    var practiceLocked by remember { mutableStateOf(false) }

    LaunchedEffect(track.id) {
        val i = rows.indexOfFirst { it is StepRow && it.step.id == current?.id }
        if (i >= 0) listState.scrollToItem((i - 2).coerceAtLeast(0))
    }

    Column(Modifier.fillMaxSize()) {
        PathTopBar(
            state, course, track, vm.dueReviewCount(),
            onSwitchTrack = { switching = true },
            onPractice = { if (vm.practiceItemCount() > 0) vm.startPractice() else practiceLocked = true },
        )
        val unitIndex = rows.getOrNull(listState.firstVisibleItemIndex)?.unitIndex ?: 0
        UnitBanner(track, unitIndex, color)
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = 12.dp, bottom = 40.dp)) {
            itemsIndexed(rows, key = { _, row -> row.key }) { _, row ->
                when (row) {
                    is UnitDivider -> UnitDividerRow(row.unit)
                    is StepRow -> {
                        val step = row.step
                        val nodeState = when {
                            progress.isCompleted(step.id) -> NodeState.Done
                            step.id == current?.id -> NodeState.Current
                            Path.isUnlocked(step, track, progress, steps) -> NodeState.Open
                            else -> NodeState.Locked
                        }
                        PathNode(
                            step = step,
                            nodeState = nodeState,
                            color = color,
                            mastery = (step as? LessonStep)?.let { vm.mastery(it.lesson) } ?: 0f,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).offset(x = (sin(row.position * 1.1) * 64).dp),
                            onClick = {
                                if (step is ChestStep && nodeState != NodeState.Locked && nodeState != NodeState.Done) {
                                    chestXp = vm.openChest(step)
                                } else {
                                    selected = step
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    selected?.let { step ->
        StepSheet(
            step = step,
            unlocked = Path.isUnlocked(step, track, progress, steps),
            progress = progress,
            color = color,
            vm = vm,
            onDismiss = { selected = null },
            onStart = {
                selected = null
                when (step) {
                    is LessonStep -> if (vm.canStartLesson()) vm.startLesson(step.lesson.id) else outOfHearts = true
                    is ReviewStep -> vm.startReview(step)
                    is InterviewStep -> vm.startInterview(step)
                    is TestStep -> vm.startTest(step)
                    is ChestStep -> Unit
                }
            },
        )
    }

    if (switching) {
        ModalBottomSheet(onDismissRequest = { switching = false }) {
            LazyColumn(
                Modifier.navigationBarsPadding(),
                contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (vm.content.courses.size > 1) {
                    item { Text("Courses", style = MaterialTheme.typography.headlineSmall) }
                    items(vm.content.courses, key = { "course:${it.id}" }) { c ->
                        // The mixed track repeats the others' exercises, so it doesn't count twice.
                        val goals = c.tracks.filterNot { it.id == c.mixedTrack }.flatMap { it.goals() }
                        PickerCard(
                            c.title, c.icon, parseColor(c.color), goals.count(progress::isCompleted), goals.size, selected = c.id == course.id,
                            onClick = { vm.selectCourse(c.id); switching = false },
                        )
                    }
                }
                item { Text("Tracks", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 4.dp)) }
                items(course.tracks, key = { it.id }) { t ->
                    val goals = t.goals()
                    PickerCard(
                        t.title, t.icon, parseColor(t.color), goals.count(progress::isCompleted), goals.size, selected = t.id == track.id,
                        onClick = { vm.selectTrack(t.id); switching = false },
                    )
                }
            }
        }
    }

    chestXp?.let { xp ->
        AlertDialog(
            onDismissRequest = { chestXp = null },
            icon = { Icon(Icons.Filled.CardGiftcard, null, tint = Gold) },
            title = { Text(LocalStrings.current.chestTitleDialog) },
            text = { Text(if (xp > 0) LocalStrings.current.chestText(xp) else LocalStrings.current.chestAlready) },
            confirmButton = { TextButton(onClick = { chestXp = null }) { Text(LocalStrings.current.chestOk) } },
        )
    }

    if (practiceLocked) {
        AlertDialog(
            onDismissRequest = { practiceLocked = false },
            icon = { Icon(Icons.Filled.FitnessCenter, null) },
            title = { Text("Practice unlocks soon") },
            text = { Text("Finish your first lesson; practice then mixes in the questions you've missed, and it never costs hearts.") },
            confirmButton = { TextButton(onClick = { practiceLocked = false }) { Text("OK") } },
        )
    }

    if (outOfHearts) {
        val next = progress.nextHeartIn(state.now)
        AlertDialog(
            onDismissRequest = { outOfHearts = false },
            icon = { Icon(Icons.Filled.Lock, null, tint = Heart) },
            title = { Text("You're out of hearts") },
            text = {
                Text(
                    "Next heart in ${next?.let(::formatDuration) ?: "a moment"}. Practice never costs hearts, and finishing a practice session earns one back." +
                        "\n\nYou can also turn on unlimited hearts in Settings.",
                )
            },
            confirmButton = {
                TextButton(enabled = vm.practiceItemCount() > 0, onClick = { outOfHearts = false; vm.startPractice() }) { Text("Practice") }
            },
            dismissButton = { TextButton(onClick = { outOfHearts = false }) { Text("Later") } },
        )
    }
}

private fun pathRows(track: Track, steps: List<PathStep>): List<PathRow> {
    val rows = mutableListOf<PathRow>()
    steps.forEachIndexed { i, step ->
        val unitIndex = track.units.indexOfFirst { it.id == step.unit.id }
        if (unitIndex > 0 && (i == 0 || steps[i - 1].unit.id != step.unit.id)) rows += UnitDivider(unitIndex, step.unit)
        rows += StepRow(unitIndex, step, i)
    }
    return rows
}

@Composable
private fun PathTopBar(
    state: UiState,
    course: Course,
    track: Track,
    due: Int,
    onSwitchTrack: () -> Unit,
    onPractice: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onSwitchTrack)
                .semantics(mergeDescendants = true) { contentDescription = "Switch course or track. Current: ${course.title}, ${track.title}" }
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(parseColor(course.color)), contentAlignment = Alignment.Center) {
                Icon(trackIcon(course.icon), null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Icon(Icons.Filled.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            StreakChip(state.progress.streak(state.today))
            StatChip(Icons.Filled.Bolt, "${state.progress.xpOn(state.today)}/${state.settings.dailyGoalXp}", Gold)
            HeartsChip(if (state.settings.heartsEnabled) state.hearts else null)
            IconButton(onClick = onPractice, modifier = Modifier.semantics { contentDescription = "Practice, $due due" }) {
                BadgedBox(badge = { if (due > 0) Badge { Text("$due") } }) {
                    Icon(Icons.Filled.FitnessCenter, null, tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

/** Pinned banner naming the unit at the top of the visible path. */
@Composable
private fun UnitBanner(track: Track, unitIndex: Int, color: Color) {
    val unit = track.units.getOrNull(unitIndex) ?: return
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.fillMaxWidth().padding(horizontal = ScreenPadding).padding(bottom = 4.dp)) {
        Box(Modifier.matchParentSize().offset(y = 4.dp).clip(shape).background(color.darker()))
        Column(Modifier.fillMaxWidth().clip(shape).background(color).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                LocalStrings.current.unitLabel(unitIndex + 1, track.title),
                color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(unit.title, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun UnitDividerRow(unit: CourseUnit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f))
        Text(
            unit.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        HorizontalDivider(Modifier.weight(1f))
    }
}

private fun stepTitle(step: PathStep, s: Strings): String = when (step) {
    is LessonStep -> step.lesson.title
    is ReviewStep -> s.reviewTitle(step.unit.title)
    is InterviewStep -> s.interviewTitle(step.unit.title)
    // A unit that is only a test (a Modelltest) is named by its exam.
    is TestStep -> if (step.unit.lessons.isEmpty()) step.exam.title else s.testTitle(step.unit.title)
    is ChestStep -> s.chestTitle(step.unit.title)
}

private fun stepIcon(step: PathStep): ImageVector = when (step) {
    is LessonStep -> Icons.Filled.Star
    is ReviewStep -> Icons.Filled.FitnessCenter
    is InterviewStep -> Icons.Filled.Mic
    is TestStep -> Icons.Filled.Timer
    is ChestStep -> Icons.Filled.CardGiftcard
}

private val NodeWidth = 84.dp
private val NodeHeight = 68.dp
private val NodeDepth = 8.dp
/** The mastery ring hugs the node (face and base) with an even gap. */
private val RingGap = 7.dp
private val RingStroke = 9.dp
private val RingWidth = NodeWidth + (RingGap + RingStroke) * 2
private val RingHeight = NodeHeight + NodeDepth + (RingGap + RingStroke) * 2
private val OvalShape = GenericShape { size, _ -> addOval(Rect(0f, 0f, size.width, size.height)) }

@Composable
private fun PathNode(
    step: PathStep,
    nodeState: NodeState,
    color: Color,
    mastery: Float,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val locked = nodeState == NodeState.Locked
    val face = when {
        locked -> MaterialTheme.colorScheme.surfaceVariant
        step is LessonStep && mastery >= 1f -> Gold
        else -> color
    }
    val iconTint = if (locked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f) else Color.White
    val icon = if (locked && step is LessonStep) Icons.Filled.Lock else stepIcon(step)
    val s = LocalStrings.current
    val stateText = when (nodeState) {
        NodeState.Done -> "done"
        NodeState.Current -> "next up"
        NodeState.Open -> "open"
        NodeState.Locked -> "locked"
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (nodeState == NodeState.Current) {
            SpeechBubble(
                title = when (step) {
                    is LessonStep -> s.bubbleStart
                    is ReviewStep -> s.bubbleReview
                    is InterviewStep -> s.bubbleInterview
                    is TestStep -> s.bubbleTest
                    is ChestStep -> s.bubbleChest
                },
                subtitle = (step as? LessonStep)?.lesson?.title ?: step.unit.title,
                color = color,
            )
        }
        Box(
            if (nodeState == NodeState.Current) Modifier.size(RingWidth, RingHeight) else Modifier.size(NodeWidth + NodeDepth),
            contentAlignment = Alignment.Center,
        ) {
            if (nodeState == NodeState.Current) MasteryRing(mastery, color)
            OvalButton(face, icon, iconTint, "${stepTitle(step, s)}, $stateText", onClick)
        }
    }
}

/** A raised oval whose face sinks into its base while pressed. */
@Composable
private fun OvalButton(face: Color, icon: ImageVector, iconTint: Color, description: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sink by animateDpAsState(if (pressed) NodeDepth else 0.dp, label = "sink")
    Box(Modifier.size(NodeWidth, NodeHeight + NodeDepth)) {
        Box(Modifier.size(NodeWidth, NodeHeight).offset(y = NodeDepth).clip(OvalShape).background(face.darker()))
        Box(
            Modifier.size(NodeWidth, NodeHeight).offset(y = sink).clip(OvalShape).background(face)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 5.dp).size(58.dp, 24.dp)
                    .clip(OvalShape).background(Color.White.copy(alpha = 0.13f)),
            )
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(34.dp))
        }
    }
}

/** Oval ring around the current node; fills clockwise from the top with the lesson's mastered share. */
@Composable
private fun MasteryRing(mastery: Float, color: Color) {
    // A neutral grey that stays visible on both the light and the dark background.
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    Canvas(Modifier.size(RingWidth, RingHeight)) {
        val width = RingStroke.toPx()
        val inset = width / 2
        val arcSize = androidx.compose.ui.geometry.Size(size.width - width, size.height - width)
        val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
        drawOval(track, topLeft = topLeft, size = arcSize, style = Stroke(width))
        if (mastery > 0f) {
            drawArc(color, -90f, 360f * mastery, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(width, cap = StrokeCap.Round))
        }
    }
}

/** Bordered bubble with a pointer down to the current node; bobs gently. */
@Composable
private fun SpeechBubble(title: String, subtitle: String, color: Color) {
    val bob by rememberInfiniteTransition(label = "bob")
        .animateFloat(0f, -6f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val outline = MaterialTheme.colorScheme.outline
    val fill = MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.graphicsLayer { translationY = bob.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.border(2.dp, outline, shape).clip(shape).background(fill).padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
            Text(
                subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp),
            )
        }
        // Pointer: filled triangle drawn over the bubble's bottom border, outlined on its two slanted sides.
        Canvas(Modifier.size(18.dp, 10.dp).offset(y = (-2).dp)) {
            val triangle = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, 0f); lineTo(size.width / 2, size.height); lineTo(size.width, 0f); close()
            }
            drawPath(triangle, fill)
            val sides = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, 0f); lineTo(size.width / 2, size.height); lineTo(size.width, 0f)
            }
            drawPath(sides, outline, style = Stroke(2.dp.toPx()))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepSheet(
    step: PathStep,
    unlocked: Boolean,
    progress: Progress,
    color: Color,
    vm: AppViewModel,
    onDismiss: () -> Unit,
    onStart: () -> Unit,
) {
    val done = progress.isCompleted(step.id)
    val s = LocalStrings.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = ScreenPadding).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stepTitle(step, s), style = MaterialTheme.typography.headlineSmall)
            val (details, action) = when (step) {
                is LessonStep -> {
                    val n = vm.lessonItems(step.lesson).size
                    val mastered = (vm.mastery(step.lesson) * n).roundToInt()
                    if (!unlocked) s.lockedLesson to null
                    else s.lessonDetails(n, n + LessonSession.PERFECT_BONUS_XP, mastered) to (if (done) s.practiceAgain else s.start)
                }
                is ReviewStep -> {
                    val n = vm.reviewItemCount(step)
                    if (!unlocked) s.lockedReview to null
                    else s.reviewDetails(n) to (if (n > 0) s.startReview else null)
                }
                is InterviewStep ->
                    if (!unlocked) s.lockedInterview to null
                    else s.interviewDetails(Path.interviewItems(step.unit).size) to s.startInterview
                is TestStep -> {
                    val exam = step.exam
                    val sections = exam.sections.joinToString(" · ") { s.section(it.title, it.minutes) }
                    val max = exam.sections.sumOf { sec -> sec.parts.sumOf { it.points } }
                    val last = vm.lastAttempt(step)?.let { a -> "\n" + s.lastAttempt(formatPoints(a.points.sum()), formatPoints(a.max.sum())) }.orEmpty()
                    if (!unlocked) s.lockedTest to null
                    else s.testDetails(sections, max) + last to s.startTest
                }
                is ChestStep ->
                    (if (done) s.chestOpened(Progress.CHEST_XP) else s.chestLocked) to null
            }
            Text(details, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null) ChunkyButton(action, color = color, onClick = onStart)
        }
    }
}

@Composable
private fun PickerCard(title: String, icon: String, color: Color, done: Int, total: Int, selected: Boolean, onClick: () -> Unit) {
    SectionCard(
        Modifier.clickable(onClick = onClick)
            .then(if (selected) Modifier.border(2.dp, color, RoundedCornerShape(18.dp)) else Modifier),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(color),
                contentAlignment = Alignment.Center,
            ) { Icon(trackIcon(icon), null, tint = Color.White, modifier = Modifier.size(26.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressPill(done.toFloat() / total.coerceAtLeast(1), Modifier.weight(1f), color = color, height = 8.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("$done/$total", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** What counts toward a track's progress: its lessons and its unit tests (a Modelltest track has only tests). */
fun Track.goals(): List<String> = lessons.map { it.id } + units.mapNotNull { u -> u.test?.let { testStepId(u) } }
