package com.example

import com.example.data.local.FocusSessionEntity
import com.example.domain.ArenaRankingSnapshot
import com.example.domain.LeaderboardScope
import com.example.domain.StudyArenaConstants
import com.example.domain.StudyArenaEngine
import com.example.domain.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class StudyArenaTest {

    @Test
    fun roomCategories_matchAllSevenRequiredTracks() {
        val expected = listOf(
            "Class 10 CBSE",
            "Class 12 Science",
            "JEE Preparation",
            "NEET Preparation",
            "Mathematics Focus",
            "Physics Focus",
            "General Study"
        )
        assertEquals(expected, StudyArenaConstants.ROOM_CATEGORIES)
        assertEquals("JEE", StudyArenaEngine.examTagForCategory("JEE Preparation"))
        assertEquals("NEET", StudyArenaEngine.examTagForCategory("NEET Preparation"))
        assertEquals("CBSE 10", StudyArenaEngine.examTagForCategory("Class 10 CBSE"))
        assertEquals("CBSE 12", StudyArenaEngine.examTagForCategory("Class 12 Science"))
    }

    @Test
    fun sanitizeNickname_enforcesMinorSafeBoundsAndCharacters() {
        assertEquals("Student", StudyArenaEngine.sanitizeNickname(" "))
        assertEquals("Student", StudyArenaEngine.sanitizeNickname("a"))
        assertEquals("Rohan_12", StudyArenaEngine.sanitizeNickname("  Rohan_12!!!@#  "))
        assertTrue(StudyArenaEngine.sanitizeNickname("A".repeat(50)).length <= 24)
    }

    @Test
    fun shareCodes_areSixValidUppercaseAlphanumericChars() {
        repeat(20) {
            val code = StudyArenaEngine.generateShareCode()
            assertEquals(6, code.length)
            assertTrue(StudyArenaEngine.isValidCode(code))
        }
        assertEquals("K7M4P9", StudyArenaEngine.normalizeCode(" k7-m4 p9!! "))
        assertFalse(StudyArenaEngine.isValidCode("123"))
        assertFalse(StudyArenaEngine.isValidCode("ab_123"))
    }

    @Test
    fun deterministicSessionHash_preventsDuplicateSubmission() {
        val h1 = StudyArenaEngine.deterministicSessionHash("uid1", 1_700_000_000_000L, "POMODORO", 1500)
        val h2 = StudyArenaEngine.deterministicSessionHash("uid1", 1_700_000_000_000L, "pomodoro", 1500)
        val h3 = StudyArenaEngine.deterministicSessionHash("uid1", 1_700_000_005_000L, "POMODORO", 1500)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
        assertEquals(32, h1.length)
    }

    @Test
    fun computeVerifiedStats_calculatesCapsBadgesAndCompositeScore() {
        val now = System.currentTimeMillis()
        val sessions = (0 until 7).map { dayOffset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, -dayOffset)
            }
            FocusSessionEntity(
                id = (dayOffset + 1).toLong(),
                subjectId = 1L,
                subjectName = "Physics",
                mode = "COUNTDOWN",
                targetDurationSeconds = 5400,
                actualDurationSeconds = 5400, // 90 min per day -> 630 min (10.5h) across 7 days
                startedAtMillis = cal.timeInMillis,
                endedAtMillis = cal.timeInMillis + 5_400_000L,
                completed = true,
                dayKey = TimeUtils.dayKeyForMillis(cal.timeInMillis)
            )
        }

        val stats = StudyArenaEngine.computeVerifiedStats(
            sessions = sessions,
            dailyGoalMinutes = 60,
            weeklyGoalMinutes = 300,
            restDaysMask = 0,
            nowMillis = now
        )

        assertEquals(90, stats.dailyMinutes)
        assertEquals(630, stats.weeklyMinutes)
        assertEquals(10, stats.totalFocusHours)
        assertTrue(stats.streakDays >= 7)
        assertEquals("Physics", stats.topSubject)
        assertTrue("first_session" in stats.earnedBadgeCodes)
        assertTrue("ten_hours" in stats.earnedBadgeCodes)
        assertTrue("seven_day" in stats.earnedBadgeCodes)
        assertTrue("goal_achiever" in stats.earnedBadgeCodes)
        assertEquals(
            StudyArenaEngine.computeVerifiedScore(stats.monthlyMinutes, stats.streakDays, stats.goalsCompleted),
            stats.compositeScore
        )
    }

    @Test
    fun computeVerifiedStats_unlocksFocusChampionAt25CompletedSessions() {
        val now = System.currentTimeMillis()
        val sessions = (0 until 25).map { idx ->
            FocusSessionEntity(
                id = (idx + 1).toLong(),
                subjectId = 1L,
                subjectName = "Mathematics",
                mode = "POMODORO",
                targetDurationSeconds = 1500,
                actualDurationSeconds = 1500,
                startedAtMillis = now - (idx * 3_600_000L),
                endedAtMillis = now - (idx * 3_600_000L) + 1_500_000L,
                completed = true,
                dayKey = TimeUtils.dayKeyForMillis(now - (idx * 3_600_000L))
            )
        }
        val stats = StudyArenaEngine.computeVerifiedStats(sessions, 60, 300, 0, now)
        assertTrue("focus_champion" in stats.earnedBadgeCodes)
    }

    @Test
    fun rankEntries_filtersBlockedUsersAndHandlesAllScopes() {
        val entries = listOf(
            ArenaRankingSnapshot("u1", "Self", 0, 60, 300, 900, 5, 4, 15, 1250, "Physics", mapOf("Physics" to 400), "STUDYING", listOf("first_session")),
            ArenaRankingSnapshot("u2", "FriendAce", 1, 120, 500, 1200, 8, 6, 20, 1740, "Mathematics", mapOf("Mathematics" to 600), "STUDYING", listOf("ten_hours")),
            ArenaRankingSnapshot("u3", "BlockedUser", 2, 300, 900, 2000, 15, 10, 40, 2950, "Physics", mapOf("Physics" to 900), "ON_BREAK", listOf("fifty_hours"))
        )
        val rankedWeekly = StudyArenaEngine.rankEntries(
            entries = entries,
            scope = LeaderboardScope.WEEKLY,
            selfUid = "u1",
            friendUids = setOf("u2"),
            blockedUids = setOf("u3"),
            subjectFilter = null,
            todayKey = "2026-12-22",
            weekKey = "2026-W52",
            monthKey = "2026-12"
        )
        assertEquals(listOf("u2", "u1"), rankedWeekly.map { it.userId })

        val rankedSubject = StudyArenaEngine.rankEntries(
            entries = entries,
            scope = LeaderboardScope.SUBJECT,
            selfUid = "u1",
            friendUids = setOf("u2"),
            blockedUids = setOf("u3"),
            subjectFilter = "Physics",
            todayKey = "2026-12-22",
            weekKey = "2026-W52",
            monthKey = "2026-12"
        )
        assertEquals(listOf("u1"), rankedSubject.map { it.userId })
    }

    @Test
    fun isParticipantActive_respectsFreshPresenceWindow() {
        val now = 1_700_000_000_000L
        assertTrue(StudyArenaEngine.isParticipantActive(now - 60_000L, now))
        assertFalse(StudyArenaEngine.isParticipantActive(now - (20 * 60_000L), now))
        assertFalse(StudyArenaEngine.isParticipantActive(0L, now))
    }
}
