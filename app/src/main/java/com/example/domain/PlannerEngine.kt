package com.example.domain

import com.example.data.local.ChapterEntity
import com.example.data.local.ExamProfileEntity
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

data class TimeWindow(
    val startMinutes: Int, // 0..1439
    val endMinutes: Int    // 1..1440 (can be > startMinutes)
) {
    val durationMinutes: Int get() = (endMinutes - startMinutes).coerceAtLeast(0)
    fun overlaps(otherStart: Int, otherEnd: Int): Boolean = startMinutes < otherEnd && otherStart < endMinutes
}

data class AlternativeTimeSlot(
    val dateKey: String,
    val startHour: Int,
    val startMinute: Int,
    val durationMinutes: Int
)

data class PlannerConflict(
    val blockA: ScheduleBlockEntity,
    val blockB: ScheduleBlockEntity,
    val dateKey: String,
    val overlapMinutes: Int
)

data class ScheduledOccurrence(
    val dateKey: String,
    val block: ScheduleBlockEntity,
    val isCompleted: Boolean,
    val isMissed: Boolean,
    val isUpcomingNow: Boolean,
    val isInProgress: Boolean
)

data class MonthCalendarDay(
    val dateKey: String,
    val dayOfMonth: Int,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isRestDay: Boolean,
    val sessionCount: Int,
    val completedCount: Int,
    val hasHighPriority: Boolean
)

data class PlannerGeneratorConfig(
    val dailyAvailableMinutes: Int = 180,
    val preferredStartHour: Int = 16,
    val preferredStartMinute: Int = 0,
    val schoolWindow: TimeWindow? = TimeWindow(8 * 60, 14 * 60 + 30),
    val coachingWindow: TimeWindow? = null,
    val sleepStartHour: Int = 22,
    val sleepStartMinute: Int = 30,
    val wakeUpHour: Int = 6,
    val wakeUpMinute: Int = 30,
    val maxContinuousMinutes: Int = 50,
    val breakMinutes: Int = 10,
    val flexBufferPercent: Int = 15,
    val restDaysMask: Int = 0b1000000, // bit0=Mon .. bit6=Sun
    val includeRevision: Boolean = true,
    val includePractice: Boolean = true,
    val spreadAcrossWeek: Boolean = true
)

data class GeneratedTimetableSummary(
    val blocks: List<ScheduleBlockEntity>,
    val totalWeeklyStudyMinutes: Int,
    val totalBreakMinutes: Int,
    val flexBufferMinutesPerDay: Int,
    val revisionSessionsCount: Int,
    val practiceSessionsCount: Int,
    val prioritizedSubjects: List<String>,
    val nearestExamDays: Long?
)

/**
 * 100% offline, deterministic timetable & scheduling engine for Focentra SmartPlan.
 */
object PlannerEngine {

