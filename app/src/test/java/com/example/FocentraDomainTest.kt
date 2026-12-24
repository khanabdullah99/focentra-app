package com.example

import com.example.data.local.FocusSessionEntity
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import com.example.domain.FocusCoachEngine
import com.example.domain.TimeUtils
import com.example.ui.screens.HomeDashboardHelpers
import com.example.ui.screens.ScheduleBlockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class FocentraDomainTest {
    @Test
    fun durationFormatting_worksCorrectly() {
        assertEquals("0m", TimeUtils.formatDurationMinutes(0))
        assertEquals("45m", TimeUtils.formatDurationMinutes(45))
        assertEquals("2h", TimeUtils.formatDurationMinutes(120))
        assertEquals("3h 45m", TimeUtils.formatDurationMinutes(225))
        assertEquals("25:00", TimeUtils.formatDurationSecondsClock(1500))
        assertEquals("1:02:05", TimeUtils.formatDurationSecondsClock(3725))
    }

    @Test
    fun streakCalculation_countsConsecutiveDays() {
        val today = TimeUtils.dayKeyForOffset(0)
        val yesterday = TimeUtils.dayKeyForOffset(1)
        val twoDaysAgo = TimeUtils.dayKeyForOffset(2)
        val sessions = listOf(
            FocusSessionEntity(dayKey = today, actualDurationSeconds = 1500),
            FocusSessionEntity(dayKey = yesterday, actualDurationSeconds = 1800),
            FocusSessionEntity(dayKey = twoDaysAgo, actualDurationSeconds = 900)
        )
        val (current, best) = TimeUtils.computeStreaks(sessions, restDaysMask = 0)
        assertEquals(3, current)
        assertEquals(3, best)
    }

    @Test
    fun smartTimetableGenerator_producesNonOverlappingBlocks() {
        val subjects = listOf(
            SubjectEntity(id = 1, name = "Mathematics", priority = 3),
            SubjectEntity(id = 2, name = "Physics", priority = 2)
        )
        val blocks = FocusCoachEngine.generateSmartTimetable(
            subjects = subjects,
            chapters = emptyList(),
            dailyAvailableMinutes = 180,
            sessionMinutes = 45,
            breakMinutes = 10,
            startHour = 17
        )
        assertTrue(blocks.size >= 2)
        assertEquals(0, FocusCoachEngine.detectScheduleConflicts(blocks))
    }

    @Test
    fun conflictDetector_flagsOverlap() {
        val blocks = listOf(
            ScheduleBlockEntity(title = "Math", startHour = 17, startMinute = 0, durationMinutes = 60, dayOfWeek = 0),
            ScheduleBlockEntity(title = "Physics", startHour = 17, startMinute = 30, durationMinutes = 45, dayOfWeek = 0)
        )
        assertEquals(1, FocusCoachEngine.detectScheduleConflicts(blocks))
    }

    @Test
    fun dailyInsight_doesNotInventStatsWhenEmpty() {
        val insight = FocusCoachEngine.generateDailyInsight(
            sessions = emptyList(),
            distractions = emptyList(),
            tasks = emptyList(),
            prefs = UserPreferences()
        )
        assertTrue(insight.contains("first focus session"))
    }

    @Test
    fun timeOfDayFormatting_handlesAmPmAndMidnight() {
        assertEquals("12 : 00 am", TimeUtils.formatTimeOfDay(0, 0))
        assertEquals("12 : 30 pm", TimeUtils.formatTimeOfDay(12, 30))
        assertEquals("05 : 05 pm", TimeUtils.formatTimeOfDay(17, 5))
        assertEquals("11 : 59 pm", TimeUtils.formatTimeOfDay(23, 59))
    }

    @Test
    fun streakCalculation_breaksOnMissedNonRestDay() {
        val today = TimeUtils.dayKeyForOffset(0)
        val threeDaysAgo = TimeUtils.dayKeyForOffset(3)
        val sessions = listOf(
            FocusSessionEntity(dayKey = today, actualDurationSeconds = 1500),
            FocusSessionEntity(dayKey = threeDaysAgo, actualDurationSeconds = 1800)
        )
        val (current, best) = TimeUtils.computeStreaks(sessions, restDaysMask = 0)
        assertEquals(1, current)
        assertEquals(1, best)
    }

    @Test
    fun coachEngine_respondsWithoutApiUsingLocalData() {
        val reply = FocusCoachEngine.respondToPrompt(
            userQuery = "What should I study today?",
            subjects = listOf(SubjectEntity(id = 1, name = "Biology", priority = 3)),
            chapters = emptyList(),
            tasks = emptyList(),
            sessions = emptyList(),
            schedule = emptyList(),
            exams = emptyList(),
            prefs = UserPreferences(dailyGoalMinutes = 120)
        )
        assertTrue(reply.isNotBlank())
    }

    @Test
    fun classifyTodaySchedule_identifiesAllStatusesAndSorts() {
        val today = "2026-12-21"
        val blocks = listOf(
            ScheduleBlockEntity(id = 1, title = "Late", startHour = 19, startMinute = 0, durationMinutes = 60, dayOfWeek = 0),
            ScheduleBlockEntity(id = 2, title = "Done Morning", startHour = 8, startMinute = 0, durationMinutes = 60, dayOfWeek = 0, lastCompletedDayKey = today),
            ScheduleBlockEntity(id = 3, title = "Missed Noon", startHour = 12, startMinute = 0, durationMinutes = 45, dayOfWeek = 0),
            ScheduleBlockEntity(id = 4, title = "Now", startHour = 15, startMinute = 0, durationMinutes = 60, dayOfWeek = 1),
            ScheduleBlockEntity(id = 5, title = "Other Day", startHour = 10, startMinute = 0, durationMinutes = 60, dayOfWeek = 3)
        )
        // 15:30 local -> 930 minutes
        val result = HomeDashboardHelpers.classifyTodaySchedule(blocks, todayDayOfWeek1To7 = 1, todayKey = today, currentMinuteOfDay = 930)
        assertEquals(4, result.size)
        assertEquals("Done Morning", result[0].block.title)
        assertEquals(ScheduleBlockStatus.COMPLETED, result[0].status)
        assertEquals("Missed Noon", result[1].block.title)
        assertEquals(ScheduleBlockStatus.MISSED, result[1].status)
        assertEquals("Now", result[2].block.title)
        assertEquals(ScheduleBlockStatus.CURRENT, result[2].status)
        assertEquals("Late", result[3].block.title)
        assertEquals(ScheduleBlockStatus.UPCOMING, result[3].status)
    }

    @Test
    fun buildWeekSummary_switchesWeeksAndProtectsRestDays() {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        // Wednesday Dec 23, 2026 -> Sun Dec 20..Sat Dec 26
        val wed = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 23, 12, 0, 0) }
        val thisMon = fmt.format(Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 21, 12, 0, 0) }.time)
        val thisWed = fmt.format(wed.time)
        val lastTue = fmt.format(Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 15, 12, 0, 0) }.time)

        val sessions = listOf(
            FocusSessionEntity(dayKey = thisMon, actualDurationSeconds = 3600), // 60m
            FocusSessionEntity(dayKey = thisWed, actualDurationSeconds = 1800), // 30m
            FocusSessionEntity(dayKey = lastTue, actualDurationSeconds = 5400)  // 90m
        )
        // Tuesday (bit 1) + Sunday (bit 6) are planned rest days
        val restMask = (1 shl 1) or (1 shl 6)

        val thisWeek = HomeDashboardHelpers.buildWeekSummary(sessions, restMask, weekOffset = 0, nowMillis = wed.timeInMillis)
        assertEquals(90, thisWeek.totalMinutes)
        assertEquals(2, thisWeek.activeDaysCount)
        // Tracked days Sun(rest), Mon(studied), Tue(rest), Wed(studied) => 2/2 = 100%
        assertEquals(100, thisWeek.consistencyPercent)
        assertEquals("1h", thisWeek.points[1].valueLabel)
        assertEquals("30m", thisWeek.points[3].valueLabel)
        assertEquals("Rest", thisWeek.points[0].valueLabel)

        val lastWeek = HomeDashboardHelpers.buildWeekSummary(sessions, restMask, weekOffset = 1, nowMillis = wed.timeInMillis)
        assertEquals(90, lastWeek.totalMinutes)
        assertEquals(1, lastWeek.activeDaysCount)
        assertEquals("1.5h", lastWeek.points[2].valueLabel)
    }
}
