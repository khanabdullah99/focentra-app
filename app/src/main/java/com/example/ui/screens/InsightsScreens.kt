package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AnalyticsDateRange
import com.example.domain.AnalyticsSeriesPoint
import com.example.domain.AppUsageSort
import com.example.domain.FocusCoachEngine
import com.example.domain.ScreenTimeAnalyticsEngine
import com.example.domain.TimeUtils
import com.example.services.PermissionHelper
import com.example.ui.FocentraViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraProgressCard
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(
    vm: FocentraViewModel,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val bundle by vm.analyticsUsage.collectAsStateWithLifecycle()
    val blockedRules by vm.blockedAppRules.collectAsStateWithLifecycle()
    val distractions by vm.distractionLogs.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val ext = FocentraThemeTokens.colors

    var selectedRange by remember { mutableStateOf(AnalyticsDateRange.TODAY) }
    var appSort by remember { mutableStateOf(AppUsageSort.MOST_USED) }
    var showUsageDisclosure by remember { mutableStateOf(false) }

    // Respect cache TTL on entry so tab switches do not aggressively poll UsageStatsManager
    LaunchedEffect(Unit) { vm.refreshPermissionsAndUsage(force = false) }

    val nowMillis = remember(bundle.fetchedAtMillis, sessions.size) {
        System.currentTimeMillis()
    }
    val blockedPkgs = remember(blockedRules) {
        blockedRules.filter { it.isBlockedDuringFocus }.map { it.packageName }.toSet()
    }
    val rangeApps = remember(bundle, selectedRange) {
        when (selectedRange) {
            AnalyticsDateRange.TODAY -> bundle.todayApps
            AnalyticsDateRange.WEEK -> bundle.weekApps
            AnalyticsDateRange.MONTH -> bundle.monthApps
        }
    }
    val sortedApps = remember(rangeApps, appSort) {
        ScreenTimeAnalyticsEngine.sortAppUsage(rangeApps, appSort)
    }
    val categorySummary = remember(rangeApps, blockedPkgs, bundle.hasAccess) {
        if (bundle.hasAccess) ScreenTimeAnalyticsEngine.computeCategorySummary(rangeApps, blockedPkgs)
        else ScreenTimeAnalyticsEngine.computeCategorySummary(emptyList(), blockedPkgs)
    }
    val dailyComparison = remember(bundle) {
        ScreenTimeAnalyticsEngine.computeDailyComparison(
            currentMinutes = bundle.todayTotalMinutes,
            baselineMinutes = bundle.yesterdayTotalMinutes,
            hasBaselineData = bundle.hasAccess && bundle.hasYesterdayData
        )
    }
    val studyVsDistraction = remember(sessions, rangeApps, selectedRange, blockedPkgs, bundle.hasAccess, nowMillis) {
        ScreenTimeAnalyticsEngine.computeStudyVsDistraction(
            focusSessions = sessions,
            usageApps = rangeApps,
            range = selectedRange,
            blockedPackageNames = blockedPkgs,
            hasUsageAccess = bundle.hasAccess,
            nowMillis = nowMillis
        )
    }
    val limitProgress = remember(blockedRules, bundle.todayApps, bundle.hasAccess) {
        ScreenTimeAnalyticsEngine.computeLimitProgress(blockedRules, bundle.todayApps, bundle.hasAccess)
    }
    val studySeries = remember(sessions, selectedRange, nowMillis) {
        ScreenTimeAnalyticsEngine.computeStudyTimeSeries(sessions, selectedRange, nowMillis)
    }
    val subjectSeries = remember(sessions, selectedRange, nowMillis) {
        ScreenTimeAnalyticsEngine.computeSubjectStudyBreakdown(sessions, selectedRange, nowMillis)
    }
    val screenTimeSeries = remember(bundle, selectedRange, nowMillis) {
        when (selectedRange) {
            AnalyticsDateRange.TODAY -> ScreenTimeAnalyticsEngine.computeScreenTimeHourlyPoints(bundle.todayHourly)
            AnalyticsDateRange.WEEK -> ScreenTimeAnalyticsEngine.computeScreenTimeDailyPoints(bundle.weekDaily, 7, nowMillis)
            AnalyticsDateRange.MONTH -> ScreenTimeAnalyticsEngine.computeScreenTimeDailyPoints(bundle.monthDaily, 30, nowMillis)
        }
    }
    val topAppsSeries = remember(rangeApps) {
        ScreenTimeAnalyticsEngine.sortAppUsage(rangeApps, AppUsageSort.MOST_USED)
            .take(6)
            .map {
                AnalyticsSeriesPoint(
                    label = it.appLabel.take(8),
                    value = it.totalMinutes.toFloat(),
                    valueLabel = TimeUtils.formatDurationMinutes(it.totalMinutes)
                )
            }
    }
    val insights = remember(sessions, rangeApps, bundle, limitProgress, selectedRange, nowMillis) {
        ScreenTimeAnalyticsEngine.generateInsights(
            focusSessions = sessions,
            usageApps = rangeApps,
            todayTotalMinutes = bundle.todayTotalMinutes,
            yesterdayTotalMinutes = bundle.yesterdayTotalMinutes,
            hasYesterdayData = bundle.hasYesterdayData,
            limits = limitProgress,
            range = selectedRange,
            hasUsageAccess = bundle.hasAccess,
            nowMillis = nowMillis
        )
    }
    val weekFocusMins = remember(sessions, nowMillis) {
        ScreenTimeAnalyticsEngine.totalFocusMinutesInRange(sessions, AnalyticsDateRange.WEEK, nowMillis)
    }

    if (showUsageDisclosure) {
        UsageAccessDisclosureDialog(
            onDismiss = { showUsageDisclosure = false },
            onContinueToSettings = {
                showUsageDisclosure = false
                PermissionHelper.openUsageAccessSettings(context)
            }
        )
    }

    FocentraBackdrop {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 600.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Insights", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                            Text("Study & usage", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = { vm.refreshPermissionsAndUsage(force = true) },
                            modifier = Modifier.testTag("insights_refresh_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh usage stats", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // Date Range Filters
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnalyticsDateRange.entries.forEach { range ->
                            FocentraChip(
                                label = range.label,
                                selected = selectedRange == range,
                                onClick = { selectedRange = range }
                            )
                        }
                    }
                }

                // Today's Quick KPI Split (echoing clean Status analytics view)
                item {
                    val focusMinsInRange = remember(sessions, selectedRange, nowMillis) {
                        ScreenTimeAnalyticsEngine.totalFocusMinutesInRange(sessions, selectedRange, nowMillis)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FocentraCard(
                            elevated = true,
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Focus",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = TimeUtils.formatDurationMinutes(focusMinsInRange),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                        }
                        FocentraCard(
                            elevated = true,
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Screen Time",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (bundle.hasAccess) {
                                    TimeUtils.formatDurationMinutes(categorySummary.totalMinutes)
                                } else {
                                    "--"
                                },
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (bundle.hasAccess) ext.amberHighlight else ext.textMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 1. Real Screen Time Dashboard
                item {
                    ScreenTimeDashboardCard(
                        hasAccess = bundle.hasAccess,
                        range = selectedRange,
                        categorySummary = categorySummary,
                        dailyComparison = dailyComparison,
                        onRequestPermission = { showUsageDisclosure = true }
                    )
                }

                // 2. Study vs Distraction (honest separation)
                item {
                    StudyVsDistractionCard(
                        summary = studyVsDistraction,
                        range = selectedRange
                    )
                }

                // 3. Personalized Data-Backed Insights
                item {
                    PersonalizedInsightsCard(insights = insights)
                }

                // 4. Usage Limits connected to Focus Shield
                item {
                    UsageLimitsStatusCard(
                        limits = limitProgress,
                        hasUsageAccess = bundle.hasAccess,
                        onManageLimits = { onNavigate(FocentraRoutes.APP_SELECTION) }
                    )
                }

                // 5. Screen Time Chart (Daily hourly / Weekly 7d / Monthly 30d)
                item {
                    val chartTitle = when (selectedRange) {
                        AnalyticsDateRange.TODAY -> "Daily Screen Time"
                        AnalyticsDateRange.WEEK -> "Weekly Screen Time"
                        AnalyticsDateRange.MONTH -> "Monthly Screen Time"
                    }
                    FocentraCard(elevated = true) {
                        Text(chartTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(modifier = Modifier.height(10.dp))
                        AnalyticsSeriesBarChart(
                            points = screenTimeSeries,
                            accentColor = ext.warning,
                            emptyMessage = if (!bundle.hasAccess) {
                                "Turn on Usage Access to view screen time."
                            } else {
                                "No screen time yet."
                            }
                        )
                    }
                }

                // 6. Application-wise Chart
                if (bundle.hasAccess && topAppsSeries.isNotEmpty()) {
                    item {
                        FocentraCard {
                            Text("Top Apps", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(10.dp))
                            AnalyticsSeriesBarChart(
                                points = topAppsSeries,
                                accentColor = ext.info,
                                height = 128.dp
                            )
                        }
                    }
                }

                // 7. Study-Time Chart (matches selected filter)
                item {
                    val studyTitle = when (selectedRange) {
                        AnalyticsDateRange.TODAY -> "Daily Study Time"
                        AnalyticsDateRange.WEEK -> "Weekly Study Time"
                        AnalyticsDateRange.MONTH -> "Monthly Study Time"
                    }
                    FocentraCard(elevated = true) {
                        Text(studyTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(modifier = Modifier.height(10.dp))
                        AnalyticsSeriesBarChart(
                            points = studySeries,
                            accentColor = MaterialTheme.colorScheme.primary,
                            emptyMessage = "No sessions yet."
                        )
                    }
                }

                // 8. Subject-Wise Study-Time Chart
                item {
                    FocentraCard {
                        Text("By Subject", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(modifier = Modifier.height(10.dp))
                        AnalyticsSeriesBarChart(
                            points = subjectSeries,
                            accentColor = ext.info,
                            height = 128.dp,
                            emptyMessage = "No subject data yet."
                        )
                    }
                }

                // 9. App-wise breakdown with real icons & sorting
                item {
                    AppUsageBreakdownCard(
                        apps = sortedApps,
                        sort = appSort,
                        onSortChange = { appSort = it },
                        hasUsageAccess = bundle.hasAccess,
                        range = selectedRange
                    )
                }

                // Weekly Study Goal Progress & Shortcuts (preserved)
                item {
                    val weekGoal = prefs.weeklyGoalMinutes.coerceAtLeast(1)
                    FocentraProgressCard(
                        title = "Weekly Study Goal",
                        valueText = TimeUtils.formatDurationMinutes(weekFocusMins),
                        subtitle = "${sessions.size} ${if (sessions.size == 1) "session" else "sessions"}",
                        progress = weekFocusMins.toFloat() / weekGoal,
                        badgeText = "${((weekFocusMins.toFloat() / weekGoal) * 100).toInt().coerceIn(0, 999)}%",
                        footer = "Goal: ${TimeUtils.formatDurationMinutes(prefs.weeklyGoalMinutes)}"
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        FocentraCard(
                            elevated = true,
                            highlightedBorder = true,
                            onClick = { onNavigate(FocentraRoutes.FOCUS_COACH) },
                            modifier = Modifier.weight(1f).testTag("insights_coach_card")
                        ) {
                            FocentraIconWell(icon = Icons.Default.AutoAwesome, size = 38.dp, iconSize = 19.dp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Focus Coach", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                            Text("Study assistant", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FocentraCard(
                            elevated = true,
                            onClick = { onNavigate(FocentraRoutes.DISTRACTION_JOURNAL) },
                            modifier = Modifier.weight(1f).testTag("insights_distraction_card")
                        ) {
                            FocentraIconWell(icon = Icons.Default.ReportProblem, tint = ext.warning, size = 38.dp, iconSize = 19.dp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Distractions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                            Text("${distractions.size} logged", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DistractionJournalScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val logs by vm.distractionLogs.collectAsStateWithLifecycle()
    var showLogDialog by remember { mutableStateOf(false) }
    val suggestion = remember(logs) { FocusCoachEngine.generateDistractionSuggestion(logs) }

    if (showLogDialog) {
        DistractionQuickLogDialog(
            onDismiss = { showLogDialog = false },
            onLog = { reason, note ->
                vm.logDistraction(reason, note)
                showLogDialog = false
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showLogDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.navigationBarsPadding()
            ) { Icon(Icons.Default.Add, contentDescription = "Log distraction") }
        }
    ) { pad ->
        FocentraBackdrop {
            Box(
                modifier = Modifier.fillMaxSize().padding(pad).navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    FocentraTopBar("Distraction Journal", "Track interruptions", onBack = onBack)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            FocentraInfoCard(
                                title = "Tip",
                                body = suggestion,
                                icon = Icons.Default.AutoAwesome
                            )
                        }
                        if (logs.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.ReportProblem,
                                    title = "No distractions logged",
                                    description = "Your activity will appear here.",
                                    ctaText = "Log Distraction",
                                    onCta = { showLogDialog = true }
                                )
                            }
                        }
                        items(logs, key = { it.id }) { log ->
                            FocentraCard(elevated = true) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusPill(text = log.reason.lowercase().replace('_', ' '), color = FocentraThemeTokens.colors.warning)
                                            Text(
                                                "${log.dayKey} • ${log.hourOfDay}:00",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                color = FocentraThemeTokens.colors.textMuted
                                            )
                                        }
                                        if (log.note.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(log.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                                        }
                                    }
                                    IconButton(onClick = { vm.deleteDistraction(log) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete log",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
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
}

@Composable
fun AchievementsScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val level = remember(prefs.totalXp) { TimeUtils.xpLevelInfo(prefs.totalXp) }
    val ext = FocentraThemeTokens.colors

    FocentraBackdrop {
        Box(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                FocentraTopBar("Achievements", "Level ${level.levelNumber} • ${level.title}", onBack = onBack)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        FocentraProgressCard(
                            title = level.title,
                            valueText = "${prefs.totalXp} XP",
                            subtitle = "Level ${level.levelNumber}",
                            progress = level.progressToNext,
                            badgeText = "Next: ${level.nextLevelXp}",
                            footer = "Earn XP with every completed session."
                        )
                    }
                    items(achievements, key = { it.code }) { ach ->
                        val unlocked = ach.unlockedAtMillis != null
                        val prog = (ach.currentValue.toFloat() / ach.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
                        FocentraCard(elevated = unlocked, highlightedBorder = unlocked) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                FocentraIconWell(
                                    icon = Icons.Default.EmojiEvents,
                                    tint = if (unlocked) ext.warning else ext.textMuted,
                                    size = 42.dp,
                                    iconSize = 21.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            ach.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (unlocked) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            StatusPill(text = "Unlocked", color = ext.warning)
                                        }
                                    }
                                    Text(ach.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FocentraProgressBar(
                                        progress = prog,
                                        height = 6.dp,
                                        accentColor = if (unlocked) ext.warning else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        "${ach.currentValue} / ${ach.targetValue}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary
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
