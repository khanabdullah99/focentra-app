package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ChapterEntity
import com.example.data.local.SubjectEntity
import com.example.domain.StudyProgressCalculator
import com.example.domain.SubjectProgressSummary
import com.example.domain.TimeUtils
import com.example.ui.FocentraViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectIconBadge
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectsScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val chapters by vm.chapters.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val ext = FocentraThemeTokens.colors

    var filterMode by remember { mutableStateOf("ALL") } // ALL, HIGH, BEHIND
    var showCreateSubject by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var deletingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var addChapterSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var editingChapterPair by remember { mutableStateOf<Pair<SubjectEntity, ChapterEntity>?>(null) }
    var addTaskSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    val expandedState = remember { mutableStateMapOf<Long, Boolean>() }

    val summaries = remember(subjects, chapters, tasks, sessions) {
        subjects.map { sub ->
            sub to StudyProgressCalculator.computeSubjectProgress(sub, chapters, tasks, sessions)
        }
    }
    val filteredSummaries = remember(summaries, filterMode) {
        when (filterMode) {
            "HIGH" -> summaries.filter { it.first.priority == 3 }
            "BEHIND" -> summaries.filter { it.second.weeklyGoalPercent < 100 || it.second.remainingChapters > 0 }
            else -> summaries
        }
    }

    val totalCompletedChapters = remember(summaries) { summaries.sumOf { it.second.completedChapters } }
    val totalChapters = remember(summaries) { summaries.sumOf { it.second.totalChapters } }
    val totalRemainingChapters = (totalChapters - totalCompletedChapters).coerceAtLeast(0)
    val totalStudyMinutes = remember(summaries) { summaries.sumOf { it.second.totalStudySecondsAllTime } / 60 }
    val totalPendingTasks = remember(summaries) { summaries.sumOf { it.second.pendingTasksCount } }

    if (showCreateSubject) {
        SubjectFormDialog(
            defaultColorIndex = subjects.size,
            onDismiss = { showCreateSubject = false },
            onSave = { name, colorHex, targetHours, priority, iconKey ->
                vm.addSubject(name, colorHex, targetHours, priority, iconKey)
                showCreateSubject = false
            }
        )
    }

    editingSubject?.let { sub ->
        SubjectFormDialog(
            initial = sub,
            onDismiss = { editingSubject = null },
            onSave = { name, colorHex, targetHours, priority, iconKey ->
                vm.updateSubject(
                    sub.copy(
                        name = name,
                        colorHex = colorHex,
                        targetHoursPerWeek = targetHours,
                        priority = priority,
                        iconKey = iconKey
                    )
                )
                editingSubject = null
            }
        )
    }

    deletingSubject?.let { sub ->
        val chCount = chapters.count { it.subjectId == sub.id }
        FocentraDialog(
            title = "Delete ${sub.name}?",
            onDismiss = { deletingSubject = null },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = MaterialTheme.colorScheme.onError),
                    onClick = {
                        vm.deleteSubject(sub)
                        deletingSubject = null
                    }
                ) { Text("Delete Subject") }
            },
            dismissButton = { TextButton(onClick = { deletingSubject = null }) { Text("Cancel") } }
        ) {
            Text(
                if (chCount > 0) {
                    "This removes $chCount chapter(s) under ${sub.name}. Your past focus session history stays preserved, and linked tasks will be unlinked."
                } else {
                    "Your past focus session history stays preserved, and linked tasks will be unlinked."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    addChapterSubject?.let { sub ->
        ChapterFormDialog(
            subjectName = sub.name,
            onDismiss = { addChapterSubject = null },
            onSave = { name, priority, difficulty, _, completionPct, estMins, _, notes ->
                vm.addChapter(
                    subjectId = sub.id,
                    name = name,
                    difficulty = difficulty,
                    estMinutes = estMins,
                    priority = priority,
                    completionPercent = completionPct,
                    notes = notes
                )
                expandedState[sub.id] = true
                addChapterSubject = null
            }
        )
    }

    editingChapterPair?.let { (sub, ch) ->
        ChapterFormDialog(
            subjectName = sub.name,
            initial = ch,
            onDismiss = { editingChapterPair = null },
            onSave = { name, priority, difficulty, status, completionPct, estMins, actualMins, notes ->
                vm.updateChapter(
                    ch.copy(
                        name = name,
                        priority = priority,
                        difficulty = difficulty,
                        status = status,
                        completionPercent = completionPct,
                        estimatedMinutes = estMins,
                        actualMinutes = actualMins,
                        notes = notes
                    )
                )
                editingChapterPair = null
            }
        )
    }

    addTaskSubject?.let { sub ->
        TaskFormDialog(
            subjects = subjects,
            chapters = chapters,
            preselectedSubject = sub,
            onDismiss = { addTaskSubject = null },
            onSave = { title, desc, subId, subName, chId, priority, category, estMins, deadlineMillis, _ ->
                vm.addTask(
                    title = title,
                    subjectName = subName,
                    subjectId = subId,
                    description = desc,
                    estMinutes = estMins,
                    priority = priority,
                    category = category,
                    chapterId = chId,
                    deadlineMillis = deadlineMillis
                )
                addTaskSubject = null
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSubject = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("subjects_add_fab")
            ) { Icon(Icons.Default.Add, contentDescription = "Add subject") }
        }
    ) { pad ->
        FocentraBackdrop {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    FocentraTopBar(
                        title = "Subjects",
                        subtitle = "${subjects.size} subjects • $totalCompletedChapters/$totalChapters done",
                        onBack = onBack
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (subjects.isNotEmpty()) {
                            // Summary KPI Dashboard Card
                            item {
                                FocentraCard(elevated = true, highlightedBorder = true) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        SubjectOverviewMetric(
                                            label = "Chapters Done",
                                            value = "$totalCompletedChapters/$totalChapters",
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        SubjectOverviewMetric(
                                            label = "Remaining",
                                            value = "$totalRemainingChapters",
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.weight(1f)
                                        )
                                        SubjectOverviewMetric(
                                            label = "Study Time",
                                            value = TimeUtils.formatDurationMinutes(totalStudyMinutes),
                                            color = ext.highlight,
                                            modifier = Modifier.weight(1f)
                                        )
                                        SubjectOverviewMetric(
                                            label = "Pending",
                                            value = "$totalPendingTasks",
                                            color = if (totalPendingTasks > 0) ext.warning else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (totalChapters > 0) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        FocentraProgressBar(
                                            progress = totalCompletedChapters.toFloat() / totalChapters.coerceAtLeast(1),
                                            height = 8.dp
                                        )
                                    }
                                }
                            }

                            item {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FocentraChip("All (${summaries.size})", filterMode == "ALL", { filterMode = "ALL" }, showCheck = true)
                                    FocentraChip("High Priority", filterMode == "HIGH", { filterMode = "HIGH" }, showCheck = true)
                                    FocentraChip("Needs Progress", filterMode == "BEHIND", { filterMode = "BEHIND" }, showCheck = true)
                                }
                            }
                        }

                        if (filteredSummaries.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Book,
                                    title = if (subjects.isEmpty()) "No subjects yet" else "No matches",
                                    description = if (subjects.isEmpty()) {
                                        "Add subjects to track chapters and tasks."
                                    } else {
                                        "Switch the filter to see all subjects."
                                    },
                                    ctaText = if (subjects.isEmpty()) "Add Subject" else "Show All",
                                    onCta = {
                                        if (subjects.isEmpty()) showCreateSubject = true else filterMode = "ALL"
                                    }
                                )
                            }
                        }

                        items(filteredSummaries, key = { it.first.id }) { (sub, summary) ->
                            val subChapters = chapters.filter { it.subjectId == sub.id }
                            val isExpanded = expandedState[sub.id] ?: (subChapters.isNotEmpty() && subjects.size <= 3)
                            SubjectDashboardCard(
                                subject = sub,
                                summary = summary,
                                chapters = subChapters,
                                expanded = isExpanded,
                                onToggleExpand = { expandedState[sub.id] = !isExpanded },
                                onEditSubject = { editingSubject = sub },
                                onDeleteSubject = { deletingSubject = sub },
                                onAddChapter = { addChapterSubject = sub },
                                onAddTask = { addTaskSubject = sub },
                                onCycleChapter = { vm.cycleChapterStatus(it) },
                                onEditChapter = { editingChapterPair = sub to it },
                                onDeleteChapter = { vm.deleteChapter(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectOverviewMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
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
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectDashboardCard(
    subject: SubjectEntity,
    summary: SubjectProgressSummary,
    chapters: List<ChapterEntity>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onEditSubject: () -> Unit,
    onDeleteSubject: () -> Unit,
    onAddChapter: () -> Unit,
    onAddTask: () -> Unit,
    onCycleChapter: (ChapterEntity) -> Unit,
    onEditChapter: (ChapterEntity) -> Unit,
    onDeleteChapter: (ChapterEntity) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val accent = Color(subject.colorHex)
    val priorityLabel = when (subject.priority) {
        3 -> "High"
        1 -> "Low"
        else -> "Medium"
    }

    FocentraCard(elevated = true, highlightedBorder = summary.weeklyGoalPercent >= 100) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExpand() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubjectIconBadge(iconKey = subject.iconKey, color = accent, size = 46.dp, iconSize = 23.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subject.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = priorityLabel,
                        color = when (subject.priority) {
                            3 -> ext.danger
                            1 -> ext.info
                            else -> ext.warning
                        }
                    )
                    Text(
                        text = "${subject.targetHoursPerWeek}h/wk goal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onEditSubject) {
                Icon(Icons.Default.Edit, contentDescription = "Edit ${subject.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onDeleteSubject) {
                Icon(Icons.Default.Delete, contentDescription = "Delete ${subject.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Weekly goal bar + percentage
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Weekly Goal • ${TimeUtils.formatDurationMinutes(summary.weeklyStudySeconds / 60)} / ${subject.targetHoursPerWeek}h",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${summary.weeklyGoalPercent}%",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                color = accent
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        FocentraProgressBar(progress = summary.weeklyGoalProgress, height = 7.dp, accentColor = accent)

        Spacer(modifier = Modifier.height(12.dp))

        // Compact DB-backed subject stats row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ext.bgTop)
                .border(1.dp, ext.cardBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MiniStat("Done", "${summary.completedChapters}/${summary.totalChapters}", accent)
            MiniStat("Left", "${summary.remainingChapters}", MaterialTheme.colorScheme.onBackground)
            MiniStat("All-time", TimeUtils.formatDurationMinutes(summary.totalStudySecondsAllTime / 60), ext.highlight)
            MiniStat(
                "Tasks",
                "${summary.pendingTasksCount} open",
                if (summary.overdueTasksCount > 0) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick action bar (zero extra navigation needed)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onAddChapter) {
                    Text("+ Chapter", color = accent, style = MaterialTheme.typography.labelLarge)
                }
                TextButton(onClick = onAddTask) {
                    Text("+ Task", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
            TextButton(onClick = onToggleExpand) {
                Text(
                    if (chapters.isEmpty()) "Chapters (0)" else if (expanded) "Hide (${chapters.size})" else "Show (${chapters.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(visible = expanded && chapters.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = ext.divider)
                Spacer(modifier = Modifier.height(2.dp))
                chapters.forEach { ch ->
                    val isDone = StudyProgressCalculator.isChapterCompleted(ch)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.bgTop)
                            .border(1.dp, if (isDone) accent.copy(alpha = 0.35f) else ext.cardBorder, RoundedCornerShape(12.dp))
                            .clickable { onEditChapter(ch) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isDone) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Mastered",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = ch.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${ch.completionPercent}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                                color = accent
                            )
                            IconButton(onClick = { onDeleteChapter(ch) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete ${ch.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        FocentraProgressBar(progress = ch.completionPercent / 100f, height = 5.dp, accentColor = accent)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FocentraChip(
                                label = ch.status.lowercase().replace('_', ' '),
                                selected = isDone,
                                onClick = { onCycleChapter(ch) },
                                showCheck = true
                            )
                            StatusPill(
                                text = when (ch.priority) { 3 -> "High"; 1 -> "Low"; else -> "Med" },
                                color = when (ch.priority) { 3 -> ext.danger; 1 -> ext.info; else -> ext.warning }
                            )
                            StatusPill(
                                text = "${ch.actualMinutes}/${ch.estimatedMinutes}m",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (ch.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.NoteAlt, contentDescription = null, tint = ext.textMuted, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = ch.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = color,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
