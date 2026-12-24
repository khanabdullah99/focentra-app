package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ChapterEntity
import com.example.data.local.ExamProfileEntity
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import com.example.domain.PlannerEngine
import com.example.domain.PlannerGeneratorConfig
import com.example.domain.StudyProgressCalculator
import com.example.domain.TimeUtils
import com.example.domain.TimeWindow
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraTextField
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerSessionFormDialog(
    initial: ScheduleBlockEntity? = null,
    defaultDateKey: String,
    subjects: List<SubjectEntity>,
    chapters: List<ChapterEntity>,
    tasks: List<StudyTaskEntity>,
    existingBlocks: List<ScheduleBlockEntity>,
    unavailableWindows: List<TimeWindow>,
    onDismiss: () -> Unit,
    onSave: (ScheduleBlockEntity) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val today = remember { PlannerEngine.todayKey() }

    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var selectedSubjectId by remember {
        mutableStateOf(
            initial?.subjectId
                ?: subjects.find { it.name.equals(initial?.subjectName, ignoreCase = true) }?.id
                ?: subjects.firstOrNull()?.id
        )
    }
    var selectedSubjectName by remember {
        mutableStateOf(
            initial?.subjectName?.ifBlank { null }
                ?: subjects.firstOrNull()?.name
                ?: "General"
        )
    }
    var selectedChapterId by remember { mutableStateOf(initial?.chapterId) }
    var selectedChapterName by remember { mutableStateOf(initial?.chapterName.orEmpty()) }
    var selectedTaskId by remember { mutableStateOf(initial?.taskId) }
    var selectedTaskTitle by remember { mutableStateOf(initial?.taskTitle.orEmpty()) }

    var dateKey by remember {
        mutableStateOf(
            initial?.scheduledDateKey?.ifBlank { defaultDateKey } ?: defaultDateKey
        )
    }
    var startHourText by remember { mutableStateOf((initial?.startHour ?: 17).toString()) }
    var startMinText by remember { mutableStateOf((initial?.startMinute ?: 0).toString().padStart(2, '0')) }
    var durationMin by remember { mutableIntStateOf(initial?.durationMinutes ?: 45) }
    var priority by remember { mutableStateOf(initial?.priority ?: "MEDIUM") }
    var sessionKind by remember { mutableStateOf(initial?.sessionKind ?: "STUDY") }
    var repeatRule by remember { mutableStateOf(initial?.repeatRule ?: "ONCE") }
    var repeatMask by remember {
        mutableIntStateOf(
            initial?.repeatDaysMask ?: (1 shl PlannerEngine.dayBitIndex(defaultDateKey))
        )
    }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

    val startHour = (startHourText.toIntOrNull() ?: 17).coerceIn(0, 23)
    val startMin = (startMinText.toIntOrNull() ?: 0).coerceIn(0, 59)

    val subjectChapters = remember(chapters, selectedSubjectId) {
        if (selectedSubjectId == null) emptyList()
        else chapters.filter { it.subjectId == selectedSubjectId }
    }
    val subjectTasks = remember(tasks, selectedSubjectId) {
        tasks.filter {
            !StudyProgressCalculator.isTaskCompleted(it) &&
                (selectedSubjectId == null || it.subjectId == selectedSubjectId)
        }.take(8)
    }

    val candidate = remember(
        initial, title, selectedSubjectId, selectedSubjectName, selectedChapterId, selectedChapterName,
        selectedTaskId, selectedTaskTitle, dateKey, startHour, startMin, durationMin,
        priority, repeatRule, repeatMask, notes, sessionKind
    ) {
        ScheduleBlockEntity(
            id = initial?.id ?: 0L,
            title = title.trim().ifBlank {
                buildString {
                    append(selectedSubjectName.ifBlank { "Study" })
                    if (selectedChapterName.isNotBlank()) append(": $selectedChapterName")
                }
            },
            subjectId = selectedSubjectId,
            subjectName = selectedSubjectName.ifBlank { "General" },
            chapterId = selectedChapterId,
            chapterName = selectedChapterName,
            taskId = selectedTaskId,
            taskTitle = selectedTaskTitle,
            scheduledDateKey = if (repeatRule == "ONCE") dateKey else dateKey,
            dayOfWeek = when (repeatRule) {
                "DAILY" -> 0
                else -> PlannerEngine.dayOfWeek1To7(dateKey)
            },
            startHour = startHour,
            startMinute = startMin,
            durationMinutes = durationMin.coerceIn(15, 240),
            priority = priority,
            repeatRule = repeatRule,
            repeatDaysMask = when (repeatRule) {
                "DAILY" -> 0b1111111
                "WEEKDAYS" -> 0b0011111
                "WEEKLY" -> 1 shl PlannerEngine.dayBitIndex(dateKey)
                "ONCE" -> 1 shl PlannerEngine.dayBitIndex(dateKey)
                else -> repeatMask.takeIf { it != 0 } ?: (1 shl PlannerEngine.dayBitIndex(dateKey))
            },
            notes = notes.trim(),
            slotType = TimeUtils.slotTypeForHour(startHour),
            lastCompletedDayKey = initial?.lastCompletedDayKey.orEmpty(),
            completedDayKeys = initial?.completedDayKeys.orEmpty(),
            skippedDayKeys = initial?.skippedDayKeys.orEmpty(),
            sessionKind = sessionKind
        )
    }

    val conflicts = remember(existingBlocks, candidate, dateKey) {
        PlannerEngine.findConflictsForCandidate(existingBlocks, candidate, dateKey, checkDays = 7)
    }
    val alternatives = remember(conflicts, existingBlocks, dateKey, durationMin, startHour, startMin, unavailableWindows) {
        if (conflicts.isEmpty()) emptyList()
        else PlannerEngine.suggestAlternativeSlots(
            existingBlocks = existingBlocks,
            dateKey = dateKey,
            durationMinutes = durationMin,
            preferredStartMinutes = startHour * 60 + startMin,
            unavailableWindows = unavailableWindows,
            excludeBlockId = initial?.id ?: 0L,
            maxSuggestions = 4
        )
    }

    val endLabel = remember(startHour, startMin, durationMin) {
        PlannerEngine.formatEndTime(startHour, startMin, durationMin)
    }

    FocentraDialog(
        title = if (initial == null) "Schedule Study Session" else "Edit Study Session",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSave(candidate) },
                modifier = Modifier.testTag("planner_save_session_button")
            ) {
                Text(if (conflicts.isNotEmpty()) "Save Anyway" else if (initial == null) "Schedule" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        // Conflict Warning Banner + one-tap alternative slots
        if (conflicts.isNotEmpty()) {
            val first = conflicts.first()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.warning.copy(alpha = 0.14f))
                    .border(1.dp, ext.warning.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = ext.warning, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "Time overlap detected",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.warning
                    )
                }
                Text(
                    "Overlaps \"${first.blockB.title}\" by ${first.overlapMinutes}m on ${PlannerEngine.formatDayHeader(first.dateKey)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (alternatives.isNotEmpty()) {
                    Text(
                        "Suggested free slots:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        alternatives.forEach { slot ->
                            FocentraChip(
                                label = TimeUtils.formatTimeOfDay(slot.startHour, slot.startMinute),
                                selected = false,
                                onClick = {
                                    startHourText = slot.startHour.toString()
                                    startMinText = slot.startMinute.toString().padStart(2, '0')
                                }
                            )
                        }
                    }
                }
            }
        }

        // Title
        FocentraTextField(
            value = title,
            onValueChange = { title = it },
            label = "Session Title (optional — auto-fills from subject/chapter)",
            modifier = Modifier.testTag("planner_title_input")
        )

        // Subject picker
        Text("Subject", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (subjects.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                subjects.forEach { sub ->
                    FocentraChip(
                        label = sub.name,
                        selected = selectedSubjectId == sub.id,
                        onClick = {
                            selectedSubjectId = sub.id
                            selectedSubjectName = sub.name
                            selectedChapterId = null
                            selectedChapterName = ""
                            selectedTaskId = null
                            selectedTaskTitle = ""
                        },
                        showCheck = true
                    )
                }
            }
        } else {
            FocentraTextField(
                value = selectedSubjectName,
                onValueChange = { selectedSubjectName = it },
                label = "Subject name"
            )
        }

        // Chapter picker
        if (subjectChapters.isNotEmpty()) {
            Text("Chapter (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FocentraChip(
                    label = "None",
                    selected = selectedChapterId == null,
                    onClick = {
                        selectedChapterId = null
                        selectedChapterName = ""
                    }
                )
                subjectChapters.forEach { ch ->
                    FocentraChip(
                        label = ch.name,
                        selected = selectedChapterId == ch.id,
                        onClick = {
                            selectedChapterId = ch.id
                            selectedChapterName = ch.name
                        },
                        showCheck = true
                    )
                }
            }
        }

        // Task picker
        if (subjectTasks.isNotEmpty()) {
            Text("Linked Task (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FocentraChip(
                    label = "None",
                    selected = selectedTaskId == null,
                    onClick = {
                        selectedTaskId = null
                        selectedTaskTitle = ""
                    }
                )
                subjectTasks.forEach { t ->
                    FocentraChip(
                        label = t.title,
                        selected = selectedTaskId == t.id,
                        onClick = {
                            selectedTaskId = t.id
                            selectedTaskTitle = t.title
                            durationMin = t.estimatedMinutes.coerceIn(15, 240)
                        },
                        showCheck = true
                    )
                }
            }
        }

        // Date selector
        Text("Date", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ext.cardElevated)
                .border(1.dp, ext.cardBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { dateKey = PlannerEngine.shiftDateKey(dateKey, -1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
            }
            Text(
                PlannerEngine.formatDayHeader(dateKey),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            IconButton(onClick = { dateKey = PlannerEngine.shiftDateKey(dateKey, 1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FocentraChip("Today", dateKey == today, { dateKey = today })
            FocentraChip("Tomorrow", dateKey == PlannerEngine.shiftDateKey(today, 1), { dateKey = PlannerEngine.shiftDateKey(today, 1) })
            FocentraChip("+2d", dateKey == PlannerEngine.shiftDateKey(today, 2), { dateKey = PlannerEngine.shiftDateKey(today, 2) })
        }

        // Start & End Time / Duration
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FocentraTextField(
                value = startHourText,
                onValueChange = { startHourText = it.filter { c -> c.isDigit() }.take(2) },
                label = "Start Hr (0-23)",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            FocentraTextField(
                value = startMinText,
                onValueChange = { startMinText = it.filter { c -> c.isDigit() }.take(2) },
                label = "Min (0-59)",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "Ends at $endLabel",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                TimeUtils.formatDurationMinutes(durationMin),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(25, 30, 45, 60, 75, 90, 120).forEach { preset ->
                FocentraChip(
                    label = TimeUtils.formatDurationMinutes(preset),
                    selected = durationMin == preset,
                    onClick = { durationMin = preset }
                )
            }
        }

        // Session Type & Priority
        Text("Session Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("STUDY" to "Study", "REVISION" to "Revision", "PRACTICE" to "Practice Qs").forEach { (key, label) ->
                FocentraChip(label, sessionKind == key, { sessionKind = key })
            }
        }

        Text("Priority", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("HIGH" to "High", "MEDIUM" to "Medium", "LOW" to "Low").forEach { (key, label) ->
                FocentraChip(label, priority == key, { priority = key })
            }
        }

        // Repeat Rule
        Text("Repeat", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "ONCE" to "Once",
                "DAILY" to "Daily",
                "WEEKDAYS" to "Weekdays",
                "WEEKLY" to "Weekly",
                "CUSTOM" to "Custom Days"
            ).forEach { (key, label) ->
                FocentraChip(label, repeatRule == key, { repeatRule = key })
            }
        }
        if (repeatRule == "CUSTOM") {
            val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                dayLabels.forEachIndexed { idx, label ->
                    val active = ((repeatMask shr idx) and 1) == 1
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (active) MaterialTheme.colorScheme.primary else ext.cardElevated)
                            .border(1.dp, if (active) MaterialTheme.colorScheme.primary else ext.cardBorder, CircleShape)
                            .clickable {
                                repeatMask = repeatMask xor (1 shl idx)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Notes
        FocentraTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Notes (optional)",
            singleLine = false
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerRescheduleDialog(
    block: ScheduleBlockEntity,
    fromDateKey: String,
    existingBlocks: List<ScheduleBlockEntity>,
    unavailableWindows: List<TimeWindow>,
    onDismiss: () -> Unit,
    onConfirm: (toDateKey: String, newHour: Int, newMinute: Int, newDurationMin: Int) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val today = remember { PlannerEngine.todayKey() }
    var targetDateKey by remember {
        mutableStateOf(if (fromDateKey < today) today else PlannerEngine.shiftDateKey(fromDateKey, 1))
    }
    var hourText by remember { mutableStateOf(block.startHour.toString()) }
    var minText by remember { mutableStateOf(block.startMinute.toString().padStart(2, '0')) }
    var durationMin by remember { mutableIntStateOf(block.durationMinutes) }

    val targetHour = (hourText.toIntOrNull() ?: block.startHour).coerceIn(0, 23)
    val targetMin = (minText.toIntOrNull() ?: block.startMinute).coerceIn(0, 59)

    val candidate = remember(block, targetDateKey, targetHour, targetMin, durationMin) {
        block.copy(
            id = if (block.repeatRule == "ONCE") block.id else 0L,
            scheduledDateKey = targetDateKey,
            repeatRule = "ONCE",
            startHour = targetHour,
            startMinute = targetMin,
            durationMinutes = durationMin
        )
    }
    val conflicts = remember(existingBlocks, candidate, targetDateKey) {
        PlannerEngine.findConflictsForCandidate(existingBlocks, candidate, targetDateKey, checkDays = 1)
    }
    val alternatives = remember(conflicts, existingBlocks, targetDateKey, durationMin, targetHour, targetMin, unavailableWindows) {
        if (conflicts.isEmpty()) emptyList()
        else PlannerEngine.suggestAlternativeSlots(
            existingBlocks = existingBlocks,
            dateKey = targetDateKey,
            durationMinutes = durationMin,
            preferredStartMinutes = targetHour * 60 + targetMin,
            unavailableWindows = unavailableWindows,
            excludeBlockId = if (block.repeatRule == "ONCE") block.id else 0L
        )
    }

    FocentraDialog(
        title = "Reschedule Session",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onConfirm(targetDateKey, targetHour, targetMin, durationMin) },
                modifier = Modifier.testTag("planner_confirm_reschedule")
            ) {
                Text(if (conflicts.isNotEmpty()) "Move Anyway" else "Move Session")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Text(
            "No worries about missing a slot — move \"${block.title}\" to a time that fits better today or this week.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (block.repeatRule != "ONCE") {
            Text(
                "Only this occurrence (${PlannerEngine.formatDayHeader(fromDateKey)}) will move; your recurring schedule stays untouched.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FocentraChip("Today", targetDateKey == today, { targetDateKey = today })
            FocentraChip("Tomorrow", targetDateKey == PlannerEngine.shiftDateKey(today, 1), { targetDateKey = PlannerEngine.shiftDateKey(today, 1) })
            FocentraChip("+2 days", targetDateKey == PlannerEngine.shiftDateKey(today, 2), { targetDateKey = PlannerEngine.shiftDateKey(today, 2) })
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ext.cardElevated)
                .border(1.dp, ext.cardBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { targetDateKey = PlannerEngine.shiftDateKey(targetDateKey, -1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
            }
            Text(PlannerEngine.formatDayHeader(targetDateKey), style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { targetDateKey = PlannerEngine.shiftDateKey(targetDateKey, 1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocentraTextField(
                value = hourText,
                onValueChange = { hourText = it.filter { c -> c.isDigit() }.take(2) },
                label = "Start Hr (0-23)",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            FocentraTextField(
                value = minText,
                onValueChange = { minText = it.filter { c -> c.isDigit() }.take(2) },
                label = "Min (0-59)",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(25, 30, 45, 60, 90).forEach { preset ->
                FocentraChip(TimeUtils.formatDurationMinutes(preset), durationMin == preset, { durationMin = preset })
            }
        }
        if (conflicts.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.warning.copy(alpha = 0.14f))
                    .border(1.dp, ext.warning.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Overlaps \"${conflicts.first().blockB.title}\" by ${conflicts.first().overlapMinutes}m",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.warning
                )
                if (alternatives.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        alternatives.forEach { slot ->
                            FocentraChip(
                                label = TimeUtils.formatTimeOfDay(slot.startHour, slot.startMinute),
                                selected = false,
                                onClick = {
                                    hourText = slot.startHour.toString()
                                    minText = slot.startMinute.toString().padStart(2, '0')
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SmartTimetableGeneratorDialog(
    prefs: UserPreferences,
    subjects: List<SubjectEntity>,
    chapters: List<ChapterEntity>,
    tasks: List<StudyTaskEntity>,
    exams: List<ExamProfileEntity>,
    onDismiss: () -> Unit,
    onApply: (PlannerGeneratorConfig) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val parsedSchool = remember(prefs.schoolTiming) { PlannerEngine.parseTimeWindow(prefs.schoolTiming) }
    val parsedCoaching = remember(prefs.coachingTiming) { PlannerEngine.parseTimeWindow(prefs.coachingTiming) }
    val parsedWake = remember(prefs.wakeUpTime) { PlannerEngine.parseSingleTimeMinutes(prefs.wakeUpTime) ?: (6 * 60 + 30) }

    var dailyHoursFloat by remember { mutableStateOf((prefs.dailyGoalMinutes.coerceIn(60, 420)) / 60f) }
    var preferredStartHour by remember { mutableIntStateOf(if (parsedSchool != null) (parsedSchool.endMinutes / 60 + 1).coerceIn(6, 20) else 16) }
    var includeSchool by remember { mutableStateOf(parsedSchool != null) }
    var schoolStartHr by remember { mutableStateOf(((parsedSchool?.startMinutes ?: 480) / 60).toString()) }
    var schoolEndHr by remember { mutableStateOf(((parsedSchool?.endMinutes ?: 870) / 60).toString()) }
    var includeCoaching by remember { mutableStateOf(parsedCoaching != null) }
    var coachingStartHr by remember { mutableStateOf(((parsedCoaching?.startMinutes ?: 1020) / 60).toString()) }
    var coachingEndHr by remember { mutableStateOf(((parsedCoaching?.endMinutes ?: 1140) / 60).toString()) }
    var wakeHour by remember { mutableIntStateOf((parsedWake / 60).coerceIn(4, 10)) }
    var sleepHour by remember { mutableIntStateOf(22) }
    var maxContinuousMin by remember { mutableIntStateOf(prefs.preferredSessionMinutes.coerceIn(30, 75)) }
    var breakMin by remember { mutableIntStateOf(prefs.shortBreakMinutes.coerceIn(5, 20)) }
    var flexBufferPct by remember { mutableIntStateOf(15) }
    var includeRevision by remember { mutableStateOf(true) }
    var includePractice by remember { mutableStateOf(true) }
    var spreadWeekly by remember { mutableStateOf(true) }

    val config = remember(
        dailyHoursFloat, preferredStartHour, includeSchool, schoolStartHr, schoolEndHr,
        includeCoaching, coachingStartHr, coachingEndHr, wakeHour, sleepHour,
        maxContinuousMin, breakMin, flexBufferPct, includeRevision, includePractice, spreadWeekly, prefs.restDaysMask
    ) {
        val scStart = (schoolStartHr.toIntOrNull() ?: 8).coerceIn(5, 18) * 60
        val scEnd = (schoolEndHr.toIntOrNull() ?: 14).coerceIn(6, 21) * 60
        val coStart = (coachingStartHr.toIntOrNull() ?: 17).coerceIn(6, 21) * 60
        val coEnd = (coachingEndHr.toIntOrNull() ?: 19).coerceIn(7, 23) * 60
        PlannerGeneratorConfig(
            dailyAvailableMinutes = (dailyHoursFloat * 60f).toInt().coerceIn(60, 480),
            preferredStartHour = preferredStartHour,
            preferredStartMinute = 0,
            schoolWindow = if (includeSchool && scEnd > scStart) TimeWindow(scStart, scEnd) else null,
            coachingWindow = if (includeCoaching && coEnd > coStart) TimeWindow(coStart, coEnd) else null,
            wakeUpHour = wakeHour,
            wakeUpMinute = 0,
            sleepStartHour = sleepHour,
            sleepStartMinute = 30,
            maxContinuousMinutes = maxContinuousMin,
            breakMinutes = breakMin,
            flexBufferPercent = flexBufferPct,
            restDaysMask = prefs.restDaysMask,
            includeRevision = includeRevision,
            includePractice = includePractice,
            spreadAcrossWeek = spreadWeekly
        )
    }

    val preview = remember(config, subjects, chapters, tasks, exams) {
        PlannerEngine.generateWeeklyTimetable(subjects, chapters, tasks, exams, config)
    }

    FocentraDialog(
        title = "Smart Timetable Generator",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onApply(config) },
                enabled = preview.blocks.isNotEmpty(),
                modifier = Modifier.testTag("planner_apply_generated")
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Generate Plan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Text(
            "Builds a balanced timetable around your school, coaching, sleep, and priorities.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Live preview card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "Plan Preview: ${preview.blocks.size} session(s) • ${TimeUtils.formatDurationMinutes(preview.totalWeeklyStudyMinutes)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Breaks: ${TimeUtils.formatDurationMinutes(preview.totalBreakMinutes)} • Buffer: ${preview.flexBufferMinutesPerDay}m/day • ${preview.revisionSessionsCount} rev • ${preview.practiceSessionsCount} practice",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (preview.nearestExamDays != null) {
                Text(
                    "Exam pacing active (${preview.nearestExamDays}d until nearest exam)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.warning
                )
            }
        }

        // Daily available hours slider
        Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Daily available study", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    TimeUtils.formatDurationMinutes((dailyHoursFloat * 60f).toInt()),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = dailyHoursFloat,
                onValueChange = { dailyHoursFloat = it },
                valueRange = 1f..7f,
                steps = 11,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = ext.cardBorder
                )
            )
        }

        // Preferred start hour
        Text("Preferred start hour", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(6, 8, 14, 15, 16, 17, 18, 19).forEach { h ->
                FocentraChip(TimeUtils.formatTimeOfDay(h, 0), preferredStartHour == h, { preferredStartHour = h })
            }
        }

        // School timing toggle & range
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Respect school hours", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = includeSchool,
                onCheckedChange = { includeSchool = it },
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
            )
        }
        if (includeSchool) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocentraTextField(schoolStartHr, { schoolStartHr = it.filter { c -> c.isDigit() }.take(2) }, "School Start (hr)", modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                FocentraTextField(schoolEndHr, { schoolEndHr = it.filter { c -> c.isDigit() }.take(2) }, "School End (hr)", modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        }

        // Coaching timing toggle & range
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Respect coaching hours", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = includeCoaching,
                onCheckedChange = { includeCoaching = it },
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
            )
        }
        if (includeCoaching) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocentraTextField(coachingStartHr, { coachingStartHr = it.filter { c -> c.isDigit() }.take(2) }, "Coach Start (hr)", modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                FocentraTextField(coachingEndHr, { coachingEndHr = it.filter { c -> c.isDigit() }.take(2) }, "Coach End (hr)", modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        }

        // Sleep / Wake preference
        Text("Wake & bedtime guardrails", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(5, 6, 7, 8).forEach { w ->
                FocentraChip("Wake ${w}am", wakeHour == w, { wakeHour = w })
            }
            listOf(21, 22, 23).forEach { s ->
                FocentraChip("Sleep ${s - 12}:30pm", sleepHour == s, { sleepHour = s })
            }
        }

        // Max continuous session & break length
        Text("Max continuous block & break", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(30, 45, 50, 60, 75).forEach { d ->
                FocentraChip("${d}m block", maxContinuousMin == d, { maxContinuousMin = d })
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(5, 10, 15, 20).forEach { b ->
                FocentraChip("${b}m break", breakMin == b, { breakMin = b })
            }
            listOf(10, 15, 20, 25).forEach { f ->
                FocentraChip("${f}% buffer", flexBufferPct == f, { flexBufferPct = f })
            }
        }

        // Rule toggles
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Include revision & active recall", style = MaterialTheme.typography.bodySmall)
            Switch(checked = includeRevision, onCheckedChange = { includeRevision = it }, colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary))
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Include practice-question blocks", style = MaterialTheme.typography.bodySmall)
            Switch(checked = includePractice, onCheckedChange = { includePractice = it }, colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary))
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Spread workload across the week", style = MaterialTheme.typography.bodySmall)
            Switch(checked = spreadWeekly, onCheckedChange = { spreadWeekly = it }, colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary))
        }
    }
}
