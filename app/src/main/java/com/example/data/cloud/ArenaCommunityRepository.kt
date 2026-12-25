package com.example.data.cloud

import com.example.domain.ArenaSocialConstants
import com.example.domain.ArenaSocialEngine
import com.example.domain.ChallengeType
import com.example.domain.SocialReaction
import com.example.domain.StudyArenaEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore repository for Focentra Arena Study Communities (groups),
 * healthy Study Challenges, and the positive-only Activity Feed.
 */
class ArenaCommunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google to use Focentra Arena.")

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"

    // --- Parsers ---

    private fun parseGroup(doc: DocumentSnapshot): ArenaGroupDoc? {
        if (!doc.exists()) return null
        return ArenaGroupDoc(
            id = doc.id,
            name = doc.getString("name").orEmpty(),
            avatarKey = doc.getString("avatarKey") ?: "book_jade",
            description = doc.getString("description").orEmpty(),
            category = doc.getString("category") ?: "General Study",
            subject = doc.getString("subject") ?: "General",
            ownerId = doc.getString("ownerId").orEmpty(),
            ownerName = doc.getString("ownerName") ?: "Student",
            rulesText = doc.getString("rulesText").orEmpty(),
            announcement = doc.getString("announcement").orEmpty(),
            inviteCode = doc.getString("inviteCode").orEmpty(),
            visibility = doc.getString("visibility") ?: "PUBLIC",
            memberLimit = (doc.get("memberLimit") as? Number)?.toLong() ?: 30L,
            memberCount = (doc.get("memberCount") as? Number)?.toLong() ?: 1L,
            memberUids = doc.stringList("memberUids"),
            moderatorUids = doc.stringList("moderatorUids"),
            pendingUids = doc.stringList("pendingUids"),
            bannedUids = doc.stringList("bannedUids"),
            memberNames = doc.stringMap("memberNames"),
            memberScores = doc.longMap("memberScores"),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseGroupMessage(doc: DocumentSnapshot): ArenaGroupMessageDoc? {
        if (!doc.exists()) return null
        return ArenaGroupMessageDoc(
            id = doc.id,
            groupId = doc.getString("groupId").orEmpty(),
            senderUid = doc.getString("senderUid").orEmpty(),
            senderName = doc.getString("senderName") ?: "Student",
            text = doc.getString("text").orEmpty(),
            memberUids = doc.stringList("memberUids"),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseChallenge(doc: DocumentSnapshot): ArenaChallengeDoc? {
        if (!doc.exists()) return null
        return ArenaChallengeDoc(
            id = doc.id,
            creatorId = doc.getString("creatorId").orEmpty(),
            creatorName = doc.getString("creatorName") ?: "Student",
            title = doc.getString("title").orEmpty(),
            description = doc.getString("description").orEmpty(),
            challengeType = doc.getString("challengeType") ?: "FOCUS_SESSIONS",
            subject = doc.getString("subject") ?: "General",
            groupId = doc.getString("groupId"),
            targetValue = (doc.get("targetValue") as? Number)?.toLong() ?: 10L,
            visibility = doc.getString("visibility") ?: "FRIENDS",
            startAtMillis = (doc.get("startAtMillis") as? Number)?.toLong() ?: 0L,
            endAtMillis = (doc.get("endAtMillis") as? Number)?.toLong() ?: 0L,
            participantUids = doc.stringList("participantUids"),
            invitedUids = doc.stringList("invitedUids"),
            participantNames = doc.stringMap("participantNames"),
            participantProgress = doc.longMap("participantProgress"),
            status = doc.getString("status") ?: "ACTIVE",
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseActivity(doc: DocumentSnapshot): ArenaActivityDoc? {
        if (!doc.exists()) return null
        return ArenaActivityDoc(
            id = doc.id,
            actorUid = doc.getString("actorUid").orEmpty(),
            actorName = doc.getString("actorName") ?: "Student",
            actorAvatarId = doc.getString("actorAvatarId") ?: "leaf_emerald",
            activityType = doc.getString("activityType") ?: "MILESTONE",
            summary = doc.getString("summary").orEmpty(),
            badgeCode = doc.getString("badgeCode"),
            visibility = doc.getString("visibility") ?: "FRIENDS",
            audienceUids = doc.stringList("audienceUids"),
            reactionCounts = doc.longMap("reactionCounts"),
            reactedBy = doc.stringMap("reactedBy"),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    // --- Listeners ---

    fun observePublicGroups(): Flow<List<ArenaGroupDoc>> =
        db.collection("arena_groups")
            .whereEqualTo("visibility", "PUBLIC")
            .limit(40)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { parseGroup(it) }
                    .sortedByDescending { it.memberCount }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_groups?visibility=PUBLIC")
                throw e
            }

    fun observeMyGroups(uid: String): Flow<List<ArenaGroupDoc>> =
        db.collection("arena_groups")
            .whereArrayContains("memberUids", uid)
            .limit(30)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { parseGroup(it) }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_groups?member=$uid")
                throw e
            }

    fun observeGroupMessages(groupId: String, uid: String): Flow<List<ArenaGroupMessageDoc>> =
        db.collection("arena_groups").document(groupId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .limit(50)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { parseGroupMessage(it) }
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_groups/$groupId/messages")
                throw e
            }

    fun observeMyChallenges(uid: String): Flow<List<ArenaChallengeDoc>> =
        db.collection("arena_challenges")
            .whereArrayContains("participantUids", uid)
            .limit(40)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { parseChallenge(it) } }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_challenges?participant=$uid")
                throw e
            }

    fun observeInvitedChallenges(uid: String): Flow<List<ArenaChallengeDoc>> =
        db.collection("arena_challenges")
            .whereArrayContains("invitedUids", uid)
            .limit(20)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { parseChallenge(it) } }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_challenges?invited=$uid")
                throw e
            }

    fun observePublicChallenges(): Flow<List<ArenaChallengeDoc>> =
        db.collection("arena_challenges")
            .whereEqualTo("visibility", "PUBLIC")
            .limit(30)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { parseChallenge(it) } }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_challenges?visibility=PUBLIC")
                throw e
            }

    fun observeFriendActivity(uid: String): Flow<List<ArenaActivityDoc>> =
        db.collection("arena_activity")
            .whereArrayContains("audienceUids", uid)
            .limit(40)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { parseActivity(it) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_activity?audience=$uid")
                throw e
            }

    fun observePublicActivity(): Flow<List<ArenaActivityDoc>> =
        db.collection("arena_activity")
            .whereEqualTo("visibility", "PUBLIC")
            .limit(30)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { parseActivity(it) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_activity?visibility=PUBLIC")
                throw e
            }

    // --- Group Actions ---

    suspend fun createGroup(
        ownerName: String,
        name: String,
        avatarKey: String,
        description: String,
        category: String,
        subject: String,
        rulesText: String,
        isPrivate: Boolean,
        memberLimit: Int,
        initialScore: Int
    ): Result<String> = runCatchingFirestore(OperationType.CREATE, "arena_groups") {
        val uid = requireUid()
        val safeName = name.trim().take(50)
        if (safeName.length < 3) throw IllegalArgumentException("Community name must be at least 3 characters.")
        val safeOwner = ownerName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
        val groupId = newId("grp")
        val payload = mapOf(
            "name" to safeName,
            "avatarKey" to avatarKey.take(24),
            "description" to description.trim().take(240),
            "category" to category.take(40).ifBlank { "General Study" },
            "subject" to subject.take(40).ifBlank { "General" },
            "ownerId" to uid,
            "ownerName" to safeOwner,
            "rulesText" to rulesText.trim().take(400),
            "announcement" to "",
            "inviteCode" to StudyArenaEngine.generateShareCode(),
            "visibility" to if (isPrivate) "PRIVATE" else "PUBLIC",
            "memberLimit" to memberLimit.coerceIn(5, 50).toLong(),
            "memberCount" to 1L,
            "memberUids" to listOf(uid),
            "moderatorUids" to emptyList<String>(),
            "pendingUids" to emptyList<String>(),
            "bannedUids" to emptyList<String>(),
            "memberNames" to mapOf(uid to safeOwner),
            "memberScores" to mapOf(uid to initialScore.coerceAtLeast(0).toLong()),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("arena_groups").document(groupId).set(payload).await()
        groupId
    }

    suspend fun joinPublicGroup(group: ArenaGroupDoc, myName: String, myScore: Int): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_groups/${group.id}") {
            val uid = requireUid()
            if (uid in group.bannedUids) throw IllegalStateException("You cannot join this community.")
            if (uid in group.memberUids) return@runCatchingFirestore
            if (group.memberUids.size >= group.memberLimit) throw IllegalStateException("This community is full.")
            val members = (group.memberUids + uid).distinct()
            val names = group.memberNames.toMutableMap().apply { put(uid, myName.trim().take(28).ifBlank { "Student" }) }
            val scores = group.memberScores.toMutableMap().apply { put(uid, myScore.coerceAtLeast(0).toLong()) }
            db.collection("arena_groups").document(group.id).update(
                mapOf(
                    "memberUids" to members,
                    "memberCount" to members.size.toLong(),
                    "memberNames" to names,
                    "memberScores" to scores,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun requestPrivateGroupJoin(group: ArenaGroupDoc): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_groups/${group.id}") {
            val uid = requireUid()
            if (uid in group.bannedUids) throw IllegalStateException("You cannot request to join this community.")
            val pending = (group.pendingUids + uid).distinct().take(30)
            db.collection("arena_groups").document(group.id).update(
                mapOf("pendingUids" to pending, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun approveGroupMember(group: ArenaGroupDoc, targetUid: String, approve: Boolean): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_groups/${group.id}") {
            requireUid()
            val pending = group.pendingUids.filterNot { it == targetUid }
            val members = if (approve && group.memberUids.size < group.memberLimit) {
                (group.memberUids + targetUid).distinct()
            } else {
                group.memberUids
            }
            val resolvedName = if (approve && !group.memberNames.containsKey(targetUid)) {
                runCatching {
                    db.collection("arena_profiles").document(targetUid).get().await()
                        .getString("displayName")?.take(28)?.ifBlank { null }
                }.getOrNull() ?: "Student"
            } else null
            val names = group.memberNames.toMutableMap().apply {
                if (approve && resolvedName != null) put(targetUid, resolvedName)
            }
            val scores = group.memberScores.toMutableMap().apply { if (approve && !containsKey(targetUid)) put(targetUid, 0L) }
            db.collection("arena_groups").document(group.id).update(
                mapOf(
                    "pendingUids" to pending,
                    "memberUids" to members,
                    "memberCount" to members.size.toLong(),
                    "memberNames" to names,
                    "memberScores" to scores,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun setGroupModerator(group: ArenaGroupDoc, targetUid: String, isMod: Boolean): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_groups/${group.id}") {
            val uid = requireUid()
            if (group.ownerId != uid) throw IllegalStateException("Only the group owner can change moderator roles.")
            val mods = if (isMod) (group.moderatorUids + targetUid).distinct().take(10) else group.moderatorUids.filterNot { it == targetUid }
            db.collection("arena_groups").document(group.id).update(
                mapOf("moderatorUids" to mods, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun postGroupAnnouncement(group: ArenaGroupDoc, announcement: String): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_groups/${group.id}") {
            requireUid()
            val filter = if (announcement.isBlank()) null else ArenaSocialEngine.filterMessageSafety(announcement, 240)
            if (filter != null && !filter.isAllowed) throw IllegalArgumentException(filter.blockedReason ?: "Announcement blocked.")
            db.collection("arena_groups").document(group.id).update(
                mapOf("announcement" to (filter?.sanitizedText ?: ""), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun removeOrBanGroupMember(group: ArenaGroupDoc, targetUid: String, ban: Boolean): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_groups/${group.id}") {
            requireUid()
            if (targetUid == group.ownerId) throw IllegalArgumentException("The group owner cannot be removed.")
            val members = group.memberUids.filterNot { it == targetUid }
            val mods = group.moderatorUids.filterNot { it == targetUid }
            val banned = if (ban) (group.bannedUids + targetUid).distinct().take(50) else group.bannedUids
            val names = group.memberNames.toMutableMap().apply { remove(targetUid) }
            val scores = group.memberScores.toMutableMap().apply { remove(targetUid) }
            db.collection("arena_groups").document(group.id).update(
                mapOf(
                    "memberUids" to members,
                    "memberCount" to members.size.coerceAtLeast(1).toLong(),
                    "moderatorUids" to mods,
                    "bannedUids" to banned,
                    "memberNames" to names,
                    "memberScores" to scores,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun leaveGroup(group: ArenaGroupDoc): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_groups/${group.id}") {
            val uid = requireUid()
            if (uid == group.ownerId) throw IllegalStateException("Transfer or delete the community before leaving.")
            val members = group.memberUids.filterNot { it == uid }
            val mods = group.moderatorUids.filterNot { it == uid }
            val names = group.memberNames.toMutableMap().apply { remove(uid) }
            val scores = group.memberScores.toMutableMap().apply { remove(uid) }
            db.collection("arena_groups").document(group.id).update(
                mapOf(
                    "memberUids" to members,
                    "memberCount" to members.size.coerceAtLeast(1).toLong(),
                    "moderatorUids" to mods,
                    "memberNames" to names,
                    "memberScores" to scores,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun syncMyGroupScore(group: ArenaGroupDoc, myName: String, myScore: Int): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_groups/${group.id}") {
            val uid = requireUid()
            if (uid !in group.memberUids) return@runCatchingFirestore
            val names = group.memberNames.toMutableMap().apply { put(uid, myName.trim().take(28).ifBlank { "Student" }) }
            val scores = group.memberScores.toMutableMap().apply { put(uid, myScore.coerceAtLeast(0).toLong()) }
            db.collection("arena_groups").document(group.id).update(
                mapOf("memberNames" to names, "memberScores" to scores, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun sendGroupMessage(group: ArenaGroupDoc, senderName: String, rawText: String): Result<Unit> =
        runCatchingFirestore(OperationType.CREATE, "arena_groups/${group.id}/messages") {
            val uid = requireUid()
            if (uid !in group.memberUids) throw IllegalStateException("Join this community to post in discussion.")
            val filter = ArenaSocialEngine.filterMessageSafety(rawText, ArenaSocialConstants.MAX_GROUP_MESSAGE_LENGTH)
            if (!filter.isAllowed) throw IllegalArgumentException(filter.blockedReason ?: "Message blocked by safety filter.")
            val safeName = senderName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
            db.collection("arena_groups").document(group.id).collection("messages").document(newId("gmsg")).set(
                mapOf(
                    "groupId" to group.id,
                    "senderUid" to uid,
                    "senderName" to safeName,
                    "text" to filter.sanitizedText,
                    "memberUids" to group.memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    // --- Challenges ---

    suspend fun createChallenge(
        creatorName: String,
        title: String,
        description: String,
        challengeType: ChallengeType,
        subject: String,
        targetValue: Int,
        durationDays: Int,
        visibility: String,
        invitedUids: List<String>,
        groupId: String? = null
    ): Result<String> = runCatchingFirestore(OperationType.CREATE, "arena_challenges") {
        val uid = requireUid()
        val safeTitle = title.trim().take(60)
        if (safeTitle.length < 3) throw IllegalArgumentException("Challenge title must be at least 3 characters.")
        val safeCreator = creatorName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
        val now = System.currentTimeMillis()
        val end = now + durationDays.coerceIn(1, 30) * 86_400_000L
        val id = newId("chl")
        val payload = buildMap<String, Any> {
            put("creatorId", uid)
            put("creatorName", safeCreator)
            put("title", safeTitle)
            put("description", description.trim().take(200))
            put("challengeType", challengeType.key)
            put("subject", subject.take(40).ifBlank { "General" })
            if (!groupId.isNullOrBlank()) put("groupId", groupId.take(128))
            put("targetValue", targetValue.coerceIn(1, 500).toLong())
            put("visibility", visibility.uppercase().takeIf { it in setOf("FRIENDS", "GROUP", "PUBLIC") } ?: "FRIENDS")
            put("startAtMillis", now)
            put("endAtMillis", end)
            put("participantUids", listOf(uid))
            put("invitedUids", invitedUids.filter { it != uid }.distinct().take(30))
            put("participantNames", mapOf(uid to safeCreator))
            put("participantProgress", mapOf(uid to 0L))
            put("status", "ACTIVE")
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        db.collection("arena_challenges").document(id).set(payload).await()
        id
    }

    suspend fun joinChallenge(challenge: ArenaChallengeDoc, myName: String): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_challenges/${challenge.id}") {
            val uid = requireUid()
            val participants = (challenge.participantUids + uid).distinct().take(30)
            val invited = challenge.invitedUids.filterNot { it == uid }
            val names = challenge.participantNames.toMutableMap().apply { put(uid, myName.trim().take(28).ifBlank { "Student" }) }
            val progress = challenge.participantProgress.toMutableMap().apply { putIfAbsent(uid, 0L) }
            db.collection("arena_challenges").document(challenge.id).update(
                mapOf(
                    "participantUids" to participants,
                    "invitedUids" to invited,
                    "participantNames" to names,
                    "participantProgress" to progress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun leaveChallenge(challenge: ArenaChallengeDoc): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_challenges/${challenge.id}") {
            val uid = requireUid()
            val participants = challenge.participantUids.filterNot { it == uid }
            val invited = challenge.invitedUids.filterNot { it == uid }
            val names = challenge.participantNames.toMutableMap().apply { remove(uid) }
            val progress = challenge.participantProgress.toMutableMap().apply { remove(uid) }
            db.collection("arena_challenges").document(challenge.id).update(
                mapOf(
                    "participantUids" to participants,
                    "invitedUids" to invited,
                    "participantNames" to names,
                    "participantProgress" to progress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun updateChallengeProgress(challenge: ArenaChallengeDoc, myProgressValue: Int): Result<Boolean> =
        runCatchingFirestore(OperationType.UPDATE, "arena_challenges/${challenge.id}") {
            val uid = requireUid()
            val bounded = myProgressValue.coerceIn(0, challenge.targetValue.toInt()).toLong()
            val progress = challenge.participantProgress.toMutableMap().apply { put(uid, bounded) }
            val allParticipantsComplete = challenge.participantUids.isNotEmpty() &&
                challenge.participantUids.all { (progress[it] ?: 0L) >= challenge.targetValue }
            val isExpired = challenge.endAtMillis > 0L && System.currentTimeMillis() > challenge.endAtMillis
            db.collection("arena_challenges").document(challenge.id).update(
                mapOf(
                    "participantProgress" to progress,
                    "status" to if (allParticipantsComplete || isExpired) "COMPLETED" else challenge.status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            bounded >= challenge.targetValue
        }

    // --- Activity Feed ---

    suspend fun publishActivity(
        actorName: String,
        actorAvatarId: String,
        activityType: String,
        summary: String,
        badgeCode: String?,
        visibility: String,
        friendUids: List<String>
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "arena_activity") {
        val uid = requireUid()
        val safeName = actorName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
        val safeType = activityType.takeIf { it in setOf("ACHIEVEMENT", "STREAK", "DAILY_GOAL", "WEEKLY_TARGET", "CHALLENGE", "ROOM") } ?: "DAILY_GOAL"
        val audience = (listOf(uid) + friendUids).distinct().take(100)
        val payload = buildMap<String, Any> {
            put("actorUid", uid)
            put("actorName", safeName)
            put("actorAvatarId", actorAvatarId.take(32))
            put("activityType", safeType)
            put("summary", summary.trim().take(140))
            if (!badgeCode.isNullOrBlank()) put("badgeCode", badgeCode.take(40))
            put("visibility", if (visibility == "PUBLIC") "PUBLIC" else "FRIENDS")
            put("audienceUids", audience)
            put("reactionCounts", emptyMap<String, Long>())
            put("reactedBy", emptyMap<String, String>())
            put("createdAt", FieldValue.serverTimestamp())
        }
        db.collection("arena_activity").document(newId("act")).set(payload).await()
    }

    suspend fun toggleActivityReaction(activity: ArenaActivityDoc, reaction: SocialReaction): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_activity/${activity.id}") {
            val uid = requireUid()
            val reactedBy = activity.reactedBy.toMutableMap()
            val counts = activity.reactionCounts.toMutableMap()
            val previous = reactedBy[uid]
            if (previous != null) {
                counts[previous] = ((counts[previous] ?: 1L) - 1L).coerceAtLeast(0L)
            }
            if (previous == reaction.key) {
                reactedBy.remove(uid)
            } else {
                reactedBy[uid] = reaction.key
                counts[reaction.key] = (counts[reaction.key] ?: 0L) + 1L
            }
            db.collection("arena_activity").document(activity.id).update(
                mapOf("reactedBy" to reactedBy, "reactionCounts" to counts)
            ).await()
        }

    private suspend inline fun <T> runCatchingFirestore(
        op: OperationType,
        path: String,
        block: () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
