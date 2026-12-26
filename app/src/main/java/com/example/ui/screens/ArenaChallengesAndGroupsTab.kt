package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cloud.ArenaChallengeDoc
import com.example.data.cloud.ArenaFriendshipDoc
import com.example.data.cloud.ArenaGroupDoc
import com.example.data.cloud.ArenaGroupMessageDoc
import com.example.data.cloud.ArenaLeaderboardDoc
import com.example.domain.ArenaSocialConstants
import com.example.domain.ArenaSocialEngine
import com.example.domain.ChallengeType
import com.example.domain.SocialReportContentType
import com.example.ui.components.ArenaCompactButton
import com.example.ui.components.ArenaGroupAvatarArt
import com.example.ui.components.ArenaSubTabBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraTextField
import com.example.ui.components.LocalImeVisible
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArenaChallengesTab(
    currentUserId: String,
    myChallenges: List<ArenaChallengeDoc>,
    invitedChallenges: List<ArenaChallengeDoc>,
    publicChallenges: List<ArenaChallengeDoc>,
    myGroups: List<ArenaGroupDoc>,
    publicGroups: List<ArenaGroupDoc>,
    leaderboardDocs: List<ArenaLeaderboardDoc>,
    friendships: List<ArenaFriendshipDoc>,
    onCreateChallenge: (title: String, desc: String, type: ChallengeType, subject: String, target: Int, days: Int, visibility: String, invitedUids: List<String>) -> Unit,
    onJoinChallenge: (ArenaChallengeDoc) -> Unit,
    onLeaveChallenge: (ArenaChallengeDoc) -> Unit,
    onSyncChallenge: (ArenaChallengeDoc) -> Unit,
    preselectedFriendUid: String? = null,
    onClearPreselectedFriend: () -> Unit = {},
    requestedOpenCreate: Boolean = false,
    onOpenCreateConsumed: () -> Unit = {}
) {
    val ext = FocentraThemeTokens.colors
    var subTab by remember { mutableIntStateOf(0) } // 0 = Challenges, 1 = Rankings
    var showCreateChallenge by remember(preselectedFriendUid, requestedOpenCreate) {
        mutableStateOf(preselectedFriendUid != null || requestedOpenCreate)
    }
    var rankScope by remember { mutableStateOf("Weekly") }

    val friendUids = remember(friendships) { friendships.map { it.otherUid(currentUserId) }.toSet() + currentUserId }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ArenaSubTabBar(
            tabs = listOf("Challenges", "Rankings"),
            selectedIndex = subTab,
            onSelect = { subTab = it }
        )

        when (subTab) {
            0 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Study Challenges",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Real completed sessions with daily caps.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ArenaCompactButton(
                        text = "New",
                        icon = Icons.Default.Add,
                        onClick = { showCreateChallenge = true },
                        modifier = Modifier.testTag("create_challenge_button")
                    )
                }

                if (invitedChallenges.isNotEmpty()) {
                    SectionHeader(title = "Invitations (${invitedChallenges.size})")
                    invitedChallenges.forEach { c ->
                        ChallengeCard(c, currentUserId, isInvite = true, onJoin = { onJoinChallenge(c) }, onLeave = { onLeaveChallenge(c) }, onSync = {})
                    }
                }

                val activeList = myChallenges.filter { (it.participantProgress[currentUserId] ?: 0L) < it.targetValue }
                val completedList = myChallenges.filter { (it.participantProgress[currentUserId] ?: 0L) >= it.targetValue }

                if (myChallenges.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.EmojiEvents,
                        title = "No active challenges",
                        description = "Create a friend or solo consistency challenge to build steady study habits.",
                        ctaText = "Create Challenge",
                        onCta = { showCreateChallenge = true }
                    )
                } else {
                    if (activeList.isNotEmpty()) {
                        SectionHeader(title = "Active (${activeList.size})")
                        activeList.forEach { c ->
                            ChallengeCard(c, currentUserId, isInvite = false, onJoin = {}, onLeave = { onLeaveChallenge(c) }, onSync = { onSyncChallenge(c) })
                        }
                    }
                    if (completedList.isNotEmpty()) {
                        SectionHeader(title = "Completed (${completedList.size})")
                        completedList.forEach { c ->
                            ChallengeCard(c, currentUserId, isInvite = false, onJoin = {}, onLeave = { onLeaveChallenge(c) }, onSync = { onSyncChallenge(c) })
                        }
                    }
                }

                val discoverChallenges = publicChallenges.filter { pub -> myChallenges.none { it.id == pub.id } }
                if (discoverChallenges.isNotEmpty()) {
                    SectionHeader(title = "Discover Challenges")
                    discoverChallenges.take(10).forEach { c ->
                        ChallengeCard(c, currentUserId, isInvite = true, onJoin = { onJoinChallenge(c) }, onLeave = {}, onSync = {})
                    }
                }
            }

            1 -> {
                Text(
                    "Balanced consistency rankings. Opt out anytime in Profile privacy settings.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted
                )
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Friends", "Daily", "Weekly", "Monthly", "Subject", "Group", "Challenge").forEach { s ->
                        FocentraChip(label = s, selected = rankScope == s, onClick = { rankScope = s })
                    }
                }

                when (rankScope) {
                    "Group" -> {
                        val rankedGroups = (myGroups + publicGroups).distinctBy { it.id }
                            .sortedByDescending { it.memberScores.values.sum() }
                        if (rankedGroups.isEmpty()) {
                            EmptyStateCard(icon = Icons.Default.Leaderboard, title = "No group rankings yet", description = "Join a study community to see collective consistency.")
                        } else {
                            rankedGroups.forEachIndexed { idx, g ->
                                LeaderboardRowCard(idx + 1, g.name, "${g.memberCount} members", "${g.memberScores.values.sum()} pts", g.ownerId == currentUserId)
                            }
                        }
                    }
                    "Challenge" -> {
                        val firstActive = myChallenges.firstOrNull()
                        if (firstActive == null) {
                            EmptyStateCard(icon = Icons.Default.EmojiEvents, title = "No active challenge", description = "Join or create a challenge to compare progress.")
                        } else {
                            Text(firstActive.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
                            firstActive.participantProgress.entries.sortedByDescending { it.value }.forEachIndexed { idx, (uid, value) ->
                                LeaderboardRowCard(
                                    rank = idx + 1,
                                    name = firstActive.participantNames[uid] ?: "Student",
                                    sub = "Target ${firstActive.targetValue}",
                                    metric = "$value ${ChallengeType.fromKey(firstActive.challengeType).unitLabel}",
                                    isMe = uid == currentUserId
                                )
                            }
                        }
                    }
                    else -> {
                        val rows = remember(leaderboardDocs, rankScope, friendUids) {
                            val base = if (rankScope == "Friends") leaderboardDocs.filter { it.userId in friendUids } else leaderboardDocs
                            base.sortedByDescending { d ->
                                when (rankScope) {
                                    "Daily" -> d.dailyMinutes
                                    "Monthly" -> d.monthlyMinutes
                                    "Subject" -> d.subjectMinutes.values.maxOrNull() ?: 0L
                                    else -> d.weeklyMinutes
                                }
                            }
                        }
                        if (rows.isEmpty()) {
                            EmptyStateCard(icon = Icons.Default.Leaderboard, title = "No entries yet", description = "Sync your focus sessions or add friends to populate this leaderboard.")
                        } else {
                            rows.take(25).forEachIndexed { idx, doc ->
                                val metric = when (rankScope) {
                                    "Daily" -> "${doc.dailyMinutes}m"
                                    "Monthly" -> "${doc.monthlyMinutes}m"
                                    "Subject" -> "${doc.topSubject.ifBlank { "Focus" }} • ${doc.subjectMinutes.values.maxOrNull() ?: 0L}m"
                                    else -> "${doc.weeklyMinutes}m"
                                }
                                LeaderboardRowCard(idx + 1, doc.nickname, "${doc.streakDays}d streak", metric, doc.userId == currentUserId)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateChallenge) {
        CreateChallengeDialog(
            friendships = friendships,
            currentUserId = currentUserId,
            initialInvitedUid = preselectedFriendUid,
            onCreate = { title, desc, type, subject, target, days, vis, invited ->
                onCreateChallenge(title, desc, type, subject, target, days, vis, invited)
                showCreateChallenge = false
                onClearPreselectedFriend()
                onOpenCreateConsumed()
            },
            onDismiss = {
                showCreateChallenge = false
                onClearPreselectedFriend()
                onOpenCreateConsumed()
            }
        )
    }
}

@Composable
fun ArenaCommunitiesTab(
    myGroups: List<ArenaGroupDoc>,
    publicGroups: List<ArenaGroupDoc>,
    onCreateGroup: (name: String, avatarKey: String, desc: String, category: String, subject: String, rules: String, isPrivate: Boolean, limit: Int) -> Unit,
    onJoinGroup: (ArenaGroupDoc) -> Unit,
    onOpenGroup: (ArenaGroupDoc) -> Unit,
    onReport: (uid: String, label: String, type: SocialReportContentType) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    var showCreateGroup by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("All") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Study Communities",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Focused circles by exam or subject.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ArenaCompactButton(
                text = "Create",
                icon = Icons.Default.Add,
                onClick = { showCreateGroup = true },
                modifier = Modifier.testTag("create_group_button")
            )
        }

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FocentraChip(label = "All", selected = selectedCategory == "All", onClick = { selectedCategory = "All" })
            ArenaSocialConstants.COMMUNITY_CATEGORIES.forEach { cat ->
                FocentraChip(label = cat, selected = selectedCategory == cat, onClick = { selectedCategory = cat })
            }
        }

        if (myGroups.isNotEmpty()) {
            SectionHeader(title = "Your Communities")
            myGroups.forEach { g ->
                GroupSummaryCard(g, isMember = true, onOpen = { onOpenGroup(g) }, onJoin = {}, onReport = { onReport(g.ownerId, g.name, SocialReportContentType.GROUP) })
            }
        }

        val discoverGroups = publicGroups.filter { pub ->
            myGroups.none { it.id == pub.id } &&
                (selectedCategory == "All" || pub.category.equals(selectedCategory, ignoreCase = true))
        }
        SectionHeader(title = "Discover Communities")
        if (discoverGroups.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Groups,
                title = "No communities here yet",
                description = "Start a focused study group for your exam or subject.",
                ctaText = "Create Community",
                onCta = { showCreateGroup = true }
            )
        } else {
            discoverGroups.forEach { g ->
                GroupSummaryCard(g, isMember = false, onOpen = { onOpenGroup(g) }, onJoin = { onJoinGroup(g) }, onReport = { onReport(g.ownerId, g.name, SocialReportContentType.GROUP) })
            }
        }
    }

    if (showCreateGroup) {
        CreateGroupDialog(
            onCreate = { name, av, desc, cat, subj, rules, isPriv, limit ->
                onCreateGroup(name, av, desc, cat, subj, rules, isPriv, limit)
                showCreateGroup = false
            },
            onDismiss = { showCreateGroup = false }
        )
    }
}