    private val dayKeyFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }
    private val monthTitleFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    }
    private val fullDateFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
    }
    private val shortDayFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("EEE", Locale.getDefault())
    }

    // --- Date Utilities ---

    fun todayKey(nowMillis: Long = System.currentTimeMillis()): String =
        dayKeyFmt.get()!!.format(Calendar.getInstance().apply { timeInMillis = nowMillis }.time)

    fun parseDateKeyToCalendar(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        val parsed = runCatching { dayKeyFmt.get()!!.parse(dateKey) }.getOrNull()
        if (parsed != null) cal.time = parsed
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun dayOfWeek1To7(dateKey: String): Int {
        val cal = parseDateKeyToCalendar(dateKey)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    fun dayBitIndex(dateKey: String): Int = (dayOfWeek1To7(dateKey) - 1).coerceIn(0, 6)

    fun isRestDay(dateKey: String, restDaysMask: Int): Boolean =
        ((restDaysMask shr dayBitIndex(dateKey)) and 1) == 1

    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        val cal = parseDateKeyToCalendar(dateKey)
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return dayKeyFmt.get()!!.format(cal.time)
    }

    fun shiftMonth(dateKey: String, deltaMonths: Int): String {
        val cal = parseDateKeyToCalendar(dateKey)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, deltaMonths)
        return dayKeyFmt.get()!!.format(cal.time)
    }

    fun startOfWeekDateKey(dateKey: String): String {
        val cal = parseDateKeyToCalendar(dateKey)
        val dow1To7 = dayOfWeek1To7(dateKey)
        cal.add(Calendar.DAY_OF_YEAR, -(dow1To7 - 1))
        return dayKeyFmt.get()!!.format(cal.time)
    }

    fun weekDateKeys(anchorDateKey: String): List<String> {
        val monday = startOfWeekDateKey(anchorDateKey)
        return (0..6).map { shiftDateKey(monday, it) }
    }

    fun formatMonthTitle(dateKey: String): String =
        monthTitleFmt.get()!!.format(parseDateKeyToCalendar(dateKey).time)

    fun formatDayHeader(dateKey: String, nowMillis: Long = System.currentTimeMillis()): String {
        val today = todayKey(nowMillis)
        val tomorrow = shiftDateKey(today, 1)
        val yesterday = shiftDateKey(today, -1)
        val formatted = fullDateFmt.get()!!.format(parseDateKeyToCalendar(dateKey).time)
        return when (dateKey) {
            today -> "Today • $formatted"
            tomorrow -> "Tomorrow • $formatted"
            yesterday -> "Yesterday • $formatted"
            else -> formatted
        }
    }

    fun shortDayLabel(dateKey: String): String =
        shortDayFmt.get()!!.format(parseDateKeyToCalendar(dateKey).time)

    fun dayNumberOfMonth(dateKey: String): Int =
        parseDateKeyToCalendar(dateKey).get(Calendar.DAY_OF_MONTH)

    fun dayKeyToEpochMillis(dateKey: String): Long = parseDateKeyToCalendar(dateKey).timeInMillis

    fun daysBetween(fromKey: String, toKey: String): Int {
        val a = dayKeyToEpochMillis(fromKey)
        val b = dayKeyToEpochMillis(toKey)
        return TimeUnit.MILLISECONDS.toDays(b - a).toInt()
    }

    fun formatEndTime(startHour: Int, startMinute: Int, durationMinutes: Int): String {
        val endTotal = (startHour * 60 + startMinute + durationMinutes) % (24 * 60)
        return TimeUtils.formatTimeOfDay(endTotal / 60, endTotal % 60)
    }

    fun formatRange(block: ScheduleBlockEntity): String {
        val start = TimeUtils.formatTimeOfDay(block.startHour, block.startMinute)
        val end = formatEndTime(block.startHour, block.startMinute, block.durationMinutes)
        return "$start – $end"
    }

    fun repeatRuleLabel(block: ScheduleBlockEntity): String = when (block.repeatRule) {
        "ONCE" -> "Once"
        "WEEKDAYS" -> "Mon–Fri"
        "WEEKLY" -> "Weekly"
        "CUSTOM" -> {
            val labels = listOf("M", "T", "W", "T", "F", "S", "S")
            val active = labels.filterIndexed { idx, _ -> ((block.repeatDaysMask shr idx) and 1) == 1 }
            if (active.size == 7) "Daily" else active.joinToString(" ")
        }
        else -> "Daily"
    }

    // --- Completion & Skip History ---

    private fun parseKeySet(raw: String): MutableSet<String> =
        raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()

    fun isCompletedOn(block: ScheduleBlockEntity, dateKey: String): Boolean {
        if (block.lastCompletedDayKey == dateKey) return true
        return dateKey in parseKeySet(block.completedDayKeys)
    }

    fun isSkippedOn(block: ScheduleBlockEntity, dateKey: String): Boolean =
        dateKey in parseKeySet(block.skippedDayKeys)

    fun toggleCompletedOn(block: ScheduleBlockEntity, dateKey: String): ScheduleBlockEntity {
        val set = parseKeySet(block.completedDayKeys)
        if (block.lastCompletedDayKey.isNotBlank()) set.add(block.lastCompletedDayKey)
        val wasDone = dateKey in set
        if (wasDone) {
            set.remove(dateKey)
        } else {
            set.add(dateKey)
        }
        val latest = set.maxOrNull() ?: ""
        return block.copy(
            lastCompletedDayKey = latest,
            completedDayKeys = set.sorted().takeLast(60).joinToString(",")
        )
    }

    fun markSkippedOn(block: ScheduleBlockEntity, dateKey: String): ScheduleBlockEntity {
        val set = parseKeySet(block.skippedDayKeys)
        set.add(dateKey)
        return block.copy(skippedDayKeys = set.sorted().takeLast(60).joinToString(","))
    }

    // --- Recurrence Expansion ---

    fun occursOnDate(block: ScheduleBlockEntity, dateKey: String): Boolean {
        if (isSkippedOn(block, dateKey)) return false
        val dow1To7 = dayOfWeek1To7(dateKey)
        val bitIdx = dow1To7 - 1
        return when (block.repeatRule) {
            "ONCE" -> block.scheduledDateKey == dateKey
            "DAILY" -> {
                if (block.scheduledDateKey.isNotBlank() && dateKey < block.scheduledDateKey) false
                else true
            }
            "WEEKDAYS" -> {
                if (block.scheduledDateKey.isNotBlank() && dateKey < block.scheduledDateKey) false
                else dow1To7 in 1..5
            }
            "WEEKLY" -> {
                val targetDow = when {
                    block.dayOfWeek in 1..7 -> block.dayOfWeek
                    block.scheduledDateKey.isNotBlank() -> dayOfWeek1To7(block.scheduledDateKey)
                    else -> 1
                }
                if (block.scheduledDateKey.isNotBlank() && dateKey < block.scheduledDateKey) false
                else dow1To7 == targetDow
            }
            "CUSTOM" -> {
                if (block.scheduledDateKey.isNotBlank() && dateKey < block.scheduledDateKey) false
                else ((block.repeatDaysMask shr bitIdx) and 1) == 1
            }
            else -> block.dayOfWeek == 0 || block.dayOfWeek == dow1To7
        }
    }

    fun blocksForDate(allBlocks: List<ScheduleBlockEntity>, dateKey: String): List<ScheduleBlockEntity> {
        return allBlocks
            .filter { occursOnDate(it, dateKey) }
            .sortedWith(compareBy({ it.startHour * 60 + it.startMinute }, { -priorityRank(it.priority) }))
    }

    fun occurrencesForDate(
        allBlocks: List<ScheduleBlockEntity>,
        dateKey: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduledOccurrence> {
        val today = todayKey(nowMillis)
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMin = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)

        return blocksForDate(allBlocks, dateKey).map { block ->
            val startMin = block.startHour * 60 + block.startMinute
            val endMin = startMin + block.durationMinutes
            val done = isCompletedOn(block, dateKey)
            val isPastDay = dateKey < today
            val isToday = dateKey == today
            val missed = !done && (isPastDay || (isToday && endMin < nowMin))
            val inProgress = !done && isToday && nowMin in startMin until endMin
            val upcomingNow = !done && isToday && startMin >= nowMin && startMin - nowMin <= 60
            ScheduledOccurrence(
                dateKey = dateKey,
                block = block,
                isCompleted = done,
                isMissed = missed,
                isUpcomingNow = upcomingNow,
                isInProgress = inProgress
            )
        }
    }

    fun monthCalendarDays(
        anchorDateKey: String,
        allBlocks: List<ScheduleBlockEntity>,
        restDaysMask: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MonthCalendarDay> {
        val today = todayKey(nowMillis)
        val cal = parseDateKeyToCalendar(anchorDateKey)
        val targetMonth = cal.get(Calendar.MONTH)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val firstDow1To7 = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
        cal.add(Calendar.DAY_OF_YEAR, -(firstDow1To7 - 1))

        val days = mutableListOf<MonthCalendarDay>()
        repeat(42) {
            val key = dayKeyFmt.get()!!.format(cal.time)
            val matching = blocksForDate(allBlocks, key)
            days += MonthCalendarDay(
                dateKey = key,
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                isCurrentMonth = cal.get(Calendar.MONTH) == targetMonth,
                isToday = key == today,
                isRestDay = isRestDay(key, restDaysMask),
                sessionCount = matching.size,
                completedCount = matching.count { isCompletedOn(it, key) },
                hasHighPriority = matching.any { it.priority == "HIGH" && !isCompletedOn(it, key) }
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return days
    }

    fun upcomingOccurrences(
        allBlocks: List<ScheduleBlockEntity>,
        daysAhead: Int = 14,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduledOccurrence> {
        val today = todayKey(nowMillis)
        val out = mutableListOf<ScheduledOccurrence>()
        for (offset in 0 until daysAhead.coerceIn(1, 60)) {
            val key = shiftDateKey(today, offset)
            val list = occurrencesForDate(allBlocks, key, nowMillis)
                .filter { !it.isCompleted && !it.isMissed }
            out += list
        }
        return out
    }

    fun missedRecoveryQueue(
        allBlocks: List<ScheduleBlockEntity>,
        lookbackDays: Int = 7,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduledOccurrence> {
        val today = todayKey(nowMillis)
        val out = mutableListOf<ScheduledOccurrence>()
        for (offset in 0 until lookbackDays.coerceIn(1, 14)) {
            val key = shiftDateKey(today, -offset)
            val missed = occurrencesForDate(allBlocks, key, nowMillis)
                .filter { it.isMissed }
            out += missed
        }
        return out.sortedWith(compareByDescending<ScheduledOccurrence> { it.dateKey }.thenBy { it.block.startHour * 60 + it.block.startMinute })
    }

    // --- Conflict Detection & Alternative Slots ---

    fun findConflictsOnDate(
        allBlocks: List<ScheduleBlockEntity>,
        dateKey: String
    ): List<PlannerConflict> {
        val dayBlocks = blocksForDate(allBlocks, dateKey)
        val conflicts = mutableListOf<PlannerConflict>()
        for (i in 0 until dayBlocks.size) {
            val a = dayBlocks[i]
            val aStart = a.startHour * 60 + a.startMinute
            val aEnd = aStart + a.durationMinutes
            for (j in i + 1 until dayBlocks.size) {
                val b = dayBlocks[j]
                val bStart = b.startHour * 60 + b.startMinute
                val bEnd = bStart + b.durationMinutes
                if (aStart < bEnd && bStart < aEnd) {
                    val overlap = minOf(aEnd, bEnd) - maxOf(aStart, bStart)
                    conflicts += PlannerConflict(a, b, dateKey, overlap)
                }
            }
        }
        return conflicts
    }

    fun countConflictsInWeek(
        allBlocks: List<ScheduleBlockEntity>,
        anchorDateKey: String = todayKey()
    ): Int {
        return weekDateKeys(anchorDateKey).sumOf { findConflictsOnDate(allBlocks, it).size }
    }

    fun findConflictsForCandidate(
        existingBlocks: List<ScheduleBlockEntity>,
        candidate: ScheduleBlockEntity,
        anchorDateKey: String,
        checkDays: Int = 7
    ): List<PlannerConflict> {
        val conflicts = mutableListOf<PlannerConflict>()
        val candStart = candidate.startHour * 60 + candidate.startMinute
        val candEnd = candStart + candidate.durationMinutes
        val daysToCheck = if (candidate.repeatRule == "ONCE" && candidate.scheduledDateKey.isNotBlank()) {
            listOf(candidate.scheduledDateKey)
        } else {
            (0 until checkDays.coerceIn(1, 14)).map { shiftDateKey(anchorDateKey, it) }
        }
        for (dateKey in daysToCheck) {
            if (!occursOnDate(candidate, dateKey)) continue
            for (other in existingBlocks) {
                if (candidate.id != 0L && other.id == candidate.id) continue
                if (!occursOnDate(other, dateKey)) continue
                val oStart = other.startHour * 60 + other.startMinute
                val oEnd = oStart + other.durationMinutes
                if (candStart < oEnd && oStart < candEnd) {
                    val overlap = minOf(candEnd, oEnd) - maxOf(candStart, oStart)
                    conflicts += PlannerConflict(candidate, other, dateKey, overlap)
                }
            }
        }
        return conflicts
    }

    fun suggestAlternativeSlots(
        existingBlocks: List<ScheduleBlockEntity>,
        dateKey: String,
        durationMinutes: Int,
        preferredStartMinutes: Int,
        unavailableWindows: List<TimeWindow> = emptyList(),
        excludeBlockId: Long = 0L,
        maxSuggestions: Int = 4
    ): List<AlternativeTimeSlot> {
        val dur = durationMinutes.coerceIn(15, 240)
        val dayOccupied = existingBlocks
            .filter { (excludeBlockId == 0L || it.id != excludeBlockId) && occursOnDate(it, dateKey) }
            .map { TimeWindow(it.startHour * 60 + it.startMinute, it.startHour * 60 + it.startMinute + it.durationMinutes) }
        val busy = (dayOccupied + unavailableWindows).sortedBy { it.startMinutes }

        val minDayStart = 6 * 60
        val maxDayEnd = 23 * 60
        val step = 15

        val candidates = mutableListOf<AlternativeTimeSlot>()
        var m = minDayStart
        while (m + dur <= maxDayEnd) {
            val end = m + dur
            val overlaps = busy.any { it.overlaps(m, end) }
            if (!overlaps) {
                candidates += AlternativeTimeSlot(dateKey, m / 60, m % 60, dur)
            }
            m += step
        }

        // Prioritize slots closest to preferred start time while spreading them out by at least 30m
        val sorted = candidates.sortedBy { kotlin.math.abs((it.startHour * 60 + it.startMinute) - preferredStartMinutes) }
        val picked = mutableListOf<AlternativeTimeSlot>()
        for (slot in sorted) {
            val slotMin = slot.startHour * 60 + slot.startMinute
            if (picked.none { kotlin.math.abs((it.startHour * 60 + it.startMinute) - slotMin) < 30 }) {
                picked += slot
            }
            if (picked.size >= maxSuggestions) break
        }
        return picked.sortedBy { it.startHour * 60 + it.startMinute }
    }

    // --- Time Window Parsing ---

    fun parseTimeWindow(raw: String): TimeWindow? {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.equals("None", ignoreCase = true) || clean.equals("No coaching", ignoreCase = true)) {
            return null
        }
        val parts = clean.split("-", "–", "to").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size != 2) return null
        val start = parseSingleTimeMinutes(parts[0]) ?: return null
        val end = parseSingleTimeMinutes(parts[1]) ?: return null
        return if (end > start) TimeWindow(start, end) else null
    }

    fun parseSingleTimeMinutes(raw: String): Int? {
        val upper = raw.trim().uppercase(Locale.US)
        val isPm = upper.contains("PM")
        val isAm = upper.contains("AM")
        val numeric = upper.replace("AM", "").replace("PM", "").trim()
        val hm = numeric.split(":").map { it.trim() }
        var hour = hm.getOrNull(0)?.toIntOrNull() ?: return null
        val min = hm.getOrNull(1)?.toIntOrNull() ?: 0
        if (min !in 0..59) return null
        if (isPm && hour in 1..11) hour += 12
        if (isAm && hour == 12) hour = 0
        if (hour !in 0..23) return null
        return hour * 60 + min
    }

    fun formatWindowMinutes(window: TimeWindow?): String {
        if (window == null) return "None"
        return "${TimeUtils.formatTimeOfDay(window.startMinutes / 60, window.startMinutes % 60)} – ${TimeUtils.formatTimeOfDay(window.endMinutes / 60, window.endMinutes % 60)}"
    }

    // --- Smart Offline Rule-Based Weekly Timetable Generator ---

    fun generateWeeklyTimetable(
        subjects: List<SubjectEntity>,
        chapters: List<ChapterEntity>,
        tasks: List<StudyTaskEntity> = emptyList(),
        exams: List<ExamProfileEntity> = emptyList(),
        config: PlannerGeneratorConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): GeneratedTimetableSummary {
        val nearestExamDays = exams
            .filter { it.examDateMillis > nowMillis }
            .minOfOrNull { TimeUtils.daysUntil(it.examDateMillis) }

        // Exam urgency boosts revision & practice share when an exam is within 30 days
        val examUrgencyBonus = when {
            nearestExamDays != null && nearestExamDays <= 14L -> 12
            nearestExamDays != null && nearestExamDays <= 30L -> 6
            else -> 0
        }

        val effectiveSubjects = if (subjects.isNotEmpty()) {
            subjects.sortedByDescending { sub ->
                val pendingCh = chapters.filter { it.subjectId == sub.id && !StudyProgressCalculator.isChapterCompleted(it) }
                val hardPending = pendingCh.count { it.difficulty == 3 }
                val highPriorityCh = pendingCh.count { it.priority == 3 }
                val workloadHours = pendingCh.sumOf { (it.estimatedMinutes - it.actualMinutes).coerceAtLeast(15) } / 60
                val overdueTasks = tasks.count {
                    (it.subjectId == sub.id || it.subjectName.equals(sub.name, ignoreCase = true)) &&
                        StudyProgressCalculator.isTaskOverdue(it, nowMillis)
                }
                sub.priority * 15 + hardPending * 8 + highPriorityCh * 6 + overdueTasks * 10 + workloadHours.coerceAtMost(20) + examUrgencyBonus
            }
        } else {
            listOf(
                SubjectEntity(id = -1L, name = "Mathematics", priority = 3),
                SubjectEntity(id = -2L, name = "Physics", priority = 3),
                SubjectEntity(id = -3L, name = "Chemistry", priority = 2),
                SubjectEntity(id = -4L, name = "Revision & PYQs", priority = 2)
            )
        }

        // Build pending chapter rotation queue per subject (hardest & highest priority first)
        val pendingChaptersBySubject: Map<Long, List<ChapterEntity>> = chapters
            .filter { !StudyProgressCalculator.isChapterCompleted(it) }
            .sortedWith(compareByDescending<ChapterEntity> { it.priority }.thenByDescending { it.difficulty }.thenBy { it.completionPercent })
            .groupBy { it.subjectId }

        val pendingTasksBySubject: Map<Long, List<StudyTaskEntity>> = tasks
            .filter { !StudyProgressCalculator.isTaskCompleted(it) && it.subjectId != null }
            .sortedWith(compareBy<StudyTaskEntity>({ if (it.priority == "HIGH") 0 else if (it.priority == "MEDIUM") 1 else 2 }, { it.deadlineMillis ?: Long.MAX_VALUE }))
            .groupBy { it.subjectId!! }

        // Build blocked/unavailable time windows for every day
        val wakeMin = (config.wakeUpHour.coerceIn(3, 11) * 60 + config.wakeUpMinute.coerceIn(0, 59))
        val sleepMin = (config.sleepStartHour.coerceIn(19, 23) * 60 + config.sleepStartMinute.coerceIn(0, 59))
        val blockedWindows = buildList {
            add(TimeWindow(0, wakeMin))
            add(TimeWindow(sleepMin, 24 * 60))
            config.schoolWindow?.let { if (it.durationMinutes > 0) add(it) }
            config.coachingWindow?.let { if (it.durationMinutes > 0) add(it) }
        }.sortedBy { it.startMinutes }

        // Cap continuous session length safely (25–90m max continuous)
        val sessionLen = config.maxContinuousMinutes.coerceIn(25, 90)
        val breakLen = config.breakMinutes.coerceIn(5, 30)
        val flexFraction = (config.flexBufferPercent.coerceIn(10, 35)) / 100f
        val effectiveDailyStudyBudget = (config.dailyAvailableMinutes.coerceIn(45, 540) * (1f - flexFraction)).toInt().coerceAtLeast(30)
        val flexBufferMinutesPerDay = (config.dailyAvailableMinutes.coerceIn(45, 540) - effectiveDailyStudyBudget).coerceAtLeast(10)
        val maxSessionsPerDay = ceil(effectiveDailyStudyBudget.toDouble() / sessionLen).toInt().coerceIn(1, 7)

        val generated = mutableListOf<ScheduleBlockEntity>()
        val chapterCursor = mutableMapOf<Long, Int>()
        val taskCursor = mutableMapOf<Long, Int>()
        var subjectRotationIdx = 0
        var totalStudyMins = 0
        var totalBreakMins = 0
        var revisionCount = 0
        var practiceCount = 0

        val activeDays = if (config.spreadAcrossWeek) (1..7).toList() else listOf(0)

        for (day in activeDays) {
            if (day in 1..7 && ((config.restDaysMask shr (day - 1)) and 1) == 1) {
                continue // Respect planned rest day
            }

            // Compute free intervals starting from preferred start (with fallback earlier in day if needed)
            val freeIntervals = computeFreeIntervals(
                preferredStartMin = config.preferredStartHour.coerceIn(5, 21) * 60 + config.preferredStartMinute.coerceIn(0, 59),
                wakeMin = wakeMin,
                sleepMin = sleepMin,
                blocked = blockedWindows
            )
            if (freeIntervals.isEmpty()) continue

            var placedMinutesToday = 0
            var sessionsToday = 0
            var lastIntervalEnd = -1

            // Include balanced revision/practice slots on alternating days or last daily block
            val shouldAddRevision = config.includeRevision && (day == 0 || day in listOf(2, 4, 6, 7) || (nearestExamDays != null && nearestExamDays <= 21L))
            val shouldAddPractice = config.includePractice && (day == 0 || day in listOf(3, 5, 6, 7) || (nearestExamDays != null && nearestExamDays <= 21L))

            for (interval in freeIntervals) {
                var cursor = interval.startMinutes
                while (cursor + 25 <= interval.endMinutes &&
                    placedMinutesToday + 25 <= effectiveDailyStudyBudget &&
                    sessionsToday < maxSessionsPerDay
                ) {
                    val remainingBudget = effectiveDailyStudyBudget - placedMinutesToday
                    val remainingSlot = interval.endMinutes - cursor
                    val blockDur = minOf(sessionLen, remainingBudget, remainingSlot)
                    if (blockDur < 25) break

                    val sub = effectiveSubjects[subjectRotationIdx % effectiveSubjects.size]
                    subjectRotationIdx++

                    val subChapters = pendingChaptersBySubject[sub.id].orEmpty()
                    val ch = if (subChapters.isNotEmpty()) {
                        val idx = chapterCursor.getOrDefault(sub.id, 0)
                        chapterCursor[sub.id] = idx + 1
                        subChapters[idx % subChapters.size]
                    } else null

                    val subTasks = pendingTasksBySubject[sub.id].orEmpty()
                    val task = if (subTasks.isNotEmpty()) {
                        val idx = taskCursor.getOrDefault(sub.id, 0)
                        taskCursor[sub.id] = idx + 1
                        subTasks[idx % subTasks.size]
                    } else null

                    val isLastSlotToday = (sessionsToday == maxSessionsPerDay - 1) || (placedMinutesToday + blockDur + breakLen >= effectiveDailyStudyBudget)
                    val kind = when {
                        shouldAddPractice && isLastSlotToday && sessionsToday >= 1 -> "PRACTICE"
                        shouldAddRevision && sessionsToday == 1 && (day % 2 == 0 || day == 0 || day == 7) -> "REVISION"
                        else -> "STUDY"
                    }
                    val phaseLabel = when (kind) {
                        "REVISION" -> "Revision"
                        "PRACTICE" -> "Practice Qs"
                        else -> "Deep Study"
                    }
                    if (kind == "REVISION") revisionCount++
                    if (kind == "PRACTICE") practiceCount++

                    val title = when {
                        ch != null -> "${sub.name}: ${ch.name} ($phaseLabel)"
                        task != null -> "${sub.name}: ${task.title}"
                        else -> "${sub.name} — $phaseLabel"
                    }
                    val priority = when {
                        sub.priority == 3 || ch?.priority == 3 || ch?.difficulty == 3 -> "HIGH"
                        sub.priority == 1 -> "LOW"
                        else -> "MEDIUM"
                    }
                    val notes = buildString {
                        if (kind == "REVISION") append("Active recall & formula review. ")
                        if (kind == "PRACTICE") append("Timed textbook / PYQ practice questions. ")
                        if (nearestExamDays != null && nearestExamDays <= 30L) append("Exam in ${nearestExamDays}d. ")
                        append("Includes ${breakLen}m break after block.")
                    }.trim()

                    val h = (cursor / 60) % 24
                    val m = cursor % 60
                    val repeatRule = if (day == 0) "DAILY" else "WEEKLY"
                    val mask = if (day == 0) 0b1111111 else (1 shl (day - 1))

                    generated += ScheduleBlockEntity(
                        title = title,
                        subjectId = sub.id.takeIf { it > 0L },
                        subjectName = sub.name,
                        chapterId = ch?.id,
                        chapterName = ch?.name.orEmpty(),
                        taskId = task?.id,
                        taskTitle = task?.title.orEmpty(),
                        scheduledDateKey = "",
                        dayOfWeek = day,
                        startHour = h,
                        startMinute = m,
                        durationMinutes = blockDur,
                        priority = priority,
                        repeatRule = repeatRule,
                        repeatDaysMask = mask,
                        notes = notes,
                        slotType = TimeUtils.slotTypeForHour(h),
                        sessionKind = kind
                    )

                    placedMinutesToday += blockDur
                    totalStudyMins += blockDur
                    sessionsToday++
                    cursor += blockDur + breakLen
                    if (cursor <= interval.endMinutes) {
                        totalBreakMins += breakLen
                    }
                    lastIntervalEnd = cursor
                }
            }
            if (lastIntervalEnd < 0) continue
        }

        return GeneratedTimetableSummary(
            blocks = generated,
            totalWeeklyStudyMinutes = totalStudyMins,
            totalBreakMinutes = totalBreakMins,
            flexBufferMinutesPerDay = flexBufferMinutesPerDay,
            revisionSessionsCount = revisionCount,
            practiceSessionsCount = practiceCount,
            prioritizedSubjects = effectiveSubjects.take(3).map { it.name },
            nearestExamDays = nearestExamDays
        )
    }

    private fun computeFreeIntervals(
        preferredStartMin: Int,
        wakeMin: Int,
        sleepMin: Int,
        blocked: List<TimeWindow>
    ): List<TimeWindow> {
        val merged = mutableListOf<TimeWindow>()
        for (w in blocked.sortedBy { it.startMinutes }) {
            if (merged.isEmpty() || w.startMinutes > merged.last().endMinutes) {
                merged += w
            } else {
                val last = merged.removeAt(merged.lastIndex)
                merged += TimeWindow(last.startMinutes, maxOf(last.endMinutes, w.endMinutes))
            }
        }

        val allFree = mutableListOf<TimeWindow>()
        var cursor = wakeMin
        for (w in merged) {
            if (w.endMinutes <= wakeMin) continue
            if (w.startMinutes >= sleepMin) break
            val gapEnd = minOf(w.startMinutes, sleepMin)
            if (gapEnd - cursor >= 25) {
                allFree += TimeWindow(cursor, gapEnd)
            }
            cursor = maxOf(cursor, w.endMinutes)
        }
        if (sleepMin - cursor >= 25) {
            allFree += TimeWindow(cursor, sleepMin)
        }

        // Order intervals starting from preferredStartMin onward, then wrap earlier free gaps if needed
        val afterPreferred = mutableListOf<TimeWindow>()
        val beforePreferred = mutableListOf<TimeWindow>()
        for (f in allFree) {
            when {
                f.startMinutes >= preferredStartMin -> afterPreferred += f
                f.endMinutes - preferredStartMin >= 25 -> {
                    beforePreferred += TimeWindow(f.startMinutes, preferredStartMin)
                    afterPreferred += TimeWindow(preferredStartMin, f.endMinutes)
                }
                else -> beforePreferred += f
            }
        }
        return afterPreferred + beforePreferred
    }

    private fun priorityRank(priority: String): Int = when (priority) {
        "HIGH" -> 3
        "MEDIUM" -> 2
        else -> 1
    }
}
