package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.cloud.ArenaCloudRepository
import com.example.services.PermissionHelper
import com.example.ui.FocentraViewModel
import com.example.ui.auth.signOutFromArena
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraSwitch
import com.example.ui.components.FocentraTextField
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val exported by vm.exportedJson.collectAsStateWithLifecycle()
    var nicknameInput by remember(prefs.nickname) { mutableStateOf(prefs.nickname) }
    var nicknameSavedMessage by remember { mutableStateOf<String?>(null) }
    var showWipeConfirm by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showDeleteCloudConfirm by remember { mutableStateOf(false) }
    var cloudActionBusy by remember { mutableStateOf(false) }
    var cloudUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }
    val ext = FocentraThemeTokens.colors

    val saveJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = exported
        if (uri != null && json != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
            Toast.makeText(
                context,
                if (ok) "Backup saved (${json.length} bytes)" else "Could not write backup file",
                Toast.LENGTH_SHORT
            ).show()
            if (ok) vm.clearExportedJson()
        }
    }

    exported?.let { json ->
        FocentraDialog(
            title = "Export Backup",
            onDismiss = { vm.clearExportedJson() },
            confirmButton = {
                Button(onClick = { saveJsonLauncher.launch("focentra-backup.json") }) {
                    Text("Save File")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "Focentra Backup")
                            putExtra(Intent.EXTRA_TEXT, json)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Share Focentra Backup"))
                        }
                    }) { Text("Share") }
                    TextButton(onClick = { vm.clearExportedJson() }) { Text("Close") }
                }
            }
        ) {
            Text(
                if (json.length > 3500) {
                    "Preview shortened. Tap Save File for the full backup."
                } else {
                    "Backup ready (${json.length / 1024 + 1} KB)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.bgTop)
                    .border(1.dp, ext.cardBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Text(
                    json.take(3500),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        }
    }

    if (showClearHistoryConfirm) {
        FocentraDialog(
            title = "Clear Study History?",
            onDismiss = { showClearHistoryConfirm = false },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger),
                    onClick = {
                        vm.clearStudyHistory()
                        showClearHistoryConfirm = false
                        Toast.makeText(context, "Focus history cleared", Toast.LENGTH_SHORT).show()
                    }
                ) { Text("Clear History") }
            },
            dismissButton = { TextButton(onClick = { showClearHistoryConfirm = false }) { Text("Cancel") } }
        ) {
            Text(
                "Removes recorded focus sessions and resets XP to 0. Your subjects, tasks, and timetable remain.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showWipeConfirm) {
        FocentraDialog(
            title = "Delete All Local Data?",
            onDismiss = { showWipeConfirm = false },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger),
                    onClick = {
                        vm.resetAllData()
                        showWipeConfirm = false
                        Toast.makeText(context, "Local data reset", Toast.LENGTH_SHORT).show()
                    }
                ) { Text("Delete Everything") }
            },
            dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text("Cancel") } }
        ) {
            Text(
                "Deletes all subjects, chapters, tasks, sessions, rooms, and resets onboarding. This cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showDeleteCloudConfirm) {
        FocentraDialog(
            title = "Delete Cloud Profile & Sign Out?",
            onDismiss = { if (!cloudActionBusy) showDeleteCloudConfirm = false },
            confirmButton = {
                Button(
                    enabled = !cloudActionBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger),
                    onClick = {
                        cloudActionBusy = true
                        scope.launch {
                            val result = runCatching {
                                ArenaCloudRepository(context).deleteMyCloudProfile()
                            }.getOrElse { Result.failure(it) }
                            val cm = CredentialManager.create(context)
                            signOutFromArena(cm, scope) {
                                cloudUser = null
                                cloudActionBusy = false
                                showDeleteCloudConfirm = false
                                val msg = if (result.isSuccess) {
                                    "Arena profile deleted and signed out"
                                } else {
                                    "Signed out. Cloud profile removal could not finish while offline."
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) { Text(if (cloudActionBusy) "Deleting..." else "Delete & Sign Out") }
            },
            dismissButton = {
                TextButton(enabled = !cloudActionBusy, onClick = { showDeleteCloudConfirm = false }) { Text("Cancel") }
            }
        ) {
            Text(
                "Removes your Arena profile and signs out. Your study records stay on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    FocentraBackdrop {
        Box(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                FocentraTopBar("Profile & Settings", "${prefs.studentCategory} • ${prefs.boardOrCurriculum}", onBack = onBack)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        FocentraCard(elevated = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = prefs.nickname.take(1).uppercase().ifBlank { "F" },
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prefs.nickname, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                                    Text("${prefs.classOrGrade} • ${prefs.boardOrCurriculum}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (cloudUser != null) {
                                    StatusPill(text = "Connected")
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = ext.divider)
                            Spacer(modifier = Modifier.height(12.dp))
                            FocentraTextField(
                                value = nicknameInput,
                                onValueChange = {
                                    nicknameInput = it
                                    nicknameSavedMessage = null
                                },
                                label = "Display Nickname",
                                modifier = Modifier.testTag("settings_nickname_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val clean = nicknameInput.trim()
                                    if (clean.isBlank()) {
                                        nicknameSavedMessage = "Enter a valid nickname."
                                    } else {
                                        vm.updatePreferences { it.copy(nickname = clean) }
                                        nicknameSavedMessage = "Saved as $clean"
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_nickname_button")
                            ) { Text("Save Nickname") }
                            nicknameSavedMessage?.let { msg ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (msg.startsWith("Saved")) MaterialTheme.colorScheme.primary else ext.danger
                                )
                            }
                        }
                    }

                    // Appearance
                    item {
                        FocentraCard {
                            Text("Appearance", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(6.dp))
                            SettingToggleRow("Dark Mode", prefs.darkModeEnabled) { v ->
                                vm.updatePreferences { it.copy(darkModeEnabled = v) }
                            }
                            HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 2.dp))
                            SettingToggleRow("Haptics", prefs.hapticsEnabled) { v ->
                                vm.updatePreferences { it.copy(hapticsEnabled = v) }
                            }
                            HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 8.dp))
                            Text("Language", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("en" to "English", "hi" to "Hindi", "es" to "Spanish", "fr" to "French").forEach { (code, label) ->
                                    FocentraChip(
                                        label = label,
                                        selected = prefs.languageCode == code,
                                        onClick = { vm.updatePreferences { it.copy(languageCode = code) } }
                                    )
                                }
                            }
                            if (prefs.languageCode != "en") {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Only English is available currently.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.warning
                                )
                            }
                        }
                    }

                    // Focus
                    item {
                        FocentraCard {
                            Text("Focus", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Session Length", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(25, 35, 45, 50, 60).forEach { mins ->
                                    FocentraChip(
                                        label = "${mins}m",
                                        selected = prefs.preferredSessionMinutes == mins,
                                        onClick = { vm.updatePreferences { it.copy(preferredSessionMinutes = mins) } }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Short Break", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(5, 10, 15).forEach { mins ->
                                    FocentraChip(
                                        label = "${mins}m",
                                        selected = prefs.shortBreakMinutes == mins,
                                        onClick = { vm.updatePreferences { it.copy(shortBreakMinutes = mins) } }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Long Break", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(15, 20, 30).forEach { mins ->
                                    FocentraChip(
                                        label = "${mins}m",
                                        selected = prefs.longBreakMinutes == mins,
                                        onClick = { vm.updatePreferences { it.copy(longBreakMinutes = mins) } }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Study Window", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Morning", "Afternoon", "Evening", "Night").forEach { window ->
                                    FocentraChip(
                                        label = window,
                                        selected = prefs.preferredStudyWindow == window,
                                        onClick = { vm.updatePreferences { it.copy(preferredStudyWindow = window) } }
                                    )
                                }
                            }
                            HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 8.dp))
                            SettingToggleRow("Auto-Transition", prefs.pomodoroAutoTransition) { v ->
                                vm.updatePreferences { it.copy(pomodoroAutoTransition = v) }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FocentraSecondaryButton(
                                text = "Study Goals",
                                icon = Icons.Default.Flag,
                                onClick = { onNavigate(FocentraRoutes.DAILY_GOALS) }
                            )
                        }
                    }

                    // Notifications
                    item {
                        FocentraCard {
                            Text("Notifications", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(10.dp))
                            FocentraSecondaryButton(
                                text = "Reminders & Alerts",
                                icon = Icons.Default.Notifications,
                                onClick = { onNavigate(FocentraRoutes.NOTIFICATIONS) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FocentraSecondaryButton(
                                text = "Sound & Animations",
                                icon = Icons.Default.GraphicEq,
                                onClick = { onNavigate(FocentraRoutes.SOUND_ANIMATIONS) },
                                testTag = "settings_sound_animations_btn"
                            )
                        }
                    }

                    // Privacy
                    item {
                        FocentraCard {
                            Text("Privacy", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(10.dp))
                            FocentraSecondaryButton(
                                text = "Privacy & Permissions",
                                icon = Icons.Default.Lock,
                                onClick = { onNavigate(FocentraRoutes.PRIVACY_PERMISSIONS) }
                            )
                            if (cloudUser != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    "Signed in with Google for Study Arena.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FocentraSecondaryButton(
                                    text = "Delete Profile & Sign Out",
                                    icon = Icons.Default.CloudOff,
                                    tint = ext.danger,
                                    borderColor = ext.danger.copy(alpha = 0.35f),
                                    onClick = { showDeleteCloudConfirm = true }
                                )
                            }
                        }
                    }

                    // Data
                    item {
                        FocentraCard {
                            Text("Data", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(10.dp))
                            FocentraSecondaryButton(
                                text = "Export Backup",
                                icon = Icons.Default.Download,
                                tint = MaterialTheme.colorScheme.primary,
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                                onClick = { vm.exportDataJson() }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FocentraSecondaryButton(
                                text = "Clear Focus History",
                                tint = ext.warning,
                                borderColor = ext.warning.copy(alpha = 0.35f),
                                onClick = { showClearHistoryConfirm = true }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FocentraSecondaryButton(
                                text = "Reset App Data",
                                tint = ext.danger,
                                borderColor = ext.danger.copy(alpha = 0.35f),
                                onClick = { showWipeConfirm = true }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PrivacyPermissionsScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val perm by vm.permissionStatus.collectAsStateWithLifecycle()
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshPermissionsAndUsage()
    }

    FocentraBackdrop {
        Box(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                FocentraTopBar("Privacy & Permissions", "Full transparency & control", onBack = onBack)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        PermRowCard(
                            icon = Icons.Default.Notifications,
                            title = "Notifications",
                            desc = "Active timer countdown, breaks, goals & exam reminders.",
                            granted = perm.third
                        ) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else PermissionHelper.openAppSettings(context)
                        }
                    }
                    item {
                        PermRowCard(
                            icon = Icons.Default.QueryStats,
                            title = "Usage Access (Screen Time)",
                            desc = "Used locally to calculate real daily app usage charts.",
                            granted = perm.first
                        ) {
                            PermissionHelper.openUsageAccessSettings(context)
                        }
                    }
                    item {
                        PermRowCard(
                            icon = Icons.Default.Shield,
                            title = "Focus Shield & ScrollStop",
                            desc = "Locally enforces your selected blocked apps and daily limits; inspects Reels/Shorts markers only in Instagram, YouTube, Facebook, and Snapchat.",
                            granted = perm.second
                        ) {
                            PermissionHelper.openAccessibilitySettings(context)
                        }
                    }
                    item {
                        FocentraInfoCard(
                            title = "Privacy Guarantee",
                            body = "• No screenshots or browsing contents uploaded.\n" +
                                "• No contacts, location, camera, or microphone requested.\n" +
                                "• Your data is never sold.\n" +
                                "• Safe defaults for students of all ages.",
                            icon = Icons.Default.VerifiedUser
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermRowCard(
    icon: ImageVector,
    title: String,
    desc: String,
    granted: Boolean,
    onOpen: () -> Unit
) {
    FocentraCard(elevated = true, highlightedBorder = granted) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FocentraIconWell(icon = icon, size = 40.dp, iconSize = 20.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (granted) {
                StatusPill(text = "Active")
            } else {
                TextButton(onClick = onOpen) {
                    Text("Enable", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val perm by vm.permissionStatus.collectAsStateWithLifecycle()
    var deniedOnce by remember { mutableStateOf(false) }
    val ext = FocentraThemeTokens.colors

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        deniedOnce = !granted
        vm.refreshPermissionsAndUsage()
    }

    FocentraBackdrop {
        Box(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                FocentraTopBar("Notifications", "Reminders & alerts", onBack = onBack)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!perm.third) {
                        item {
                            FocentraCard(elevated = true, highlightedBorder = true) {
                                Text(
                                    "Notifications Off",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.warning
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    if (deniedOnce) {
                                        "Permission was denied. Open Android App Settings to allow Focentra reminders and timer alerts."
                                    } else {
                                        "Grant notification access on Android 13+ so focus completions, breaks, study sessions, and exam countdowns can alert you."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        if (!deniedOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            PermissionHelper.openAppSettings(context)
                                        }
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(if (deniedOnce) "Open App Settings" else "Allow Notifications")
                                }
                            }
                        }
                    }

                    item {
                        FocentraCard(elevated = true) {
                            SettingToggleRow("All Notifications", prefs.notificationsEnabled) { v ->
                                vm.updatePreferences { it.copy(notificationsEnabled = v) }
                            }
                            HorizontalDivider(color = ext.divider)
                            SettingToggleRow("Upcoming Sessions", prefs.scheduleRemindersEnabled) { v ->
                                vm.updatePreferences { it.copy(scheduleRemindersEnabled = v) }
                            }
                            HorizontalDivider(color = ext.divider)
                            SettingToggleRow("Daily Goal", prefs.goalRemindersEnabled) { v ->
                                vm.updatePreferences { it.copy(goalRemindersEnabled = v) }
                            }
                            HorizontalDivider(color = ext.divider)
                            SettingToggleRow("Session Complete", prefs.completionRemindersEnabled) { v ->
                                vm.updatePreferences { it.copy(completionRemindersEnabled = v) }
                            }
                            HorizontalDivider(color = ext.divider)
                            SettingToggleRow("Breaks", prefs.breakRemindersEnabled) { v ->
                                vm.updatePreferences { it.copy(breakRemindersEnabled = v) }
                            }
                            HorizontalDivider(color = ext.divider)
                            SettingToggleRow("Exam Countdowns", prefs.examRemindersEnabled) { v ->
                                vm.updatePreferences { it.copy(examRemindersEnabled = v) }
                            }
                            HorizontalDivider(color = ext.divider)
                            SettingToggleRow("Weekly Summary", prefs.weeklySummaryRemindersEnabled) { v ->
                                vm.updatePreferences { it.copy(weeklySummaryRemindersEnabled = v) }
                            }
                        }
                    }

                    item {
                        FocentraCard {
                            Text("Timing & Lead Time", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Upcoming Session Lead Time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(5, 10, 15, 30).forEach { mins ->
                                    FocentraChip(
                                        label = "${mins}m before",
                                        selected = prefs.scheduleReminderLeadMinutes == mins,
                                        onClick = { vm.updatePreferences { it.copy(scheduleReminderLeadMinutes = mins) } }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Daily Goal Reminder Hour", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(17 to "5 PM", 18 to "6 PM", 19 to "7 PM", 20 to "8 PM", 21 to "9 PM").forEach { (hr, lbl) ->
                                    FocentraChip(
                                        label = lbl,
                                        selected = prefs.goalReminderHour == hr,
                                        onClick = { vm.updatePreferences { it.copy(goalReminderHour = hr) } }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Exam Countdown Alert Hour", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(7 to "7 AM", 8 to "8 AM", 9 to "9 AM", 18 to "6 PM").forEach { (hr, lbl) ->
                                    FocentraChip(
                                        label = lbl,
                                        selected = prefs.examReminderHour == hr,
                                        onClick = { vm.updatePreferences { it.copy(examReminderHour = hr) } }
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

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        FocentraSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
