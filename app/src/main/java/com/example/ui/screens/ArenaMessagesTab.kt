package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cloud.ArenaConversationDoc
import com.example.data.cloud.ArenaMessageDoc
import com.example.domain.ArenaSocialConstants
import com.example.domain.ArenaSocialEngine
import com.example.domain.SocialReaction
import com.example.domain.SocialReportContentType
import com.example.ui.components.ArenaAvatarArt
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.LocalImeVisible
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val MESSAGE_GROUP_WINDOW_MILLIS = 5L * 60L * 1000L

internal fun formatChatClockTime(millis: Long): String {
    if (millis <= 0L) return "Sending…"
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
}

internal fun formatChatDayLabel(millis: Long): String {
    if (millis <= 0L) return "Today"
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    val now = Calendar.getInstance()
    val sameYear = target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
    val dayDiff = if (sameYear) now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) else -1
    return when {
        sameYear && dayDiff == 0 -> "Today"
        sameYear && dayDiff == 1 -> "Yesterday"
        sameYear -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
    }
}

internal fun isSameCalendarDay(aMillis: Long, bMillis: Long): Boolean {
    if (aMillis <= 0L || bMillis <= 0L) return true
    val calA = Calendar.getInstance().apply { timeInMillis = aMillis }
    val calB = Calendar.getInstance().apply { timeInMillis = bMillis }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
        calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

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

    val unreadCount = remember(conversations, archivedIds, currentUserId) {
        conversations.count { it.isUnreadFor(currentUserId) && it.id !in archivedIds }
    }
    val archivedCount = remember(conversations, archivedIds) {
        conversations.count { it.id in archivedIds }
    }

    val filtered = remember(conversations, searchQuery, filter, archivedIds, currentUserId) {
        conversations.filter { conv ->
            val name = conv.otherName(currentUserId)
            val matchesQuery = searchQuery.isBlank() ||
                name.contains(searchQuery, ignoreCase = true) ||
                conv.lastMessage.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filter) {
                "UNREAD" -> conv.isUnreadFor(currentUserId) && conv.id !in archivedIds
                "ARCHIVED" -> conv.id in archivedIds
                else -> conv.id !in archivedIds
            }
            matchesQuery && matchesFilter
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Sleek rounded search bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = ext.card,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = ext.textMuted,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search friends or messages",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .testTag("arena_messages_search")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = ext.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FocentraChip(label = "All", selected = filter == "ALL", onClick = { filter = "ALL" })
            FocentraChip(
                label = if (unreadCount > 0) "Unread ($unreadCount)" else "Unread",
                selected = filter == "UNREAD",
                onClick = { filter = "UNREAD" }
            )
            FocentraChip(
                label = if (archivedCount > 0) "Archived ($archivedCount)" else "Archived",
                selected = filter == "ARCHIVED",
                onClick = { filter = "ARCHIVED" }
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = ext.textMuted,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "Private friend-only chat · Safety protected",
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted
            )
        }

        if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.ChatBubbleOutline,
                title = when {
                    searchQuery.isNotBlank() -> "No matching messages"
                    filter == "UNREAD" -> "All caught up"
                    filter == "ARCHIVED" -> "No archived chats"
                    else -> "No conversations yet"
                },
                description = if (filter == "ALL" && searchQuery.isBlank()) {
                    "Accept a study friend request to start checking in and encouraging each other."
                } else {
                    "Try clearing your search or switching filters."
                },
                ctaText = if (filter == "ALL" && searchQuery.isBlank()) "Go to Friends" else null,
                onCta = if (filter == "ALL" && searchQuery.isBlank()) onGoToFriends else null
            )
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = ext.card,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    filtered.forEachIndexed { index, conv ->
                        val isUnread = conv.isUnreadFor(currentUserId)
                        val isMuted = conv.id in mutedIds
                        val isBlocked = conv.status == "BLOCKED"
                        val isMineLast = conv.lastSenderUid == currentUserId && conv.lastMessage.isNotBlank()
                        val otherUid = conv.otherUid(currentUserId)
                        val isLastReadByOther = isMineLast &&
                            conv.lastMessageAtMillis > 0L &&
                            (conv.readByMillis[otherUid] ?: 0L) >= conv.lastMessageAtMillis

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenChat(conv) }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("conversation_row_${conv.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                ArenaAvatarArt(avatarId = conv.otherAvatar(currentUserId), size = 48.dp)
                                if (isUnread) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .border(2.dp, ext.card, CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = conv.otherName(currentUserId),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (conv.lastMessageAtMillis > 0L) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = ArenaSocialEngine.formatRelativeTime(conv.lastMessageAtMillis),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            color = if (isUnread) MaterialTheme.colorScheme.primary else ext.textMuted
                                        )
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isMineLast && !isBlocked) {
                                        Icon(
                                            imageVector = Icons.Default.DoneAll,
                                            contentDescription = if (isLastReadByOther) "Read" else "Sent",
                                            tint = if (isLastReadByOther) MaterialTheme.colorScheme.primary else ext.textMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = when {
                                            isBlocked -> "Blocked conversation"
                                            conv.lastMessage.isBlank() -> "Say hello with a study starter"
                                            isMineLast -> "You: ${conv.lastMessage}"
                                            else -> conv.lastMessage
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (isUnread) FontWeight.Medium else FontWeight.Normal
                                        ),
                                        color = if (isUnread) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isMuted) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Default.NotificationsOff,
                                            contentDescription = "Muted",
                                            tint = ext.textMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    if (isUnread) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.primary)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "New",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (index < filtered.lastIndex) {
                            HorizontalDivider(
                                color = ext.divider,
                                modifier = Modifier.padding(start = 74.dp, end = 14.dp)
                            )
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
    val imeVisible = LocalImeVisible.current
    var draft by remember { mutableStateOf("") }
    var safetyError by remember { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var activeReactionMsgId by remember { mutableStateOf<String?>(null) }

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
    LaunchedEffect(visibleMessages.size, imeVisible) {
        if (visibleMessages.isNotEmpty()) {
            messageScroll.animateScrollTo(messageScroll.maxValue)
        }
    }

    val sendDraft: () -> Unit = {
        val check = ArenaSocialEngine.filterMessageSafety(draft)
        if (!check.isAllowed) {
            safetyError = check.blockedReason
        } else {
            onSendMessage(check.sanitizedText, "TEXT") {
                draft = ""
                safetyError = null
            }
        }
    }

    val sendBtnBg by animateColorAsState(
        targetValue = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else ext.cardBorder.copy(alpha = 0.7f),
        animationSpec = tween(durationMillis = 180),
        label = "chat_send_bg"
    )
    val sendBtnTint by animateColorAsState(
        targetValue = if (draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary else ext.textMuted,
        animationSpec = tween(durationMillis = 180),
        label = "chat_send_tint"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Authentic compact chat header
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to messages",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                ArenaAvatarArt(avatarId = conversation.otherAvatar(currentUserId), size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = otherName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (!isBlocked && isStillFriend) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        Text(
                            text = when {
                                isBlocked -> "Messaging paused"
                                !isStillFriend -> "Not connected"
                                else -> "Study Friend · Private"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBlocked || !isStillFriend) ext.danger else ext.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Chat options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(if (isMuted) "Unmute chat" else "Mute chat") },
                            leadingIcon = {
                                Icon(
                                    if (isMuted) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                    contentDescription = null
                                )
                            },
                            onClick = { menuExpanded = false; onToggleMute() }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isArchived) "Unarchive" else "Archive") },
                            leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null) },
                            onClick = { menuExpanded = false; onToggleArchive() }
                        )
                        DropdownMenuItem(
                            text = { Text("Clear history (device)") },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                            onClick = { menuExpanded = false; onClearLocal() }
                        )
                        DropdownMenuItem(
                            text = { Text("Report message/user") },
                            leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null, tint = ext.warning) },
                            onClick = { menuExpanded = false; onReport(otherUid, SocialReportContentType.MESSAGE) }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (blockedByMe) "Unblock" else "Block",
                                    color = if (blockedByMe) MaterialTheme.colorScheme.primary else ext.danger
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, tint = ext.danger) },
                            onClick = { menuExpanded = false; onToggleBlock(!blockedByMe) }
                        )
                    }
                }
            }
        }

        // Scrollable message thread
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(messageScroll)
                .padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            if (visibleMessages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArenaAvatarArt(avatarId = conversation.otherAvatar(currentUserId), size = 64.dp)
                    Text(
                        text = "Say hi to $otherName",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Messages are private between accepted study friends. Send a quick check-in or pick a starter below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 280.dp)
                    )
                    if (!isBlocked && isStillFriend) {
                        Spacer(Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                }
            } else {
                Spacer(Modifier.height(6.dp))
                visibleMessages.forEachIndexed { idx, msg ->
                    val isMine = msg.senderUid == currentUserId
                    val ts = msg.createdAt?.toDate()?.time ?: 0L
                    val isRead = isMine && ts > 0L && otherReadMillis >= ts

                    val prev = visibleMessages.getOrNull(idx - 1)
                    val next = visibleMessages.getOrNull(idx + 1)
                    val prevTs = prev?.createdAt?.toDate()?.time ?: 0L
                    val nextTs = next?.createdAt?.toDate()?.time ?: 0L

                    val showDayHeader = prev == null || (ts > 0L && !isSameCalendarDay(prevTs, ts))
                    val sameAsPrev = prev != null &&
                        !showDayHeader &&
                        prev.senderUid == msg.senderUid &&
                        (ts == 0L || prevTs == 0L || (ts - prevTs) in 0L..MESSAGE_GROUP_WINDOW_MILLIS)
                    val sameAsNext = next != null &&
                        next.senderUid == msg.senderUid &&
                        (nextTs == 0L || ts == 0L || (isSameCalendarDay(ts, nextTs) && (nextTs - ts) in 0L..MESSAGE_GROUP_WINDOW_MILLIS))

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

                    val activeReactions = remember(msg.reactions) {
                        SocialReaction.entries.mapNotNull { rx ->
                            val count = msg.reactions.values.count { it == rx.key }
                            if (count > 0) rx to count else null
                        }
                    }
                    val showPicker = activeReactionMsgId == msg.id

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (sameAsPrev) 3.dp else if (showDayHeader) 0.dp else 10.dp),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                    ) {
                        // Tap-to-react picker bar (hidden by default for authentic clean thread)
                        AnimatedVisibility(
                            visible = showPicker,
                            enter = fadeIn(tween(140)) + expandVertically(tween(160)),
                            exit = fadeOut(tween(120)) + shrinkVertically(tween(140))
                        ) {
                            Surface(
                                modifier = Modifier.padding(bottom = 4.dp),
                                shape = RoundedCornerShape(24.dp),
                                color = ext.card,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SocialReaction.entries.forEach { rx ->
                                        val mine = msg.reactions[currentUserId] == rx.key
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(CircleShape)
                                                .background(
                                                    if (mine) MaterialTheme.colorScheme.primaryContainer else ext.bgTop.copy(alpha = 0f)
                                                )
                                                .clickable {
                                                    onReact(msg, rx)
                                                    activeReactionMsgId = null
                                                }
                                                .padding(horizontal = 7.dp, vertical = 5.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(rx.emoji, fontSize = 16.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Message bubble with inline time & read ticks
                        Surface(
                            modifier = Modifier
                                .widthIn(max = 286.dp)
                                .clip(bubbleShape)
                                .clickable {
                                    activeReactionMsgId = if (showPicker) null else msg.id
                                },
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
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.align(Alignment.Start)
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatChatClockTime(ts),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f) else ext.textMuted
                                    )
                                    if (isMine && ts > 0L) {
                                        Icon(
                                            imageVector = Icons.Default.DoneAll,
                                            contentDescription = if (isRead) "Read" else "Sent",
                                            tint = if (isRead) MaterialTheme.colorScheme.primary else ext.textMuted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Only show existing reactions (no empty boxes under every message)
                        if (activeReactions.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                activeReactions.forEach { (rx, count) ->
                                    val mine = msg.reactions[currentUserId] == rx.key
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (mine) MaterialTheme.colorScheme.primaryContainer else ext.card,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else ext.cardBorder
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onReact(msg, rx) }
                                    ) {
                                        Text(
                                            text = if (count > 1) "${rx.emoji} $count" else rx.emoji,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        // Bottom-anchored pill composer (shifts smoothly above keyboard when open)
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
                                    text = "Message $otherName…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = {
                                    if (it.length <= ArenaSocialConstants.MAX_MESSAGE_LENGTH) {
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
                                    onSend = { if (draft.isNotBlank()) sendDraft() }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_message_input")
                            )
                        }
                        if (draft.length > 420) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${ArenaSocialConstants.MAX_MESSAGE_LENGTH - draft.length}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (draft.length > 480) ext.danger else ext.textMuted
                            )
                        }
                    }
                }
                IconButton(
                    onClick = sendDraft,
                    enabled = draft.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(sendBtnBg)
                        .testTag("chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = sendBtnTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
