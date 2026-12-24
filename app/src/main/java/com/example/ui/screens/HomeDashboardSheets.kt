package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.domain.TimeUtils
import com.example.ui.components.FocentraBottomSheet
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraSegmentedTabs
import com.example.ui.components.FocentraTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickStartFocusSheet(
    subjects: List<SubjectEntity>,
    tasks: List<StudyTaskEntity>,
    initialMode: String,
    defaultDurationMinutes: Int,
    onDismiss: () -> Unit,
    onStart: (
        mode: String,
        subjectId: Long?,
        subjectName: String,
        taskId: Long?,
        taskTitle: String,
        durationMinutes: Int
    ) -> Unit
) {
    val subjectOptions = remember(subjects) {
        if (subjects.isEmpty()) listOf("General" to null)
        else subjects.map { it.name to it.id } + ("General" to null)
    }
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var selectedSubjectName by remember(subjectOptions) { mutableStateOf(subjectOptions.first().first) }
    var selectedTaskId by remember { mutableStateOf<Long?>(null) }
    var durationMinutes by remember(initialMode, defaultDurationMinutes) {
        mutableIntStateOf(if (initialMode == "POMODORO") 25 else defaultDurationMinutes.coerceIn(15, 180))
    }

    val pendingTasks = remember(tasks, selectedSubjectName) {
        val incomplete = tasks.filter { it.status != "COMPLETED" }
        val matching = incomplete.filter { it.subjectName.equals(selectedSubjectName, ignoreCase = true) }
        if (matching.isNotEmpty()) matching else incomplete
    }
    val selectedTask = pendingTasks.find { it.id == selectedTaskId }

    FocentraBottomSheet(
        title = if (selectedMode == "POMODORO") "Start Pomodoro" else "Start Focus Session",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FocentraSegmentedTabs(
                tabs = listOf("Focus Timer", "Pomodoro"),
                selectedIndex = if (selectedMode == "POMODORO") 1 else 0,
                onSelect = { idx ->
                    selectedMode = if (idx == 1) "POMODORO" else "COUNTDOWN"
                    durationMinutes = if (idx == 1) 25 else defaultDurationMinutes.coerceIn(15, 180)
                },
                modifier = Modifier.padding(horizontal = 0.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Subject",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(subjectOptions, key = { "${it.second}_${it.first}" }) { (name, _) ->
                        FocentraChip(
                            label = name,
                            selected = selectedSubjectName == name,
                            showCheck = true,
                            onClick = {
                                selectedSubjectName = name
                                selectedTaskId = null
                            }
                        )
                    }
                }
            }

            if (pendingTasks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Task (optional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        item {
                            FocentraChip(
                                label = "No task",
                                selected = selectedTaskId == null,
                                onClick = { selectedTaskId = null }
                            )
                        }
                        items(pendingTasks, key = { it.id }) { task ->
                            FocentraChip(
                                label = task.title,
                                selected = selectedTaskId == task.id,
                                showCheck = true,
                                onClick = {
                                    selectedTaskId = task.id
                                    if (selectedMode != "POMODORO") {
                                        durationMinutes = task.estimatedMinutes.coerceIn(15, 180)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedMode == "POMODORO") "Focus Cycle" else "Duration",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = TimeUtils.formatDurationMinutes(durationMinutes),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val presets = if (selectedMode == "POMODORO") listOf(20, 25, 30, 45, 50) else listOf(15, 25, 45, 60, 90, 120)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { mins ->
                        FocentraChip(
                            label = if (mins >= 60 && mins % 60 == 0) "${mins / 60}h" else "${mins}m",
                            selected = durationMinutes == mins,
                            onClick = { durationMinutes = mins }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            FocentraPrimaryButton(
                text = if (selectedMode == "POMODORO") "Start Pomodoro" else "Start Focus",
                icon = Icons.Default.PlayArrow,
                onClick = {
                    val subjectId = subjectOptions.firstOrNull { it.first == selectedSubjectName }?.second
                    onStart(
                        selectedMode,
                        subjectId,
                        selectedSubjectName,
                        selectedTask?.id,
                        selectedTask?.title ?: "",
                        durationMinutes
                    )
                },
                testTag = "home_sheet_start_button"
            )
        }
    }
}

@Composable
fun ScheduledBlockDetailSheet(
    classified: ClassifiedScheduleBlock,
    onDismiss: () -> Unit,
    onStartFocus: (ScheduleBlockEntity) -> Unit,
    onToggleComplete: (ScheduleBlockEntity) -> Unit,
    onOpenPlanner: () -> Unit
) {
    val block = classified.block
    val ext = FocentraThemeTokens.colors
    val isDone = classified.status == ScheduleBlockStatus.COMPLETED
    val statusLabel = when (classified.status) {
        ScheduleBlockStatus.COMPLETED -> "Completed"
        ScheduleBlockStatus.CURRENT -> "Current"
        ScheduleBlockStatus.UPCOMING -> "Upcoming"
        ScheduleBlockStatus.MISSED -> "Missed"
    }
    val statusColor = when (classified.status) {
        ScheduleBlockStatus.COMPLETED -> MaterialTheme.colorScheme.primary
        ScheduleBlockStatus.CURRENT -> ext.highlight
        ScheduleBlockStatus.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
        ScheduleBlockStatus.MISSED -> ext.warning
    }

    FocentraBottomSheet(
        title = "Scheduled Session",
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FocentraIconWell(
                icon = if (isDone) Icons.Default.CheckCircle else Icons.Default.Timer,
                tint = statusColor,
                size = 44.dp,
                iconSize = 22.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = block.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${block.subjectName} • ${block.durationMinutes} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(text = statusLabel, color = statusColor)
        }

        HorizontalDivider(color = ext.divider)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Scheduled Time",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = TimeUtils.formatTimeOfDay(block.startHour, block.startMinute),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        FocentraPrimaryButton(
            text = if (isDone) "Study Again" else "Start Focus",
            icon = Icons.Default.PlayArrow,
            onClick = { onStartFocus(block) }
        )

        FocentraSecondaryButton(
            text = if (isDone) "Mark Incomplete" else "Mark Done",
            icon = Icons.Default.CheckCircle,
            tint = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            onClick = { onToggleComplete(block) }
        )

        TextButton(
            onClick = onOpenPlanner,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Edit in Study Planner", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddTaskSheet(
    subjects: List<SubjectEntity>,
    onDismiss: () -> Unit,
    onAddTask: (
        title: String,
        subjectName: String,
        subjectId: Long?,
        estMinutes: Int,
        priority: String
    ) -> Unit
) {
    val subjectNames = remember(subjects) {
        if (subjects.isEmpty()) listOf("General")
        else subjects.map { it.name }
    }
    var title by remember { mutableStateOf("") }
    var subjectName by remember(subjectNames) { mutableStateOf(subjectNames.first()) }
    var estMins by remember { mutableStateOf("45") }
    var priority by remember { mutableStateOf("MEDIUM") }

    FocentraBottomSheet(
        title = "Add Study Task",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FocentraTextField(
                value = title,
                onValueChange = { title = it },
                label = "Task Title",
                placeholder = "e.g., Solve quadratic equations",
                modifier = Modifier.testTag("home_quick_task_title")
            )

            Text("Subject", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(subjectNames) { name ->
                    FocentraChip(
                        label = name,
                        selected = subjectName == name,
                        showCheck = true,
                        onClick = { subjectName = name }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FocentraTextField(
                    value = estMins,
                    onValueChange = { estMins = it.filter { c -> c.isDigit() } },
                    label = "Minutes",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Priority", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("HIGH", "MEDIUM", "LOW").forEach { p ->
                    FocentraChip(
                        label = p.lowercase().replaceFirstChar { it.uppercase() },
                        selected = priority == p,
                        showCheck = true,
                        onClick = { priority = p }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            FocentraPrimaryButton(
                text = "Save Task",
                icon = Icons.Default.AddTask,
                enabled = title.isNotBlank(),
                onClick = {
                    val subjectId = subjects.find { it.name.equals(subjectName, ignoreCase = true) }?.id
                    onAddTask(
                        title.trim(),
                        subjectName,
                        subjectId,
                        (estMins.toIntOrNull() ?: 45).coerceIn(5, 360),
                        priority
                    )
                }
            )
        }
    }
}
