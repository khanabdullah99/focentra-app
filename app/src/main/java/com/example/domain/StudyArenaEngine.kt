package com.example.domain

import com.example.data.local.FocusSessionEntity
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

/**
 * Room categories matching the exact Study Arena tracks and Firestore security rule allowlist.
 */
object StudyArenaConstants {
    val ROOM_CATEGORIES = listOf(
        "Class 10 CBSE",
        "Class 12 Science",
        "JEE Preparation",
        "NEET Preparation",
        "Mathematics Focus",
        "Physics Focus",
        "General Study"
    )

    val EXAM_ROOM_CATEGORIES = listOf(
        "Class 10 CBSE",
        "Class 12 Science",
        "JEE Preparation",
        "NEET Preparation"
    )

    val SUBJECT_ROOM_CATEGORIES = listOf(
        "Mathematics Focus",
        "Physics Focus",
        "General Study"
    )

    val ALLOWED_SUBJECTS = listOf(
        "Mathematics",
        "Physics",
        "Chemistry",
        "Biology",
        "English",
        "History",
        "Geography",
        "Computer Science",
        "General"
    )

    const val MAX_ROOM_PARTICIPANTS = 25
    const val MAX_BANNED_UIDS = 50
    const val MAX_DAILY_MINUTES = 1440
    const val MAX_WEEKLY_MINUTES = 10080
    const val MAX_MONTHLY_MINUTES = 44640
    const val PRESENCE_FRESH_WINDOW_MILLIS = 15 * 60_000L // 15 minutes
}

enum class ArenaParticipantStatus(val id: String, val label: String) {
    STUDYING("STUDYING", "Studying"),
    ON_BREAK("ON_BREAK", "On Break"),
    COMPLETED("COMPLETED", "Completed"),
    OFFLINE("OFFLINE", "Offline");

    companion object {
        fun fromId(raw: String): ArenaParticipantStatus =
            entries.firstOrNull { it.id == raw.uppercase() } ?: STUDYING
    }
}

enum class ArenaRoomStatus(val id: String, val label: String) {
    OPEN("OPEN", "Open"),
    ACTIVE("ACTIVE", "Active"),
    COMPLETED("COMPLETED", "Completed");

    companion object {
        fun fromId(raw: String): ArenaRoomStatus =
            entries.firstOrNull { it.id == raw.uppercase() } ?: OPEN
    }
}

enum class ArenaReactionPreset(val key: String, val label: String, val emoji: String) {
    FOCUS_FIRE("FOCUS_FIRE", "Locked in", "\uD83D\uDD25"),
    KEEP_GOING("KEEP_GOING", "Keep going", "\uD83D\uDCAA"),
    CLAP("CLAP", "Great work", "\uD83D\uDC4F"),
    BREAK_TIME("BREAK_TIME", "Quick break", "\u2615"),
    WELL_DONE("WELL_DONE", "Well done", "\u2B50"),
    STUDY_VIBES("STUDY_VIBES", "Good vibes", "\uD83D\uDCDA");

    companion object {
        fun fromKey(raw: String): ArenaReactionPreset? =
            entries.firstOrNull { it.key == raw.uppercase() }
    }
}

enum class ArenaReportReason(val key: String, val label: String) {
    INAPPROPRIATE_NICKNAME("INAPPROPRIATE_NICKNAME", "Inappropriate nickname"),
    SPAM_REACTIONS("SPAM_REACTIONS", "Spamming reactions"),
    IMPERSONATION("IMPERSONATION", "Impersonation"),
    DISRUPTIVE_BEHAVIOR("DISRUPTIVE_BEHAVIOR", "Disruptive behavior"),
    HARASSMENT("HARASSMENT", "Harassment or bullying"),
    PRIVACY_VIOLATION("PRIVACY_VIOLATION", "Privacy violation"),
    INAPPROPRIATE_CONTENT("INAPPROPRIATE_CONTENT", "Inappropriate content"),
    OTHER("OTHER", "Other safety concern")
}

