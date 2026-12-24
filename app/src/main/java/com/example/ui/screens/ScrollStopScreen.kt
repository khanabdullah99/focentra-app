package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AccessibilityHealthState
import com.example.domain.FocusShieldEngine
import com.example.domain.ScrollStopEngine
import com.example.domain.ScrollStopPlatform
import com.example.domain.ScrollStopReliability
import com.example.domain.ScrollStopTriggerMode
import com.example.domain.TimeUtils
import com.example.services.PermissionHelper
import com.example.ui.FocentraViewModel
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraSwitch
import com.example.ui.components.FocentraTextField
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScrollStopScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val permStatus by vm.permissionStatus.collectAsStateWithLifecycle()
    val health by vm.serviceHealth.collectAsStateWithLifecycle()
    val schedules by vm.blockingSchedules.collectAsStateWithLifecycle()
    val blockedRules by vm.blockedAppRules.collectAsStateWithLifecycle()
    val ext = FocentraThemeTokens.colors

    var showDisclosure by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) { vm.refreshPermissionsAndUsage() }

    // Tick only while temporarily paused so the remaining-pause label stays live
    LaunchedEffect(prefs.scrollStopPausedUntilMillis) {
        if (prefs.scrollStopPausedUntilMillis > System.currentTimeMillis()) {
            while (prefs.scrollStopPausedUntilMillis > System.currentTimeMillis()) {
                nowMillis = System.currentTimeMillis()
                delay(15_000L)
            }
            nowMillis = System.currentTimeMillis()
        }
    }

    val accHealth = FocusShieldEngine.computeAccessibilityHealth(
        enabledInSettings = permStatus.second,
        serviceBound = health.isBound
    )
    val (statusLabel, statusColor) = when (accHealth) {
        AccessibilityHealthState.CONNECTED_ACTIVE -> "Connected & Active" to MaterialTheme.colorScheme.primary
        AccessibilityHealthState.ENABLED_NOT_BOUND -> "Enabled, Waiting for OS" to ext.warning
        AccessibilityHealthState.NOT_GRANTED -> "Not Granted" to ext.warning
    }

    val triggerMode = ScrollStopEngine.parseTriggerMode(prefs.scrollStopTriggerMode, prefs.scrollStopOnlyInFocus)
    val enabledPlatforms = remember(prefs.scrollStopPlatformsCsv) {
        ScrollStopEngine.parseEnabledPlatforms(prefs.scrollStopPlatformsCsv)
    }
    val selectedScheduleIds = remember(prefs.scrollStopScheduleIdsCsv) {
        ScrollStopEngine.parseScheduleIds(prefs.scrollStopScheduleIdsCsv)
    }
    val blockedPkgSet = remember(blockedRules) {
        blockedRules.filter { it.isBlockedDuringFocus }.map { it.packageName }.toSet()
    }
    val isPaused = ScrollStopEngine.isTemporarilyPaused(prefs, nowMillis)
    val pauseRemainingMin = ScrollStopEngine.remainingPauseMinutes(prefs, nowMillis)

    if (showDisclosure) {
        FocentraDialog(
            title = "Accessibility Disclosure",
            onDismiss = { showDisclosure = false },
            confirmButton = {
                Button(
                    onClick = {
                        vm.updatePreferences { it.copy(accessibilityDisclosureAccepted = true, scrollStopEnabled = true) }
                        showDisclosure = false
                        PermissionHelper.openAccessibilitySettings(context)
                    },
                    modifier = Modifier.testTag("scrollstop_agree_disclosure_button")
                ) { Text("I Agree — Open Settings") }
            },
            dismissButton = { TextButton(onClick = { showDisclosure = false }) { Text("Decline") } }
        ) {
            Text(
                "What ScrollStop inspects (strictly on-device):\n" +
                    "• Active window package name (only for platforms you enable).\n" +
                    "• Transient view-ID resource names and selected navigation tab labels to detect Reels, Shorts, or Spotlight.\n\n" +
                    "What ScrollStop NEVER does:\n" +
                    "• Never captures screenshots or records the screen.\n" +
                    "• Never reads messages, passwords, comments, or captions.\n" +
                    "• Never retains UI trees or uploads screen content.\n" +
                    "• Never blocks ordinary educational videos, emergency calling, Android Settings, or uninstall controls.\n\n" +
                    "You can revoke this permission anytime in Android Accessibility Settings.",
                style = MaterialTheme.typography.bodySmall,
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
                FocentraTopBar("ScrollStop", "Pause short-video feeds", onBack = onBack)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Service Status, Master Toggle & Temporary Pause
                    item {
                        FocentraCard(
                            elevated = true,
                            highlightedBorder = prefs.scrollStopEnabled && !isPaused && accHealth == AccessibilityHealthState.CONNECTED_ACTIVE
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Service Status", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                StatusPill(
                                    text = if (isPaused) "Paused (${pauseRemainingMin}m)" else statusLabel,
                                    color = if (isPaused) ext.warning else statusColor
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("Enable ScrollStop", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                                    Text(
                                        when {
                                            !prefs.scrollStopEnabled -> "Feed detection is off."
                                            isPaused -> "Paused for ~${pauseRemainingMin} min."
                                            accHealth == AccessibilityHealthState.CONNECTED_ACTIVE -> "Monitoring ${enabledPlatforms.size} platform(s)."
                                            accHealth == AccessibilityHealthState.ENABLED_NOT_BOUND -> "Enabled. Waiting for Android."
                                            else -> "Enable in Accessibility Settings."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FocentraSwitch(
                                    checked = prefs.scrollStopEnabled,
                                    onCheckedChange = { enable ->
                                        if (enable && !permStatus.second) {
                                            showDisclosure = true
                                        } else {
                                            vm.updatePreferences { it.copy(scrollStopEnabled = enable, scrollStopPausedUntilMillis = 0L) }
                                        }
                                    },
                                    modifier = Modifier.testTag("scrollstop_master_switch")
                                )
                            }

                            if (prefs.scrollStopEnabled) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = ext.cardBorder)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Temporary Pause",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isPaused) {
                                        FocentraChip(
                                            label = "Resume Now",
                                            selected = true,
                                            onClick = {
                                                vm.updatePreferences { it.copy(scrollStopPausedUntilMillis = 0L) }
                                                nowMillis = System.currentTimeMillis()
                                            }
                                        )
                                    }
                                    listOf(15, 30, 60).forEach { mins ->
                                        FocentraChip(
                                            label = "Pause ${mins}m",
                                            selected = false,
                                            onClick = {
                                                val until = System.currentTimeMillis() + mins * 60_000L
                                                vm.updatePreferences { it.copy(scrollStopPausedUntilMillis = until) }
                                                nowMillis = System.currentTimeMillis()
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            if (!permStatus.second) {
                                FocentraPrimaryButton(
                                    text = "Enable ScrollStop",
                                    onClick = { showDisclosure = true }
                                )
                            } else {
                                FocentraSecondaryButton(
                                    text = "Accessibility Settings",
                                    onClick = { PermissionHelper.openAccessibilitySettings(context) }
                                )
                            }
                        }
                    }

                    // 2. Configuration: When to Block + Selected Schedules + Allowed Study Break Window
                    item {
                        FocentraCard {
                            Text("When to Block Feeds", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                triggerMode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ScrollStopTriggerMode.entries.forEach { mode ->
                                    FocentraChip(
                                        label = mode.label,
                                        selected = triggerMode == mode,
                                        onClick = {
                                            vm.updatePreferences {
                                                it.copy(
                                                    scrollStopTriggerMode = mode.name,
                                                    scrollStopOnlyInFocus = mode != ScrollStopTriggerMode.ALWAYS_ON
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            if (triggerMode == ScrollStopTriggerMode.SCHEDULES_ONLY ||
                                triggerMode == ScrollStopTriggerMode.FOCUS_OR_SCHEDULES
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = ext.cardBorder)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Linked Blocking Schedules",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (schedules.isEmpty()) {
                                    Text(
                                        "No blocking schedules configured yet. Add one in Focus Shield.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FocentraChip(
                                            label = "All Active Schedules",
                                            selected = selectedScheduleIds.isEmpty(),
                                            onClick = { vm.updatePreferences { it.copy(scrollStopScheduleIdsCsv = "") } }
                                        )
                                        schedules.forEach { sch ->
                                            val active = sch.id in selectedScheduleIds
                                            FocentraChip(
                                                label = sch.title,
                                                selected = active,
                                                showCheck = true,
                                                onClick = {
                                                    val next = if (active) selectedScheduleIds - sch.id else selectedScheduleIds + sch.id
                                                    vm.updatePreferences {
                                                        it.copy(scrollStopScheduleIdsCsv = ScrollStopEngine.toScheduleIdsCsv(next))
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = ext.cardBorder)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        "Allowed Daily Break Window",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        if (prefs.scrollStopAllowedWindowEnabled) {
                                            "Allowed ${TimeUtils.formatTimeOfDay(prefs.scrollStopAllowedStartHour, prefs.scrollStopAllowedStartMinute)} – ${TimeUtils.formatTimeOfDay(prefs.scrollStopAllowedEndHour, prefs.scrollStopAllowedEndMinute)}"
                                        } else {
                                            "Optionally allow short videos during a fixed break."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FocentraSwitch(
                                    checked = prefs.scrollStopAllowedWindowEnabled,
                                    onCheckedChange = { enabled ->
                                        vm.updatePreferences { it.copy(scrollStopAllowedWindowEnabled = enabled) }
                                    }
                                )
                            }

                            if (prefs.scrollStopAllowedWindowEnabled) {
                                Spacer(modifier = Modifier.height(8.dp))
                                var sH by remember(prefs.scrollStopAllowedStartHour) { mutableStateOf(prefs.scrollStopAllowedStartHour.toString()) }
                                var sM by remember(prefs.scrollStopAllowedStartMinute) { mutableStateOf(prefs.scrollStopAllowedStartMinute.toString().padStart(2, '0')) }
                                var eH by remember(prefs.scrollStopAllowedEndHour) { mutableStateOf(prefs.scrollStopAllowedEndHour.toString()) }
                                var eM by remember(prefs.scrollStopAllowedEndMinute) { mutableStateOf(prefs.scrollStopAllowedEndMinute.toString().padStart(2, '0')) }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FocentraTextField(
                                        value = sH,
                                        onValueChange = { sH = it.filter(Char::isDigit).take(2) },
                                        label = "Start Hr",
                                        modifier = Modifier.weight(1f),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                    FocentraTextField(
                                        value = sM,
                                        onValueChange = { sM = it.filter(Char::isDigit).take(2) },
                                        label = "Min",
                                        modifier = Modifier.weight(1f),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                    FocentraTextField(
                                        value = eH,
                                        onValueChange = { eH = it.filter(Char::isDigit).take(2) },
                                        label = "End Hr",
                                        modifier = Modifier.weight(1f),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                    FocentraTextField(
                                        value = eM,
                                        onValueChange = { eM = it.filter(Char::isDigit).take(2) },
                                        label = "Min",
                                        modifier = Modifier.weight(1f),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                FocentraSecondaryButton(
                                    text = "Save Allowed Break Window",
                                    onClick = {
                                        vm.updatePreferences {
                                            it.copy(
                                                scrollStopAllowedStartHour = (sH.toIntOrNull() ?: 20).coerceIn(0, 23),
                                                scrollStopAllowedStartMinute = (sM.toIntOrNull() ?: 0).coerceIn(0, 59),
                                                scrollStopAllowedEndHour = (eH.toIntOrNull() ?: 20).coerceIn(0, 23),
                                                scrollStopAllowedEndMinute = (eM.toIntOrNull() ?: 30).coerceIn(0, 59)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // 3. Supported Platforms (honest reliability tiers + individual opt-in + fallback)
                    item {
                        FocentraCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Supported Platforms", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                Text("${enabledPlatforms.size}/${ScrollStopPlatform.entries.size} on", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Detection varies by app version. Experimental detectors start off.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FocentraChip(
                                    label = "Block All Supported",
                                    selected = enabledPlatforms.size == ScrollStopPlatform.entries.size,
                                    onClick = {
                                        vm.updatePreferences { it.copy(scrollStopPlatformsCsv = ScrollStopPlatform.allCsv()) }
                                    }
                                )
                                FocentraChip(
                                    label = "Recommended Only",
                                    selected = enabledPlatforms == ScrollStopPlatform.entries.filter { it.defaultEnabled }.toSet(),
                                    onClick = {
                                        vm.updatePreferences { it.copy(scrollStopPlatformsCsv = ScrollStopPlatform.defaultCsv()) }
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ScrollStopPlatform.entries.forEach { platform ->
                                    val isOn = platform in enabledPlatforms
                                    val isFullAppBlocked = platform.packageName in blockedPkgSet
                                    val badgeColor = if (platform.reliability == ScrollStopReliability.BEST_EFFORT) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        ext.warning
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(ext.bgTop)
                                            .border(
                                                1.dp,
                                                if (isOn) MaterialTheme.colorScheme.primary.copy(alpha = 0.38f) else ext.cardBorder,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            FocentraIconWell(icon = Icons.Default.Shield, size = 34.dp, iconSize = 17.dp, tint = badgeColor)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    platform.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            FocentraSwitch(
                                                checked = isOn,
                                                onCheckedChange = { checked ->
                                                    val next = if (checked) enabledPlatforms + platform else enabledPlatforms - platform
                                                    vm.updatePreferences {
                                                        it.copy(scrollStopPlatformsCsv = ScrollStopEngine.toPlatformsCsv(next))
                                                    }
                                                }
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        StatusPill(text = platform.reliability.label, color = badgeColor)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            platform.supportCaveat,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    vm.setMultipleAppsBlocked(
                                                        packages = listOf(platform.packageName),
                                                        blocked = !isFullAppBlocked
                                                    )
                                                }
                                            ) {
                                                Text(
                                                    if (isFullAppBlocked) "Remove Full-App Block"
                                                    else "Fallback: Block Full ${platform.appLabel}"
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Reliable Fallback Alternatives
                    item {
                        FocentraCard {
                            Text("Fallback Options", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Alternatives if detection stops working:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FallbackActionRow(
                                icon = Icons.Default.Apps,
                                title = "Full-App & Manual Blocking",
                                subtitle = "Block entire social apps during study sessions via Focus Shield.",
                                actionLabel = "Open",
                                onClick = { onNavigate(FocentraRoutes.APP_SELECTION) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FallbackActionRow(
                                icon = Icons.Default.Schedule,
                                title = "Schedule-Based Restrictions",
                                subtitle = "Lock selected apps automatically during study windows.",
                                actionLabel = "Open",
                                onClick = { onNavigate(FocentraRoutes.BLOCKING_SCHEDULES) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FallbackActionRow(
                                icon = Icons.Default.VideoLibrary,
                                title = "LearnTube Study Mode",
                                subtitle = "Open only saved educational lecture links & channels.",
                                actionLabel = "Open",
                                onClick = { onNavigate(FocentraRoutes.LEARN_TUBE) }
                            )
                        }
                    }

                    // 5. Privacy & Play Policy Card
                    item {
                        FocentraInfoCard(
                            title = "Your Privacy",
                            body = "ScrollStop runs only on your device. It never takes screenshots, reads messages, or uploads screen content. You can turn it off anytime in Android Settings.",
                            icon = Icons.Default.VerifiedUser,
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FocentraIconWell(icon = icon, size = 34.dp, iconSize = 18.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onClick) { Text(actionLabel) }
    }
}
