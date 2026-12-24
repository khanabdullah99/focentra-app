package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ChapterEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.domain.StudyProgressCalculator
import com.example.domain.TimeUtils
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraTextField
import com.example.ui.components.SubjectIconOptions
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SubjectColors
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectFormDialog(
    initial: SubjectEntity? = null,
    defaultColorIndex: Int = 0,
    onDismiss: () -> Unit,
    onSave: (name: String, colorHex: Long, targetHours: Int, priority: Int, iconKey: String) -> Unit
) {
    val isEdit = initial != null
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var hours by remember(initial?.id) { mutableStateOf((initial?.targetHoursPerWeek ?: 5).toString()) }
    var priority by remember(initial?.id) { mutableIntStateOf(initial?.priority ?: 2) }
    var colorHex by remember(initial?.id) {
        mutableStateOf(initial?.colorHex ?: SubjectColors[defaultColorIndex % SubjectColors.size])
    }
    var iconKey by remember(initial?.id) { mutableStateOf(initial?.iconKey ?: "book") }
    val ext = FocentraThemeTokens.colors

    FocentraDialog(
        title = if (isEdit) "Edit Subject" else "New Subject",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        name.trim(),
                        colorHex,
                        (hours.toIntOrNull() ?: 5).coerceIn(1, 60),
                        priority,
                        iconKey
                    )
                }
            ) { Text(if (isEdit) "Save Changes" else "Create Subject") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FocentraTextField(
            value = name,
            onValueChange = { name = it },
            label = "Subject Name (custom allowed)",
            placeholder = "e.g., Organic Chemistry, Data Structures"
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocentraTextField(
                value = hours,
                onValueChange = { hours = it.filter { c -> c.isDigit() } },
                label = "Weekly Goal (hrs)",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }
        Text("Priority", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "Low", 2 to "Medium", 3 to "High").forEach { (p, label) ->
                FocentraChip(label = label, selected = priority == p, onClick = { priority = p }, showCheck = true)
            }
        }
        Text("Subject Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SubjectColors.forEach { hex ->
                val selected = hex == colorHex
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.onBackground else ext.cardBorder,
                            shape = CircleShape
                        )
                        .clickable { colorHex = hex },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected color",
                            tint = ext.bgBottom,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        Text("Subject Icon", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SubjectIconOptions.forEach { opt ->
                val selected = opt.key == iconKey
                val tint = Color(colorHex)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) tint.copy(alpha = 0.22f) else ext.bgTop)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) tint else ext.cardBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { iconKey = opt.key },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = opt.icon,
                        contentDescription = opt.label,
                        tint = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChapterFormDialog(
    subjectName: String,
    initial: ChapterEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        priority: Int,
        difficulty: Int,
        status: String,
        completionPercent: Int,
        estMinutes: Int,
        actualMinutes: Int,
        notes: String
    ) -> Unit
) {
    val isEdit = initial != null
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var priority by remember(initial?.id) { mutableIntStateOf(initial?.priority ?: 2) }
    var difficulty by remember(initial?.id) { mutableIntStateOf(initial?.difficulty ?: 2) }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: "NOT_STARTED") }
    var completionPct by remember(initial?.id) { mutableIntStateOf(initial?.completionPercent ?: 0) }
    var estMins by remember(initial?.id) { mutableStateOf((initial?.estimatedMinutes ?: 90).toString()) }
    var actualMins by remember(initial?.id) { mutableStateOf((initial?.actualMinutes ?: 0).toString()) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes ?: "") }
    val ext = FocentraThemeTokens.colors

    FocentraDialog(
        title = if (isEdit) "Edit Chapter" else "Add Chapter • $subjectName",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val est = (estMins.toIntOrNull() ?: 90).coerceIn(5, 1200)
                    val act = (actualMins.toIntOrNull() ?: 0).coerceIn(0, 5000)
                    onSave(name.trim(), priority, difficulty, status, completionPct, est, act, notes.trim())
                }
            ) { Text(if (isEdit) "Save Chapter" else "Add Chapter") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FocentraTextField(value = name, onValueChange = { name = it }, label = "Chapter Name")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocentraTextField(
                value = estMins,
                onValueChange = { estMins = it.filter { c -> c.isDigit() } },
                label = "Est. min",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            if (isEdit) {
                FocentraTextField(
                    value = actualMins,
                    onValueChange = { actualMins = it.filter { c -> c.isDigit() } },
                    label = "Actual min",
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        }
        Text("Priority", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "Low", 2 to "Medium", 3 to "High").forEach { (p, label) ->
                FocentraChip(label = label, selected = priority == p, onClick = { priority = p }, showCheck = true)
            }
        }
        Text("Revision Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                "NOT_STARTED" to "Not Started",
                "LEARNING" to "Learning",
                "REVISED" to "Revised",
                "PRACTICED" to "Practiced",
                "MASTERED" to "Mastered"
            ).forEach { (key, label) ->
                FocentraChip(
                    label = label,
                    selected = status == key,
                    onClick = {
                        status = key
                        completionPct = StudyProgressCalculator.defaultCompletionForStatus(key)
                    },
                    showCheck = true
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Completion", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "$completionPct%",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = completionPct.toFloat(),
            onValueChange = {
                val snapped = ((it / 5f).toInt() * 5).coerceIn(0, 100)
                completionPct = snapped
                status = StudyProgressCalculator.statusForCompletion(snapped, status)
            },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = ext.ringTrack
            )
        )
        Text("Difficulty", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "Easy", 2 to "Medium", 3 to "Hard").forEach { (d, label) ->
                FocentraChip(label = label, selected = difficulty == d, onClick = { difficulty = d })
            }
        }
        FocentraTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Personal Notes (optional)",
            placeholder = "Key formulas, weak topics, reminders",
            singleLine = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskFormDialog(
    subjects: List<SubjectEntity>,
    chapters: List<ChapterEntity>,
    initial: StudyTaskEntity? = null,
    preselectedSubject: SubjectEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        subjectId: Long?,
        subjectName: String,
        chapterId: Long?,
        priority: String,
        category: String,
        estMinutes: Int,
        deadlineMillis: Long?,
        status: String
    ) -> Unit
) {
    val isEdit = initial != null
    var title by remember(initial?.id) { mutableStateOf(initial?.title ?: "") }
    var description by remember(initial?.id) { mutableStateOf(initial?.description ?: "") }
    var selectedSubjectId by remember(initial?.id, preselectedSubject?.id) {
        mutableStateOf(initial?.subjectId ?: preselectedSubject?.id ?: subjects.firstOrNull()?.id)
    }
    var subjectName by remember(initial?.id, preselectedSubject?.id) {
        mutableStateOf(initial?.subjectName ?: preselectedSubject?.name ?: subjects.firstOrNull()?.name ?: "General")
    }
    var selectedChapterId by remember(initial?.id) { mutableStateOf(initial?.chapterId) }
    var estMins by remember(initial?.id) { mutableStateOf((initial?.estimatedMinutes ?: 45).toString()) }
    var priority by remember(initial?.id) { mutableStateOf(initial?.priority ?: "MEDIUM") }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "LEARN_CONCEPTS") }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: "NOT_STARTED") }
    var deadlineMillis by remember(initial?.id) { mutableStateOf(initial?.deadlineMillis) }

    val availableChapters = remember(chapters, selectedSubjectId) {
        if (selectedSubjectId != null) chapters.filter { it.subjectId == selectedSubjectId } else emptyList()
    }
    val todayStart = remember { StudyProgressCalculator.startOfDayMillis(System.currentTimeMillis()) }

    FocentraDialog(
        title = if (isEdit) "Edit Study Task" else "New Study Task",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        title.trim(),
                        description.trim(),
                        selectedSubjectId,
                        subjectName.trim().ifBlank { "General" },
                        selectedChapterId,
                        priority,
                        category,
                        (estMins.toIntOrNull() ?: 45).coerceIn(5, 600),
                        deadlineMillis,
                        status
                    )
                }
            ) { Text(if (isEdit) "Save Task" else "Create Task") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FocentraTextField(value = title, onValueChange = { title = it }, label = "Task Title")
        FocentraTextField(value = description, onValueChange = { description = it }, label = "Description (optional)", singleLine = false)

        if (subjects.isNotEmpty()) {
            Text("Subject", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                subjects.forEach { s ->
                    FocentraChip(
                        label = s.name,
                        selected = selectedSubjectId == s.id,
                        onClick = {
                            selectedSubjectId = s.id
                            subjectName = s.name
                            if (chapters.none { it.id == selectedChapterId && it.subjectId == s.id }) {
                                selectedChapterId = null
                            }
                        },
                        showCheck = true
                    )
                }
            }
        } else {
            FocentraTextField(value = subjectName, onValueChange = { subjectName = it }, label = "Subject Name")
        }

        if (availableChapters.isNotEmpty()) {
            Text("Chapter (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FocentraChip(
                    label = "None",
                    selected = selectedChapterId == null,
                    onClick = { selectedChapterId = null }
                )
                availableChapters.forEach { ch ->
                    FocentraChip(
                        label = ch.name,
                        selected = selectedChapterId == ch.id,
                        onClick = { selectedChapterId = ch.id },
                        showCheck = true
                    )
                }
            }
        }

        FocentraTextField(
            value = estMins,
            onValueChange = { estMins = it.filter { c -> c.isDigit() } },
            label = "Estimated minutes",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Text("Deadline", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                null to "None",
                todayStart to "Today",
                (todayStart + TimeUnit.DAYS.toMillis(1)) to "Tomorrow",
                (todayStart + TimeUnit.DAYS.toMillis(3)) to "+3 Days",
                (todayStart + TimeUnit.DAYS.toMillis(7)) to "Next Week"
            ).forEach { (millis, label) ->
                val isSelected = when {
                    millis == null -> deadlineMillis == null
                    deadlineMillis == null -> false
                    else -> StudyProgressCalculator.startOfDayMillis(deadlineMillis!!) == millis
                }
                FocentraChip(
                    label = label,
                    selected = isSelected,
                    onClick = { deadlineMillis = millis },
                    showCheck = true
                )
            }
        }

        Text("Priority", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("HIGH", "MEDIUM", "LOW").forEach { p ->
                FocentraChip(label = p, selected = priority == p, onClick = { priority = p }, showCheck = true)
            }
        }

        Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                "LEARN_CONCEPTS" to "Concepts",
                "REVISE_NOTES" to "Revise",
                "TEXTBOOK_QS" to "Questions",
                "PYQ" to "PYQs",
                "MOCK_TEST" to "Mock"
            ).forEach { (k, label) ->
                FocentraChip(label = label, selected = category == k, onClick = { category = k })
            }
        }

        if (isEdit) {
            Text("Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "NOT_STARTED" to "Pending",
                    "IN_PROGRESS" to "In Progress",
                    "RESCHEDULED" to "Rescheduled",
                    "COMPLETED" to "Completed"
                ).forEach { (k, label) ->
                    FocentraChip(label = label, selected = status == k, onClick = { status = k }, showCheck = true)
                }
            }
        }
    }
}

