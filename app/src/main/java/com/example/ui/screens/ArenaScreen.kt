package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.components.LocalImeVisible
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.cloud.ArenaCloudRepository
import com.example.data.cloud.ArenaCloudRoom
import com.example.data.cloud.ArenaCommunityRepository
import com.example.data.cloud.ArenaFriendshipDoc
import com.example.data.cloud.ArenaLeaderboardDoc
import com.example.data.cloud.ArenaSocialRepository
import com.example.domain.ArenaSocialEngine
import com.example.domain.RelationshipStatus
import com.example.domain.SocialReportContentType
import com.example.domain.StudyArenaConstants
import com.example.domain.StudyArenaEngine
import com.example.services.FocentraSfx
import com.example.ui.ArenaSocialViewModel
import com.example.ui.ArenaUiState
import com.example.ui.FocentraViewModel
import com.example.ui.StudyArenaCloudViewModel
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutFromArena
import com.example.ui.components.ArenaAvatarArt
import com.example.ui.components.ArenaNotificationSheet
import com.example.ui.components.CommunityRulesDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SocialReportDialog
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private data class ArenaTabItem(
    val label: String,
    val tagKey: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun StudyArenaScreen(
    vm: FocentraViewModel,
    onNavigate: (String) -> Unit
) {
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val uid = currentUser?.uid

    if (uid == null) {
        SignedOutArenaScreen(vm = vm, onNavigate = onNavigate)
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
            SignedInArenaScreen(
                vm = vm,
                cloudVm = cloudVm,
                socialVm = socialVm,
                currentUserId = uid,
                onNavigate = onNavigate
            )
        }
    }
}

@Composable
private fun ArenaHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String? = null,
    showDot: Boolean = false
) {
    val ext = FocentraThemeTokens.colors
    Box(contentAlignment = Alignment.Center) {
        IconButton(
            onClick = onClick,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(ext.card.copy(alpha = 0.85f))
                    .border(1.dp, ext.cardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        if (showDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 7.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .border(1.5.dp, ext.bgTop, CircleShape)
            )
        }
    }
}

@Composable
private fun ArenaHeaderBar(
    isSignedIn: Boolean,
    avatarId: String,
    unreadNotifications: Int,
    isModerator: Boolean,
    onOpenProfile: () -> Unit,
    onOpenNotifications: (() -> Unit)?,
    onOpenModerator: (() -> Unit)?,
    onOpenSafety: () -> Unit,
    onSignOut: (() -> Unit)?
) {
    val ext = FocentraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(44.dp)
                .clip(CircleShape)
                .clickable { onOpenProfile() }
                .testTag("arena_profile_avatar_button"),
            contentAlignment = Alignment.Center
        ) {
            ArenaAvatarArt(avatarId = avatarId, size = 40.dp, ringSelected = isSignedIn)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Focentra Arena",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isSignedIn) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "Live • Study Community",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "Connect • Focus • Grow",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onOpenNotifications != null) {
                ArenaHeaderIconButton(
                    icon = Icons.Default.Notifications,
                    contentDescription = "Arena updates",
                    tint = MaterialTheme.colorScheme.onBackground,
                    onClick = onOpenNotifications,
                    testTag = "arena_notifications_button",
                    showDot = unreadNotifications > 0
                )
            }
            if (isModerator && onOpenModerator != null) {
                ArenaHeaderIconButton(
                    icon = Icons.Default.Policy,
                    contentDescription = "Moderator review",
                    tint = ext.amberHighlight,
                    onClick = onOpenModerator,
                    testTag = "arena_moderator_button"
                )
            }
            ArenaHeaderIconButton(
                icon = Icons.Default.Shield,
                contentDescription = "Rules and safety",
                tint = MaterialTheme.colorScheme.primary,
                onClick = onOpenSafety,
                testTag = "arena_safety_button"
            )
            if (isSignedIn && onSignOut != null) {
                ArenaHeaderIconButton(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Sign out",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onSignOut,
                    testTag = "arena_signout_button"
                )
            }
        }
    }
}

