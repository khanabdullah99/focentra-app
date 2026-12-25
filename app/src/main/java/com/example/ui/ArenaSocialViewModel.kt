package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.ArenaActivityDoc
import com.example.data.cloud.ArenaChallengeDoc
import com.example.data.cloud.ArenaCommunityRepository
import com.example.data.cloud.ArenaConversationDoc
import com.example.data.cloud.ArenaFriendRequestDoc
import com.example.data.cloud.ArenaFriendshipDoc
import com.example.data.cloud.ArenaGroupDoc
import com.example.data.cloud.ArenaGroupMessageDoc
import com.example.data.cloud.ArenaMessageDoc
import com.example.data.cloud.ArenaNotificationDoc
import com.example.data.cloud.ArenaProfileDoc
import com.example.data.cloud.ArenaReportDoc
import com.example.data.cloud.ArenaSocialRepository
import com.example.data.cloud.ArenaUsernamePreview
import com.example.data.cloud.FriendRequestOutcome
import com.example.data.cloud.friendlyFirestoreMessage
import com.example.data.local.FocusSessionEntity
import com.example.domain.ArenaReportReason
import com.example.domain.ArenaSocialConstants
import com.example.domain.ArenaSocialEngine
import com.example.domain.ChallengeType
import com.example.domain.SocialAchievementProgress
import com.example.domain.SocialReaction
import com.example.domain.SocialReportContentType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SocialNotificationPrefs(
    val notifyFriends: Boolean = true,
    val notifyMessages: Boolean = true,
    val notifyChallenges: Boolean = true,
    val notifyRooms: Boolean = true,
    val notifyAchievements: Boolean = true,
    val hidePreview: Boolean = false
)

/**
 * Auth-scoped ViewModel powering Focentra Arena's social ecosystem.
 * Instantiated inside key(uid) so listeners never run unauthenticated.
 */
