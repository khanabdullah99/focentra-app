package com.example.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CoachActionType
import com.example.domain.GoalBreakdownPlan
import com.example.domain.GoalBreakdownStep
import com.example.domain.ProductivityInsightsReport
import com.example.domain.TimeUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraProgressCard
import com.example.ui.components.FocentraTextField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachBreakdownTab(
    goalInput: String,
    onGoalInputChange: (String) -> Unit,
    plan: GoalBreakdownPlan?,
    editableSteps: List<GoalBreakdownStep>,
    savedFeedback: String?,
    onGenerate: (String) -> Unit,
    onToggleStep: (Long) -> Unit,
    onUpdateStep: (GoalBreakdownStep) -> Unit,
    onRemoveStep: (Long) -> Unit,
    onSaveSelected: () -> Unit,
    onClearFeedback: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    var editingStep by remember { mutableStateOf<GoalBreakdownStep?>(null) }
    val selectedCount = editableSteps.count { it.selected }
    val selectedMinutes = editableSteps.filter { it.selected }.sumOf { it.estimatedMinutes }

    if (editingStep != null) {
        EditBreakdownStepDialog(
            step = editingStep!!,
            onDismiss = { editingStep = null },
            onSave = { updated ->
                onUpdateStep(updated)
                editingStep = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FocentraCard(elevated = true, highlightedBorder = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        "Break Down a Goal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Turn a large goal into editable study steps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                FocentraTextField(
                    value = goalInput,
                    onValueChange = onGoalInputChange,
                    label = "Your study goal",
                    placeholder = "e.g. Complete two Mathematics chapters",
                    modifier = Modifier.testTag("coach_breakdown_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Complete two Mathematics chapters",
                        "Revise one Physics chapter",
                        "Finish Chemistry organic notes"
                    ).forEach { sample ->
                        FocentraChip(
                            label = sample,
                            selected = false,
                            onClick = {
                                onGoalInputChange(sample)
                                onGenerate(sample)
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                FocentraPrimaryButton(
                    text = "Generate Steps",
                    icon = Icons.Default.Psychology,
                    enabled = goalInput.isNotBlank(),
                    onClick = { onGenerate(goalInput) },
                    testTag = "coach_breakdown_generate"
                )
            }
        }

        if (!savedFeedback.isNullOrBlank()) {
            item {
                FocentraInfoCard(
                    title = "Saved to Study Tasks",
                    body = savedFeedback,
                    icon = Icons.Default.CheckCircle,
                    accentColor = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(2.dp))
                TextButton(onClick = onClearFeedback) { Text("Dismiss") }
            }
        }

        if (plan != null && editableSteps.isNotEmpty()) {
            item {
                FocentraCard {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(text = plan.detectedSubject)
                        StatusPill(text = "${editableSteps.size} steps", color = ext.highlight)
                        StatusPill(
                            text = TimeUtils.formatDurationMinutes(selectedMinutes),
                            icon = Icons.Default.Timer,
                            color = ext.warning
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        plan.pacingAdvice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SectionHeader(title = "Editable Task Plan ($selectedCount selected)")
            }

            items(editableSteps, key = { it.id }) { step ->
                FocentraCard(
                    elevated = step.selected,
                    highlightedBorder = step.selected
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = step.selected,
                            onCheckedChange = { onToggleStep(step.id) },
                            modifier = Modifier.testTag("breakdown_check_${step.id}")
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { editingStep = step }
                                .padding(horizontal = 4.dp)
                        ) {
                            Text(
                                step.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                "${step.subjectName} • ${step.estimatedMinutes}m • ${step.priority.lowercase().replaceFirstChar { it.uppercase() }}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { editingStep = step },
                            modifier = Modifier.testTag("breakdown_edit_${step.id}")
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit ${step.title}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onRemoveStep(step.id) },
                            modifier = Modifier.testTag("breakdown_delete_${step.id}")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Remove ${step.title}",
                                tint = ext.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            item {
                FocentraPrimaryButton(
                    text = "Save $selectedCount ${if (selectedCount == 1) "Task" else "Tasks"}",
                    icon = Icons.Default.AddTask,
                    enabled = selectedCount > 0,
                    onClick = onSaveSelected,
                    testTag = "coach_save_breakdown_tasks"
                )
            }
        } else {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AutoAwesome,
                    title = "No plan yet",
                    description = "Enter a goal above to create steps."
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachInsightsTab(
    report: ProductivityInsightsReport,
    onAction: (CoachActionType) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Daily & Weekly Goals
        item {
            FocentraProgressCard(
                title = "Daily Goal Progress",
                valueText = "${TimeUtils.formatDurationMinutes(report.dailyMinutesToday)} / ${TimeUtils.formatDurationMinutes(report.dailyGoalMinutes)}",
                subtitle = "Weekly goal: ${TimeUtils.formatDurationMinutes(report.actualMinutesWeek)} / ${TimeUtils.formatDurationMinutes(report.weeklyGoalMinutes)} (${report.weeklyGoalPercent}%)",
                progress = (report.dailyGoalPercent / 100f).coerceIn(0f, 1f),
                badgeText = "${report.dailyGoalPercent}%",
                footer = "Recommended steady target: ~${TimeUtils.formatDurationMinutes(report.recommendedDailyMinutes)}/day • ${report.recommendedSessionMinutes}m sessions"
            )
        }

        // Sessions & Consistency Summary Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricMiniCard(
                    label = "Completed (7d)",
                    value = "${report.completedSessionsWeek}",
                    helper = if (report.exitedEarlyCountWeek > 0) "${report.exitedEarlyCountWeek} early exit(s)" else "All finished",
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    label = "Streak",
                    value = "${report.currentStreakDays}d",
                    helper = "Best: ${report.bestStreakDays}d",
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    label = "Tasks",
                    value = "${report.completedTasksCount}",
                    helper = "${report.pendingTasksCount} pending",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Planned vs Actual Study Time
        item {
            FocentraCard(elevated = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        "Planned vs Actual (Last 7 Days)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val adherence = report.planAdherencePercent
                if (adherence == null) {
                    Text(
                        "No sessions yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "${TimeUtils.formatDurationMinutes(report.actualMinutesWeek)} focused of ${TimeUtils.formatDurationMinutes(report.plannedMinutesWeek)} planned ($adherence%)",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FocentraProgressBar(
                        progress = (adherence / 100f).coerceIn(0f, 1f),
                        height = 8.dp,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        when {
                            adherence >= 85 -> "Plans match your pace well."
                            adherence >= 55 -> "Steady progress. Shorter blocks can help finish more."
                            else -> "Try ${report.recommendedSessionMinutes}m blocks for easier wins."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Subject Distribution
        item {
            FocentraCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        "Subject Distribution (7 Days)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (report.subjectMinutesWeek.isEmpty()) {
                    Text(
                        "No subject study minutes recorded this week yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val maxMins = report.subjectMinutesWeek.maxOf { it.second }.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        report.subjectMinutesWeek.take(6).forEach { (subject, mins) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        subject,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        TimeUtils.formatDurationMinutes(mins),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                FocentraProgressBar(progress = mins.toFloat() / maxMins, height = 6.dp)
                            }
                        }
                    }
                }
            }
        }

        // Recorded Distractions
        item {
            FocentraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = ext.warning, modifier = Modifier.size(18.dp))
                        Text(
                            "Recorded Distractions (7 Days)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    StatusPill(text = "${report.distractionCountWeek}", color = if (report.distractionCountWeek > 0) ext.warning else ext.textMuted)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    if (report.topDistractionReason != null) {
                        "Most frequent: ${report.topDistractionReason}" +
                            (report.peakDistractionWindow?.let { " • Peak time: $it" } ?: "")
                    } else {
                        "No distractions logged this week. Track interruptions in Distraction Log to spot patterns."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onAction(CoachActionType.OPEN_DISTRACTION_JOURNAL) }) {
                        Text("Distraction Log")
                    }
                    OutlinedButton(onClick = { onAction(CoachActionType.OPEN_FOCUS_SHIELD) }) {
                        Text("Focus Shield")
                    }
                }
            }
        }

        // Supportive Smart Recommendations
        item {
            SectionHeader(title = "Recommendations")
        }
        items(report.recommendations, key = { it.id }) { rec ->
            FocentraCard(elevated = true) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FocentraIconWell(
                        icon = Icons.Default.Lightbulb,
                        tint = ext.warning,
                        size = 36.dp,
                        iconSize = 18.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(text = rec.tag)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            rec.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            rec.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = { onAction(rec.action) }) {
                            Text(rec.action.label)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    helper: String,
    modifier: Modifier = Modifier
) {
    FocentraCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            helper,
            style = MaterialTheme.typography.labelSmall,
            color = FocentraThemeTokens.colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditBreakdownStepDialog(
    step: GoalBreakdownStep,
    onDismiss: () -> Unit,
    onSave: (GoalBreakdownStep) -> Unit
) {
    var title by remember { mutableStateOf(step.title) }
    var minutes by remember { mutableStateOf(step.estimatedMinutes.toString()) }
    var priority by remember { mutableStateOf(step.priority) }
    var notes by remember { mutableStateOf(step.notes) }

    FocentraDialog(
        title = "Edit Study Step",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        step.copy(
                            title = title.trim(),
                            estimatedMinutes = (minutes.toIntOrNull() ?: step.estimatedMinutes).coerceIn(5, 240),
                            priority = priority,
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FocentraTextField(value = title, onValueChange = { title = it }, label = "Task title")
        FocentraTextField(
            value = minutes,
            onValueChange = { minutes = it.filter(Char::isDigit).take(3) },
            label = "Estimated minutes (5–240)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Text("Priority", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("HIGH", "MEDIUM", "LOW").forEach { p ->
                FocentraChip(
                    label = p.lowercase().replaceFirstChar { it.uppercase() },
                    selected = priority == p,
                    onClick = { priority = p }
                )
            }
        }
        FocentraTextField(value = notes, onValueChange = { notes = it }, label = "Notes (optional)")
    }
}
