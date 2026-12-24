package com.example.domain

import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.FocusSessionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AnalyticsDateRange(val label: String, val days: Int) {
    TODAY("Today", 1),
    WEEK("7 Days", 7),
    MONTH("30 Days", 30)
}

enum class AppUsageSort(val label: String) {
    MOST_USED("Most Used"),
    LEAST_USED("Least Used"),
    CATEGORY("Category")
}

data class MeasuredAppUsage(
    val packageName: String,
    val appLabel: String,
    val totalMinutes: Int,
    val category: String
)

data class HourlyMeasuredMinutes(
    val hour: Int, // 0..23
    val minutes: Int
)

data class DailyMeasuredMinutes(
    val dayKey: String, // yyyy-MM-dd
    val shortLabel: String, // e.g., "Mon" or "22"
    val totalMinutes: Int
)

data class CategoryUsageSummary(
    val totalMinutes: Int,
    val socialMinutes: Int,
    val entertainmentMinutes: Int,
    val gamingMinutes: Int,
    val selectedAppsMinutes: Int,
    val distractingUniqueMinutes: Int
)

data class UsageComparison(
    val hasBaselineData: Boolean,
    val currentMinutes: Int,
    val baselineMinutes: Int,
    val deltaMinutes: Int, // positive = more than baseline, negative = less
    val percentChange: Int? // null when baseline <= 0
)

data class StudyVsDistractionSummary(
    val hasUsageAccess: Boolean,
    val timerRecordedStudyMinutes: Int,
    val measuredScreenTimeMinutes: Int,
    val estimatedProductiveMinutes: Int,
    val distractingAppMinutes: Int
)

data class AppLimitProgressItem(
    val packageName: String,
    val appLabel: String,
    val category: String,
    val limitMinutes: Int,
    val usedMinutes: Int,
    val remainingMinutes: Int,
    val overByMinutes: Int,
    val progress: Float
)

data class AnalyticsInsight(
    val id: String,
    val title: String,
    val message: String,
    val tone: String // "POSITIVE", "INFO", "WARNING"
)

data class AnalyticsSeriesPoint(
    val label: String,
    val value: Float,
    val valueLabel: String,
    val dayKey: String = ""
)

object ScreenTimeAnalyticsEngine {

    private val distractingCategories = setOf("SOCIAL", "ENTERTAINMENT", "GAMES")

