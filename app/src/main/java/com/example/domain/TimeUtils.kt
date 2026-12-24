package com.example.domain

import com.example.data.local.FocusSessionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object TimeUtils {
    private val dayKeyFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }
    private val displayDateFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("EEEE, d MMM", Locale.getDefault())
    }
    private val shortDateFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
    }

    fun todayKey(): String = dayKeyFormat.get()!!.format(Date())

    fun dayKeyForOffset(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return dayKeyFormat.get()!!.format(cal.time)
    }

    fun dayKeyForMillis(millis: Long): String = dayKeyFormat.get()!!.format(Date(millis))

    fun todayDisplayDate(): String = displayDateFormat.get()!!.format(Date())

    fun formatDate(millis: Long): String = shortDateFormat.get()!!.format(Date(millis))

    fun currentDayOfWeekBitIndex(): Int {
        // Mon=0..Sun=6
        val cal = Calendar.getInstance()
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun currentDayOfWeek1To7(): Int = currentDayOfWeekBitIndex() + 1

    fun greetingForHour(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..21 -> "Good Evening"
            else -> "Late Night Focus"
        }
    }

    fun formatDurationMinutes(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatDurationSecondsClock(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun formatTimeOfDay(hour: Int, minute: Int): String {
        val amPm = if (hour >= 12) "pm" else "am"
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.US, "%02d : %02d %s", h12, minute, amPm)
    }

    fun daysUntil(futureMillis: Long): Long {
        val diff = futureMillis - System.currentTimeMillis()
        return if (diff <= 0L) 0L else TimeUnit.MILLISECONDS.toDays(diff) + 1
    }

    fun slotTypeForHour(hour: Int): String = when (hour) {
        in 4..11 -> "MORNING"
        in 12..16 -> "AFTERNOON"
        in 17..20 -> "EVENING"
        else -> "NIGHT"
    }

    fun computeStreaks(
        sessions: List<FocusSessionEntity>,
        restDaysMask: Int
    ): Pair<Int, Int> {
        val activeDays = sessions
            .filter { it.actualDurationSeconds >= 60 }
            .map { it.dayKey.ifBlank { dayKeyForMillis(it.startedAtMillis) } }
            .toSet()

        if (activeDays.isEmpty()) return 0 to 0

        // Current streak (skipping planned rest days gracefully)
        var currentStreak = 0
        val cal = Calendar.getInstance()
        for (offset in 0..365) {
            val key = dayKeyFormat.get()!!.format(cal.time)
            val bitIdx = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }
            val isRestDay = ((restDaysMask shr bitIdx) and 1) == 1
            if (activeDays.contains(key)) {
                currentStreak++
            } else if (offset == 0 || isRestDay) {
                // Today not completed yet or planned rest day: keep streak intact
            } else {
                break
            }
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        // Best streak
        val sortedDays = activeDays.sorted()
        var best = 0
        var run = 0
        var prevDate: Date? = null
        for (key in sortedDays) {
            val d = runCatching { dayKeyFormat.get()!!.parse(key) }.getOrNull() ?: continue
            if (prevDate == null) {
                run = 1
            } else {
                val gapDays = TimeUnit.MILLISECONDS.toDays(d.time - prevDate.time)
                run = if (gapDays <= 1L) run + 1 else 1
            }
            if (run > best) best = run
            prevDate = d
        }
        return currentStreak to maxOf(best, currentStreak)
    }

    fun xpLevelInfo(totalXp: Int): LevelInfo {
        val levels = listOf(
            0 to "Beginner",
            250 to "Focus Explorer",
            750 to "Consistent Learner",
            1800 to "Deep Work Master",
            3500 to "Study Champion",
            6000 to "Focus Legend"
        )
        var idx = 0
        for (i in levels.indices) {
            if (totalXp >= levels[i].first) idx = i
        }
        val currentMin = levels[idx].first
        val nextMin = levels.getOrNull(idx + 1)?.first ?: (currentMin + 2500)
        val progress = ((totalXp - currentMin).toFloat() / (nextMin - currentMin).coerceAtLeast(1)).coerceIn(0f, 1f)
        return LevelInfo(
            levelNumber = idx + 1,
            title = levels[idx].second,
            currentXp = totalXp,
            nextLevelXp = nextMin,
            progressToNext = progress
        )
    }

    fun dayLetterForOffsetFromSunday(index: Int): String =
        listOf("S", "M", "T", "W", "T", "F", "S")[index.coerceIn(0, 6)]

    fun currentWeekDayKeysSunToSat(): List<Pair<String, String>> {
        val cal = Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
        cal.add(Calendar.DAY_OF_YEAR, -(dow - 1))
        val labels = listOf("S", "M", "T", "W", "T", "F", "S")
        return (0..6).map { i ->
            val key = dayKeyFormat.get()!!.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, 1)
            labels[i] to key
        }
    }
}

data class LevelInfo(
    val levelNumber: Int,
    val title: String,
    val currentXp: Int,
    val nextLevelXp: Int,
    val progressToNext: Float
)
