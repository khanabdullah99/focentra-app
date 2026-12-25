package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.cloud.ArenaNotificationDoc
import com.example.domain.ArenaReportReason
import com.example.domain.ArenaSocialConstants
import com.example.domain.ArenaSocialEngine
import com.example.domain.SocialReportContentType
import com.example.domain.StudyActivityDay
import com.example.ui.SocialNotificationPrefs
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FocentraThemeTokens

/**
 * Compact inline action button for Arena rows and headers.
 * Never forces fillMaxWidth() so sibling text fields and titles retain proper width.
 */
@Composable
fun ArenaCompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = FocentraThemeTokens.colors.ringTrack,
            disabledContentColor = FocentraThemeTokens.colors.textMuted
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Zero-double-padding segmented tab bar designed specifically for Arena sub-screens
 * that already live inside the 16.dp horizontal contentPadding of Arena's LazyColumn.
 */
@Composable
fun ArenaSubTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ext.card,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                val bgColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "subtab_bg_$idx"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "subtab_border_$idx"
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "subtab_text_$idx"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CommunityRulesDialog(
    alreadyAccepted: Boolean,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    onManageBlocked: (() -> Unit)? = null
) {
    val ext = FocentraThemeTokens.colors
    FocentraDialog(
        title = "Focentra Arena Rules",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onAccept(); onDismiss() },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("arena_rules_accept_button")
            ) {
                Text(if (alreadyAccepted) "Got It" else "Agree & Continue", maxLines = 1)
            }
        },
        dismissButton = if (onManageBlocked != null) {
            { TextButton(onClick = { onDismiss(); onManageBlocked() }) { Text("Blocked Users") } }
        } else if (!alreadyAccepted) {
            { TextButton(onClick = onDismiss) { Text("Close") } }
        } else null
    ) {
        Text(
            "Focentra Arena is a respectful, student-focused space. Please follow these community guidelines:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        ArenaSocialConstants.COMMUNITY_RULES.forEach { rule ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ext.bgTop)
                    .padding(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp).padding(top = 2.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(rule, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Never share phone numbers, emails, addresses, or passwords. Direct chats are friend-only text messages with local safety filters.",
            style = MaterialTheme.typography.labelSmall,
            color = ext.textMuted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SocialReportDialog(
    targetLabel: String,
    initialType: SocialReportContentType,
    onSubmit: (SocialReportContentType, ArenaReportReason, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(initialType) }
    var selectedReason by remember { mutableStateOf(ArenaReportReason.HARASSMENT) }
    var note by remember { mutableStateOf("") }

    FocentraDialog(
        title = "Report $targetLabel",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedType, selectedReason, note.ifBlank { null }); onDismiss() },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("social_report_submit_button")
            ) {
                Text("Submit Report", maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        Text("What are you reporting?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SocialReportContentType.entries.forEach { t ->
                FocentraChip(label = t.label, selected = selectedType == t, onClick = { selectedType = t })
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Reason", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ArenaReportReason.entries.forEach { r ->
                FocentraChip(label = r.label, selected = selectedReason == r, onClick = { selectedReason = r })
            }
        }
        Spacer(Modifier.height(6.dp))
        FocentraTextField(
            value = note,
            onValueChange = { if (it.length <= 300) note = it },
            label = "Optional details",
            placeholder = "Describe what happened",
            singleLine = false
        )
        Text(
            "Reports are sent privately to authorized moderators and are never shared with the reported student.",
            style = MaterialTheme.typography.labelSmall,
            color = FocentraThemeTokens.colors.textMuted
        )
    }
}

@Composable
fun ArenaNotificationSheet(
    notifications: List<ArenaNotificationDoc>,
    prefs: SocialNotificationPrefs,
    onUpdatePrefs: (SocialNotificationPrefs) -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    var showSettings by remember { mutableStateOf(false) }

    FocentraBottomSheet(title = "Arena Updates", onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocentraChip(label = "Inbox", selected = !showSettings, onClick = { showSettings = false })
                FocentraChip(label = "Preferences", selected = showSettings, onClick = { showSettings = true })
            }
            if (!showSettings && notifications.any { !it.read }) {
                TextButton(onClick = onMarkAllRead, modifier = Modifier.testTag("arena_mark_all_read")) {
                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Mark read")
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "In-app updates sync when Focentra is open. Background push notifications are not enabled on this plan.",
            style = MaterialTheme.typography.labelSmall,
            color = ext.textMuted
        )
        Spacer(Modifier.height(10.dp))

        if (showSettings) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NotifToggleRow("Friend requests & accepts", prefs.notifyFriends) { onUpdatePrefs(prefs.copy(notifyFriends = it)) }
                NotifToggleRow("Friend messages", prefs.notifyMessages) { onUpdatePrefs(prefs.copy(notifyMessages = it)) }
                NotifToggleRow("Challenge updates", prefs.notifyChallenges) { onUpdatePrefs(prefs.copy(notifyChallenges = it)) }
                NotifToggleRow("Study rooms & communities", prefs.notifyRooms) { onUpdatePrefs(prefs.copy(notifyRooms = it)) }
                NotifToggleRow("Milestones & achievements", prefs.notifyAchievements) { onUpdatePrefs(prefs.copy(notifyAchievements = it)) }
                HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 4.dp))
                NotifToggleRow("Hide message previews", prefs.hidePreview) { onUpdatePrefs(prefs.copy(hidePreview = it)) }
            }
        } else if (notifications.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Notifications,
                title = "All caught up",
                description = "Friend requests, messages, and challenge invites will appear here."
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                notifications.forEach { n ->
                    val ts = n.createdAt?.toDate()?.time ?: 0L
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (n.read) ext.bgTop else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                            .border(1.dp, if (n.read) ext.cardBorder else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .clickable { if (!n.read) onMarkRead(n.id) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (n.read) Icons.Default.CheckCircle else Icons.Default.Notifications,
                            contentDescription = null,
                            tint = if (n.read) ext.textMuted else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (prefs.hidePreview && n.eventType == "MESSAGE") "New message from a friend." else n.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (ts > 0L) {
                            Spacer(Modifier.width(6.dp))
                            Text(ArenaSocialEngine.formatRelativeTime(ts), style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NotifToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/**
 * 12-week forest-green study consistency heatmap backed by real local sessions or shared activeDaysCsv.
 */
@Composable
fun StudyActivityHeatmapCard(
    title: String = "12-Week Study Consistency",
    days: List<StudyActivityDay>,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    val primary = MaterialTheme.colorScheme.primary
    val activeDaysCount = days.count { it.intensity > 0 }
    val weeks = remember(days) { days.chunked(7) }

    FocentraCard(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
            Text("$activeDaysCount active days", style = MaterialTheme.typography.labelSmall, color = primary)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            weeks.forEach { week ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    week.forEach { day ->
                        val color = when (day.intensity) {
                            0 -> ext.cardBorder.copy(alpha = 0.35f)
                            1 -> primary.copy(alpha = 0.28f)
                            2 -> primary.copy(alpha = 0.52f)
                            3 -> primary.copy(alpha = 0.78f)
                            else -> primary
                        }
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(color)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Less", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
            listOf(0.2f, 0.3f, 0.55f, 0.8f, 1f).forEachIndexed { idx, alpha ->
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (idx == 0) ext.cardBorder.copy(alpha = 0.35f) else primary.copy(alpha = alpha))
                )
            }
            Text("More", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
        }
    }
}
