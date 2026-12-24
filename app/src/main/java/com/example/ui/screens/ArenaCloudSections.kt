package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.ArenaCloudRoom
import com.example.data.cloud.ArenaFriendDoc
import com.example.data.cloud.ArenaLeaderboardDoc
import com.example.domain.ArenaParticipantStatus
import com.example.domain.ArenaRankingSnapshot
import com.example.domain.ArenaRoomStatus
import com.example.domain.StudyArenaEngine
import com.example.domain.TimeUtils
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudRoomCard(
    room: ArenaCloudRoom,
    isJoined: Boolean,
    isHost: Boolean,
    onOpen: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val now = System.currentTimeMillis()
    val activeCount = room.participants.values.count {
        StudyArenaEngine.isParticipantActive(it.lastSeenMillis, now)
    }
    val remSec = if (room.status == ArenaRoomStatus.ACTIVE.id && room.timerEndsAtMillis > now) {
        ((room.timerEndsAtMillis - now) / 1000L).toInt()
    } else 0

    FocentraCard(
        elevated = isJoined || room.featured,
        highlightedBorder = room.status == ArenaRoomStatus.ACTIVE.id || isJoined,
        onClick = onOpen,
        modifier = Modifier.testTag("cloud_room_card_${room.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(text = room.examTag)
                    if (room.featured) {
                        StatusPill(text = "Featured", icon = Icons.Default.EmojiEvents, color = ext.warning)
                    }
                    if (room.privateRoom) {
                        StatusPill(text = "Private", icon = Icons.Default.Lock, color = ext.warning)
                    }
                    if (isHost) {
                        StatusPill(text = "Host", color = ext.highlight)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    room.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${room.category} • ${room.subject} • ${room.durationMinutes}m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "${room.participants.size} joined ($activeCount active)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeCount > 0) MaterialTheme.colorScheme.primary else ext.textMuted
                    )
                    if (remSec > 0) {
                        Text(
                            "${TimeUtils.formatDurationSecondsClock(remSec)} left",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpen),
                contentAlignment = Alignment.Center
            ) {
                FocentraIconWell(
                    icon = Icons.Default.PlayArrow,
                    tint = MaterialTheme.colorScheme.primary,
                    size = 40.dp,
                    iconSize = 22.dp
                )
            }
        }
    }
}

@Composable
fun FriendsActivityCard(
    friends: List<ArenaFriendDoc>,
    leaderboardDocs: List<ArenaLeaderboardDoc>,
    blockedUids: Set<String>
) {
    val ext = FocentraThemeTokens.colors
    val byUid = leaderboardDocs.associateBy { it.userId }
    val visibleFriends = friends.filter { it.friendUid !in blockedUids }
    if (visibleFriends.isEmpty()) return

    FocentraCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                "Friends' Activity",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visibleFriends.take(5).forEach { friend ->
                val lb = byUid[friend.friendUid]
                val st = ArenaParticipantStatus.fromId(lb?.status ?: "OFFLINE")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(arenaAvatarColor(friend.avatarColorIndex.toInt())),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            friend.friendNickname.take(1).uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            friend.friendNickname,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (lb != null) {
                                "${TimeUtils.formatDurationMinutes(lb.weeklyMinutes.toInt())} this week • ${lb.streakDays}d streak"
                            } else "No synced sessions yet",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        text = st.label,
                        color = when (st) {
                            ArenaParticipantStatus.STUDYING -> MaterialTheme.colorScheme.primary
                            ArenaParticipantStatus.ON_BREAK -> ext.warning
                            ArenaParticipantStatus.COMPLETED -> ext.highlight
                            ArenaParticipantStatus.OFFLINE -> ext.textMuted
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun LeaderboardRowCard(
    entry: ArenaRankingSnapshot,
    isSelf: Boolean,
    onReport: (() -> Unit)? = null,
    onBlock: (() -> Unit)? = null
) {
    val ext = FocentraThemeTokens.colors
    val rankColor = when (entry.rank) {
        1 -> ext.warning
        2 -> Color(0xFFB0BEC5)
        3 -> Color(0xFFCD7F32)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    FocentraCard(elevated = isSelf || entry.rank <= 3, highlightedBorder = isSelf) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "#${entry.rank}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = rankColor,
                modifier = Modifier.width(34.dp)
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(arenaAvatarColor(entry.avatarColorIndex)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    entry.nickname.take(1).uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (isSelf) "${entry.nickname} (You)" else entry.nickname,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${TimeUtils.formatDurationMinutes(entry.metricMinutes)} • ${entry.streakDays}d streak • ${entry.goalsCompleted} goals",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${entry.score}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("pts", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
            }
            if (!isSelf && onReport != null && onBlock != null) {
                IconButton(onClick = onReport) {
                    Icon(
                        Icons.Default.Flag,
                        contentDescription = "Report ${entry.nickname}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onBlock) {
                    Icon(
                        Icons.Default.Block,
                        contentDescription = "Block ${entry.nickname}",
                        tint = ext.danger,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LocalDemoPreviewCard(
    onHide: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val demoParticipants = StudyArenaEngine.buildDemoPreviewParticipants()
    FocentraCard(highlightedBorder = false) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                text = "DEMO PREVIEW • NOT REAL USERS",
                icon = Icons.Default.Visibility,
                color = ext.warning
            )
            Text(
                "Hide",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onHide)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Sample Live Room Layout",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            "Sample preview only — not counted in real rooms or leaderboards.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            demoParticipants.forEach { (nick, subj, st) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "$nick • $subj",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    StatusPill(
                        text = st.label,
                        color = when (st) {
                            ArenaParticipantStatus.STUDYING -> MaterialTheme.colorScheme.primary
                            ArenaParticipantStatus.ON_BREAK -> ext.warning
                            else -> ext.highlight
                        }
                    )
                }
            }
        }
    }
}
