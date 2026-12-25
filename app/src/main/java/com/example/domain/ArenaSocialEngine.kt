package com.example.domain

import com.example.data.local.FocusSessionEntity
import java.util.Calendar
import java.util.Locale

data class ArenaAvatarOption(
    val id: String,
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val symbol: String
)

data class SocialAchievementDef(
    val code: String,
    val title: String,
    val description: String,
    val targetValue: Int,
    val tier: AchievementTier,
    val iconKey: String
)

data class StudyActivityDay(
    val dayKey: String,
    val minutes: Int,
    val intensity: Int // 0 = none, 1 = light, 2 = medium, 3 = strong, 4 = peak
)

data class MessageFilterResult(
    val isAllowed: Boolean,
    val sanitizedText: String,
    val blockedReason: String? = null
)

data class UsernameValidationResult(
    val isValid: Boolean,
    val normalized: String,
    val error: String? = null
)

data class SocialAchievementProgress(
    val def: SocialAchievementDef,
    val currentValue: Int,
    val isUnlocked: Boolean
)

enum class ProfileVisibility(val key: String, val label: String, val description: String) {
    PRIVATE("PRIVATE", "Private", "Only you can see your profile."),
    FRIENDS("FRIENDS", "Friends Only", "Only accepted friends can view details."),
    DISCOVERABLE("DISCOVERABLE", "Discoverable", "Findable by exact username or code.") ;

    companion object {
        fun fromKey(key: String): ProfileVisibility =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: FRIENDS
    }
}

enum class RelationshipStatus {
    SELF,
    BLOCKED,
    FRIENDS,
    REQUEST_SENT,
    INCOMING_REQUEST,
    NOT_FRIENDS
}

enum class FriendRequestAction {
    CREATE_NEW,
    AUTO_ACCEPT_INCOMING,
    ALREADY_PENDING_OUTGOING,
    RESEND_EXISTING,
    COOLDOWN_REJECTED,
    COOLDOWN_CANCELLED
}

enum class SocialReaction(val key: String, val label: String, val emoji: String) {
    LIKE("LIKE", "Like", "\uD83D\uDC4D"),
    CELEBRATE("CELEBRATE", "Celebrate", "\uD83C\uDF89"),
    FIRE("FIRE", "Fire", "\uD83D\uDD25"),
    TROPHY("TROPHY", "Trophy", "\uD83C\uDFC6"),
    SUPPORT("SUPPORT", "Support", "\uD83D\uDC9A");

