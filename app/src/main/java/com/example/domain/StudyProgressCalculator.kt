package com.example.domain

import com.example.data.local.ChapterEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import java.util.Calendar

data class SubjectProgressSummary(
    val subjectId: Long,
    val subjectName: String,
    val colorHex: Long,
    val iconKey: String,
    val priority: Int,
    val weeklyTargetHours: Int,
    val totalChapters: Int,
    val completedChapters: Int,
    val remainingChapters: Int,
    val avgChapterCompletionPercent: Int,
    val totalStudySecondsAllTime: Int,
    val weeklyStudySeconds: Int,
    val monthlyStudySeconds: Int,
    val weeklyGoalProgress: Float,
    val weeklyGoalPercent: Int,
    val pendingTasksCount: Int,
    val completedTasksCount: Int,
    val overdueTasksCount: Int
)

data class GoalsProgressSnapshot(
    val dailyMinutesDone: Int,
    val dailyTargetMinutes: Int,
    val dailyProgress: Float,
    val weeklyMinutesDone: Int,
    val weeklyTargetMinutes: Int,
    val weeklyProgress: Float,
    val monthlyMinutesDone: Int,
    val monthlyTargetMinutes: Int,
    val monthlyProgress: Float,
    val todayCompletedSessions: Int,
    val dailySessionGoal: Int,
    val sessionGoalProgress: Float,
    val chaptersCompletedThisWeek: Int,
    val weeklyChapterGoal: Int,
    val chapterGoalProgress: Float,
    val totalChapters: Int,
    val totalMasteredChapters: Int,
    val overallSyllabusProgress: Float
)

/**
 * Pure, deterministic progress & filtering calculations backed strictly by actual DB records.
 * Shared across Subjects, Study Goals, and Study Task Management so numbers never diverge.
 */
object StudyProgressCalculator {

    private const val MIN_VALID_SESSION_SECONDS = 60

    fun isChapterCompleted(chapter: ChapterEntity): Boolean {
        return chapter.status == "MASTERED" || chapter.completionPercent >= 100
    }

    fun isTaskCompleted(task: StudyTaskEntity): Boolean {
        return task.status == "COMPLETED"
    }

    fun defaultCompletionForStatus(status: String): Int = when (status) {
        "MASTERED" -> 100
        "PRACTICED" -> 80
        "REVISED" -> 60
        "LEARNING" -> 30
        else -> 0
    }

    fun statusForCompletion(percent: Int, currentStatus: String): String {
        val clamped = percent.coerceIn(0, 100)
        return when {
            clamped >= 100 -> "MASTERED"
            clamped == 0 -> "NOT_STARTED"
            currentStatus == "MASTERED" || currentStatus == "NOT_STARTED" -> "LEARNING"
            else -> currentStatus
        }
    }

