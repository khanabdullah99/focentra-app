package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ArenaParticipantState(
    val nickname: String = "Student",
    val status: String = "STUDYING",
    val subject: String = "General",
    val avatarColorIndex: Long = 0L,
    val joinedAtMillis: Long = 0L,
    val lastSeenMillis: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "nickname" to nickname,
        "status" to status,
        "subject" to subject,
        "avatarColorIndex" to avatarColorIndex.coerceIn(0L, 7L),
        "joinedAtMillis" to joinedAtMillis.coerceAtLeast(0L),
        "lastSeenMillis" to lastSeenMillis.coerceAtLeast(0L)
    )

    companion object {
        fun fromRaw(raw: Any?): ArenaParticipantState? {
            val map = raw as? Map<*, *> ?: return null
            return ArenaParticipantState(
                nickname = (map["nickname"] as? String)?.ifBlank { "Student" } ?: "Student",
                status = (map["status"] as? String)?.ifBlank { "STUDYING" } ?: "STUDYING",
                subject = (map["subject"] as? String)?.ifBlank { "General" } ?: "General",
                avatarColorIndex = (map["avatarColorIndex"] as? Number)?.toLong() ?: 0L,
                joinedAtMillis = (map["joinedAtMillis"] as? Number)?.toLong() ?: 0L,
                lastSeenMillis = (map["lastSeenMillis"] as? Number)?.toLong() ?: 0L
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ArenaCloudRoom(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "General Study",
    val subject: String = "General",
    val examTag: String = "General",
    val hostUid: String = "",
    val hostNickname: String = "Student",
    val durationMinutes: Long = 50L,
    val privateRoom: Boolean = false,
    val featured: Boolean = false,
    val status: String = "OPEN",
    val memberUids: List<String> = emptyList(),
    val bannedUids: List<String> = emptyList(),
    val participants: Map<String, ArenaParticipantState> = emptyMap(),
    val participantCount: Long = 0L,
    val timerDurationSeconds: Long = 3000L,
    @ServerTimestamp val timerStartedAt: Timestamp? = null,
    val timerEndsAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaInvitePreview(
    @DocumentId val code: String = "",
    val roomId: String = "",
    val roomName: String = "",
    val category: String = "General Study",
    val subject: String = "General",
    val examTag: String = "General",
    val durationMinutes: Long = 50L,
    val hostUid: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaReactionItem(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderUid: String = "",
    val senderNickname: String = "Student",
    val reactionKey: String = "FOCUS_FIRE",
    val targetNickname: String? = null,
    val privateRoom: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaLeaderboardDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nickname: String = "Student",
    val avatarColorIndex: Long = 0L,
    val friendCode: String = "",
    val dailyMinutes: Long = 0L,
    val weeklyMinutes: Long = 0L,
    val monthlyMinutes: Long = 0L,
    val dailyKey: String = "",
    val weekKey: String = "",
    val monthKey: String = "",
    val streakDays: Long = 0L,
    val goalsCompleted: Long = 0L,
    val totalFocusHours: Long = 0L,
    val score: Long = 0L,
    val topSubject: String = "General",
    val subjectMinutes: Map<String, Long> = emptyMap(),
    val badges: List<String> = emptyList(),
    val status: String = "OFFLINE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaFriendDoc(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val friendNickname: String = "Student",
    val friendCode: String = "",
    val avatarColorIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaSafetyDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockedUids: List<String> = emptyList(),
    val dmsDisabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
