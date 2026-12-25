package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.ArenaProfileDoc
import com.example.data.local.FocusSessionEntity
import com.example.domain.ArenaSocialConstants
import com.example.domain.ArenaSocialEngine
import com.example.domain.ProfileVisibility
import com.example.domain.RelationshipStatus
import com.example.domain.SocialAchievementProgress
import com.example.domain.StudyActivityDay
import com.example.domain.TimeUtils
import com.example.ui.components.ArenaAvatarArt
import com.example.ui.components.FocentraBottomSheet
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraHeroCard
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraTextField
import com.example.ui.components.SectionHeader
import com.example.ui.components.SocialBadgeIcon
import com.example.ui.components.StatusPill
import com.example.ui.components.StudyActivityHeatmapCard
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArenaProfileTab(
    profile: ArenaProfileDoc?,
    fallbackName: String,
    friendCode: String,
    friendsCount: Int,
    currentStreak: Int,
    highestStreak: Int,
    totalFocusMinutes: Int,
    completedSessions: Int,
    weeklyFocusMinutes: Int,
    goalsCompleted: Int,
    unlockedAchievementCount: Int,
    sessions: List<FocusSessionEntity>,
    socialAchievements: List<SocialAchievementProgress>,
    unlockedBadgeTitles: List<String>,
    onSaveProfile: (
        username: String, displayName: String, avatarId: String, bio: String,
        interests: List<String>, subjects: List<String>, pinnedBadges: List<String>,
        visibility: String, shareStreak: Boolean, shareActivity: Boolean, shareInRankings: Boolean
    ) -> Unit,
    onShareMilestone: (String, String) -> Unit,
    onDeleteProfile: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val ext = FocentraThemeTokens.colors
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var selectedBadge by remember { mutableStateOf<SocialAchievementProgress?>(null) }

    val heatmapDays = remember(sessions) { ArenaSocialEngine.buildStudyActivityHeatmap(sessions, days = 84) }
    val activeDaysCount = remember(heatmapDays) { heatmapDays.count { it.intensity > 0 } }
    val consistencyPct = remember(activeDaysCount) { ((activeDaysCount * 100) / 84).coerceIn(0, 100) }
    val displayName = profile?.displayName ?: fallbackName
    val username = profile?.username?.takeIf { it.isNotBlank() } ?: "setup_profile"
    val avatarId = profile?.avatarId ?: "leaf_emerald"
    val visibility = ProfileVisibility.fromKey(profile?.visibility ?: "FRIENDS")
    val joinedLabel = remember(profile?.joinedAtMillis) {
        if ((profile?.joinedAtMillis ?: 0L) > 0L) {
            java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.getDefault()).format(java.util.Date(profile!!.joinedAtMillis))
        } else "New Member"
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FocentraHeroCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                ArenaAvatarArt(avatarId = avatarId, size = 64.dp, ringSelected = true)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        displayName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "@$username",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusPill(
                            text = visibility.label,
                            icon = if (visibility == ProfileVisibility.DISCOVERABLE) Icons.Default.Public else Icons.Default.Lock
                        )
                        StatusPill(text = joinedLabel, color = ext.textMuted)
                    }
                }
                IconButton(
                    onClick = { showEditDialog = true },
                    modifier = Modifier.testTag("arena_edit_profile_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit profile", tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (!profile?.bio.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(profile!!.bio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.bgTop)
                    .border(1.dp, ext.cardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Friend Code", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                    Text(
                        friendCode,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { copyToClipboard(context, "Focentra Friend Code", friendCode) }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy friend code", tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (profile?.interests?.isNotEmpty() == true) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    profile.interests.forEach { tag ->
                        StatusPill(text = tag, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // 8 Real-Data Stat Cards
        SectionHeader(title = "Study Snapshot")
        val stats = listOf(
            Triple("Current Streak", "${currentStreak}d", "Active days"),
            Triple("Best Streak", "${highestStreak}d", "All-time"),
            Triple("Total Focus", "${totalFocusMinutes / 60}h ${totalFocusMinutes % 60}m", "Completed"),
            Triple("Sessions", "$completedSessions", "Logged"),
            Triple("This Week", "${weeklyFocusMinutes}m", "7-day total"),
            Triple("Goals Met", "$goalsCompleted", "Daily targets"),
            Triple("Badges", "$unlockedAchievementCount", "Unlocked"),
            Triple("Consistency", "$consistencyPct%", "$activeDaysCount/84 days")
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { (label, value, sub) ->
                        FocentraCard(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                value,
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Pinned Top-3 Achievements Showcase
        if (!profile?.pinnedBadges.isNullOrEmpty() || unlockedBadgeTitles.isNotEmpty()) {
            val pinned = profile?.pinnedBadges?.takeIf { it.isNotEmpty() } ?: unlockedBadgeTitles.take(3)
            SectionHeader(
                title = "Pinned Achievements",
                actionText = "Share",
                onAction = {
                    if (currentStreak >= 1) {
                        onShareMilestone("STREAK", "Currently on a $currentStreak-day focus streak in Focentra!")
                    } else if (completedSessions >= 1) {
                        onShareMilestone("DAILY_GOAL", "Completed $completedSessions focus sessions with Focentra!")
                    }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pinned.forEach { title ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(ext.amberHighlight.copy(alpha = 0.14f))
                            .border(1.dp, ext.amberHighlight.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = ext.amberHighlight, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }

        // 12-Week Study Consistency Heatmap
        StudyActivityHeatmapCard(days = heatmapDays)

        // 8 Social Achievements
        SectionHeader(title = "Arena Achievements")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            socialAchievements.forEach { prog ->
                val ratio = (prog.currentValue.toFloat() / prog.def.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
                FocentraCard(modifier = Modifier.fillMaxWidth().clickable { selectedBadge = prog }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SocialBadgeIcon(def = prog.def, unlocked = prog.isUnlocked, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    prog.def.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    if (prog.isUnlocked) "Unlocked" else "${prog.currentValue}/${prog.def.targetValue}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = if (prog.isUnlocked) MaterialTheme.colorScheme.primary else ext.textMuted,
                                    maxLines = 1
                                )
                            }
                            Text(prog.def.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!prog.isUnlocked) {
                                Spacer(Modifier.height(6.dp))
                                FocentraProgressBar(progress = ratio)
                            }
                        }
                    }
                }
            }
        }

        if (profile != null && onDeleteProfile != null) {
            FocentraCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Arena Data",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "Remove your public profile and username. Local study history stays on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textMuted
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("arena_delete_profile_button")
                    ) {
                        Text("Delete", color = ext.danger, maxLines = 1)
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && onDeleteProfile != null) {
        FocentraDialog(
            title = "Delete Arena profile?",
            onDismiss = { showDeleteConfirm = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteProfile()
                    }
                ) {
                    Text("Delete Profile", color = ext.danger, fontWeight = FontWeight.SemiBold)
                }
            }
        ) {
            Text(
                "This removes your Arena profile and frees your @username. Your local focus timer records, planner tasks, and streaks will not be deleted.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (selectedBadge != null) {
        val badge = selectedBadge!!
        FocentraDialog(
            title = badge.def.title,
            onDismiss = { selectedBadge = null },
            confirmButton = {
                Button(onClick = { selectedBadge = null }, shape = RoundedCornerShape(12.dp)) {
                    Text("Done", maxLines = 1)
                }
            }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SocialBadgeIcon(def = badge.def, unlocked = badge.isUnlocked, size = 56.dp)
                Column {
                    StatusPill(text = badge.def.tier.name.lowercase().replaceFirstChar { it.uppercase() }, color = ext.amberHighlight)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (badge.isUnlocked) "Unlocked" else "${badge.currentValue} / ${badge.def.targetValue} progress",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (badge.isUnlocked) MaterialTheme.colorScheme.primary else ext.textMuted
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(badge.def.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            profile = profile,
            fallbackName = fallbackName,
            availableBadges = unlockedBadgeTitles,
            onSave = { u, n, av, bio, interests, subjects, pinned, vis, sStreak, sAct, sRank ->
                onSaveProfile(u, n, av, bio, interests, subjects, pinned, vis, sStreak, sAct, sRank)
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProfileDialog(
    profile: ArenaProfileDoc?,
    fallbackName: String,
    availableBadges: List<String>,
    initialUsername: String = "",
    initialAvatarId: String = "leaf_emerald",
    initialBio: String = "",
    initialInterests: List<String> = emptyList(),
    initialSubjects: List<String> = emptyList(),
    initialPinned: List<String> = emptyList(),
    initialVisibility: String = "FRIENDS",
    initialShareStreak: Boolean = true,
    initialShareActivity: Boolean = true,
    initialShareInRankings: Boolean = true,
    onSave: (String, String, String, String, List<String>, List<String>, List<String>, String, Boolean, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var username by remember { mutableStateOf(profile?.username?.takeIf { it.isNotBlank() } ?: initialUsername) }
    var displayName by remember { mutableStateOf(profile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName) }
    var avatarId by remember { mutableStateOf(profile?.avatarId?.takeIf { it.isNotBlank() } ?: initialAvatarId) }
    var bio by remember { mutableStateOf(profile?.bio?.takeIf { it.isNotBlank() } ?: initialBio) }
    var interests by remember { mutableStateOf(profile?.interests?.takeIf { it.isNotEmpty() } ?: initialInterests) }
    var subjects by remember { mutableStateOf(profile?.subjects?.takeIf { it.isNotEmpty() } ?: initialSubjects) }
    var pinned by remember { mutableStateOf(profile?.pinnedBadges?.takeIf { it.isNotEmpty() } ?: initialPinned) }
    var visibility by remember { mutableStateOf(profile?.visibility?.takeIf { it.isNotBlank() } ?: initialVisibility) }
    var shareStreak by remember { mutableStateOf(profile?.shareStreak ?: initialShareStreak) }
    var shareActivity by remember { mutableStateOf(profile?.shareActivity ?: initialShareActivity) }
    var shareInRankings by remember { mutableStateOf(profile?.shareInRankings ?: initialShareInRankings) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val daysCooldown = ArenaSocialEngine.daysUntilUsernameChange(profile?.usernameChangedAtMillis ?: 0L)

    FocentraDialog(
        title = "Edit Arena Profile",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    val check = ArenaSocialEngine.validateUsername(username)
                    if (!check.isValid) {
                        errorMsg = check.error
                    } else {
                        onSave(
                            check.normalized, displayName, avatarId, bio,
                            interests, subjects, pinned, visibility,
                            shareStreak, shareActivity, shareInRankings
                        )
                    }
                },
                modifier = Modifier.testTag("arena_save_profile_button")
            ) {
                Text("Save Profile", maxLines = 1)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Text("Avatar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArenaSocialConstants.AVATARS.forEach { av ->
                Box(modifier = Modifier.clickable { avatarId = av.id }.padding(2.dp)) {
                    ArenaAvatarArt(avatarId = av.id, size = 44.dp, ringSelected = avatarId == av.id)
                }
            }
        }
        FocentraTextField(value = displayName, onValueChange = { if (it.length <= 28) displayName = it }, label = "Display name")
        FocentraTextField(
            value = username,
            onValueChange = { if (it.length <= 20) { username = it.lowercase(); errorMsg = null } },
            label = "Username (3-20 chars)",
            placeholder = "e.g. aarav_studies"
        )
        if (daysCooldown > 0 && profile?.username?.isNotBlank() == true) {
            Text("Username can be changed again in $daysCooldown day(s).", style = MaterialTheme.typography.labelSmall, color = FocentraThemeTokens.colors.textMuted)
        }
        if (errorMsg != null) {
            Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = FocentraThemeTokens.colors.danger)
        }
        FocentraTextField(
            value = bio,
            onValueChange = { if (it.length <= ArenaSocialConstants.MAX_BIO_LENGTH) bio = it },
            label = "Short bio (${bio.length}/160)",
            singleLine = false
        )
        Text("Study interests (up to 6)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ArenaSocialConstants.STUDY_INTERESTS.forEach { item ->
                val sel = item in interests
                FocentraChip(label = item, selected = sel, onClick = {
                    interests = if (sel) interests - item else if (interests.size < 6) interests + item else interests
                })
            }
        }
        Text("Preferred subjects (up to 6)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Mathematics", "Physics", "Chemistry", "Biology", "English", "Computer Science", "History", "Economics", "General").forEach { item ->
                val sel = item in subjects
                FocentraChip(label = item, selected = sel, onClick = {
                    subjects = if (sel) subjects - item else if (subjects.size < 6) subjects + item else subjects
                })
            }
        }
        if (availableBadges.isNotEmpty()) {
            Text("Pin up to 3 achievements", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                availableBadges.take(12).forEach { badge ->
                    val sel = badge in pinned
                    FocentraChip(label = badge, selected = sel, onClick = {
                        pinned = if (sel) pinned - badge else if (pinned.size < 3) pinned + badge else pinned
                    })
                }
            }
        }
        Text("Profile visibility", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ProfileVisibility.entries.forEach { v ->
                FocentraChip(label = v.label, selected = visibility == v.key, onClick = { visibility = v.key })
            }
        }
        PrivacySwitch("Share streak with friends", shareStreak) { shareStreak = it }
        PrivacySwitch("Share activity milestones", shareActivity) { shareActivity = it }
        PrivacySwitch("Appear in rankings", shareInRankings) { shareInRankings = it }
    }
}

@Composable
private fun PrivacySwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ViewFriendProfileSheet(
    profile: ArenaProfileDoc,
    relationshipStatus: RelationshipStatus = RelationshipStatus.NOT_FRIENDS,
    onAddFriend: () -> Unit,
    onAcceptRequest: (() -> Unit)? = null,
    onDeclineRequest: (() -> Unit)? = null,
    onCancelRequest: (() -> Unit)? = null,
    onMessage: (() -> Unit)? = null,
    onChallenge: (() -> Unit)? = null,
    onInviteToRoom: (() -> Unit)? = null,
    onRemoveFriend: (() -> Unit)? = null,
    onReport: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val parsedDays = remember(profile.activeDaysCsv) {
        val map = ArenaSocialEngine.parseActiveDaysCsv(profile.activeDaysCsv)
        ArenaSocialEngine.buildStudyActivityHeatmap(emptyList(), days = 84).map { d ->
            val lvl = map[d.dayKey] ?: 0
            StudyActivityDay(d.dayKey, 0, lvl)
        }
    }

    FocentraBottomSheet(title = profile.displayName, onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            ArenaAvatarArt(avatarId = profile.avatarId, size = 56.dp, ringSelected = true)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (profile.username.isNotBlank()) {
                    Text(
                        "@${profile.username}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (profile.bio.isNotBlank()) {
                    Text(profile.bio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(text = "${profile.friendCount} friends", color = ext.textMuted)
                    if (relationshipStatus == RelationshipStatus.FRIENDS) {
                        StatusPill(text = "Friends", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (relationshipStatus != RelationshipStatus.SELF) {
                IconButton(onClick = onReport) {
                    Icon(Icons.Default.Flag, contentDescription = "Report profile", tint = ext.warning)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (profile.shareStreak) {
                FocentraCard(modifier = Modifier.weight(1f)) {
                    Text("Streak", style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1)
                    Text("${profile.currentStreak}d", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text("Best ${profile.highestStreak}d", style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1)
                }
            }
            if (profile.shareActivity) {
                FocentraCard(modifier = Modifier.weight(1f)) {
                    Text("Focus", style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1)
                    val hrs = profile.totalFocusMinutes / 60
                    val mins = profile.totalFocusMinutes % 60
                    Text(if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text("${profile.completedSessions} sess", style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1)
                }
            }
            FocentraCard(modifier = Modifier.weight(1f)) {
                Text("Badges", style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1)
                Text("${profile.unlockedAchievementCount}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold), maxLines = 1)
                Text("Unlocked", style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1)
            }
        }
        if (profile.shareActivity && profile.activeDaysCsv.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            StudyActivityHeatmapCard(title = "Shared Consistency", days = parsedDays)
        }
        if (profile.pinnedBadges.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                profile.pinnedBadges.take(3).forEach { badge ->
                    StatusPill(text = badge, icon = Icons.Default.Star, color = ext.amberHighlight)
                }
            }
        }
        if (profile.interests.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                profile.interests.forEach { StatusPill(text = it) }
            }
        }
        Spacer(Modifier.height(14.dp))
        when (relationshipStatus) {
            RelationshipStatus.FRIENDS -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onMessage != null) {
                        Button(
                            onClick = { onDismiss(); onMessage() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Message", maxLines = 1)
                        }
                    }
                    if (onChallenge != null) {
                        Button(
                            onClick = { onDismiss(); onChallenge() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Challenge", maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onInviteToRoom != null) {
                        TextButton(onClick = { onDismiss(); onInviteToRoom() }) {
                            Icon(Icons.Default.MeetingRoom, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Invite to Room", maxLines = 1)
                        }
                    }
                    if (onRemoveFriend != null) {
                        TextButton(onClick = { onDismiss(); onRemoveFriend() }) {
                            Icon(Icons.Default.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.danger)
                            Spacer(Modifier.width(4.dp))
                            Text("Remove Friend", color = ext.danger, maxLines = 1)
                        }
                    }
                }
            }
            RelationshipStatus.INCOMING_REQUEST -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onDismiss(); onAcceptRequest?.invoke() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Accept", maxLines = 1)
                    }
                    TextButton(
                        onClick = { onDismiss(); onDeclineRequest?.invoke() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.danger)
                        Spacer(Modifier.width(4.dp))
                        Text("Decline", color = ext.danger, maxLines = 1)
                    }
                }
            }
            RelationshipStatus.REQUEST_SENT -> {
                FocentraSecondaryButton(
                    text = "Cancel Sent Request",
                    onClick = { onDismiss(); onCancelRequest?.invoke() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            RelationshipStatus.BLOCKED -> {
                StatusPill(text = "Blocked", color = ext.danger)
            }
            RelationshipStatus.SELF -> {
                FocentraSecondaryButton(text = "Close", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            }
            RelationshipStatus.NOT_FRIENDS -> {
                FocentraPrimaryButton(
                    text = "Add Friend",
                    icon = Icons.Default.PersonAdd,
                    onClick = { onAddFriend(); onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $text", Toast.LENGTH_SHORT).show()
}
