package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.cloud.ArenaCloudRepository
import com.example.data.cloud.ArenaCloudRoom
import com.example.data.cloud.ArenaCommunityRepository
import com.example.data.cloud.ArenaLeaderboardDoc
import com.example.data.cloud.ArenaReactionItem
import com.example.data.cloud.ArenaSafetyDoc
import com.example.data.cloud.ArenaSocialRepository
import com.example.domain.ArenaSocialEngine
import com.example.domain.SocialReportContentType
import com.example.domain.StudyArenaConstants
import com.example.domain.StudyArenaEngine
import com.example.ui.ArenaSocialViewModel
import com.example.ui.ArenaUiState
import com.example.ui.FocentraViewModel
import com.example.ui.StudyArenaCloudViewModel
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutFromArena
import com.example.ui.components.ArenaNotificationSheet
import com.example.ui.components.CommunityRulesDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SocialReportDialog
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun StudyArenaScreen(
    vm: FocentraViewModel,
    onNavigate: (String) -> Unit
) {
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val uid = currentUser?.uid

    if (uid == null) {
        StudyArenaContent(
            vm = vm,
            cloudVm = null,
            socialVm = null,
            currentUserId = null,
            onNavigate = onNavigate
        )
    } else {
        // Strict auth scoping: zero Firestore listeners run when signed out or across account switches
        key(uid) {
            val appContext = LocalContext.current.applicationContext
            val cloudVm: StudyArenaCloudViewModel = viewModel(
                key = "cloud_$uid",
                factory = viewModelFactory {
                    initializer {
                        StudyArenaCloudViewModel(
                            context = appContext,
                            repository = ArenaCloudRepository(appContext),
                            currentUserId = uid
                        )
                    }
                }
            )
            val socialVm: ArenaSocialViewModel = viewModel(
                key = "social_$uid",
                factory = viewModelFactory {
                    initializer {
                        val socialRepo = ArenaSocialRepository(appContext)
                        ArenaSocialViewModel(
                            context = appContext,
                            socialRepo = socialRepo,
                            communityRepo = ArenaCommunityRepository(socialRepo.db),
                            currentUserId = uid
                        )
                    }
                }
            )
            StudyArenaContent(
                vm = vm,
                cloudVm = cloudVm,
                socialVm = socialVm,
                currentUserId = uid,
                onNavigate = onNavigate
            )
        }
    }
}

