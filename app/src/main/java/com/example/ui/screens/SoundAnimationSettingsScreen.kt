package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.services.FocentraAlarmSound
import com.example.services.FocentraSfx
import com.example.services.PermissionHelper
import com.example.ui.FocentraViewModel
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens

@Composable
fun SoundAnimationSettingsScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val hasExactAlarm = remember { PermissionHelper.canScheduleExactAlarms(ctx) }
    var showExactAlarmExplain by remember { mutableStateOf(false) }

    if (showExactAlarmExplain) {
        AlertDialog(
            onDismissRequest = { showExactAlarmExplain = false },
            title = { Text("Exact Focus Alarms") },
            text = {
                Text("Allow Focentra to alert you when your focus session ends. Without this permission, alerts still arrive using Android's standard background reminder timing.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showExactAlarmExplain = false
                    PermissionHelper.openExactAlarmSettings(ctx)
                }) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExactAlarmExplain = false }) {
                    Text("Not Now")
                }
            }
        )
    }

    FocentraBackdrop {
        Box(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                FocentraTopBar(
                    title = "Sound & Animations",
                    subtitle = "Feedback, alarms, and motion",
                    onBack = onBack
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Sound Effects
                    item { SectionHeader(title = "Sound Effects") }
                    item {
                        FocentraCard(elevated = true) {
                            SettingToggleRow(
                                title = "Master Sound Effects",
                                subtitle = "Respects Silent mode and Do Not Disturb",
                                checked = prefs.masterSoundEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(masterSoundEnabled = enabled) } },
                                testTag = "toggle_master_sound"
                            )
                            SettingToggleRow(
                                title = "UI & Timer Sounds",
                                subtitle = "Tap feedback, start and break chimes",
                                checked = prefs.uiSoundsEnabled,
                                enabled = prefs.masterSoundEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(uiSoundsEnabled = enabled) } },
                                onPreview = { vm.previewSfx(FocentraSfx.FOCUS_START) },
                                testTag = "toggle_ui_sounds"
                            )
                            SettingToggleRow(
                                title = "Achievement Sounds",
                                subtitle = "Badge unlocks and daily goal fanfare",
                                checked = prefs.achievementSoundsEnabled,
                                enabled = prefs.masterSoundEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(achievementSoundsEnabled = enabled) } },
                                onPreview = { vm.previewSfx(FocentraSfx.ACHIEVEMENT_UNLOCK) },
                                testTag = "toggle_achievement_sounds"
                            )
                            SettingToggleRow(
                                title = "Streak Milestone Sounds",
                                subtitle = "Celebration chime at 3, 7, 14, 30, 50, 100 days",
                                checked = prefs.streakSoundsEnabled,
                                enabled = prefs.masterSoundEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(streakSoundsEnabled = enabled) } },
                                onPreview = { vm.previewSfx(FocentraSfx.STREAK_MILESTONE) },
                                testTag = "toggle_streak_sounds"
                            )
                        }
                    }

                    // 2. Focus Completion Alerts & Alarm Picker
                    item { SectionHeader(title = "Focus Alerts") }
                    item {
                        FocentraCard(elevated = true) {
                            SettingToggleRow(
                                title = "Timer Completion Alarm",
                                subtitle = "Plays when a focus session reaches zero",
                                checked = prefs.timerAlarmSoundEnabled,
                                enabled = prefs.masterSoundEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(timerAlarmSoundEnabled = enabled) } },
                                testTag = "toggle_alarm_sound"
                            )
                            SettingToggleRow(
                                title = "Alarm Vibration",
                                subtitle = "Gentle pulse when session completes",
                                checked = prefs.alarmVibrationEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(alarmVibrationEnabled = enabled) } },
                                testTag = "toggle_alarm_vibration"
                            )
                            SettingToggleRow(
                                title = "Achievement Notifications",
                                subtitle = "Show alert when a badge unlocks in background",
                                checked = prefs.achievementNotificationsEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(achievementNotificationsEnabled = enabled) } },
                                testTag = "toggle_ach_notifications"
                            )
                            SettingToggleRow(
                                title = "Pre-Finish Warning",
                                subtitle = "Soft chime before your focus timer ends",
                                checked = prefs.timerWarningEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(timerWarningEnabled = enabled) } },
                                onPreview = { vm.previewSfx(FocentraSfx.TIMER_WARNING) },
                                testTag = "toggle_timer_warning"
                            )
                            if (prefs.timerWarningEnabled) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(2, 5, 10).forEach { mins ->
                                        FocentraChip(
                                            label = "$mins min before",
                                            selected = prefs.timerWarningMinutes == mins,
                                            onClick = { vm.updatePreferences { it.copy(timerWarningMinutes = mins) } }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        FocentraCard(elevated = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    "Alarm Sound",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            FocentraAlarmSound.entries.forEach { sound ->
                                val selected = prefs.selectedAlarmSound.equals(sound.key, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = {
                                            vm.updatePreferences { it.copy(selectedAlarmSound = sound.key) }
                                            vm.previewAlarm(sound)
                                        },
                                        modifier = Modifier.testTag("alarm_radio_${sound.key.lowercase()}")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            sound.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            sound.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { vm.previewAlarm(sound) },
                                        modifier = Modifier.testTag("alarm_preview_${sound.key.lowercase()}")
                                    ) {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = "Preview ${sound.label}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        item {
                            FocentraCard(
                                elevated = true,
                                onClick = { if (!hasExactAlarm) showExactAlarmExplain = true }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Exact Alarm Timing",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            if (hasExactAlarm) "Enabled for exact-second completion alerts"
                                            else "Optional • Tap to allow exact timing",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = if (hasExactAlarm) "Active" else "Allow",
                                        color = if (hasExactAlarm) MaterialTheme.colorScheme.primary else FocentraThemeTokens.colors.warning
                                    )
                                }
                            }
                        }
                    }

                    // 3. Haptics
                    item { SectionHeader(title = "Haptics") }
                    item {
                        FocentraCard(elevated = true) {
                            SettingToggleRow(
                                title = "Haptic Feedback",
                                subtitle = "Tactile response on buttons, start, and milestones",
                                checked = prefs.hapticsEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(hapticsEnabled = enabled) } },
                                testTag = "toggle_haptics"
                            )
                        }
                    }

                    // 4. Animations & Celebrations
                    item { SectionHeader(title = "Animations") }
                    item {
                        FocentraCard(elevated = true) {
                            SettingToggleRow(
                                title = "App Animations",
                                subtitle = "Smooth ring progress, counters, and transitions",
                                checked = prefs.animationsEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(animationsEnabled = enabled) } },
                                testTag = "toggle_animations"
                            )
                            SettingToggleRow(
                                title = "Reduced Motion",
                                subtitle = "Minimal subtle transitions for comfort",
                                checked = prefs.reducedMotion,
                                enabled = prefs.animationsEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(reducedMotion = enabled) } },
                                testTag = "toggle_reduced_motion"
                            )
                            SettingToggleRow(
                                title = "Celebration Effects",
                                subtitle = "Overlays for goals, streaks, and badges",
                                checked = prefs.celebrationEffectsEnabled,
                                enabled = prefs.animationsEnabled,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(celebrationEffectsEnabled = enabled) } },
                                testTag = "toggle_celebrations"
                            )
                            SettingToggleRow(
                                title = "Confetti Bursts",
                                subtitle = "Subtle particles during major milestones",
                                checked = prefs.confettiEnabled,
                                enabled = prefs.animationsEnabled && prefs.celebrationEffectsEnabled && !prefs.reducedMotion,
                                onCheckedChange = { enabled -> vm.updatePreferences { it.copy(confettiEnabled = enabled) } },
                                testTag = "toggle_confetti"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    onPreview: (() -> Unit)? = null,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.6f)
            )
        }
        if (onPreview != null) {
            IconButton(
                onClick = onPreview,
                enabled = enabled
            ) {
                Icon(
                    imageVector = Icons.Default.VolumeUp,
                    contentDescription = "Preview $title",
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
