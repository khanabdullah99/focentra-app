package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.ArenaFriendRequestDoc
import com.example.data.cloud.ArenaFriendshipDoc
import com.example.data.cloud.ArenaProfileDoc
import com.example.data.cloud.ArenaUsernamePreview
import com.example.domain.ArenaSocialEngine
import com.example.domain.SocialReportContentType
import com.example.ui.components.ArenaAvatarArt
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraSegmentedTabs
import com.example.ui.components.FocentraTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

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
    onOpenBlocked: () -> Unit = {}
) {
    val ext = FocentraThemeTokens.colors
    var subTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var friendsFilter by remember { mutableStateOf("") }
    var sortByName by remember { mutableStateOf(true) }

    val friendUids = remember(friendships) { friendships.map { it.otherUid(currentUserId) }.toSet() }
    val pendingUids = remember(incomingRequests, outgoingRequests) {
        (incomingRequests.map { it.senderUid } + outgoingRequests.map { it.receiverUid }).toSet()
    }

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

    val suggestions = remember(discoverableProfiles, friendUids, pendingUids, dismissedSuggestions, blockedUids, myProfile) {
        discoverableProfiles
            .filter {
                it.userId != currentUserId &&
                    it.userId !in friendUids &&
                    it.userId !in pendingUids &&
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
        FocentraSegmentedTabs(
            tabs = listOf(
                "Friends",
                if (incomingRequests.isNotEmpty()) "Requests (${incomingRequests.size})" else "Requests",
                "Sent",
                "Discover"
            ),
            selectedIndex = subTab,
            onSelect = { subTab = it },
            modifier = Modifier.fillMaxWidth()
        )

        when (subTab) {
            0 -> {
                if (friendships.isNotEmpty()) {
                    FocentraTextField(
                        value = friendsFilter,
                        onValueChange = { friendsFilter = it },
                        label = "Filter friends",
                        placeholder = "Search by name or @username"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            com.example.ui.components.FocentraChip(label = "Name", selected = sortByName, onClick = { sortByName = true })
                            com.example.ui.components.FocentraChip(label = "Recent", selected = !sortByName, onClick = { sortByName = false })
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
                        description = "Add friends using their username or 6-character friend code in Discover.",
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ArenaAvatarArt(avatarId = f.otherAvatar(currentUserId), size = 46.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(f.otherName(currentUserId), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val uname = f.otherUsername(currentUserId)
                                    if (uname.isNotBlank()) {
                                        Text("@$uname", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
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
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { onViewProfile(otherUid) }) { Text("Profile") }
                                TextButton(onClick = { onChallengeFriend(otherUid) }) { Text("Challenge") }
                                TextButton(onClick = { onRemoveFriend(f.id) }) {
                                    Icon(Icons.Default.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove")
                                }
                                TextButton(onClick = { onBlockUser(otherUid) }) {
                                    Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.danger)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Block", color = ext.danger)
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
                        FocentraCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ArenaAvatarArt(avatarId = req.senderAvatarId, size = 44.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.senderName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
                                    if (req.senderUsername.isNotBlank()) {
                                        Text("@${req.senderUsername}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = ext.textMuted)
                                    }
                                }
                                IconButton(
                                    onClick = { onAcceptRequest(req) },
                                    modifier = Modifier.testTag("accept_request_${req.id}")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = "Accept request", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onRejectRequest(req) }) {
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
                        FocentraCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ArenaAvatarArt(avatarId = req.receiverAvatarId, size = 42.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.receiverName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
                                    Text("Pending approval", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                                }
                                TextButton(onClick = { onCancelRequest(req) }) { Text("Cancel") }
                            }
                        }
                    }
                }
            }

            3 -> {
                FocentraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Find by username or 6-char friend code", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocentraTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = "Username or code",
                            placeholder = "e.g. aarav_12 or AB12CD",
                            modifier = Modifier.weight(1f).testTag("arena_friend_search_input")
                        )
                        FocentraPrimaryButton(
                            text = if (isBusy) "..." else "Find",
                            icon = Icons.Default.Search,
                            onClick = { if (searchQuery.isNotBlank()) onSearch(searchQuery) },
                            modifier = Modifier.testTag("arena_friend_search_button")
                        )
                    }
                    if (searchResult != null && searchResult.userId != currentUserId) {
                        Spacer(Modifier.height(10.dp))
                        val already = searchResult.userId in friendUids || searchResult.userId in pendingUids
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArenaAvatarArt(avatarId = searchResult.avatarId, size = 42.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(searchResult.displayName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                                val sub = if (searchResult.username.isNotBlank()) "@${searchResult.username}" else "Code: ${searchResult.friendCode}"
                                Text(sub, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                            }
                            if (already) {
                                StatusPill(text = if (searchResult.userId in friendUids) "Friend" else "Pending")
                            } else {
                                FocentraPrimaryButton(
                                    text = "Add",
                                    onClick = { onSendRequest(searchResult.userId, searchResult.displayName, searchResult.username, searchResult.avatarId, searchResult.friendCode) }
                                )
                            }
                        }
                    }
                }

                if (suggestions.isNotEmpty()) {
                    Text("Suggested Students", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 4.dp))
                    suggestions.forEach { p ->
                        val matchScore = ArenaSocialEngine.computeInterestMatchScore(
                            myProfile?.interests.orEmpty(), myProfile?.subjects.orEmpty(),
                            p.interests, p.subjects
                        )
                        FocentraCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ArenaAvatarArt(avatarId = p.avatarId, size = 42.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
                                    Text(
                                        if (matchScore > 0) "$matchScore shared interest(s) • @${p.username}" else "@${p.username}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (matchScore > 0) MaterialTheme.colorScheme.primary else ext.textMuted
                                    )
                                }
                                IconButton(onClick = { onDismissSuggestion(p.userId) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss suggestion", tint = ext.textMuted)
                                }
                                FocentraPrimaryButton(
                                    text = "Add",
                                    onClick = { onSendRequest(p.userId, p.displayName, p.username, p.avatarId, p.friendCode) }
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
