package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.TimeUtils
import com.example.ui.CompletedSessionSummary
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraParticleBurst
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraTextField
import com.example.ui.components.LocalFocentraMotionConfig
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun FocusCompletionScreen(
    summary: CompletedSessionSummary,
    onSaveReflection: (completedTarget: Boolean, rating: Int, note: String) -> Unit,
    onDone: () -> Unit,
    shortBreakMinutes: Int = 5,
    onTakeBreak: ((Int) -> Unit)? = null,
    onStartAnother: (() -> Unit)? = null
) {
    val ext = FocentraThemeTokens.colors
    val motion = LocalFocentraMotionConfig.current
    var hitTarget by remember(summary.sessionId) { mutableStateOf(summary.completedFull) }
    var rating by remember(summary.sessionId) { mutableIntStateOf(if (summary.completedFull) 4 else 3) }
    var note by remember(summary.sessionId) { mutableStateOf("") }
    var entered by remember(summary.sessionId) { mutableStateOf(!motion.allowMotion) }
    LaunchedEffect(summary.sessionId, motion.allowMotion) {
        entered = true
    }

    val badgeScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = tween(
            durationMillis = motion.durationMs(500),
            easing = FastOutSlowInEasing
        ),
        label = "completion_badge_scale"
    )

    val modeLabel = when (summary.mode) {
        "POMODORO" -> "Pomodoro"
        "DEEP_FOCUS" -> "Deep Focus"
        "STOPWATCH" -> "Stopwatch"
        else -> "Countdown"
    }
    val statusColor = if (summary.completedFull) MaterialTheme.colorScheme.primary else ext.warning
    val plannedSec = if (summary.plannedDurationSeconds > 0) summary.plannedDurationSeconds else summary.durationSeconds
    val completionPct = ((summary.durationSeconds.toFloat() / plannedSec.coerceAtLeast(1)) * 100f)
        .toInt()
        .coerceIn(0, 100)

    FocentraBackdrop(bottomGlow = true) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (summary.completedFull && motion.allowConfetti) {
                FocentraParticleBurst(
                    triggerKey = summary.sessionId,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .scale(badgeScale)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.5.dp, statusColor.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (summary.completedFull) Icons.Default.CheckCircle else Icons.Default.Schedule,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                StatusPill(
                    text = if (summary.completedFull) "Completed" else "Saved Early",
                    color = statusColor
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (summary.completedFull) "Focus Complete!" else "Progress Saved",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(summary.subjectName)
                        if (summary.taskTitle.isNotBlank()) {
                            append(" • ")
                            append(summary.taskTitle)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Summary metrics card
                FocentraCard(
                    elevated = true,
                    highlightedBorder = summary.completedFull,
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CompletionStatColumn(
                            label = "Focused",
                            value = TimeUtils.formatDurationSecondsClock(summary.durationSeconds),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        CompletionStatColumn(
                            label = "Planned",
                            value = if (summary.mode == "STOPWATCH") "Open" else TimeUtils.formatDurationSecondsClock(plannedSec),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        CompletionStatColumn(
                            label = "Earned",
                            value = "+${summary.xpEarned} XP",
                            color = ext.highlight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.bgTop)
                            .border(1.dp, ext.cardBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = modeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = if (summary.mode == "STOPWATCH") "Saved" else "$completionPct% of target",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Optional reflection card
                FocentraCard(
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Quick Reflection",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Target met?", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocentraChip("Yes", hitTarget, { hitTarget = true }, showCheck = true)
                        FocentraChip("Partially", !hitTarget, { hitTarget = false }, showCheck = true)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Focus rating", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        (1..5).forEach { star ->
                            IconButton(onClick = { rating = star }) {
                                Icon(
                                    imageVector = if (star <= rating) Icons.Default.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "Rate $star out of 5 stars",
                                    tint = if (star <= rating) ext.warning else ext.textMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FocentraTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = "Note (optional)",
                        placeholder = "Next step or takeaway"
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                FocentraPrimaryButton(
                    text = "Finish Session",
                    onClick = { onSaveReflection(hitTarget, rating, note) },
                    testTag = "completion_save_reflection_button"
                )
                if (onTakeBreak != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FocentraSecondaryButton(
                        text = "Take a Break (${shortBreakMinutes}m)",
                        icon = Icons.Default.Coffee,
                        onClick = { onTakeBreak(shortBreakMinutes) },
                        testTag = "completion_take_break_button"
                    )
                }
                if (onStartAnother != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FocentraSecondaryButton(
                        text = "Start Another Session",
                        icon = Icons.Default.Replay,
                        onClick = onStartAnother,
                        testTag = "completion_start_another_button"
                    )
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    FocentraSecondaryButton(
                        text = "Skip Reflection",
                        onClick = onDone,
                        testTag = "completion_done_button"
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CompletionStatColumn(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