private data class ArenaTabItem(val label: String, val badgeCount: Int = 0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyArenaContent(
    vm: FocentraViewModel,
    cloudVm: StudyArenaCloudViewModel?,
    socialVm: ArenaSocialViewModel?,
    currentUserId: String?,
    onNavigate: (String) -> Unit
) {
    val localRooms by vm.studyRooms.collectAsStateWithLifecycle()
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val chapters by vm.chapters.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val liveTimer by vm.timerDisplay.collectAsStateWithLifecycle()

    // Cloud Room state (preserved)
    val publicRoomsState: ArenaUiState<List<ArenaCloudRoom>> =
        cloudVm?.publicRooms?.collectAsStateWithLifecycle()?.value ?: ArenaUiState.Success(emptyList())
    val myRooms: List<ArenaCloudRoom> =
        cloudVm?.myRooms?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val activeRoomState: ArenaUiState<ArenaCloudRoom?> =
        cloudVm?.activeRoom?.collectAsStateWithLifecycle()?.value ?: ArenaUiState.Success(null)
    val reactions: List<ArenaReactionItem> =
        cloudVm?.reactions?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val leaderboardState: ArenaUiState<List<ArenaLeaderboardDoc>> =
        cloudVm?.leaderboard?.collectAsStateWithLifecycle()?.value ?: ArenaUiState.Success(emptyList())
    val safetySettings: ArenaSafetyDoc =
        cloudVm?.safetySettings?.collectAsStateWithLifecycle()?.value
            ?: ArenaSafetyDoc(id = "default", userId = "", dmsDisabled = true)
    val myFriendCode = cloudVm?.myFriendCode?.collectAsStateWithLifecycle()?.value ?: "FOCENT"
    val lastInviteCode = cloudVm?.lastCreatedInviteCode?.collectAsStateWithLifecycle()?.value
    val isSyncing = cloudVm?.isSyncing?.collectAsStateWithLifecycle()?.value ?: false
    val cloudBanner = cloudVm?.statusBanner?.collectAsStateWithLifecycle()?.value

    // Social Ecosystem state
    val myProfile = socialVm?.myProfile?.collectAsStateWithLifecycle()?.value
    val discoverableProfiles = socialVm?.discoverableProfiles?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val friendships = socialVm?.friendships?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val incomingRequests = socialVm?.incomingRequests?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val outgoingRequests = socialVm?.outgoingRequests?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val conversations = socialVm?.conversations?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val activeMessages = socialVm?.activeConversationMessages?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val myGroups = socialVm?.myGroups?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val publicGroups = socialVm?.publicGroups?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val activeGroupMessages = socialVm?.activeGroupMessages?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val myChallenges = socialVm?.myChallenges?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val invitedChallenges = socialVm?.invitedChallenges?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val publicChallenges = socialVm?.publicChallenges?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val activityFeed = socialVm?.activityFeed?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val notifications = socialVm?.notifications?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val notifPrefs = socialVm?.notifPrefs?.collectAsStateWithLifecycle()?.value ?: com.example.ui.SocialNotificationPrefs()
    val unreadMessages = socialVm?.unreadMessagesCount?.collectAsStateWithLifecycle()?.value ?: 0
    val unreadNotifications = socialVm?.unreadNotificationsCount?.collectAsStateWithLifecycle()?.value ?: 0
    val isModerator = socialVm?.isModerator?.collectAsStateWithLifecycle()?.value ?: false
    val modReports = socialVm?.moderatorReports?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val socialAchievements = socialVm?.socialAchievements?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val searchResult = socialVm?.searchResult?.collectAsStateWithLifecycle()?.value
    val viewedProfile = socialVm?.viewedProfile?.collectAsStateWithLifecycle()?.value
    val rulesAccepted = socialVm?.rulesAccepted?.collectAsStateWithLifecycle()?.value ?: false
    val mutedConvIds = socialVm?.mutedConversationIds?.collectAsStateWithLifecycle()?.value ?: emptySet()
    val archivedConvIds = socialVm?.archivedConversationIds?.collectAsStateWithLifecycle()?.value ?: emptySet()
    val clearedConvMap = socialVm?.clearedConvMillis?.collectAsStateWithLifecycle()?.value ?: emptyMap()
    val dismissedSuggestions = socialVm?.dismissedSuggestions?.collectAsStateWithLifecycle()?.value ?: emptySet()
    val socialBanner = socialVm?.statusBanner?.collectAsStateWithLifecycle()?.value
    val isSocialBusy = socialVm?.isBusy?.collectAsStateWithLifecycle()?.value ?: false

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val ext = FocentraThemeTokens.colors

    var tab by remember { mutableIntStateOf(0) } // 0=Home, 1=Friends, 2=Messages, 3=Challenges, 4=Profile
    var showCreate by remember { mutableStateOf(false) }
    var showJoinByCode by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showNotifSheet by remember { mutableStateOf(false) }
    var showModSheet by remember { mutableStateOf(false) }
    var localBanner by remember { mutableStateOf<String?>(null) }
    var inLiveRoom by remember { mutableStateOf(false) }
    var activeConversationId by remember { mutableStateOf<String?>(null) }
    var activeGroupId by remember { mutableStateOf<String?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf("All") }
    var preselectedChallengeFriendUid by remember { mutableStateOf<String?>(null) }
    var reportPayload by remember { mutableStateOf<Triple<String, String, SocialReportContentType>?>(null) }

    val verifiedStats = remember(sessions, prefs.dailyGoalMinutes, prefs.weeklyGoalMinutes, prefs.restDaysMask) {
        StudyArenaEngine.computeVerifiedStats(
            sessions = sessions,
            dailyGoalMinutes = prefs.dailyGoalMinutes,
            weeklyGoalMinutes = prefs.weeklyGoalMinutes,
            restDaysMask = prefs.restDaysMask
        )
    }
    val completedSessionsCount = remember(sessions) { sessions.count { it.completed && it.actualDurationSeconds >= 60 } }
    val completedRevisionCount = remember(tasks, chapters) {
        tasks.count {
            it.status == "COMPLETED" && (
                it.category.contains("REVIS", ignoreCase = true) ||
                    it.category.contains("PRACTIC", ignoreCase = true) ||
                    it.category.contains("PYQ", ignoreCase = true)
                )
        } + chapters.count { it.status in setOf("REVISED", "MASTERED") }
    }
    val totalFocusMins = remember(sessions) { sessions.sumOf { it.actualDurationSeconds } / 60 }
    val unlockedAchievements = remember(achievements) { achievements.filter { it.unlockedAtMillis != null } }
    val blockedSet = remember(safetySettings.blockedUids) { safetySettings.blockedUids.toSet() }
    val defaultSubject = remember(liveTimer.subjectName) {
        liveTimer.subjectName.takeIf { it in StudyArenaConstants.ALLOWED_SUBJECTS } ?: "General"
    }
    val myHealthyGroupScore = remember(verifiedStats) {
        ArenaSocialEngine.computeHealthyGroupScore(verifiedStats.weeklyMinutes, verifiedStats.streakDays, verifiedStats.goalsCompleted)
    }

    // Ensure profile exists automatically for returning or new signed-in Focentra users
    LaunchedEffect(currentUserId, myProfile?.id) {
        if (socialVm != null && myProfile == null && currentUserId != null) {
            socialVm.ensureProfileSynced(
                displayName = prefs.nickname,
                friendCode = myFriendCode,
                currentStreak = verifiedStats.streakDays,
                highestStreak = verifiedStats.streakDays,
                totalFocusMinutes = totalFocusMins,
                completedSessions = completedSessionsCount,
                weeklyFocusMinutes = verifiedStats.weeklyMinutes,
                goalsCompleted = verifiedStats.goalsCompleted,
                unlockedAchievementCount = unlockedAchievements.size,
                sessions = sessions
            )
        }
    }

    // Gate helper for UGC actions
    fun requireRulesAccepted(action: () -> Unit) {
        if (socialVm != null && !rulesAccepted) {
            showRulesDialog = true
        } else {
            action()
        }
    }

    // Live Study Room Sub-screen (preserved)
    if (inLiveRoom && cloudVm != null && currentUserId != null) {
        ArenaLiveRoomScreen(
            roomState = activeRoomState,
            reactions = reactions,
            currentUserId = currentUserId,
            myNickname = prefs.nickname,
            mySubject = defaultSubject,
            knownInviteCode = lastInviteCode,
            blockedUids = blockedSet,
            onBack = {
                cloudVm.clearLastInviteCode()
                cloudVm.closeRoomView()
                inLiveRoom = false
            },
            onUpdateMyStatus = { room, status -> cloudVm.updateMyPresence(room, status, prefs.nickname, defaultSubject) },
            onSendReaction = { room, preset, targetNick -> cloudVm.sendReaction(room, prefs.nickname, preset, targetNick) },
            onHostSetTimer = { room, durSec, newStatus -> cloudVm.hostSetTimerStatus(room, durSec, newStatus) },
            onHostRemove = { room, targetUid, ban -> cloudVm.hostRemoveParticipant(room, targetUid, ban) },
            onLeaveRoom = { room -> cloudVm.leaveRoom(room) { cloudVm.clearLastInviteCode(); inLiveRoom = false } },
            onDeleteRoom = { room -> cloudVm.deleteRoom(room) { cloudVm.clearLastInviteCode(); inLiveRoom = false } },
            onBlockUser = { targetUid -> cloudVm.blockUser(targetUid) },
            onReportUser = { targetUid, roomId, reason, note -> cloudVm.reportUser(targetUid, roomId, reason, note) },
            onOpenFocusTimer = { onNavigate(FocentraRoutes.FOCUS) },
            friends = friendships,
            onInviteFriend = { targetUid, room, code ->
                socialVm?.inviteFriendToRoom(targetUid, room.id, room.name, code)
            }
        )
        return
    }

    // Dialogs & Sheets
    if (showCreate) {
        CreateArenaRoomDialog(
            defaultSubject = defaultSubject,
            isSignedIn = cloudVm != null,
            onDismiss = { showCreate = false },
            onCreate = { name, category, subject, durationMins, isPrivate ->
                showCreate = false
                if (cloudVm != null) {
                    cloudVm.createRoom(name, category, subject, durationMins, isPrivate, prefs.nickname) {
                        socialVm?.recordRoomJoined()
                        inLiveRoom = true
                    }
                } else {
                    vm.createStudyRoom(name, category, StudyArenaEngine.examTagForCategory(category), durationMins, isPrivate)
                    localBanner = "Created solo room \"$name\"."
                }
            }
        )
    }

    if (showJoinByCode && cloudVm != null) {
        JoinByInviteCodeDialog(
            defaultSubject = defaultSubject,
            onDismiss = { showJoinByCode = false },
            onJoin = { code, subject ->
                showJoinByCode = false
                cloudVm.joinPrivateByCode(code, prefs.nickname, subject) {
                    socialVm?.recordRoomJoined()
                    inLiveRoom = true
                }
            }
        )
    }

    if (showSafetyDialog) {
        ArenaSafetySettingsDialog(
            blockedUids = safetySettings.blockedUids,
            onUnblock = { cloudVm?.unblockUser(it) },
            onDismiss = { showSafetyDialog = false }
        )
    }

    if (showRulesDialog && socialVm != null) {
        CommunityRulesDialog(
            alreadyAccepted = rulesAccepted,
            onAccept = { socialVm.acceptCommunityRules() },
            onDismiss = { showRulesDialog = false },
            onManageBlocked = { showSafetyDialog = true }
        )
    }

    if (showNotifSheet && socialVm != null) {
        ArenaNotificationSheet(
            notifications = notifications,
            prefs = notifPrefs,
            onUpdatePrefs = { socialVm.updateNotifPrefs(it) },
            onMarkRead = { socialVm.markNotificationRead(it) },
            onMarkAllRead = { socialVm.markAllNotificationsRead() },
            onDismiss = { showNotifSheet = false }
        )
    }

    if (showModSheet && socialVm != null && isModerator) {
        ArenaModerationSheet(
            reports = modReports,
            onReview = { id, status, note -> socialVm.reviewReport(id, status, note) },
            onDismiss = { showModSheet = false }
        )
    }

    if (viewedProfile != null && socialVm != null && currentUserId != null) {
        val isFriend = friendships.any { it.otherUid(currentUserId) == viewedProfile.userId }
        ViewFriendProfileSheet(
            profile = viewedProfile,
            isAlreadyFriend = isFriend,
            onAddFriend = {
                socialVm.sendFriendRequest(viewedProfile.userId, viewedProfile.displayName, viewedProfile.username, viewedProfile.avatarId, viewedProfile.friendCode, blockedSet)
            },
            onReport = { reportPayload = Triple(viewedProfile.userId, viewedProfile.displayName, SocialReportContentType.PROFILE) },
            onDismiss = { socialVm.clearViewedProfile() }
        )
    }

    if (reportPayload != null && socialVm != null) {
        val (targetUid, targetLabel, type) = reportPayload!!
        SocialReportDialog(
            targetLabel = targetLabel,
            initialType = type,
            onSubmit = { cType, reason, note -> socialVm.submitReport(targetUid, cType, targetLabel, reason, note) },
            onDismiss = { reportPayload = null }
        )
    }

    val bannerText = socialBanner ?: cloudBanner ?: localBanner
    val arenaTabs = listOf(
        ArenaTabItem("Home"),
        ArenaTabItem("Friends", incomingRequests.size),
        ArenaTabItem("Messages", unreadMessages),
        ArenaTabItem("Challenges", invitedChallenges.size),
        ArenaTabItem("Profile")
    )

    val activeConversation = conversations.firstOrNull { it.id == activeConversationId }
    val activeGroup = (myGroups + publicGroups).firstOrNull { it.id == activeGroupId }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (tab == 0 && activeConversation == null && activeGroup == null) {
                FloatingActionButton(
                    onClick = { showCreate = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                    modifier = Modifier.testTag("arena_create_room_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create study room")
                }
            }
        }
    ) { pad ->
        FocentraBackdrop {
            Box(modifier = Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    // Header
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Focentra Arena",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (currentUserId != null) {
                                        StatusPill(text = "Live", icon = Icons.Default.CloudDone, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(
                                        "Connect. Focus. Compete. Grow.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (socialVm != null) {
                                    Box {
                                        IconButton(
                                            onClick = { showNotifSheet = true },
                                            modifier = Modifier.testTag("arena_notifications_button")
                                        ) {
                                            Icon(Icons.Default.Notifications, contentDescription = "Arena updates", tint = MaterialTheme.colorScheme.onBackground)
                                        }
                                        if (unreadNotifications > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(top = 10.dp, end = 10.dp)
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                    }
                                    if (isModerator) {
                                        IconButton(onClick = { showModSheet = true }, modifier = Modifier.testTag("arena_moderator_button")) {
                                            Icon(Icons.Default.Policy, contentDescription = "Moderator review", tint = ext.amberHighlight)
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { if (socialVm != null) showRulesDialog = true else showSafetyDialog = true },
                                    modifier = Modifier.testTag("arena_safety_button")
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = "Rules and safety", tint = MaterialTheme.colorScheme.primary)
                                }
                                if (currentUserId != null) {
                                    IconButton(
                                        onClick = {
                                            signOutFromArena(credentialManager, scope) {
                                                activeConversationId = null
                                                activeGroupId = null
                                                localBanner = "Signed out of Focentra Arena."
                                            }
                                        },
                                        modifier = Modifier.testTag("arena_signout_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    // 5 Main Arena Destinations
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        arenaTabs.forEachIndexed { idx, item ->
                            val selected = tab == idx
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary else ext.card)
                                    .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        tab = idx
                                        if (idx != 2) { activeConversationId = null; socialVm?.stopObservingConversation() }
                                        if (idx != 3) { activeGroupId = null; socialVm?.stopObservingGroupMessages() }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("arena_tab_${item.label.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        item.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (item.badgeCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                "${item.badgeCount}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!bannerText.isNullOrBlank()) {
                            item {
                                FocentraCard(highlightedBorder = true) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(bannerText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { socialVm?.clearBanner(); cloudVm?.clearBanner(); localBanner = null }) {
                                            Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // Auth gate for tabs 1..4 when signed out
                        if (cloudVm == null || socialVm == null || currentUserId == null) {
                            if (tab == 4) {
                                item {
                                    ArenaProfileTab(
                                        profile = null,
                                        fallbackName = prefs.nickname,
                                        friendCode = "SIGNIN",
                                        friendsCount = 0,
                                        currentStreak = verifiedStats.streakDays,
                                        highestStreak = verifiedStats.streakDays,
                                        totalFocusMinutes = totalFocusMins,
                                        completedSessions = completedSessionsCount,
                                        weeklyFocusMinutes = verifiedStats.weeklyMinutes,
                                        goalsCompleted = verifiedStats.goalsCompleted,
                                        unlockedAchievementCount = unlockedAchievements.size,
                                        sessions = sessions,
                                        socialAchievements = emptyList(),
                                        unlockedBadgeTitles = unlockedAchievements.map { it.title },
                                        onSaveProfile = { _, _, _, _, _, _, _, _, _, _, _ -> localBanner = "Sign in with Google to save your Arena profile." },
                                        onShareMilestone = { _, _ -> localBanner = "Sign in with Google to share milestones." }
                                    )
                                }
                            } else {
                                item {
                                    FocentraCard(elevated = true, highlightedBorder = true) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Default.VerifiedUser, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                            Text("Join Focentra Arena", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "Sign in with Google to connect with study friends, send safe messages, join communities, and compete fairly.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        GoogleSignInButton(
                                            text = "Continue with Google",
                                            onAuthSuccess = { localBanner = "Welcome to Focentra Arena!" },
                                            onAuthError = { msg -> localBanner = msg }
                                        )
                                    }
                                }
                                if (tab == 0) {
                                    item { SectionHeader(title = "Solo Rooms (${localRooms.size})") }
                                    if (localRooms.isEmpty()) {
                                        item {
                                            FocentraInfoCard(
                                                title = "No solo rooms",
                                                body = "Create a private room to focus anytime offline.",
                                                icon = Icons.Default.CloudOff,
                                                accentColor = ext.textMuted
                                            )
                                        }
                                    } else {
                                        items(localRooms, key = { "solo_${it.id}" }) { room ->
                                            FocentraCard(elevated = false) {
                                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(room.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                                        Text("${room.category} • ${room.sessionDurationMinutes}m", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    IconButton(onClick = {
                                                        vm.startRoomSession(room)
                                                        vm.startFocusSession("COUNTDOWN", "NORMAL", null, room.category, null, room.name, room.sessionDurationMinutes)
                                                        onNavigate(FocentraRoutes.FOCUS)
                                                    }) {
                                                        FocentraIconWell(Icons.Default.PlayArrow, MaterialTheme.colorScheme.primary, 40.dp, 22.dp)
                                                    }
                                                    IconButton(onClick = { vm.deleteStudyRoom(room) }) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Delete ${room.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            when (tab) {
                                // HOME
                                0 -> {
                                    item {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedButton(onClick = { showJoinByCode = true }, modifier = Modifier.weight(1f).testTag("arena_join_code_button")) {
                                                Icon(Icons.Default.Key, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Join Code")
                                            }
                                            Button(
                                                enabled = !isSyncing,
                                                onClick = { cloudVm.syncVerifiedStats(verifiedStats, prefs.nickname, sessions, liveTimer.isActive) },
                                                modifier = Modifier.weight(1f).testTag("arena_sync_stats_button")
                                            ) {
                                                Icon(Icons.Default.Sync, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(if (isSyncing) "Syncing..." else "Sync Stats")
                                            }
                                        }
                                    }

                                    // Community Activity Feed, Greeting & Active Challenges
                                    item {
                                        val liveRoomsTotal = (publicRoomsState as? ArenaUiState.Success)?.data?.size ?: 0
                                        ArenaActivityFeedSection(
                                            currentUserId = currentUserId,
                                            displayName = myProfile?.displayName ?: prefs.nickname,
                                            avatarId = myProfile?.avatarId ?: "leaf_emerald",
                                            weeklyMinutes = verifiedStats.weeklyMinutes,
                                            friendsCount = friendships.size,
                                            liveRoomsCount = liveRoomsTotal + myRooms.size,
                                            pendingRequestsCount = incomingRequests.size,
                                            challengeInvitesCount = invitedChallenges.size,
                                            suggestedGroups = publicGroups.filter { g -> myGroups.none { it.id == g.id } },
                                            activities = activityFeed,
                                            activeChallenges = myChallenges,
                                            canShareMilestone = completedSessionsCount > 0 || verifiedStats.streakDays > 0,
                                            onShareMilestone = {
                                                requireRulesAccepted {
                                                    val msg = if (verifiedStats.streakDays > 0)
                                                        "Reached a ${verifiedStats.streakDays}-day focus streak on Focentra!"
                                                    else
                                                        "Completed $completedSessionsCount focus sessions today!"
                                                    socialVm.shareMilestone(if (verifiedStats.streakDays > 0) "STREAK" else "DAILY_GOAL", msg)
                                                }
                                            },
                                            onReact = { act, rx -> socialVm.reactToActivity(act, rx) },
                                            onOpenFriends = { tab = 1 },
                                            onOpenChallenges = { tab = 3 },
                                            onOpenGroup = { g ->
                                                activeGroupId = g.id
                                                socialVm.observeGroupMessages(g.id)
                                                socialVm.syncGroupScore(g, myHealthyGroupScore)
                                                tab = 3
                                            },
                                            onJoinGroup = { g ->
                                                requireRulesAccepted { socialVm.joinGroup(g, myHealthyGroupScore) }
                                            }
                                        )
                                    }

                                    // Live Study Rooms (preserved)
                                    if (myRooms.isNotEmpty()) {
                                        item { SectionHeader(title = "My Live Rooms") }
                                        items(myRooms, key = { "my_${it.id}" }) { room ->
                                            CloudRoomCard(
                                                room = room,
                                                isJoined = true,
                                                isHost = room.hostUid == currentUserId,
                                                onOpen = { cloudVm.openRoom(room.id); inLiveRoom = true }
                                            )
                                        }
                                    }

                                    item {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SectionHeader(title = "Public Live Study Rooms")
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                (listOf("All") + StudyArenaConstants.ROOM_CATEGORIES).forEach { cat ->
                                                    FocentraChip(label = cat, selected = selectedCategoryFilter == cat, onClick = { selectedCategoryFilter = cat })
                                                }
                                            }
                                        }
                                    }

                                    when (publicRoomsState) {
                                        is ArenaUiState.Loading -> item {
                                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        is ArenaUiState.Error -> item {
                                            FocentraInfoCard("Unable to Load Rooms", publicRoomsState.message, accentColor = ext.danger)
                                        }
                                        is ArenaUiState.Success -> {
                                            val filtered = if (selectedCategoryFilter == "All") publicRoomsState.data else publicRoomsState.data.filter { it.category == selectedCategoryFilter }
                                            if (filtered.isEmpty()) {
                                                item {
                                                    EmptyStateCard(
                                                        icon = Icons.Default.Groups,
                                                        title = "No live rooms here yet",
                                                        description = "Create a quiet focus room and invite your study friends.",
                                                        ctaText = "Create Room",
                                                        onCta = { showCreate = true }
                                                    )
                                                }
                                            } else {
                                                items(filtered, key = { "pub_${it.id}" }) { room ->
                                                    CloudRoomCard(
                                                        room = room,
                                                        isJoined = currentUserId in room.memberUids,
                                                        isHost = room.hostUid == currentUserId,
                                                        onOpen = {
                                                            cloudVm.joinPublicRoom(room, prefs.nickname, defaultSubject) {
                                                                socialVm.recordRoomJoined()
                                                                inLiveRoom = true
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (localRooms.isNotEmpty()) {
                                        item { SectionHeader(title = "Solo Rooms (${localRooms.size})") }
                                        items(localRooms, key = { "local_${it.id}" }) { room ->
                                            FocentraCard(elevated = false) {
                                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            StatusPill(text = room.examTag)
                                                            if (room.isPrivate) StatusPill(text = "Code: ${room.inviteCode}", icon = Icons.Default.Lock, color = ext.warning)
                                                        }
                                                        Spacer(Modifier.height(4.dp))
                                                        Text(room.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                                        Text("${room.category} • ${room.sessionDurationMinutes}m", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    IconButton(onClick = {
                                                        vm.startRoomSession(room)
                                                        vm.startFocusSession("COUNTDOWN", "NORMAL", null, room.category, null, room.name, room.sessionDurationMinutes)
                                                        onNavigate(FocentraRoutes.FOCUS)
                                                    }) {
                                                        FocentraIconWell(Icons.Default.PlayArrow, MaterialTheme.colorScheme.primary, 40.dp, 22.dp)
                                                    }
                                                    IconButton(onClick = { vm.deleteStudyRoom(room) }) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Delete ${room.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // FRIENDS
                                1 -> item {
                                    ArenaFriendsTab(
                                        currentUserId = currentUserId,
                                        myProfile = myProfile,
                                        friendships = friendships,
                                        incomingRequests = incomingRequests,
                                        outgoingRequests = outgoingRequests,
                                        discoverableProfiles = discoverableProfiles,
                                        dismissedSuggestions = dismissedSuggestions,
                                        blockedUids = blockedSet,
                                        searchResult = searchResult,
                                        isBusy = isSocialBusy,
                                        onSearch = { socialVm.searchStudent(it) },
                                        onSendRequest = { uid, name, uname, av, code ->
                                            requireRulesAccepted { socialVm.sendFriendRequest(uid, name, uname, av, code, blockedSet) }
                                        },
                                        onAcceptRequest = { socialVm.acceptFriendRequest(it) },
                                        onRejectRequest = { socialVm.rejectFriendRequest(it) },
                                        onCancelRequest = { socialVm.cancelFriendRequest(it) },
                                        onViewProfile = { socialVm.loadStudentProfile(it) },
                                        onStartChat = { f ->
                                            socialVm.openConversation(f) { convId ->
                                                activeConversationId = convId
                                                tab = 2
                                            }
                                        },
                                        onRemoveFriend = { socialVm.removeFriend(it) },
                                        onBlockUser = { cloudVm.blockUser(it) },
                                        onReportUser = { uid, label, type -> reportPayload = Triple(uid, label, type) },
                                        onDismissSuggestion = { socialVm.dismissSuggestion(it) },
                                        onChallengeFriend = { uid ->
                                            preselectedChallengeFriendUid = uid
                                            tab = 3
                                        },
                                        onOpenBlocked = { showSafetyDialog = true }
                                    )
                                }

                                // MESSAGES
                                2 -> item {
                                    if (activeConversation != null) {
                                        LaunchedEffect(activeConversation.id) {
                                            socialVm.markConversationRead(activeConversation)
                                        }
                                        ArenaChatScreen(
                                            currentUserId = currentUserId,
                                            conversation = activeConversation,
                                            messages = activeMessages,
                                            isMuted = activeConversation.id in mutedConvIds,
                                            isArchived = activeConversation.id in archivedConvIds,
                                            clearedAfterMillis = clearedConvMap[activeConversation.id] ?: 0L,
                                            onBack = { activeConversationId = null; socialVm.stopObservingConversation() },
                                            onSendMessage = { txt, type, onSent ->
                                                requireRulesAccepted { socialVm.sendMessage(activeConversation, txt, type, onSent) }
                                            },
                                            onReact = { msg, rx -> socialVm.reactToMessage(activeConversation.id, msg, rx) },
                                            onToggleMute = { socialVm.toggleMuteConversation(activeConversation.id) },
                                            onToggleArchive = { socialVm.toggleArchiveConversation(activeConversation.id) },
                                            onClearLocal = { socialVm.clearConversationLocally(activeConversation.id) },
                                            onToggleBlock = { blk ->
                                                socialVm.setConversationBlocked(activeConversation, blk)
                                                if (blk) cloudVm.blockUser(activeConversation.otherUid(currentUserId))
                                                else cloudVm.unblockUser(activeConversation.otherUid(currentUserId))
                                            },
                                            onReport = { uid, type -> reportPayload = Triple(uid, activeConversation.otherName(currentUserId), type) }
                                        )
                                    } else {
                                        ArenaMessagesTab(
                                            currentUserId = currentUserId,
                                            conversations = conversations,
                                            mutedIds = mutedConvIds,
                                            archivedIds = archivedConvIds,
                                            onOpenChat = { conv ->
                                                activeConversationId = conv.id
                                                socialVm.observeConversation(conv.id)
                                            },
                                            onGoToFriends = { tab = 1 }
                                        )
                                    }
                                }

                                // CHALLENGES, COMMUNITIES & RANKINGS
                                3 -> item {
                                    if (activeGroup != null) {
                                        ArenaGroupDetailScreen(
                                            currentUserId = currentUserId,
                                            group = activeGroup,
                                            messages = activeGroupMessages,
                                            onBack = { activeGroupId = null; socialVm.stopObservingGroupMessages() },
                                            onSendMessage = { txt, onSent -> requireRulesAccepted { socialVm.sendGroupMessage(activeGroup, txt, onSent) } },
                                            onPostAnnouncement = { socialVm.postGroupAnnouncement(activeGroup, it) },
                                            onApproveMember = { uid, ok -> socialVm.approveGroupMember(activeGroup, uid, ok) },
                                            onSetMod = { uid, isMod -> socialVm.setGroupModerator(activeGroup, uid, isMod) },
                                            onRemoveMember = { uid, ban -> socialVm.removeOrBanGroupMember(activeGroup, uid, ban) },
                                            onLeaveGroup = { socialVm.leaveGroup(activeGroup); activeGroupId = null },
                                            onReport = { uid, type -> reportPayload = Triple(uid, activeGroup.name, type) }
                                        )
                                    } else {
                                        val lbDocs = (leaderboardState as? ArenaUiState.Success)?.data ?: emptyList()
                                        ArenaChallengesAndGroupsTab(
                                            currentUserId = currentUserId,
                                            myScore = myHealthyGroupScore,
                                            myChallenges = myChallenges,
                                            invitedChallenges = invitedChallenges,
                                            publicChallenges = publicChallenges,
                                            myGroups = myGroups,
                                            publicGroups = publicGroups,
                                            leaderboardDocs = lbDocs,
                                            friendships = friendships,
                                            onCreateChallenge = { title, desc, type, subj, target, days, vis, invited ->
                                                requireRulesAccepted { socialVm.createChallenge(title, desc, type, subj, target, days, vis, invited) }
                                            },
                                            onJoinChallenge = { socialVm.joinChallenge(it) },
                                            onLeaveChallenge = { socialVm.leaveChallenge(it) },
                                            onSyncChallenge = { c ->
                                                socialVm.syncChallengeProgress(
                                                    challenge = c,
                                                    sessions = sessions,
                                                    dailyGoalMinutes = prefs.dailyGoalMinutes,
                                                    completedRevisionTasks = completedRevisionCount,
                                                    onCompleted = { vm.previewSfx(com.example.services.FocentraSfx.ACHIEVEMENT_UNLOCK) }
                                                )
                                            },
                                            onCreateGroup = { name, av, desc, cat, subj, rules, isPriv, limit ->
                                                requireRulesAccepted { socialVm.createGroup(name, av, desc, cat, subj, rules, isPriv, limit, myHealthyGroupScore) }
                                            },
                                            onJoinGroup = { g -> requireRulesAccepted { socialVm.joinGroup(g, myHealthyGroupScore) } },
                                            onOpenGroup = { g ->
                                                activeGroupId = g.id
                                                socialVm.observeGroupMessages(g.id)
                                                socialVm.syncGroupScore(g, myHealthyGroupScore)
                                            },
                                            onReport = { uid, label, type -> reportPayload = Triple(uid, label, type) },
                                            preselectedFriendUid = preselectedChallengeFriendUid,
                                            onClearPreselectedFriend = { preselectedChallengeFriendUid = null }
                                        )
                                    }
                                }

                                // PROFILE
                                else -> item {
                                    ArenaProfileTab(
                                        profile = myProfile,
                                        fallbackName = prefs.nickname,
                                        friendCode = myFriendCode,
                                        friendsCount = friendships.size,
                                        currentStreak = verifiedStats.streakDays,
                                        highestStreak = maxOf(verifiedStats.streakDays, (myProfile?.highestStreak ?: 0L).toInt()),
                                        totalFocusMinutes = totalFocusMins,
                                        completedSessions = completedSessionsCount,
                                        weeklyFocusMinutes = verifiedStats.weeklyMinutes,
                                        goalsCompleted = verifiedStats.goalsCompleted,
                                        unlockedAchievementCount = unlockedAchievements.size,
                                        sessions = sessions,
                                        socialAchievements = socialAchievements,
                                        unlockedBadgeTitles = unlockedAchievements.map { it.title },
                                        onSaveProfile = { u, n, av, bio, interests, subjects, pinned, vis, sStreak, sAct, sRank ->
                                            socialVm.saveProfileEdits(
                                                username = u, displayName = n, avatarId = av, bio = bio,
                                                friendCode = myFriendCode, interests = interests, subjects = subjects,
                                                pinnedBadges = pinned, visibility = vis, shareStreak = sStreak,
                                                shareActivity = sAct, shareInRankings = sRank,
                                                currentStreak = verifiedStats.streakDays,
                                                highestStreak = maxOf(verifiedStats.streakDays, (myProfile?.highestStreak ?: 0L).toInt()),
                                                totalFocusMinutes = totalFocusMins,
                                                completedSessions = completedSessionsCount,
                                                weeklyFocusMinutes = verifiedStats.weeklyMinutes,
                                                goalsCompleted = verifiedStats.goalsCompleted,
                                                unlockedAchievementCount = unlockedAchievements.size,
                                                sessions = sessions
                                            )
                                        },
                                        onShareMilestone = { type, summary ->
                                            requireRulesAccepted { socialVm.shareMilestone(type, summary) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
