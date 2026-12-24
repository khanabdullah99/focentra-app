package com.example.ui.screens

import com.example.data.local.FocusSessionEntity
import com.example.data.local.ScheduleBlockEntity
import com.example.domain.TimeUtils
import com.example.ui.components.BarChartPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class ScheduleBlockStatus {
    COMPLETED,
    CURRENT,
    UPCOMING,
    MISSED
}

data class ClassifiedScheduleBlock(
    val block: ScheduleBlockEntity,
    val status: ScheduleBlockStatus
)

data class WeekSummary(
    val rangeLabel: String,
    val points: List<BarChartPoint>,
    val totalMinutes: Int,
    val activeDaysCount: Int,
    val consistencyPercent: Int,
    val trackedDaysCount: Int,
    val dayStatuses: List<WeekDayStatus>
)

data class WeekDayStatus(
    val label: String,
    val dayKey: String,
    val minutes: Int,
    val isToday: Boolean,
    val isFuture: Boolean,
    val isRestDay: Boolean
)

object HomeDashboardHelpers {

    private val rangeFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("d MMM", Locale.getDefault())
    }
    private val keyFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    /**
     * Classifies today's schedule blocks into COMPLETED, CURRENT, UPCOMING, or MISSED
     * using real local wall-clock minutes and actual completion keys.
     */
    fun classifyTodaySchedule(
        blocks: List<ScheduleBlockEntity>,
        todayDayOfWeek1To7: Int,
        todayKey: String,
        currentMinuteOfDay: Int
    ): List<ClassifiedScheduleBlock> {
        return blocks
            .filter { it.dayOfWeek == 0 || it.dayOfWeek == todayDayOfWeek1To7 }
            .sortedBy { it.startHour * 60 + it.startMinute }
            .map { block ->
                val isCompleted = block.lastCompletedDayKey == todayKey
                val startMin = block.startHour * 60 + block.startMinute
                val endMin = startMin + block.durationMinutes.coerceAtLeast(1)
                val status = when {
                    isCompleted -> ScheduleBlockStatus.COMPLETED
                    currentMinuteOfDay in startMin until endMin -> ScheduleBlockStatus.CURRENT
                    startMin > currentMinuteOfDay -> ScheduleBlockStatus.UPCOMING
                    else -> ScheduleBlockStatus.MISSED
                }
                ClassifiedScheduleBlock(block = block, status = status)
            }
    }

    /**
     * Builds a 7-day summary (Sun..Sat) for either the current week (weekOffset = 0)
     * or the previous week (weekOffset = 1), strictly computed from real Room sessions
     * and respecting planned rest days in [restDaysMask] (Mon=bit0..Sun=bit6).
     */
    fun buildWeekSummary(
        sessions: List<FocusSessionEntity>,
        restDaysMask: Int,
        weekOffset: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): WeekSummary {
        val todayCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayKey = keyFormat.get()!!.format(todayCal.time)

        val minutesByDay = mutableMapOf<String, Int>()
        sessions.forEach { session ->
            val key = session.dayKey.ifBlank { TimeUtils.dayKeyForMillis(session.startedAtMillis) }
            val addSec = session.actualDurationSeconds.coerceAtLeast(0)
            minutesByDay[key] = (minutesByDay[key] ?: 0) + addSec
        }

        val startCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            val dow = get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
            add(Calendar.DAY_OF_YEAR, -(dow - 1) - (weekOffset * 7))
        }
        val firstDate = startCal.time
        val labels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val shortLabels = listOf("S", "M", "T", "W", "T", "F", "S")

        val dayStatuses = mutableListOf<WeekDayStatus>()
        val points = mutableListOf<BarChartPoint>()
        var totalSeconds = 0
        var activeDays = 0
        var trackedDays = 0
        var consistentDays = 0

        for (i in 0..6) {
            val key = keyFormat.get()!!.format(startCal.time)
            val secs = minutesByDay[key] ?: 0
            val mins = secs / 60
            val isToday = key == todayKey
            val isFuture = weekOffset == 0 && key > todayKey
            val bitIdx = when (startCal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }
            val isRestDay = ((restDaysMask shr bitIdx) and 1) == 1

            totalSeconds += secs
            if (secs >= 60) activeDays++

            if (!isFuture && !isRestDay) {
                trackedDays++
                if (secs >= 60) consistentDays++
            }

            val hours = mins / 60f
            val valueLabel = when {
                mins <= 0 && isRestDay -> "Rest"
                mins <= 0 -> "0h"
                mins < 60 -> "${mins}m"
                mins % 60 == 0 -> "${mins / 60}h"
                else -> String.format(Locale.US, "%.1fh", hours)
            }

            points += BarChartPoint(
                label = labels[i],
                value = mins.toFloat(),
                valueLabel = valueLabel
            )
            dayStatuses += WeekDayStatus(
                label = shortLabels[i],
                dayKey = key,
                minutes = mins,
                isToday = isToday,
                isFuture = isFuture,
                isRestDay = isRestDay
            )
            if (i < 6) {
                startCal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val lastDate = startCal.time
        val fmt = rangeFormat.get()!!
        val rangeLabel = "${fmt.format(firstDate)} – ${fmt.format(lastDate)}"
        val consistencyPct = if (trackedDays > 0) {
            ((consistentDays.toFloat() / trackedDays) * 100f).toInt().coerceIn(0, 100)
        } else {
            0
        }

        return WeekSummary(
            rangeLabel = rangeLabel,
            points = points,
            totalMinutes = totalSeconds / 60,
            activeDaysCount = activeDays,
            consistencyPercent = consistencyPct,
            trackedDaysCount = trackedDays,
            dayStatuses = dayStatuses
        )
    }

    fun formatHourLabel(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        return when {
            safe == 0 -> "0h"
            safe < 60 -> "${safe}m"
            safe % 60 == 0 -> "${safe / 60}h"
            else -> "${safe / 60}h ${safe % 60}m"
        }
    }

    fun currentMinuteOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }
}
