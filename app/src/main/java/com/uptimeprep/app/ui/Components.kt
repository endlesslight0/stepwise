package com.uptimeprep.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uptimeprep.app.ui.theme.Flame
import com.uptimeprep.app.ui.theme.Heart

fun Color.darker(amount: Float = 0.25f): Color = Color.Black.copy(alpha = amount).compositeOver(this)

fun parseColor(hex: String): Color = Color(android.graphics.Color.parseColor(hex))

fun trackIcon(name: String): ImageVector = when (name) {
    "kubernetes" -> Icons.Filled.Hub
    "sre" -> Icons.Filled.MonitorHeart
    "platform" -> Icons.Filled.Build
    "design" -> Icons.Filled.Architecture
    "linux" -> Icons.Filled.Terminal
    "cloud" -> Icons.Filled.Cloud
    "behavioral" -> Icons.Filled.RecordVoiceOver
    "mindset" -> Icons.Filled.Psychology
    "mixed" -> Icons.Filled.Shuffle
    "work" -> Icons.Filled.Work
    "german" -> Icons.Filled.Translate
    "reading" -> Icons.AutoMirrored.Filled.MenuBook
    "grammar" -> Icons.Filled.Spellcheck
    "listening" -> Icons.Filled.Headphones
    "writing" -> Icons.Filled.EditNote
    "speaking" -> Icons.Filled.Forum
    "exam" -> Icons.AutoMirrored.Filled.Assignment
    else -> Icons.Filled.School
}

/** Tactile button with a darker "base" that the face presses down into. */
@Composable
fun ChunkyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    depth: Dp = 4.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateDpAsState(if (pressed || !enabled) 0.dp else depth, label = "lift")
    val face = if (enabled) color else MaterialTheme.colorScheme.outline
    val base = if (enabled) color.darker() else MaterialTheme.colorScheme.outline.darker(0.1f)
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.fillMaxWidth().height(52.dp + depth)) {
        Box(Modifier.fillMaxWidth().height(52.dp).offset(y = depth).clip(shape).background(base))
        Box(
            Modifier.fillMaxWidth().height(52.dp).offset(y = depth - lift).clip(shape).background(face)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Outlined, pressable card used for answer options; [selected] tints it with [accent]. */
@Composable
fun OptionCard(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (selected) accent else MaterialTheme.colorScheme.outline
    val bg = if (selected) accent.copy(alpha = 0.12f).compositeOver(MaterialTheme.colorScheme.surface)
        else MaterialTheme.colorScheme.surface
    Box(
        modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(borderColor)
            .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
        content = content,
    )
}

@Composable
fun ProgressPill(progress: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, height: Dp = 14.dp) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), label = "progress")
    Box(
        modifier.height(height).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.outline),
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(animated).clip(RoundedCornerShape(50)).background(color),
        ) {
            // Glossy highlight stripe, a small touch that makes the bar feel tactile.
            Box(
                Modifier.padding(horizontal = 8.dp, vertical = 3.dp).fillMaxWidth().height(height / 4)
                    .clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.3f)),
            )
        }
    }
}

@Composable
fun StatChip(icon: ImageVector, value: String, tint: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(4.dp))
        Text(value, color = tint, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun StreakChip(streak: Int) =
    StatChip(Icons.Filled.LocalFireDepartment, "$streak", if (streak > 0) Flame else MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun HeartsChip(hearts: Int?) =
    StatChip(Icons.Filled.Favorite, hearts?.toString() ?: "∞", Heart)

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.outline)
            .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 3.5.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
    ) { content() }
}

@Composable
fun Tag(text: String, color: Color = MaterialTheme.colorScheme.primary, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        color = color,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
    )
}

val ScreenPadding = 16.dp
val Gap = Arrangement.spacedBy(12.dp)

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

private val InlineMarkup = Regex("`([^`]+)`|\\*\\*([^*]+)\\*\\*|\\*([^*\\s][^*]*)\\*")

/** Content text with inline `code` (monospace), **bold** and *emphasis* (italic) spans. */
@Composable
fun richText(text: String): AnnotatedString {
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant
    return remember(text, codeBackground) {
        buildAnnotatedString {
            var at = 0
            for (m in InlineMarkup.findAll(text)) {
                append(text, at, m.range.first)
                val (code, bold, emphasis) = m.destructured
                when {
                    code.isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground)) { append(code) }
                    bold.isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
                    else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(emphasis) }
                }
                at = m.range.last + 1
            }
            append(text, at, text.length)
        }
    }
}
