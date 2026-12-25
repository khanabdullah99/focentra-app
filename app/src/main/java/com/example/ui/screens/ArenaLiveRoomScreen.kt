package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.ArenaCloudRoom
import com.example.data.cloud.ArenaReactionItem
import com.example.domain.ArenaParticipantStatus
import com.example.domain.ArenaReactionPreset
import com.example.domain.ArenaReportReason
import com.example.domain.ArenaRoomStatus
import com.example.domain.StudyArenaEngine
import com.example.domain.TimeUtils
import com.example.ui.ArenaUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArenaLiveRoomScreen(
    roomState: ArenaUiState<ArenaCloudRoom?>,
    reactions: List<ArenaReactionItem>,
    currentUserId: String,
    myNickname: String,
    mySubject: String,
    knownInviteCode: String?,
    blockedUids: Set<String>,
    onBack: () -> Unit,
    onUpdateMyStatus: (ArenaCloudRoom, ArenaParticipantStatus) -> Unit,
    onSendReaction: (ArenaCloudRoom, ArenaReactionPreset, String?) -> Unit,
    onHostSetTimer: (ArenaCloudRoom, Int, ArenaRoomStatus) -> Unit,
    onHostRemove: (ArenaCloudRoom, String, Boolean) -> Unit,
    onLeaveRoom: (ArenaCloudRoom) -> Unit,
    onDeleteRoom: (ArenaCloudRoom) -> Unit,
    onBlockUser: (String) -> Unit,
    onReportUser: (String, String, ArenaReportReason, String) -> Unit,
    onOpenFocusTimer: () -> Unit,
    friends: List<com.example.data.cloud.ArenaFriendshipDoc> = emptyList(),
    onInviteFriend: ((targetUid: String, room: ArenaCloudRoom, inviteCode: String?) -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    val ext = FocentraThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var reportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var inviteCopied by remember { mutableStateOf(false) }
    var showInviteFriends by remember { mutableStateOf(false) }

    // Accurate wall-clock ticking for live room countdown synchronization
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val livePulse = rememberInfiniteTransition(label = "live_dot").animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "live_dot_alpha"
    )

    val activeRoom = (roomState as? ArenaUiState.Success)?.data
    if (reportTarget != null && activeRoom != null) {
        val (targetUid, targetNick) = reportTarget!!
        ReportParticipantDialog(
            targetNickname = targetNick,
            onDismiss = { reportTarget = null },
            onSubmit = { reason, note ->
                onReportUser(targetUid, activeRoom.id, reason, note)
                reportTarget = null
            }
        )
    }

    if (showInviteFriends && activeRoom != null && onInviteFriend != null) {
        com.example.ui.components.FocentraDialog(
            title = "Invite Study Friends",
            onDismiss = { showInviteFriends = false },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showInviteFriends = false }) { Text("Done") }
            }
        ) {
            if (friends.isEmpty()) {
                Text("Add study friends in Arena first to invite them directly.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                friends.forEach { f ->
                    val otherUid = f.otherUid(currentUserId)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(f.otherName(currentUserId), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                        androidx.compose.material3.TextButton(onClick = {
                            onInviteFriend(otherUid, activeRoom, knownInviteCode)
                        }) {
                            Text("Invite")
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
    ) { pad ->
        FocentraBackdrop {
            Box(modifier = Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    FocentraTopBar(
                        title = activeRoom?.name?.ifBlank { "Study Room" } ?: "Live Study Room",
                        subtitle = activeRoom?.let { "${it.category} • ${it.subject}" },
                        onBack = onBack,
                        trailing = {
                            if (activeRoom != null) {
                                if (activeRoom.hostUid == currentUserId) {
                                    IconButton(
                                        onClick = { onDeleteRoom(activeRoom) },
                                        modifier = Modifier.testTag("live_room_delete_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete room",
                                            tint = ext.danger
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { onLeaveRoom(activeRoom) },
                                        modifier = Modifier.testTag("live_room_leave_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ExitToApp,
                                            contentDescription = "Leave room",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    )

                    when (roomState) {
                        is ArenaUiState.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        is ArenaUiState.Error -> {
                            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                                FocentraInfoCard(
                                    title = "Connection Issue",
                                    body = roomState.message,
                                    accentColor = ext.danger
                                )
                            }
                        }
                        is ArenaUiState.Success -> {
                            val room = roomState.data
                            if (room == null) {
                                Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                                    EmptyStateCard(
                                        icon = Icons.Default.Groups,
                                        title = "Room unavailable",
                                        description = "This room may have been closed.",
                                        ctaText = "Back to Arena",
                                        onCta = onBack
                                    )
                                }
                            } else {
                                val isHost = room.hostUid == currentUserId
                                val visibleParticipants = room.participants.entries
                                    .filter { (uid, _) -> uid == currentUserId || uid !in blockedUids }
                                    .sortedWith(
                                        compareByDescending<Map.Entry<String, com.example.data.cloud.ArenaParticipantState>> { it.key == currentUserId }
                                            .thenByDescending { it.key == room.hostUid }
                                            .thenBy { it.value.nickname.lowercase() }
                                    )
                                val activeCount = visibleParticipants.count { (_, p) ->
                                    StudyArenaEngine.isParticipantActive(p.lastSeenMillis, nowMillis)
                                }
                                val myStatus = room.participants[currentUserId]?.status
                                    ?.let { ArenaParticipantStatus.fromId(it) }
                                    ?: ArenaParticipantStatus.STUDYING

                                val remainingSec = if (room.status == ArenaRoomStatus.ACTIVE.id && room.timerEndsAtMillis > nowMillis) {
                                    ((room.timerEndsAtMillis - nowMillis) / 1000L).toInt()
                                } else 0
                                val totalSec = room.timerDurationSeconds.toInt().coerceAtLeast(60)
                                val roomProgress = when (room.status) {
                                    ArenaRoomStatus.COMPLETED.id -> 1f
                                    ArenaRoomStatus.ACTIVE.id -> ((totalSec - remainingSec).toFloat() / totalSec).coerceIn(0f, 1f)
                                    else -> 0f
                                }

                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Status & invite code pills
                                    item {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(100.dp))
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(100.dp))
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .alpha(livePulse.value)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    "${visibleParticipants.size} connected ($activeCount active)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            StatusPill(text = room.examTag)
                                            if (room.privateRoom) {
                                                StatusPill(text = "Private", icon = Icons.Default.Lock, color = ext.warning)
                                            }
                                            if (onInviteFriend != null && friends.isNotEmpty()) {
                                                FocentraChip(
                                                    label = "Invite Friend",
                                                    selected = false,
                                                    onClick = { showInviteFriends = true }
                                                )
                                            }
                                        }
                                    }

                                    // Invite code card (when just created or available)
                                    if (!knownInviteCode.isNullOrBlank()) {
                                        item {
                                            FocentraCard(elevated = true, highlightedBorder = true) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column {
                                                        Text(
                                                            "Private Invite Code",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            knownInviteCode,
                                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                                fontFamily = MonoFontFamily,
                                                                fontFeatureSettings = "tnum"
                                                            ),
                                                            color = ext.warning
                                                        )
                                                    }
                                                    IconButton(onClick = {
                                                        clipboard.setText(AnnotatedString(knownInviteCode))
                                                        inviteCopied = true
                                                    }) {
                                                        Icon(
                                                            Icons.Default.ContentCopy,
                                                            contentDescription = "Copy invite code",
                                                            tint = ext.warning
                                                        )
                                                    }
                                                }
                                                if (inviteCopied) {
                                                    Text(
                                                        "Invite code copied — share only with trusted study partners.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Cozy Night Study Room Desk Grid (with open seats)
                                    item {
                                        NightStudySeatGrid(
                                            participants = visibleParticipants,
                                            currentUserId = currentUserId,
                                            hostUid = room.hostUid,
                                            nowMillis = nowMillis,
                                            pulseAlpha = livePulse.value
                                        )
                                    }

                                    // Spotlight Synchronized Room Timer Card
                                    item {
                                        NightRoomSpotlightTimerCard(
                                            room = room,
                                            remainingSec = remainingSec,
                                            roomProgress = roomProgress,
                                            isHost = isHost,
                                            myNickname = myNickname,
                                            onHostSetTimer = onHostSetTimer,
                                            onOpenFocusTimer = onOpenFocusTimer
                                        )
                                    }

                                    // My Focus Status Switcher
                                    item {
                                        FocentraCard {
                                            Text(
                                                "Your Live Status",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                listOf(
                                                    ArenaParticipantStatus.STUDYING,
                                                    ArenaParticipantStatus.ON_BREAK,
                                                    ArenaParticipantStatus.COMPLETED
                                                ).forEach { st ->
                                                    FocentraChip(
                                                        label = st.label,
                                                        selected = myStatus == st,
                                                        onClick = { onUpdateMyStatus(room, st) }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Preset Encouragement Reactions (no DMs / free-text)
                                    item {
                                        FocentraCard {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "Reactions",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onBackground
                                                )
                                                Text(
                                                    "Preset only",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.textMuted
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                ArenaReactionPreset.entries.forEach { preset ->
                                                    Surface(
                                                        shape = RoundedCornerShape(100.dp),
                                                        color = ext.cardElevated,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(100.dp))
                                                            .clickable { onSendReaction(room, preset, null) }
                                                            .testTag("reaction_${preset.key}")
                                                    ) {
                                                        Text(
                                                            "${preset.emoji} ${preset.label}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onBackground,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (reactions.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    reactions.take(5).forEach { rx ->
                                                        val preset = ArenaReactionPreset.fromKey(rx.reactionKey)
                                                        Text(
                                                            "${preset?.emoji ?: "✨"} ${rx.senderNickname}: ${preset?.label ?: "Encouragement"}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Participants Section Header
                                    item {
                                        Text(
                                            "Participants (${visibleParticipants.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }

                                    items(visibleParticipants, key = { it.key }) { (uid, p) ->
                                        val isSelf = uid == currentUserId
                                        val isMemberHost = uid == room.hostUid
                                        val pStatus = ArenaParticipantStatus.fromId(p.status)
                                        val active = StudyArenaEngine.isParticipantActive(p.lastSeenMillis, nowMillis)
                                        val statusColor = when (pStatus) {
                                            ArenaParticipantStatus.STUDYING -> MaterialTheme.colorScheme.primary
                                            ArenaParticipantStatus.ON_BREAK -> ext.warning
                                            ArenaParticipantStatus.COMPLETED -> ext.highlight
                                            ArenaParticipantStatus.OFFLINE -> ext.textMuted
                                        }
                                        FocentraCard(elevated = isSelf, highlightedBorder = isSelf) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(42.dp)
                                                        .clip(CircleShape)
                                                        .background(arenaAvatarColor(p.avatarColorIndex.toInt())),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        p.nickname.take(1).uppercase(),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(
                                                            buildString {
                                                                append(p.nickname)
                                                                if (isSelf) append(" (You)")
                                                            },
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onBackground,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        if (isMemberHost) {
                                                            StatusPill(text = "Host", color = ext.warning)
                                                        }
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(7.dp)
                                                                .clip(CircleShape)
                                                                .background(if (active) statusColor else ext.textMuted)
                                                        )
                                                        Text(
                                                            "${p.subject} • ${if (active) pStatus.label else "Idle"}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                if (!isSelf) {
                                                    Row {
                                                        IconButton(onClick = { reportTarget = uid to p.nickname }) {
                                                            Icon(
                                                                Icons.Default.Flag,
                                                                contentDescription = "Report ${p.nickname}",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                        IconButton(onClick = { onBlockUser(uid) }) {
                                                            Icon(
                                                                Icons.Default.Block,
                                                                contentDescription = "Block ${p.nickname}",
                                                                tint = ext.danger,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                        if (isHost) {
                                                            IconButton(onClick = { onHostRemove(room, uid, true) }) {
                                                                Icon(
                                                                    Icons.Default.PersonRemove,
                                                                    contentDescription = "Remove and ban ${p.nickname}",
                                                                    tint = ext.danger,
                                                                    modifier = Modifier.size(18.dp)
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
            }
        }
    }
}

fun arenaAvatarColor(index: Int): Color = when (index.coerceIn(0, 7)) {
    0 -> Color(0xFF2E7D32)
    1 -> Color(0xFF00838F)
    2 -> Color(0xFF1565C0)
    3 -> Color(0xFF6A1B9A)
    4 -> Color(0xFFAD1457)
    5 -> Color(0xFFEF6C00)
    6 -> Color(0xFF455A64)
    else -> Color(0xFF00695C)
}