    fun startOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun startOfWeekMillis(nowMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val dow = get(Calendar.DAY_OF_WEEK)
            val daysSinceMonday = (dow + 5) % 7
            add(Calendar.DAY_OF_YEAR, -daysSinceMonday)
        }.timeInMillis
    }

    fun startOfMonthMillis(nowMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun isTaskOverdue(task: StudyTaskEntity, nowMillis: Long): Boolean {
        if (isTaskCompleted(task)) return false
        val deadline = task.deadlineMillis ?: return false
        return deadline < startOfDayMillis(nowMillis)
    }

    fun isTaskDueToday(task: StudyTaskEntity, nowMillis: Long): Boolean {
        val deadline = task.deadlineMillis ?: return false
        val todayStart = startOfDayMillis(nowMillis)
        val tomorrowStart = todayStart + 86_400_000L
        return deadline in todayStart until tomorrowStart
    }

    fun computeSubjectProgress(
        subject: SubjectEntity,
        allChapters: List<ChapterEntity>,
        allTasks: List<StudyTaskEntity>,
        allSessions: List<FocusSessionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): SubjectProgressSummary {
        val weekStart = startOfWeekMillis(nowMillis)
        val monthStart = startOfMonthMillis(nowMillis)
        val todayStart = startOfDayMillis(nowMillis)

        val chapters = allChapters.filter { it.subjectId == subject.id }
        val completedChapters = chapters.count { isChapterCompleted(it) }
        val remainingChapters = (chapters.size - completedChapters).coerceAtLeast(0)
        val avgCompletion = if (chapters.isNotEmpty()) {
            (chapters.sumOf { it.completionPercent.coerceIn(0, 100) } / chapters.size).coerceIn(0, 100)
        } else {
            0
        }

        // Deduplicate sessions defensively by id (or startedAtMillis+mode when id == 0 in tests)
        val matchedSessions = allSessions
            .filter { s ->
                s.subjectId == subject.id ||
                    (s.subjectId == null && s.subjectName.equals(subject.name, ignoreCase = true))
            }
            .distinctBy { s -> if (s.id > 0L) "id:${s.id}" else "ts:${s.startedAtMillis}:${s.mode}" }

        val totalSec = matchedSessions.sumOf { it.actualDurationSeconds.coerceAtLeast(0) }
        val weekSec = matchedSessions
            .filter { it.startedAtMillis >= weekStart }
            .sumOf { it.actualDurationSeconds.coerceAtLeast(0) }
        val monthSec = matchedSessions
            .filter { it.startedAtMillis >= monthStart }
            .sumOf { it.actualDurationSeconds.coerceAtLeast(0) }

        val targetWeekSec = (subject.targetHoursPerWeek.coerceAtLeast(1) * 3600).toFloat()
        val weeklyGoalProgress = (weekSec.toFloat() / targetWeekSec).coerceIn(0f, 1f)
        val weeklyGoalPercent = (weeklyGoalProgress * 100f).toInt().coerceIn(0, 100)

        val matchedTasks = allTasks
            .filter { t ->
                t.subjectId == subject.id ||
                    (t.subjectId == null && t.subjectName.equals(subject.name, ignoreCase = true))
            }
            .distinctBy { t -> if (t.id > 0L) "id:${t.id}" else "task:${t.title}:${t.createdAtMillis}" }

        val completedTasks = matchedTasks.count { isTaskCompleted(it) }
        val pendingTasks = matchedTasks.count { !isTaskCompleted(it) }
        val overdueTasks = matchedTasks.count { !isTaskCompleted(it) && (it.deadlineMillis ?: Long.MAX_VALUE) < todayStart }

        return SubjectProgressSummary(
            subjectId = subject.id,
            subjectName = subject.name,
            colorHex = subject.colorHex,
            iconKey = subject.iconKey,
            priority = subject.priority,
            weeklyTargetHours = subject.targetHoursPerWeek,
            totalChapters = chapters.size,
            completedChapters = completedChapters,
            remainingChapters = remainingChapters,
            avgChapterCompletionPercent = avgCompletion,
            totalStudySecondsAllTime = totalSec,
            weeklyStudySeconds = weekSec,
            monthlyStudySeconds = monthSec,
            weeklyGoalProgress = weeklyGoalProgress,
            weeklyGoalPercent = weeklyGoalPercent,
            pendingTasksCount = pendingTasks,
            completedTasksCount = completedTasks,
            overdueTasksCount = overdueTasks
        )
    }

    fun computeGoalsSnapshot(
        chapters: List<ChapterEntity>,
        sessions: List<FocusSessionEntity>,
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): GoalsProgressSnapshot {
        val todayKey = TimeUtils.dayKeyForMillis(nowMillis)
        val weekStart = startOfWeekMillis(nowMillis)
        val monthStart = startOfMonthMillis(nowMillis)

        // Distinct valid sessions prevent double-counting in every rollup
        val uniqueSessions = sessions.distinctBy { s ->
            if (s.id > 0L) "id:${s.id}" else "ts:${s.startedAtMillis}:${s.mode}"
        }

        val todaySessions = uniqueSessions.filter { s ->
            val key = s.dayKey.ifBlank { TimeUtils.dayKeyForMillis(s.startedAtMillis) }
            key == todayKey
        }
        val dailyMinutes = todaySessions.sumOf { it.actualDurationSeconds.coerceAtLeast(0) } / 60
        val todayValidCount = todaySessions.count { it.actualDurationSeconds >= MIN_VALID_SESSION_SECONDS }

        val weeklyMinutes = uniqueSessions
            .filter { it.startedAtMillis >= weekStart }
            .sumOf { it.actualDurationSeconds.coerceAtLeast(0) } / 60

        val monthlyMinutes = uniqueSessions
            .filter { it.startedAtMillis >= monthStart }
            .sumOf { it.actualDurationSeconds.coerceAtLeast(0) } / 60

        val uniqueChapters = chapters.distinctBy { c -> if (c.id > 0L) "id:${c.id}" else "ch:${c.subjectId}:${c.name}" }
        val totalMastered = uniqueChapters.count { isChapterCompleted(it) }
        val chaptersThisWeek = uniqueChapters.count { ch ->
            isChapterCompleted(ch) && ch.completedAtMillis != null && ch.completedAtMillis >= weekStart
        }

        val dailyTarget = prefs.dailyGoalMinutes.coerceAtLeast(15)
        val weeklyTarget = prefs.weeklyGoalMinutes.coerceAtLeast(60)
        val monthlyTarget = prefs.monthlyGoalMinutes.coerceAtLeast(300)
        val sessionGoal = prefs.dailySessionGoal.coerceAtLeast(1)
        val chapterGoal = prefs.weeklyChapterGoal.coerceAtLeast(1)

        return GoalsProgressSnapshot(
            dailyMinutesDone = dailyMinutes,
            dailyTargetMinutes = dailyTarget,
            dailyProgress = (dailyMinutes.toFloat() / dailyTarget).coerceIn(0f, 1f),
            weeklyMinutesDone = weeklyMinutes,
            weeklyTargetMinutes = weeklyTarget,
            weeklyProgress = (weeklyMinutes.toFloat() / weeklyTarget).coerceIn(0f, 1f),
            monthlyMinutesDone = monthlyMinutes,
            monthlyTargetMinutes = monthlyTarget,
            monthlyProgress = (monthlyMinutes.toFloat() / monthlyTarget).coerceIn(0f, 1f),
            todayCompletedSessions = todayValidCount,
            dailySessionGoal = sessionGoal,
            sessionGoalProgress = (todayValidCount.toFloat() / sessionGoal).coerceIn(0f, 1f),
            chaptersCompletedThisWeek = chaptersThisWeek,
            weeklyChapterGoal = chapterGoal,
            chapterGoalProgress = (chaptersThisWeek.toFloat() / chapterGoal).coerceIn(0f, 1f),
            totalChapters = uniqueChapters.size,
            totalMasteredChapters = totalMastered,
            overallSyllabusProgress = if (uniqueChapters.isNotEmpty()) {
                (totalMastered.toFloat() / uniqueChapters.size).coerceIn(0f, 1f)
            } else {
                0f
            }
        )
    }

    fun filterAndSortTasks(
        tasks: List<StudyTaskEntity>,
        query: String,
        statusFilter: String, // ALL, PENDING, IN_PROGRESS, RESCHEDULED, COMPLETED
        subjectIdFilter: Long? = null,
        priorityFilter: String = "ALL", // ALL, HIGH, MEDIUM, LOW
        nowMillis: Long = System.currentTimeMillis()
    ): List<StudyTaskEntity> {
        val q = query.trim().lowercase()
        val filtered = tasks.filter { task ->
            val matchesQuery = q.isEmpty() ||
                task.title.lowercase().contains(q) ||
                task.description.lowercase().contains(q) ||
                task.subjectName.lowercase().contains(q)

            val matchesStatus = when (statusFilter) {
                "PENDING" -> !isTaskCompleted(task)
                "IN_PROGRESS" -> task.status == "IN_PROGRESS"
                "RESCHEDULED" -> task.status == "RESCHEDULED"
                "COMPLETED" -> isTaskCompleted(task)
                else -> true
            }

            val matchesSubject = subjectIdFilter == null || task.subjectId == subjectIdFilter
            val matchesPriority = priorityFilter == "ALL" || task.priority == priorityFilter
            matchesQuery && matchesStatus && matchesSubject && matchesPriority
        }

        val todayStart = startOfDayMillis(nowMillis)
        return filtered.sortedWith(
            compareBy<StudyTaskEntity>(
                { if (isTaskCompleted(it)) 1 else 0 },
                { if (!isTaskCompleted(it) && (it.deadlineMillis ?: Long.MAX_VALUE) < todayStart) 0 else 1 },
                {
                    when (it.priority) {
                        "HIGH" -> 0
                        "MEDIUM" -> 1
                        else -> 2
                    }
                },
                { it.deadlineMillis ?: Long.MAX_VALUE },
                { -it.createdAtMillis }
            )
        )
    }

    fun deadlineLabel(deadlineMillis: Long?, nowMillis: Long = System.currentTimeMillis()): Pair<String, Boolean>? {
        val dl = deadlineMillis ?: return null
        val todayStart = startOfDayMillis(nowMillis)
        val tomorrowStart = todayStart + 86_400_000L
        val dayAfterStart = tomorrowStart + 86_400_000L
        return when {
            dl < todayStart -> "Overdue • ${TimeUtils.formatDate(dl)}" to true
            dl < tomorrowStart -> "Due Today" to false
            dl < dayAfterStart -> "Due Tomorrow" to false
            else -> TimeUtils.formatDate(dl) to false
        }
    }
}