    fun dayKeyAt(nowMillis: Long, daysAgo: Int): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun shortWeekdayLabel(dayKey: String): String {
        val date = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dayKey)
        }.getOrNull() ?: return dayKey.takeLast(2)
        return SimpleDateFormat("EEE", Locale.getDefault()).format(date)
    }

    fun shortDayNumberLabel(dayKey: String): String =
        dayKey.substringAfterLast('-').trimStart('0').ifEmpty { "0" }

    fun sortAppUsage(
        apps: List<MeasuredAppUsage>,
        sort: AppUsageSort
    ): List<MeasuredAppUsage> = when (sort) {
        AppUsageSort.MOST_USED -> apps.sortedWith(
            compareByDescending<MeasuredAppUsage> { it.totalMinutes }.thenBy { it.appLabel.lowercase() }
        )
        AppUsageSort.LEAST_USED -> apps.sortedWith(
            compareBy<MeasuredAppUsage> { it.totalMinutes }.thenBy { it.appLabel.lowercase() }
        )
        AppUsageSort.CATEGORY -> apps.sortedWith(
            compareBy<MeasuredAppUsage> { categoryRank(it.category) }
                .thenByDescending { it.totalMinutes }
                .thenBy { it.appLabel.lowercase() }
        )
    }

    private fun categoryRank(category: String): Int = when (category) {
        "SOCIAL" -> 0
        "ENTERTAINMENT" -> 1
        "GAMES" -> 2
        "BROWSER" -> 3
        else -> 4
    }

    fun computeCategorySummary(
        apps: List<MeasuredAppUsage>,
        blockedPackageNames: Set<String>
    ): CategoryUsageSummary {
        var total = 0
        var social = 0
        var entertainment = 0
        var gaming = 0
        var selected = 0
        var distracting = 0
        for (app in apps) {
            val mins = app.totalMinutes.coerceAtLeast(0)
            total += mins
            when (app.category) {
                "SOCIAL" -> social += mins
                "ENTERTAINMENT" -> entertainment += mins
                "GAMES" -> gaming += mins
            }
            val isSelected = app.packageName in blockedPackageNames
            if (isSelected) selected += mins
            // Deduplicate so a blocked social app is never double-counted in distracting total
            if (isSelected || app.category in distractingCategories) {
                distracting += mins
            }
        }
        return CategoryUsageSummary(
            totalMinutes = total,
            socialMinutes = social,
            entertainmentMinutes = entertainment,
            gamingMinutes = gaming,
            selectedAppsMinutes = selected,
            distractingUniqueMinutes = distracting
        )
    }

    fun computeDailyComparison(
        currentMinutes: Int,
        baselineMinutes: Int,
        hasBaselineData: Boolean
    ): UsageComparison {
        if (!hasBaselineData) {
            return UsageComparison(
                hasBaselineData = false,
                currentMinutes = currentMinutes.coerceAtLeast(0),
                baselineMinutes = 0,
                deltaMinutes = 0,
                percentChange = null
            )
        }
        val curr = currentMinutes.coerceAtLeast(0)
        val base = baselineMinutes.coerceAtLeast(0)
        val delta = curr - base
        val pct = if (base > 0) ((delta.toFloat() / base) * 100f).toInt() else null
        return UsageComparison(
            hasBaselineData = true,
            currentMinutes = curr,
            baselineMinutes = base,
            deltaMinutes = delta,
            percentChange = pct
        )
    }

    fun computeStudyVsDistraction(
        focusSessions: List<FocusSessionEntity>,
        usageApps: List<MeasuredAppUsage>,
        range: AnalyticsDateRange,
        blockedPackageNames: Set<String>,
        hasUsageAccess: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): StudyVsDistractionSummary {
        val studyMins = totalFocusMinutesInRange(focusSessions, range, nowMillis)
        val catSummary = if (hasUsageAccess) {
            computeCategorySummary(usageApps, blockedPackageNames)
        } else {
            CategoryUsageSummary(0, 0, 0, 0, 0, 0)
        }
        return StudyVsDistractionSummary(
            hasUsageAccess = hasUsageAccess,
            timerRecordedStudyMinutes = studyMins,
            measuredScreenTimeMinutes = catSummary.totalMinutes,
            // Explicitly equals timer-recorded focus sessions — never infers learning from arbitrary app usage
            estimatedProductiveMinutes = studyMins,
            distractingAppMinutes = catSummary.distractingUniqueMinutes
        )
    }

    fun computeLimitProgress(
        rules: List<BlockedAppRuleEntity>,
        todayUsageApps: List<MeasuredAppUsage>,
        hasUsageAccess: Boolean
    ): List<AppLimitProgressItem> {
        val limited = rules.filter { it.dailyLimitMinutes > 0 }
        if (limited.isEmpty()) return emptyList()
        val usageMap = if (hasUsageAccess) todayUsageApps.associateBy { it.packageName } else emptyMap()
        return limited.map { rule ->
            val used = usageMap[rule.packageName]?.totalMinutes ?: 0
            val limit = rule.dailyLimitMinutes.coerceAtLeast(1)
            val remaining = (limit - used).coerceAtLeast(0)
            val overBy = (used - limit).coerceAtLeast(0)
            val progress = (used.toFloat() / limit).coerceIn(0f, 1f)
            AppLimitProgressItem(
                packageName = rule.packageName,
                appLabel = rule.appLabel.ifBlank { rule.packageName.substringAfterLast('.') },
                category = rule.category,
                limitMinutes = limit,
                usedMinutes = used,
                remainingMinutes = remaining,
                overByMinutes = overBy,
                progress = progress
            )
        }.sortedWith(compareByDescending<AppLimitProgressItem> { it.progress }.thenBy { it.appLabel.lowercase() })
    }

    fun totalFocusMinutesInRange(
        focusSessions: List<FocusSessionEntity>,
        range: AnalyticsDateRange,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val validKeys = (0 until range.days).map { dayKeyAt(nowMillis, it) }.toSet()
        return focusSessions
            .filter { sessionDayKey(it) in validKeys }
            .sumOf { it.actualDurationSeconds } / 60
    }

    fun computeStudyTimeSeries(
        focusSessions: List<FocusSessionEntity>,
        range: AnalyticsDateRange,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AnalyticsSeriesPoint> = when (range) {
        AnalyticsDateRange.TODAY -> {
            val todayKey = dayKeyAt(nowMillis, 0)
            val buckets = IntArray(24)
            focusSessions.filter { sessionDayKey(it) == todayKey }.forEach { s ->
                val cal = Calendar.getInstance().apply { timeInMillis = s.startedAtMillis }
                val hr = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                buckets[hr] += s.actualDurationSeconds / 60
            }
            (0..23).map { hr ->
                val mins = buckets[hr]
                val label = when (hr) {
                    0 -> "12a"
                    6 -> "6a"
                    12 -> "12p"
                    18 -> "6p"
                    23 -> "11p"
                    else -> ""
                }
                AnalyticsSeriesPoint(
                    label = label,
                    value = mins.toFloat(),
                    valueLabel = if (mins > 0) "${mins}m" else "",
                    dayKey = todayKey
                )
            }
        }
        AnalyticsDateRange.WEEK -> {
            val grouped = focusSessions.groupBy { sessionDayKey(it) }
                .mapValues { (_, list) -> list.sumOf { it.actualDurationSeconds } / 60 }
            (6 downTo 0).map { ago ->
                val key = dayKeyAt(nowMillis, ago)
                val mins = grouped[key] ?: 0
                AnalyticsSeriesPoint(
                    label = if (ago == 0) "Today" else shortWeekdayLabel(key),
                    value = mins.toFloat(),
                    valueLabel = if (mins > 0) TimeUtils.formatDurationMinutes(mins) else "0",
                    dayKey = key
                )
            }
        }
        AnalyticsDateRange.MONTH -> {
            val grouped = focusSessions.groupBy { sessionDayKey(it) }
                .mapValues { (_, list) -> list.sumOf { it.actualDurationSeconds } / 60 }
            (29 downTo 0).map { ago ->
                val key = dayKeyAt(nowMillis, ago)
                val mins = grouped[key] ?: 0
                val label = when (ago) {
                    0 -> "Now"
                    29, 22, 15, 8 -> shortDayNumberLabel(key)
                    else -> ""
                }
                AnalyticsSeriesPoint(
                    label = label,
                    value = mins.toFloat(),
                    valueLabel = if (mins > 0) "${mins}m" else "",
                    dayKey = key
                )
            }
        }
    }

    fun computeSubjectStudyBreakdown(
        focusSessions: List<FocusSessionEntity>,
        range: AnalyticsDateRange,
        nowMillis: Long = System.currentTimeMillis(),
        maxSubjects: Int = 6
    ): List<AnalyticsSeriesPoint> {
        val validKeys = (0 until range.days).map { dayKeyAt(nowMillis, it) }.toSet()
        return focusSessions
            .filter { sessionDayKey(it) in validKeys && it.actualDurationSeconds >= 60 }
            .groupBy { it.subjectName.ifBlank { "General" } }
            .mapValues { (_, list) -> list.sumOf { it.actualDurationSeconds } / 60 }
            .entries
            .sortedByDescending { it.value }
            .take(maxSubjects)
            .map { (subject, mins) ->
                AnalyticsSeriesPoint(
                    label = subject.take(8),
                    value = mins.toFloat(),
                    valueLabel = TimeUtils.formatDurationMinutes(mins)
                )
            }
    }

    fun computeScreenTimeHourlyPoints(hourly: List<HourlyMeasuredMinutes>): List<AnalyticsSeriesPoint> {
        val byHour = hourly.associateBy { it.hour }
        return (0..23).map { hr ->
            val mins = byHour[hr]?.minutes ?: 0
            val label = when (hr) {
                0 -> "12a"
                6 -> "6a"
                12 -> "12p"
                18 -> "6p"
                23 -> "11p"
                else -> ""
            }
            AnalyticsSeriesPoint(
                label = label,
                value = mins.toFloat(),
                valueLabel = if (mins > 0) "${mins}m" else ""
            )
        }
    }

    fun computeScreenTimeDailyPoints(
        daily: List<DailyMeasuredMinutes>,
        days: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AnalyticsSeriesPoint> {
        val byKey = daily.associateBy { it.dayKey }
        return (days - 1 downTo 0).map { ago ->
            val key = dayKeyAt(nowMillis, ago)
            val mins = byKey[key]?.totalMinutes ?: 0
            val label = if (days <= 7) {
                if (ago == 0) "Today" else shortWeekdayLabel(key)
            } else {
                when (ago) {
                    0 -> "Now"
                    days - 1, 22, 15, 8 -> shortDayNumberLabel(key)
                    else -> ""
                }
            }
            AnalyticsSeriesPoint(
                label = label,
                value = mins.toFloat(),
                valueLabel = if (days <= 7) {
                    if (mins > 0) TimeUtils.formatDurationMinutes(mins) else "0"
                } else {
                    if (mins > 0) "${mins}m" else ""
                },
                dayKey = key
            )
        }
    }

    fun generateInsights(
        focusSessions: List<FocusSessionEntity>,
        usageApps: List<MeasuredAppUsage>,
        todayTotalMinutes: Int,
        yesterdayTotalMinutes: Int,
        hasYesterdayData: Boolean,
        limits: List<AppLimitProgressItem>,
        range: AnalyticsDateRange,
        hasUsageAccess: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AnalyticsInsight> {
        val insights = mutableListOf<AnalyticsInsight>()

        // 1. Top app observation (only when Usage Access is granted and real usage exists)
        if (hasUsageAccess && usageApps.isNotEmpty()) {
            val top = usageApps.maxByOrNull { it.totalMinutes }
            if (top != null && top.totalMinutes >= 5) {
                val periodText = when (range) {
                    AnalyticsDateRange.TODAY -> "today"
                    AnalyticsDateRange.WEEK -> "in the last 7 days"
                    AnalyticsDateRange.MONTH -> "in the last 30 days"
                }
                insights.add(
                    AnalyticsInsight(
                        id = "top_app",
                        title = "Most Used App",
                        message = "You used ${top.appLabel} for ${TimeUtils.formatDurationMinutes(top.totalMinutes)} $periodText.",
                        tone = if (top.category in distractingCategories) "WARNING" else "INFO"
                    )
                )
            }
        }

        // 2. Daily comparison observation (only when real yesterday baseline exists)
        if (hasUsageAccess && hasYesterdayData && (todayTotalMinutes > 0 || yesterdayTotalMinutes > 0)) {
            val diff = todayTotalMinutes - yesterdayTotalMinutes
            when {
                diff <= -10 -> insights.add(
                    AnalyticsInsight(
                        id = "daily_down",
                        title = "Screen Time Down",
                        message = "Your measured screen time today is ${TimeUtils.formatDurationMinutes(-diff)} lower than yesterday.",
                        tone = "POSITIVE"
                    )
                )
                diff >= 10 -> insights.add(
                    AnalyticsInsight(
                        id = "daily_up",
                        title = "Screen Time Up",
                        message = "Your measured screen time today is ${TimeUtils.formatDurationMinutes(diff)} higher than yesterday.",
                        tone = "WARNING"
                    )
                )
            }
        }

        // 3. Subject week-over-week study time trend (requires real records in BOTH weeks)
        val currWeekKeys = (0..6).map { dayKeyAt(nowMillis, it) }.toSet()
        val prevWeekKeys = (7..13).map { dayKeyAt(nowMillis, it) }.toSet()
        val currWeekSessions = focusSessions.filter { sessionDayKey(it) in currWeekKeys && it.actualDurationSeconds >= 60 }
        val prevWeekSessions = focusSessions.filter { sessionDayKey(it) in prevWeekKeys && it.actualDurationSeconds >= 60 }
        if (currWeekSessions.isNotEmpty() && prevWeekSessions.isNotEmpty()) {
            val currBySubject = currWeekSessions.groupBy { it.subjectName.ifBlank { "General" } }
                .mapValues { (_, list) -> list.sumOf { it.actualDurationSeconds } / 60 }
            val prevBySubject = prevWeekSessions.groupBy { it.subjectName.ifBlank { "General" } }
                .mapValues { (_, list) -> list.sumOf { it.actualDurationSeconds } / 60 }
            val bestGrowth = currBySubject.entries
                .map { (subj, currMin) -> subj to (currMin - (prevBySubject[subj] ?: 0)) }
                .filter { it.second >= 10 }
                .maxByOrNull { it.second }
            if (bestGrowth != null) {
                insights.add(
                    AnalyticsInsight(
                        id = "subject_growth",
                        title = "Study Momentum",
                        message = "Your recorded ${bestGrowth.first} study time increased by ${TimeUtils.formatDurationMinutes(bestGrowth.second)} this week.",
                        tone = "POSITIVE"
                    )
                )
            }
        }

        // 4. Usage limits observation (only when Usage Access is granted and limits exist)
        if (hasUsageAccess && limits.isNotEmpty()) {
            val exceeded = limits.filter { it.overByMinutes > 0 }
            if (exceeded.isNotEmpty()) {
                val topOver = exceeded.maxByOrNull { it.overByMinutes }!!
                insights.add(
                    AnalyticsInsight(
                        id = "limit_over",
                        title = "Daily Limit Reached",
                        message = "${topOver.appLabel} is ${TimeUtils.formatDurationMinutes(topOver.overByMinutes)} over your ${TimeUtils.formatDurationMinutes(topOver.limitMinutes)} daily limit.",
                        tone = "WARNING"
                    )
                )
            } else {
                insights.add(
                    AnalyticsInsight(
                        id = "limit_ok",
                        title = "Limits On Track",
                        message = "You stayed under all ${limits.size} configured daily app limit${if (limits.size == 1) "" else "s"} today.",
                        tone = "POSITIVE"
                    )
                )
            }
        }

        // 5. Peak recorded study day inside active range (when >= 2 distinct active days exist)
        if (range != AnalyticsDateRange.TODAY) {
            val validKeys = (0 until range.days).map { dayKeyAt(nowMillis, it) }.toSet()
            val byDay = focusSessions
                .filter { sessionDayKey(it) in validKeys && it.actualDurationSeconds >= 60 }
                .groupBy { sessionDayKey(it) }
                .mapValues { (_, list) -> list.sumOf { it.actualDurationSeconds } / 60 }
            if (byDay.size >= 2) {
                val peak = byDay.maxByOrNull { it.value }
                if (peak != null && peak.value > 0) {
                    val label = if (peak.key == dayKeyAt(nowMillis, 0)) "today" else peak.key
                    insights.add(
                        AnalyticsInsight(
                            id = "peak_study_day",
                            title = "Strongest Study Day",
                            message = "Your highest timer-recorded study day in this period was $label (${TimeUtils.formatDurationMinutes(peak.value)}).",
                            tone = "INFO"
                        )
                    )
                }
            }
        }

        return insights
    }

    private fun sessionDayKey(session: FocusSessionEntity): String =
        session.dayKey.ifBlank { TimeUtils.dayKeyForMillis(session.startedAtMillis) }
}
