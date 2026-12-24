package com.example.domain

import com.example.data.local.AchievementEntity
import com.example.data.local.ChapterEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import java.util.Calendar

enum class AchievementCategory(val key: String, val label: String) {
    FOCUS("FOCUS", "Focus"),
    CONSISTENCY("CONSISTENCY", "Consistency"),
    GOALS("GOALS", "Study Goals"),
    TIME("TIME", "Time"),
    PLANNING("PLANNING", "Planning"),
    SUBJECT("SUBJECT", "Subjects"),
    SPECIAL("SPECIAL", "Special");

    companion object {
        fun fromKey(key: String): AchievementCategory =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: FOCUS
    }
}

enum class AchievementTier(val key: String, val label: String) {
    BRONZE("BRONZE", "Bronze"),
    SILVER("SILVER", "Silver"),
    GOLD("GOLD", "Gold"),
    PLATINUM("PLATINUM", "Platinum"),
    SPECIAL("SPECIAL", "Special");

    companion object {
        fun fromKey(key: String): AchievementTier =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: BRONZE
    }
}

data class AchievementStatsInput(
    val sessions: List<FocusSessionEntity>,
    val tasks: List<StudyTaskEntity>,
    val subjects: List<SubjectEntity>,
    val chapters: List<ChapterEntity>,
    val scheduleBlocks: List<ScheduleBlockEntity>,
    val prefs: UserPreferences,
    val nowMillis: Long = System.currentTimeMillis()
)

data class ComputedAchievementProgress(
    val code: String,
    val currentValue: Int,
    val isEligibleToUnlock: Boolean
)

object StreakMilestoneUtils {
    val MILESTONES = listOf(3, 7, 14, 30, 50, 100)

    fun milestoneReached(streak: Int): Int? {
        return MILESTONES.lastOrNull { streak >= it }
    }

    fun isExactMilestone(streak: Int): Boolean {
        return streak in MILESTONES
    }

    fun nextMilestone(streak: Int): Int {
        return MILESTONES.firstOrNull { it > streak } ?: ((streak / 50) + 1) * 50
    }

    fun milestoneTitle(days: Int): String = when (days) {
        3 -> "3-Day Momentum"
        7 -> "7-Day Consistency"
        14 -> "Two-Week Discipline"
        30 -> "30-Day Habit Builder"
        50 -> "50-Day Dedication"
        100 -> "100-Day Study Legend"
        else -> "$days-Day Streak"
    }

    fun milestoneMessage(days: Int): String = when (days) {
        3 -> "Three days in a row. Your focus rhythm is taking shape."
        7 -> "A full week of showing up. Consistency beats intensity."
        14 -> "Two steady weeks of real study progress."
        30 -> "Thirty days strong. Focused study is now a habit."
        50 -> "Fifty days of steady effort. Remarkable dedication."
        100 -> "One hundred days of focused learning. Truly inspiring."
        else -> "You reached a $days-day study streak!"
    }
}

object AchievementCatalog {

