package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.ArenaConversationDoc
import com.example.data.cloud.ArenaMessageDoc
import com.example.domain.ArenaSocialConstants
import com.example.domain.ArenaSocialEngine
import com.example.domain.SocialReaction
import com.example.domain.SocialReportContentType
import com.example.ui.components.ArenaAvatarArt
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens

@Composable
fun ArenaMessagesTab(
    currentUserId: String,
    conversations: List<ArenaConversationDoc>,
    mutedIds: Set<String>,
    archivedIds: Set<String>,
    onOpenChat: (ArenaConversationDoc) -> Unit,
    onGoToFriends: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") } // ALL | UNREAD | ARCHIVED

    val filtered = remember(conversations, searchQuery, filter, archivedIds) {
        conversations.filter { conv ->
            val name = conv.otherName(currentUserId)
            val matchesQuery = searchQuery.isBlank() || name.contains(searchQuery, ignoreCase = true) || conv.lastMessage.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filter) {
                "UNREAD" -> conv.isUnreadFor(currentUserId) && conv.id !in archivedIds
                "ARCHIVED" -> conv.id in archivedIds
                else -> conv.id !in archivedIds
            }
            matchesQuery && matchesFilter
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FocentraTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Search Focentra Messages",
            placeholder = "Friend name or message",
            modifier = Modifier.testTag("arena_messages_search")
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FocentraChip(label = "All", selected = filter == "ALL", onClick = { filter = "ALL" })
            FocentraChip(label = "Unread", selected = filter == "UNREAD", onClick = { filter = "UNREAD" })
            FocentraChip(label = "Archived", selected = filter == "ARCHIVED", onClick = { filter = "ARCHIVED" })
        }

        Text(
            "Text-only study chat between accepted friends. Links, emails, and phone numbers are blocked automatically.",
            style = MaterialTheme.typography.labelSmall,
            color = ext.textMuted
        )

        if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.ChatBubbleOutline,
                title = if (filter == "ALL") "No conversations yet" else "No matching chats",
                description = "Accept a study friend request to start encouraging each other in Focentra Messages.",
                ctaText = if (filter == "ALL") "Go to Friends" else null,
                onCta = if (filter == "ALL") onGoToFriends else null
            )
        } else {
            filtered.forEach { conv ->
                val isUnread = conv.isUnreadFor(currentUserId)
                val isMuted = conv.id in mutedIds
                val isBlocked = conv.status == "BLOCKED"
                FocentraCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChat(conv) }
                        .testTag("conversation_row_${conv.id}")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArenaAvatarArt(avatarId = conv.otherAvatar(currentUserId), size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    conv.otherName(currentUserId),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (conv.lastMessageAtMillis > 0L) {
                                    Text(
                                        ArenaSocialEngine.formatRelativeTime(conv.lastMessageAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUnread) MaterialTheme.colorScheme.primary else ext.textMuted
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    when {
                                        isBlocked -> "Blocked conversation"
                                        conv.lastMessage.isBlank() -> "Say hello with a study starter"
                                        else -> conv.lastMessage
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isUnread) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isMuted) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Default.NotificationsOff, contentDescription = "Muted", tint = ext.textMuted, modifier = Modifier.size(14.dp))
                                }
                                if (isUnread) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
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
fun ArenaChatScreen(
    currentUserId: String,
    conversation: ArenaConversationDoc,
    messages: List<ArenaMessageDoc>,
    isMuted: Boolean,
    isArchived: Boolean,
    clearedAfterMillis: Long,
    isStillFriend: Boolean = true,
    onBack: () -> Unit,
    onSendMessage: (String, String, () -> Unit) -> Unit,
    onReact: (ArenaMessageDoc, SocialReaction) -> Unit,
    onToggleMute: () -> Unit,
    onToggleArchive: () -> Unit,
    onClearLocal: () -> Unit,
    onToggleBlock: (Boolean) -> Unit,
    onReport: (String, SocialReportContentType) -> Unit
) {
    BackHandler(onBack = onBack)
    val ext = FocentraThemeTokens.colors
    var draft by remember { mutableStateOf("") }
    var safetyError by remember { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    val otherUid = conversation.otherUid(currentUserId)
    val otherName = conversation.otherName(currentUserId)
    val otherReadMillis = conversation.readByMillis[otherUid] ?: 0L
    val isBlocked = conversation.status == "BLOCKED"
    val blockedByMe = currentUserId in conversation.blockedBy

    val visibleMessages = remember(messages, clearedAfterMillis) {
        if (clearedAfterMillis <= 0L) messages else messages.filter {
            (it.createdAt?.toDate()?.time ?: Long.MAX_VALUE) > clearedAfterMillis
        }
    }

    val messageScroll = rememberScrollState()
    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty()) {
            messageScroll.animateScrollTo(messageScroll.maxValue)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ext.card)
                .border(1.dp, ext.cardBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to messages", tint = MaterialTheme.colorScheme.onBackground)
            }
            ArenaAvatarArt(avatarId = conversation.otherAvatar(currentUserId), size = 38.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(otherName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        isBlocked -> "Messaging paused"
                        !isStillFriend -> "Not connected"
                        else -> "Study Friend • Text only"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isBlocked || !isStillFriend) ext.danger else ext.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Chat options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(if (isMuted) "Unmute chat" else "Mute chat") },
                        leadingIcon = { Icon(if (isMuted) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff, null) },
                        onClick = { menuExpanded = false; onToggleMute() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isArchived) "Unarchive" else "Archive") },
                        leadingIcon = { Icon(Icons.Default.Archive, null) },
                        onClick = { menuExpanded = false; onToggleArchive() }
                    )
                    DropdownMenuItem(
                        text = { Text("Clear history (device)") },
                        leadingIcon = { Icon(Icons.Default.DeleteOutline, null) },
                        onClick = { menuExpanded = false; onClearLocal() }
                    )
                    DropdownMenuItem(
                        text = { Text("Report message/user") },
                        leadingIcon = { Icon(Icons.Default.Flag, null, tint = ext.warning) },
                        onClick = { menuExpanded = false; onReport(otherUid, SocialReportContentType.MESSAGE) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (blockedByMe) "Unblock" else "Block", color = if (blockedByMe) MaterialTheme.colorScheme.primary else ext.danger) },
                        leadingIcon = { Icon(Icons.Default.Block, null, tint = ext.danger) },
                        onClick = { menuExpanded = false; onToggleBlock(!blockedByMe) }
                    )
                }
            }
        }

        // Conversation starters
        if (!isBlocked && isStillFriend) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ArenaSocialConstants.CONVERSATION_STARTERS.forEach { starter ->
                    FocentraChip(
                        label = starter,
                        selected = false,
                        onClick = { onSendMessage(starter, "STARTER") {} }
                    )
                }
            }
        }

        // Scrollable message area (keeps header & composer pinned above keyboard)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(messageScroll),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (visibleMessages.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.ChatBubbleOutline,
                    title = "Start the conversation",
                    description = "Pick a study starter above or send a short encouraging note."
                )
            } else {
                visibleMessages.forEach { msg ->
                    val isMine = msg.senderUid == currentUserId
                    val ts = msg.createdAt?.toDate()?.time ?: 0L
                    val isRead = isMine && ts > 0L && otherReadMillis >= ts
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 280.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = if (isMine) 16.dp else 4.dp,
                                        bottomEnd = if (isMine) 4.dp else 16.dp
                                    )
                                )
                                .background(if (isMine) MaterialTheme.colorScheme.primaryContainer else ext.card)
                                .border(
                                    1.dp,
                                    if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else ext.cardBorder,
                                    RoundedCornerShape(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = if (isMine) 16.dp else 4.dp,
                                        bottomEnd = if (isMine) 4.dp else 16.dp
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (ts > 0L) ArenaSocialEngine.formatRelativeTime(ts) else "Sending...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textMuted
                                )
                                if (isMine && ts > 0L) {
                                    Icon(
                                        Icons.Default.DoneAll,
                                        contentDescription = if (isRead) "Read" else "Sent",
                                        tint = if (isRead) MaterialTheme.colorScheme.primary else ext.textMuted,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        // Positive reaction bar
                        FlowRow(
                            modifier = Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SocialReaction.entries.forEach { rx ->
                                val count = msg.reactions.values.count { it == rx.key }
                                val mine = msg.reactions[currentUserId] == rx.key
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (mine) MaterialTheme.colorScheme.primaryContainer else ext.bgTop)
                                        .border(
                                            width = 1.dp,
                                            color = if (mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else ext.cardBorder.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onReact(msg, rx) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        if (count > 0) "${rx.emoji} $count" else rx.emoji,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        // Composer (pinned above keyboard)
        if (isBlocked || !isStillFriend) {
            StatusPill(
                text = when {
                    blockedByMe -> "You blocked this conversation."
                    isBlocked -> "Messaging is paused."
                    else -> "Messaging is only available between accepted friends."
                },
                color = ext.danger
            )
        } else {
            if (safetyError != null) {
                Text(safetyError!!, style = MaterialTheme.typography.labelSmall, color = ext.danger)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocentraTextField(
                    value = draft,
                    onValueChange = { if (it.length <= ArenaSocialConstants.MAX_MESSAGE_LENGTH) { draft = it; safetyError = null } },
                    label = "Message",
                    placeholder = "Encourage your friend...",
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )
                IconButton(
                    onClick = {
                        val check = ArenaSocialEngine.filterMessageSafety(draft)
                        if (!check.isAllowed) {
                            safetyError = check.blockedReason
                        } else {
                            onSendMessage(check.sanitizedText, "TEXT") { draft = ""; safetyError = null }
                        }
                    },
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}
