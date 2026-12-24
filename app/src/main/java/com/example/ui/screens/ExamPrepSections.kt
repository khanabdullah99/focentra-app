package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChapterEntity
import com.example.data.local.ExamProfileEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.domain.ExamCountdownSummary
import com.example.domain.ExamPrepEngine
import com.example.domain.ExamPrepStage
import com.example.domain.ExamStageProgress
import com.example.domain.TimeUtils
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamEditorDialog(
    existing: ExamProfileEntity?,
    availableSubjects: List<SubjectEntity>,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        board: String,
        dateMillis: Long,
        targetHours: Int,
        subjectsCsv: String,
        revisionTarget: Int,
        practiceTarget: Int,
        notes: String
    ) -> Unit
) {
    val context = LocalContext.current
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var board by remember(existing?.id) { mutableStateOf(existing?.boardOrType ?: "CBSE") }
    var selectedDateMillis by remember(existing?.id) {
        mutableLongStateOf(
            existing?.examDateMillis ?: (System.currentTimeMillis() + TimeUnit.DAYS.toMillis(45))
        )
    }
    var targetHours by remember(existing?.id) { mutableStateOf((existing?.targetHoursTotal ?: 100).toString()) }
    var revisionTarget by remember(existing?.id) { mutableStateOf((existing?.revisionTargetCount ?: 5).toString()) }
    var practiceTarget by remember(existing?.id) { mutableStateOf((existing?.practiceTargetCount ?: 10).toString()) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var selectedSubjects by remember(existing?.id) {
        mutableStateOf(ExamPrepEngine.parseSubjectsCsv(existing?.subjectsCsv.orEmpty()).toSet())
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val openDatePicker = {
        val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val picked = Calendar.getInstance().apply {
                    set(year, month, day, 9, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                selectedDateMillis = picked.timeInMillis
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    FocentraDialog(
        title = if (existing == null) "Add Exam Countdown" else "Edit Exam Profile",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                modifier = Modifier.testTag("exam_save_button"),
                onClick = {
                    if (name.isBlank()) {
                        errorText = "Enter an exam name."
                        return@Button
                    }
                    onSave(
                        name.trim(),
                        board.trim().ifBlank { "CBSE" },
                        selectedDateMillis,
                        (targetHours.toIntOrNull() ?: 80).coerceIn(1, 2000),
                        ExamPrepEngine.formatSubjectsCsv(selectedSubjects),
                        (revisionTarget.toIntOrNull() ?: 5).coerceIn(1, 200),
                        (practiceTarget.toIntOrNull() ?: 10).coerceIn(1, 500),
                        notes.trim()
                    )
                }
            ) { Text(if (existing == null) "Save Exam" else "Update Exam") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FocentraTextField(
            value = name,
            onValueChange = {
                name = it
                errorText = null
            },
            label = "Exam Name (e.g. Board Maths)",
            modifier = Modifier.testTag("exam_name_input")
        )
        if (errorText != null) {
            Text(
                errorText!!,
                style = MaterialTheme.typography.bodySmall,
                color = FocentraThemeTokens.colors.danger
            )
        }
        Text("Board / Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("CBSE", "ICSE", "State", "JEE", "NEET", "CUET", "Semester", "Other").forEach { b ->
                FocentraChip(label = b, selected = board == b, onClick = { board = b })
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .clickable(onClick = openDatePicker)
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .testTag("exam_date_picker_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Default.CalendarToday,
                    contentDescription = "Pick exam date",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text("Exam Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        TimeUtils.formatDate(selectedDateMillis),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            StatusPill(text = "${ExamPrepEngine.computeDaysUntil(selectedDateMillis, System.currentTimeMillis())}d")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocentraTextField(
                value = targetHours,
                onValueChange = { targetHours = it.filter { c -> c.isDigit() } },
                label = "Study hrs",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            FocentraTextField(
                value = revisionTarget,
                onValueChange = { revisionTarget = it.filter { c -> c.isDigit() } },
                label = "Rev. goal",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            FocentraTextField(
                value = practiceTarget,
                onValueChange = { practiceTarget = it.filter { c -> c.isDigit() } },
                label = "Practice goal",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }
        if (availableSubjects.isNotEmpty()) {
            Text(
                "Linked Subjects (optional)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                availableSubjects.forEach { sub ->
                    val selected = sub.name in selectedSubjects
                    FocentraChip(
                        label = sub.name,
                        selected = selected,
                        showCheck = true,
                        onClick = {
                            selectedSubjects = if (selected) selectedSubjects - sub.name else selectedSubjects + sub.name
                        }
                    )
                }
            }
        }
        FocentraTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Notes / Key Focus Areas (optional)",
            singleLine = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamCountdownCard(
    summary: ExamCountdownSummary,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val exam = summary.exam
    val ext = FocentraThemeTokens.colors
    val urgent = !summary.isPast && summary.daysLeft in 0..14
    val accent = when {
        summary.isPast -> MaterialTheme.colorScheme.onSurfaceVariant
        urgent -> ext.warning
        else -> MaterialTheme.colorScheme.primary
    }

    FocentraCard(
        elevated = true,
        highlightedBorder = isSelected || urgent,
        onClick = onSelect
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(text = exam.boardOrType, color = accent)
                    if (isSelected) StatusPill(text = "Focused", color = ext.info)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    exam.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Date: ${TimeUtils.formatDate(exam.examDateMillis)} • Goal ${exam.targetHoursTotal}h",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (summary.isPast) "Done" else "${summary.daysLeft}",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = accent
                    )
                    if (!summary.isPast) {
                        Text("days", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        FocentraProgressBar(progress = summary.syllabusProgress, height = 6.dp, accentColor = accent)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Ch ${summary.completedChaptersCount}/${summary.linkedChaptersCount} • Rev ${summary.revisedChaptersCount}/${summary.revisionTargetCount} • Prac ${summary.practiceDoneCount}/${summary.practiceTargetCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Edit ${exam.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete ${exam.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (summary.linkedSubjectNames.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                summary.linkedSubjectNames.forEach { sName ->
                    StatusPill(text = sName, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        if (exam.notes.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                exam.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PrepStagesCard(
    stages: List<ExamStageProgress>,
    onQuickAddTask: (ExamPrepStage) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraCard(elevated = true) {
        Text("Preparation Checklist", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Tracked from your study tasks.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        stages.forEachIndexed { idx, item ->
            val accent = when {
                item.totalCount == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                item.fraction >= 1f -> MaterialTheme.colorScheme.primary
                item.completedCount > 0 -> ext.info
                else -> ext.warning
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            item.stage.label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "${item.completedCount}/${item.totalCount}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = accent
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    FocentraProgressBar(progress = item.fraction, height = 5.dp, accentColor = accent)
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = { onQuickAddTask(item.stage) },
                    modifier = Modifier.testTag("exam_add_stage_${item.stage.name.lowercase()}")
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Add ${item.stage.label} task",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (idx < stages.lastIndex) {
                HorizontalDivider(color = ext.divider)
            }
        }
    }
}

@Composable
fun PendingChaptersCard(
    pendingChapters: List<ChapterEntity>,
    subjectNamesById: Map<Long, String>,
    onOpenSubjects: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Pending Chapters (${pendingChapters.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                Text("Sorted by priority and completion.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onOpenSubjects) { Text("Manage") }
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (pendingChapters.isEmpty()) {
            Text(
                "No pending chapters.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            pendingChapters.take(6).forEachIndexed { idx, ch ->
                val subName = subjectNamesById[ch.subjectId] ?: "General"
                val priorityColor = when (ch.priority) {
                    3 -> ext.danger
                    2 -> ext.warning
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            ch.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "$subName • ${ch.status.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(text = "${ch.completionPercent}%", color = priorityColor)
                }
                if (idx < minOf(pendingChapters.lastIndex, 5)) {
                    HorizontalDivider(color = ext.divider)
                }
            }
        }
    }
}

@Composable
fun UpcomingPrepTasksCard(
    tasks: List<StudyTaskEntity>,
    onToggleDone: (StudyTaskEntity) -> Unit,
    onOpenTasks: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Upcoming Prep Tasks (${tasks.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            TextButton(onClick = onOpenTasks) { Text("View All") }
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (tasks.isEmpty()) {
            Text(
                "No upcoming tasks.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            tasks.take(6).forEachIndexed { idx, task ->
                val done = task.status == "COMPLETED"
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onToggleDone(task) }) {
                        Icon(
                            if (done) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                            contentDescription = if (done) "Mark ${task.title} incomplete" else "Mark ${task.title} complete",
                            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            task.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val due = task.deadlineMillis?.let { " • Due ${TimeUtils.formatDate(it)}" }.orEmpty()
                        Text(
                            "${task.subjectName} • ${ExamPrepEngine.stageLabelForCategory(task.category)}$due",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "${task.estimatedMinutes}m",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (idx < minOf(tasks.lastIndex, 5)) {
                    HorizontalDivider(color = ext.divider)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickExamTaskDialog(
    stage: ExamPrepStage,
    subjects: List<SubjectEntity>,
    onDismiss: () -> Unit,
    onAdd: (title: String, subject: SubjectEntity?, estMinutes: Int, priority: String) -> Unit
) {
    var title by remember(stage) { mutableStateOf("") }
    var selectedSubject by remember(subjects) { mutableStateOf(subjects.firstOrNull()) }
    var estMinutes by remember(stage) { mutableStateOf(stage.defaultMinutes.toString()) }
    var priority by remember { mutableStateOf("HIGH") }

    FocentraDialog(
        title = "Add ${stage.label} Task",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onAdd(
                        title.trim(),
                        selectedSubject,
                        (estMinutes.toIntOrNull() ?: stage.defaultMinutes).coerceIn(5, 600),
                        priority
                    )
                }
            ) { Text("Add Task") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FocentraTextField(
            value = title,
            onValueChange = { title = it },
            label = "Task title (e.g. Ch 4 ${stage.shortLabel})"
        )
        if (subjects.isNotEmpty()) {
            Text("Subject", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                subjects.forEach { sub ->
                    FocentraChip(
                        label = sub.name,
                        selected = selectedSubject?.id == sub.id,
                        onClick = { selectedSubject = sub }
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocentraTextField(
                value = estMinutes,
                onValueChange = { estMinutes = it.filter { c -> c.isDigit() } },
                label = "Minutes",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }
        Text("Priority", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("HIGH", "MEDIUM", "LOW").forEach { p ->
                FocentraChip(label = p.lowercase().replaceFirstChar { it.uppercase() }, selected = priority == p, onClick = { priority = p })
            }
        }
    }
}