    /**
     * Full Focentra Achievement Catalog (30 balanced, healthy achievements across
     * all 7 categories and 5 rarity tiers). Preserves all 8 original codes.
     */
    fun definitions(): List<AchievementEntity> = listOf(
        // --- 1. FOCUS ACHIEVEMENTS ---
        AchievementEntity(
            code = "first_session",
            title = "First Focus Session",
            description = "Complete your very first verified focus block.",
            targetValue = 1,
            iconName = "spark",
            category = AchievementCategory.FOCUS.key,
            tier = AchievementTier.BRONZE.key
        ),
        AchievementEntity(
            code = "deep_focus_starter",
            title = "Deep Focus Starter",
            description = "Complete a focused session of 45 minutes or more.",
            targetValue = 1,
            iconName = "shield",
            category = AchievementCategory.FOCUS.key,
            tier = AchievementTier.BRONZE.key
        ),
        AchievementEntity(
            code = "pomo_champ",
            title = "Pomodoro Champion",
            description = "Complete 10 Pomodoro focus cycles.",
            targetValue = 10,
            iconName = "cycle",
            category = AchievementCategory.FOCUS.key,
            tier = AchievementTier.SILVER.key
        ),
        AchievementEntity(
            code = "focus_champion",
            title = "Focus Champion",
            description = "Complete 25 verified focus sessions.",
            targetValue = 25,
            iconName = "trophy",
            category = AchievementCategory.FOCUS.key,
            tier = AchievementTier.GOLD.key
        ),
        AchievementEntity(
            code = "focus_veteran",
            title = "Focus Veteran",
            description = "Complete 100 verified focus sessions.",
            targetValue = 100,
            iconName = "crown",
            category = AchievementCategory.FOCUS.key,
            tier = AchievementTier.PLATINUM.key
        ),

        // --- 2. CONSISTENCY & STREAK ACHIEVEMENTS ---
        AchievementEntity(
            code = "streak_3",
            title = "3-Day Momentum",
            description = "Maintain a 3-day study streak.",
            targetValue = 3,
            iconName = "flame",
            category = AchievementCategory.CONSISTENCY.key,
            tier = AchievementTier.BRONZE.key
        ),
        AchievementEntity(
            code = "seven_day",
            title = "Seven-Day Consistency",
            description = "Maintain a 7-day study streak.",
            targetValue = 7,
            iconName = "flame",
            category = AchievementCategory.CONSISTENCY.key,
            tier = AchievementTier.SILVER.key
        ),
        AchievementEntity(
            code = "streak_14",
            title = "Two-Week Rhythm",
            description = "Maintain a 14-day study streak.",
            targetValue = 14,
            iconName = "flame",
            category = AchievementCategory.CONSISTENCY.key,
            tier = AchievementTier.GOLD.key
        ),
        AchievementEntity(
            code = "streak_30",
            title = "30-Day Habit Builder",
            description = "Maintain a 30-day study streak.",
            targetValue = 30,
            iconName = "laurel",
            category = AchievementCategory.CONSISTENCY.key,
            tier = AchievementTier.GOLD.key
        ),
        AchievementEntity(
            code = "streak_50",
            title = "50-Day Dedication",
            description = "Maintain a 50-day study streak.",
            targetValue = 50,
            iconName = "laurel",
            category = AchievementCategory.CONSISTENCY.key,
            tier = AchievementTier.PLATINUM.key
        ),
        AchievementEntity(
            code = "streak_100",
            title = "Century of Consistency",
            description = "Maintain a 100-day study streak.",
            targetValue = 100,
            iconName = "crown",
            category = AchievementCategory.CONSISTENCY.key,
            tier = AchievementTier.SPECIAL.key
        ),

        // --- 3. STUDY GOAL ACHIEVEMENTS ---
        AchievementEntity(
            code = "first_daily_goal",
            title = "Goal Setter",
            description = "Reach your daily study target for the first time.",
            targetValue = 1,
            iconName = "goal",
            category = AchievementCategory.GOALS.key,
            tier = AchievementTier.BRONZE.key
        ),
        AchievementEntity(
            code = "daily_goal_5",
            title = "Daily Finisher",
            description = "Hit your daily study goal on 5 different days.",
            targetValue = 5,
            iconName = "target",
            category = AchievementCategory.GOALS.key,
            tier = AchievementTier.SILVER.key
        ),
        AchievementEntity(
            code = "goal_achiever",
            title = "Weekly Goal Achiever",
            description = "Meet your weekly study target.",
            targetValue = 1,
            iconName = "goal",
            category = AchievementCategory.GOALS.key,
            tier = AchievementTier.GOLD.key
        ),
        AchievementEntity(
            code = "balanced_week",
            title = "Balanced Week",
            description = "Study on at least 5 days within the last 7 days.",
            targetValue = 5,
            iconName = "calendar",
            category = AchievementCategory.GOALS.key,
            tier = AchievementTier.SILVER.key
        ),

        // --- 4. TIME MILESTONE ACHIEVEMENTS ---
        AchievementEntity(
            code = "one_hour",
            title = "First Hour Logged",
            description = "Accumulate 1 hour of focused study.",
            targetValue = 60,
            iconName = "timer",
            category = AchievementCategory.TIME.key,
            tier = AchievementTier.BRONZE.key
        ),
        AchievementEntity(
            code = "five_hours",
            title = "5-Hour Milestone",
            description = "Accumulate 5 hours of focused study.",
            targetValue = 300,
            iconName = "hourglass",
            category = AchievementCategory.TIME.key,
            tier = AchievementTier.BRONZE.key
        ),
        AchievementEntity(
            code = "ten_hours",
            title = "10-Hour Milestone",
            description = "Accumulate 10 hours of real focused study.",
            targetValue = 600,
            iconName = "timer",
            category = AchievementCategory.TIME.key,
            tier = AchievementTier.SILVER.key
        ),
        AchievementEntity(
            code = "twenty_five_hours",
            title = "25-Hour Milestone",
            description = "Accumulate 25 hours of focused study.",
            targetValue = 1500,
            iconName = "hourglass",
            category = AchievementCategory.TIME.key,
            tier = AchievementTier.GOLD.key
        ),
        AchievementEntity(
            code = "fifty_hours",
            title = "50-Hour Milestone",
            description = "Reach 50 hours of focused study.",
            targetValue = 3000,
            iconName = "trophy",
            category = AchievementCategory.TIME.key,
            tier = AchievementTier.GOLD.key
        ),
        AchievementEntity(
            code = "hundred_hours",
            title = "100-Hour Scholar",
            description = "Reach 100 hours of focused study.",
            targetValue = 6000,
            iconName = "crown",
            category = AchievementCategory.TIME.key,
            tier = AchievementTier.PLATINUM.key
        ),

        // --- 5. PLANNING ACHIEVEMENTS ---
        AchievementEntity(
            code = "first_plan",
            title = "First Study Plan",
            description = "Schedule your first study block in the planner.",
            targetValue = 1,
            iconName = "compass",
            category = AchievementCategory.PLANNING.key,
            tier = AchievementTier.BRONZE.key
        ),
        AchievementEntity(
            code = "task_finisher",
            title = "Task Finisher",
            description = "Complete 10 planned study tasks.",
            targetValue = 10,
            iconName = "check",
            category = AchievementCategory.PLANNING.key,
            tier = AchievementTier.SILVER.key
        ),
        AchievementEntity(
            code = "revision_master",
            title = "Revision Regular",
            description = "Complete 5 revision tasks or chapters.",
            targetValue = 5,
            iconName = "book",
            category = AchievementCategory.PLANNING.key,
            tier = AchievementTier.SILVER.key
        ),
        AchievementEntity(
            code = "schedule_keeper",
            title = "Schedule Keeper",
            description = "Complete 10 scheduled study blocks.",
            targetValue = 10,
            iconName = "calendar",
            category = AchievementCategory.PLANNING.key,
            tier = AchievementTier.GOLD.key
        ),

        // --- 6. SUBJECT ACHIEVEMENTS ---
        AchievementEntity(
            code = "first_chapter",
            title = "First Chapter Mastered",
            description = "Master your first syllabus chapter.",
            targetValue = 1,
            iconName = "book",
            category = AchievementCategory.SUBJECT.key,
            tier = AchievementTier.BRONZE.key
        ),
        AchievementEntity(
            code = "multi_subject",
            title = "Well-Rounded Learner",
            description = "Study across 3 or more different subjects.",
            targetValue = 3,
            iconName = "compass",
            category = AchievementCategory.SUBJECT.key,
            tier = AchievementTier.SILVER.key
        ),
        AchievementEntity(
            code = "five_chapters",
            title = "Syllabus Climber",
            description = "Master 5 chapters across your subjects.",
            targetValue = 5,
            iconName = "laurel",
            category = AchievementCategory.SUBJECT.key,
            tier = AchievementTier.GOLD.key
        ),

        // --- 7. SPECIAL MILESTONE ACHIEVEMENTS ---
        AchievementEntity(
            code = "early_starter",
            title = "Morning Starter",
            description = "Complete a focus session starting between 5 AM and 9 AM.",
            targetValue = 1,
            iconName = "sunrise",
            category = AchievementCategory.SPECIAL.key,
            tier = AchievementTier.SPECIAL.key
        ),
        AchievementEntity(
            code = "mindful_focus",
            title = "Mindful Reflection",
            description = "Rate and reflect on 5 completed focus sessions.",
            targetValue = 5,
            iconName = "spark",
            category = AchievementCategory.SPECIAL.key,
            tier = AchievementTier.SPECIAL.key
        )
    )

