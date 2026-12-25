package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.ArenaFriendRequestDoc
import com.example.data.cloud.ArenaFriendshipDoc
import com.example.data.cloud.ArenaProfileDoc
import com.example.data.cloud.ArenaUsernamePreview
import com.example.domain.ArenaSocialEngine
import com.example.domain.RelationshipStatus
import com.example.domain.SocialReportContentType
import com.example.ui.components.ArenaAvatarArt
import com.example.ui.components.ArenaCompactButton
import com.example.ui.components.ArenaSubTabBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArenaFriendsTab(
    currentUserId: String,
    myProfile: ArenaProfileDoc?,
    friendships: List<ArenaFriendshipDoc>,
    incomingRequests: List<ArenaFriendRequestDoc>,
    outgoingRequests: List<ArenaFriendRequestDoc>,
    discoverableProfiles: List<ArenaProfileDoc>,
    dismissedSuggestions: Set<String>,
    blockedUids: Set<String>,
    searchResult: ArenaUsernamePreview?,
    isBusy: Boolean,
    hasSearched: Boolean = false,
    busyActionUids: Set<String> = emptySet(),
    requestedSubTab: Int? = null,
    onRequestedSubTabConsumed: () -> Unit = {},
    onClearSearch: () -> Unit = {},
    onSearch: (String) -> Unit,
    onSendRequest: (uid: String, name: String, username: String, avatarId: String, code: String) -> Unit,
    onAcceptRequest: (ArenaFriendRequestDoc) -> Unit,
    onRejectRequest: (ArenaFriendRequestDoc) -> Unit,
    onCancelRequest: (ArenaFriendRequestDoc) -> Unit,
    onViewProfile: (String) -> Unit,
    onStartChat: (ArenaFriendshipDoc) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onBlockUser: (String) -> Unit,
    onReportUser: (String, String, SocialReportContentType) -> Unit,
    onDismissSuggestion: (String) -> Unit,
    onChallengeFriend: (String) -> Unit = {},
    onInviteToRoom: (ArenaFriendshipDoc) -> Unit = {},
    onOpenBlocked: () -> Unit = {}
) {
    val ext = FocentraThemeTokens.colors
    var subTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var friendsFilter by remember { mutableStateOf("") }
    var sortByName by remember { mutableStateOf(true) }

    LaunchedEffect(requestedSubTab) {
        if (requestedSubTab != null) {
            subTab = requestedSubTab.coerceIn(0, 3)
            onRequestedSubTabConsumed()
        }
    }

    val friendUids = remember(friendships) { friendships.map { it.otherUid(currentUserId) }.toSet() }
    val incomingUids = remember(incomingRequests) { incomingRequests.map { it.senderUid }.toSet() }
    val outgoingUids = remember(outgoingRequests) { outgoingRequests.map { it.receiverUid }.toSet() }

    val displayedFriends = remember(friendships, friendsFilter, sortByName) {
        friendships
            .filter {
                friendsFilter.isBlank() ||
                    it.otherName(currentUserId).contains(friendsFilter, ignoreCase = true) ||
                    it.otherUsername(currentUserId).contains(friendsFilter, ignoreCase = true)
            }
            .let { list ->
                if (sortByName) list.sortedBy { it.otherName(currentUserId).lowercase() }
                else list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    val suggestions = remember(discoverableProfiles, friendUids, incomingUids, outgoingUids, dismissedSuggestions, blockedUids, myProfile) {
        discoverableProfiles
            .filter {
                it.userId != currentUserId &&
                    it.userId !in friendUids &&
                    it.userId !in incomingUids &&
                    it.userId !in outgoingUids &&
                    it.userId !in dismissedSuggestions &&
                    it.userId !in blockedUids
            }
            .sortedByDescending { p ->
                ArenaSocialEngine.computeInterestMatchScore(
                    myProfile?.interests.orEmpty(), myProfile?.subjects.orEmpty(),
                    p.interests, p.subjects
                )
            }
            .take(15)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ArenaSubTabBar(
            tabs = listOf(
                "Friends",
                if (incomingRequests.isNotEmpty()) "Received (${incomingRequests.size})" else "Received",
                if (outgoingRequests.isNotEmpty()) "Sent (${outgoingRequests.size})" else "Sent",
                "Discover"
            ),
            selectedIndex = subTab,
            onSelect = { subTab = it }
        )

        when (subTab) {
            0 -> {
                if (friendships.isNotEmpty()) {
                    FocentraTextField(
                        value = friendsFilter,
                        onValueChange = { friendsFilter = it },
                        label = "Filter friends",
                        placeholder = "Name or @username"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FocentraChip(label = "Name", selected = sortByName, onClick = { sortByName = true })
                            FocentraChip(label = "Recent", selected = !sortByName, onClick = { sortByName = false })
                        }
                        if (blockedUids.isNotEmpty()) {
                            TextButton(onClick = onOpenBlocked) { Text("Blocked (${blockedUids.size})") }
                        }
                    }
                }
                if (friendships.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Group,
                        title = "No study friends yet",
                        description = "Find friends by username or 6-character code.",
                        ctaText = "Find Friends",
                        onCta = { subTab = 3 }
                    )
                } else if (displayedFriends.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Search,
                        title = "No matching friends",
                        description = "Try a different name or username filter."
                    )
                } else {
                    displayedFriends.forEach { f ->
                        val otherUid = f.otherUid(currentUserId)
                        FocentraCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onViewProfile(otherUid) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArenaAvatarArt(avatarId = f.otherAvatar(currentUserId), size = 46.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        f.otherName(currentUserId),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val uname = f.otherUsername(currentUserId)
                                    if (uname.isNotBlank()) {
                                        Text(
                                            "@$uname",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onStartChat(f) },
                                    modifier = Modifier.testTag("friend_chat_button_$otherUid")
                                ) {
                                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Chat with friend", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onReportUser(otherUid, f.otherName(currentUserId), SocialReportContentType.USER) }) {
                                    Icon(Icons.Default.Flag, contentDescription = "Report friend", tint = ext.warning)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                TextButton(
                                    onClick = { onViewProfile(otherUid) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Profile", maxLines = 1)
                                }
                                TextButton(
                                    onClick = { onInviteToRoom(f) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.MeetingRoom, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Invite", maxLines = 1)
                                }
                                TextButton(
                                    onClick = { onChallengeFriend(otherUid) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Challenge", maxLines = 1)
                                }
                                TextButton(
                                    onClick = { onRemoveFriend(f.id) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove", maxLines = 1)
                                }
                                TextButton(
                                    onClick = { onBlockUser(otherUid) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.danger)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Block", color = ext.danger, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (incomingRequests.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.PersonAdd,
                        title = "No pending requests",
                        description = "Incoming friend requests appear here so you always choose who connects."
                    )
                } else {
                    incomingRequests.forEach { req ->
                        FocentraCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onViewProfile(req.senderUid) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArenaAvatarArt(avatarId = req.senderAvatarId, size = 44.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        req.senderName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (req.senderUsername.isNotBlank()) {
                                        Text(
                                            "@${req.senderUsername}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = ext.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onAcceptRequest(req) },
                                    modifier = Modifier.testTag("accept_request_${req.id}")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = "Accept request", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = { onRejectRequest(req) },
                                    modifier = Modifier.testTag("decline_request_${req.id}")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Decline request", tint = ext.danger)
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (outgoingRequests.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Send,
                        title = "No sent requests",
                        description = "Requests you send stay here until accepted or cancelled."
                    )
                } else {
                    outgoingRequests.forEach { req ->
                        FocentraCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onViewProfile(req.receiverUid) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArenaAvatarArt(avatarId = req.receiverAvatarId, size = 42.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        req.receiverName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("Pending approval", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                                }
                                TextButton(onClick = { onCancelRequest(req) }) { Text("Cancel", maxLines = 1) }
                            }
                        }
                    }
                }
            }

            3 -> {
                FocentraCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Find by exact username or 6-char friend code",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FocentraTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                onClearSearch()
                            },
                            label = "Username or code",
                            placeholder = "aarav_12 or AB12CD",
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                if (!isBusy && searchQuery.isNotBlank()) onSearch(searchQuery)
                            }),
                            modifier = Modifier.weight(1f).testTag("arena_friend_search_input")
                        )
                        ArenaCompactButton(
                            text = if (isBusy) "..." else "Find",
                            icon = Icons.Default.Search,
                            enabled = !isBusy && searchQuery.isNotBlank(),
                            onClick = { onSearch(searchQuery) },
                            modifier = Modifier.testTag("arena_friend_search_button")
                        )
                    }

                    if (searchResult != null) {
                        val rel = ArenaSocialEngine.resolveRelationshipStatus(
                            currentUserId = currentUserId,
                            targetUserId = searchResult.userId,
                            friendUids = friendUids,
                            outgoingRequestUids = outgoingUids,
                            incomingRequestUids = incomingUids,
                            blockedUids = blockedUids
                        )
                        Spacer(Modifier.height(12.dp))
                        val isTargetBusy = searchResult.userId in busyActionUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (rel != RelationshipStatus.SELF) onViewProfile(searchResult.userId) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ArenaAvatarArt(avatarId = searchResult.avatarId, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    searchResult.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = if (searchResult.username.isNotBlank()) "@${searchResult.username}" else "Code: ${searchResult.friendCode}"
                                Text(
                                    sub,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            RelationshipActionControl(
                                status = rel,
                                busy = isTargetBusy,
                                onAdd = {
                                    onSendRequest(
                                        searchResult.userId,
                                        searchResult.displayName,
                                        searchResult.username,
                                        searchResult.avatarId,
                                        searchResult.friendCode
                                    )
                                },
                                onAccept = {
                                    incomingRequests.firstOrNull { it.senderUid == searchResult.userId }?.let(onAcceptRequest)
                                },
                                onCancel = {
                                    outgoingRequests.firstOrNull { it.receiverUid == searchResult.userId }?.let(onCancelRequest)
                                }
                            )
                        }
                    } else if (hasSearched && !isBusy) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "No students found for \"${searchQuery.trim()}\". Check exact @username or 6-character code.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textMuted,
                            modifier = Modifier.testTag("arena_search_empty_state")
                        )
                    }
                }

                if (suggestions.isNotEmpty()) {
                    Text(
                        "Suggested Students",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    suggestions.forEach { p ->
                        val matchScore = ArenaSocialEngine.computeInterestMatchScore(
                            myProfile?.interests.orEmpty(), myProfile?.subjects.orEmpty(),
                            p.interests, p.subjects
                        )
                        val rel = ArenaSocialEngine.resolveRelationshipStatus(
                            currentUserId = currentUserId,
                            targetUserId = p.userId,
                            friendUids = friendUids,
                            outgoingRequestUids = outgoingUids,
                            incomingRequestUids = incomingUids,
                            blockedUids = blockedUids
                        )
                        val isTargetBusy = p.userId in busyActionUids
                        FocentraCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onViewProfile(p.userId) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArenaAvatarArt(avatarId = p.avatarId, size = 42.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        p.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (matchScore > 0) "$matchScore shared • @${p.username}" else "@${p.username}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (matchScore > 0) MaterialTheme.colorScheme.primary else ext.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onDismissSuggestion(p.userId) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss suggestion", tint = ext.textMuted, modifier = Modifier.size(18.dp))
                                }
                                RelationshipActionControl(
                                    status = rel,
                                    busy = isTargetBusy,
                                    onAdd = { onSendRequest(p.userId, p.displayName, p.username, p.avatarId, p.friendCode) },
                                    onAccept = { incomingRequests.firstOrNull { it.senderUid == p.userId }?.let(onAcceptRequest) },
                                    onCancel = { outgoingRequests.firstOrNull { it.receiverUid == p.userId }?.let(onCancelRequest) }
                                )
                            }
                        }
                    }
                } else {
                    EmptyStateCard(
                        icon = Icons.Default.Search,
                        title = "No suggestions yet",
                        description = "Only students who opt into Discoverable visibility appear here. Share your friend code to connect directly."
                    )
                }
            }
        }
    }
}

@Composable
private fun RelationshipActionControl(
    status: RelationshipStatus,
    busy: Boolean,
    onAdd: () -> Unit,
    onAccept: () -> Unit,
    onCancel: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    when (status) {
        RelationshipStatus.SELF -> StatusPill(text = "You", color = ext.textMuted)
        RelationshipStatus.BLOCKED -> StatusPill(text = "Blocked", color = ext.danger)
        RelationshipStatus.FRIENDS -> StatusPill(text = "Friends", color = MaterialTheme.colorScheme.primary)
        RelationshipStatus.INCOMING_REQUEST -> ArenaCompactButton(
            text = "Accept",
            icon = Icons.Default.Check,
            enabled = !busy,
            onClick = onAccept
        )
        RelationshipStatus.REQUEST_SENT -> TextButton(
            enabled = !busy,
            onClick = onCancel,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(if (busy) "..." else "Requested", maxLines = 1)
        }
        RelationshipStatus.NOT_FRIENDS -> ArenaCompactButton(
            text = if (busy) "..." else "Add",
            icon = Icons.Default.PersonAdd,
            enabled = !busy,
            onClick = onAdd
        )
    }
}

