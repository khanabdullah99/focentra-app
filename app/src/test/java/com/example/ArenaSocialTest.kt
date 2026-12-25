package com.example

import com.example.data.local.FocusSessionEntity
import com.example.domain.ArenaSocialConstants
import com.example.domain.ArenaSocialEngine
import com.example.domain.ChallengeType
import com.example.domain.FriendRequestAction
import com.example.domain.RelationshipStatus
import com.example.domain.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ArenaSocialTest {

    @Test
    fun usernameValidationAndCooldownWorkCorrectly() {
        assertTrue(ArenaSocialEngine.validateUsername("aarav_study12").isValid)
        assertFalse(ArenaSocialEngine.validateUsername("ab").isValid)
        assertFalse(ArenaSocialEngine.validateUsername("admin").isValid)
        assertFalse(ArenaSocialEngine.validateUsername("focentra").isValid)
        assertFalse(ArenaSocialEngine.validateUsername("bad user!").isValid)

        val now = 1_750_000_000_000L
        assertTrue(ArenaSocialEngine.canChangeUsername(0L, now))
        assertFalse(ArenaSocialEngine.canChangeUsername(now - 5L * 86_400_000L, now))
        assertEquals(25, ArenaSocialEngine.daysUntilUsernameChange(now - 5L * 86_400_000L, now))
        assertTrue(ArenaSocialEngine.canChangeUsername(now - 31L * 86_400_000L, now))
    }

    @Test
    fun messageSafetyFilterBlocksPiiLinksAndHarassment() {
        assertTrue(ArenaSocialEngine.filterMessageSafety("Great job finishing Physics today!").isAllowed)
        assertFalse(ArenaSocialEngine.filterMessageSafety("").isAllowed)
        assertFalse(ArenaSocialEngine.filterMessageSafety("Email me at test@example.com").isAllowed)
        assertFalse(ArenaSocialEngine.filterMessageSafety("Call me on 9876543210").isAllowed)
        assertFalse(ArenaSocialEngine.filterMessageSafety("Join https://example.com/chat").isAllowed)
        assertFalse(ArenaSocialEngine.filterMessageSafety("check discord.gg/abc").isAllowed)
        assertFalse(ArenaSocialEngine.filterMessageSafety("a".repeat(501)).isAllowed)
        assertFalse(ArenaSocialEngine.filterMessageSafety("you are such a bully").isAllowed)
    }

    @Test
    fun deterministicPairIdIsOrderIndependent() {
        assertEquals(
            ArenaSocialEngine.deterministicPairId("uid_alpha", "uid_beta"),
            ArenaSocialEngine.deterministicPairId("uid_beta", "uid_alpha")
        )
    }

    @Test
    fun challengeProgressAppliesHealthyDailyCaps() {
        val now = System.currentTimeMillis()
        val dk = TimeUtils.dayKeyForMillis(now)
        // 10 completed 45-min sessions on the same day -> capped at DAILY_CHALLENGE_SESSION_CAP (6)
        // and DAILY_CHALLENGE_MINUTES_CAP (240)
        val sessions = (1..10).map { i ->
            FocusSessionEntity(
                id = i.toLong(),
                subjectId = 1L,
                subjectName = "Physics",
                mode = "COUNTDOWN",
                blockingMode = "NORMAL",
                targetDurationSeconds = 2700,
                actualDurationSeconds = 2700,
                startedAtMillis = now - i * 1000L,
                endedAtMillis = now - i * 1000L + 2700_000L,
                completed = true,
                dayKey = dk
            )
        }

        val focusCount = ArenaSocialEngine.computeChallengeProgressFromSessions(
            ChallengeType.FOCUS_SESSIONS, "Physics", now - 86_400_000L, now + 86_400_000L, 60, sessions
        )
        assertEquals(ArenaSocialConstants.DAILY_CHALLENGE_SESSION_CAP, focusCount)

        val subjectCount = ArenaSocialEngine.computeChallengeProgressFromSessions(
            ChallengeType.SUBJECT, "Chemistry", now - 86_400_000L, now + 86_400_000L, 60, sessions
        )
        assertEquals(0, subjectCount)

        val weeklyMins = ArenaSocialEngine.computeChallengeProgressFromSessions(
            ChallengeType.WEEKLY_FOCUS, "General", now - 86_400_000L, now + 86_400_000L, 60, sessions
        )
        assertEquals(ArenaSocialConstants.DAILY_CHALLENGE_MINUTES_CAP, weeklyMins)

        val consistencyDays = ArenaSocialEngine.computeChallengeProgressFromSessions(
            ChallengeType.CONSISTENCY, "General", now - 86_400_000L, now + 86_400_000L, 60, sessions
        )
        assertEquals(1, consistencyDays)

        val dailyGoalDays = ArenaSocialEngine.computeChallengeProgressFromSessions(
            ChallengeType.DAILY_GOAL, "General", now - 86_400_000L, now + 86_400_000L, 60, sessions
        )
        assertEquals(1, dailyGoalDays)

        val revisionCount = ArenaSocialEngine.computeChallengeProgressFromSessions(
            ChallengeType.REVISION, "General", now - 86_400_000L, now + 86_400_000L, 60, sessions, completedRevisionTasks = 4
        )
        assertEquals(4, revisionCount)
    }

    @Test
    fun heatmapAndCsvRoundTripPreserveActiveIntensities() {
        val now = System.currentTimeMillis()
        val dk = TimeUtils.dayKeyForMillis(now)
        val sessions = listOf(
            FocusSessionEntity(
                id = 1L,
                subjectName = "Math",
                mode = "COUNTDOWN",
                blockingMode = "NORMAL",
                targetDurationSeconds = 5400,
                actualDurationSeconds = 5400, // 90 mins -> intensity 3
                startedAtMillis = now - 3600_000L,
                endedAtMillis = now,
                completed = true,
                dayKey = dk
            )
        )
        val heatmap = ArenaSocialEngine.buildStudyActivityHeatmap(sessions, days = 84, nowMillis = now)
        assertEquals(84, heatmap.size)
        assertEquals(3, heatmap.last().intensity)

        val csv = ArenaSocialEngine.buildActiveDaysCsv(sessions, days = 84, nowMillis = now)
        val parsed = ArenaSocialEngine.parseActiveDaysCsv(csv)
        assertEquals(3, parsed[dk])
    }

    @Test
    fun interestMatchSocialAchievementsAndHealthyScore() {
        assertEquals(
            2,
            ArenaSocialEngine.computeInterestMatchScore(
                listOf("Physics", "Pomodoro"), listOf("Mathematics"),
                listOf("physics", "JEE Prep"), listOf("Mathematics")
            )
        )

        val eval = ArenaSocialEngine.evaluateSocialAchievements(
            friendCount = 1,
            joinedRoomsCount = 1,
            joinedGroupsCount = 1,
            reactionsGivenCount = 3,
            challengesParticipatedCount = 5,
            challengesCompletedCount = 3
        )
        assertEquals(8, eval.size)
        assertTrue(eval.first { it.def.code == "social_first_connection" }.isUnlocked)
        assertTrue(eval.first { it.def.code == "social_supportive_friend" }.isUnlocked)
        assertTrue(eval.first { it.def.code == "social_together_we_grow" }.isUnlocked)
        assertFalse(eval.first { it.def.code == "social_community_champion" }.isUnlocked)

        val cappedScore = ArenaSocialEngine.computeHealthyGroupScore(weeklyMinutes = 99999, streakDays = 100, goalsCompleted = 50)
        assertEquals(240 * 7 + 30 * 15 + 14 * 35, cappedScore)
    }

    @Test
    fun resolveRelationshipStatusHandlesAllSixStatesAndPrecedence() {
        val me = "uid_me"
        assertEquals(
            RelationshipStatus.SELF,
            ArenaSocialEngine.resolveRelationshipStatus(me, me, setOf(me), emptySet(), emptySet(), emptySet())
        )
        assertEquals(
            RelationshipStatus.SELF,
            ArenaSocialEngine.resolveRelationshipStatus(me, "  ", emptySet(), emptySet(), emptySet(), emptySet())
        )
        assertEquals(
            RelationshipStatus.BLOCKED,
            ArenaSocialEngine.resolveRelationshipStatus(me, "u_blk", setOf("u_blk"), emptySet(), emptySet(), setOf("u_blk"))
        )
        assertEquals(
            RelationshipStatus.FRIENDS,
            ArenaSocialEngine.resolveRelationshipStatus(me, "u_fr", setOf("u_fr"), setOf("u_fr"), emptySet(), emptySet())
        )
        assertEquals(
            RelationshipStatus.INCOMING_REQUEST,
            ArenaSocialEngine.resolveRelationshipStatus(me, "u_in", emptySet(), emptySet(), setOf("u_in"), emptySet())
        )
        assertEquals(
            RelationshipStatus.REQUEST_SENT,
            ArenaSocialEngine.resolveRelationshipStatus(me, "u_out", emptySet(), setOf("u_out"), emptySet(), emptySet())
        )
        assertEquals(
            RelationshipStatus.NOT_FRIENDS,
            ArenaSocialEngine.resolveRelationshipStatus(me, "u_new", emptySet(), emptySet(), emptySet(), emptySet())
        )
    }

    @Test
    fun resolveFriendRequestActionHandlesMutualRequestsAndCooldowns() {
        val me = "uid_alice"
        val peer = "uid_bob"
        val now = 1_750_000_000_000L

        // No existing request -> create new
        assertEquals(
            FriendRequestAction.CREATE_NEW,
            ArenaSocialEngine.resolveFriendRequestAction(me, null, null, null, 0L, now)
        )
        // Simultaneous mutual request: peer already sent a PENDING request to me -> auto-accept
        assertEquals(
            FriendRequestAction.AUTO_ACCEPT_INCOMING,
            ArenaSocialEngine.resolveFriendRequestAction(me, "PENDING", peer, me, now - 10_000L, now)
        )
        // I already sent a PENDING request -> do not duplicate
        assertEquals(
            FriendRequestAction.ALREADY_PENDING_OUTGOING,
            ArenaSocialEngine.resolveFriendRequestAction(me, "PENDING", me, peer, now - 10_000L, now)
        )
        // Recently rejected -> cooldown enforced
        assertEquals(
            FriendRequestAction.COOLDOWN_REJECTED,
            ArenaSocialEngine.resolveFriendRequestAction(me, "REJECTED", me, peer, now - 600_000L, now)
        )
        // Rejected over 1 hour ago -> allowed to resend existing doc
        assertEquals(
            FriendRequestAction.RESEND_EXISTING,
            ArenaSocialEngine.resolveFriendRequestAction(me, "REJECTED", me, peer, now - 3_700_000L, now)
        )
        // Recently cancelled -> cooldown enforced
        assertEquals(
            FriendRequestAction.COOLDOWN_CANCELLED,
            ArenaSocialEngine.resolveFriendRequestAction(me, "CANCELLED", me, peer, now - 15_000L, now)
        )
        // Cancelled over 60 seconds ago, previously sent by peer -> create fresh doc
        assertEquals(
            FriendRequestAction.CREATE_NEW,
            ArenaSocialEngine.resolveFriendRequestAction(me, "CANCELLED", peer, me, now - 90_000L, now)
        )
    }
}