    /**
     * Pure deterministic evaluator using strictly real DB records.
     * Deduplicates sessions and ignores invalid/sub-minute accidental starts.
     */
    fun evaluateAll(input: AchievementStatsInput): Map<String, Int> {
        val uniqueSessions = input.sessions.distinctBy { s ->
            if (s.id > 0L) "id:${s.id}" else "ts:${s.startedAtMillis}:${s.mode}"
        }
        val completedValidSessions = uniqueSessions.filter { it.completed && it.actualDurationSeconds >= 60 }
        val completedCount = completedValidSessions.size
        val deepSessionCount = completedValidSessions.count { it.actualDurationSeconds >= 45 * 60 }
        val pomoCount = completedValidSessions.count { it.mode == "POMODORO" }
        val totalMinutes = uniqueSessions.sumOf { it.actualDurationSeconds.coerceAtLeast(0) } / 60
        val reflectedCount = completedValidSessions.count { it.reflectionFocusRating != null && it.reflectionFocusRating > 0 }

        val (currentStreak, bestStreak) = TimeUtils.computeStreaks(uniqueSessions, input.prefs.restDaysMask)
        val peakStreak = maxOf(currentStreak, bestStreak)

        val dailyTargetMin = input.prefs.dailyGoalMinutes.coerceAtLeast(15)
        val minutesByDay = uniqueSessions.groupBy {
            it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) }
        }.mapValues { (_, list) ->
            list.sumOf { it.actualDurationSeconds.coerceAtLeast(0) } / 60
        }
        val daysMeetingDailyGoal = minutesByDay.values.count { it >= dailyTargetMin }

        val weekStart = StudyProgressCalculator.startOfWeekMillis(input.nowMillis)
        val weekMins = uniqueSessions
            .filter { it.startedAtMillis >= weekStart }
            .sumOf { it.actualDurationSeconds.coerceAtLeast(0) } / 60

        val last7DaysKeys = (0..6).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = input.nowMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            TimeUtils.dayKeyForMillis(cal.timeInMillis)
        }.toSet()
        val activeDaysLast7 = minutesByDay.count { (k, mins) -> k in last7DaysKeys && mins >= 10 }

        val completedTasks = input.tasks.count { StudyProgressCalculator.isTaskCompleted(it) }
        val revisionDone = input.tasks.count {
            StudyProgressCalculator.isTaskCompleted(it) &&
                it.category.contains("REVIS", ignoreCase = true)
        } + input.chapters.count { it.status == "REVISED" || it.status == "PRACTICED" || it.status == "MASTERED" }

        val scheduledBlocksCount = input.scheduleBlocks.size
        val completedScheduleOccurrences = input.scheduleBlocks.sumOf { block ->
            val keys = block.completedDayKeys.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (keys.isNotEmpty()) keys.size else if (block.lastCompletedDayKey.isNotBlank()) 1 else 0
        }

        val masteredChapters = input.chapters.count { StudyProgressCalculator.isChapterCompleted(it) }
        val distinctSubjectsStudied = completedValidSessions
            .map { it.subjectName.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
            .size

        val earlyMorningCount = completedValidSessions.count { s ->
            val hour = Calendar.getInstance().apply { timeInMillis = s.startedAtMillis }.get(Calendar.HOUR_OF_DAY)
            hour in 5..8
        }

        return mapOf(
            // Focus
            "first_session" to completedCount,
            "deep_focus_starter" to deepSessionCount,
            "pomo_champ" to pomoCount,
            "focus_champion" to completedCount,
            "focus_veteran" to completedCount,
            // Consistency
            "streak_3" to peakStreak,
            "seven_day" to peakStreak,
            "streak_14" to peakStreak,
            "streak_30" to peakStreak,
            "streak_50" to peakStreak,
            "streak_100" to peakStreak,
            // Goals
            "first_daily_goal" to daysMeetingDailyGoal,
            "daily_goal_5" to daysMeetingDailyGoal,
            "goal_achiever" to if (weekMins >= input.prefs.weeklyGoalMinutes.coerceAtLeast(60)) 1 else 0,
            "balanced_week" to activeDaysLast7,
            // Time
            "one_hour" to totalMinutes,
            "five_hours" to totalMinutes,
            "ten_hours" to totalMinutes,
            "twenty_five_hours" to totalMinutes,
            "fifty_hours" to totalMinutes,
            "hundred_hours" to totalMinutes,
            // Planning
            "first_plan" to scheduledBlocksCount,
            "task_finisher" to completedTasks,
            "revision_master" to revisionDone,
            "schedule_keeper" to completedScheduleOccurrences,
            // Subject
            "first_chapter" to masteredChapters,
            "multi_subject" to distinctSubjectsStudied,
            "five_chapters" to masteredChapters,
            // Special
            "early_starter" to earlyMorningCount,
            "mindful_focus" to reflectedCount
        )
    }
}
