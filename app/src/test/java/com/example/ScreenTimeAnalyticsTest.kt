package com.example

import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.FocusSessionEntity
import com.example.domain.AnalyticsDateRange
import com.example.domain.AppUsageSort
import com.example.domain.DailyMeasuredMinutes
import com.example.domain.HourlyMeasuredMinutes
import com.example.domain.MeasuredAppUsage
import com.example.domain.ScreenTimeAnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ScreenTimeAnalyticsTest {

    private fun fixedNowMillis(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 22, 18, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun `category summary computes totals gaming selected apps and deduplicates distracting usage`() {
        val apps = listOf(
            MeasuredAppUsage("com.instagram.android", "Instagram", 35, "SOCIAL"),
            MeasuredAppUsage("com.google.android.youtube", "YouTube", 50, "ENTERTAINMENT"),
            MeasuredAppUsage("com.supercell.clash", "Clash", 20, "GAMES"),
            MeasuredAppUsage("com.android.chrome", "Chrome", 15, "BROWSER"),
            MeasuredAppUsage("com.example.notes", "Notes", 25, "OTHER")
        )
        // Instagram is both SOCIAL and selected; Chrome is BROWSER and selected
        val blocked = setOf("com.instagram.android", "com.android.chrome")

        val summary = ScreenTimeAnalyticsEngine.computeCategorySummary(apps, blocked)
        assertEquals(145, summary.totalMinutes)
        assertEquals(35, summary.socialMinutes)
        assertEquals(50, summary.entertainmentMinutes)
        assertEquals(20, summary.gamingMinutes)
        assertEquals(50, summary.selectedAppsMinutes) // 35 + 15
        // Unique distracting: Instagram(35) + YouTube(50) + Clash(20) + Chrome(15) = 120 (NO double counting!)
        assertEquals(120, summary.distractingUniqueMinutes)
    }

    @Test
    fun `app usage sorting orders accurately by most used least used and category`() {
        val apps = listOf(
            MeasuredAppUsage("b.notes", "Notes", 10, "OTHER"),
            MeasuredAppUsage("a.yt", "YouTube", 50, "ENTERTAINMENT"),
            MeasuredAppUsage("c.ig", "Instagram", 35, "SOCIAL"),
            MeasuredAppUsage("d.game", "Game", 20, "GAMES"),
            MeasuredAppUsage("e.chrome", "Chrome", 15, "BROWSER")
        )

        val most = ScreenTimeAnalyticsEngine.sortAppUsage(apps, AppUsageSort.MOST_USED)
        assertEquals(listOf("YouTube", "Instagram", "Game", "Chrome", "Notes"), most.map { it.appLabel })

        val least = ScreenTimeAnalyticsEngine.sortAppUsage(apps, AppUsageSort.LEAST_USED)
        assertEquals(listOf("Notes", "Chrome", "Game", "Instagram", "YouTube"), least.map { it.appLabel })

        val byCat = ScreenTimeAnalyticsEngine.sortAppUsage(apps, AppUsageSort.CATEGORY)
        assertEquals(listOf("Instagram", "YouTube", "Game", "Chrome", "Notes"), byCat.map { it.appLabel })
    }

    @Test
    fun `daily comparison computes accurate delta percent and handles missing baseline honestly`() {
        val missing = ScreenTimeAnalyticsEngine.computeDailyComparison(currentMinutes = 90, baselineMinutes = 0, hasBaselineData = false)
        assertFalse(missing.hasBaselineData)
        assertEquals(0, missing.deltaMinutes)
        assertNull(missing.percentChange)

        val down = ScreenTimeAnalyticsEngine.computeDailyComparison(currentMinutes = 60, baselineMinutes = 100, hasBaselineData = true)
        assertTrue(down.hasBaselineData)
        assertEquals(-40, down.deltaMinutes)
        assertEquals(-40, down.percentChange)

        val up = ScreenTimeAnalyticsEngine.computeDailyComparison(currentMinutes = 120, baselineMinutes = 80, hasBaselineData = true)
        assertEquals(40, up.deltaMinutes)
        assertEquals(50, up.percentChange)
    }

    @Test
    fun `study vs distraction never fabricates productive time from app usage`() {
        val now = fixedNowMillis()
        val today = ScreenTimeAnalyticsEngine.dayKeyAt(now, 0)
        val sessions = listOf(
            FocusSessionEntity(subjectName = "Mathematics", dayKey = today, startedAtMillis = now - 3600_000, actualDurationSeconds = 2700),
            FocusSessionEntity(subjectName = "Physics", dayKey = today, startedAtMillis = now - 1800_000, actualDurationSeconds = 1800)
        )
        val apps = listOf(
            MeasuredAppUsage("com.instagram.android", "Instagram", 30, "SOCIAL"),
            MeasuredAppUsage("com.docs.reader", "Docs", 60, "OTHER")
        )

        val denied = ScreenTimeAnalyticsEngine.computeStudyVsDistraction(
            focusSessions = sessions,
            usageApps = apps,
            range = AnalyticsDateRange.TODAY,
            blockedPackageNames = emptySet(),
            hasUsageAccess = false,
            nowMillis = now
        )
        assertFalse(denied.hasUsageAccess)
        assertEquals(75, denied.timerRecordedStudyMinutes)
        assertEquals(75, denied.estimatedProductiveMinutes)
        assertEquals(0, denied.measuredScreenTimeMinutes)
        assertEquals(0, denied.distractingAppMinutes)

        val granted = ScreenTimeAnalyticsEngine.computeStudyVsDistraction(
            focusSessions = sessions,
            usageApps = apps,
            range = AnalyticsDateRange.TODAY,
            blockedPackageNames = emptySet(),
            hasUsageAccess = true,
            nowMillis = now
        )
        assertTrue(granted.hasUsageAccess)
        assertEquals(75, granted.timerRecordedStudyMinutes)
        // Must equal timer-recorded study duration — NOT 75 + 60!
        assertEquals(75, granted.estimatedProductiveMinutes)
        assertEquals(90, granted.measuredScreenTimeMinutes)
        assertEquals(30, granted.distractingAppMinutes)
    }

    @Test
    fun `usage limits compute configured used remaining and over-limit accurately`() {
        val rules = listOf(
            BlockedAppRuleEntity("com.instagram.android", "Instagram", "SOCIAL", dailyLimitMinutes = 30),
            BlockedAppRuleEntity("com.google.android.youtube", "YouTube", "ENTERTAINMENT", dailyLimitMinutes = 60),
            BlockedAppRuleEntity("com.example.no_limit", "Notes", "OTHER", dailyLimitMinutes = 0)
        )
        val todayApps = listOf(
            MeasuredAppUsage("com.instagram.android", "Instagram", 42, "SOCIAL"),
            MeasuredAppUsage("com.google.android.youtube", "YouTube", 25, "ENTERTAINMENT")
        )

        val items = ScreenTimeAnalyticsEngine.computeLimitProgress(rules, todayApps, hasUsageAccess = true)
        assertEquals(2, items.size) // excludes 0-minute limit rule

        val ig = items.first { it.packageName == "com.instagram.android" }
        assertEquals(30, ig.limitMinutes)
        assertEquals(42, ig.usedMinutes)
        assertEquals(0, ig.remainingMinutes)
        assertEquals(12, ig.overByMinutes)
        assertEquals(1f, ig.progress, 0.001f)

        val yt = items.first { it.packageName == "com.google.android.youtube" }
        assertEquals(60, yt.limitMinutes)
        assertEquals(25, yt.usedMinutes)
        assertEquals(35, yt.remainingMinutes)
        assertEquals(0, yt.overByMinutes)
        assertEquals(25f / 60f, yt.progress, 0.001f)
    }

    @Test
    fun `chart series respect today weekly and monthly date filters`() {
        val now = fixedNowMillis()
        val today = ScreenTimeAnalyticsEngine.dayKeyAt(now, 0)
        val threeDaysAgo = ScreenTimeAnalyticsEngine.dayKeyAt(now, 3)
        val twentyDaysAgo = ScreenTimeAnalyticsEngine.dayKeyAt(now, 20)

        val sessions = listOf(
            FocusSessionEntity(subjectName = "Maths", dayKey = today, startedAtMillis = now, actualDurationSeconds = 3600),
            FocusSessionEntity(subjectName = "Physics", dayKey = threeDaysAgo, startedAtMillis = now, actualDurationSeconds = 1800),
            FocusSessionEntity(subjectName = "History", dayKey = twentyDaysAgo, startedAtMillis = now, actualDurationSeconds = 2400)
        )

        assertEquals(60, ScreenTimeAnalyticsEngine.totalFocusMinutesInRange(sessions, AnalyticsDateRange.TODAY, now))
        assertEquals(90, ScreenTimeAnalyticsEngine.totalFocusMinutesInRange(sessions, AnalyticsDateRange.WEEK, now))
        assertEquals(130, ScreenTimeAnalyticsEngine.totalFocusMinutesInRange(sessions, AnalyticsDateRange.MONTH, now))

        assertEquals(24, ScreenTimeAnalyticsEngine.computeStudyTimeSeries(sessions, AnalyticsDateRange.TODAY, now).size)
        assertEquals(7, ScreenTimeAnalyticsEngine.computeStudyTimeSeries(sessions, AnalyticsDateRange.WEEK, now).size)
        assertEquals(30, ScreenTimeAnalyticsEngine.computeStudyTimeSeries(sessions, AnalyticsDateRange.MONTH, now).size)

        val todaySubjects = ScreenTimeAnalyticsEngine.computeSubjectStudyBreakdown(sessions, AnalyticsDateRange.TODAY, now)
        assertEquals(1, todaySubjects.size)
        assertEquals("1h", todaySubjects.first().valueLabel)

        val hourly = ScreenTimeAnalyticsEngine.computeScreenTimeHourlyPoints(listOf(HourlyMeasuredMinutes(14, 25)))
        assertEquals(24, hourly.size)
        assertEquals(25f, hourly[14].value, 0.001f)

        val daily7 = ScreenTimeAnalyticsEngine.computeScreenTimeDailyPoints(
            listOf(DailyMeasuredMinutes(today, "Today", 55)),
            days = 7,
            nowMillis = now
        )
        assertEquals(7, daily7.size)
        assertEquals(55f, daily7.last().value, 0.001f)
    }

    @Test
    fun `insights are generated only from real records and stay empty when data unavailable`() {
        val now = fixedNowMillis()
        val emptyInsights = ScreenTimeAnalyticsEngine.generateInsights(
            focusSessions = emptyList(),
            usageApps = emptyList(),
            todayTotalMinutes = 0,
            yesterdayTotalMinutes = 0,
            hasYesterdayData = false,
            limits = emptyList(),
            range = AnalyticsDateRange.TODAY,
            hasUsageAccess = false,
            nowMillis = now
        )
        assertTrue("No insights should be fabricated without real data", emptyInsights.isEmpty())

        val today = ScreenTimeAnalyticsEngine.dayKeyAt(now, 0)
        val lastWeekDay = ScreenTimeAnalyticsEngine.dayKeyAt(now, 8)
        val sessions = listOf(
            FocusSessionEntity(subjectName = "Mathematics", dayKey = today, startedAtMillis = now, actualDurationSeconds = 5400),
            FocusSessionEntity(subjectName = "Mathematics", dayKey = lastWeekDay, startedAtMillis = now, actualDurationSeconds = 1800)
        )
        val apps = listOf(MeasuredAppUsage("com.instagram.android", "Instagram", 35, "SOCIAL"))
        val limits = ScreenTimeAnalyticsEngine.computeLimitProgress(
            listOf(BlockedAppRuleEntity("com.instagram.android", "Instagram", "SOCIAL", dailyLimitMinutes = 30)),
            apps,
            hasUsageAccess = true
        )
        val insights = ScreenTimeAnalyticsEngine.generateInsights(
            focusSessions = sessions,
            usageApps = apps,
            todayTotalMinutes = 35,
            yesterdayTotalMinutes = 60,
            hasYesterdayData = true,
            limits = limits,
            range = AnalyticsDateRange.TODAY,
            hasUsageAccess = true,
            nowMillis = now
        )
        assertTrue(insights.any { it.message.contains("Instagram") && it.message.contains("35m") })
        assertTrue(insights.any { it.message.contains("Mathematics") && it.message.contains("increased") })
        assertTrue(insights.any { it.id == "daily_down" })
        assertTrue(insights.any { it.id == "limit_over" })
    }
}
