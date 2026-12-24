package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.FocusCoachEngine
import com.example.domain.TimeUtils
import com.example.ui.FocentraViewModel
import com.example.ui.components.FocentraAnimatedFlame
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraHeroCard
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraSegmentedTabs
import com.example.ui.components.GoalProgressRing
import com.example.ui.components.MiniBarChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedTickProgressBar
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

private data class CurrentFocusSpotlight(
    val title: String,
    val subtitle: String,
    val progress: Float,
    val badgeText: String,
    val isLiveNow: Boolean,
    val onOpen: () -> Unit
)

private data class RecentActivityEntry(
    val title: String,
    val subtitle: String,
    val pillText: String,
    val icon: ImageVector,
    val isCompleted: Boolean,
    val sortKey: Long
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    vm: FocentraViewModel,
    onNavigate: (String) -> Unit
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val schedule by vm.scheduleBlocks.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val distractions by vm.distractionLogs.collectAsStateWithLifecycle()
    val timer by vm.timerDisplay.collectAsStateWithLifecycle()
    val exams by vm.examProfiles.collectAsStateWithLifecycle()

    // Live wall-clock tick so greeting, date, and schedule block statuses stay accurate
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val todayKey = remember(nowMillis) { TimeUtils.dayKeyForMillis(nowMillis) }
    val greeting = remember(nowMillis) { TimeUtils.greetingForHour() }
    val todayDow = remember(todayKey) { TimeUtils.currentDayOfWeek1To7() }
    val currentMinuteOfDay = remember(nowMillis) { HomeDashboardHelpers.currentMinuteOfDay() }

    val todaySessions = remember(sessions, todayKey) {
        sessions.filter { (it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) }) == todayKey }
    }
    val todayMinutes = remember(todaySessions) {
        todaySessions.sumOf { it.actualDurationSeconds } / 60
    }
    val todaySessionCount = todaySessions.size
    val goalMinutes = prefs.dailyGoalMinutes.coerceAtLeast(1)
    val goalProgress = (todayMinutes.toFloat() / goalMinutes).coerceIn(0f, 1f)
    val goalPercent = ((todayMinutes.toFloat() / goalMinutes) * 100f).toInt().coerceAtLeast(0)
    val remainingMins = (goalMinutes - todayMinutes).coerceAtLeast(0)

    val (currentStreak, bestStreak) = remember(sessions, prefs.restDaysMask, todayKey) {
        TimeUtils.computeStreaks(sessions, prefs.restDaysMask)
    }

    LaunchedEffect(todayMinutes, currentStreak, sessions.size) {
        vm.checkAndQueueCelebrations()
    }

    var selectedWeekOffset by remember { mutableIntStateOf(0) } // 0 = This week, 1 = Last week
    val currentWeekSummary = remember(sessions, prefs.restDaysMask, todayKey) {
        HomeDashboardHelpers.buildWeekSummary(sessions, prefs.restDaysMask, weekOffset = 0, nowMillis = nowMillis)
    }
    val displayedWeekSummary = remember(sessions, prefs.restDaysMask, selectedWeekOffset, todayKey) {
        if (selectedWeekOffset == 0) currentWeekSummary
        else HomeDashboardHelpers.buildWeekSummary(sessions, prefs.restDaysMask, weekOffset = 1, nowMillis = nowMillis)
    }

    val classifiedSchedule = remember(schedule, todayDow, todayKey, currentMinuteOfDay) {
        HomeDashboardHelpers.classifyTodaySchedule(schedule, todayDow, todayKey, currentMinuteOfDay)
    }
    val completedCount = remember(classifiedSchedule) { classifiedSchedule.count { it.status == ScheduleBlockStatus.COMPLETED } }
    val currentCount = remember(classifiedSchedule) { classifiedSchedule.count { it.status == ScheduleBlockStatus.CURRENT } }
    val upcomingCount = remember(classifiedSchedule) { classifiedSchedule.count { it.status == ScheduleBlockStatus.UPCOMING } }
    val missedCount = remember(classifiedSchedule) { classifiedSchedule.count { it.status == ScheduleBlockStatus.MISSED } }

    val dailyInsight = remember(sessions, distractions, tasks, prefs) {
        FocusCoachEngine.generateDailyInsight(sessions, distractions, tasks, prefs)
    }

    val nextExam = remember(exams, nowMillis) {
        exams.filter { it.examDateMillis > nowMillis }.minByOrNull { it.examDateMillis }
    }

    var focusSheetMode by remember { mutableStateOf<String?>(null) } // "COUNTDOWN" or "POMODORO"
    var selectedScheduleBlock by remember { mutableStateOf<ClassifiedScheduleBlock?>(null) }
    var showQuickAddTask by remember { mutableStateOf(false) }

    val ext = FocentraThemeTokens.colors
    val avatarInitial = remember(prefs.nickname) {
        prefs.nickname.trim().firstOrNull()?.uppercase() ?: "S"
    }

    val spotlightTask = remember(classifiedSchedule, tasks, currentMinuteOfDay) {
        val currentBlock = classifiedSchedule.firstOrNull { it.status == ScheduleBlockStatus.CURRENT }
        val nextBlock = classifiedSchedule.firstOrNull { it.status == ScheduleBlockStatus.UPCOMING }
        val pendingTask = tasks.firstOrNull { it.status != "COMPLETED" }
        when {
            currentBlock != null -> {
                val b = currentBlock.block
                val startMin = b.startHour * 60 + b.startMinute
                val elapsed = (currentMinuteOfDay - startMin).coerceIn(0, b.durationMinutes.coerceAtLeast(1))
                val frac = elapsed.toFloat() / b.durationMinutes.coerceAtLeast(1)
                CurrentFocusSpotlight(
                    title = b.title,
                    subtitle = "${b.subjectName} • ${TimeUtils.formatTimeOfDay(b.startHour, b.startMinute)}",
                    progress = frac.coerceIn(0.06f, 0.98f),
                    badgeText = "In Progress",
                    isLiveNow = true,
                    onOpen = { selectedScheduleBlock = currentBlock }
                )
            }
            nextBlock != null -> {
                val b = nextBlock.block
                CurrentFocusSpotlight(
                    title = b.title,
                    subtitle = "${b.subjectName} • Starts ${TimeUtils.formatTimeOfDay(b.startHour, b.startMinute)}",
                    progress = 0.08f,
                    badgeText = "Up Next",
                    isLiveNow = false,
                    onOpen = { selectedScheduleBlock = nextBlock }
                )
            }
            pendingTask != null -> {
                val frac = if (pendingTask.estimatedMinutes > 0) {
                    (pendingTask.actualMinutes.toFloat() / pendingTask.estimatedMinutes).coerceIn(0.06f, 0.95f)
                } else 0.1f
                CurrentFocusSpotlight(
                    title = pendingTask.title,
                    subtitle = "${pendingTask.subjectName} • ${pendingTask.estimatedMinutes} min target",
                    progress = frac,
                    badgeText = if (pendingTask.actualMinutes > 0) "Started" else "Planned",
                    isLiveNow = false,
                    onOpen = { onNavigate(FocentraRoutes.PLANNER) }
                )
            }
            else -> null
        }
    }

    val recentActivity = remember(sessions, tasks) {
        val fromSessions = sessions
            .sortedByDescending { it.endedAtMillis }
            .take(3)
            .map { s ->
                val pct = if (s.targetDurationSeconds > 0) {
                    ((s.actualDurationSeconds.toFloat() / s.targetDurationSeconds) * 100f).toInt().coerceIn(1, 100)
                } else 100
                RecentActivityEntry(
                    title = s.taskTitle.ifBlank { s.subjectName },
                    subtitle = "${s.subjectName} • ${TimeUtils.formatDurationMinutes((s.actualDurationSeconds / 60).coerceAtLeast(1))}",
                    pillText = if (s.completed) "$pct%" else "Partial",
                    icon = if (s.completed) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.MenuBook,
                    isCompleted = s.completed,
                    sortKey = s.endedAtMillis
                )
            }
        val fromTasks = tasks
            .filter { it.status == "COMPLETED" }
            .sortedByDescending { it.createdAtMillis }
            .take(2)
            .map { t ->
                RecentActivityEntry(
                    title = t.title,
                    subtitle = "${t.subjectName} • Completed task",
                    pillText = "Done",
                    icon = Icons.Default.CheckCircle,
                    isCompleted = true,
                    sortKey = t.createdAtMillis
                )
            }
        (fromSessions + fromTasks).sortedByDescending { it.sortKey }.take(3)
    }

    focusSheetMode?.let { initialMode ->
        QuickStartFocusSheet(
            subjects = subjects,
            tasks = tasks,
            initialMode = initialMode,
            defaultDurationMinutes = prefs.preferredSessionMinutes,
            onDismiss = { focusSheetMode = null },
            onStart = { mode, subjectId, subjectName, taskId, taskTitle, durationMins ->
                focusSheetMode = null
                vm.startFocusSession(
                    mode = mode,
                    blockingMode = "NORMAL",
                    subjectId = subjectId,
                    subjectName = subjectName,
                    taskId = taskId,
                    taskTitle = taskTitle,
                    durationMinutes = durationMins
                )
                onNavigate(FocentraRoutes.FOCUS)
            }
        )
    }

    selectedScheduleBlock?.let { item ->
        ScheduledBlockDetailSheet(
            classified = item,
            onDismiss = { selectedScheduleBlock = null },
            onStartFocus = { block ->
                selectedScheduleBlock = null
                vm.startFocusSession(
                    mode = "COUNTDOWN",
                    blockingMode = "NORMAL",
                    subjectId = block.subjectId,
                    subjectName = block.subjectName,
                    taskId = null,
                    taskTitle = block.title,
                    durationMinutes = block.durationMinutes.coerceIn(15, 180)
                )
                onNavigate(FocentraRoutes.FOCUS)
            },
            onToggleComplete = { block ->
                vm.toggleScheduleBlockCompleteToday(block)
                selectedScheduleBlock = null
            },
            onOpenPlanner = {
                selectedScheduleBlock = null
                onNavigate(FocentraRoutes.PLANNER)
            }
        )
    }

    if (showQuickAddTask) {
        QuickAddTaskSheet(
            subjects = subjects,
            onDismiss = { showQuickAddTask = false },
            onAddTask = { title, subjectName, subjectId, estMins, priority ->
                vm.addTask(
                    title = title,
                    subjectName = subjectName,
                    subjectId = subjectId,
                    description = "",
                    estMinutes = estMins,
                    priority = priority,
                    category = "LEARN_CONCEPTS"
                )
                showQuickAddTask = false
            }
        )
    }

    FocentraBackdrop {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Minimal Forest-Green Top Bar (Avatar Pill + Notifications + Settings)
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (ext.isDark) Color.White.copy(alpha = 0.08f) else ext.cardElevated,
                                border = BorderStroke(1.dp, ext.cardBorderStrong),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onNavigate(FocentraRoutes.PROFILE_SETTINGS) }
                                    .testTag("home_profile_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                brush = Brush.linearGradient(
                                                    colors = listOf(ext.emerald, ext.forestDeep)
                                                )
                                            )
                                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = avatarInitial,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = "Profile",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlassCircleIconButton(
                                    icon = Icons.Default.EmojiEvents,
                                    contentDescription = "Achievements",
                                    onClick = { onNavigate(FocentraRoutes.ACHIEVEMENTS) },
                                    testTag = "home_achievements_button"
                                )
                                GlassCircleIconButton(
                                    icon = Icons.Default.Notifications,
                                    contentDescription = "Notifications",
                                    onClick = { onNavigate(FocentraRoutes.NOTIFICATIONS) },
                                    testTag = "home_notifications_button"
                                )
                                GlassCircleIconButton(
                                    icon = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    onClick = { onNavigate(FocentraRoutes.PROFILE_SETTINGS) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.6).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Ready to focus, ${prefs.nickname}?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Active Focus Session Banner (live)
                if (timer.isActive) {
                    item {
                        FocentraHeroCard(
                            highlightedBorder = true,
                            onClick = { onNavigate(FocentraRoutes.FOCUS) },
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("home_live_timer_banner")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(if (timer.isPaused) ext.warning else ext.amberAccent)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = if (timer.isPaused) "Paused • ${timer.subjectName}" else "Focusing • ${timer.subjectName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Tap to resume",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = TimeUtils.formatDurationSecondsClock(
                                        if (timer.mode == "STOPWATCH") timer.elapsedSeconds else timer.remainingSeconds
                                    ),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = MonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = ext.amberHighlight
                                )
                            }
                        }
                    }
                }

                // 2. Single Today's Progress & Daily Goal Hero Card (with inline Streak & Sessions)
                item {
                    FocentraHeroCard(
                        highlightedBorder = goalProgress >= 1f,
                        onClick = { onNavigate(FocentraRoutes.DAILY_GOALS) },
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier.fillMaxWidth().testTag("home_goal_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Today's Progress",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "${TimeUtils.formatDurationMinutes(todayMinutes)} of ${TimeUtils.formatDurationMinutes(goalMinutes)}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = if (goalProgress >= 1f) "Goal Met" else "$goalPercent%",
                                color = if (goalProgress >= 1f) ext.highlight else MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            GoalProgressRing(
                                progress = goalProgress,
                                centerTitle = TimeUtils.formatDurationMinutes(todayMinutes),
                                centerSubtitle = "goal ${TimeUtils.formatDurationMinutes(goalMinutes)}",
                                size = 188.dp,
                                strokeWidth = 16.dp,
                                showArrowCap = true
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(thickness = 1.dp, color = ext.divider)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onNavigate(FocentraRoutes.ACHIEVEMENTS) }
                                    .padding(vertical = 4.dp)
                                    .testTag("home_streak_kpi"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FocentraAnimatedFlame(
                                        streakDays = currentStreak,
                                        size = 20.dp
                                    )
                                    Text(
                                        text = "${currentStreak}d",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Streak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            DashboardKpi(
                                value = "$todaySessionCount",
                                label = "Sessions",
                                valueColor = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            DashboardKpi(
                                value = TimeUtils.formatDurationMinutes(remainingMins),
                                label = "Remaining",
                                valueColor = if (remainingMins == 0) ext.highlight else ext.amberHighlight,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. Single Primary Start Focus Button
                item {
                    FocentraPrimaryButton(
                        text = if (timer.isActive) "Open Timer" else "Start Focus",
                        icon = Icons.Default.PlayArrow,
                        onClick = {
                            if (timer.isActive) {
                                onNavigate(FocentraRoutes.FOCUS)
                            } else {
                                focusSheetMode = "COUNTDOWN"
                            }
                        },
                        testTag = "home_start_focus_button"
                    )
                }

                // 4. Current / Upcoming Study Task Spotlight Card
                item {
                    if (spotlightTask != null) {
                        FocentraCard(
                            elevated = true,
                            onClick = spotlightTask.onOpen,
                            contentPadding = PaddingValues(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.20f))
                                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spotlightTask.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = spotlightTask.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (ext.isDark) Color.White.copy(alpha = 0.08f) else ext.cardElevated)
                                        .border(1.dp, ext.cardBorderStrong, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.CallMade,
                                        contentDescription = "Open task",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            SegmentedTickProgressBar(
                                progress = spotlightTask.progress,
                                tickCount = 24,
                                height = 24.dp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = spotlightTask.badgeText,
                                    color = if (spotlightTask.isLiveNow) ext.highlight else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${(spotlightTask.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        FocentraInfoCard(
                            title = "Nothing scheduled",
                            body = "Add a task in Planner.",
                            icon = Icons.Default.Schedule,
                            onClick = { onNavigate(FocentraRoutes.PLANNER) }
                        )
                    }
                }

                // 5. Four Essential Quick Actions (no duplicate Start Focus)
                item {
                    SectionHeader("Quick Actions")
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            QuickActionCompactCard(
                                title = "Planner",
                                subtitle = "Tasks & schedule",
                                icon = Icons.Default.CalendarMonth,
                                iconTint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            ) {
                                onNavigate(FocentraRoutes.PLANNER)
                            }
                            QuickActionCompactCard(
                                title = "Focus Shield",
                                subtitle = "App limits",
                                icon = Icons.Default.Shield,
                                iconTint = ext.info,
                                modifier = Modifier.weight(1f)
                            ) {
                                onNavigate(FocentraRoutes.FOCUS_SHIELD)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            QuickActionCompactCard(
                                title = "Study Arena",
                                subtitle = "Live rooms",
                                icon = Icons.Default.Groups,
                                iconTint = ext.highlight,
                                modifier = Modifier.weight(1f)
                            ) {
                                onNavigate(FocentraRoutes.ARENA)
                            }
                            QuickActionCompactCard(
                                title = "Insights",
                                subtitle = "Study stats",
                                icon = Icons.Default.TrackChanges,
                                iconTint = ext.amberAccent,
                                modifier = Modifier.weight(1f)
                            ) {
                                onNavigate(FocentraRoutes.INSIGHTS)
                            }
                        }
                    }
                }

                // 7. Recent Activity Timeline (inspired by clean overlay pill rows)
                if (recentActivity.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Recent Activity",
                            actionText = "Insights",
                            onAction = { onNavigate(FocentraRoutes.INSIGHTS) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentActivity.forEach { entry ->
                                RecentActivityRow(entry = entry)
                            }
                        }
                    }
                }

                // Upcoming Exam Strip (shown only when an exam exists)
                if (nextExam != null) {
                    item {
                        FocentraCard(
                            elevated = true,
                            onClick = { onNavigate(FocentraRoutes.EXAM_PREP) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                                ) {
                                    FocentraIconWell(Icons.Default.CalendarToday, tint = ext.amberAccent)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Upcoming Exam",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.amberHighlight
                                        )
                                        Text(
                                            text = nextExam.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${TimeUtils.daysUntil(nextExam.examDateMillis)}",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = ext.amberHighlight
                                    )
                                    Text(
                                        text = "days",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 8. Today's Schedule (Completed, Current, Upcoming, Missed)
                item {
                    SectionHeader(
                        title = "Today's Schedule",
                        actionText = "Planner",
                        onAction = { onNavigate(FocentraRoutes.PLANNER) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (classifiedSchedule.isEmpty()) {
                        FocentraInfoCard(
                            title = "Nothing scheduled",
                            body = "Add a block in Planner.",
                            icon = Icons.Default.CalendarToday,
                            onClick = { onNavigate(FocentraRoutes.PLANNER) }
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 10.dp)
                        ) {
                            StatusPill(text = "$completedCount Done", color = MaterialTheme.colorScheme.primary)
                            if (currentCount > 0) StatusPill(text = "$currentCount Current", color = ext.highlight)
                            StatusPill(text = "$upcomingCount Upcoming", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (missedCount > 0) StatusPill(text = "$missedCount Missed", color = ext.warning)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            classifiedSchedule.forEach { item ->
                                ScheduleRowCard(
                                    classified = item,
                                    onClick = { selectedScheduleBlock = item }
                                )
                            }
                        }
                    }
                }

                // 9. Weekly Study Progress Chart (This Week / Last Week)
                item {
                    FocentraCard(elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Weekly Study Progress",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = displayedWeekSummary.rangeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = HomeDashboardHelpers.formatHourLabel(displayedWeekSummary.totalMinutes),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        FocentraSegmentedTabs(
                            tabs = listOf("This Week", "Last Week"),
                            selectedIndex = selectedWeekOffset,
                            onSelect = { selectedWeekOffset = it },
                            modifier = Modifier.padding(horizontal = 0.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        MiniBarChart(
                            points = displayedWeekSummary.points,
                            height = 148.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(thickness = 1.dp, color = ext.divider)
                        Spacer(modifier = Modifier.height(10.dp))
                        if (selectedWeekOffset == 0) {
                            ConsistencyDaysStrip(days = currentWeekSummary.dayStatuses)
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Best streak ${bestStreak}d • ${displayedWeekSummary.activeDaysCount} active",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Goal ${HomeDashboardHelpers.formatHourLabel(prefs.weeklyGoalMinutes)}/wk",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = ext.textMuted
                            )
                        }
                    }
                }

                // 10. Focus Coach Shortcut
                item {
                    FocentraInfoCard(
                        title = "Focus Coach",
                        body = dailyInsight,
                        icon = Icons.Default.AutoAwesome,
                        onClick = { onNavigate(FocentraRoutes.FOCUS_COACH) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val ext = FocentraThemeTokens.colors
    IconButton(
        onClick = onClick,
        modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (ext.isDark) Color.White.copy(alpha = 0.08f) else ext.cardElevated)
                .border(1.dp, ext.cardBorderStrong, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun GlassKpiCard(
    title: String,
    value: String,
    unit: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    FocentraCard(
        elevated = false,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.14f))
                    .border(1.dp, iconTint.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun QuickActionCompactCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FocentraCard(
        elevated = false,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FocentraIconWell(
                icon = icon,
                tint = iconTint,
                size = 38.dp,
                iconSize = 19.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentActivityRow(entry: RecentActivityEntry) {
    val ext = FocentraThemeTokens.colors
    val iconBg = if (entry.isCompleted) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else ext.forestDeep
    val iconTint = if (entry.isCompleted) MaterialTheme.colorScheme.primary else ext.highlight

    Surface(
        shape = RoundedCornerShape(100.dp),
        color = if (ext.isDark) Color.White.copy(alpha = 0.06f) else ext.cardElevated,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(ext.forestDeep)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = entry.pillText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = ext.highlight,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DashboardKpi(
    value: String,
    label: String,
    valueColor: Color,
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
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun ConsistencyDaysStrip(days: List<WeekDayStatus>) {
    val ext = FocentraThemeTokens.colors
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        days.forEach { day ->
            val studied = day.minutes >= 1
            val circleBg = when {
                studied -> primary
                day.isRestDay -> ext.cardElevated
                else -> ext.ringTrack
            }
            val borderCol = when {
                day.isToday -> primary
                day.isRestDay -> ext.cardBorder
                else -> Color.Transparent
            }
            val desc = when {
                studied -> "${day.label}: studied ${day.minutes} minutes"
                day.isRestDay -> "${day.label}: planned rest day"
                day.isFuture -> "${day.label}: upcoming"
                else -> "${day.label}: no session logged"
            }
            Column(
                modifier = Modifier.semantics { contentDescription = desc },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(circleBg)
                        .border(if (day.isToday || day.isRestDay) 1.5.dp else 0.dp, borderCol, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        studied -> Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        day.isRestDay -> Icon(
                            imageVector = Icons.Default.Weekend,
                            contentDescription = null,
                            tint = ext.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = day.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (day.isToday) primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ScheduleRowCard(
    classified: ClassifiedScheduleBlock,
    onClick: () -> Unit
) {
    val block = classified.block
    val ext = FocentraThemeTokens.colors
    val (label, color) = when (classified.status) {
        ScheduleBlockStatus.COMPLETED -> "Done" to MaterialTheme.colorScheme.primary
        ScheduleBlockStatus.CURRENT -> "Current" to ext.highlight
        ScheduleBlockStatus.UPCOMING -> "Upcoming" to MaterialTheme.colorScheme.onSurfaceVariant
        ScheduleBlockStatus.MISSED -> "Missed" to ext.warning
    }
    val highlight = classified.status == ScheduleBlockStatus.COMPLETED || classified.status == ScheduleBlockStatus.CURRENT

    FocentraCard(
        elevated = classified.status == ScheduleBlockStatus.CURRENT,
        highlightedBorder = highlight,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(if (classified.status == ScheduleBlockStatus.UPCOMING) ext.cardBorder else color)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = TimeUtils.formatTimeOfDay(block.startHour, block.startMinute),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = color
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = block.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${block.subjectName} • ${block.durationMinutes} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (classified.status == ScheduleBlockStatus.COMPLETED) {
                StatusPill(text = label, icon = Icons.Default.CheckCircle, color = color)
            } else {
                StatusPill(text = label, color = color)
            }
        }
    }
}
