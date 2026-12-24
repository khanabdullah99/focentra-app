package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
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
import com.example.data.cloud.ArenaFriendDoc
import com.example.data.cloud.ArenaLeaderboardDoc
import com.example.data.cloud.ArenaReactionItem
import com.example.data.cloud.ArenaSafetyDoc
import com.example.domain.ArenaRankingSnapshot
import com.example.domain.ArenaReportReason
import com.example.domain.LeaderboardScope
import com.example.domain.StudyArenaConstants
import com.example.domain.StudyArenaEngine
import com.example.domain.TimeUtils
import com.example.ui.ArenaUiState
import com.example.ui.FocentraViewModel
import com.example.ui.StudyArenaCloudViewModel
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutFromArena
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraProgressCard
import com.example.ui.components.FocentraSegmentedTabs
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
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
            currentUserId = null,
            onNavigate = onNavigate
        )
    } else {
        // Strict auth scoping: zero Firestore listeners exist when signed out or across account switches
        key(uid) {
            val appContext = LocalContext.current.applicationContext
            val cloudVm: StudyArenaCloudViewModel = viewModel(
                key = uid,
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
            StudyArenaContent(
                vm = vm,
                cloudVm = cloudVm,
                currentUserId = uid,
                onNavigate = onNavigate
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyArenaContent(
    vm: FocentraViewModel,
    cloudVm: StudyArenaCloudViewModel?,
    currentUserId: String?,
    onNavigate: (String) -> Unit
) {
    val localRooms by vm.studyRooms.collectAsStateWithLifecycle()
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val liveTimer by vm.timerDisplay.collectAsStateWithLifecycle()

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
    val friends: List<ArenaFriendDoc> =
        cloudVm?.friends?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val safetySettings: ArenaSafetyDoc =
        cloudVm?.safetySettings?.collectAsStateWithLifecycle()?.value
            ?: ArenaSafetyDoc(id = "default", userId = "", dmsDisabled = true)
    val myFriendCode = cloudVm?.myFriendCode?.collectAsStateWithLifecycle()?.value ?: ""
    val lastInviteCode = cloudVm?.lastCreatedInviteCode?.collectAsStateWithLifecycle()?.value
    val isSyncing = cloudVm?.isSyncing?.collectAsStateWithLifecycle()?.value ?: false
    val cloudBanner = cloudVm?.statusBanner?.collectAsStateWithLifecycle()?.value

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val ext = FocentraThemeTokens.colors

    var tab by remember { mutableIntStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var showJoinByCode by remember { mutableStateOf(false) }
    var showAddFriend by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var localBanner by remember { mutableStateOf<String?>(null) }
    var inLiveRoom by remember { mutableStateOf(false) }
    var selectedCategoryFilter by remember { mutableStateOf("All") }
    var leaderboardScope by remember { mutableStateOf(LeaderboardScope.WEEKLY) }
    var selectedSubjectFilter by remember { mutableStateOf(StudyArenaConstants.ALLOWED_SUBJECTS.first()) }
    var reportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val verifiedStats = remember(sessions, prefs.dailyGoalMinutes, prefs.weeklyGoalMinutes, prefs.restDaysMask) {
        StudyArenaEngine.computeVerifiedStats(
            sessions = sessions,
            dailyGoalMinutes = prefs.dailyGoalMinutes,
            weeklyGoalMinutes = prefs.weeklyGoalMinutes,
            restDaysMask = prefs.restDaysMask
        )
    }
    val level = remember(prefs.totalXp) { TimeUtils.xpLevelInfo(prefs.totalXp) }
    val blockedSet = remember(safetySettings.blockedUids) { safetySettings.blockedUids.toSet() }
    val friendUidSet = remember(friends) { friends.map { it.friendUid }.toSet() }
    val defaultSubject = remember(liveTimer.subjectName) {
        liveTimer.subjectName.takeIf { it in StudyArenaConstants.ALLOWED_SUBJECTS } ?: "General"
    }

    // Live Room Screen (opened from any cloud room)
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
            onUpdateMyStatus = { room, status ->
                cloudVm.updateMyPresence(room, status, prefs.nickname, defaultSubject)
            },
            onSendReaction = { room, preset, targetNick ->
                cloudVm.sendReaction(room, prefs.nickname, preset, targetNick)
            },
            onHostSetTimer = { room, durSec, newStatus ->
                cloudVm.hostSetTimerStatus(room, durSec, newStatus)
            },
            onHostRemove = { room, targetUid, ban ->
                cloudVm.hostRemoveParticipant(room, targetUid, ban)
            },
            onLeaveRoom = { room ->
                cloudVm.leaveRoom(room) {
                    cloudVm.clearLastInviteCode()
                    inLiveRoom = false
                }
            },
            onDeleteRoom = { room ->
                cloudVm.deleteRoom(room) {
                    cloudVm.clearLastInviteCode()
                    inLiveRoom = false
                }
            },
            onBlockUser = { targetUid -> cloudVm.blockUser(targetUid) },
            onReportUser = { targetUid, roomId, reason, note ->
                cloudVm.reportUser(targetUid, roomId, reason, note)
            },
            onOpenFocusTimer = { onNavigate(FocentraRoutes.FOCUS) }
        )
        return
    }

    // Dialogs
    if (showCreate) {
        CreateArenaRoomDialog(
            defaultSubject = defaultSubject,
            isSignedIn = cloudVm != null,
            onDismiss = { showCreate = false },
            onCreate = { name, category, subject, durationMins, isPrivate ->
                showCreate = false
                if (cloudVm != null) {
                    cloudVm.createRoom(
                        name = name,
                        category = category,
                        subject = subject,
                        durationMinutes = durationMins,
                        privateRoom = isPrivate,
                        nickname = prefs.nickname,
                        onRoomReady = { inLiveRoom = true }
                    )
                } else {
                    vm.createStudyRoom(
                        name = name,
                        category = category,
                        examTag = StudyArenaEngine.examTagForCategory(category),
                        durationMin = durationMins,
                        isPrivate = isPrivate
                    )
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
                    inLiveRoom = true
                }
            }
        )
    }

    if (showAddFriend && cloudVm != null) {
        AddFriendCodeDialog(
            myFriendCode = myFriendCode,
            onDismiss = { showAddFriend = false },
            onAdd = { code ->
                showAddFriend = false
                cloudVm.addFriendByCode(code)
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

    if (reportTarget != null && cloudVm != null) {
        val (targetUid, targetNick) = reportTarget!!
        ReportParticipantDialog(
            targetNickname = targetNick,
            onDismiss = { reportTarget = null },
            onSubmit = { reason, note ->
                cloudVm.reportUser(targetUid, null, reason, note)
                reportTarget = null
            }
        )
    }

    val bannerText = cloudBanner ?: localBanner

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (tab == 0) {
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
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Study Arena",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showSafetyDialog = true },
                                    modifier = Modifier.testTag("arena_safety_button")
                                ) {
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = "Safety and privacy settings",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (currentUserId != null) {
                                    IconButton(
                                        onClick = {
                                            signOutFromArena(credentialManager, scope) {
                                                localBanner = "Signed out of Study Arena."
                                            }
                                        },
                                        modifier = Modifier.testTag("arena_signout_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = "Sign out of Study Arena",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (currentUserId != null) {
                                StatusPill(text = "Live", icon = Icons.Default.CloudDone, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                "Private by default",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FocentraSegmentedTabs(
                        tabs = listOf("Rooms", "Leaderboards", "Badges"),
                        selectedIndex = tab,
                        onSelect = { tab = it }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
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
                                        Text(
                                            bannerText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = {
                                            cloudVm?.clearBanner()
                                            localBanner = null
                                        }) {
                                            Icon(Icons.Default.Close, contentDescription = "Dismiss message", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        when (tab) {
                            0 -> {
                                // Google Sign-In Gate Card (strictly for cloud Study Arena sync only)
                                if (cloudVm == null) {
                                    item {
                                        FocentraCard(elevated = true, highlightedBorder = true) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.VerifiedUser,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    "Join Live Study Rooms",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onBackground
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                "Sign in to join live study rooms and rankings.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(12.dp))
                                            GoogleSignInButton(
                                                text = "Continue with Google",
                                                onAuthSuccess = { localBanner = "Signed in to Study Arena." },
                                                onAuthError = { msg -> localBanner = msg }
                                            )
                                        }
                                    }
                                } else {
                                    // Quick Join Private + Sync Stats actions
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { showJoinByCode = true },
                                                modifier = Modifier.weight(1f).testTag("arena_join_code_button")
                                            ) {
                                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Join Code")
                                            }
                                            Button(
                                                enabled = !isSyncing,
                                                onClick = {
                                                    cloudVm.syncVerifiedStats(
                                                        stats = verifiedStats,
                                                        nickname = prefs.nickname,
                                                        localSessions = sessions,
                                                        isTimerActive = liveTimer.isActive
                                                    )
                                                },
                                                modifier = Modifier.weight(1f).testTag("arena_sync_stats_button")
                                            ) {
                                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(if (isSyncing) "Syncing..." else "Sync Stats")
                                            }
                                        }
                                    }

                                    // Friends' Activity
                                    val lbDocs = (leaderboardState as? ArenaUiState.Success)?.data ?: emptyList()
                                    if (friends.isNotEmpty()) {
                                        item {
                                            FriendsActivityCard(
                                                friends = friends,
                                                leaderboardDocs = lbDocs,
                                                blockedUids = blockedSet
                                            )
                                        }
                                    }

                                    // My Joined / Private Cloud Rooms
                                    if (myRooms.isNotEmpty()) {
                                        item { SectionHeader(title = "My Rooms") }
                                        items(myRooms, key = { "my_${it.id}" }) { room ->
                                            CloudRoomCard(
                                                room = room,
                                                isJoined = true,
                                                isHost = room.hostUid == currentUserId,
                                                onOpen = {
                                                    cloudVm.openRoom(room.id)
                                                    inLiveRoom = true
                                                }
                                            )
                                        }
                                    }

                                    // Category filter chips for all 7 required categories
                                    item {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SectionHeader(title = "Public Study Rooms")
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                (listOf("All") + StudyArenaConstants.ROOM_CATEGORIES).forEach { cat ->
                                                    FocentraChip(
                                                        label = cat,
                                                        selected = selectedCategoryFilter == cat,
                                                        onClick = { selectedCategoryFilter = cat }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    when (publicRoomsState) {
                                        is ArenaUiState.Loading -> {
                                            item {
                                                Box(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                        is ArenaUiState.Error -> {
                                            item {
                                                FocentraInfoCard(
                                                    title = "Unable to Load Live Rooms",
                                                    body = publicRoomsState.message,
                                                    accentColor = ext.danger
                                                )
                                            }
                                        }
                                        is ArenaUiState.Success -> {
                                            val allPublic = publicRoomsState.data
                                            val filtered = if (selectedCategoryFilter == "All") {
                                                allPublic
                                            } else {
                                                allPublic.filter { it.category == selectedCategoryFilter }
                                            }
                                            val featured = filtered.filter { it.featured }
                                            val examRooms = filtered.filter { !it.featured && it.category in StudyArenaConstants.EXAM_ROOM_CATEGORIES }
                                            val subjectRooms = filtered.filter { !it.featured && it.category in StudyArenaConstants.SUBJECT_ROOM_CATEGORIES }

                                            if (filtered.isEmpty()) {
                                                item {
                                                    EmptyStateCard(
                                                        icon = Icons.Default.Groups,
                                                        title = "No rooms here yet",
                                                        description = "Create a room and invite friends.",
                                                        ctaText = "Create Room",
                                                        onCta = { showCreate = true }
                                                    )
                                                }
                                            } else {
                                                if (featured.isNotEmpty()) {
                                                    item {
                                                        Text(
                                                            "Featured",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = ext.warning,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    items(featured, key = { "feat_${it.id}" }) { room ->
                                                        CloudRoomCard(
                                                            room = room,
                                                            isJoined = currentUserId in room.memberUids,
                                                            isHost = room.hostUid == currentUserId,
                                                            onOpen = {
                                                                cloudVm.joinPublicRoom(room, prefs.nickname, defaultSubject) {
                                                                    inLiveRoom = true
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                                if (examRooms.isNotEmpty()) {
                                                    item {
                                                        Text(
                                                            "Exams",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    items(examRooms, key = { "exam_${it.id}" }) { room ->
                                                        CloudRoomCard(
                                                            room = room,
                                                            isJoined = currentUserId in room.memberUids,
                                                            isHost = room.hostUid == currentUserId,
                                                            onOpen = {
                                                                cloudVm.joinPublicRoom(room, prefs.nickname, defaultSubject) {
                                                                    inLiveRoom = true
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                                if (subjectRooms.isNotEmpty()) {
                                                    item {
                                                        Text(
                                                            "Subjects",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    items(subjectRooms, key = { "subj_${it.id}" }) { room ->
                                                        CloudRoomCard(
                                                            room = room,
                                                            isJoined = currentUserId in room.memberUids,
                                                            isHost = room.hostUid == currentUserId,
                                                            onOpen = {
                                                                cloudVm.joinPublicRoom(room, prefs.nickname, defaultSubject) {
                                                                    inLiveRoom = true
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Solo Rooms (always available)
                                item {
                                    SectionHeader(title = "Solo Rooms (${localRooms.size})")
                                }
                                if (localRooms.isEmpty()) {
                                    item {
                                        FocentraInfoCard(
                                            title = "No solo rooms",
                                            body = "Create a private room to focus anytime.",
                                            icon = Icons.Default.CloudOff,
                                            accentColor = ext.textMuted
                                        )
                                    }
                                } else {
                                    items(localRooms, key = { "local_${it.id}" }) { room ->
                                        val now = System.currentTimeMillis()
                                        val activeRemSec = if (room.activeSessionEndMillis > now) {
                                            ((room.activeSessionEndMillis - now) / 1000L).toInt()
                                        } else 0
                                        FocentraCard(elevated = false, highlightedBorder = activeRemSec > 0) {
                                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        StatusPill(text = room.examTag)
                                                        if (room.isPrivate) {
                                                            StatusPill(text = "Code: ${room.inviteCode}", icon = Icons.Default.Lock, color = ext.warning)
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        room.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onBackground,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${room.category} • ${room.sessionDurationMinutes}m",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable {
                                                            vm.startRoomSession(room)
                                                            vm.startFocusSession("COUNTDOWN", "NORMAL", null, room.category, null, room.name, room.sessionDurationMinutes)
                                                            onNavigate(FocentraRoutes.FOCUS)
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    FocentraIconWell(
                                                        icon = Icons.Default.PlayArrow,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        size = 40.dp,
                                                        iconSize = 22.dp
                                                    )
                                                }
                                                IconButton(onClick = { vm.deleteStudyRoom(room) }) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Delete ${room.name}",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Tab 1: Leaderboards & Personal Performance
                            1 -> {
                                item {
                                    FocentraProgressCard(
                                        title = prefs.nickname,
                                        valueText = "${verifiedStats.compositeScore} pts",
                                        subtitle = "Level ${level.levelNumber} • ${level.title} • ${verifiedStats.streakDays}d streak",
                                        progress = level.progressToNext,
                                        badgeText = "Active",
                                        footer = "Today: ${TimeUtils.formatDurationMinutes(verifiedStats.dailyMinutes)} • Week: ${TimeUtils.formatDurationMinutes(verifiedStats.weeklyMinutes)} • Goals: ${verifiedStats.goalsCompleted}"
                                    )
                                }
                                if (cloudVm != null) {
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { showAddFriend = true },
                                                modifier = Modifier.weight(1f).testTag("arena_add_friend_button")
                                            ) {
                                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Friends (${friends.size})")
                                            }
                                            Button(
                                                enabled = !isSyncing,
                                                onClick = {
                                                    cloudVm.syncVerifiedStats(
                                                        stats = verifiedStats,
                                                        nickname = prefs.nickname,
                                                        localSessions = sessions,
                                                        isTimerActive = liveTimer.isActive
                                                    )
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(if (isSyncing) "Syncing..." else "Sync Score")
                                            }
                                        }
                                    }
                                    item {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            LeaderboardScope.entries.forEach { sc ->
                                                FocentraChip(
                                                    label = sc.label,
                                                    selected = leaderboardScope == sc,
                                                    onClick = { leaderboardScope = sc }
                                                )
                                            }
                                        }
                                    }
                                    if (leaderboardScope == LeaderboardScope.SUBJECT) {
                                        item {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                StudyArenaConstants.ALLOWED_SUBJECTS.forEach { subj ->
                                                    FocentraChip(
                                                        label = subj,
                                                        selected = selectedSubjectFilter == subj,
                                                        onClick = { selectedSubjectFilter = subj }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    when (leaderboardState) {
                                        is ArenaUiState.Loading -> {
                                            item {
                                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                        is ArenaUiState.Error -> {
                                            item {
                                                FocentraInfoCard(
                                                    title = "Leaderboard Unavailable",
                                                    body = leaderboardState.message,
                                                    accentColor = ext.danger
                                                )
                                            }
                                        }
                                        is ArenaUiState.Success -> {
                                            val docs = leaderboardState.data
                                            val snapshots = docs.map { d ->
                                                ArenaRankingSnapshot(
                                                    userId = d.userId,
                                                    nickname = d.nickname,
                                                    avatarColorIndex = d.avatarColorIndex.toInt(),
                                                    dailyMinutes = d.dailyMinutes.toInt(),
                                                    weeklyMinutes = d.weeklyMinutes.toInt(),
                                                    monthlyMinutes = d.monthlyMinutes.toInt(),
                                                    streakDays = d.streakDays.toInt(),
                                                    goalsCompleted = d.goalsCompleted.toInt(),
                                                    totalFocusHours = d.totalFocusHours.toInt(),
                                                    score = d.score.toInt(),
                                                    topSubject = d.topSubject,
                                                    subjectMinutes = d.subjectMinutes.mapValues { it.value.toInt() },
                                                    status = d.status,
                                                    badges = d.badges
                                                )
                                            }
                                            val entryKeys = docs.associate { d ->
                                                d.userId to Triple(d.dailyKey, d.weekKey, d.monthKey)
                                            }
                                            val ranked = StudyArenaEngine.rankEntries(
                                                entries = snapshots,
                                                scope = leaderboardScope,
                                                selfUid = currentUserId,
                                                friendUids = friendUidSet,
                                                blockedUids = blockedSet,
                                                subjectFilter = if (leaderboardScope == LeaderboardScope.SUBJECT) selectedSubjectFilter else null,
                                                todayKey = TimeUtils.todayKey(),
                                                weekKey = StudyArenaEngine.currentWeekKey(),
                                                monthKey = StudyArenaEngine.currentMonthKey(),
                                                entryKeys = entryKeys
                                            )
                                            if (ranked.isEmpty()) {
                                                item {
                                                    EmptyStateCard(
                                                        icon = Icons.Default.EmojiEvents,
                                                        title = "No rankings yet",
                                                        description = "Complete a focus session and tap Sync Score to appear on the ${leaderboardScope.label} ranking.",
                                                        ctaText = "Sync Score",
                                                        onCta = {
                                                            cloudVm.syncVerifiedStats(
                                                                stats = verifiedStats,
                                                                nickname = prefs.nickname,
                                                                localSessions = sessions,
                                                                isTimerActive = liveTimer.isActive
                                                            )
                                                        }
                                                    )
                                                }
                                            } else {
                                                items(ranked, key = { it.userId }) { entry ->
                                                    LeaderboardRowCard(
                                                        entry = entry,
                                                        isSelf = entry.userId == currentUserId,
                                                        onReport = { reportTarget = entry.userId to entry.nickname },
                                                        onBlock = { cloudVm.blockUser(entry.userId) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    item {
                                        FocentraInfoCard(
                                            title = "Sign In to Compare Rankings",
                                            body = "Rankings are based on completed focus sessions. Sign in with Google on the Rooms tab to view leaderboards.",
                                            icon = Icons.Default.VerifiedUser
                                        )
                                    }
                                }
                            }

                            // Tab 2: Achievements & Badges
                            else -> {
                                items(achievements, key = { it.code }) { ach ->
                                    val unlocked = ach.unlockedAtMillis != null
                                    val prog = (ach.currentValue.toFloat() / ach.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val accent = if (unlocked) ext.warning else MaterialTheme.colorScheme.primary
                                    FocentraCard(elevated = unlocked, highlightedBorder = unlocked) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            FocentraIconWell(
                                                icon = Icons.Default.EmojiEvents,
                                                tint = if (unlocked) ext.warning else ext.textMuted,
                                                size = 44.dp,
                                                iconSize = 22.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        ach.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onBackground,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (unlocked) {
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        StatusPill(text = "Unlocked", color = ext.warning)
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    ach.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                FocentraProgressBar(progress = prog, height = 6.dp, accentColor = accent)
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    "${ach.currentValue} / ${ach.targetValue}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = MonoFontFamily,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = ext.textMuted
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
        }
    }
}