@Composable
private fun ArenaMainTabsStrip(
    tabs: List<ArenaTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        color = ext.card.copy(alpha = 0.92f),
        border = androidx.compose.foundation.BorderStroke(1.dp, ext.cardBorder),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { idx, item ->
                val selected = selectedIndex == idx
                val iconTint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "arenaTabIconTint"
                )
                val pillColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "arenaTabPillColor"
                )
                val indicatorWidth by animateDpAsState(
                    targetValue = if (selected) 20.dp else 0.dp,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "arenaTabIndicatorWidth"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(idx) }
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                        .testTag("arena_tab_${item.tagKey}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .width(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp)
                        )
                        if (item.badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-3).dp, y = 1.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(1.5.dp, ext.card, CircleShape)
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (item.badgeCount > 9) "9+" else "${item.badgeCount}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        lineHeight = 10.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = (-0.1).sp
                        ),
                        color = iconTint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .height(2.5.dp)
                            .width(indicatorWidth)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun SignedOutArenaScreen(
    vm: FocentraViewModel,
    onNavigate: (String) -> Unit
) {
    val localRooms by vm.studyRooms.collectAsStateWithLifecycle()
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val liveTimer by vm.timerDisplay.collectAsStateWithLifecycle()
    val ext = FocentraThemeTokens.colors

    var tab by remember { mutableIntStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var localBanner by remember { mutableStateOf<String?>(null) }

    val verifiedStats = remember(sessions, prefs.dailyGoalMinutes, prefs.weeklyGoalMinutes, prefs.restDaysMask) {
        StudyArenaEngine.computeVerifiedStats(sessions, prefs.dailyGoalMinutes, prefs.weeklyGoalMinutes, prefs.restDaysMask)
    }
    val completedSessionsCount = remember(sessions) { sessions.count { it.completed && it.actualDurationSeconds >= 60 } }
    val totalFocusMins = remember(sessions) { sessions.sumOf { it.actualDurationSeconds } / 60 }
    val unlockedAchievements = remember(achievements) { achievements.filter { it.unlockedAtMillis != null } }
    val defaultSubject = remember(liveTimer.subjectName) {
        liveTimer.subjectName.takeIf { it in StudyArenaConstants.ALLOWED_SUBJECTS } ?: "General"
    }

    if (showCreate) {
        CreateArenaRoomDialog(
            defaultSubject = defaultSubject,
            isSignedIn = false,
            onDismiss = { showCreate = false },
            onCreate = { name, category, _, durationMins, isPrivate ->
                showCreate = false
                vm.createStudyRoom(name, category, StudyArenaEngine.examTagForCategory(category), durationMins, isPrivate)
                localBanner = "Created solo room \"$name\"."
            }
        )
    }

    if (showSafetyDialog) {
        ArenaSafetySettingsDialog(
            blockedUids = emptyList(),
            onUnblock = {},
            onDismiss = { showSafetyDialog = false }
        )
    }

    val arenaTabs = remember {
        listOf(
            ArenaTabItem("Home", "home", Icons.Filled.Home, Icons.Outlined.Home),
            ArenaTabItem("Friends", "friends", Icons.Filled.Group, Icons.Outlined.Group),
            ArenaTabItem("Chats", "messages", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
            ArenaTabItem("Challenges", "challenges", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
            ArenaTabItem("Groups", "communities", Icons.Filled.Groups, Icons.Outlined.Groups)
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                    Icon(Icons.Default.Add, contentDescription = "Create solo room")
                }
            }
        }
    ) { pad ->
        FocentraBackdrop {
            Box(modifier = Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    ArenaHeaderBar(
                        isSignedIn = false,
                        avatarId = prefs.avatarId,
                        unreadNotifications = 0,
                        isModerator = false,
                        onOpenProfile = { onNavigate(FocentraRoutes.PROFILE_SETTINGS) },
                        onOpenNotifications = null,
                        onOpenModerator = null,
                        onOpenSafety = { showSafetyDialog = true },
                        onSignOut = null
                    )
                    ArenaMainTabsStrip(tabs = arenaTabs, selectedIndex = tab, onSelect = { tab = it })
                    Spacer(Modifier.height(4.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!localBanner.isNullOrBlank()) {
                            item {
                                ArenaBannerCard(text = localBanner!!, onDismiss = { localBanner = null })
                            }
                        }
                        item {
                            FocentraCard(elevated = true, highlightedBorder = true) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.VerifiedUser, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text("Join Focentra Arena", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground)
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
                                    SoloRoomCard(room, vm, onNavigate)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SignedInArenaScreen(
    vm: FocentraViewModel,
    cloudVm: StudyArenaCloudViewModel,
    socialVm: ArenaSocialViewModel,
    currentUserId: String,
    onNavigate: (String) -> Unit
) {
    val localRooms by vm.studyRooms.collectAsStateWithLifecycle()
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val chapters by vm.chapters.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val liveTimer by vm.timerDisplay.collectAsStateWithLifecycle()

    // Unconditional cloud & social state collection (safe against Compose slot-table issues)
    val publicRoomsState by cloudVm.publicRooms.collectAsStateWithLifecycle()
    val myRooms by cloudVm.myRooms.collectAsStateWithLifecycle()
    val activeRoomState by cloudVm.activeRoom.collectAsStateWithLifecycle()
    val reactions by cloudVm.reactions.collectAsStateWithLifecycle()
    val leaderboardState by cloudVm.leaderboard.collectAsStateWithLifecycle()
    val safetySettings by cloudVm.safetySettings.collectAsStateWithLifecycle()
    val myFriendCode by cloudVm.myFriendCode.collectAsStateWithLifecycle()
    val lastInviteCode by cloudVm.lastCreatedInviteCode.collectAsStateWithLifecycle()
    val isSyncing by cloudVm.isSyncing.collectAsStateWithLifecycle()
    val cloudBanner by cloudVm.statusBanner.collectAsStateWithLifecycle()

    val myProfile by socialVm.myProfile.collectAsStateWithLifecycle()
    val discoverableProfiles by socialVm.discoverableProfiles.collectAsStateWithLifecycle()
    val friendships by socialVm.friendships.collectAsStateWithLifecycle()
    val incomingRequests by socialVm.incomingRequests.collectAsStateWithLifecycle()
    val outgoingRequests by socialVm.outgoingRequests.collectAsStateWithLifecycle()
    val conversations by socialVm.conversations.collectAsStateWithLifecycle()
    val activeMessages by socialVm.activeConversationMessages.collectAsStateWithLifecycle()
    val myGroups by socialVm.myGroups.collectAsStateWithLifecycle()
    val publicGroups by socialVm.publicGroups.collectAsStateWithLifecycle()
    val activeGroupMessages by socialVm.activeGroupMessages.collectAsStateWithLifecycle()
    val myChallenges by socialVm.myChallenges.collectAsStateWithLifecycle()
    val invitedChallenges by socialVm.invitedChallenges.collectAsStateWithLifecycle()
    val publicChallenges by socialVm.publicChallenges.collectAsStateWithLifecycle()
    val activityFeed by socialVm.activityFeed.collectAsStateWithLifecycle()
    val notifications by socialVm.notifications.collectAsStateWithLifecycle()
    val notifPrefs by socialVm.notifPrefs.collectAsStateWithLifecycle()
    val unreadMessages by socialVm.unreadMessagesCount.collectAsStateWithLifecycle()
    val unreadNotifications by socialVm.unreadNotificationsCount.collectAsStateWithLifecycle()
    val isModerator by socialVm.isModerator.collectAsStateWithLifecycle()
    val modReports by socialVm.moderatorReports.collectAsStateWithLifecycle()
    val socialAchievements by socialVm.socialAchievements.collectAsStateWithLifecycle()
    val searchResult by socialVm.searchResult.collectAsStateWithLifecycle()
    val hasSearched by socialVm.hasSearched.collectAsStateWithLifecycle()
    val busyFriendActionUids by socialVm.busyFriendActionUids.collectAsStateWithLifecycle()
    val viewedProfile by socialVm.viewedProfile.collectAsStateWithLifecycle()
    val rulesAccepted by socialVm.rulesAccepted.collectAsStateWithLifecycle()
    val mutedConvIds by socialVm.mutedConversationIds.collectAsStateWithLifecycle()
    val archivedConvIds by socialVm.archivedConversationIds.collectAsStateWithLifecycle()
    val clearedConvMap by socialVm.clearedConvMillis.collectAsStateWithLifecycle()
    val dismissedSuggestions by socialVm.dismissedSuggestions.collectAsStateWithLifecycle()
    val socialBanner by socialVm.statusBanner.collectAsStateWithLifecycle()
    val isSocialBusy by socialVm.isBusy.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { runCatching { CredentialManager.create(context) }.getOrNull() }
    val ext = FocentraThemeTokens.colors

    var tab by remember { mutableIntStateOf(0) } // 0=Home, 1=Friends, 2=Messages, 3=Challenges, 4=Communities
    var requestedFriendsSubTab by remember { mutableStateOf<Int?>(null) }
    var requestedOpenCreateChallenge by remember { mutableStateOf(false) }
    var inviteTargetFriend by remember { mutableStateOf<ArenaFriendshipDoc?>(null) }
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
    val effectiveFriendCode = remember(prefs.friendCode, myFriendCode, myProfile?.friendCode) {
        prefs.friendCode.takeIf { StudyArenaEngine.isValidCode(it) }
            ?: myProfile?.friendCode?.takeIf { StudyArenaEngine.isValidCode(it) }
            ?: myFriendCode.takeIf { StudyArenaEngine.isValidCode(it) }
            ?: StudyArenaEngine.generateShareCode()
    }
    val activeAvatarId = myProfile?.avatarId?.takeIf { it.isNotBlank() } ?: prefs.avatarId
    val activeDisplayName = myProfile?.displayName?.takeIf { it.isNotBlank() } ?: prefs.nickname
    val localInterests = remember(prefs.interestsCsv) { prefs.interestsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
    val localSubjects = remember(prefs.subjectsCsv) { prefs.subjectsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
    val localPinnedBadges = remember(prefs.pinnedBadgesCsv) { prefs.pinnedBadgesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() } }

    LaunchedEffect(effectiveFriendCode, prefs.friendCode) {
        if (!StudyArenaEngine.isValidCode(prefs.friendCode)) {
            vm.updatePreferences { it.copy(friendCode = effectiveFriendCode) }
        }
    }

    // Keep local DataStore profile identity in sync whenever Firestore profile updates
    LaunchedEffect(myProfile?.userId, myProfile?.displayName, myProfile?.avatarId, myProfile?.username, myProfile?.bio, myProfile?.visibility) {
        val remote = myProfile ?: return@LaunchedEffect
        vm.updatePreferences { cur ->
            val nextNick = remote.displayName.ifBlank { cur.nickname }
            val nextAvatar = remote.avatarId.ifBlank { cur.avatarId }
            val nextUsername = remote.username.ifBlank { cur.username }
            val nextBio = remote.bio.ifBlank { cur.bio }
            val nextVis = remote.visibility.ifBlank { cur.profileVisibility }
            val nextCode = remote.friendCode.takeIf { StudyArenaEngine.isValidCode(it) } ?: cur.friendCode
            val nextBest = maxOf(cur.highestStreakRecorded, remote.highestStreak.toInt())
            if (nextNick == cur.nickname && nextAvatar == cur.avatarId && nextUsername == cur.username &&
                nextBio == cur.bio && nextVis == cur.profileVisibility && nextCode == cur.friendCode &&
                nextBest == cur.highestStreakRecorded
            ) {
                cur
            } else {
                cur.copy(
                    nickname = nextNick,
                    avatarId = nextAvatar,
                    username = nextUsername,
                    bio = nextBio,
                    profileVisibility = nextVis,
                    friendCode = nextCode,
                    highestStreakRecorded = nextBest,
                    shareStreak = remote.shareStreak,
                    shareActivity = remote.shareActivity,
                    shareInRankings = remote.shareInRankings
                )
            }
        }
    }

    LaunchedEffect(currentUserId) {
        if (myProfile == null) {
            socialVm.ensureProfileSynced(
                displayName = prefs.nickname,
                friendCode = effectiveFriendCode,
                currentStreak = verifiedStats.streakDays,
                highestStreak = maxOf(verifiedStats.streakDays, prefs.highestStreakRecorded),
                totalFocusMinutes = totalFocusMins,
                completedSessions = completedSessionsCount,
                weeklyFocusMinutes = verifiedStats.weeklyMinutes,
                goalsCompleted = verifiedStats.goalsCompleted,
                unlockedAchievementCount = unlockedAchievements.size,
                sessions = sessions,
                avatarId = prefs.avatarId,
                preferredUsername = prefs.username,
                bio = prefs.bio,
                visibility = prefs.profileVisibility,
                interests = localInterests,
                subjects = localSubjects,
                pinnedBadges = localPinnedBadges,
                shareStreak = prefs.shareStreak,
                shareActivity = prefs.shareActivity,
                shareInRankings = prefs.shareInRankings
            )
        }
    }

    fun requireRulesAccepted(action: () -> Unit) {
        if (!rulesAccepted) {
            showRulesDialog = true
        } else {
            action()
        }
    }

    if (inLiveRoom) {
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
                socialVm.inviteFriendToRoom(targetUid, room.id, room.name, code)
            }
        )
        return
    }

    if (showCreate) {
        CreateArenaRoomDialog(
            defaultSubject = defaultSubject,
            isSignedIn = true,
            onDismiss = { showCreate = false },
            onCreate = { name, category, subject, durationMins, isPrivate ->
                showCreate = false
                cloudVm.createRoom(name, category, subject, durationMins, isPrivate, prefs.nickname) {
                    socialVm.recordRoomJoined()
                    inLiveRoom = true
                }
            }
        )
    }

    if (showJoinByCode) {
        JoinByInviteCodeDialog(
            defaultSubject = defaultSubject,
            onDismiss = { showJoinByCode = false },
            onJoin = { code, subject ->
                showJoinByCode = false
                cloudVm.joinPrivateByCode(code, prefs.nickname, subject) {
                    socialVm.recordRoomJoined()
                    inLiveRoom = true
                }
            }
        )
    }

    if (showSafetyDialog) {
        ArenaSafetySettingsDialog(
            blockedUids = safetySettings.blockedUids,
            onUnblock = { cloudVm.unblockUser(it) },
            onDismiss = { showSafetyDialog = false }
        )
    }

    if (showRulesDialog) {
        CommunityRulesDialog(
            alreadyAccepted = rulesAccepted,
            onAccept = { socialVm.acceptCommunityRules() },
            onDismiss = { showRulesDialog = false },
            onManageBlocked = { showSafetyDialog = true }
        )
    }

    if (showNotifSheet) {
        ArenaNotificationSheet(
            notifications = notifications,
            prefs = notifPrefs,
            onUpdatePrefs = { socialVm.updateNotifPrefs(it) },
            onMarkRead = { socialVm.markNotificationRead(it) },
            onMarkAllRead = { socialVm.markAllNotificationsRead() },
            onOpenNotification = { n ->
                if (!n.read) socialVm.markNotificationRead(n.id)
                showNotifSheet = false
                when (n.eventType) {
                    "FRIEND_REQUEST" -> { requestedFriendsSubTab = 1; tab = 1 }
                    "FRIEND_ACCEPTED" -> { requestedFriendsSubTab = 0; tab = 1 }
                    "MESSAGE" -> {
                        tab = 2
                        val match = conversations.firstOrNull { it.id == n.relatedEntityId }
                        if (match != null) {
                            activeConversationId = match.id
                            socialVm.observeConversation(match.id)
                        }
                    }
                    "CHALLENGE_INVITE", "CHALLENGE_COMPLETE" -> tab = 3
                    "GROUP_JOIN" -> tab = 4
                    else -> tab = 0
                }
            },
            onDismiss = { showNotifSheet = false }
        )
    }

    if (showModSheet && isModerator) {
        ArenaModerationSheet(
            reports = modReports,
            onReview = { id, status, note -> socialVm.reviewReport(id, status, note) },
            onDismiss = { showModSheet = false }
        )
    }

    val currentViewedProfile = viewedProfile
    if (currentViewedProfile != null) {
        val friendUids = friendships.map { it.otherUid(currentUserId) }.toSet()
        val incomingUids = incomingRequests.map { it.senderUid }.toSet()
        val outgoingUids = outgoingRequests.map { it.receiverUid }.toSet()
        val relStatus = ArenaSocialEngine.resolveRelationshipStatus(
            currentUserId = currentUserId,
            targetUserId = currentViewedProfile.userId,
            friendUids = friendUids,
            outgoingRequestUids = outgoingUids,
            incomingRequestUids = incomingUids,
            blockedUids = blockedSet
        )
        val matchedFriendship = friendships.firstOrNull { it.otherUid(currentUserId) == currentViewedProfile.userId }
        val matchedIncoming = incomingRequests.firstOrNull { it.senderUid == currentViewedProfile.userId }
        val matchedOutgoing = outgoingRequests.firstOrNull { it.receiverUid == currentViewedProfile.userId }
        ViewFriendProfileSheet(
            profile = currentViewedProfile,
            relationshipStatus = relStatus,
            onAddFriend = {
                requireRulesAccepted {
                    socialVm.sendFriendRequest(
                        targetUid = currentViewedProfile.userId,
                        targetName = currentViewedProfile.displayName,
                        targetUsername = currentViewedProfile.username,
                        targetAvatarId = currentViewedProfile.avatarId,
                        targetCode = currentViewedProfile.friendCode,
                        blockedUids = blockedSet,
                        fallbackDisplayName = activeDisplayName,
                        fallbackAvatarId = activeAvatarId,
                        fallbackFriendCode = effectiveFriendCode
                    )
                }
            },
            onAcceptRequest = matchedIncoming?.let { req -> { socialVm.acceptFriendRequest(req) } },
            onDeclineRequest = matchedIncoming?.let { req -> { socialVm.rejectFriendRequest(req) } },
            onCancelRequest = matchedOutgoing?.let { req -> { socialVm.cancelFriendRequest(req) } },
            onMessage = matchedFriendship?.let { f ->
                {
                    socialVm.openConversation(f) { convId ->
                        activeConversationId = convId
                        tab = 2
                    }
                }
            },
            onChallenge = {
                preselectedChallengeFriendUid = currentViewedProfile.userId
                tab = 3
            },
            onInviteToRoom = matchedFriendship?.let { f -> { inviteTargetFriend = f } },
            onRemoveFriend = matchedFriendship?.let { f -> { socialVm.removeFriend(f.id) } },
            onReport = { reportPayload = Triple(currentViewedProfile.userId, currentViewedProfile.displayName, SocialReportContentType.PROFILE) },
            onDismiss = { socialVm.clearViewedProfile() }
        )
    }

    val pendingInviteFriend = inviteTargetFriend
    if (pendingInviteFriend != null) {
        val availableRooms = remember(myRooms, publicRoomsState) {
            val pubs = (publicRoomsState as? ArenaUiState.Success)?.data ?: emptyList()
            (myRooms + pubs).distinctBy { it.id }
        }
        FocentraDialog(
            title = "Invite ${pendingInviteFriend.otherName(currentUserId)}",
            onDismiss = { inviteTargetFriend = null },
            confirmButton = {
                TextButton(onClick = { inviteTargetFriend = null }) { Text("Close") }
            }
        ) {
            if (availableRooms.isEmpty()) {
                Text(
                    "No active rooms right now. Create a study room first to send an invite.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                availableRooms.take(8).forEach { room ->
                    FocentraCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                socialVm.inviteFriendToRoom(
                                    targetUid = pendingInviteFriend.otherUid(currentUserId),
                                    roomId = room.id,
                                    roomName = room.name,
                                    inviteCode = lastInviteCode ?: ""
                                )
                                inviteTargetFriend = null
                            }
                    ) {
                        Text(room.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${room.category} • ${room.memberUids.size} studying", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                    }
                }
            }
        }
    }

    val currentReportPayload = reportPayload
    if (currentReportPayload != null) {
        val (targetUid, targetLabel, type) = currentReportPayload
        SocialReportDialog(
            targetLabel = targetLabel,
            initialType = type,
            onSubmit = { cType, reason, note -> socialVm.submitReport(targetUid, cType, targetLabel, reason, note) },
            onDismiss = { reportPayload = null }
        )
    }

    val bannerText = socialBanner ?: cloudBanner ?: localBanner
    val arenaTabs = listOf(
        ArenaTabItem("Home", "home", Icons.Filled.Home, Icons.Outlined.Home),
        ArenaTabItem("Friends", "friends", Icons.Filled.Group, Icons.Outlined.Group, incomingRequests.size),
        ArenaTabItem("Chats", "messages", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, unreadMessages),
        ArenaTabItem("Challenges", "challenges", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, invitedChallenges.size),
        ArenaTabItem("Groups", "communities", Icons.Filled.Groups, Icons.Outlined.Groups)
    )

    val activeConversation = conversations.firstOrNull { it.id == activeConversationId }
    val activeGroup = (myGroups + publicGroups).firstOrNull { it.id == activeGroupId }

    val imeVisible = LocalImeVisible.current
    val isInChatPane = (tab == 2 && activeConversation != null) || (tab == 4 && activeGroup != null)

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (tab == 0 && !imeVisible && activeConversation == null && activeGroup == null) {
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
                    if (!(imeVisible && isInChatPane)) {
                        ArenaHeaderBar(
                            isSignedIn = true,
                            avatarId = activeAvatarId,
                            unreadNotifications = unreadNotifications,
                            isModerator = isModerator,
                            onOpenProfile = { onNavigate(FocentraRoutes.PROFILE_SETTINGS) },
                            onOpenNotifications = { showNotifSheet = true },
                            onOpenModerator = { showModSheet = true },
                            onOpenSafety = { showRulesDialog = true },
                            onSignOut = {
                                if (credentialManager != null) {
                                    signOutFromArena(credentialManager, scope) {
                                        activeConversationId = null
                                        activeGroupId = null
                                        localBanner = "Signed out of Focentra Arena."
                                    }
                                } else {
                                    Firebase.auth.signOut()
                                    activeConversationId = null
                                    activeGroupId = null
                                    localBanner = "Signed out of Focentra Arena."
                                }
                            }
                        )

                        ArenaMainTabsStrip(
                            tabs = arenaTabs,
                            selectedIndex = tab,
                            onSelect = { idx ->
                                tab = idx
                                if (idx != 2) { activeConversationId = null; socialVm.stopObservingConversation() }
                                if (idx != 4) { activeGroupId = null; socialVm.stopObservingGroupMessages() }
                            }
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    if (isInChatPane) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = if (imeVisible) 6.dp else 4.dp,
                                    bottom = 8.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!bannerText.isNullOrBlank()) {
                                ArenaBannerCard(
                                    text = bannerText,
                                    onDismiss = { socialVm.clearBanner(); cloudVm.clearBanner(); localBanner = null }
                                )
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                if (tab == 2 && activeConversation != null) {
                                    LaunchedEffect(activeConversation.id) {
                                        socialVm.markConversationRead(activeConversation)
                                    }
                                    val isStillFriend = friendships.any { it.id == activeConversation.id }
                                    ArenaChatScreen(
                                        currentUserId = currentUserId,
                                        conversation = activeConversation,
                                        messages = activeMessages,
                                        isMuted = activeConversation.id in mutedConvIds,
                                        isArchived = activeConversation.id in archivedConvIds,
                                        clearedAfterMillis = clearedConvMap[activeConversation.id] ?: 0L,
                                        isStillFriend = isStillFriend,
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
                                } else if (tab == 4 && activeGroup != null) {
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
                                }
                            }
                        }
                    } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = if (imeVisible) 12.dp else 18.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!bannerText.isNullOrBlank()) {
                            item {
                                ArenaBannerCard(
                                    text = bannerText,
                                    onDismiss = { socialVm.clearBanner(); cloudVm.clearBanner(); localBanner = null }
                                )
                            }
                        }

                        when (tab) {
                            0 -> {
                                item {
                                    val liveRoomsTotal = (publicRoomsState as? ArenaUiState.Success)?.data?.size ?: 0
                                    ArenaActivityFeedSection(
                                        currentUserId = currentUserId,
                                        displayName = activeDisplayName,
                                        avatarId = activeAvatarId,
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
                                        onOpenFriends = {
                                            requestedFriendsSubTab = 0
                                            tab = 1
                                        },
                                        onOpenFindFriends = {
                                            requestedFriendsSubTab = 3
                                            tab = 1
                                        },
                                        onOpenMessages = { tab = 2 },
                                        onOpenChallenges = { tab = 3 },
                                        onOpenNewChallenge = {
                                            requestedOpenCreateChallenge = true
                                            tab = 3
                                        },
                                        onOpenCommunities = { tab = 4 },
                                        onOpenProfile = { onNavigate(FocentraRoutes.PROFILE_SETTINGS) },
                                        onOpenGroup = { g ->
                                            activeGroupId = g.id
                                            socialVm.observeGroupMessages(g.id)
                                            socialVm.syncGroupScore(g, myHealthyGroupScore)
                                            tab = 4
                                        },
                                        onJoinGroup = { g ->
                                            requireRulesAccepted { socialVm.joinGroup(g, myHealthyGroupScore) }
                                        }
                                    )
                                }

                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SectionHeader(title = "Live Study Rooms")
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedButton(
                                                onClick = { showJoinByCode = true },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = MaterialTheme.colorScheme.onBackground
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("arena_join_code_button")
                                            ) {
                                                Icon(
                                                    Icons.Default.Key,
                                                    contentDescription = "Join room with invite code",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    "Join Code",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    cloudVm.syncVerifiedStats(
                                                        stats = verifiedStats,
                                                        nickname = activeDisplayName,
                                                        localSessions = sessions,
                                                        isTimerActive = liveTimer.isActive && !liveTimer.isPaused
                                                    )
                                                },
                                                enabled = !isSyncing,
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("arena_sync_stats_button")
                                            ) {
                                                if (isSyncing) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(15.dp),
                                                        strokeWidth = 2.dp,
                                                        color = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                } else {
                                                    Icon(
                                                        Icons.Default.Sync,
                                                        contentDescription = "Sync study stats to Arena",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    if (isSyncing) "Syncing..." else "Sync Stats",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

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
                                        SectionHeader(title = "Public Live Rooms")
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            (listOf("All") + StudyArenaConstants.ROOM_CATEGORIES).forEach { cat ->
                                                FocentraChip(label = cat, selected = selectedCategoryFilter == cat, onClick = { selectedCategoryFilter = cat })
                                            }
                                        }
                                    }
                                }

                                when (val roomsUi = publicRoomsState) {
                                    is ArenaUiState.Loading -> item {
                                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    is ArenaUiState.Error -> item {
                                        FocentraInfoCard("Unable to Load Rooms", roomsUi.message, accentColor = ext.danger)
                                    }
                                    is ArenaUiState.Success -> {
                                        val filtered = if (selectedCategoryFilter == "All") roomsUi.data else roomsUi.data.filter { it.category == selectedCategoryFilter }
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
                                        SoloRoomCard(room, vm, onNavigate)
                                    }
                                }
                            }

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
                                    hasSearched = hasSearched,
                                    busyActionUids = busyFriendActionUids,
                                    requestedSubTab = requestedFriendsSubTab,
                                    onRequestedSubTabConsumed = { requestedFriendsSubTab = null },
                                    onClearSearch = { socialVm.clearSearchResult() },
                                    onSearch = { socialVm.searchStudent(it) },
                                    onSendRequest = { uid, name, uname, av, code ->
                                        requireRulesAccepted {
                                            socialVm.sendFriendRequest(
                                                targetUid = uid,
                                                targetName = name,
                                                targetUsername = uname,
                                                targetAvatarId = av,
                                                targetCode = code,
                                                blockedUids = blockedSet,
                                                fallbackDisplayName = activeDisplayName,
                                                fallbackAvatarId = activeAvatarId,
                                                fallbackFriendCode = effectiveFriendCode
                                            )
                                        }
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
                                    onBlockUser = { targetUid ->
                                        cloudVm.blockUser(targetUid)
                                        socialVm.blockUserAndCleanup(targetUid)
                                    },
                                    onReportUser = { uid, label, type -> reportPayload = Triple(uid, label, type) },
                                    onDismissSuggestion = { socialVm.dismissSuggestion(it) },
                                    onChallengeFriend = { uid ->
                                        preselectedChallengeFriendUid = uid
                                        tab = 3
                                    },
                                    onInviteToRoom = { f -> inviteTargetFriend = f },
                                    onOpenBlocked = { showSafetyDialog = true }
                                )
                            }

                            2 -> item {
                                ArenaMessagesTab(
                                    currentUserId = currentUserId,
                                    conversations = conversations,
                                    mutedIds = mutedConvIds,
                                    archivedIds = archivedConvIds,
                                    onOpenChat = { conv ->
                                        activeConversationId = conv.id
                                        socialVm.observeConversation(conv.id)
                                    },
                                    onGoToFriends = {
                                        requestedFriendsSubTab = 0
                                        tab = 1
                                    }
                                )
                            }

                            3 -> item {
                                val lbDocs = (leaderboardState as? ArenaUiState.Success)?.data ?: emptyList()
                                ArenaChallengesTab(
                                    currentUserId = currentUserId,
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
                                            onCompleted = { vm.previewSfx(FocentraSfx.ACHIEVEMENT_UNLOCK) }
                                        )
                                    },
                                    preselectedFriendUid = preselectedChallengeFriendUid,
                                    onClearPreselectedFriend = { preselectedChallengeFriendUid = null },
                                    requestedOpenCreate = requestedOpenCreateChallenge,
                                    onOpenCreateConsumed = { requestedOpenCreateChallenge = false }
                                )
                            }

                            else -> item {
                                ArenaCommunitiesTab(
                                    myGroups = myGroups,
                                    publicGroups = publicGroups,
                                    onCreateGroup = { name, av, desc, cat, subj, rules, isPriv, limit ->
                                        requireRulesAccepted { socialVm.createGroup(name, av, desc, cat, subj, rules, isPriv, limit, myHealthyGroupScore) }
                                    },
                                    onJoinGroup = { g -> requireRulesAccepted { socialVm.joinGroup(g, myHealthyGroupScore) } },
                                    onOpenGroup = { g ->
                                        activeGroupId = g.id
                                        socialVm.observeGroupMessages(g.id)
                                        socialVm.syncGroupScore(g, myHealthyGroupScore)
                                    },
                                    onReport = { uid, label, type -> reportPayload = Triple(uid, label, type) }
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

@Composable
private fun ArenaBannerCard(text: String, onDismiss: () -> Unit) {
    val ext = FocentraThemeTokens.colors
    val isError = text.contains("denied", ignoreCase = true) ||
        text.contains("fail", ignoreCase = true) ||
        text.contains("error", ignoreCase = true) ||
        text.contains("cannot", ignoreCase = true) ||
        text.contains("not found", ignoreCase = true) ||
        text.contains("wait", ignoreCase = true)
    val accent = if (isError) ext.danger else MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoloRoomCard(
    room: com.example.data.local.StudyRoomEntity,
    vm: FocentraViewModel,
    onNavigate: (String) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraCard(elevated = false) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill(text = room.examTag)
                    if (room.isPrivate) StatusPill(text = "Code: ${room.inviteCode}", icon = Icons.Default.Lock, color = ext.warning)
                }
                Spacer(Modifier.height(4.dp))
                Text(room.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