@Composable
fun TaskRescheduleDialog(
    task: StudyTaskEntity,
    onDismiss: () -> Unit,
    onSelectDeadline: (Long?) -> Unit
) {
    val todayStart = remember { StudyProgressCalculator.startOfDayMillis(System.currentTimeMillis()) }
    val ext = FocentraThemeTokens.colors
    val options = listOf(
        "Today" to todayStart,
        "Tomorrow" to (todayStart + TimeUnit.DAYS.toMillis(1)),
        "In 3 Days" to (todayStart + TimeUnit.DAYS.toMillis(3)),
        "Next Week" to (todayStart + TimeUnit.DAYS.toMillis(7)),
        "In 2 Weeks" to (todayStart + TimeUnit.DAYS.toMillis(14))
    )

    FocentraDialog(
        title = "Reschedule Task",
        onDismiss = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    ) {
        Text(
            task.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        options.forEach { (label, millis) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.bgTop)
                    .border(1.dp, ext.cardBorder, RoundedCornerShape(12.dp))
                    .clickable { onSelectDeadline(millis) }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    TimeUtils.formatDate(millis),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (task.deadlineMillis != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.dangerContainer.copy(alpha = 0.6f))
                    .clickable { onSelectDeadline(null) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Clear, contentDescription = null, tint = ext.danger, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear Deadline", style = MaterialTheme.typography.labelLarge, color = ext.danger)
            }
        }
    }
}