class ArenaSocialViewModel(
    context: Context,
    val socialRepo: ArenaSocialRepository,
    val communityRepo: ArenaCommunityRepository,
    val currentUserId: String
) : ViewModel() {

    private val prefs = context.getSharedPreferences("focentra_social_prefs_$currentUserId", Context.MODE_PRIVATE)

    // Core streams
    private val _myProfile = MutableStateFlow<ArenaProfileDoc?>(null)
    val myProfile: StateFlow<ArenaProfileDoc?> = _myProfile.asStateFlow()

    private val _discoverableProfiles = MutableStateFlow<List<ArenaProfileDoc>>(emptyList())
    val discoverableProfiles: StateFlow<List<ArenaProfileDoc>> = _discoverableProfiles.asStateFlow()

    private val _friendRequests = MutableStateFlow<List<ArenaFriendRequestDoc>>(emptyList())
    val friendRequests: StateFlow<List<ArenaFriendRequestDoc>> = _friendRequests.asStateFlow()

    private val _friendships = MutableStateFlow<List<ArenaFriendshipDoc>>(emptyList())
    val friendships: StateFlow<List<ArenaFriendshipDoc>> = _friendships.asStateFlow()

    private val _conversations = MutableStateFlow<List<ArenaConversationDoc>>(emptyList())
    val conversations: StateFlow<List<ArenaConversationDoc>> = _conversations.asStateFlow()

    private val _activeConversationMessages = MutableStateFlow<List<ArenaMessageDoc>>(emptyList())
    val activeConversationMessages: StateFlow<List<ArenaMessageDoc>> = _activeConversationMessages.asStateFlow()

    private val _publicGroups = MutableStateFlow<List<ArenaGroupDoc>>(emptyList())
    val publicGroups: StateFlow<List<ArenaGroupDoc>> = _publicGroups.asStateFlow()

    private val _myGroups = MutableStateFlow<List<ArenaGroupDoc>>(emptyList())
    val myGroups: StateFlow<List<ArenaGroupDoc>> = _myGroups.asStateFlow()

    private val _activeGroupMessages = MutableStateFlow<List<ArenaGroupMessageDoc>>(emptyList())
    val activeGroupMessages: StateFlow<List<ArenaGroupMessageDoc>> = _activeGroupMessages.asStateFlow()

    private val _myChallenges = MutableStateFlow<List<ArenaChallengeDoc>>(emptyList())
    val myChallenges: StateFlow<List<ArenaChallengeDoc>> = _myChallenges.asStateFlow()

    private val _invitedChallenges = MutableStateFlow<List<ArenaChallengeDoc>>(emptyList())
    val invitedChallenges: StateFlow<List<ArenaChallengeDoc>> = _invitedChallenges.asStateFlow()

    private val _publicChallenges = MutableStateFlow<List<ArenaChallengeDoc>>(emptyList())
    val publicChallenges: StateFlow<List<ArenaChallengeDoc>> = _publicChallenges.asStateFlow()

    private val _friendActivity = MutableStateFlow<List<ArenaActivityDoc>>(emptyList())
    private val _publicActivity = MutableStateFlow<List<ArenaActivityDoc>>(emptyList())
    val activityFeed: StateFlow<List<ArenaActivityDoc>> =
        combine(_friendActivity, _publicActivity) { f, p ->
            (f + p).distinctBy { it.id }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _notifications = MutableStateFlow<List<ArenaNotificationDoc>>(emptyList())
    val notifications: StateFlow<List<ArenaNotificationDoc>> = _notifications.asStateFlow()

    private val _isModerator = MutableStateFlow(false)
    val isModerator: StateFlow<Boolean> = _isModerator.asStateFlow()

    private val _moderatorReports = MutableStateFlow<List<ArenaReportDoc>>(emptyList())
    val moderatorReports: StateFlow<List<ArenaReportDoc>> = _moderatorReports.asStateFlow()

    // Search & UI state
    private val _searchResult = MutableStateFlow<ArenaUsernamePreview?>(null)
    val searchResult: StateFlow<ArenaUsernamePreview?> = _searchResult.asStateFlow()

    private val _hasSearched = MutableStateFlow(false)
    val hasSearched: StateFlow<Boolean> = _hasSearched.asStateFlow()

    private val _busyFriendActionUids = MutableStateFlow<Set<String>>(emptySet())
    val busyFriendActionUids: StateFlow<Set<String>> = _busyFriendActionUids.asStateFlow()

    private val _viewedProfile = MutableStateFlow<ArenaProfileDoc?>(null)
    val viewedProfile: StateFlow<ArenaProfileDoc?> = _viewedProfile.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Local per-UID preferences
    private val _rulesAccepted = MutableStateFlow(prefs.getBoolean("rules_accepted", false))
    val rulesAccepted: StateFlow<Boolean> = _rulesAccepted.asStateFlow()

    private val _notifPrefs = MutableStateFlow(loadNotifPrefs())
    val notifPrefs: StateFlow<SocialNotificationPrefs> = _notifPrefs.asStateFlow()

    private val _mutedConversationIds = MutableStateFlow(loadSet("muted_convs"))
    val mutedConversationIds: StateFlow<Set<String>> = _mutedConversationIds.asStateFlow()

    private val _archivedConversationIds = MutableStateFlow(loadSet("archived_convs"))
    val archivedConversationIds: StateFlow<Set<String>> = _archivedConversationIds.asStateFlow()

    private val _mutedGroupIds = MutableStateFlow(loadSet("muted_groups"))
    val mutedGroupIds: StateFlow<Set<String>> = _mutedGroupIds.asStateFlow()

    private val _dismissedSuggestions = MutableStateFlow(loadSet("dismissed_suggestions"))
    val dismissedSuggestions: StateFlow<Set<String>> = _dismissedSuggestions.asStateFlow()

    private val _clearedConvMillis = MutableStateFlow(loadClearedMap())
    val clearedConvMillis: StateFlow<Map<String, Long>> = _clearedConvMillis.asStateFlow()

    private val _reactionsGivenCount = MutableStateFlow(prefs.getInt("reactions_given", 0))
    private val _roomsJoinedCount = MutableStateFlow(prefs.getInt("rooms_joined", 0))

    // Derived flows
    val incomingRequests: StateFlow<List<ArenaFriendRequestDoc>> =
        combine(_friendRequests, _myProfile) { list, _ ->
            list.filter { it.status == "PENDING" && it.receiverUid == currentUserId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val outgoingRequests: StateFlow<List<ArenaFriendRequestDoc>> =
        combine(_friendRequests, _myProfile) { list, _ ->
            list.filter { it.status == "PENDING" && it.senderUid == currentUserId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadMessagesCount: StateFlow<Int> =
        combine(_conversations, _mutedConversationIds) { convs, muted ->
            convs.count { it.id !in muted && it.isUnreadFor(currentUserId) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val unreadNotificationsCount: StateFlow<Int> =
        combine(_notifications, _notifPrefs) { notifs, p ->
            notifs.count { !it.read && isNotifCategoryEnabled(it.eventType, p) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val socialAchievements: StateFlow<List<SocialAchievementProgress>> =
        combine(
            _friendships,
            _myGroups,
            _myChallenges,
            _reactionsGivenCount,
            _roomsJoinedCount
        ) { friends, groups, challenges, reacts, rooms ->
            val completed = challenges.count { (it.participantProgress[currentUserId] ?: 0L) >= it.targetValue }
            ArenaSocialEngine.evaluateSocialAchievements(
                friendCount = friends.size,
                joinedRoomsCount = rooms,
                joinedGroupsCount = groups.size,
                reactionsGivenCount = reacts,
                challengesParticipatedCount = challenges.size,
                challengesCompletedCount = completed
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeMessagesJob: Job? = null
    private var activeGroupMessagesJob: Job? = null
    private var moderatorReportsJob: Job? = null
    private var hasAttemptedAutoSync: Boolean = false
    private var hasShownPermissionNotice: Boolean = false

    init {
        startCoreListeners()
    }

    private fun extractError(e: Throwable): Throwable? = when {
        e is FirebaseFirestoreException -> e
        e is CancellationException && e.cause != null -> e.cause
        e !is CancellationException -> e
        else -> null
    }

    private fun loadSet(key: String): Set<String> = prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()

    private fun saveSet(key: String, values: Set<String>) {
        prefs.edit().putStringSet(key, values).apply()
    }

    private fun loadClearedMap(): Map<String, Long> =
        prefs.getStringSet("cleared_conv_entries", emptySet()).orEmpty()
            .mapNotNull { entry ->
                val idx = entry.lastIndexOf(':')
                if (idx <= 0) return@mapNotNull null
                val ts = entry.substring(idx + 1).toLongOrNull() ?: return@mapNotNull null
                entry.substring(0, idx) to ts
            }.toMap()

    private fun loadNotifPrefs() = SocialNotificationPrefs(
        notifyFriends = prefs.getBoolean("n_friends", true),
        notifyMessages = prefs.getBoolean("n_messages", true),
        notifyChallenges = prefs.getBoolean("n_challenges", true),
        notifyRooms = prefs.getBoolean("n_rooms", true),
        notifyAchievements = prefs.getBoolean("n_achievements", true),
        hidePreview = prefs.getBoolean("n_hide_preview", false)
    )

    fun isNotifCategoryEnabled(eventType: String, p: SocialNotificationPrefs): Boolean = when (eventType) {
        "FRIEND_REQUEST", "FRIEND_ACCEPTED" -> p.notifyFriends
        "MESSAGE" -> p.notifyMessages
        "CHALLENGE_INVITE", "CHALLENGE_COMPLETE" -> p.notifyChallenges
        "ROOM_INVITE", "GROUP_JOIN" -> p.notifyRooms
        "MILESTONE" -> p.notifyAchievements
        else -> true
    }

    private fun reportListenerError(err: Throwable) {
        val msg = err.message.orEmpty()
        if (msg.contains("PERMISSION_DENIED", ignoreCase = true)) {
            if (!hasShownPermissionNotice) {
                hasShownPermissionNotice = true
                _statusBanner.value = "Social sync needs updated Firestore rules on this Firebase project. Live local study features remain available."
            }
        } else {
            _statusBanner.value = friendlyFirestoreMessage(err)
        }
    }

    private fun startCoreListeners() {
        viewModelScope.launch {
            socialRepo.observeMyProfile(currentUserId)
                .catch { e -> extractError(e)?.let { reportListenerError(it) } ?: throw e }
                .collect { _myProfile.value = it }
        }
        viewModelScope.launch {
            socialRepo.observeDiscoverableProfiles()
                .catch { e -> extractError(e) ?: throw e }
                .collect { _discoverableProfiles.value = it.filter { p -> p.userId != currentUserId } }
        }
        viewModelScope.launch {
            socialRepo.observeFriendRequests(currentUserId)
                .catch { e -> extractError(e) ?: throw e }
                .collect { _friendRequests.value = it }
        }
        viewModelScope.launch {
            socialRepo.observeFriendships(currentUserId)
                .catch { e -> extractError(e) ?: throw e }
                .collect { _friendships.value = it }
        }
        viewModelScope.launch {
            socialRepo.observeConversations(currentUserId)
                .catch { e -> extractError(e) ?: throw e }
                .collect { _conversations.value = it }
        }
        viewModelScope.launch {
            communityRepo.observePublicGroups()
                .catch { e -> extractError(e) ?: throw e }
                .collect { _publicGroups.value = it }
        }
        viewModelScope.launch {
            communityRepo.observeMyGroups(currentUserId)
                .catch { e -> extractError(e) ?: throw e }
                .collect { _myGroups.value = it }
        }
        viewModelScope.launch {
            communityRepo.observeMyChallenges(currentUserId)
                .catch { e -> extractError(e) ?: throw e }
                .collect { _myChallenges.value = it }
        }
        viewModelScope.launch {
            communityRepo.observeInvitedChallenges(currentUserId)
                .catch { e -> extractError(e) ?: throw e }
                .collect { _invitedChallenges.value = it }
        }
        viewModelScope.launch {
            communityRepo.observePublicChallenges()
                .catch { e -> extractError(e) ?: throw e }
                .collect { _publicChallenges.value = it }
        }
        viewModelScope.launch {
            communityRepo.observeFriendActivity(currentUserId)
                .catch { e -> extractError(e) ?: throw e }
                .collect { _friendActivity.value = it }
        }
        viewModelScope.launch {
            communityRepo.observePublicActivity()
                .catch { e -> extractError(e) ?: throw e }
                .collect { _publicActivity.value = it }
        }
        viewModelScope.launch {
            socialRepo.observeNotifications(currentUserId)
                .catch { e -> extractError(e) ?: throw e }
                .collect { _notifications.value = it }
        }
        viewModelScope.launch {
            val isMod = socialRepo.checkIsModerator(currentUserId)
            _isModerator.value = isMod
            if (isMod) {
                moderatorReportsJob?.cancel()
                moderatorReportsJob = viewModelScope.launch {
                    socialRepo.observeReportsAsModerator()
                        .catch { e -> extractError(e) ?: throw e }
                        .collect { _moderatorReports.value = it }
                }
            }
        }
    }

    fun clearBanner() { _statusBanner.value = null }
    fun clearSearchResult() {
        _searchResult.value = null
        _hasSearched.value = false
    }
    fun clearViewedProfile() { _viewedProfile.value = null }

    fun acceptCommunityRules() {
        val now = System.currentTimeMillis()
        prefs.edit().putBoolean("rules_accepted", true).apply()
        _rulesAccepted.value = true
        if (_myProfile.value != null) {
            viewModelScope.launch {
                socialRepo.syncRulesAccepted(now)
            }
        }
    }

    fun recordRoomJoined() {
        val next = _roomsJoinedCount.value + 1
        prefs.edit().putInt("rooms_joined", next).apply()
        _roomsJoinedCount.value = next
    }

    fun updateNotifPrefs(next: SocialNotificationPrefs) {
        prefs.edit()
            .putBoolean("n_friends", next.notifyFriends)
            .putBoolean("n_messages", next.notifyMessages)
            .putBoolean("n_challenges", next.notifyChallenges)
            .putBoolean("n_rooms", next.notifyRooms)
            .putBoolean("n_achievements", next.notifyAchievements)
            .putBoolean("n_hide_preview", next.hidePreview)
            .apply()
        _notifPrefs.value = next
    }

    fun toggleMuteConversation(convId: String) {
        val next = _mutedConversationIds.value.toMutableSet().apply { if (!add(convId)) remove(convId) }
        saveSet("muted_convs", next)
        _mutedConversationIds.value = next
    }

    fun toggleArchiveConversation(convId: String) {
        val next = _archivedConversationIds.value.toMutableSet().apply { if (!add(convId)) remove(convId) }
        saveSet("archived_convs", next)
        _archivedConversationIds.value = next
    }

    fun clearConversationLocally(convId: String) {
        val next = _clearedConvMillis.value.toMutableMap().apply { put(convId, System.currentTimeMillis()) }
        prefs.edit().putStringSet("cleared_conv_entries", next.entries.map { "${it.key}:${it.value}" }.toSet()).apply()
        _clearedConvMillis.value = next
        _statusBanner.value = "Chat history cleared on this device."
    }

    fun toggleMuteGroup(groupId: String) {
        val next = _mutedGroupIds.value.toMutableSet().apply { if (!add(groupId)) remove(groupId) }
        saveSet("muted_groups", next)
        _mutedGroupIds.value = next
    }

    fun dismissSuggestion(uid: String) {
        val next = _dismissedSuggestions.value + uid
        saveSet("dismissed_suggestions", next)
        _dismissedSuggestions.value = next
    }

    // --- Actions ---

    fun ensureProfileSynced(
        displayName: String,
        friendCode: String,
        currentStreak: Int,
        highestStreak: Int,
        totalFocusMinutes: Int,
        completedSessions: Int,
        weeklyFocusMinutes: Int,
        goalsCompleted: Int,
        unlockedAchievementCount: Int,
        sessions: List<FocusSessionEntity>,
        avatarId: String = "",
        preferredUsername: String = "",
        bio: String = "",
        visibility: String = "FRIENDS",
        interests: List<String> = emptyList(),
        subjects: List<String> = emptyList(),
        pinnedBadges: List<String> = emptyList(),
        shareStreak: Boolean = true,
        shareActivity: Boolean = true,
        shareInRankings: Boolean = true
    ) {
        if (hasAttemptedAutoSync) return
        val existing = _myProfile.value
        val activeCsv = ArenaSocialEngine.buildActiveDaysCsv(sessions)
        if (existing == null) {
            hasAttemptedAutoSync = true
            val validPrefUsername = preferredUsername.takeIf { ArenaSocialEngine.validateUsername(it).isValid }
            val defaultUsername = validPrefUsername ?: ArenaSocialEngine.defaultUsernameFrom(displayName, currentUserId)
            val defaultAvatar = avatarId.takeIf { id -> ArenaSocialConstants.AVATARS.any { it.id == id } }
                ?: ArenaSocialConstants.AVATARS[(currentUserId.hashCode() and 0x7FFFFFFF) % ArenaSocialConstants.AVATARS.size].id
            viewModelScope.launch {
                runCatching {
                    socialRepo.upsertProfile(
                        existing = null,
                        username = defaultUsername,
                        displayName = displayName,
                        avatarId = defaultAvatar,
                        bio = bio,
                        friendCode = friendCode,
                        interests = interests,
                        subjects = subjects,
                        pinnedBadges = pinnedBadges,
                        visibility = visibility,
                        shareStreak = shareStreak,
                        shareActivity = shareActivity,
                        shareInRankings = shareInRankings,
                        currentStreak = currentStreak,
                        highestStreak = highestStreak,
                        totalFocusMinutes = totalFocusMinutes,
                        completedSessions = completedSessions,
                        weeklyFocusMinutes = weeklyFocusMinutes,
                        goalsCompleted = goalsCompleted,
                        unlockedAchievementCount = unlockedAchievementCount,
                        activeDaysCsv = activeCsv,
                        friendCount = _friendships.value.size,
                        rulesAcceptedAtMillis = if (_rulesAccepted.value) System.currentTimeMillis() else 0L
                    )
                }
            }
        }
    }

    fun saveProfileEdits(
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
        sessions: List<FocusSessionEntity>
    ) = launchAction("Profile updated.") {
        socialRepo.upsertProfile(
            existing = _myProfile.value,
            username = username,
            displayName = displayName,
            avatarId = avatarId,
            bio = bio,
            friendCode = friendCode,
            interests = interests,
            subjects = subjects,
            pinnedBadges = pinnedBadges,
            visibility = visibility,
            shareStreak = shareStreak,
            shareActivity = shareActivity,
            shareInRankings = shareInRankings,
            currentStreak = currentStreak,
            highestStreak = highestStreak,
            totalFocusMinutes = totalFocusMinutes,
            completedSessions = completedSessions,
            weeklyFocusMinutes = weeklyFocusMinutes,
            goalsCompleted = goalsCompleted,
            unlockedAchievementCount = unlockedAchievementCount,
            activeDaysCsv = ArenaSocialEngine.buildActiveDaysCsv(sessions),
            friendCount = _friendships.value.size,
            rulesAcceptedAtMillis = if (_rulesAccepted.value) System.currentTimeMillis() else 0L
        ).getOrThrow()
    }

    fun searchStudent(query: String) = viewModelScope.launch {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            clearSearchResult()
            return@launch
        }
        _isBusy.value = true
        _searchResult.value = null
        _hasSearched.value = false
        val result = if (trimmed.length == 6 && trimmed.all { it.isLetterOrDigit() } && !trimmed.contains("_")) {
            socialRepo.lookupByFriendCode(trimmed)
        } else {
            socialRepo.lookupByUsername(trimmed.removePrefix("@"))
        }
        _isBusy.value = false
        _hasSearched.value = true
        result.fold(
            onSuccess = { _searchResult.value = it },
            onFailure = {
                _hasSearched.value = false
                _statusBanner.value = it.message?.takeIf { m -> m.isNotBlank() && m.length < 100 }
                    ?: "Connection failed. Try again."
            }
        )
    }

    fun loadStudentProfile(targetUid: String) = viewModelScope.launch {
        socialRepo.getProfile(targetUid).fold(
            onSuccess = {
                if (it == null) _statusBanner.value = "This student keeps their profile private."
                else _viewedProfile.value = it
            },
            onFailure = { _statusBanner.value = friendlyFirestoreMessage(it) }
        )
    }

    fun sendFriendRequest(
        targetUid: String,
        targetName: String,
        targetUsername: String,
        targetAvatarId: String,
        targetCode: String,
        blockedUids: Set<String>,
        fallbackDisplayName: String = "Student",
        fallbackAvatarId: String = "leaf_emerald",
        fallbackFriendCode: String = ""
    ) {
        if (targetUid in _busyFriendActionUids.value) return
        _busyFriendActionUids.value = _busyFriendActionUids.value + targetUid
        viewModelScope.launch {
            try {
                val activeProfile = _myProfile.value
                    ?: socialRepo.getProfile(currentUserId).getOrNull()
                    ?: run {
                        val autoUsername = ArenaSocialEngine.defaultUsernameFrom(fallbackDisplayName, currentUserId)
                        socialRepo.upsertProfile(
                            existing = null,
                            username = autoUsername,
                            displayName = fallbackDisplayName,
                            avatarId = fallbackAvatarId,
                            bio = "",
                            friendCode = fallbackFriendCode,
                            interests = emptyList(),
                            subjects = emptyList(),
                            pinnedBadges = emptyList(),
                            visibility = "FRIENDS",
                            shareStreak = true,
                            shareActivity = true,
                            shareInRankings = true,
                            currentStreak = 0,
                            highestStreak = 0,
                            totalFocusMinutes = 0,
                            completedSessions = 0,
                            weeklyFocusMinutes = 0,
                            goalsCompleted = 0,
                            unlockedAchievementCount = 0,
                            activeDaysCsv = "",
                            friendCount = _friendships.value.size,
                            rulesAcceptedAtMillis = System.currentTimeMillis()
                        ).getOrThrow()
                        ArenaProfileDoc(
                            id = currentUserId,
                            userId = currentUserId,
                            username = autoUsername,
                            displayName = fallbackDisplayName,
                            avatarId = fallbackAvatarId,
                            friendCode = fallbackFriendCode
                        )
                    }
                val outcome = socialRepo.sendFriendRequest(
                    myProfile = activeProfile,
                    targetUid = targetUid,
                    targetName = targetName,
                    targetUsername = targetUsername,
                    targetAvatarId = targetAvatarId,
                    targetCode = targetCode,
                    blockedUids = blockedUids
                ).getOrThrow()
                _statusBanner.value = when (outcome) {
                    FriendRequestOutcome.ACCEPTED_MUTUAL -> "Friend request accepted."
                    FriendRequestOutcome.SENT -> "Request sent."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusBanner.value = e.message?.takeIf { it.isNotBlank() && it.length < 140 }
                    ?: "Connection failed. Try again."
            } finally {
                _busyFriendActionUids.value = _busyFriendActionUids.value - targetUid
            }
        }
    }

    fun acceptFriendRequest(req: ArenaFriendRequestDoc) = launchAction("Friend request accepted.") {
        socialRepo.acceptFriendRequest(req).getOrThrow()
    }

    fun rejectFriendRequest(req: ArenaFriendRequestDoc) = launchAction("Request declined.") {
        socialRepo.updateFriendRequestStatus(req, "REJECTED").getOrThrow()
    }

    fun cancelFriendRequest(req: ArenaFriendRequestDoc) = launchAction("Request cancelled.") {
        socialRepo.updateFriendRequestStatus(req, "CANCELLED").getOrThrow()
    }

    fun removeFriend(friendshipId: String) = launchAction("Friend removed.") {
        socialRepo.removeFriend(friendshipId).getOrThrow()
    }

    fun openConversation(friendship: ArenaFriendshipDoc, onReady: (String) -> Unit) = viewModelScope.launch {
        socialRepo.getOrCreateConversation(friendship).fold(
            onSuccess = { convId ->
                observeConversation(convId)
                onReady(convId)
            },
            onFailure = { _statusBanner.value = friendlyFirestoreMessage(it) }
        )
    }

    fun observeConversation(convId: String) {
        activeMessagesJob?.cancel()
        _activeConversationMessages.value = emptyList()
        activeMessagesJob = viewModelScope.launch {
            socialRepo.observeMessages(convId, currentUserId)
                .catch { e -> extractError(e)?.let { _statusBanner.value = friendlyFirestoreMessage(it) } ?: throw e }
                .collect { _activeConversationMessages.value = it }
        }
    }

    fun stopObservingConversation() {
        activeMessagesJob?.cancel()
        activeMessagesJob = null
    }

    fun sendMessage(conversation: ArenaConversationDoc, rawText: String, messageType: String = "TEXT", onSent: () -> Unit = {}) {
        val name = _myProfile.value?.displayName ?: "Student"
        viewModelScope.launch {
            socialRepo.sendMessage(conversation, name, rawText, messageType).fold(
                onSuccess = { onSent() },
                onFailure = { _statusBanner.value = it.message ?: friendlyFirestoreMessage(it) }
            )
        }
    }

    fun markConversationRead(conversation: ArenaConversationDoc) = viewModelScope.launch {
        if (conversation.isUnreadFor(currentUserId)) socialRepo.markConversationRead(conversation)
    }

    fun reactToMessage(conversationId: String, msg: ArenaMessageDoc, reaction: SocialReaction) = viewModelScope.launch {
        socialRepo.reactToMessage(conversationId, msg, reaction.key)
    }

    fun setConversationBlocked(conversation: ArenaConversationDoc, block: Boolean) =
        launchAction(if (block) "Conversation blocked." else "Conversation unblocked.") {
            socialRepo.setConversationBlocked(conversation, block).getOrThrow()
        }

    fun blockUserAndCleanup(targetUid: String) = viewModelScope.launch {
        val matchingConv = _conversations.value.firstOrNull { targetUid in it.participantIds }
        if (matchingConv != null && currentUserId !in matchingConv.blockedBy) {
            socialRepo.setConversationBlocked(matchingConv, true)
        }
        val matchingFriend = _friendships.value.firstOrNull { targetUid in it.userIds }
        if (matchingFriend != null) {
            socialRepo.removeFriend(matchingFriend.id)
        }
    }

    fun deleteMySocialProfile() = launchAction("Arena profile deleted. Your local study data is safe.") {
        val uname = _myProfile.value?.username
        val code = _myProfile.value?.friendCode
        socialRepo.deleteMySocialProfile(uname, code).getOrThrow()
        _myProfile.value = null
        prefs.edit().putBoolean("rules_accepted", false).apply()
        _rulesAccepted.value = false
    }

    // --- Group Actions ---

    fun createGroup(name: String, avatarKey: String, description: String, category: String, subject: String, rules: String, isPrivate: Boolean, limit: Int, myScore: Int) =
        launchAction("Study community created!") {
            val myName = _myProfile.value?.displayName ?: "Student"
            communityRepo.createGroup(myName, name, avatarKey, description, category, subject, rules, isPrivate, limit, myScore).getOrThrow()
        }

    fun joinGroup(group: ArenaGroupDoc, myScore: Int) =
        launchAction(if (group.visibility == "PRIVATE") "Join request sent." else "Joined ${group.name}!") {
            val myName = _myProfile.value?.displayName ?: "Student"
            if (group.visibility == "PRIVATE") communityRepo.requestPrivateGroupJoin(group).getOrThrow()
            else communityRepo.joinPublicGroup(group, myName, myScore).getOrThrow()
        }

    fun observeGroupMessages(groupId: String) {
        activeGroupMessagesJob?.cancel()
        _activeGroupMessages.value = emptyList()
        activeGroupMessagesJob = viewModelScope.launch {
            communityRepo.observeGroupMessages(groupId, currentUserId)
                .catch { e -> extractError(e) ?: throw e }
                .collect { _activeGroupMessages.value = it }
        }
    }

    fun stopObservingGroupMessages() { activeGroupMessagesJob?.cancel(); activeGroupMessagesJob = null }

    fun sendGroupMessage(group: ArenaGroupDoc, text: String, onSent: () -> Unit = {}) = viewModelScope.launch {
        val myName = _myProfile.value?.displayName ?: "Student"
        communityRepo.sendGroupMessage(group, myName, text).fold(
            onSuccess = { onSent() },
            onFailure = { _statusBanner.value = it.message ?: friendlyFirestoreMessage(it) }
        )
    }

    fun approveGroupMember(group: ArenaGroupDoc, targetUid: String, approve: Boolean) =
        launchAction(if (approve) "Member approved." else "Request dismissed.") {
            communityRepo.approveGroupMember(group, targetUid, approve).getOrThrow()
        }

    fun setGroupModerator(group: ArenaGroupDoc, targetUid: String, isMod: Boolean) =
        launchAction(if (isMod) "Promoted to moderator." else "Moderator role removed.") {
            communityRepo.setGroupModerator(group, targetUid, isMod).getOrThrow()
        }

    fun postGroupAnnouncement(group: ArenaGroupDoc, text: String) =
        launchAction("Announcement updated.") {
            communityRepo.postGroupAnnouncement(group, text).getOrThrow()
        }

    fun removeOrBanGroupMember(group: ArenaGroupDoc, targetUid: String, ban: Boolean) =
        launchAction(if (ban) "Member banned." else "Member removed.") {
            communityRepo.removeOrBanGroupMember(group, targetUid, ban).getOrThrow()
        }

    fun leaveGroup(group: ArenaGroupDoc) = launchAction("Left ${group.name}.") {
        communityRepo.leaveGroup(group).getOrThrow()
    }

    // --- Challenge Actions ---

    fun createChallenge(title: String, description: String, type: ChallengeType, subject: String, target: Int, days: Int, visibility: String, invitedUids: List<String>, groupId: String? = null) =
        launchAction("Challenge created!") {
            val myName = _myProfile.value?.displayName ?: "Student"
            communityRepo.createChallenge(myName, title, description, type, subject, target, days, visibility, invitedUids, groupId).getOrThrow()
        }

    fun joinChallenge(challenge: ArenaChallengeDoc) = launchAction("Joined ${challenge.title}!") {
        val myName = _myProfile.value?.displayName ?: "Student"
        communityRepo.joinChallenge(challenge, myName).getOrThrow()
    }

    fun leaveChallenge(challenge: ArenaChallengeDoc) = launchAction("Left challenge.") {
        communityRepo.leaveChallenge(challenge).getOrThrow()
    }

    fun syncChallengeProgress(
        challenge: ArenaChallengeDoc,
        sessions: List<FocusSessionEntity>,
        dailyGoalMinutes: Int,
        completedRevisionTasks: Int,
        onCompleted: (() -> Unit)? = null
    ) =
        viewModelScope.launch {
            val value = ArenaSocialEngine.computeChallengeProgressFromSessions(
                challengeType = ChallengeType.fromKey(challenge.challengeType),
                subject = challenge.subject,
                startAtMillis = challenge.startAtMillis,
                endAtMillis = challenge.endAtMillis,
                dailyGoalMinutes = dailyGoalMinutes,
                sessions = sessions,
                completedRevisionTasks = completedRevisionTasks
            )
            communityRepo.updateChallengeProgress(challenge, value).fold(
                onSuccess = { completed ->
                    _statusBanner.value = if (completed) "Challenge completed! Great consistency." else "Progress synced: $value / ${challenge.targetValue}."
                    if (completed) onCompleted?.invoke()
                },
                onFailure = { _statusBanner.value = friendlyFirestoreMessage(it) }
            )
        }

    fun inviteFriendToRoom(targetUid: String, roomId: String, roomName: String, inviteCode: String?) =
        launchAction("Room invitation sent!") {
            val myName = _myProfile.value?.displayName ?: "Student"
            val body = if (!inviteCode.isNullOrBlank()) {
                "$myName invited you to \"$roomName\" (Code: $inviteCode)."
            } else {
                "$myName invited you to join \"$roomName\" in Arena."
            }
            socialRepo.sendNotificationSafe(
                recipientUid = targetUid,
                senderName = myName,
                eventType = "ROOM_INVITE",
                title = "Study room invite",
                body = body,
                relatedEntityId = roomId
            )
        }

    fun syncGroupScore(group: ArenaGroupDoc, myScore: Int) = viewModelScope.launch {
        val myName = _myProfile.value?.displayName ?: "Student"
        communityRepo.syncMyGroupScore(group, myName, myScore)
    }

    // --- Activity Feed, Notifications & Reports ---

    fun shareMilestone(activityType: String, summary: String, badgeCode: String? = null, isPublic: Boolean = false) =
        launchAction("Milestone shared!") {
            val profile = _myProfile.value ?: throw IllegalStateException("Set up your profile first.")
            val friendUids = _friendships.value.map { it.otherUid(currentUserId) }.filter { it.isNotBlank() }
            communityRepo.publishActivity(profile.displayName, profile.avatarId, activityType, summary, badgeCode, if (isPublic) "PUBLIC" else "FRIENDS", friendUids).getOrThrow()
        }

    fun reactToActivity(activity: ArenaActivityDoc, reaction: SocialReaction) = viewModelScope.launch {
        val already = activity.reactedBy[currentUserId]
        communityRepo.toggleActivityReaction(activity, reaction).onSuccess {
            if (already == null) {
                val next = _reactionsGivenCount.value + 1
                prefs.edit().putInt("reactions_given", next).apply()
                _reactionsGivenCount.value = next
            }
        }
    }

    fun markNotificationRead(id: String) = viewModelScope.launch { socialRepo.markNotificationRead(id) }

    fun markAllNotificationsRead() = viewModelScope.launch {
        val unreadIds = _notifications.value.filter { !it.read }.map { it.id }
        socialRepo.markAllNotificationsRead(unreadIds)
    }

    fun submitReport(reportedUid: String, contentType: SocialReportContentType, contentRef: String?, reason: ArenaReportReason, note: String?, roomId: String? = null) =
        launchAction("Report submitted privately for review.") {
            socialRepo.submitSocialReport(reportedUid, contentType, contentRef, reason, note, roomId).getOrThrow()
        }

    fun reviewReport(reportId: String, status: String, note: String?) = launchAction("Report status updated.") {
        socialRepo.reviewReport(reportId, status, note).getOrThrow()
    }

    private fun launchAction(successMsg: String, block: suspend () -> Unit) = viewModelScope.launch {
        _isBusy.value = true
        try {
            block()
            _statusBanner.value = successMsg
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _statusBanner.value = e.message?.takeIf { it.isNotBlank() && it.length < 140 } ?: friendlyFirestoreMessage(e)
        } finally {
            _isBusy.value = false
        }
    }
}
