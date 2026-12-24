package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ArenaReportReason
import com.example.domain.StudyArenaConstants
import com.example.domain.StudyArenaEngine
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateArenaRoomDialog(
    defaultSubject: String,
    isSignedIn: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, category: String, subject: String, durationMinutes: Int, isPrivate: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(StudyArenaConstants.ROOM_CATEGORIES.first()) }
    var subject by remember {
        mutableStateOf(
            defaultSubject.takeIf { it in StudyArenaConstants.ALLOWED_SUBJECTS } ?: "General"
        )
    }
    var duration by remember { mutableStateOf("50") }
    var isPrivate by remember { mutableStateOf(false) }

    FocentraDialog(
        title = if (isSignedIn) "Create Room" else "Create Solo Room",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = name.trim().length >= 2 && (duration.toIntOrNull() ?: 0) in 15..180,
                onClick = {
                    onCreate(
                        name.trim(),
                        category,
                        subject,
                        (duration.toIntOrNull() ?: 50).coerceIn(15, 180),
                        isPrivate
                    )
                },
                modifier = Modifier.testTag("arena_confirm_create_room")
            ) {
                Text("Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        FocentraTextField(
            value = name,
            onValueChange = { if (it.length <= 60) name = it },
            label = "Room name (e.g. JEE Morning Sprint)"
        )
        Text(
            "Room Category",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StudyArenaConstants.ROOM_CATEGORIES.forEach { cat ->
                FocentraChip(
                    label = cat,
                    selected = category == cat,
                    onClick = { category = cat }
                )
            }
        }
        Text(
            "Subject",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StudyArenaConstants.ALLOWED_SUBJECTS.forEach { subj ->
                FocentraChip(
                    label = subj,
                    selected = subject == subj,
                    onClick = { subject = subj }
                )
            }
        }
        Text(
            "Session duration (minutes)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(25, 45, 50, 60, 90, 120).forEach { mins ->
                FocentraChip(
                    label = "${mins}m",
                    selected = duration == mins.toString(),
                    onClick = { duration = mins.toString() }
                )
            }
        }
        FocentraTextField(
            value = duration,
            onValueChange = { duration = it.filter(Char::isDigit).take(3) },
            label = "Custom duration (15–180 min)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { isPrivate = !isPrivate }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = isPrivate, onCheckedChange = { isPrivate = it })
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    "Private room",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "Join with a 6-character code.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JoinByInviteCodeDialog(
    defaultSubject: String,
    onDismiss: () -> Unit,
    onJoin: (code: String, subject: String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var subject by remember {
        mutableStateOf(defaultSubject.takeIf { it in StudyArenaConstants.ALLOWED_SUBJECTS } ?: "General")
    }
    val normalized = remember(code) { StudyArenaEngine.normalizeCode(code) }

    FocentraDialog(
        title = "Join Private Room",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = StudyArenaEngine.isValidCode(normalized),
                onClick = { onJoin(normalized, subject) },
                modifier = Modifier.testTag("arena_confirm_join_code")
            ) {
                Text("Join Room")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Text(
            "Enter the 6-character invite code.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FocentraTextField(
            value = normalized,
            onValueChange = { code = StudyArenaEngine.normalizeCode(it) },
            label = "Invite code (e.g. K7M4P9)",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
        )
        Text(
            "Your focus subject",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StudyArenaConstants.ALLOWED_SUBJECTS.take(6).forEach { subj ->
                FocentraChip(label = subj, selected = subject == subj, onClick = { subject = subj })
            }
        }
    }
}

@Composable
fun AddFriendCodeDialog(
    myFriendCode: String,
    onDismiss: () -> Unit,
    onAdd: (code: String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    val normalized = remember(code) { StudyArenaEngine.normalizeCode(code) }
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    FocentraDialog(
        title = "Add Study Friend",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = StudyArenaEngine.isValidCode(normalized),
                onClick = { onAdd(normalized) },
                modifier = Modifier.testTag("arena_confirm_add_friend")
            ) {
                Text("Add Friend")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    ) {
        FocentraCard(elevated = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Your Friend Code",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        myFriendCode,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = {
                    clipboard.setText(AnnotatedString(myFriendCode))
                    copied = true
                }) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Copy friend code",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (copied) {
                Text(
                    "Copied to clipboard",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        FocentraTextField(
            value = normalized,
            onValueChange = { code = StudyArenaEngine.normalizeCode(it) },
            label = "Friend's 6-character code",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
        )
        Text(
            "No phone number or email shared.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportParticipantDialog(
    targetNickname: String,
    onDismiss: () -> Unit,
    onSubmit: (reason: ArenaReportReason, note: String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(ArenaReportReason.DISRUPTIVE_BEHAVIOR) }
    var note by remember { mutableStateOf("") }

    FocentraDialog(
        title = "Report $targetNickname",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, note) },
                modifier = Modifier.testTag("arena_confirm_report")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        Text(
            "Reports are private and only visible to you and safety reviewers.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArenaReportReason.entries.forEach { reason ->
                FocentraChip(
                    label = reason.label,
                    selected = selectedReason == reason,
                    onClick = { selectedReason = reason }
                )
            }
        }
        FocentraTextField(
            value = note,
            onValueChange = { if (it.length <= 300) note = it },
            label = "Optional details (max 300 chars)"
        )
    }
}

@Composable
fun ArenaSafetySettingsDialog(
    blockedUids: List<String>,
    onUnblock: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraDialog(
        title = "Safety & Privacy",
        onDismiss = onDismiss,
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.testTag("arena_close_safety")) {
                Text("Done")
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(
                "Student Safety Protections Active",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SafetyBullet("Nickname-only identity — no mandatory real names, school names, or location.")
            SafetyBullet("Direct messages disabled by default.")
            SafetyBullet("Preset encouragement reactions only — no free-text chat rooms.")
            SafetyBullet("No camera or microphone required.")
            SafetyBullet("Hosts can remove or ban disruptive participants.")
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = ext.warning, modifier = Modifier.size(16.dp))
            StatusPill(text = "Direct Messages: OFF", color = ext.warning)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(
                "Blocked Users (${blockedUids.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (blockedUids.isEmpty()) {
            Text(
                "No blocked participants.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            blockedUids.forEachIndexed { idx, blockedUid ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Blocked student #${idx + 1} (${blockedUid.take(6)}…)",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onUnblock(blockedUid) }) {
                        Text("Unblock")
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyBullet(text: String) {
    Text(
        "• $text",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