    companion object {
        fun fromKey(key: String): SocialReaction? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

enum class ChallengeType(val key: String, val label: String, val unitLabel: String, val defaultTarget: Int, val maxTarget: Int) {
    FOCUS_SESSIONS("FOCUS_SESSIONS", "Focus Sessions", "sessions", 10, 50),
    CONSISTENCY("CONSISTENCY", "Consistency", "days", 7, 30),
    DAILY_GOAL("DAILY_GOAL", "Daily Goal", "days", 5, 30),
    WEEKLY_FOCUS("WEEKLY_FOCUS", "Weekly Focus", "mins", 300, 1200),
    SUBJECT("SUBJECT", "Subject Focus", "sessions", 6, 40),
    REVISION("REVISION", "Revision", "tasks", 5, 40),
    GROUP("GROUP", "Group Goal", "sessions", 20, 200);

    companion object {
        fun fromKey(key: String): ChallengeType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: FOCUS_SESSIONS
    }
}

enum class SocialReportContentType(val key: String, val label: String) {
    USER("USER", "User"),
    PROFILE("PROFILE", "Profile"),
    MESSAGE("MESSAGE", "Message"),
    GROUP("GROUP", "Community"),
    ROOM("ROOM", "Study Room"),
    CHALLENGE("CHALLENGE", "Challenge")
}

object ArenaSocialConstants {
    const val USERNAME_CHANGE_COOLDOWN_MILLIS = 30L * 24L * 60L * 60L * 1000L
    const val MAX_MESSAGE_LENGTH = 500
    const val MAX_GROUP_MESSAGE_LENGTH = 400
    const val MAX_BIO_LENGTH = 160
    const val MAX_PINNED_BADGES = 3
    const val DAILY_CHALLENGE_SESSION_CAP = 6 // healthy anti-burnout cap per day
    const val DAILY_CHALLENGE_MINUTES_CAP = 240 // 4h cap per day for balanced rankings

    val COMMUNITY_CATEGORIES = listOf(
        "Class 10 CBSE",
        "Class 12 Science",
        "JEE Preparation",
        "NEET Preparation",
        "Mathematics",
        "Physics",
        "Chemistry",
        "Biology",
        "English",
        "General Study",
        "Competitive Exam Preparation"
    )

    val STUDY_INTERESTS = listOf(
        "Mathematics",
        "Physics",
        "Chemistry",
        "Biology",
        "English",
        "Computer Science",
        "JEE Prep",
        "NEET Prep",
        "Board Exams",
        "Pomodoro",
        "Morning Study",
        "Revision"
    )

    val CONVERSATION_STARTERS = listOf(
        "Ready to study?",
        "Let's join a focus session.",
        "How was your study goal today?",
        "Challenge accepted!",
        "Congratulations on your achievement!"
    )

    val COMMUNITY_RULES = listOf(
        "Be respectful — no bullying, harassment, or threats.",
        "Protect privacy — never share phone numbers, addresses, emails, or passwords.",
        "Stay study-focused — no spam, external links, or sexual content.",
        "Compete kindly — celebrate progress and respect rest days.",
        "Report concerns — moderators review submitted safety reports."
    )

    val AVATARS = listOf(
        ArenaAvatarOption("leaf_emerald", "Emerald Leaf", 0xFF39C878L, 0xFF14422BL, "leaf"),
        ArenaAvatarOption("owl_forest", "Night Owl", 0xFF4FB0A0L, 0xFF123632L, "owl"),
        ArenaAvatarOption("flame_amber", "Focus Flame", 0xFFE5A44DL, 0xFF3C2A14L, "flame"),
        ArenaAvatarOption("compass_sage", "Compass", 0xFF7CCB7FL, 0xFF1B3A24L, "compass"),
        ArenaAvatarOption("crystal_teal", "Scholar Gem", 0xFF49B6C8L, 0xFF13333AL, "gem"),
        ArenaAvatarOption("sun_moss", "Morning Sun", 0xFFB8D45CL, 0xFF283416L, "sun"),
        ArenaAvatarOption("moon_pine", "Calm Moon", 0xFF8FB8D9L, 0xFF1A2938L, "moon"),
        ArenaAvatarOption("book_jade", "Study Tome", 0xFF56C48FL, 0xFF163827L, "book"),
        ArenaAvatarOption("mountain_slate", "Peak Climber", 0xFF7BA49AL, 0xFF1C2E2BL, "peak"),
        ArenaAvatarOption("star_lime", "Rising Star", 0xFF9DE065L, 0xFF1F3818L, "star"),
        ArenaAvatarOption("atom_mint", "Science Spark", 0xFF5CD1B8L, 0xFF14352FL, "atom"),
        ArenaAvatarOption("crown_gold", "Streak Crown", 0xFFD9B25FL, 0xFF352B14L, "crown")
    )

    val SOCIAL_ACHIEVEMENTS = listOf(
        SocialAchievementDef(
            code = "social_first_connection",
            title = "First Connection",
            description = "Add your first study friend through mutual consent.",
            targetValue = 1,
            tier = AchievementTier.BRONZE,
            iconKey = "friends"
        ),
        SocialAchievementDef(
            code = "social_study_partners",
            title = "Study Partners",
            description = "Join a live study room with fellow students.",
            targetValue = 1,
            tier = AchievementTier.BRONZE,
            iconKey = "room"
        ),
        SocialAchievementDef(
            code = "social_community_member",
            title = "Community Member",
            description = "Join your first study community group.",
            targetValue = 1,
            tier = AchievementTier.BRONZE,
            iconKey = "group"
        ),
        SocialAchievementDef(
            code = "social_supportive_friend",
            title = "Supportive Friend",
            description = "Celebrate 3 friend milestones in the activity feed.",
            targetValue = 3,
            tier = AchievementTier.SILVER,
            iconKey = "heart"
        ),
        SocialAchievementDef(
            code = "social_team_player",
            title = "Team Player",
            description = "Complete your first group or friend challenge.",
            targetValue = 1,
            tier = AchievementTier.SILVER,
            iconKey = "trophy"
        ),
        SocialAchievementDef(
            code = "social_challenge_accepted",
            title = "Challenge Accepted",
            description = "Participate in 5 healthy study challenges.",
            targetValue = 5,
            tier = AchievementTier.GOLD,
            iconKey = "target"
        ),
        SocialAchievementDef(
            code = "social_together_we_grow",
            title = "Together We Grow",
            description = "Complete 3 shared study goals or challenges.",
            targetValue = 3,
            tier = AchievementTier.PLATINUM,
            iconKey = "crown"
        ),
        SocialAchievementDef(
            code = "social_community_champion",
            title = "Community Champion",
            description = "Complete 5 community or friend challenges.",
            targetValue = 5,
            tier = AchievementTier.SPECIAL,
            iconKey = "star"
        )
    )

    fun avatarFor(id: String): ArenaAvatarOption =
        AVATARS.firstOrNull { it.id == id } ?: AVATARS.first()
}

object ArenaSocialEngine {

    private val RESERVED_USERNAMES = setOf(
        "admin", "administrator", "moderator", "mod", "focentra",
        "support", "system", "official", "staff", "help", "owner"
    )

    private val BLOCKED_SAFETY_TERMS = listOf(
        "kill yourself", "kys", "send nudes", "sex chat", "hate you",
        "stupid idiot", "bully", "doxx"
    )

    private val URL_REGEX = Regex("""(https?://|www\.|[a-zA-Z0-9\-]+\.(com|org|net|io|in|co|gg|me|xyz)(/\S*)?)""", RegexOption.IGNORE_CASE)
    private val EMAIL_REGEX = Regex("""[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}""")
    private val PHONE_REGEX = Regex("""(\+?\d[\d\s\-().]{7,}\d)""")

    fun deterministicPairId(uidA: String, uidB: String): String {
        val pair = listOf(uidA.trim(), uidB.trim()).sorted()
        return "${pair[0]}_${pair[1]}"
    }

    fun resolveRelationshipStatus(
        currentUserId: String,
        targetUserId: String,
        friendUids: Set<String>,
        outgoingRequestUids: Set<String>,
        incomingRequestUids: Set<String>,
        blockedUids: Set<String>
    ): RelationshipStatus = when {
        targetUserId.isBlank() || targetUserId == currentUserId -> RelationshipStatus.SELF
        targetUserId in blockedUids -> RelationshipStatus.BLOCKED
        targetUserId in friendUids -> RelationshipStatus.FRIENDS
        targetUserId in incomingRequestUids -> RelationshipStatus.INCOMING_REQUEST
        targetUserId in outgoingRequestUids -> RelationshipStatus.REQUEST_SENT
        else -> RelationshipStatus.NOT_FRIENDS
    }

    fun resolveFriendRequestAction(
        currentUserId: String,
        existingStatus: String?,
        existingSenderUid: String?,
        existingReceiverUid: String?,
        updatedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): FriendRequestAction {
        if (existingStatus.isNullOrBlank()) return FriendRequestAction.CREATE_NEW
        if (existingStatus == "PENDING") {
            return if (existingReceiverUid == currentUserId) {
                FriendRequestAction.AUTO_ACCEPT_INCOMING
            } else {
                FriendRequestAction.ALREADY_PENDING_OUTGOING
            }
        }
        if (existingStatus == "REJECTED" && updatedAtMillis > 0L && (nowMillis - updatedAtMillis) < 3_600_000L) {
            return FriendRequestAction.COOLDOWN_REJECTED
        }
        if (existingStatus == "CANCELLED" && updatedAtMillis > 0L && (nowMillis - updatedAtMillis) < 60_000L) {
            return FriendRequestAction.COOLDOWN_CANCELLED
        }
        return if (existingSenderUid == currentUserId) {
            FriendRequestAction.RESEND_EXISTING
        } else {
            FriendRequestAction.CREATE_NEW
        }
    }

    fun validateUsername(raw: String): UsernameValidationResult {
        val normalized = raw.trim().lowercase(Locale.ROOT)
        if (normalized.length < 3) {
            return UsernameValidationResult(false, normalized, "Username must be at least 3 characters.")
        }
        if (normalized.length > 20) {
            return UsernameValidationResult(false, normalized, "Username must be 20 characters or fewer.")
        }
        if (!normalized.matches(Regex("^[a-z0-9_]+$"))) {
            return UsernameValidationResult(false, normalized, "Use lowercase letters, numbers, or underscores only.")
        }
        if (normalized in RESERVED_USERNAMES) {
            return UsernameValidationResult(false, normalized, "This username is reserved.")
        }
        return UsernameValidationResult(true, normalized)
    }

    fun canChangeUsername(lastChangedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (lastChangedAtMillis <= 0L) return true
        return (nowMillis - lastChangedAtMillis) >= ArenaSocialConstants.USERNAME_CHANGE_COOLDOWN_MILLIS
    }

    fun daysUntilUsernameChange(lastChangedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        if (canChangeUsername(lastChangedAtMillis, nowMillis)) return 0
        val remaining = ArenaSocialConstants.USERNAME_CHANGE_COOLDOWN_MILLIS - (nowMillis - lastChangedAtMillis)
        return ((remaining + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(1)
    }

    fun defaultUsernameFrom(displayName: String, uid: String): String {
        val base = displayName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_]"), "").take(12)
        val suffix = uid.lowercase(Locale.ROOT).filter { it in 'a'..'z' || it in '0'..'9' }.take(4).ifBlank { "101" }
        val candidate = (base.ifBlank { "student" } + "_" + suffix).take(20)
        return if (candidate.length >= 3) candidate else "student_$suffix".take(20)
    }

    fun filterMessageSafety(rawText: String, maxLength: Int = ArenaSocialConstants.MAX_MESSAGE_LENGTH): MessageFilterResult {
        val cleaned = rawText.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) {
            return MessageFilterResult(false, "", "Message cannot be empty.")
        }
        if (cleaned.length > maxLength) {
            return MessageFilterResult(false, cleaned.take(maxLength), "Keep messages under $maxLength characters.")
        }
        if (EMAIL_REGEX.containsMatchIn(cleaned)) {
            return MessageFilterResult(false, cleaned, "Sharing email addresses isn't allowed for student safety.")
        }
        if (PHONE_REGEX.containsMatchIn(cleaned)) {
            return MessageFilterResult(false, cleaned, "Sharing phone numbers isn't allowed for student safety.")
        }
        if (URL_REGEX.containsMatchIn(cleaned)) {
            return MessageFilterResult(false, cleaned, "External links aren't allowed in study chat.")
        }
        val lower = cleaned.lowercase(Locale.ROOT)
        if (BLOCKED_SAFETY_TERMS.any { lower.contains(it) }) {
            return MessageFilterResult(false, cleaned, "Please keep messages respectful and study-focused.")
        }
        return MessageFilterResult(true, cleaned)
    }

    /**
     * Computes healthy challenge progress strictly from real persisted FocusSessionEntity records,
     * applying daily caps so extreme hours cannot distort friendly competitions.
     */
    fun computeChallengeProgressFromSessions(
        challengeType: ChallengeType,
        subject: String,
        startAtMillis: Long,
        endAtMillis: Long,
        dailyGoalMinutes: Int,
        sessions: List<FocusSessionEntity>,
        completedRevisionTasks: Int = 0
    ): Int {
        val valid = sessions
            .filter { it.actualDurationSeconds >= 60 && it.startedAtMillis in startAtMillis..endAtMillis }
            .distinctBy { if (it.id > 0L) "id:${it.id}" else "ts:${it.startedAtMillis}:${it.mode}" }

        val byDaySessions = valid.groupBy { it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) } }
        val safeDailyGoal = dailyGoalMinutes.coerceAtLeast(15)

        return when (challengeType) {
            ChallengeType.FOCUS_SESSIONS, ChallengeType.GROUP -> {
                byDaySessions.values.sumOf { dayList ->
                    dayList.count { it.completed }.coerceAtMost(ArenaSocialConstants.DAILY_CHALLENGE_SESSION_CAP)
                }
            }
            ChallengeType.SUBJECT -> {
                val subjLower = subject.trim().lowercase(Locale.ROOT)
                val matching = if (subjLower.isBlank() || subjLower == "general") valid else {
                    valid.filter { it.subjectName.trim().lowercase(Locale.ROOT) == subjLower }
                }
                matching.groupBy { it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) } }
                    .values.sumOf { dayList ->
                        dayList.count { it.completed }.coerceAtMost(ArenaSocialConstants.DAILY_CHALLENGE_SESSION_CAP)
                    }
            }
            ChallengeType.CONSISTENCY -> {
                byDaySessions.values.count { dayList ->
                    (dayList.sumOf { it.actualDurationSeconds } / 60) >= 15
                }
            }
            ChallengeType.DAILY_GOAL -> {
                byDaySessions.values.count { dayList ->
                    (dayList.sumOf { it.actualDurationSeconds } / 60) >= safeDailyGoal
                }
            }
            ChallengeType.WEEKLY_FOCUS -> {
                byDaySessions.values.sumOf { dayList ->
                    (dayList.sumOf { it.actualDurationSeconds } / 60)
                        .coerceAtMost(ArenaSocialConstants.DAILY_CHALLENGE_MINUTES_CAP)
                }
            }
            ChallengeType.REVISION -> completedRevisionTasks.coerceAtLeast(0)
        }
    }

    /**
     * Builds a 12-week study activity heatmap directly from real FocusSessionEntity records.
     */
    fun buildStudyActivityHeatmap(
        sessions: List<FocusSessionEntity>,
        days: Int = 84,
        nowMillis: Long = System.currentTimeMillis()
    ): List<StudyActivityDay> {
        val minutesByDay = sessions
            .filter { it.actualDurationSeconds >= 60 }
            .groupBy { it.dayKey.ifBlank { TimeUtils.dayKeyForMillis(it.startedAtMillis) } }
            .mapValues { (_, list) -> list.sumOf { it.actualDurationSeconds } / 60 }

        return (days - 1 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val dk = TimeUtils.dayKeyForMillis(cal.timeInMillis)
            val mins = minutesByDay[dk] ?: 0
            val intensity = when {
                mins <= 0 -> 0
                mins < 30 -> 1
                mins < 60 -> 2
                mins < 120 -> 3
                else -> 4
            }
            StudyActivityDay(dayKey = dk, minutes = mins, intensity = intensity)
        }
    }

    fun buildActiveDaysCsv(
        sessions: List<FocusSessionEntity>,
        days: Int = 84,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        return buildStudyActivityHeatmap(sessions, days, nowMillis)
            .filter { it.minutes > 0 }
            .joinToString(",") { "${it.dayKey}:${it.intensity}" }
            .take(1200)
    }

    fun parseActiveDaysCsv(csv: String): Map<String, Int> {
        if (csv.isBlank()) return emptyMap()
        return csv.split(",")
            .mapNotNull { token ->
                val parts = token.split(":")
                if (parts.size != 2) return@mapNotNull null
                val dk = parts[0].trim()
                val level = parts[1].trim().toIntOrNull()?.coerceIn(0, 4) ?: return@mapNotNull null
                if (dk.length == 10 && level > 0) dk to level else null
            }
            .toMap()
    }

    fun computeInterestMatchScore(
        myInterests: List<String>,
        mySubjects: List<String>,
        otherInterests: List<String>,
        otherSubjects: List<String>
    ): Int {
        val mine = (myInterests + mySubjects).map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
        val theirs = (otherInterests + otherSubjects).map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
        if (mine.isEmpty() || theirs.isEmpty()) return 0
        return mine.intersect(theirs).size
    }

    fun evaluateSocialAchievements(
        friendCount: Int,
        joinedRoomsCount: Int,
        joinedGroupsCount: Int,
        reactionsGivenCount: Int,
        challengesParticipatedCount: Int,
        challengesCompletedCount: Int
    ): List<SocialAchievementProgress> {
        val values = mapOf(
            "social_first_connection" to friendCount,
            "social_study_partners" to joinedRoomsCount,
            "social_community_member" to joinedGroupsCount,
            "social_supportive_friend" to reactionsGivenCount,
            "social_team_player" to challengesCompletedCount,
            "social_challenge_accepted" to challengesParticipatedCount,
            "social_together_we_grow" to challengesCompletedCount,
            "social_community_champion" to challengesCompletedCount
        )
        return ArenaSocialConstants.SOCIAL_ACHIEVEMENTS.map { def ->
            val current = (values[def.code] ?: 0).coerceAtLeast(0)
            SocialAchievementProgress(
                def = def,
                currentValue = current,
                isUnlocked = current >= def.targetValue
            )
        }
    }

    fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (timestampMillis <= 0L) return ""
        val diffSec = ((nowMillis - timestampMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "Just now"
            diffSec < 3600L -> "${diffSec / 60L}m ago"
            diffSec < 86_400L -> "${diffSec / 3600L}h ago"
            diffSec < 7L * 86_400L -> "${diffSec / 86_400L}d ago"
            else -> java.text.SimpleDateFormat("MMM d", Locale.getDefault()).format(java.util.Date(timestampMillis))
        }
    }

    /**
     * Generates a balanced group score from completed focus sessions, goals, and streak consistency.
     * Applies daily caps so excessive hours never dominate.
     */
    fun computeHealthyGroupScore(weeklyMinutes: Int, streakDays: Int, goalsCompleted: Int): Int {
        val cappedWeeklyMins = weeklyMinutes.coerceIn(0, ArenaSocialConstants.DAILY_CHALLENGE_MINUTES_CAP * 7)
        val consistencyBonus = streakDays.coerceIn(0, 30) * 15
        val goalBonus = goalsCompleted.coerceIn(0, 14) * 35
        return cappedWeeklyMins + consistencyBonus + goalBonus
    }
}
