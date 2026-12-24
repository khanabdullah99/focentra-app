package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.TimeUtils
import com.example.ui.FocentraViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraProgressCard
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraTextField
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.GoalProgressRing
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamPrepScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler { onBack() }
    val exams by vm.examProfiles.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val chapters by vm.chapters.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var editingExam by remember { mutableStateOf<com.example.data.local.ExamProfileEntity?>(null) }
    var selectedExamId by remember { mutableStateOf<Long?>(null) }
    var quickTaskStage by remember { mutableStateOf<com.example.domain.ExamPrepStage?>(null) }
    val ext = FocentraThemeTokens.colors

    val snapshot = remember(exams, subjects, chapters, tasks, selectedExamId) {
        com.example.domain.ExamPrepEngine.computeExamPrepSnapshot(
            exams = exams,
            subjects = subjects,
            chapters = chapters,
            tasks = tasks,
            selectedExamId = selectedExamId
        )
    }
    val subjectNamesById = remember(subjects) { subjects.associate { it.id to it.name } }

    if (showAdd || editingExam != null) {
        ExamEditorDialog(
            existing = editingExam,
            availableSubjects = subjects,
            onDismiss = {
                showAdd = false
                editingExam = null
            },
            onSave = { name, board, dateMillis, targetHours, subjectsCsv, revTarget, pracTarget, notes ->
                val current = editingExam
                if (current == null) {
                    vm.addExam(
                        name = name,
                        board = board,
                        dateMillis = dateMillis,
                        targetHours = targetHours,
                        subjectsCsv = subjectsCsv,
                        revisionTargetCount = revTarget,
                        practiceTargetCount = pracTarget,
                        notes = notes
                    )
                } else {
                    vm.updateExam(
                        current.copy(
                            name = name,
                            boardOrType = board,
                            examDateMillis = dateMillis,
                            targetHoursTotal = targetHours,
                            subjectsCsv = subjectsCsv,
                            revisionTargetCount = revTarget,
                            practiceTargetCount = pracTarget,
                            notes = notes
                        )
                    )
                }
                showAdd = false
                editingExam = null
            }
        )
    }

    quickTaskStage?.let { stage ->
        QuickExamTaskDialog(
            stage = stage,
            subjects = subjects,
            onDismiss = { quickTaskStage = null },
            onAdd = { title, sub, mins, priority ->
                vm.addTask(
                    title = title,
                    subjectName = sub?.name ?: "General",
                    subjectId = sub?.id,
                    description = "Exam prep — ${stage.label}",
                    estMinutes = mins,
                    priority = priority,
                    category = stage.categoryCode
                )
                quickTaskStage = null
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.navigationBarsPadding()
            ) { Icon(Icons.Default.Add, contentDescription = "Add exam") }
        }
    ) { pad ->
        FocentraBackdrop {
            Box(
                modifier = Modifier.fillMaxSize().padding(pad).navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    FocentraTopBar("Exam Preparation", "Countdowns & syllabus", onBack = onBack)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            val selectedName = exams.firstOrNull { it.id == selectedExamId }?.name
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                FocentraCard(
                                    elevated = true,
                                    highlightedBorder = snapshot.syllabusProgress >= 1f
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (selectedName != null) "Syllabus • $selectedName" else "Syllabus Mastery",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        snapshot.nextExamDaysLeft?.let {
                                            StatusPill(text = "${it}d left", color = ext.warning)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${snapshot.avgCompletionPercent}%",
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = MonoFontFamily,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${snapshot.masteredChapters}/${snapshot.totalChapters} mastered",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    com.example.ui.components.FocentraProgressBar(progress = snapshot.syllabusProgress)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Revision",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "${snapshot.revisedOrAboveChapters}/${snapshot.totalChapters} ch • ${(snapshot.revisionProgress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = MonoFontFamily,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = ext.info
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    com.example.ui.components.FocentraProgressBar(
                                        progress = snapshot.revisionProgress,
                                        height = 6.dp,
                                        accentColor = ext.info
                                    )
                                }
                                FocentraSecondaryButton(
                                    text = "Update Subjects & Chapters",
                                    onClick = { onNavigate(FocentraRoutes.SUBJECTS) }
                                )
                            }
                        }

                        if (snapshot.examSummaries.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.CalendarToday,
                                    title = "No exams yet",
                                    description = "Add your upcoming exams, dates, and target subjects.",
                                    ctaText = "Add Exam",
                                    onCta = { showAdd = true }
                                )
                            }
                        } else {
                            if (selectedExamId != null) {
                                item {
                                    TextButton(onClick = { selectedExamId = null }) {
                                        Text("Focused exam • View all")
                                    }
                                }
                            }
                            items(snapshot.examSummaries, key = { it.exam.id }) { summary ->
                                ExamCountdownCard(
                                    summary = summary,
                                    isSelected = selectedExamId == summary.exam.id,
                                    onSelect = {
                                        selectedExamId = if (selectedExamId == summary.exam.id) null else summary.exam.id
                                    },
                                    onEdit = { editingExam = summary.exam },
                                    onDelete = {
                                        if (selectedExamId == summary.exam.id) selectedExamId = null
                                        vm.deleteExam(summary.exam)
                                    }
                                )
                            }
                        }

                        item {
                            PrepStagesCard(
                                stages = snapshot.stageProgress,
                                onQuickAddTask = { quickTaskStage = it }
                            )
                        }

                        item {
                            PendingChaptersCard(
                                pendingChapters = snapshot.pendingChapters,
                                subjectNamesById = subjectNamesById,
                                onOpenSubjects = { onNavigate(FocentraRoutes.SUBJECTS) }
                            )
                        }

                        item {
                            UpcomingPrepTasksCard(
                                tasks = snapshot.upcomingPrepTasks,
                                onToggleDone = { task ->
                                    val next = if (task.status == "COMPLETED") "NOT_STARTED" else "COMPLETED"
                                    vm.updateTaskStatus(task, next)
                                },
                                onOpenTasks = { onNavigate(FocentraRoutes.SUBJECTS) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyGoalsScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val chapters by vm.chapters.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val ext = FocentraThemeTokens.colors

    val snapshot = remember(chapters, sessions, prefs) {
        com.example.domain.StudyProgressCalculator.computeGoalsSnapshot(
            chapters = chapters,
            sessions = sessions,
            prefs = prefs
        )
    }
    val subjectProgressList = remember(subjects, chapters, tasks, sessions) {
        subjects.map { sub ->
            sub to com.example.domain.StudyProgressCalculator.computeSubjectProgress(sub, chapters, tasks, sessions)
        }
    }

    var dailyGoal by remember(prefs.dailyGoalMinutes) { mutableIntStateOf(prefs.dailyGoalMinutes) }
    var weeklyGoal by remember(prefs.weeklyGoalMinutes) { mutableIntStateOf(prefs.weeklyGoalMinutes) }
    var monthlyGoal by remember(prefs.monthlyGoalMinutes) { mutableIntStateOf(prefs.monthlyGoalMinutes) }

    FocentraBackdrop {
        Box(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                FocentraTopBar("Study Goals", "Goals & targets", onBack = onBack)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Hero Daily Goal Ring
                    item {
                        FocentraCard(elevated = true, highlightedBorder = snapshot.dailyProgress >= 1f, contentPadding = PaddingValues(22.dp)) {
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                GoalProgressRing(
                                    progress = snapshot.dailyProgress,
                                    centerTitle = TimeUtils.formatDurationMinutes(snapshot.dailyMinutesDone),
                                    centerSubtitle = "of ${TimeUtils.formatDurationMinutes(snapshot.dailyTargetMinutes)} today (${(snapshot.dailyProgress * 100).toInt()}%)",
                                    size = 204.dp,
                                    strokeWidth = 20.dp
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusPill(
                                        text = "${snapshot.todayCompletedSessions}/${snapshot.dailySessionGoal} sessions today",
                                        color = if (snapshot.sessionGoalProgress >= 1f) MaterialTheme.colorScheme.primary else ext.info
                                    )
                                    StatusPill(
                                        text = "${snapshot.chaptersCompletedThisWeek}/${snapshot.weeklyChapterGoal} ch/wk",
                                        color = if (snapshot.chapterGoalProgress >= 1f) MaterialTheme.colorScheme.primary else ext.highlight
                                    )
                                }
                            }
                        }
                    }

                    // Time Targets (Daily, Weekly, Monthly)
                    item {
                        FocentraCard(elevated = true) {
                            Text("Time Goals", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(12.dp))

                            // Daily
                            GoalSliderRow(
                                label = "Daily Goal",
                                valueText = "${TimeUtils.formatDurationMinutes(snapshot.dailyMinutesDone)} / ${TimeUtils.formatDurationMinutes(dailyGoal)}",
                                progress = (snapshot.dailyMinutesDone.toFloat() / dailyGoal.coerceAtLeast(1)).coerceIn(0f, 1f),
                                sliderValue = dailyGoal.toFloat(),
                                valueRange = 30f..600f,
                                onValueChange = { dailyGoal = ((it / 15f).toInt() * 15).coerceIn(30, 600) },
                                onFinished = { vm.updatePreferences { it.copy(dailyGoalMinutes = dailyGoal) } }
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            // Weekly
                            GoalSliderRow(
                                label = "Weekly Goal",
                                valueText = "${TimeUtils.formatDurationMinutes(snapshot.weeklyMinutesDone)} / ${TimeUtils.formatDurationMinutes(weeklyGoal)}",
                                progress = (snapshot.weeklyMinutesDone.toFloat() / weeklyGoal.coerceAtLeast(1)).coerceIn(0f, 1f),
                                sliderValue = weeklyGoal.toFloat(),
                                valueRange = 180f..4200f,
                                onValueChange = { weeklyGoal = ((it / 60f).toInt() * 60).coerceIn(180, 4200) },
                                onFinished = { vm.updatePreferences { it.copy(weeklyGoalMinutes = weeklyGoal) } }
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            // Monthly
                            GoalSliderRow(
                                label = "Monthly Goal",
                                valueText = "${TimeUtils.formatDurationMinutes(snapshot.monthlyMinutesDone)} / ${TimeUtils.formatDurationMinutes(monthlyGoal)}",
                                progress = (snapshot.monthlyMinutesDone.toFloat() / monthlyGoal.coerceAtLeast(1)).coerceIn(0f, 1f),
                                sliderValue = monthlyGoal.toFloat(),
                                valueRange = 600f..15000f,
                                onValueChange = { monthlyGoal = ((it / 300f).toInt() * 300).coerceIn(600, 15000) },
                                onFinished = { vm.updatePreferences { it.copy(monthlyGoalMinutes = monthlyGoal) } }
                            )
                        }
                    }

                    // Study Session Goal & Chapter Completion Goal
                    item {
                        FocentraCard(elevated = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Daily Focus Sessions", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                Text(
                                    "${snapshot.todayCompletedSessions} / ${prefs.dailySessionGoal}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            com.example.ui.components.FocentraProgressBar(progress = snapshot.sessionGoalProgress, height = 7.dp)
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(2, 3, 4, 5, 6, 8, 10).forEach { target ->
                                    FocentraChip(
                                        label = "$target",
                                        selected = prefs.dailySessionGoal == target,
                                        onClick = { vm.updatePreferences { it.copy(dailySessionGoal = target) } }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Weekly Chapter Goal", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                Text(
                                    "${snapshot.chaptersCompletedThisWeek} / ${prefs.weeklyChapterGoal}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                                    color = ext.highlight
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            com.example.ui.components.FocentraProgressBar(
                                progress = snapshot.chapterGoalProgress,
                                height = 7.dp,
                                accentColor = ext.highlight
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 2, 3, 5, 7, 10).forEach { target ->
                                    FocentraChip(
                                        label = "$target ch",
                                        selected = prefs.weeklyChapterGoal == target,
                                        onClick = { vm.updatePreferences { it.copy(weeklyChapterGoal = target) } }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "${snapshot.totalMasteredChapters}/${snapshot.totalChapters} mastered",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Subject-wise Weekly Goals
                    if (subjectProgressList.isNotEmpty()) {
                        item {
                            Text(
                                "Subject-Wise Weekly Goals",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(subjectProgressList, key = { it.first.id }) { (sub, sum) ->
                            val accent = Color(sub.colorHex)
                            FocentraCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    com.example.ui.components.SubjectIconBadge(
                                        iconKey = sub.iconKey,
                                        color = accent,
                                        size = 38.dp,
                                        iconSize = 19.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            sub.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${TimeUtils.formatDurationMinutes(sum.weeklyStudySeconds / 60)} / ${sub.targetHoursPerWeek}h • ${sum.completedChapters}/${sum.totalChapters} ch",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            if (sub.targetHoursPerWeek > 1) {
                                                vm.updateSubject(sub.copy(targetHoursPerWeek = sub.targetHoursPerWeek - 1))
                                            }
                                        }
                                    ) { Text("−", style = MaterialTheme.typography.titleMedium) }
                                    Text(
                                        "${sub.targetHoursPerWeek}h",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                        color = accent
                                    )
                                    TextButton(
                                        onClick = {
                                            if (sub.targetHoursPerWeek < 60) {
                                                vm.updateSubject(sub.copy(targetHoursPerWeek = sub.targetHoursPerWeek + 1))
                                            }
                                        }
                                    ) { Text("+", style = MaterialTheme.typography.titleMedium) }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                com.example.ui.components.FocentraProgressBar(
                                    progress = sum.weeklyGoalProgress,
                                    height = 6.dp,
                                    accentColor = accent
                                )
                            }
                        }
                    }

                    // Planned Rest Days
                    item {
                        FocentraCard {
                            Text("Planned Rest Days", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Streaks stay safe on rest days.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                dayNames.forEachIndexed { idx, name ->
                                    val isRest = ((prefs.restDaysMask shr idx) and 1) == 1
                                    FocentraChip(
                                        label = name,
                                        selected = isRest,
                                        showCheck = true,
                                        onClick = {
                                            val toggled = prefs.restDaysMask xor (1 shl idx)
                                            vm.updatePreferences { it.copy(restDaysMask = toggled) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalSliderRow(
    label: String,
    valueText: String,
    progress: Float,
    sliderValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onFinished: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(
                valueText,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        com.example.ui.components.FocentraProgressBar(progress = progress, height = 6.dp)
        Slider(
            value = sliderValue.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = ext.ringTrack
            )
        )
    }
}
