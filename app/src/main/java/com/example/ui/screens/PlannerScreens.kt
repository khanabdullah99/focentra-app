package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.domain.PlannerEngine
import com.example.domain.StudyProgressCalculator
import com.example.domain.TimeUtils
import com.example.domain.TimeWindow
import com.example.ui.FocentraViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraSegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
    vm: FocentraViewModel,
    onNavigate: (String) -> Unit
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val schedule by vm.scheduleBlocks.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val chapters by vm.chapters.collectAsStateWithLifecycle()
    val exams by vm.examProfiles.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val ext = FocentraThemeTokens.colors

    val todayKey = remember { PlannerEngine.todayKey() }
    var tab by remember { mutableIntStateOf(0) } // 0 = Timetable, 1 = Tasks
    var calendarMode by remember { mutableIntStateOf(0) } // 0 = Day, 1 = Week, 2 = Month, 3 = Upcoming
    var selectedDateKey by remember { mutableStateOf(todayKey) }

    var showAddTask by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudyTaskEntity?>(null) }
    var reschedulingTask by remember { mutableStateOf<StudyTaskEntity?>(null) }

    var showAddBlock by remember { mutableStateOf(false) }
    var editingBlock by remember { mutableStateOf<ScheduleBlockEntity?>(null) }
    var reschedulingPair by remember { mutableStateOf<Pair<ScheduleBlockEntity, String>?>(null) }
    var showGenerator by remember { mutableStateOf(false) }

    // Unavailable windows from profile preferences for smart conflict alternative slot suggestions
    val unavailableWindows = remember(prefs.schoolTiming, prefs.coachingTiming, prefs.wakeUpTime) {
        buildList {
            PlannerEngine.parseTimeWindow(prefs.schoolTiming)?.let { add(it) }
            PlannerEngine.parseTimeWindow(prefs.coachingTiming)?.let { add(it) }
            val wakeMin = PlannerEngine.parseSingleTimeMinutes(prefs.wakeUpTime) ?: (6 * 60 + 30)
            add(TimeWindow(0, wakeMin))
            add(TimeWindow(23 * 60, 24 * 60))
        }
    }

    // Calendar derived datasets
    val weekKeys = remember(selectedDateKey) { PlannerEngine.weekDateKeys(selectedDateKey) }
    val selectedDayOccurrences = remember(schedule, selectedDateKey) {
        PlannerEngine.occurrencesForDate(schedule, selectedDateKey)
    }
    val selectedDayConflicts = remember(schedule, selectedDateKey) {
        PlannerEngine.findConflictsOnDate(schedule, selectedDateKey)
    }
    val weekConflictCount = remember(schedule, selectedDateKey) {
        PlannerEngine.countConflictsInWeek(schedule, selectedDateKey)
    }
    val monthDays = remember(selectedDateKey, schedule, prefs.restDaysMask) {
        PlannerEngine.monthCalendarDays(selectedDateKey, schedule, prefs.restDaysMask)
    }
    val upcomingList = remember(schedule) {
        PlannerEngine.upcomingOccurrences(schedule, daysAhead = 14)
    }
    val missedQueue = remember(schedule) {
        PlannerEngine.missedRecoveryQueue(schedule, lookbackDays = 7)
    }

    // Task search & multi-facet filter state (preserved intact)
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var priorityFilter by remember { mutableStateOf("ALL") }
    var subjectIdFilter by remember { mutableStateOf<Long?>(null) }

    val filteredTasks = remember(tasks, searchQuery, statusFilter, subjectIdFilter, priorityFilter) {
        StudyProgressCalculator.filterAndSortTasks(
            tasks = tasks,
            query = searchQuery,
            statusFilter = statusFilter,
            subjectIdFilter = subjectIdFilter,
            priorityFilter = priorityFilter
        )
    }

    val pendingCount = remember(tasks) { tasks.count { !StudyProgressCalculator.isTaskCompleted(it) } }
    val completedCount = remember(tasks) { tasks.count { StudyProgressCalculator.isTaskCompleted(it) } }
    val overdueCount = remember(tasks) { tasks.count { StudyProgressCalculator.isTaskOverdue(it, System.currentTimeMillis()) } }

    // --- Dialogs ---

    if (showAddTask) {
        TaskFormDialog(
            subjects = subjects,
            chapters = chapters,
            onDismiss = { showAddTask = false },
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
                showAddTask = false
            }
        )
    }

    editingTask?.let { task ->
        TaskFormDialog(
            subjects = subjects,
            chapters = chapters,
            initial = task,
            onDismiss = { editingTask = null },
            onSave = { title, desc, subId, subName, chId, priority, category, estMins, deadlineMillis, status ->
                vm.updateTask(
                    task.copy(
                        title = title,
                        description = desc,
                        subjectId = subId,
                        subjectName = subName,
                        chapterId = chId,
                        priority = priority,
                        category = category,
                        estimatedMinutes = estMins,
                        deadlineMillis = deadlineMillis,
                        status = status
                    )
                )
                editingTask = null
            }
        )
    }

    reschedulingTask?.let { task ->
        TaskRescheduleDialog(
            task = task,
            onDismiss = { reschedulingTask = null },
            onSelectDeadline = { newDeadline ->
                vm.rescheduleTask(task, newDeadline)
                reschedulingTask = null
            }
        )
    }

    if (showAddBlock) {
        PlannerSessionFormDialog(
            initial = null,
            defaultDateKey = selectedDateKey,
            subjects = subjects,
            chapters = chapters,
            tasks = tasks,
            existingBlocks = schedule,
            unavailableWindows = unavailableWindows,
            onDismiss = { showAddBlock = false },
            onSave = { newBlock ->
                vm.saveScheduleBlock(newBlock)
                if (newBlock.scheduledDateKey.isNotBlank()) {
                    selectedDateKey = newBlock.scheduledDateKey
                }
                showAddBlock = false
            }
        )
    }

    editingBlock?.let { block ->
        PlannerSessionFormDialog(
            initial = block,
            defaultDateKey = selectedDateKey,
            subjects = subjects,
            chapters = chapters,
            tasks = tasks,
            existingBlocks = schedule,
            unavailableWindows = unavailableWindows,
            onDismiss = { editingBlock = null },
            onSave = { updated ->
                vm.saveScheduleBlock(updated)
                editingBlock = null
            }
        )
    }

    reschedulingPair?.let { (block, fromDateKey) ->
        PlannerRescheduleDialog(
            block = block,
            fromDateKey = fromDateKey,
            existingBlocks = schedule,
            unavailableWindows = unavailableWindows,
            onDismiss = { reschedulingPair = null },
            onConfirm = { toDateKey, newHour, newMin, newDur ->
                vm.rescheduleScheduleOccurrence(block, fromDateKey, toDateKey, newHour, newMin, newDur)
                selectedDateKey = toDateKey
                reschedulingPair = null
            }
        )
    }

    if (showGenerator) {
        SmartTimetableGeneratorDialog(
            prefs = prefs,
            subjects = subjects,
            chapters = chapters,
            tasks = tasks,
            exams = exams,
            onDismiss = { showGenerator = false },
            onApply = { config ->
                vm.generateAdvancedTimetable(config)
                showGenerator = false
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (tab == 0) showAddBlock = true else showAddTask = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                modifier = Modifier.testTag("planner_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (tab == 0) "Schedule study session" else "Add study task")
            }
        }
    ) { pad ->
        FocentraBackdrop {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().padding(pad),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SmartPlan", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                            Text("Timetable & tasks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        FocentraSecondaryButton(
                            text = "Subjects",
                            icon = Icons.Default.Book,
                            onClick = { onNavigate(FocentraRoutes.SUBJECTS) },
                            modifier = Modifier.width(126.dp)
                        )
                    }

                    FocentraSegmentedTabs(
                        tabs = listOf(
                            "Timetable (${schedule.size})",
                            "Tasks ($pendingCount)"
                        ),
                        selectedIndex = tab,
                        onSelect = { tab = it }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (tab == 0) {
                            // Top Smart Generator trigger
                            item {
                                FocentraSecondaryButton(
                                    text = "Auto-Generate Plan",
                                    icon = Icons.Default.AutoFixHigh,
                                    tint = MaterialTheme.colorScheme.primary,
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                                    onClick = { showGenerator = true },
                                    testTag = "smart_generate_button"
                                )
                            }

                            // Calendar Mode Selector: Day / Week / Month / Upcoming
                            item {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        0 to "Daily",
                                        1 to "Weekly",
                                        2 to "Monthly",
                                        3 to if (missedQueue.isNotEmpty()) "Upcoming (${missedQueue.size} missed)" else "Upcoming"
                                    ).forEach { (idx, label) ->
                                        FocentraChip(
                                            label = label,
                                            selected = calendarMode == idx,
                                            onClick = { calendarMode = idx },
                                            showCheck = true
                                        )
                                    }
                                }
                            }

                            // Missed Session Recovery Banner (supportive, non-judgmental)
                            if (missedQueue.isNotEmpty() && calendarMode != 3) {
                                item {
                                    MissedRecoveryBanner(
                                        missedCount = missedQueue.size,
                                        onReviewMissed = { calendarMode = 3 }
                                    )
                                }
                            }

                            // Conflict warning banner
                            val activeConflicts = if (calendarMode == 0) selectedDayConflicts.size else weekConflictCount
                            if (activeConflicts > 0 && calendarMode != 3) {
                                item {
                                    FocentraInfoCard(
                                        title = "Schedule Overlap",
                                        body = if (calendarMode == 0) {
                                            "$activeConflicts overlapping ${if (activeConflicts == 1) "slot" else "slots"} today."
                                        } else {
                                            "$activeConflicts overlapping ${if (activeConflicts == 1) "slot" else "slots"} this week."
                                        },
                                        icon = Icons.Default.Warning,
                                        accentColor = ext.warning
                                    )
                                }
                            }

                            when (calendarMode) {
                                0 -> {
                                    // --- DAILY VIEW ---
                                    item {
                                        PlannerDateNavigatorBar(
                                            label = PlannerEngine.formatDayHeader(selectedDateKey),
                                            isTodayHighlighted = selectedDateKey == todayKey,
                                            onPrev = { selectedDateKey = PlannerEngine.shiftDateKey(selectedDateKey, -1) },
                                            onNext = { selectedDateKey = PlannerEngine.shiftDateKey(selectedDateKey, 1) },
                                            onJumpToday = { selectedDateKey = todayKey }
                                        )
                                    }
                                    item {
                                        DaySummaryStrip(occurrences = selectedDayOccurrences)
                                    }
                                    if (selectedDayOccurrences.isEmpty()) {
                                        item {
                                            val isRest = PlannerEngine.isRestDay(selectedDateKey, prefs.restDaysMask)
                                            EmptyStateCard(
                                                icon = Icons.Default.EventAvailable,
                                                title = if (isRest) "Rest day" else "Nothing scheduled",
                                                description = if (isRest) {
                                                    "Recharge, or add a light session."
                                                } else {
                                                    "Add a study session."
                                                },
                                                ctaText = "Add Session",
                                                onCta = { showAddBlock = true }
                                            )
                                        }
                                    } else {
                                        items(selectedDayOccurrences, key = { "${it.dateKey}_${it.block.id}" }) { occ ->
                                            PlannerSessionCard(
                                                occurrence = occ,
                                                subjects = subjects,
                                                onStartFocus = {
                                                    vm.startFocusFromSchedule(occ.block)
                                                    onNavigate(FocentraRoutes.FOCUS)
                                                },
                                                onToggleComplete = {
                                                    vm.toggleScheduleBlockCompleteOnDate(occ.block, occ.dateKey)
                                                },
                                                onEdit = { editingBlock = occ.block },
                                                onReschedule = { reschedulingPair = occ.block to occ.dateKey },
                                                onDelete = { vm.deleteScheduleBlock(occ.block) }
                                            )
                                        }
                                    }
                                }

                                1 -> {
                                    // --- WEEKLY VIEW ---
                                    val weekLabel = "${PlannerEngine.shortDayLabel(weekKeys.first())} ${PlannerEngine.dayNumberOfMonth(weekKeys.first())} – ${PlannerEngine.shortDayLabel(weekKeys.last())} ${PlannerEngine.dayNumberOfMonth(weekKeys.last())}"
                                    item {
                                        PlannerDateNavigatorBar(
                                            label = weekLabel,
                                            isTodayHighlighted = todayKey in weekKeys,
                                            onPrev = { selectedDateKey = PlannerEngine.shiftDateKey(selectedDateKey, -7) },
                                            onNext = { selectedDateKey = PlannerEngine.shiftDateKey(selectedDateKey, 7) },
                                            onJumpToday = { selectedDateKey = todayKey }
                                        )
                                    }
                                    item {
                                        WeeklyDayStrip(
                                            weekKeys = weekKeys,
                                            selectedDateKey = selectedDateKey,
                                            allBlocks = schedule,
                                            restDaysMask = prefs.restDaysMask,
                                            onSelectDate = { selectedDateKey = it }
                                        )
                                    }
                                    val weekMinutes = weekKeys.sumOf { k ->
                                        PlannerEngine.blocksForDate(schedule, k).sumOf { it.durationMinutes }
                                    }
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                PlannerEngine.formatDayHeader(selectedDateKey),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                            Text(
                                                "Week: ${TimeUtils.formatDurationMinutes(weekMinutes)}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    if (selectedDayOccurrences.isEmpty()) {
                                        item {
                                            EmptyStateCard(
                                                icon = Icons.Default.EventAvailable,
                                                title = "Nothing scheduled",
                                                description = "Add a study session.",
                                                ctaText = "Add Session",
                                                onCta = { showAddBlock = true }
                                            )
                                        }
                                    } else {
                                        items(selectedDayOccurrences, key = { "wk_${it.dateKey}_${it.block.id}" }) { occ ->
                                            PlannerSessionCard(
                                                occurrence = occ,
                                                subjects = subjects,
                                                onStartFocus = {
                                                    vm.startFocusFromSchedule(occ.block)
                                                    onNavigate(FocentraRoutes.FOCUS)
                                                },
                                                onToggleComplete = {
                                                    vm.toggleScheduleBlockCompleteOnDate(occ.block, occ.dateKey)
                                                },
                                                onEdit = { editingBlock = occ.block },
                                                onReschedule = { reschedulingPair = occ.block to occ.dateKey },
                                                onDelete = { vm.deleteScheduleBlock(occ.block) }
                                            )
                                        }
                                    }
                                }

                                2 -> {
                                    // --- MONTHLY CALENDAR VIEW ---
                                    item {
                                        PlannerDateNavigatorBar(
                                            label = PlannerEngine.formatMonthTitle(selectedDateKey),
                                            isTodayHighlighted = selectedDateKey.take(7) == todayKey.take(7),
                                            onPrev = { selectedDateKey = PlannerEngine.shiftMonth(selectedDateKey, -1) },
                                            onNext = { selectedDateKey = PlannerEngine.shiftMonth(selectedDateKey, 1) },
                                            onJumpToday = { selectedDateKey = todayKey }
                                        )
                                    }
                                    item {
                                        MonthlyCalendarGrid(
                                            days = monthDays,
                                            selectedDateKey = selectedDateKey,
                                            onSelectDate = { selectedDateKey = it }
                                        )
                                    }
                                    item {
                                        Text(
                                            PlannerEngine.formatDayHeader(selectedDateKey),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    if (selectedDayOccurrences.isEmpty()) {
                                        item {
                                            EmptyStateCard(
                                                icon = Icons.Default.CalendarToday,
                                                title = "Nothing scheduled",
                                                description = "Add a session on this date.",
                                                ctaText = "Add Session",
                                                onCta = { showAddBlock = true }
                                            )
                                        }
                                    } else {
                                        items(selectedDayOccurrences, key = { "mo_${it.dateKey}_${it.block.id}" }) { occ ->
                                            PlannerSessionCard(
                                                occurrence = occ,
                                                subjects = subjects,
                                                onStartFocus = {
                                                    vm.startFocusFromSchedule(occ.block)
                                                    onNavigate(FocentraRoutes.FOCUS)
                                                },
                                                onToggleComplete = {
                                                    vm.toggleScheduleBlockCompleteOnDate(occ.block, occ.dateKey)
                                                },
                                                onEdit = { editingBlock = occ.block },
                                                onReschedule = { reschedulingPair = occ.block to occ.dateKey },
                                                onDelete = { vm.deleteScheduleBlock(occ.block) }
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    // --- UPCOMING & MISSED RECOVERY VIEW ---
                                    if (missedQueue.isNotEmpty()) {
                                        item {
                                            Text(
                                                "Ready to Reschedule (${missedQueue.size})",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = ext.warning
                                            )
                                        }
                                        items(missedQueue, key = { "missed_${it.dateKey}_${it.block.id}" }) { occ ->
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    PlannerEngine.formatDayHeader(occ.dateKey),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.textMuted
                                                )
                                                PlannerSessionCard(
                                                    occurrence = occ,
                                                    subjects = subjects,
                                                    onStartFocus = {
                                                        vm.startFocusFromSchedule(occ.block)
                                                        onNavigate(FocentraRoutes.FOCUS)
                                                    },
                                                    onToggleComplete = {
                                                        vm.toggleScheduleBlockCompleteOnDate(occ.block, occ.dateKey)
                                                    },
                                                    onEdit = { editingBlock = occ.block },
                                                    onReschedule = { reschedulingPair = occ.block to occ.dateKey },
                                                    onDelete = { vm.deleteScheduleBlock(occ.block) }
                                                )
                                            }
                                        }
                                    }

                                    item {
                                        Text(
                                            "Upcoming Next 14 Days (${upcomingList.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }

                                    if (upcomingList.isEmpty()) {
                                        item {
                                            EmptyStateCard(
                                                icon = Icons.Default.EventAvailable,
                                                title = "All caught up",
                                                description = "Schedule upcoming sessions or generate a weekly plan to stay ahead.",
                                                ctaText = "Generate Plan",
                                                onCta = { showGenerator = true }
                                            )
                                        }
                                    } else {
                                        val grouped = upcomingList.groupBy { it.dateKey }
                                        grouped.forEach { (dateKey, dayItems) ->
                                            item(key = "hdr_$dateKey") {
                                                Text(
                                                    PlannerEngine.formatDayHeader(dateKey),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )
                                            }
                                            items(dayItems, key = { "up_${it.dateKey}_${it.block.id}" }) { occ ->
                                                PlannerSessionCard(
                                                    occurrence = occ,
                                                    subjects = subjects,
                                                    onStartFocus = {
                                                        vm.startFocusFromSchedule(occ.block)
                                                        onNavigate(FocentraRoutes.FOCUS)
                                                    },
                                                    onToggleComplete = {
                                                        vm.toggleScheduleBlockCompleteOnDate(occ.block, occ.dateKey)
                                                    },
                                                    onEdit = { editingBlock = occ.block },
                                                    onReschedule = { reschedulingPair = occ.block to occ.dateKey },
                                                    onDelete = { vm.deleteScheduleBlock(occ.block) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // --- TASKS TAB (kept intact) ---
                            if (tasks.isNotEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TaskMetricPill("Pending", "$pendingCount", MaterialTheme.colorScheme.onBackground, Modifier.weight(1f))
                                        TaskMetricPill("Overdue", "$overdueCount", if (overdueCount > 0) ext.danger else ext.textMuted, Modifier.weight(1f))
                                        TaskMetricPill("Done", "$completedCount", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                    }
                                }

                                item {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("Search tasks, subjects, or details...", color = ext.textMuted) },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ext.textMuted) },
                                        trailingIcon = if (searchQuery.isNotEmpty()) {
                                            {
                                                IconButton(onClick = { searchQuery = "" }) {
                                                    Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = ext.textMuted)
                                                }
                                            }
                                        } else null,
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = ext.cardBorder,
                                            focusedContainerColor = ext.card,
                                            unfocusedContainerColor = ext.card
                                        ),
                                        modifier = Modifier.fillMaxWidth().testTag("tasks_search_input")
                                    )
                                }

                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf(
                                                "ALL" to "All",
                                                "PENDING" to "Pending",
                                                "IN_PROGRESS" to "In Progress",
                                                "RESCHEDULED" to "Rescheduled",
                                                "COMPLETED" to "Completed"
                                            ).forEach { (key, label) ->
                                                FocentraChip(label, statusFilter == key, { statusFilter = key }, showCheck = true)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf("ALL" to "Any Priority", "HIGH" to "High", "MEDIUM" to "Medium", "LOW" to "Low").forEach { (key, label) ->
                                                FocentraChip(label, priorityFilter == key, { priorityFilter = key })
                                            }
                                            if (subjects.isNotEmpty()) {
                                                subjects.forEach { s ->
                                                    FocentraChip(
                                                        label = s.name,
                                                        selected = subjectIdFilter == s.id,
                                                        onClick = { subjectIdFilter = if (subjectIdFilter == s.id) null else s.id },
                                                        showCheck = true
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (filteredTasks.isEmpty()) {
                                item {
                                    val hasFilters = searchQuery.isNotBlank() || statusFilter != "ALL" || priorityFilter != "ALL" || subjectIdFilter != null
                                    EmptyStateCard(
                                        icon = Icons.Default.CheckCircle,
                                        title = if (tasks.isEmpty()) "No study tasks yet" else "No matching tasks",
                                        description = if (tasks.isEmpty()) {
                                            "Add chapters, textbook questions, PYQs, or mock tests with deadlines and priorities."
                                        } else {
                                            "Adjust your search or clear filters to see all tasks."
                                        },
                                        ctaText = if (tasks.isEmpty()) "Add Task" else if (hasFilters) "Clear Filters" else "Add Task",
                                        onCta = {
                                            if (tasks.isEmpty() || !hasFilters) {
                                                showAddTask = true
                                            } else {
                                                searchQuery = ""
                                                statusFilter = "ALL"
                                                priorityFilter = "ALL"
                                                subjectIdFilter = null
                                            }
                                        }
                                    )
                                }
                            }

                            items(filteredTasks, key = { it.id }) { task ->
                                val linkedChapterName = chapters.find { it.id == task.chapterId }?.name
                                val deadlineInfo = StudyProgressCalculator.deadlineLabel(task.deadlineMillis)
                                RichStudyTaskCard(
                                    task = task,
                                    chapterName = linkedChapterName,
                                    deadlineInfo = deadlineInfo,
                                    onToggleComplete = {
                                        val isDone = StudyProgressCalculator.isTaskCompleted(task)
                                        vm.updateTaskStatus(task, if (isDone) "NOT_STARTED" else "COMPLETED")
                                    },
                                    onEdit = { editingTask = task },
                                    onReschedule = { reschedulingTask = task },
                                    onDelete = { vm.deleteTask(task) }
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
internal fun TaskMetricPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val ext = FocentraThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ext.card)
            .border(1.dp, ext.cardBorder, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = color
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RichStudyTaskCard(
    task: StudyTaskEntity,
    chapterName: String?,
    deadlineInfo: Pair<String, Boolean>?,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val isDone = StudyProgressCalculator.isTaskCompleted(task)

    FocentraCard(
        elevated = !isDone,
        highlightedBorder = isDone,
        onClick = onEdit
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            IconButton(onClick = onToggleComplete) {
                Icon(
                    imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (isDone) "Mark incomplete" else "Mark complete",
                    tint = if (isDone) MaterialTheme.colorScheme.primary else ext.textMuted
                )
            }
            Column(modifier = Modifier.weight(1f).padding(top = 8.dp, end = 4.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(task.subjectName)
                        if (!chapterName.isNullOrBlank()) {
                            append(" • ")
                            append(chapterName)
                        }
                        append(" • ${task.estimatedMinutes}m est")
                        if (task.actualMinutes > 0) append(" / ${task.actualMinutes}m done")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (task.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill(
                        text = task.priority,
                        color = when (task.priority) {
                            "HIGH" -> ext.danger
                            "LOW" -> ext.info
                            else -> ext.warning
                        }
                    )
                    StatusPill(text = task.category.lowercase().replace('_', ' '))
                    if (task.status == "RESCHEDULED") {
                        StatusPill(text = "Rescheduled", color = ext.warning)
                    } else if (task.status == "IN_PROGRESS") {
                        StatusPill(text = "In Progress", color = ext.info)
                    }
                    if (deadlineInfo != null && !isDone) {
                        StatusPill(
                            text = deadlineInfo.first,
                            color = if (deadlineInfo.second) ext.danger else MaterialTheme.colorScheme.primary,
                            icon = Icons.Default.CalendarToday
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onReschedule) {
                Icon(Icons.Default.CalendarToday, contentDescription = "Reschedule ${task.title}", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Edit ${task.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete ${task.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}
