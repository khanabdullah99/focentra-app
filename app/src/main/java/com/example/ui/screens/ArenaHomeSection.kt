package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.ArenaActivityDoc
import com.example.data.cloud.ArenaChallengeDoc
import com.example.data.cloud.ArenaGroupDoc
import com.example.domain.ArenaSocialEngine
import com.example.domain.ChallengeType
import com.example.domain.SocialReaction
import com.example.ui.components.ArenaAvatarArt
import com.example.ui.components.ArenaGroupAvatarArt
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraHeroCard
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar

@Composable
fun ArenaActivityFeedSection(
    currentUserId: String,
    displayName: String,
    avatarId: String,
    weeklyMinutes: Int,
    friendsCount: Int,
    liveRoomsCount: Int,
    pendingRequestsCount: Int,
    challengeInvitesCount: Int,
    suggestedGroups: List<ArenaGroupDoc>,
    activities: List<ArenaActivityDoc>,
    activeChallenges: List<ArenaChallengeDoc>,
    canShareMilestone: Boolean,
    onShareMilestone: () -> Unit,
    onReact: (ArenaActivityDoc, SocialReaction) -> Unit,
    onOpenFriends: () -> Unit,
    onOpenChallenges: () -> Unit,
    onOpenGroup: (ArenaGroupDoc) -> Unit,
    onJoinGroup: (ArenaGroupDoc) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Greeting & Weekly Community Summary
        FocentraHeroCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                ArenaAvatarArt(avatarId = avatarId, size = 48.dp, ringSelected = true)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "$greeting, $displayName",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Connect, focus, and grow together.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeMiniStat("Week Focus", "${weeklyMinutes}m", Modifier.weight(1f))
                HomeMiniStat("Friends", "$friendsCount", Modifier.weight(1f))
                HomeMiniStat("Challenges", "${activeChallenges.size}", Modifier.weight(1f))
                HomeMiniStat("Live Rooms", "$liveRoomsCount", Modifier.weight(1f))
            }
            if (pendingRequestsCount > 0 || challengeInvitesCount > 0) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pendingRequestsCount > 0) {
                        StatusPill(
                            text = "$pendingRequestsCount friend request(s)",
                            icon = Icons.Default.Notifications,
                            color = ext.amberHighlight,
                            modifier = Modifier.clickable { onOpenFriends() }
                        )
                    }
                    if (challengeInvitesCount > 0) {
                        StatusPill(
                            text = "$challengeInvitesCount challenge invite(s)",
                            icon = Icons.Default.Notifications,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onOpenChallenges() }
                        )
                    }
                }
            }
        }

        // Active Challenges preview
        if (activeChallenges.isNotEmpty()) {
            SectionHeader(title = "Active Challenges", actionText = "See all", onAction = onOpenChallenges)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                activeChallenges.take(5).forEach { c ->
                    val prog = (c.participantProgress[currentUserId] ?: 0L).toInt()
                    val ratio = (prog.toFloat() / c.targetValue.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    val type = ChallengeType.fromKey(c.challengeType)
                    val daysLeft = ((c.endAtMillis - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L)
                    FocentraCard(modifier = Modifier.width(220.dp).clickable { onOpenChallenges() }) {
                        Text(c.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${daysLeft}d left", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        Spacer(Modifier.height(6.dp))
                        FocentraProgressBar(progress = ratio)
                        Spacer(Modifier.height(4.dp))
                        Text("$prog / ${c.targetValue} ${type.unitLabel}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Suggested Study Groups
        if (suggestedGroups.isNotEmpty()) {
            SectionHeader(title = "Suggested Communities", actionText = "Explore", onAction = onOpenChallenges)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                suggestedGroups.take(6).forEach { g ->
                    val isMember = currentUserId in g.memberUids
                    FocentraCard(
                        modifier = Modifier
                            .width(210.dp)
                            .clickable { if (isMember) onOpenGroup(g) else onJoinGroup(g) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArenaGroupAvatarArt(avatarKey = g.avatarKey, size = 36.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(g.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${g.memberCount} members", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        StatusPill(
                            text = if (isMember) "Joined" else g.category,
                            icon = Icons.Default.Groups,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Community Milestones Feed
        SectionHeader(
            title = "Community Activity",
            actionText = if (canShareMilestone) "Share" else null,
            onAction = if (canShareMilestone) onShareMilestone else null
        )

        if (activities.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.AutoAwesome,
                title = "No milestones shared yet",
                description = "Celebrate real streaks, daily goals, and challenge finishes with your study circle.",
                ctaText = if (canShareMilestone) "Share Today's Progress" else null,
                onCta = if (canShareMilestone) onShareMilestone else null
            )
        } else {
            activities.take(15).forEach { act ->
                val ts = act.createdAt?.toDate()?.time ?: 0L
                val myReaction = act.reactedBy[currentUserId]
                FocentraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArenaAvatarArt(avatarId = act.actorAvatarId, size = 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(act.actorName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
                            Text(
                                if (ts > 0L) ArenaSocialEngine.formatRelativeTime(ts) else "Recent",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textMuted
                            )
                        }
                        StatusPill(
                            text = act.activityType.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() },
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(act.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SocialReaction.entries.forEach { rx ->
                            val count = act.reactionCounts[rx.key] ?: 0L
                            val selected = myReaction == rx.key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else ext.bgTop)
                                    .clickable { onReact(act, rx) }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    if (count > 0L) "${rx.emoji} $count" else rx.emoji,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    val ext = FocentraThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ext.bgTop)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = ext.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
