package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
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

@OptIn(ExperimentalLayoutApi::class)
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
    onOpenFindFriends: () -> Unit = onOpenFriends,
    onOpenMessages: () -> Unit = {},
    onOpenChallenges: () -> Unit,
    onOpenNewChallenge: () -> Unit = onOpenChallenges,
    onOpenCommunities: () -> Unit = onOpenChallenges,
    onOpenProfile: () -> Unit = {},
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenProfile() }
                    .testTag("arena_home_profile_row")
            ) {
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.bgTop.copy(alpha = 0.62f))
                    .border(1.dp, ext.cardBorder, RoundedCornerShape(14.dp))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeMiniStat("Focus", "${weeklyMinutes}m", Modifier.weight(1f), onClick = onOpenProfile)
                HomeStatDivider()
                HomeMiniStat("Friends", "$friendsCount", Modifier.weight(1f), onClick = onOpenFriends)
                HomeStatDivider()
                HomeMiniStat("Active", "${activeChallenges.size}", Modifier.weight(1f), onClick = onOpenChallenges)
                HomeStatDivider()
                HomeMiniStat("Rooms", "$liveRoomsCount", Modifier.weight(1f), onClick = null)
            }
            if (pendingRequestsCount > 0 || challengeInvitesCount > 0) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (pendingRequestsCount > 0) {
                        StatusPill(
                            text = "$pendingRequestsCount request(s)",
                            icon = Icons.Default.Notifications,
                            color = ext.amberHighlight,
                            modifier = Modifier.clickable { onOpenFriends() }
                        )
                    }
                    if (challengeInvitesCount > 0) {
                        StatusPill(
                            text = "$challengeInvitesCount invite(s)",
                            icon = Icons.Default.Notifications,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onOpenChallenges() }
                        )
                    }
                }
            }
        }

        // Quick Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArenaQuickActionTile(
                label = "Find",
                icon = Icons.Default.PersonAdd,
                onClick = onOpenFindFriends,
                modifier = Modifier.weight(1f).testTag("arena_quick_find_friends")
            )
            ArenaQuickActionTile(
                label = "Friends",
                icon = Icons.Default.Group,
                onClick = onOpenFriends,
                modifier = Modifier.weight(1f).testTag("arena_quick_my_friends")
            )
            ArenaQuickActionTile(
                label = "Messages",
                icon = Icons.Default.ChatBubbleOutline,
                onClick = onOpenMessages,
                modifier = Modifier.weight(1f).testTag("arena_quick_messages")
            )
            ArenaQuickActionTile(
                label = "Challenge",
                icon = Icons.Default.AddCircleOutline,
                onClick = onOpenNewChallenge,
                modifier = Modifier.weight(1f).testTag("arena_quick_new_challenge")
            )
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
                        Spacer(Modifier.height(8.dp))
                        FocentraProgressBar(progress = ratio)
                        Spacer(Modifier.height(5.dp))
                        Text("$prog / ${c.targetValue} ${type.unitLabel}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    }
                }
            }
        }

        // Suggested Study Groups
        if (suggestedGroups.isNotEmpty()) {
            SectionHeader(title = "Suggested Communities", actionText = "Explore", onAction = onOpenCommunities)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                suggestedGroups.take(6).forEach { g ->
                    val isMember = currentUserId in g.memberUids
                    FocentraCard(
                        modifier = Modifier
                            .width(214.dp)
                            .clickable { if (isMember) onOpenGroup(g) else onJoinGroup(g) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArenaGroupAvatarArt(avatarKey = g.avatarKey, size = 38.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(g.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${g.memberCount} members", style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArenaAvatarArt(avatarId = act.actorAvatarId, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                act.actorName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SocialReaction.entries.forEach { rx ->
                            val count = act.reactionCounts[rx.key] ?: 0L
                            val selected = myReaction == rx.key
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else ext.bgTop)
                                    .border(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else ext.cardBorder, RoundedCornerShape(10.dp))
                                    .clickable { onReact(act, rx) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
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
private fun HomeStatDivider() {
    val ext = FocentraThemeTokens.colors
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(ext.divider)
    )
}

@Composable
private fun HomeMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val ext = FocentraThemeTokens.colors
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .let { if (onClick != null) it.clickable { onClick() } else it }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = ext.textMuted,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ArenaQuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(ext.card)
            .border(1.dp, ext.cardBorder, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

