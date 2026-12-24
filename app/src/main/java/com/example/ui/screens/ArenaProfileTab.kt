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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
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
    onShareMilestone: (String, String) -> Unit
) {
    val context = LocalContext.current
    val ext = FocentraThemeTokens.colors
    var showEditDialog by remember { mutableStateOf(false) }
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
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = visibility.label,
                            icon = if (visibility == ProfileVisibility.DISCOVERABLE) Icons.Default.Public else Icons.Default.Lock
                        )
                        StatusPill(text = "Joined $joinedLabel", color = ext.textMuted)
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
            "Current Streak" to "${currentStreak}d",
            "Best Streak" to "${highestStreak}d",
            "Total Focus" to "${totalFocusMinutes / 60}h ${totalFocusMinutes % 60}m",
            "Sessions" to "$completedSessions",
            "This Week" to "${weeklyFocusMinutes}m",
            "Goals Met" to "$goalsCompleted",
            "Badges" to "$unlockedAchievementCount",
            "Consistency" to "$consistencyPct% ($activeDaysCount/84d)"
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { (label, value) ->
                        FocentraCard(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textMuted, maxLines = 1)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                value,
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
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
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(prog.def.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onBackground)
                                Text(
                                    if (prog.isUnlocked) "Unlocked" else "${prog.currentValue}/${prog.def.targetValue}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = if (prog.isUnlocked) MaterialTheme.colorScheme.primary else ext.textMuted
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
    }

    if (selectedBadge != null) {
        val badge = selectedBadge!!
        FocentraDialog(
            title = badge.def.title,
            onDismiss = { selectedBadge = null },
            confirmButton = { FocentraPrimaryButton(text = "Done", onClick = { selectedBadge = null }) }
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
private fun EditProfileDialog(
    profile: ArenaProfileDoc?,
    fallbackName: String,
    availableBadges: List<String>,
    onSave: (String, String, String, String, List<String>, List<String>, List<String>, String, Boolean, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var username by remember { mutableStateOf(profile?.username.orEmpty()) }
    var displayName by remember { mutableStateOf(profile?.displayName ?: fallbackName) }
    var avatarId by remember { mutableStateOf(profile?.avatarId ?: "leaf_emerald") }
    var bio by remember { mutableStateOf(profile?.bio.orEmpty()) }
    var interests by remember { mutableStateOf(profile?.interests ?: emptyList()) }
    var subjects by remember { mutableStateOf(profile?.subjects ?: emptyList()) }
    var pinned by remember { mutableStateOf(profile?.pinnedBadges ?: emptyList()) }
    var visibility by remember { mutableStateOf(profile?.visibility ?: "FRIENDS") }
    var shareStreak by remember { mutableStateOf(profile?.shareStreak ?: true) }
    var shareActivity by remember { mutableStateOf(profile?.shareActivity ?: true) }
    var shareInRankings by remember { mutableStateOf(profile?.shareInRankings ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val daysCooldown = ArenaSocialEngine.daysUntilUsernameChange(profile?.usernameChangedAtMillis ?: 0L)

    FocentraDialog(
        title = "Edit Arena Profile",
        onDismiss = onDismiss,
        confirmButton = {
            FocentraPrimaryButton(
                text = "Save Profile",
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
            )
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
    isAlreadyFriend: Boolean,
    onAddFriend: () -> Unit,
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArenaAvatarArt(avatarId = profile.avatarId, size = 56.dp, ringSelected = true)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("@${profile.username}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                if (profile.bio.isNotBlank()) {
                    Text(profile.bio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onReport) {
                Icon(Icons.Default.Flag, contentDescription = "Report profile", tint = ext.warning)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (profile.shareStreak) {
                FocentraCard(modifier = Modifier.weight(1f)) {
                    Text("Streak", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                    Text("${profile.currentStreak}d", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold))
                }
            }
            FocentraCard(modifier = Modifier.weight(1f)) {
                Text("Sessions", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                Text("${profile.completedSessions}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold))
            }
            FocentraCard(modifier = Modifier.weight(1f)) {
                Text("Badges", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                Text("${profile.unlockedAchievementCount}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold))
            }
        }
        if (profile.shareActivity && profile.activeDaysCsv.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            StudyActivityHeatmapCard(title = "Shared Consistency", days = parsedDays)
        }
        if (profile.interests.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                profile.interests.forEach { StatusPill(text = it) }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!isAlreadyFriend) {
            FocentraPrimaryButton(
                text = "Send Friend Request",
                icon = Icons.Default.PersonAdd,
                onClick = { onAddFriend(); onDismiss() },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            FocentraSecondaryButton(text = "Close", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $text", Toast.LENGTH_SHORT).show()
}
