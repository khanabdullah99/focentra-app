package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.domain.ArenaReportReason
import com.example.domain.ArenaSocialConstants
import com.example.domain.ArenaSocialEngine
import com.example.domain.FriendRequestAction
import com.example.domain.SocialReportContentType
import com.example.domain.StudyArenaEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

enum class FriendRequestOutcome {
    SENT,
    ACCEPTED_MUTUAL
}

/**
 * Firestore repository for Focentra Arena profiles, mutual friendships,
 * friend-only messaging, notifications, and minor-safety reports.
 * Always targets the provisioned named database via R.string.firestore_database_id.
 */
class ArenaSocialRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        auth = Firebase.auth
    )

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google to use Focentra Arena.")

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"

    // --- Parsing Helpers ---

    private fun parseProfile(doc: DocumentSnapshot): ArenaProfileDoc? {
        if (!doc.exists()) return null
        return ArenaProfileDoc(
            id = doc.id,
            userId = doc.getString("userId") ?: doc.id,
            username = doc.getString("username").orEmpty(),
            displayName = doc.getString("displayName") ?: "Student",
            avatarId = doc.getString("avatarId") ?: "leaf_emerald",
            bio = doc.getString("bio").orEmpty(),
            friendCode = doc.getString("friendCode").orEmpty(),
            interests = doc.stringList("interests"),
            subjects = doc.stringList("subjects"),
            pinnedBadges = doc.stringList("pinnedBadges"),
            visibility = doc.getString("visibility") ?: "FRIENDS",
            shareStreak = doc.getBoolean("shareStreak") ?: true,
            shareActivity = doc.getBoolean("shareActivity") ?: true,
            shareInRankings = doc.getBoolean("shareInRankings") ?: true,
            currentStreak = (doc.get("currentStreak") as? Number)?.toLong() ?: 0L,
            highestStreak = (doc.get("highestStreak") as? Number)?.toLong() ?: 0L,
            totalFocusMinutes = (doc.get("totalFocusMinutes") as? Number)?.toLong() ?: 0L,
            completedSessions = (doc.get("completedSessions") as? Number)?.toLong() ?: 0L,
            weeklyFocusMinutes = (doc.get("weeklyFocusMinutes") as? Number)?.toLong() ?: 0L,
            goalsCompleted = (doc.get("goalsCompleted") as? Number)?.toLong() ?: 0L,
            unlockedAchievementCount = (doc.get("unlockedAchievementCount") as? Number)?.toLong() ?: 0L,
            activeDaysCsv = doc.getString("activeDaysCsv").orEmpty(),
            friendCount = (doc.get("friendCount") as? Number)?.toLong() ?: 0L,
            accountStatus = doc.getString("accountStatus") ?: "ACTIVE",
            joinedAtMillis = (doc.get("joinedAtMillis") as? Number)?.toLong() ?: 0L,
            usernameChangedAtMillis = (doc.get("usernameChangedAtMillis") as? Number)?.toLong() ?: 0L,
            rulesAcceptedAtMillis = (doc.get("rulesAcceptedAtMillis") as? Number)?.toLong() ?: 0L,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseFriendRequest(doc: DocumentSnapshot): ArenaFriendRequestDoc? {
        if (!doc.exists()) return null
        return ArenaFriendRequestDoc(
            id = doc.id,
            senderUid = doc.getString("senderUid").orEmpty(),
            senderName = doc.getString("senderName") ?: "Student",
            senderUsername = doc.getString("senderUsername").orEmpty(),
            senderAvatarId = doc.getString("senderAvatarId") ?: "leaf_emerald",
            senderCode = doc.getString("senderCode").orEmpty(),
            receiverUid = doc.getString("receiverUid").orEmpty(),
            receiverName = doc.getString("receiverName") ?: "Student",
            receiverUsername = doc.getString("receiverUsername").orEmpty(),
            receiverAvatarId = doc.getString("receiverAvatarId") ?: "leaf_emerald",
            receiverCode = doc.getString("receiverCode").orEmpty(),
            participantUids = doc.stringList("participantUids"),
            status = doc.getString("status") ?: "PENDING",
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseFriendship(doc: DocumentSnapshot): ArenaFriendshipDoc? {
        if (!doc.exists()) return null
        return ArenaFriendshipDoc(
            id = doc.id,
            userIds = doc.stringList("userIds"),
            names = doc.stringMap("names"),
            usernames = doc.stringMap("usernames"),
            avatars = doc.stringMap("avatars"),
            codes = doc.stringMap("codes"),
            status = doc.getString("status") ?: "ACTIVE",
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseConversation(doc: DocumentSnapshot): ArenaConversationDoc? {
        if (!doc.exists()) return null
        return ArenaConversationDoc(
            id = doc.id,
            participantIds = doc.stringList("participantIds"),
            participantNames = doc.stringMap("participantNames"),
            participantAvatars = doc.stringMap("participantAvatars"),
            lastMessage = doc.getString("lastMessage").orEmpty(),
            lastSenderUid = doc.getString("lastSenderUid").orEmpty(),
            lastMessageAtMillis = (doc.get("lastMessageAtMillis") as? Number)?.toLong() ?: 0L,
            readByMillis = doc.longMap("readByMillis"),
            blockedBy = doc.stringList("blockedBy"),
            status = doc.getString("status") ?: "ACTIVE",
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseMessage(doc: DocumentSnapshot): ArenaMessageDoc? {
        if (!doc.exists()) return null
        return ArenaMessageDoc(
            id = doc.id,
            conversationId = doc.getString("conversationId").orEmpty(),
            senderUid = doc.getString("senderUid").orEmpty(),
            senderName = doc.getString("senderName") ?: "Student",
            text = doc.getString("text").orEmpty(),
            messageType = doc.getString("messageType") ?: "TEXT",
            memberUids = doc.stringList("memberUids"),
            reactions = doc.stringMap("reactions"),
            moderationStatus = doc.getString("moderationStatus") ?: "CLEAN",
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseNotification(doc: DocumentSnapshot): ArenaNotificationDoc? {
        if (!doc.exists()) return null
        return ArenaNotificationDoc(
            id = doc.id,
            recipientUid = doc.getString("recipientUid").orEmpty(),
            senderUid = doc.getString("senderUid").orEmpty(),
            senderName = doc.getString("senderName") ?: "Student",
            eventType = doc.getString("eventType") ?: "MILESTONE",
            title = doc.getString("title").orEmpty(),
            body = doc.getString("body").orEmpty(),
            relatedEntityId = doc.getString("relatedEntityId").orEmpty(),
            read = doc.getBoolean("read") ?: false,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseReport(doc: DocumentSnapshot): ArenaReportDoc? {
        if (!doc.exists()) return null
        return ArenaReportDoc(
            id = doc.id,
            reporterUid = doc.getString("reporterUid").orEmpty(),
            reportedUid = doc.getString("reportedUid").orEmpty(),
            roomId = doc.getString("roomId"),
            contentType = doc.getString("contentType"),
            contentRef = doc.getString("contentRef"),
            reason = doc.getString("reason") ?: "OTHER",
            note = doc.getString("note"),
            status = doc.getString("status") ?: "SUBMITTED",
            moderatorNote = doc.getString("moderatorNote"),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    // --- Listeners ---

    fun observeMyProfile(uid: String): Flow<ArenaProfileDoc?> =
        db.collection("arena_profiles").document(uid).snapshots()
            .map { parseProfile(it) }
            .catch { e ->
                handleFirestoreError(e, OperationType.GET, "arena_profiles/$uid")
                throw e
            }

    fun observeDiscoverableProfiles(): Flow<List<ArenaProfileDoc>> =
        db.collection("arena_profiles")
            .whereEqualTo("visibility", "DISCOVERABLE")
            .limit(40)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { parseProfile(it) } }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_profiles?visibility=DISCOVERABLE")
                throw e
            }

    fun observeFriendRequests(uid: String): Flow<List<ArenaFriendRequestDoc>> =
        db.collection("arena_friend_requests")
            .whereArrayContains("participantUids", uid)
            .limit(60)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { parseFriendRequest(it) }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_friend_requests")
                throw e
            }

    fun observeFriendships(uid: String): Flow<List<ArenaFriendshipDoc>> =
        db.collection("arena_friendships")
            .whereArrayContains("userIds", uid)
            .limit(80)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { parseFriendship(it) } }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_friendships")
                throw e
            }

    fun observeConversations(uid: String): Flow<List<ArenaConversationDoc>> =
        db.collection("arena_conversations")
            .whereArrayContains("participantIds", uid)
            .limit(50)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { parseConversation(it) }
                    .sortedByDescending { it.lastMessageAtMillis }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_conversations")
                throw e
            }

    fun observeMessages(conversationId: String, uid: String, limitCount: Long = 50L): Flow<List<ArenaMessageDoc>> =
        db.collection("arena_conversations").document(conversationId)
            .collection("messages")
            .whereArrayContains("memberUids", uid)
            .limit(limitCount)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { parseMessage(it) }
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_conversations/$conversationId/messages")
                throw e
            }

    fun observeNotifications(uid: String): Flow<List<ArenaNotificationDoc>> =
        db.collection("arena_notifications")
            .whereEqualTo("recipientUid", uid)
            .limit(50)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { parseNotification(it) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_notifications")
                throw e
            }

    fun observeReportsAsModerator(): Flow<List<ArenaReportDoc>> =
        db.collection("arena_reports")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(60)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { parseReport(it) } }
            .catch { e ->
                handleFirestoreError(e, OperationType.LIST, "arena_reports")
                throw e
            }

    // --- Role Check (strictly read-only; client never writes arena_moderators) ---

    suspend fun checkIsModerator(uid: String): Boolean = try {
        val snap = db.collection("arena_moderators").document(uid).get().await()
        snap.exists()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    // --- Profile & Username Lookup ---

    suspend fun getProfile(targetUid: String): Result<ArenaProfileDoc?> = runCatchingFirestore(OperationType.GET, "arena_profiles/$targetUid") {
        val snap = db.collection("arena_profiles").document(targetUid).get().await()
        parseProfile(snap)
    }

    suspend fun lookupByUsername(rawUsername: String): Result<ArenaUsernamePreview?> = runCatchingFirestore(OperationType.GET, "arena_usernames") {
        val validation = ArenaSocialEngine.validateUsername(rawUsername)
        if (!validation.isValid) throw IllegalArgumentException(validation.error ?: "Invalid username.")
        val snap = db.collection("arena_usernames").document(validation.normalized).get().await()
        if (!snap.exists()) return@runCatchingFirestore null
        val discoverable = snap.getBoolean("discoverable") ?: false
        if (!discoverable && snap.getString("userId") != requireUid()) return@runCatchingFirestore null
        ArenaUsernamePreview(
            username = snap.id,
            userId = snap.getString("userId").orEmpty(),
            displayName = snap.getString("displayName") ?: "Student",
            avatarId = snap.getString("avatarId") ?: "leaf_emerald",
            friendCode = snap.getString("friendCode").orEmpty(),
            discoverable = discoverable
        )
    }

    suspend fun lookupByFriendCode(rawCode: String): Result<ArenaUsernamePreview?> = runCatchingFirestore(OperationType.GET, "arena_friend_codes") {
        val code = rawCode.trim().uppercase()
        if (!StudyArenaEngine.isValidCode(code)) throw IllegalArgumentException("Enter a valid 6-character friend code.")
        val snap = db.collection("arena_friend_codes").document(code).get().await()
        if (!snap.exists()) return@runCatchingFirestore null
        val uid = snap.getString("userId").orEmpty()
        val avatarIdx = ((snap.get("avatarColorIndex") as? Number)?.toInt() ?: 0).coerceIn(0, ArenaSocialConstants.AVATARS.lastIndex)
        ArenaUsernamePreview(
            username = "",
            userId = uid,
            displayName = snap.getString("nickname") ?: "Student",
            avatarId = ArenaSocialConstants.AVATARS[avatarIdx].id,
            friendCode = code,
            discoverable = true
        )
    }

    suspend fun upsertProfile(
        existing: ArenaProfileDoc?,
        username: String,
        displayName: String,
        avatarId: String,
        bio: String,
        friendCode: String,
        interests: List<String>,
        subjects: List<String>,
        pinnedBadges: List<String>,
        visibility: String,
        shareStreak: Boolean,
        shareActivity: Boolean,
        shareInRankings: Boolean,
        currentStreak: Int,
        highestStreak: Int,
        totalFocusMinutes: Int,
        completedSessions: Int,
        weeklyFocusMinutes: Int,
        goalsCompleted: Int,
        unlockedAchievementCount: Int,
        activeDaysCsv: String,
        friendCount: Int,
        rulesAcceptedAtMillis: Long
    ): Result<Unit> = runCatchingFirestore(OperationType.WRITE, "arena_profiles") {
        val uid = requireUid()
        val validatedUsername = ArenaSocialEngine.validateUsername(username)
        if (!validatedUsername.isValid) throw IllegalArgumentException(validatedUsername.error ?: "Invalid username.")
        val normalizedUsername = validatedUsername.normalized
        val safeName = displayName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
        val safeBio = bio.trim().take(ArenaSocialConstants.MAX_BIO_LENGTH)
        val safeCode = if (StudyArenaEngine.isValidCode(friendCode)) friendCode else StudyArenaEngine.generateShareCode()
        val safeVisibility = visibility.uppercase().takeIf { it in setOf("PRIVATE", "FRIENDS", "DISCOVERABLE") } ?: "FRIENDS"
        val nowMillis = System.currentTimeMillis()
        val profileRef = db.collection("arena_profiles").document(uid)
        val effectiveExisting = existing ?: parseProfile(profileRef.get().await())
        val usernameChanged = effectiveExisting != null && effectiveExisting.username.isNotBlank() && effectiveExisting.username != normalizedUsername

        if (usernameChanged && !ArenaSocialEngine.canChangeUsername(effectiveExisting!!.usernameChangedAtMillis, nowMillis)) {
            val daysLeft = ArenaSocialEngine.daysUntilUsernameChange(effectiveExisting.usernameChangedAtMillis, nowMillis)
            throw IllegalStateException("You can change your username again in $daysLeft day(s).")
        }

        val usernameRef = db.collection("arena_usernames").document(normalizedUsername)
        val existingReservation = usernameRef.get().await()
        if (existingReservation.exists() && existingReservation.getString("userId") != uid) {
            throw IllegalStateException("Username @$normalizedUsername is already taken.")
        }

        val batch = db.batch()

        if (effectiveExisting == null) {
            val createMap = mapOf(
                "userId" to uid,
                "username" to normalizedUsername,
                "displayName" to safeName,
                "avatarId" to avatarId.take(32),
                "bio" to safeBio,
                "friendCode" to safeCode,
                "interests" to interests.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(6),
                "subjects" to subjects.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(6),
                "pinnedBadges" to pinnedBadges.distinct().take(3),
                "visibility" to safeVisibility,
                "shareStreak" to shareStreak,
                "shareActivity" to shareActivity,
                "shareInRankings" to shareInRankings,
                "currentStreak" to currentStreak.coerceIn(0, 3650).toLong(),
                "highestStreak" to highestStreak.coerceIn(0, 3650).toLong(),
                "totalFocusMinutes" to totalFocusMinutes.coerceIn(0, 6_000_000).toLong(),
                "completedSessions" to completedSessions.coerceIn(0, 100_000).toLong(),
                "weeklyFocusMinutes" to weeklyFocusMinutes.coerceIn(0, 10_080).toLong(),
                "goalsCompleted" to goalsCompleted.coerceIn(0, 10_000).toLong(),
                "unlockedAchievementCount" to unlockedAchievementCount.coerceIn(0, 100).toLong(),
                "activeDaysCsv" to activeDaysCsv.take(1200),
                "friendCount" to friendCount.coerceIn(0, 500).toLong(),
                "accountStatus" to "ACTIVE",
                "joinedAtMillis" to nowMillis,
                "usernameChangedAtMillis" to 0L,
                "rulesAcceptedAtMillis" to rulesAcceptedAtMillis.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(profileRef, createMap)
        } else {
            val updateMap = mapOf(
                "username" to normalizedUsername,
                "displayName" to safeName,
                "avatarId" to avatarId.take(32),
                "bio" to safeBio,
                "interests" to interests.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(6),
                "subjects" to subjects.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(6),
                "pinnedBadges" to pinnedBadges.distinct().take(3),
                "visibility" to safeVisibility,
                "shareStreak" to shareStreak,
                "shareActivity" to shareActivity,
                "shareInRankings" to shareInRankings,
                "currentStreak" to currentStreak.coerceIn(0, 3650).toLong(),
                "highestStreak" to highestStreak.coerceIn(0, 3650).toLong(),
                "totalFocusMinutes" to totalFocusMinutes.coerceIn(0, 6_000_000).toLong(),
                "completedSessions" to completedSessions.coerceIn(0, 100_000).toLong(),
                "weeklyFocusMinutes" to weeklyFocusMinutes.coerceIn(0, 10_080).toLong(),
                "goalsCompleted" to goalsCompleted.coerceIn(0, 10_000).toLong(),
                "unlockedAchievementCount" to unlockedAchievementCount.coerceIn(0, 100).toLong(),
                "activeDaysCsv" to activeDaysCsv.take(1200),
                "friendCount" to friendCount.coerceIn(0, 500).toLong(),
                "usernameChangedAtMillis" to if (usernameChanged) nowMillis else effectiveExisting.usernameChangedAtMillis,
                "rulesAcceptedAtMillis" to maxOf(effectiveExisting.rulesAcceptedAtMillis, rulesAcceptedAtMillis),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(profileRef, updateMap, SetOptions.merge())
        }

        if (!existingReservation.exists()) {
            batch.set(
                usernameRef,
                mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarId" to avatarId.take(32),
                    "friendCode" to safeCode,
                    "discoverable" to (safeVisibility != "PRIVATE"),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.update(
                usernameRef,
                mapOf(
                    "displayName" to safeName,
                    "avatarId" to avatarId.take(32),
                    "discoverable" to (safeVisibility != "PRIVATE")
                )
            )
        }

        if (usernameChanged && effectiveExisting != null && effectiveExisting.username.isNotBlank()) {
            batch.delete(db.collection("arena_usernames").document(effectiveExisting.username))
        }

        // Keep arena_friend_codes in sync so 6-char friend code search works immediately
        val effectiveCode = effectiveExisting?.friendCode?.takeIf { StudyArenaEngine.isValidCode(it) } ?: safeCode
        val avatarIndex = ArenaSocialConstants.AVATARS.indexOfFirst { it.id == avatarId }.coerceIn(0, 7)
        val friendCodeRef = db.collection("arena_friend_codes").document(effectiveCode)
        val existingCodeDoc = runCatching { friendCodeRef.get().await() }.getOrNull()
        if (existingCodeDoc == null || !existingCodeDoc.exists()) {
            batch.set(
                friendCodeRef,
                mapOf(
                    "userId" to uid,
                    "nickname" to safeName.take(24).let { if (it.length < 2) "Student" else it },
                    "avatarColorIndex" to avatarIndex,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        } else if (existingCodeDoc.getString("userId") == uid) {
            batch.update(
                friendCodeRef,
                mapOf(
                    "nickname" to safeName.take(24).let { if (it.length < 2) "Student" else it },
                    "avatarColorIndex" to avatarIndex
                )
            )
        }

        batch.commit().await()
    }

    suspend fun syncRulesAccepted(acceptedAtMillis: Long): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_profiles") {
            val uid = requireUid()
            db.collection("arena_profiles").document(uid)
                .update(
                    mapOf(
                        "rulesAcceptedAtMillis" to acceptedAtMillis.coerceAtLeast(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }

    suspend fun deleteMySocialProfile(username: String?, friendCode: String? = null): Result<Unit> =
        runCatchingFirestore(OperationType.DELETE, "arena_profiles") {
            val uid = requireUid()
            val batch = db.batch()
            batch.delete(db.collection("arena_profiles").document(uid))
            if (!username.isNullOrBlank()) {
                batch.delete(db.collection("arena_usernames").document(username.trim().lowercase()))
            }
            if (!friendCode.isNullOrBlank() && StudyArenaEngine.isValidCode(friendCode)) {
                batch.delete(db.collection("arena_friend_codes").document(friendCode.trim().uppercase()))
            }
            batch.commit().await()
        }

    // --- Mutual Friend Requests & Friendships ---

    suspend fun sendFriendRequest(
        myProfile: ArenaProfileDoc,
        targetUid: String,
        targetName: String,
        targetUsername: String,
        targetAvatarId: String,
        targetCode: String,
        blockedUids: Set<String>
    ): Result<FriendRequestOutcome> = runCatchingFirestore(OperationType.CREATE, "arena_friend_requests") {
        val uid = requireUid()
        if (targetUid.isBlank()) throw IllegalArgumentException("User not found.")
        if (targetUid == uid) throw IllegalArgumentException("You cannot add yourself.")
        if (targetUid in blockedUids) throw IllegalStateException("Unblock this student before sending a friend request.")
        val pairId = ArenaSocialEngine.deterministicPairId(uid, targetUid)

        val friendSnap = db.collection("arena_friendships").document(pairId).get().await()
        if (friendSnap.exists()) throw IllegalStateException("Already friends.")

        val reqRef = db.collection("arena_friend_requests").document(pairId)
        val existingReq = reqRef.get().await()
        if (existingReq.exists()) {
            val status = existingReq.getString("status").orEmpty()
            val existingSender = existingReq.getString("senderUid").orEmpty()
            val existingReceiver = existingReq.getString("receiverUid").orEmpty()
            val updatedAtMillis = existingReq.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val nowMillis = System.currentTimeMillis()
            when (ArenaSocialEngine.resolveFriendRequestAction(uid, status, existingSender, existingReceiver, updatedAtMillis, nowMillis)) {
                FriendRequestAction.AUTO_ACCEPT_INCOMING -> {
                    val parsed = parseFriendRequest(existingReq)
                        ?: throw IllegalStateException("Friend request could not be accepted.")
                    acceptFriendRequest(parsed).getOrThrow()
                    return@runCatchingFirestore FriendRequestOutcome.ACCEPTED_MUTUAL
                }
                FriendRequestAction.ALREADY_PENDING_OUTGOING ->
                    throw IllegalStateException("Request already sent.")
                FriendRequestAction.COOLDOWN_REJECTED -> {
                    val minsLeft = (((3_600_000L - (nowMillis - updatedAtMillis)) + 59_999L) / 60_000L).coerceAtLeast(1L)
                    throw IllegalStateException("Please wait $minsLeft min before sending another request.")
                }
                FriendRequestAction.COOLDOWN_CANCELLED ->
                    throw IllegalStateException("Please wait a moment before re-sending this request.")
                FriendRequestAction.RESEND_EXISTING -> {
                    val safeResendName = myProfile.displayName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
                    val safeResendAvatar = myProfile.avatarId.trim().take(32).ifBlank { "leaf_emerald" }
                    reqRef.update(
                        mapOf(
                            "status" to "PENDING",
                            "senderName" to safeResendName,
                            "senderAvatarId" to safeResendAvatar,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    sendNotificationSafe(
                        recipientUid = targetUid,
                        senderName = safeResendName,
                        eventType = "FRIEND_REQUEST",
                        title = "New friend request",
                        body = "$safeResendName wants to connect as a study friend.",
                        relatedEntityId = pairId
                    )
                    return@runCatchingFirestore FriendRequestOutcome.SENT
                }
                FriendRequestAction.CREATE_NEW -> reqRef.delete().await()
            }
        }

        val normalizedSenderCode = myProfile.friendCode.trim().uppercase()
        val normalizedTargetCode = targetCode.trim().uppercase()
        val safeSenderCode = if (StudyArenaEngine.isValidCode(normalizedSenderCode)) normalizedSenderCode else "FOCENT"
        val safeTargetCode = if (StudyArenaEngine.isValidCode(normalizedTargetCode)) normalizedTargetCode else "FRIEND"
        val safeSenderName = myProfile.displayName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
        val safeTargetName = targetName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
        val safeSenderAvatar = myProfile.avatarId.trim().take(32).ifBlank { "leaf_emerald" }
        val safeTargetAvatar = targetAvatarId.trim().take(32).ifBlank { "leaf_emerald" }
        val reqMap = mapOf(
            "senderUid" to uid,
            "senderName" to safeSenderName,
            "senderUsername" to myProfile.username.trim().lowercase().take(20),
            "senderAvatarId" to safeSenderAvatar,
            "senderCode" to safeSenderCode,
            "receiverUid" to targetUid,
            "receiverName" to safeTargetName,
            "receiverUsername" to targetUsername.trim().lowercase().take(20),
            "receiverAvatarId" to safeTargetAvatar,
            "receiverCode" to safeTargetCode,
            "participantUids" to listOf(uid, targetUid).sorted(),
            "status" to "PENDING",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        reqRef.set(reqMap).await()
        sendNotificationSafe(
            recipientUid = targetUid,
            senderName = safeSenderName,
            eventType = "FRIEND_REQUEST",
            title = "New friend request",
            body = "$safeSenderName wants to connect as a study friend.",
            relatedEntityId = pairId
        )
        FriendRequestOutcome.SENT
    }

    /**
     * Atomically accepts a friend request AND creates the mutual friendship document
     * in a single batch to satisfy firestore.rules existsAfter() invariant.
     */
    suspend fun acceptFriendRequest(req: ArenaFriendRequestDoc): Result<Unit> =
        runCatchingFirestore(OperationType.WRITE, "arena_friendships/${req.id}") {
            val uid = requireUid()
            if (req.receiverUid != uid) throw IllegalStateException("Only the receiver can accept this request.")
            val sortedUsers = listOf(req.senderUid, req.receiverUid).sorted()
            val pairId = ArenaSocialEngine.deterministicPairId(req.senderUid, req.receiverUid)

            val batch = db.batch()
            batch.update(
                db.collection("arena_friend_requests").document(pairId),
                mapOf(
                    "status" to "ACCEPTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("arena_friendships").document(pairId),
                mapOf(
                    "userIds" to sortedUsers,
                    "names" to mapOf(req.senderUid to req.senderName.take(28), req.receiverUid to req.receiverName.take(28)),
                    "usernames" to mapOf(req.senderUid to req.senderUsername.take(20), req.receiverUid to req.receiverUsername.take(20)),
                    "avatars" to mapOf(req.senderUid to req.senderAvatarId.take(32), req.receiverUid to req.receiverAvatarId.take(32)),
                    "codes" to mapOf(req.senderUid to req.senderCode.take(6), req.receiverUid to req.receiverCode.take(6)),
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            sendNotificationSafe(
                recipientUid = req.senderUid,
                senderName = req.receiverName,
                eventType = "FRIEND_ACCEPTED",
                title = "Friend request accepted",
                body = "${req.receiverName} accepted your study friend request.",
                relatedEntityId = pairId
            )
        }

    suspend fun updateFriendRequestStatus(req: ArenaFriendRequestDoc, newStatus: String): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_friend_requests/${req.id}") {
            requireUid()
            db.collection("arena_friend_requests").document(req.id)
                .update(mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }

    suspend fun removeFriend(friendshipId: String): Result<Unit> =
        runCatchingFirestore(OperationType.DELETE, "arena_friendships/$friendshipId") {
            requireUid()
            val batch = db.batch()
            batch.delete(db.collection("arena_friendships").document(friendshipId))
            batch.delete(db.collection("arena_friend_requests").document(friendshipId))
            batch.commit().await()
        }

    // --- Friend-Only 1:1 Messaging ("Focentra Messages") ---

    suspend fun getOrCreateConversation(friendship: ArenaFriendshipDoc): Result<String> =
        runCatchingFirestore(OperationType.WRITE, "arena_conversations/${friendship.id}") {
            val uid = requireUid()
            val convRef = db.collection("arena_conversations").document(friendship.id)
            val snap = convRef.get().await()
            if (snap.exists()) return@runCatchingFirestore friendship.id
            val sortedIds = friendship.userIds.sorted()
            val payload = mapOf(
                "participantIds" to sortedIds,
                "participantNames" to friendship.names,
                "participantAvatars" to friendship.avatars,
                "lastMessage" to "",
                "lastSenderUid" to "",
                "lastMessageAtMillis" to 0L,
                "readByMillis" to mapOf(uid to System.currentTimeMillis()),
                "blockedBy" to emptyList<String>(),
                "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            convRef.set(payload).await()
            friendship.id
        }

    suspend fun sendMessage(
        conversation: ArenaConversationDoc,
        senderName: String,
        rawText: String,
        messageType: String = "TEXT"
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "arena_conversations/${conversation.id}/messages") {
        val uid = requireUid()
        if (conversation.status == "BLOCKED") throw IllegalStateException("This conversation is blocked.")
        val friendshipSnap = db.collection("arena_friendships").document(conversation.id).get().await()
        if (!friendshipSnap.exists()) throw IllegalStateException("Messaging is only available between accepted friends.")
        val filter = ArenaSocialEngine.filterMessageSafety(rawText)
        if (!filter.isAllowed) throw IllegalArgumentException(filter.blockedReason ?: "Message blocked by safety filter.")

        val nowMillis = System.currentTimeMillis()
        val msgRef = db.collection("arena_conversations").document(conversation.id)
            .collection("messages").document(newId("msg"))
        val safeName = senderName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
        val updatedReads = conversation.readByMillis.toMutableMap().apply { put(uid, nowMillis) }

        val batch = db.batch()
        batch.set(
            msgRef,
            mapOf(
                "conversationId" to conversation.id,
                "senderUid" to uid,
                "senderName" to safeName,
                "text" to filter.sanitizedText,
                "messageType" to (if (messageType == "STARTER") "STARTER" else "TEXT"),
                "memberUids" to conversation.participantIds,
                "reactions" to emptyMap<String, String>(),
                "moderationStatus" to "CLEAN",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("arena_conversations").document(conversation.id),
            mapOf(
                "lastMessage" to filter.sanitizedText.take(180),
                "lastSenderUid" to uid,
                "lastMessageAtMillis" to nowMillis,
                "readByMillis" to updatedReads,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()

        val otherUid = conversation.otherUid(uid)
        if (otherUid.isNotBlank()) {
            sendNotificationSafe(
                recipientUid = otherUid,
                senderName = safeName,
                eventType = "MESSAGE",
                title = "New message",
                body = "$safeName sent a study message.",
                relatedEntityId = conversation.id
            )
        }
    }

    suspend fun markConversationRead(conversation: ArenaConversationDoc): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_conversations/${conversation.id}") {
            val uid = requireUid()
            if (conversation.status == "BLOCKED") return@runCatchingFirestore
            val updatedReads = conversation.readByMillis.toMutableMap().apply { put(uid, System.currentTimeMillis()) }
            db.collection("arena_conversations").document(conversation.id)
                .update(mapOf("readByMillis" to updatedReads, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }

    suspend fun reactToMessage(conversationId: String, message: ArenaMessageDoc, reactionKey: String): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_conversations/$conversationId/messages/${message.id}") {
            val uid = requireUid()
            val updated = message.reactions.toMutableMap()
            if (updated[uid] == reactionKey) updated.remove(uid) else updated[uid] = reactionKey
            db.collection("arena_conversations").document(conversationId)
                .collection("messages").document(message.id)
                .update("reactions", updated)
                .await()
        }

    suspend fun setConversationBlocked(conversation: ArenaConversationDoc, block: Boolean): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_conversations/${conversation.id}") {
            val uid = requireUid()
            val updated = conversation.blockedBy.toMutableSet()
            if (block) updated.add(uid) else updated.remove(uid)
            db.collection("arena_conversations").document(conversation.id)
                .update(
                    mapOf(
                        "blockedBy" to updated.toList(),
                        "status" to if (updated.isEmpty()) "ACTIVE" else "BLOCKED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }

    // --- In-App Notifications ---

    suspend fun sendNotificationSafe(
        recipientUid: String,
        senderName: String,
        eventType: String,
        title: String,
        body: String,
        relatedEntityId: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (recipientUid.isBlank() || recipientUid == uid) return
        try {
            val safeName = senderName.trim().take(28).ifBlank { "Student" }.let { if (it.length < 2) "Student" else it }
            db.collection("arena_notifications").document(newId("ntf")).set(
                mapOf(
                    "recipientUid" to recipientUid,
                    "senderUid" to uid,
                    "senderName" to safeName,
                    "eventType" to eventType,
                    "title" to title.take(60),
                    "body" to body.take(160),
                    "relatedEntityId" to relatedEntityId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking: notification delivery failure must never break primary social actions
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_notifications/$notificationId") {
            requireUid()
            db.collection("arena_notifications").document(notificationId).update("read", true).await()
        }

    suspend fun markAllNotificationsRead(ids: List<String>): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_notifications") {
            requireUid()
            if (ids.isEmpty()) return@runCatchingFirestore
            val batch = db.batch()
            ids.take(40).forEach { id ->
                batch.update(db.collection("arena_notifications").document(id), "read", true)
            }
            batch.commit().await()
        }

    // --- Safety Reports & Protected Moderation ---

    suspend fun submitSocialReport(
        reportedUid: String,
        contentType: SocialReportContentType,
        contentRef: String?,
        reason: ArenaReportReason,
        note: String?,
        roomId: String? = null
    ): Result<Unit> = runCatchingFirestore(OperationType.CREATE, "arena_reports") {
        val uid = requireUid()
        if (reportedUid == uid) throw IllegalArgumentException("Cannot submit a report against your own account.")
        val payload = buildMap<String, Any> {
            put("reporterUid", uid)
            put("reportedUid", reportedUid)
            put("contentType", contentType.key)
            if (!contentRef.isNullOrBlank()) put("contentRef", contentRef.take(200))
            if (!roomId.isNullOrBlank()) put("roomId", roomId.take(128))
            put("reason", reason.key)
            if (!note.isNullOrBlank()) put("note", note.trim().take(300))
            put("status", "SUBMITTED")
            put("createdAt", FieldValue.serverTimestamp())
        }
        db.collection("arena_reports").document(newId("rep")).set(payload).await()
    }

    suspend fun reviewReport(reportId: String, newStatus: String, moderatorNote: String?): Result<Unit> =
        runCatchingFirestore(OperationType.UPDATE, "arena_reports/$reportId") {
            requireUid()
            val update = buildMap<String, Any> {
                put("status", newStatus)
                if (!moderatorNote.isNullOrBlank()) put("moderatorNote", moderatorNote.trim().take(300))
            }
            db.collection("arena_reports").document(reportId).update(update).await()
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

internal fun DocumentSnapshot.stringList(field: String): List<String> =
    (get(field) as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

internal fun DocumentSnapshot.stringMap(field: String): Map<String, String> =
    (get(field) as? Map<*, *>)?.entries
        ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
        ?.toMap() ?: emptyMap()

internal fun DocumentSnapshot.longMap(field: String): Map<String, Long> =
    (get(field) as? Map<*, *>)?.entries
        ?.mapNotNull { (k, v) -> if (k is String && v is Number) k to v.toLong() else null }
        ?.toMap() ?: emptyMap()