enum class LeaderboardScope(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    FRIENDS("Friends"),
    SUBJECT("Subject")
}

data class VerifiedStudyStats(
    val dailyMinutes: Int,
    val weeklyMinutes: Int,
    val monthlyMinutes: Int,
    val dailyKey: String,
    val weekKey: String,
    val monthKey: String,
    val streakDays: Int,
    val goalsCompleted: Int,
    val totalFocusHours: Int,
    val compositeScore: Int,
    val topSubject: String,
    val subjectMinutes: Map<String, Int>,
    val earnedBadgeCodes: List<String>
)

data class ArenaRankingSnapshot(
    val userId: String,
    val nickname: String,
    val avatarColorIndex: Int,
    val dailyMinutes: Int,
    val weeklyMinutes: Int,
    val monthlyMinutes: Int,
    val streakDays: Int,
    val goalsCompleted: Int,
    val totalFocusHours: Int,
    val score: Int,
    val topSubject: String,
    val subjectMinutes: Map<String, Int>,
    val status: String,
    val badges: List<String>,
    val rank: Int = 0,
    val metricMinutes: Int = 0
)

/**
 * Pure domain logic for Focentra Study Arena:
 * - Nickname sanitization & minor-safety defaults
 * - Invite code & friend code generation (6 uppercase alphanumeric chars)
 * - Deterministic session hash for duplicate-submission prevention
 * - Anti-cheat leaderboard score calculation combining focus time, consistency, and goals
 * - Filtering & ranking across Daily / Weekly / Monthly / Friends / Subject leaderboards
 * - Verified badge calculation matching all 6 required achievement milestones
 */
object StudyArenaEngine {

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // avoids confusing 0/O/1/I

