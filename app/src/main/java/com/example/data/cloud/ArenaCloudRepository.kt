package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.local.FocusSessionEntity
import com.example.domain.ArenaParticipantStatus
import com.example.domain.ArenaReactionPreset
import com.example.domain.ArenaReportReason
import com.example.domain.ArenaRoomStatus
import com.example.domain.StudyArenaConstants
import com.example.domain.StudyArenaEngine
import com.example.domain.TimeUtils
import com.example.domain.VerifiedStudyStats
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class CreatedCloudRoomResult(
    val roomId: String,
    val inviteCode: String?
)

/**
 * Pure Kotlin Firestore repository for Focentra Study Arena.
 *
 * Security & correctness invariants:
 * - Always uses the provisioned named Firestore database via R.string.firestore_database_id.
 * - Never writes client-supplied "id" fields or null optional keys.
 * - Always uses FieldValue.serverTimestamp() for server-validated timestamp fields.
 * - Never weakens query filters relative to firestore.rules.
 * - Enforces structured JSON error logging on every failure and re-throws CancellationException.
 */
class ArenaCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        auth = Firebase.auth
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google to use live Study Arena sync.")

    private fun newDocId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"

    private fun parseCloudRoom(doc: DocumentSnapshot): ArenaCloudRoom? {
        if (!doc.exists()) return null
        val rawParticipants = doc.get("participants") as? Map<*, *> ?: emptyMap<Any, Any>()
        val parsedParticipants = buildMap<String, ArenaParticipantState> {
            rawParticipants.forEach { (k, v) ->
                val uid = k as? String ?: return@forEach
                val parsed = ArenaParticipantState.fromRaw(v) ?: return@forEach
                put(uid, parsed)
            }
        }
        val memberUids = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val bannedUids = (doc.get("bannedUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return ArenaCloudRoom(
            id = doc.id,
            name = doc.getString("name").orEmpty(),
            category = doc.getString("category") ?: "General Study",
            subject = doc.getString("subject") ?: "General",
            examTag = doc.getString("examTag") ?: "General",
            hostUid = doc.getString("hostUid").orEmpty(),
            hostNickname = doc.getString("hostNickname") ?: "Student",
            durationMinutes = (doc.get("durationMinutes") as? Number)?.toLong() ?: 50L,
            privateRoom = doc.getBoolean("privateRoom") ?: false,
            featured = doc.getBoolean("featured") ?: false,
            status = doc.getString("status") ?: ArenaRoomStatus.OPEN.id,
            memberUids = memberUids,
            bannedUids = bannedUids,
            participants = parsedParticipants,
            participantCount = (doc.get("participantCount") as? Number)?.toLong() ?: parsedParticipants.size.toLong(),
            timerDurationSeconds = (doc.get("timerDurationSeconds") as? Number)?.toLong() ?: 3000L,
            timerStartedAt = doc.getTimestamp("timerStartedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            timerEndsAtMillis = (doc.get("timerEndsAtMillis") as? Number)?.toLong() ?: 0L,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseReaction(doc: DocumentSnapshot): ArenaReactionItem? {
        if (!doc.exists()) return null
        return ArenaReactionItem(
            id = doc.id,
            roomId = doc.getString("roomId").orEmpty(),
            senderUid = doc.getString("senderUid").orEmpty(),
            senderNickname = doc.getString("senderNickname") ?: "Student",
            reactionKey = doc.getString("reactionKey") ?: ArenaReactionPreset.FOCUS_FIRE.key,
            targetNickname = doc.getString("targetNickname"),
            privateRoom = doc.getBoolean("privateRoom") ?: false,
            memberUids = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseLeaderboardDoc(doc: DocumentSnapshot): ArenaLeaderboardDoc? {
        if (!doc.exists()) return null
        val rawSubjects = doc.get("subjectMinutes") as? Map<*, *> ?: emptyMap<Any, Any>()
        val subjectMinutes = buildMap<String, Long> {
            rawSubjects.forEach { (k, v) ->
                val subj = k as? String ?: return@forEach
                val mins = (v as? Number)?.toLong() ?: return@forEach
                put(subj, mins)
            }
        }
        return ArenaLeaderboardDoc(
            id = doc.id,
            userId = doc.getString("userId") ?: doc.id,
            nickname = doc.getString("nickname") ?: "Student",
            avatarColorIndex = (doc.get("avatarColorIndex") as? Number)?.toLong() ?: 0L,
            friendCode = doc.getString("friendCode").orEmpty(),
            dailyMinutes = (doc.get("dailyMinutes") as? Number)?.toLong() ?: 0L,
            weeklyMinutes = (doc.get("weeklyMinutes") as? Number)?.toLong() ?: 0L,
            monthlyMinutes = (doc.get("monthlyMinutes") as? Number)?.toLong() ?: 0L,
            dailyKey = doc.getString("dailyKey").orEmpty(),
            weekKey = doc.getString("weekKey").orEmpty(),
            monthKey = doc.getString("monthKey").orEmpty(),
            streakDays = (doc.get("streakDays") as? Number)?.toLong() ?: 0L,
            goalsCompleted = (doc.get("goalsCompleted") as? Number)?.toLong() ?: 0L,
            totalFocusHours = (doc.get("totalFocusHours") as? Number)?.toLong() ?: 0L,
            score = (doc.get("score") as? Number)?.toLong() ?: 0L,
            topSubject = doc.getString("topSubject") ?: "General",
            subjectMinutes = subjectMinutes,
            badges = (doc.get("badges") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            status = doc.getString("status") ?: ArenaParticipantStatus.OFFLINE.id,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    // --- Real-time Streams (aligned strictly with firestore.rules) ---

    fun observePublicRooms(): Flow<List<ArenaCloudRoom>> =
        db.collection("arena_rooms")
            .whereEqualTo("privateRoom", false)
            .limit(40)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(::parseCloudRoom)
                    .sortedWith(
                        compareByDescending<ArenaCloudRoom> { it.featured }
                            .thenByDescending { it.status == ArenaRoomStatus.ACTIVE.id }
                            .thenByDescending { it.participantCount }
                            .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    )
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, "arena_rooms")
                throw e
            }

    fun observeMyRooms(uid: String): Flow<List<ArenaCloudRoom>> =
        db.collection("arena_rooms")
            .whereArrayContains("memberUids", uid)
            .limit(25)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull(::parseCloudRoom)
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, "arena_rooms?member=$uid")
                throw e
            }

    fun observeRoom(roomId: String): Flow<ArenaCloudRoom?> =
        db.collection("arena_rooms")
            .document(roomId)
            .snapshots()
            .map(::parseCloudRoom)
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.GET, "arena_rooms/$roomId")
                throw e
            }

    fun observeReactions(roomId: String, privateRoom: Boolean, uid: String): Flow<List<ArenaReactionItem>> {
        val base = db.collection("arena_rooms").document(roomId).collection("reactions")
        val query = if (privateRoom) {
            base.whereArrayContains("memberUids", uid).limit(40)
        } else {
            base.whereEqualTo("privateRoom", false).limit(40)
        }
        return query.snapshots()
            .map { snap ->
                snap.documents.mapNotNull(::parseReaction)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .take(25)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, "arena_rooms/$roomId/reactions")
                throw e
            }
    }

    fun observeLeaderboard(): Flow<List<ArenaLeaderboardDoc>> =
        db.collection("arena_leaderboard")
            .limit(100)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull(::parseLeaderboardDoc) }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, "arena_leaderboard")
                throw e
            }

    fun observeFriends(uid: String): Flow<List<ArenaFriendDoc>> =
        db.collection("users")
            .document(uid)
            .collection("friends")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    if (!doc.exists()) return@mapNotNull null
                    ArenaFriendDoc(
                        id = doc.id,
                        friendUid = doc.getString("friendUid") ?: doc.id,
                        friendNickname = doc.getString("friendNickname") ?: "Student",
                        friendCode = doc.getString("friendCode").orEmpty(),
                        avatarColorIndex = (doc.get("avatarColorIndex") as? Number)?.toLong() ?: 0L,
                        createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    )
                }.sortedBy { it.friendNickname.lowercase() }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, "users/$uid/friends")
                throw e
            }

    fun observeSafetySettings(uid: String): Flow<ArenaSafetyDoc> =
        db.collection("users")
            .document(uid)
            .collection("safety_settings")
            .document("default")
            .snapshots()
            .map { doc ->
                if (!doc.exists()) {
                    ArenaSafetyDoc(id = "default", userId = uid, blockedUids = emptyList(), dmsDisabled = true)
                } else {
                    ArenaSafetyDoc(
                        id = doc.id,
                        userId = doc.getString("userId") ?: uid,
                        blockedUids = (doc.get("blockedUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                        dmsDisabled = doc.getBoolean("dmsDisabled") ?: true,
                        updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    )
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.GET, "users/$uid/safety_settings/default")
                throw e
            }

    // --- Mutations (Result<T> + serverTimestamp + zero invalid keys) ---

    suspend fun createRoom(
        name: String,
        category: String,
        subject: String,
        durationMinutes: Int,
        privateRoom: Boolean,
        hostNickname: String,
        avatarColorIndex: Int
    ): Result<CreatedCloudRoomResult> = try {
        val uid = requireUserId()
        val safeName = name.trim().take(60)
        if (safeName.length < 2) return Result.failure(IllegalArgumentException("Room name must be at least 2 characters."))
        val safeCategory = if (category in StudyArenaConstants.ROOM_CATEGORIES) category else "General Study"
        val safeSubject = subject.trim().ifBlank { "General" }.take(40).let { if (it.length < 2) "General" else it }
        val examTag = StudyArenaEngine.examTagForCategory(safeCategory).take(20)
        val safeDuration = durationMinutes.coerceIn(15, 180)
        val safeNick = StudyArenaEngine.sanitizeNickname(hostNickname)
        val safeColor = avatarColorIndex.coerceIn(0, 7).toLong()
        val now = System.currentTimeMillis()
        val roomId = newDocId("room")

        val hostEntry = ArenaParticipantState(
            nickname = safeNick,
            status = ArenaParticipantStatus.STUDYING.id,
            subject = safeSubject,
            avatarColorIndex = safeColor,
            joinedAtMillis = now,
            lastSeenMillis = now
        ).toMap()

        val roomData = hashMapOf<String, Any>(
            "name" to safeName,
            "category" to safeCategory,
            "subject" to safeSubject,
            "examTag" to examTag,
            "hostUid" to uid,
            "hostNickname" to safeNick,
            "durationMinutes" to safeDuration.toLong(),
            "privateRoom" to privateRoom,
            "featured" to false,
            "status" to ArenaRoomStatus.OPEN.id,
            "memberUids" to listOf(uid),
            "bannedUids" to emptyList<String>(),
            "participants" to mapOf(uid to hostEntry),
            "participantCount" to 1L,
            "timerDurationSeconds" to (safeDuration * 60L),
            "timerEndsAtMillis" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val batch = db.batch()
        val roomRef = db.collection("arena_rooms").document(roomId)
        batch.set(roomRef, roomData)

        var inviteCode: String? = null
        if (privateRoom) {
            var candidate = StudyArenaEngine.generateShareCode()
            // Check briefly so we don't collide with an existing invite code doc
            repeat(3) {
                val existingCode = runCatching {
                    db.collection("arena_invite_codes").document(candidate).get().await()
                }.getOrNull()
                if (existingCode != null && existingCode.exists()) {
                    candidate = StudyArenaEngine.generateShareCode()
                }
            }
            inviteCode = candidate
            val inviteData = hashMapOf<String, Any>(
                "roomId" to roomId,
                "roomName" to safeName,
                "category" to safeCategory,
                "subject" to safeSubject,
                "examTag" to examTag,
                "durationMinutes" to safeDuration.toLong(),
                "hostUid" to uid,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.set(db.collection("arena_invite_codes").document(candidate), inviteData)
            batch.set(
                db.collection("arena_room_access").document("${roomId}__${uid}"),
                mapOf(
                    "roomId" to roomId,
                    "userId" to uid,
                    "inviteCode" to candidate,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }

        batch.commit().await()
        Result.success(CreatedCloudRoomResult(roomId = roomId, inviteCode = inviteCode))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "arena_rooms")
        Result.failure(e)
    }

    suspend fun joinPublicRoom(
        room: ArenaCloudRoom,
        nickname: String,
        subject: String,
        avatarColorIndex: Int
    ): Result<Unit> = try {
        val uid = requireUserId()
        if (uid in room.bannedUids) {
            return Result.failure(IllegalStateException("You cannot rejoin this room because the host removed you."))
        }
        val alreadyMember = uid in room.participants.keys
        if (!alreadyMember && room.participants.size >= StudyArenaConstants.MAX_ROOM_PARTICIPANTS) {
            return Result.failure(IllegalStateException("This room is currently full (${StudyArenaConstants.MAX_ROOM_PARTICIPANTS} participants)."))
        }
        val now = System.currentTimeMillis()
        val existingJoinTime = room.participants[uid]?.joinedAtMillis?.takeIf { it > 0L } ?: now
        val safeNick = StudyArenaEngine.sanitizeNickname(nickname)
        val safeSubject = subject.trim().ifBlank { room.subject }.take(40)
        val entryMap = ArenaParticipantState(
            nickname = safeNick,
            status = ArenaParticipantStatus.STUDYING.id,
            subject = safeSubject,
            avatarColorIndex = avatarColorIndex.coerceIn(0, 7).toLong(),
            joinedAtMillis = existingJoinTime,
            lastSeenMillis = now
        ).toMap()

        val newCount = if (alreadyMember) room.participants.size.toLong() else (room.participants.size + 1).toLong()
        db.collection("arena_rooms").document(room.id)
            .update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "participants.$uid" to entryMap,
                    "participantCount" to newCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "arena_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun joinPrivateRoomByCode(
        rawCode: String,
        nickname: String,
        subject: String,
        avatarColorIndex: Int
    ): Result<String> = try {
        val uid = requireUserId()
        val code = StudyArenaEngine.normalizeCode(rawCode)
        if (!StudyArenaEngine.isValidCode(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character invitation code."))
        }
        val inviteSnap = db.collection("arena_invite_codes").document(code).get().await()
        if (!inviteSnap.exists() || inviteSnap.getBoolean("active") != true) {
            return Result.failure(IllegalStateException("Invitation code not found or no longer active."))
        }
        val roomId = inviteSnap.getString("roomId").orEmpty()
        val inviteSubject = inviteSnap.getString("subject") ?: "General"
        if (roomId.isBlank()) {
            return Result.failure(IllegalStateException("Invitation code is missing a room reference."))
        }

        val now = System.currentTimeMillis()
        val safeNick = StudyArenaEngine.sanitizeNickname(nickname)
        val safeSubject = subject.trim().ifBlank { inviteSubject }.take(40)
        val entryMap = ArenaParticipantState(
            nickname = safeNick,
            status = ArenaParticipantStatus.STUDYING.id,
            subject = safeSubject,
            avatarColorIndex = avatarColorIndex.coerceIn(0, 7).toLong(),
            joinedAtMillis = now,
            lastSeenMillis = now
        ).toMap()

        val roomRef = db.collection("arena_rooms").document(roomId)
        val existingRoomSnap = try {
            roomRef.get().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
        }

        if (existingRoomSnap != null && existingRoomSnap.exists()) {
            val room = parseCloudRoom(existingRoomSnap)
            if (room != null && uid in room.bannedUids) {
                return Result.failure(IllegalStateException("You cannot join this room because the host removed you."))
            }
            val alreadyIn = room?.participants?.containsKey(uid) == true
            val existingJoin = room?.participants?.get(uid)?.joinedAtMillis?.takeIf { it > 0L } ?: now
            val updatedEntry = entryMap.toMutableMap().apply { put("joinedAtMillis", existingJoin) }
            val count = if (alreadyIn) (room?.participants?.size ?: 1).toLong() else ((room?.participants?.size ?: 0) + 1).toLong()
            roomRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "participants.$uid" to updatedEntry,
                    "participantCount" to count,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            // First-time join into a private room: write access proof + room update atomically
            val batch = db.batch()
            batch.set(
                db.collection("arena_room_access").document("${roomId}__${uid}"),
                mapOf(
                    "roomId" to roomId,
                    "userId" to uid,
                    "inviteCode" to code,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                roomRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "participants.$uid" to entryMap,
                    "participantCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }
        Result.success(roomId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "arena_invite_codes")
        Result.failure(e)
    }

    suspend fun updateMyPresence(
        room: ArenaCloudRoom,
        status: ArenaParticipantStatus,
        nickname: String,
        subject: String,
        avatarColorIndex: Int
    ): Result<Unit> = try {
        val uid = requireUserId()
        val effectiveStatus = if (status == ArenaParticipantStatus.OFFLINE) ArenaParticipantStatus.ON_BREAK else status
        val now = System.currentTimeMillis()
        val alreadyMember = uid in room.participants.keys
        val existingJoin = room.participants[uid]?.joinedAtMillis?.takeIf { it > 0L } ?: now
        val safeNick = StudyArenaEngine.sanitizeNickname(nickname)
        val safeSubject = subject.trim().ifBlank { room.subject }.take(40)
        val entryMap = ArenaParticipantState(
            nickname = safeNick,
            status = effectiveStatus.id,
            subject = safeSubject,
            avatarColorIndex = avatarColorIndex.coerceIn(0, 7).toLong(),
            joinedAtMillis = existingJoin,
            lastSeenMillis = now
        ).toMap()

        val newCount = if (alreadyMember) room.participants.size.toLong() else (room.participants.size + 1).toLong()
        db.collection("arena_rooms").document(room.id)
            .update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "participants.$uid" to entryMap,
                    "participantCount" to newCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "arena_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun leaveRoom(room: ArenaCloudRoom): Result<Unit> = try {
        val uid = requireUserId()
        val remainingCount = room.participants.keys.count { it != uid }.toLong()
        db.collection("arena_rooms").document(room.id)
            .update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "participants.$uid" to FieldValue.delete(),
                    "participantCount" to remainingCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "arena_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun hostUpdateRoomTimer(
        room: ArenaCloudRoom,
        durationSeconds: Int,
        newStatus: ArenaRoomStatus
    ): Result<Unit> = try {
        val uid = requireUserId()
        if (room.hostUid != uid) {
            return Result.failure(IllegalStateException("Only the room host can control the room timer."))
        }
        val safeSec = durationSeconds.coerceIn(60, 10800)
        val endsAt = if (newStatus == ArenaRoomStatus.ACTIVE) {
            System.currentTimeMillis() + (safeSec * 1000L)
        } else 0L

        val updates = hashMapOf<String, Any>(
            "status" to newStatus.id,
            "timerDurationSeconds" to safeSec.toLong(),
            "timerEndsAtMillis" to endsAt,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (newStatus == ArenaRoomStatus.ACTIVE) {
            updates["timerStartedAt"] = FieldValue.serverTimestamp()
        }
        db.collection("arena_rooms").document(room.id).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "arena_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun hostKickOrBanParticipant(
        room: ArenaCloudRoom,
        targetUid: String,
        ban: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        if (room.hostUid != uid) {
            return Result.failure(IllegalStateException("Only the room host can remove participants."))
        }
        if (targetUid == uid) {
            return Result.failure(IllegalArgumentException("Host cannot remove themselves."))
        }
        val newCount = room.participants.keys.count { it != targetUid }.toLong()
        val updates = hashMapOf<String, Any>(
            "memberUids" to FieldValue.arrayRemove(targetUid),
            "participants.$targetUid" to FieldValue.delete(),
            "participantCount" to newCount,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (ban) {
            updates["bannedUids"] = FieldValue.arrayUnion(targetUid)
        }
        db.collection("arena_rooms").document(room.id).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "arena_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun deleteRoom(room: ArenaCloudRoom): Result<Unit> = try {
        val uid = requireUserId()
        if (room.hostUid != uid) {
            return Result.failure(IllegalStateException("Only the room host can delete this room."))
        }
        db.collection("arena_rooms").document(room.id).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "arena_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun sendReaction(
        room: ArenaCloudRoom,
        senderNickname: String,
        preset: ArenaReactionPreset,
        targetNickname: String? = null
    ): Result<Unit> = try {
        val uid = requireUserId()
        val safeSender = StudyArenaEngine.sanitizeNickname(senderNickname)
        val reactionId = newDocId("rx")
        val data = hashMapOf<String, Any>(
            "roomId" to room.id,
            "senderUid" to uid,
            "senderNickname" to safeSender,
            "reactionKey" to preset.key,
            "privateRoom" to room.privateRoom,
            "memberUids" to room.memberUids.take(StudyArenaConstants.MAX_ROOM_PARTICIPANTS),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (!targetNickname.isNullOrBlank()) {
            data["targetNickname"] = StudyArenaEngine.sanitizeNickname(targetNickname)
        }
        db.collection("arena_rooms")
            .document(room.id)
            .collection("reactions")
            .document(reactionId)
            .set(data)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "arena_rooms/${room.id}/reactions")
        Result.failure(e)
    }

    suspend fun syncVerifiedStats(
        stats: VerifiedStudyStats,
        nickname: String,
        avatarColorIndex: Int,
        preferredFriendCode: String,
        status: ArenaParticipantStatus,
        localSessions: List<FocusSessionEntity>,
        knownSubmittedHashes: Set<String>
    ): Result<Pair<String, Set<String>>> = try {
        val uid = requireUserId()
        val safeNick = StudyArenaEngine.sanitizeNickname(nickname)
        val safeColor = avatarColorIndex.coerceIn(0, 7).toLong()
        val safeSubjects = stats.subjectMinutes.entries.take(15).associate {
            it.key.take(30) to it.value.toLong()
        }
        val safeBadges = stats.earnedBadgeCodes.take(12)
        val safeScore = stats.compositeScore.coerceAtMost(
            stats.monthlyMinutes + stats.streakDays * 30 + stats.goalsCompleted * 50
        ).toLong()

        val lbRef = db.collection("arena_leaderboard").document(uid)
        val existingLb = lbRef.get().await()
        val stableFriendCode = existingLb.getString("friendCode")
            ?.takeIf { StudyArenaEngine.isValidCode(it) }
            ?: preferredFriendCode.takeIf { StudyArenaEngine.isValidCode(it) }
            ?: StudyArenaEngine.generateShareCode()

        // Record immutable dedup docs for newly completed sessions (capped per sync to respect Spark free tier)
        val newlySubmitted = mutableSetOf<String>()
        val candidateSessions = localSessions
            .filter { it.actualDurationSeconds >= 60 }
            .sortedByDescending { it.startedAtMillis }
            .take(20)
            .mapNotNull { s ->
                val hash = StudyArenaEngine.deterministicSessionHash(uid, s.startedAtMillis, s.mode, s.actualDurationSeconds)
                if (hash in knownSubmittedHashes) null else hash to s
            }

        val batch = db.batch()
        if (candidateSessions.isNotEmpty()) {
            val existingHashes = runCatching {
                db.collection("users").document(uid).collection("verified_sessions").get().await()
                    .documents.map { it.id }.toSet()
            }.getOrDefault(emptySet())

            candidateSessions.forEach { (hash, s) ->
                newlySubmitted.add(hash)
                if (hash !in existingHashes) {
                    val durMins = (s.actualDurationSeconds / 60).coerceIn(1, 240).toLong()
                    val dk = s.dayKey.ifBlank { TimeUtils.dayKeyForMillis(s.startedAtMillis) }.take(10)
                    batch.set(
                        db.collection("users").document(uid).collection("verified_sessions").document(hash),
                        mapOf(
                            "userId" to uid,
                            "sessionHash" to hash,
                            "subject" to s.subjectName.trim().ifBlank { "General" }.take(40),
                            "dayKey" to dk,
                            "durationMinutes" to durMins,
                            "completed" to s.completed,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        }

        if (existingLb.exists()) {
            batch.update(
                lbRef,
                mapOf(
                    "nickname" to safeNick,
                    "avatarColorIndex" to safeColor,
                    "dailyMinutes" to stats.dailyMinutes.toLong(),
                    "weeklyMinutes" to stats.weeklyMinutes.toLong(),
                    "monthlyMinutes" to stats.monthlyMinutes.toLong(),
                    "dailyKey" to stats.dailyKey,
                    "weekKey" to stats.weekKey,
                    "monthKey" to stats.monthKey,
                    "streakDays" to stats.streakDays.toLong(),
                    "goalsCompleted" to stats.goalsCompleted.toLong(),
                    "totalFocusHours" to stats.totalFocusHours.toLong(),
                    "score" to safeScore,
                    "topSubject" to stats.topSubject.take(30),
                    "subjectMinutes" to safeSubjects,
                    "badges" to safeBadges,
                    "status" to status.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                lbRef,
                mapOf(
                    "userId" to uid,
                    "nickname" to safeNick,
                    "avatarColorIndex" to safeColor,
                    "friendCode" to stableFriendCode,
                    "dailyMinutes" to stats.dailyMinutes.toLong(),
                    "weeklyMinutes" to stats.weeklyMinutes.toLong(),
                    "monthlyMinutes" to stats.monthlyMinutes.toLong(),
                    "dailyKey" to stats.dailyKey,
                    "weekKey" to stats.weekKey,
                    "monthKey" to stats.monthKey,
                    "streakDays" to stats.streakDays.toLong(),
                    "goalsCompleted" to stats.goalsCompleted.toLong(),
                    "totalFocusHours" to stats.totalFocusHours.toLong(),
                    "score" to safeScore,
                    "topSubject" to stats.topSubject.take(30),
                    "subjectMinutes" to safeSubjects,
                    "badges" to safeBadges,
                    "status" to status.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        // Register/update direct friend-code lookup document
        val fcRef = db.collection("arena_friend_codes").document(stableFriendCode)
        val existingFc = runCatching { fcRef.get().await() }.getOrNull()
        if (existingFc == null || !existingFc.exists()) {
            batch.set(
                fcRef,
                mapOf(
                    "userId" to uid,
                    "nickname" to safeNick,
                    "avatarColorIndex" to safeColor,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        } else if (existingFc.getString("userId") == uid) {
            batch.update(
                fcRef,
                mapOf(
                    "nickname" to safeNick,
                    "avatarColorIndex" to safeColor
                )
            )
        }

        batch.commit().await()
        Result.success(stableFriendCode to newlySubmitted)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "arena_leaderboard")
        Result.failure(e)
    }

    suspend fun addFriendByCode(rawCode: String): Result<String> = try {
        val uid = requireUserId()
        val code = StudyArenaEngine.normalizeCode(rawCode)
        if (!StudyArenaEngine.isValidCode(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character friend code."))
        }
        val codeDoc = db.collection("arena_friend_codes").document(code).get().await()
        if (!codeDoc.exists()) {
            return Result.failure(IllegalStateException("No student found with friend code $code."))
        }
        val friendUid = codeDoc.getString("userId").orEmpty()
        if (friendUid.isBlank() || friendUid == uid) {
            return Result.failure(IllegalArgumentException("You cannot add yourself as a friend."))
        }
        val friendNick = StudyArenaEngine.sanitizeNickname(codeDoc.getString("nickname") ?: "Student")
        val friendColor = (codeDoc.get("avatarColorIndex") as? Number)?.toLong()?.coerceIn(0L, 7L) ?: 0L
        db.collection("users").document(uid).collection("friends").document(friendUid)
            .set(
                mapOf(
                    "friendUid" to friendUid,
                    "friendNickname" to friendNick,
                    "friendCode" to code,
                    "avatarColorIndex" to friendColor,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(friendNick)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/friends")
        Result.failure(e)
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("friends").document(friendUid).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val currentUid = auth.currentUser?.uid ?: "signed_out"
        handleFirestoreError(e, OperationType.DELETE, "users/$currentUid/friends/$friendUid")
        Result.failure(e)
    }

    suspend fun updateBlockedList(blockedUids: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("safety_settings").document("default")
            .set(
                mapOf(
                    "userId" to uid,
                    "blockedUids" to blockedUids.distinct().take(100),
                    "dmsDisabled" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/safety_settings/default")
        Result.failure(e)
    }

    suspend fun submitReport(
        reportedUid: String,
        roomId: String?,
        reason: ArenaReportReason,
        note: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        if (reportedUid.isBlank() || reportedUid == uid) {
            return Result.failure(IllegalArgumentException("Select another participant to report."))
        }
        val reportId = newDocId("rpt")
        val data = hashMapOf<String, Any>(
            "reporterUid" to uid,
            "reportedUid" to reportedUid,
            "reason" to reason.key,
            "status" to "SUBMITTED",
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (!roomId.isNullOrBlank()) data["roomId"] = roomId.take(128)
        val cleanNote = note.trim().take(300)
        if (cleanNote.isNotEmpty()) data["note"] = cleanNote

        db.collection("arena_reports").document(reportId).set(data).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "arena_reports")
        Result.failure(e)
    }

    /**
     * Deletes the signed-in student's public leaderboard profile and linked friend code.
     * Safe to call even if the student has never synced stats yet.
     */
    suspend fun deleteMyCloudProfile(): Result<Unit> = try {
        val uid = requireUserId()
        val lbRef = db.collection("arena_leaderboard").document(uid)
        val snap = lbRef.get().await()
        if (snap.exists()) {
            val friendCode = snap.getString("friendCode").orEmpty()
            val batch = db.batch()
            batch.delete(lbRef)
            if (StudyArenaEngine.isValidCode(friendCode)) {
                batch.delete(db.collection("arena_friend_codes").document(friendCode))
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val currentUid = auth.currentUser?.uid ?: "signed_out"
        handleFirestoreError(e, OperationType.DELETE, "arena_leaderboard/$currentUid")
        Result.failure(e)
    }
}