@Composable
private fun ChallengeCard(
    c: ArenaChallengeDoc,
    currentUserId: String,
    isInvite: Boolean,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onSync: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val type = ChallengeType.fromKey(c.challengeType)
    val myProgress = (c.participantProgress[currentUserId] ?: 0L).toInt()
    val ratio = (myProgress.toFloat() / c.targetValue.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val completed = myProgress >= c.targetValue
    val daysLeft = ((c.endAtMillis - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L)

    FocentraCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    c.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${type.label} • ${c.participantUids.size} student(s) • ${daysLeft}d left",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(
                text = if (completed) "Done" else "${daysLeft}d left",
                color = if (completed) MaterialTheme.colorScheme.primary else ext.amberHighlight
            )
        }
        if (c.description.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(c.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(10.dp))
        if (!isInvite) {
            FocentraProgressBar(progress = ratio)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "$myProgress / ${c.targetValue} ${type.unitLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onSync,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync", maxLines = 1)
                    }
                    TextButton(
                        onClick = onLeave,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Leave", color = ext.textMuted, maxLines = 1) }
                }
            }
        } else {
            FocentraPrimaryButton(text = "Accept & Join", onClick = onJoin, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun GroupSummaryCard(
    g: ArenaGroupDoc,
    isMember: Boolean,
    onOpen: () -> Unit,
    onJoin: () -> Unit,
    onReport: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (isMember) onOpen() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ArenaGroupAvatarArt(avatarKey = g.avatarKey, size = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        g.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (g.visibility == "PRIVATE") {
                        Icon(Icons.Default.Lock, contentDescription = "Private", tint = ext.textMuted, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    "${g.category} • ${g.memberCount}/${g.memberLimit}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isMember) {
                TextButton(
                    onClick = onOpen,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) { Text("Open", maxLines = 1) }
            } else {
                ArenaCompactButton(
                    text = if (g.visibility == "PRIVATE") "Request" else "Join",
                    onClick = onJoin
                )
            }
            IconButton(onClick = onReport) {
                Icon(Icons.Default.Flag, contentDescription = "Report community", tint = ext.warning, modifier = Modifier.size(18.dp))
            }
        }
        if (g.description.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(g.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LeaderboardRowCard(rank: Int, name: String, sub: String, metric: String, isMe: Boolean) {
    val ext = FocentraThemeTokens.colors
    FocentraCard(
        modifier = Modifier.fillMaxWidth(),
        highlightedBorder = isMe
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "#$rank",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                color = if (rank <= 3) ext.amberHighlight else ext.textMuted,
                modifier = Modifier.width(34.dp),
                maxLines = 1
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (isMe) "$name (You)" else name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(sub, style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                metric,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ArenaGroupDetailScreen(
    currentUserId: String,
    group: ArenaGroupDoc,
    messages: List<ArenaGroupMessageDoc>,
    onBack: () -> Unit,
    onSendMessage: (String, () -> Unit) -> Unit,
    onPostAnnouncement: (String) -> Unit,
    onApproveMember: (String, Boolean) -> Unit,
    onSetMod: (String, Boolean) -> Unit,
    onRemoveMember: (String, Boolean) -> Unit,
    onLeaveGroup: () -> Unit,
    onReport: (String, SocialReportContentType) -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = FocentraThemeTokens.colors
    val imeVisible = LocalImeVisible.current
    val isOwner = group.ownerId == currentUserId
    val isMod = isOwner || currentUserId in group.moderatorUids
    var draft by remember { mutableStateOf("") }
    var safetyError by remember { mutableStateOf<String?>(null) }
    var announcementDraft by remember { mutableStateOf(group.announcement) }
    var showManage by remember { mutableStateOf(false) }
    val discussionScroll = rememberScrollState()
    val manageScroll = rememberScrollState()

    LaunchedEffect(messages.size, showManage, imeVisible) {
        if (!showManage && messages.isNotEmpty()) {
            discussionScroll.animateScrollTo(discussionScroll.maxValue)
        }
    }

    val sendGroupDraft: () -> Unit = {
        val check = ArenaSocialEngine.filterMessageSafety(draft, ArenaSocialConstants.MAX_GROUP_MESSAGE_LENGTH)
        if (!check.isAllowed) {
            safetyError = check.blockedReason
        } else {
            onSendMessage(check.sanitizedText) { draft = ""; safetyError = null }
        }
    }

    val sendBtnBg by animateColorAsState(
        targetValue = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else ext.cardBorder.copy(alpha = 0.7f),
        animationSpec = tween(durationMillis = 180),
        label = "group_send_bg"
    )
    val sendBtnTint by animateColorAsState(
        targetValue = if (draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary else ext.textMuted,
        animationSpec = tween(durationMillis = 180),
        label = "group_send_tint"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ext.card,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                }
                ArenaGroupAvatarArt(avatarKey = group.avatarKey, size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(group.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${group.category} · ${group.memberCount} members · ${group.inviteCode}", style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onReport(group.ownerId, SocialReportContentType.GROUP) }) {
                    Icon(Icons.Default.Flag, contentDescription = "Report group", tint = ext.warning, modifier = Modifier.size(19.dp))
                }
            }
        }

        if (group.announcement.isNotBlank() && !(imeVisible && !showManage)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ext.amberHighlight.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, ext.amberHighlight.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = ext.amberHighlight, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        group.announcement,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!(imeVisible && !showManage)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FocentraChip(label = "Discussion", selected = !showManage, onClick = { showManage = false })
                FocentraChip(label = if (isMod && group.pendingUids.isNotEmpty()) "Members (${group.pendingUids.size})" else "Members", selected = showManage, onClick = { showManage = true })
                Spacer(Modifier.weight(1f))
                if (!isOwner) {
                    TextButton(onClick = onLeaveGroup) { Text("Leave", color = ext.danger, maxLines = 1) }
                }
            }
        }

        if (showManage) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(manageScroll),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            if (isMod) {
                FocentraCard(modifier = Modifier.fillMaxWidth()) {
                    FocentraTextField(value = announcementDraft, onValueChange = { if (it.length <= 240) announcementDraft = it }, label = "Community announcement")
                    Spacer(Modifier.height(8.dp))
                    FocentraPrimaryButton(text = "Update Announcement", onClick = { onPostAnnouncement(announcementDraft) }, modifier = Modifier.fillMaxWidth())
                }
                if (group.pendingUids.isNotEmpty()) {
                    SectionHeader(title = "Join Requests")
                    group.pendingUids.forEach { pid ->
                        FocentraCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Student ${pid.take(6)}", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground)
                                IconButton(onClick = { onApproveMember(pid, true) }) { Icon(Icons.Default.Check, "Approve", tint = MaterialTheme.colorScheme.primary) }
                                IconButton(onClick = { onApproveMember(pid, false) }) { Icon(Icons.Default.Close, "Decline", tint = ext.danger) }
                            }
                        }
                    }
                }
            }
            SectionHeader(title = "Healthy Group Leaderboard")
            group.memberScores.entries.sortedByDescending { it.value }.forEachIndexed { idx, (uid, score) ->
                val memberName = group.memberNames[uid] ?: "Student"
                val role = when {
                    uid == group.ownerId -> "Owner"
                    uid in group.moderatorUids -> "Mod"
                    else -> "Member"
                }
                FocentraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("#${idx + 1}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), color = ext.amberHighlight, modifier = Modifier.width(30.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(memberName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$role • $score pts", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }
                        if (isOwner && uid != currentUserId) {
                            val isMemberMod = uid in group.moderatorUids
                            TextButton(onClick = { onSetMod(uid, !isMemberMod) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text(if (isMemberMod) "Demote" else "Mod", maxLines = 1)
                            }
                        }
                        if (isMod && uid != group.ownerId && uid != currentUserId) {
                            TextButton(onClick = { onRemoveMember(uid, true) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text("Ban", color = ext.danger, maxLines = 1)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(discussionScroll)
                    .padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                if (messages.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Groups,
                        title = "Welcome to ${group.name}",
                        description = "Share study updates or encourage fellow members below."
                    )
                } else {
                    Spacer(Modifier.height(4.dp))
                    messages.forEachIndexed { idx, msg ->
                        val isMine = msg.senderUid == currentUserId
                        val ts = msg.createdAt?.toDate()?.time ?: 0L
                        val prev = messages.getOrNull(idx - 1)
                        val next = messages.getOrNull(idx + 1)
                        val prevTs = prev?.createdAt?.toDate()?.time ?: 0L
                        val nextTs = next?.createdAt?.toDate()?.time ?: 0L

                        val showDayHeader = prev == null || (ts > 0L && !isSameCalendarDay(prevTs, ts))
                        val sameAsPrev = prev != null &&
                            !showDayHeader &&
                            prev.senderUid == msg.senderUid &&
                            (ts == 0L || prevTs == 0L || (ts - prevTs) in 0L..300_000L)
                        val sameAsNext = next != null &&
                            next.senderUid == msg.senderUid &&
                            (nextTs == 0L || ts == 0L || (isSameCalendarDay(ts, nextTs) && (nextTs - ts) in 0L..300_000L))

                        if (showDayHeader) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (idx == 0) 2.dp else 14.dp, bottom = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.card.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = formatChatDayLabel(ts),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = ext.textMuted,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        val bubbleShape = RoundedCornerShape(
                            topStart = if (!isMine && sameAsPrev) 6.dp else 18.dp,
                            topEnd = if (isMine && sameAsPrev) 6.dp else 18.dp,
                            bottomStart = if (!isMine && sameAsNext) 6.dp else if (isMine) 18.dp else 4.dp,
                            bottomEnd = if (isMine && sameAsNext) 6.dp else if (isMine) 4.dp else 18.dp
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (sameAsPrev) 3.dp else if (showDayHeader) 0.dp else 10.dp),
                            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                        ) {
                            Surface(
                                modifier = Modifier.widthIn(max = 286.dp),
                                shape = bubbleShape,
                                color = if (isMine) MaterialTheme.colorScheme.primaryContainer else ext.card,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.32f) else ext.cardBorder
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    if (!isMine && !sameAsPrev) {
                                        Text(
                                            text = msg.senderName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.align(Alignment.Start)
                                        )
                                        Spacer(Modifier.height(2.dp))
                                    }
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.align(Alignment.Start)
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = formatChatClockTime(ts),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f) else ext.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            AnimatedVisibility(visible = safetyError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.danger.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = safetyError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.danger,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(26.dp),
                    color = ext.card,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (safetyError != null) ext.danger.copy(alpha = 0.65f) else ext.cardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = "Message community…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = {
                                    if (it.length <= ArenaSocialConstants.MAX_GROUP_MESSAGE_LENGTH) {
                                        draft = it
                                        safetyError = null
                                    }
                                },
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onBackground
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Send
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = { if (draft.isNotBlank()) sendGroupDraft() }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                IconButton(
                    onClick = sendGroupDraft,
                    enabled = draft.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(sendBtnBg)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Post",
                        tint = sendBtnTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateChallengeDialog(
    friendships: List<ArenaFriendshipDoc>,
    currentUserId: String,
    initialInvitedUid: String? = null,
    onCreate: (String, String, ChallengeType, String, Int, Int, String, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ChallengeType.FOCUS_SESSIONS) }
    var subject by remember { mutableStateOf("General") }
    var target by remember { mutableStateOf(type.defaultTarget.toString()) }
    var days by remember { mutableStateOf("7") }
    var isPublic by remember { mutableStateOf(false) }
    var invited by remember(initialInvitedUid) {
        mutableStateOf(if (initialInvitedUid != null) setOf(initialInvitedUid) else emptySet())
    }

    FocentraDialog(
        title = "Create Study Challenge",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = title.trim().length >= 3,
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    val t = target.toIntOrNull()?.coerceIn(1, type.maxTarget) ?: type.defaultTarget
                    val d = days.toIntOrNull()?.coerceIn(1, 30) ?: 7
                    if (title.trim().length >= 3) onCreate(title, desc, type, subject, t, d, if (isPublic) "PUBLIC" else "FRIENDS", invited.toList())
                }
            ) {
                Text("Launch", maxLines = 1)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FocentraTextField(value = title, onValueChange = { if (it.length <= 60) title = it }, label = "Challenge title", placeholder = "e.g. 7-Day Calm Focus")
        FocentraTextField(value = desc, onValueChange = { if (it.length <= 200) desc = it }, label = "Short note")
        Text("Type", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ChallengeType.entries.forEach { ct ->
                FocentraChip(label = ct.label, selected = type == ct, onClick = { type = ct; target = ct.defaultTarget.toString() })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocentraTextField(value = target, onValueChange = { target = it.filter(Char::isDigit) }, label = "Target (${type.unitLabel})", modifier = Modifier.weight(1f))
            FocentraTextField(value = days, onValueChange = { days = it.filter(Char::isDigit) }, label = "Days (1-30)", modifier = Modifier.weight(1f))
        }
        if (type == ChallengeType.SUBJECT) {
            FocentraTextField(value = subject, onValueChange = { if (it.length <= 40) subject = it }, label = "Subject")
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Public challenge", style = MaterialTheme.typography.bodySmall)
            Switch(checked = isPublic, onCheckedChange = { isPublic = it })
        }
        if (friendships.isNotEmpty()) {
            Text("Invite friends", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                friendships.take(10).forEach { f ->
                    val other = f.otherUid(currentUserId)
                    val sel = other in invited
                    FocentraChip(label = f.otherName(currentUserId), selected = sel, onClick = { invited = if (sel) invited - other else invited + other })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateGroupDialog(
    onCreate: (String, String, String, String, String, String, Boolean, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ArenaSocialConstants.COMMUNITY_CATEGORIES.first()) }
    var rules by remember { mutableStateOf("Stay respectful, protect privacy, and encourage steady study.") }
    var isPrivate by remember { mutableStateOf(false) }

    FocentraDialog(
        title = "Create Study Community",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = name.trim().length >= 3,
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    if (name.trim().length >= 3) onCreate(name, "book_jade", desc, category, category, rules, isPrivate, 30)
                }
            ) {
                Text("Create", maxLines = 1)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FocentraTextField(value = name, onValueChange = { if (it.length <= 50) name = it }, label = "Community name", placeholder = "e.g. Morning Physics Circle")
        FocentraTextField(value = desc, onValueChange = { if (it.length <= 240) desc = it }, label = "Description", singleLine = false)
        Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ArenaSocialConstants.COMMUNITY_CATEGORIES.forEach { cat ->
                FocentraChip(label = cat, selected = category == cat, onClick = { category = cat })
            }
        }
        FocentraTextField(value = rules, onValueChange = { if (it.length <= 400) rules = it }, label = "Community rules", singleLine = false)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Private (approval required)", style = MaterialTheme.typography.bodySmall)
            Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
        }
    }
}