    fun sanitizeNickname(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^A-Za-z0-9 _-]"), "")
            .replace(Regex("\\s+"), " ")
            .take(24)
            .trim()
        return if (cleaned.length >= 2) cleaned else "Student"
    }

    fun generateShareCode(): String {
        return buildString(6) {
            repeat(6) {
                append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)])
            }
        }
    }

    fun normalizeCode(raw: String): String {
        return raw.trim().uppercase(Locale.ROOT).filter { it in 'A'..'Z' || it in '0'..'9' }.take(6)
    }

    fun isValidCode(code: String): Boolean {
        return code.length == 6 && code.all { it in 'A'..'Z' || it in '0'..'9' }
    }

    fun examTagForCategory(category: String): String = when (category) {
        "Class 10 CBSE" -> "CBSE 10"
        "Class 12 Science" -> "CBSE 12"
        "JEE Preparation" -> "JEE"
        "NEET Preparation" -> "NEET"
        "Mathematics Focus" -> "Math"
        "Physics Focus" -> "Physics"
        else -> "General"
    }

    fun deterministicSessionHash(
        uid: String,
        startedAtMillis: Long,
        mode: String,
        actualDurationSeconds: Int
    ): String {
        val input = "$uid|$startedAtMillis|${mode.uppercase(Locale.ROOT)}|$actualDurationSeconds"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun currentWeekKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMillis
        }
        val year = cal.get(Calendar.YEAR)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return "%04d-W%02d".format(Locale.ROOT, year, week)
    }

    fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM", Locale.ROOT).format(nowMillis)
    }

    fun computeVerifiedScore(
        monthlyMinutes: Int,
        streakDays: Int,
        goalsCompleted: Int
    ): Int {
        val safeMonthly = monthlyMinutes.coerceIn(0, StudyArenaConstants.MAX_MONTHLY_MINUTES)
        val safeStreak = streakDays.coerceIn(0, 3650)
        val safeGoals = goalsCompleted.coerceIn(0, 10000)
        return safeMonthly + (safeStreak * 30) + (safeGoals * 50)
    }

    /**
     * Computes verified leaderboard stats strictly from persisted completed local focus sessions
     * (never from fabricated values or unverified durations).
     */
    fun computeVerifiedStats(
        sessions: List<FocusSessionEntity>,
        dailyGoalMinutes: Int,
        weeklyGoalMinutes: Int,
        restDaysMask: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): VerifiedStudyStats {
        val valid = sessions.filter { it.actualDurationSeconds >= 60 }
        val todayKey = TimeUtils.dayKeyForMillis(nowMillis)
        val weekKeys = (0..6).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            TimeUtils.dayKeyForMillis(cal.timeInMillis)
        }.toSet()
        val monthKey = currentMonthKey(nowMillis)

        var dailySecs = 0
        var weeklySecs = 0
        var monthlySecs = 0
        var totalSecs = 0
        val byDaySecs = mutableMapOf<String, Int>()
        val bySubjectSecs = mutableMapOf<String, Int>()

        valid.forEach { s ->
            val dk = s.dayKey.ifBlank { TimeUtils.dayKeyForMillis(s.startedAtMillis) }
            val dur = s.actualDurationSeconds.coerceIn(0, 4 * 3600) // cap single session anti-cheat at 4h
            totalSecs += dur
            byDaySecs[dk] = (byDaySecs[dk] ?: 0) + dur
            if (dk == todayKey) dailySecs += dur
            if (dk in weekKeys) weeklySecs += dur
            if (dk.startsWith(monthKey)) monthlySecs += dur
            val subj = s.subjectName.trim().ifBlank { "General" }.take(30)
            bySubjectSecs[subj] = (bySubjectSecs[subj] ?: 0) + dur
        }

        val dailyMins = (dailySecs / 60).coerceIn(0, StudyArenaConstants.MAX_DAILY_MINUTES)
        val weeklyMins = (weeklySecs / 60).coerceIn(0, StudyArenaConstants.MAX_WEEKLY_MINUTES)
        val monthlyMins = (monthlySecs / 60).coerceIn(0, StudyArenaConstants.MAX_MONTHLY_MINUTES)
        val totalHours = (totalSecs / 3600).coerceIn(0, 100000)

        val (streak, bestStreak) = TimeUtils.computeStreaks(valid, restDaysMask)
        val effectiveStreak = maxOf(streak, 0)

        val safeDailyGoal = dailyGoalMinutes.coerceAtLeast(15)
        val dailyGoalsMet = byDaySecs.count { (_, secs) -> (secs / 60) >= safeDailyGoal }
        val weeklyGoalMet = if (weeklyMins >= weeklyGoalMinutes.coerceAtLeast(60)) 1 else 0
        val goalsCompleted = (dailyGoalsMet + weeklyGoalMet).coerceIn(0, 10000)

        val topSubjectsMap = bySubjectSecs.entries
            .sortedByDescending { it.value }
            .take(12)
            .associate { it.key to (it.value / 60).coerceAtLeast(1) }
        val topSubject = topSubjectsMap.entries.firstOrNull()?.key ?: "General"

        val completedCount = valid.count { it.completed }
        val badges = buildList {
            if (completedCount >= 1) add("first_session")
            if (totalSecs / 60 >= 600) add("ten_hours")
            if (totalSecs / 60 >= 3000) add("fifty_hours")
            if (maxOf(streak, bestStreak) >= 7) add("seven_day")
            if (weeklyGoalMet == 1) add("goal_achiever")
            if (completedCount >= 25) add("focus_champion")
        }

        return VerifiedStudyStats(
            dailyMinutes = dailyMins,
            weeklyMinutes = weeklyMins,
            monthlyMinutes = monthlyMins,
            dailyKey = todayKey,
            weekKey = currentWeekKey(nowMillis),
            monthKey = monthKey,
            streakDays = effectiveStreak,
            goalsCompleted = goalsCompleted,
            totalFocusHours = totalHours,
            compositeScore = computeVerifiedScore(monthlyMins, effectiveStreak, goalsCompleted),
            topSubject = topSubject,
            subjectMinutes = topSubjectsMap,
            earnedBadgeCodes = badges
        )
    }

    /**
     * Ranks leaderboard entries cleanly across Daily, Weekly, Monthly, Friends, and Subject scopes.
     * Excludes blocked users for minor safety.
     */
    fun rankEntries(
        entries: List<ArenaRankingSnapshot>,
        scope: LeaderboardScope,
        selfUid: String?,
        friendUids: Set<String>,
        blockedUids: Set<String>,
        subjectFilter: String?,
        todayKey: String,
        weekKey: String,
        monthKey: String,
        entryKeys: Map<String, Triple<String, String, String>> = emptyMap() // uid -> (dailyKey, weekKey, monthKey)
    ): List<ArenaRankingSnapshot> {
        val visible = entries.filter { it.userId == selfUid || it.userId !in blockedUids }
        val scoped = when (scope) {
            LeaderboardScope.FRIENDS -> visible.filter { it.userId == selfUid || it.userId in friendUids }
            LeaderboardScope.SUBJECT -> {
                if (subjectFilter.isNullOrBlank()) visible
                else visible.filter { (it.subjectMinutes[subjectFilter] ?: 0) > 0 }
            }
            else -> visible
        }

        val scored = scoped.map { e ->
            val keys = entryKeys[e.userId]
            val mins = when (scope) {
                LeaderboardScope.DAILY -> if (keys == null || keys.first == todayKey) e.dailyMinutes else 0
                LeaderboardScope.WEEKLY, LeaderboardScope.FRIENDS ->
                    if (keys == null || keys.second == weekKey) e.weeklyMinutes else 0
                LeaderboardScope.MONTHLY -> if (keys == null || keys.third == monthKey) e.monthlyMinutes else 0
                LeaderboardScope.SUBJECT -> {
                    val key = subjectFilter.orEmpty()
                    if (key.isBlank()) e.monthlyMinutes else (e.subjectMinutes[key] ?: 0)
                }
            }
            val rankScore = when (scope) {
                LeaderboardScope.DAILY -> mins + (e.streakDays.coerceAtMost(30) * 5)
                LeaderboardScope.WEEKLY, LeaderboardScope.FRIENDS -> mins + (e.streakDays * 15) + (e.goalsCompleted * 30)
                LeaderboardScope.MONTHLY -> e.score
                LeaderboardScope.SUBJECT -> mins
            }
            Triple(e, mins, rankScore)
        }.sortedWith(
            compareByDescending<Triple<ArenaRankingSnapshot, Int, Int>> { it.third }
                .thenByDescending { it.second }
                .thenByDescending { it.first.streakDays }
                .thenBy { it.first.nickname.lowercase(Locale.ROOT) }
        )

        return scored.mapIndexed { idx, (entry, mins, rankScore) ->
            entry.copy(rank = idx + 1, metricMinutes = mins, score = rankScore)
        }
    }

    /**
     * Checks whether a participant's heartbeat is recent enough to count as actively connected.
     */
    fun isParticipantActive(lastSeenMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (lastSeenMillis <= 0L) return false
        return (nowMillis - lastSeenMillis) <= StudyArenaConstants.PRESENCE_FRESH_WINDOW_MILLIS
    }

    /**
     * Builds a clearly labeled read-only local demonstration preview room.
     * NEVER mixed into real rooms and NEVER counts toward live user metrics.
     */
    fun buildDemoPreviewParticipants(nowMillis: Long = System.currentTimeMillis()): List<Triple<String, String, ArenaParticipantStatus>> {
        return listOf(
            Triple("Demo Student A", "Physics", ArenaParticipantStatus.STUDYING),
            Triple("Demo Student B", "Mathematics", ArenaParticipantStatus.STUDYING),
            Triple("Demo Student C", "Chemistry", ArenaParticipantStatus.ON_BREAK),
            Triple("Demo Student D", "Biology", ArenaParticipantStatus.COMPLETED)
        )
    }
}
