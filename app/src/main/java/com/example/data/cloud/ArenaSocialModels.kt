package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ArenaProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "Student",
    val avatarId: String = "leaf_emerald",
    val bio: String = "",
    val friendCode: String = "",
    val interests: List<String> = emptyList(),
    val subjects: List<String> = emptyList(),
    val pinnedBadges: List<String> = emptyList(),
    val visibility: String = "FRIENDS",
    val shareStreak: Boolean = true,
    val shareActivity: Boolean = true,
    val shareInRankings: Boolean = true,
    val currentStreak: Long = 0L,
    val highestStreak: Long = 0L,
    val totalFocusMinutes: Long = 0L,
    val completedSessions: Long = 0L,
    val weeklyFocusMinutes: Long = 0L,
    val goalsCompleted: Long = 0L,
    val unlockedAchievementCount: Long = 0L,
    val activeDaysCsv: String = "",
    val friendCount: Long = 0L,
    val accountStatus: String = "ACTIVE",
    val joinedAtMillis: Long = 0L,
    val usernameChangedAtMillis: Long = 0L,
    val rulesAcceptedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaUsernamePreview(
    @DocumentId val username: String = "",
    val userId: String = "",
    val displayName: String = "Student",
    val avatarId: String = "leaf_emerald",
    val friendCode: String = "",
    val discoverable: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class ArenaFriendRequestDoc(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "Student",
    val senderUsername: String = "",
    val senderAvatarId: String = "leaf_emerald",
    val senderCode: String = "",
    val receiverUid: String = "",
    val receiverName: String = "Student",
    val receiverUsername: String = "",
    val receiverAvatarId: String = "leaf_emerald",
    val receiverCode: String = "",
    val participantUids: List<String> = emptyList(),
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaFriendshipDoc(
    @DocumentId val id: String = "",
    val userIds: List<String> = emptyList(),
    val names: Map<String, String> = emptyMap(),
    val usernames: Map<String, String> = emptyMap(),
    val avatars: Map<String, String> = emptyMap(),
    val codes: Map<String, String> = emptyMap(),
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun otherUid(myUid: String): String = userIds.firstOrNull { it != myUid }.orEmpty()
    fun otherName(myUid: String): String = names[otherUid(myUid)] ?: "Student"
    fun otherUsername(myUid: String): String = usernames[otherUid(myUid)].orEmpty()
    fun otherAvatar(myUid: String): String = avatars[otherUid(myUid)] ?: "leaf_emerald"
    fun otherCode(myUid: String): String = codes[otherUid(myUid)].orEmpty()
}

@Keep
@IgnoreExtraProperties
data class ArenaConversationDoc(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantAvatars: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderUid: String = "",
    val lastMessageAtMillis: Long = 0L,
    val readByMillis: Map<String, Long> = emptyMap(),
    val blockedBy: List<String> = emptyList(),
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherUid(myUid: String): String = participantIds.firstOrNull { it != myUid }.orEmpty()
    fun otherName(myUid: String): String = participantNames[otherUid(myUid)] ?: "Student"
    fun otherAvatar(myUid: String): String = participantAvatars[otherUid(myUid)] ?: "leaf_emerald"
    fun isUnreadFor(myUid: String): Boolean =
        lastSenderUid.isNotBlank() &&
            lastSenderUid != myUid &&
            lastMessageAtMillis > (readByMillis[myUid] ?: 0L)
}

@Keep
@IgnoreExtraProperties
data class ArenaMessageDoc(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderUid: String = "",
    val senderName: String = "Student",
    val text: String = "",
    val messageType: String = "TEXT",
    val memberUids: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val moderationStatus: String = "CLEAN",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaGroupDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val avatarKey: String = "book_jade",
    val description: String = "",
    val category: String = "General Study",
    val subject: String = "General",
    val ownerId: String = "",
    val ownerName: String = "Student",
    val rulesText: String = "",
    val announcement: String = "",
    val inviteCode: String = "",
    val visibility: String = "PUBLIC",
    val memberLimit: Long = 30L,
    val memberCount: Long = 1L,
    val memberUids: List<String> = emptyList(),
    val moderatorUids: List<String> = emptyList(),
    val pendingUids: List<String> = emptyList(),
    val bannedUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberScores: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaGroupMessageDoc(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val senderUid: String = "",
    val senderName: String = "Student",
    val text: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaChallengeDoc(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "Student",
    val title: String = "",
    val description: String = "",
    val challengeType: String = "FOCUS_SESSIONS",
    val subject: String = "General",
    val groupId: String? = null,
    val targetValue: Long = 10L,
    val visibility: String = "FRIENDS",
    val startAtMillis: Long = 0L,
    val endAtMillis: Long = 0L,
    val participantUids: List<String> = emptyList(),
    val invitedUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantProgress: Map<String, Long> = emptyMap(),
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaActivityDoc(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "Student",
    val actorAvatarId: String = "leaf_emerald",
    val activityType: String = "MILESTONE",
    val summary: String = "",
    val badgeCode: String? = null,
    val visibility: String = "FRIENDS",
    val audienceUids: List<String> = emptyList(),
    val reactionCounts: Map<String, Long> = emptyMap(),
    val reactedBy: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaNotificationDoc(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val senderUid: String = "",
    val senderName: String = "Student",
    val eventType: String = "MILESTONE",
    val title: String = "",
    val body: String = "",
    val relatedEntityId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaReportDoc(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val reportedUid: String = "",
    val roomId: String? = null,
    val contentType: String? = null,
    val contentRef: String? = null,
    val reason: String = "OTHER",
    val note: String? = null,
    val status: String = "SUBMITTED",
    val moderatorNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)
