package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.CustomBlockListEntity
import com.example.domain.AccessibilityHealthState
import com.example.domain.FocusShieldEngine
import com.example.domain.TimeUtils
import com.example.services.PermissionHelper
import com.example.ui.FocentraViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraInfoCard
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraSwitch
import com.example.ui.components.FocentraTextField
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun FocusShieldScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val permStatus by vm.permissionStatus.collectAsStateWithLifecycle()
    val batteryIgnored by vm.batteryOptimizationIgnored.collectAsStateWithLifecycle()
    val health by vm.serviceHealth.collectAsStateWithLifecycle()
    val blockedRules by vm.blockedAppRules.collectAsStateWithLifecycle()
    val customLists by vm.customBlockLists.collectAsStateWithLifecycle()
    val schedules by vm.blockingSchedules.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val ext = FocentraThemeTokens.colors

    LaunchedEffect(Unit) { vm.refreshPermissionsAndUsage() }

    val accHealth = FocusShieldEngine.computeAccessibilityHealth(
        enabledInSettings = permStatus.second,
        serviceBound = health.isBound
    )
    val (accPillText, accPillColor) = when (accHealth) {
        AccessibilityHealthState.CONNECTED_ACTIVE -> "Connected & Active" to MaterialTheme.colorScheme.primary
        AccessibilityHealthState.ENABLED_NOT_BOUND -> "Enabled, Waiting for OS" to ext.warning
        AccessibilityHealthState.NOT_GRANTED -> "Not Granted" to ext.warning
    }

    FocentraBackdrop {
        Box(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                FocentraTopBar(
                    title = "Focus Shield",
                    subtitle = "Distraction protection",
                    onBack = onBack,
                    trailing = {
                        IconButton(
                            onClick = { vm.refreshPermissionsAndUsage() },
                            modifier = Modifier.testTag("refresh_shield_status_button")
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Refresh permission status",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        FocentraCard(
                            elevated = true,
                            highlightedBorder = accHealth == AccessibilityHealthState.CONNECTED_ACTIVE
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Permissions",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                StatusPill(text = accPillText, color = accPillColor)
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            PermissionRow(
                                icon = Icons.Default.Shield,
                                title = "App Blocking",
                                statusText = accPillText,
                                statusColor = accPillColor,
                                detail = when (accHealth) {
                                    AccessibilityHealthState.CONNECTED_ACTIVE ->
                                        "Protecting your selected apps."
                                    AccessibilityHealthState.ENABLED_NOT_BOUND ->
                                        "Turned on, waiting for Android. Check battery settings if paused."
                                    AccessibilityHealthState.NOT_GRANTED ->
                                        "Needed for app blocking and ScrollStop."
                                },
                                actionLabel = if (permStatus.second) "Settings" else "Review",
                                onAction = { onNavigate(FocentraRoutes.SCROLL_STOP) }
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = ext.cardBorder
                            )

                            PermissionRow(
                                icon = Icons.Default.QueryStats,
                                title = "Usage Access",
                                statusText = if (permStatus.first) "Granted" else "Not Granted",
                                statusColor = if (permStatus.first) MaterialTheme.colorScheme.primary else ext.warning,
                                detail = "Tracks screen time and daily limits.",
                                actionLabel = if (permStatus.first) "Manage" else "Grant",
                                onAction = { PermissionHelper.openUsageAccessSettings(context) }
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = ext.cardBorder
                            )

                            PermissionRow(
                                icon = Icons.Default.Notifications,
                                title = "Notifications",
                                statusText = if (permStatus.third) "Granted" else "Not Granted",
                                statusColor = if (permStatus.third) MaterialTheme.colorScheme.primary else ext.warning,
                                detail = "Alerts for daily limits and schedules.",
                                actionLabel = "App Info",
                                onAction = { PermissionHelper.openAppSettings(context) }
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = ext.cardBorder
                            )

                            PermissionRow(
                                icon = Icons.Default.BatteryChargingFull,
                                title = "Battery Optimization",
                                statusText = if (batteryIgnored) "Unrestricted" else "Optimized",
                                statusColor = if (batteryIgnored) MaterialTheme.colorScheme.primary else ext.textMuted,
                                detail = "Keeps blocking schedules reliable.",
                                actionLabel = "Battery",
                                onAction = { PermissionHelper.openBatteryOptimizationSettings(context) }
                            )

                            if (accHealth != AccessibilityHealthState.CONNECTED_ACTIVE) {
                                Spacer(modifier = Modifier.height(12.dp))
                                FocentraSecondaryButton(
                                    text = if (permStatus.second) "Open Accessibility Settings" else "Review Disclosure & Enable",
                                    tint = ext.warning,
                                    borderColor = ext.warning.copy(alpha = 0.45f),
                                    onClick = {
                                        if (permStatus.second) PermissionHelper.openAccessibilitySettings(context)
                                        else onNavigate(FocentraRoutes.SCROLL_STOP)
                                    }
                                )
                            }
                        }
                    }

                    item {
                        ShieldNavCard(
                            icon = Icons.Default.Apps,
                            title = "Blocked Apps & Lists",
                            subtitle = "${blockedRules.count { it.isBlockedDuringFocus }} blocked • ${customLists.size} lists",
                            onClick = { onNavigate(FocentraRoutes.APP_SELECTION) }
                        )
                    }
                    item {
                        ShieldNavCard(
                            icon = Icons.Default.Block,
                            title = "ScrollStop",
                            subtitle = if (prefs.scrollStopEnabled) "Active for supported feeds" else "Pause Reels & Shorts",
                            onClick = { onNavigate(FocentraRoutes.SCROLL_STOP) }
                        )
                    }
                    item {
                        ShieldNavCard(
                            icon = Icons.Default.Schedule,
                            title = "Blocking Schedules",
                            subtitle = "${schedules.count { it.isEnabled && !it.temporarilyPaused }} active • ${schedules.size} total",
                            onClick = { onNavigate(FocentraRoutes.BLOCKING_SCHEDULES) }
                        )
                    }
                    item {
                        ShieldNavCard(
                            icon = Icons.Default.VideoLibrary,
                            title = "Study Library",
                            subtitle = "Saved educational links & channels",
                            onClick = { onNavigate(FocentraRoutes.LEARN_TUBE) }
                        )
                    }
                    item {
                        FocentraInfoCard(
                            title = "Safety & Transparency",
                            body = "Focentra never blocks emergency calling, Android Settings, uninstall controls, or permission revocation. Everything runs strictly on-device with no screenshots or data uploads.",
                            icon = Icons.Default.VerifiedUser
                        )
                    }
                    item {
                        FocentraSecondaryButton(
                            text = "Open Android App Settings",
                            onClick = { PermissionHelper.openAppSettings(context) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    statusText: String,
    statusColor: Color,
    detail: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FocentraIconWell(icon = icon, size = 34.dp, iconSize = 18.dp, tint = statusColor)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            StatusPill(text = statusText, color = statusColor)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onAction) {
            Text(actionLabel, maxLines = 1)
        }
    }
}

@Composable
private fun BlockingModeLine(title: String, desc: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            "$title: ",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            desc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ShieldNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    FocentraCard(elevated = true, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FocentraIconWell(icon = icon, size = 42.dp, iconSize = 21.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = FocentraThemeTokens.colors.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppSelectionScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val apps by vm.installedApps.collectAsStateWithLifecycle()
    val rules by vm.blockedAppRules.collectAsStateWithLifecycle()
    val customLists by vm.customBlockLists.collectAsStateWithLifecycle()
    val usage by vm.usageReport.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableStateOf("APPS") } // "APPS" or "LISTS"
    var filterCat by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    var editingList by remember { mutableStateOf<CustomBlockListEntity?>(null) }
    var showCreateList by remember { mutableStateOf(false) }

    val rulesMap = remember(rules) { rules.associateBy { it.packageName } }
    val usageMap = remember(usage) { usage.apps.associateBy { it.packageName } }
    val ext = FocentraThemeTokens.colors

    val filtered = remember(apps, filterCat, search) {
        apps.filter {
            (filterCat == "ALL" || it.category == filterCat) &&
                (search.isBlank() || it.label.contains(search, ignoreCase = true))
        }
    }

    if (showCreateList || editingList != null) {
        CustomBlockListDialog(
            existing = editingList,
            installedApps = apps,
            onDismiss = {
                showCreateList = false
                editingList = null
            },
            onSave = { saved ->
                vm.saveCustomBlockList(saved)
                showCreateList = false
                editingList = null
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (selectedTab == "LISTS") {
                FloatingActionButton(
                    onClick = { showCreateList = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.navigationBarsPadding().testTag("add_custom_list_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create custom blocking list")
                }
            }
        }
    ) { pad ->
        FocentraBackdrop {
            Box(
                modifier = Modifier.fillMaxSize().padding(pad).navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    FocentraTopBar(
                        title = "Blocked Apps & Lists",
                        subtitle = "${rules.count { it.isBlockedDuringFocus }} blocked • ${customLists.size} custom lists",
                        onBack = onBack
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FocentraChip(
                            label = "All Apps (${apps.size})",
                            selected = selectedTab == "APPS",
                            onClick = { selectedTab = "APPS" }
                        )
                        FocentraChip(
                            label = "Custom Lists (${customLists.size})",
                            selected = selectedTab == "LISTS",
                            onClick = { selectedTab = "LISTS" }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    if (selectedTab == "APPS") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            FocentraTextField(
                                value = search,
                                onValueChange = { search = it },
                                label = "Search installed apps"
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("ALL", "SOCIAL", "ENTERTAINMENT", "GAMES", "BROWSER", "OTHER").forEach { cat ->
                                    FocentraChip(
                                        label = categoryDisplayLabel(cat),
                                        selected = filterCat == cat,
                                        onClick = { filterCat = cat }
                                    )
                                }
                            }
                            if (filtered.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        if (filterCat == "ALL") {
                                            vm.setMultipleAppsBlocked(filtered.map { it.packageName }, true, filtered)
                                        } else {
                                            vm.toggleCategoryBlocked(filterCat, true)
                                        }
                                    }) {
                                        Text(if (filterCat == "ALL") "Block Visible" else "Block ${categoryDisplayLabel(filterCat)}")
                                    }
                                    TextButton(onClick = {
                                        if (filterCat == "ALL") {
                                            vm.setMultipleAppsBlocked(filtered.map { it.packageName }, false, filtered)
                                        } else {
                                            vm.toggleCategoryBlocked(filterCat, false)
                                        }
                                    }) {
                                        Text(if (filterCat == "ALL") "Clear Visible" else "Clear ${categoryDisplayLabel(filterCat)}")
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                FocentraInfoCard(
                                    title = "Monitoring vs Blocking",
                                    body = "Usage Access tracks time. App Blocking pauses apps.",
                                    icon = Icons.Default.QueryStats,
                                    accentColor = ext.textMuted
                                )
                            }
                            if (filtered.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Default.Apps,
                                        title = "No matching apps found",
                                        description = "Try a different search or filter to see your installed apps."
                                    )
                                }
                            }
                            items(filtered, key = { it.packageName }) { app ->
                                val existing = rulesMap[app.packageName]
                                val isBlocked = existing?.isBlockedDuringFocus == true
                                val usedToday = usageMap[app.packageName]?.totalMinutesToday ?: 0
                                val limit = existing?.dailyLimitMinutes ?: 0
                                var showLimitDialog by remember { mutableStateOf(false) }

                                if (showLimitDialog) {
                                    var limitInput by remember { mutableStateOf(if (limit > 0) limit.toString() else "30") }
                                    FocentraDialog(
                                        title = "Daily Limit: ${app.label}",
                                        onDismiss = { showLimitDialog = false },
                                        confirmButton = {
                                            Button(onClick = {
                                                val mins = limitInput.toIntOrNull() ?: 0
                                                val base = existing ?: BlockedAppRuleEntity(app.packageName, app.label, app.category, isBlocked)
                                                vm.updateAppDailyLimit(base, mins)
                                                showLimitDialog = false
                                            }) { Text("Save Limit") }
                                        },
                                        dismissButton = { TextButton(onClick = { showLimitDialog = false }) { Text("Cancel") } }
                                    ) {
                                        Text(
                                            "When the daily limit is reached, Focentra sends a notification once per day and can pause the app if Focus Shield is enabled.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FocentraTextField(
                                            value = limitInput,
                                            onValueChange = { limitInput = it.filter { ch -> ch.isDigit() } },
                                            label = "Minutes per day (0 = no limit)",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                        )
                                    }
                                }

                                FocentraCard(elevated = isBlocked, highlightedBorder = isBlocked) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ShieldAppIcon(app.packageName, app.category, app.label, size = 40.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                app.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                buildString {
                                                    append(categoryDisplayLabel(app.category))
                                                    if (usage.hasAccess) append(" • ${TimeUtils.formatDurationMinutes(usedToday)} today")
                                                    if (limit > 0) append(" • Limit ${limit}m")
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (limit > 0 && usedToday >= limit) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        TextButton(onClick = { showLimitDialog = true }) { Text("Limit") }
                                        Checkbox(
                                            checked = isBlocked,
                                            onCheckedChange = { vm.toggleAppBlocked(app, it, existing) }
                                        )
                                    }
                                    if (limit > 0 && usage.hasAccess) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        FocentraProgressBar(
                                            progress = usedToday.toFloat() / limit.coerceAtLeast(1),
                                            height = 5.dp,
                                            accentColor = if (usedToday >= limit) ext.danger else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (customLists.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Default.ListAlt,
                                        title = "No custom lists",
                                        description = "Group distracting apps for quick blocking.",
                                        ctaText = "Create List",
                                        onCta = { showCreateList = true }
                                    )
                                }
                            }
                            items(customLists, key = { it.id }) { list ->
                                val pkgSet = FocusShieldEngine.parsePackagesCsv(list.packagesCsv)
                                FocentraCard(elevated = true) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FocentraIconWell(icon = Icons.Default.ListAlt, size = 40.dp, iconSize = 20.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                list.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${pkgSet.size} apps" + if (list.description.isNotBlank()) " • ${list.description}" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { editingList = list }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit list", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { vm.deleteCustomBlockList(list) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete list", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (pkgSet.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        FocentraSecondaryButton(
                                            text = "Apply to Focus Sessions",
                                            onClick = { vm.applyCustomBlockListToFocus(list) }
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
}

@Composable
fun BlockingSchedulesScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val schedules by vm.blockingSchedules.collectAsStateWithLifecycle()
    val customLists by vm.customBlockLists.collectAsStateWithLifecycle()
    val installedApps by vm.installedApps.collectAsStateWithLifecycle()
    val batteryIgnored by vm.batteryOptimizationIgnored.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<BlockingScheduleEntity?>(null) }

    val listsById = remember(customLists) { customLists.associateBy { it.id } }

    if (showAdd || editingSchedule != null) {
        BlockingScheduleDialog(
            existing = editingSchedule,
            customLists = customLists,
            installedApps = installedApps,
            onDismiss = {
                showAdd = false
                editingSchedule = null
            },
            onSave = { saved ->
                vm.saveBlockingSchedule(saved)
                showAdd = false
                editingSchedule = null
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.navigationBarsPadding().testTag("add_blocking_schedule_fab")
            ) { Icon(Icons.Default.Add, contentDescription = "Add schedule") }
        }
    ) { pad ->
        FocentraBackdrop {
            Box(
                modifier = Modifier.fillMaxSize().padding(pad).navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    FocentraTopBar("Blocking Schedules", "Automatic distraction-free windows", onBack = onBack)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            FocentraCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Battery Settings",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    StatusPill(
                                        text = if (batteryIgnored) "Unrestricted" else "Battery Optimized",
                                        color = if (batteryIgnored) MaterialTheme.colorScheme.primary else FocentraThemeTokens.colors.warning
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Allow unrestricted battery for reliable schedules.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!batteryIgnored) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FocentraSecondaryButton(
                                        text = "Open Battery Settings",
                                        onClick = { PermissionHelper.openBatteryOptimizationSettings(context) }
                                    )
                                }
                            }
                        }
                        if (schedules.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Schedule,
                                    title = "No schedules",
                                    description = "Set automatic focus windows.",
                                    ctaText = "Add Schedule",
                                    onCta = { showAdd = true }
                                )
                            }
                        }
                        items(schedules, key = { it.id }) { sch ->
                            val assignedLabel = when {
                                sch.customListId != null -> listsById[sch.customListId]?.let { "List: ${it.name}" } ?: "Custom List"
                                sch.blockedPackagesCsv.isNotBlank() -> "${FocusShieldEngine.parsePackagesCsv(sch.blockedPackagesCsv).size} selected apps"
                                else -> "Global Focus List"
                            }
                            FocentraCard(
                                elevated = true,
                                highlightedBorder = sch.isEnabled && !sch.temporarilyPaused,
                                onClick = { editingSchedule = sch }
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            sch.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${TimeUtils.formatTimeOfDay(sch.startHour, sch.startMinute)} — ${TimeUtils.formatTimeOfDay(sch.endHour, sch.endMinute)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            "${FocusShieldEngine.formatDaysMask(sch.daysMask)} • $assignedLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (sch.temporarilyPaused) {
                                            Text("Temporarily suspended", style = MaterialTheme.typography.labelSmall, color = FocentraThemeTokens.colors.warning)
                                        }
                                    }
                                    IconButton(onClick = { vm.toggleBlockingSchedulePaused(sch) }) {
                                        Icon(
                                            if (sch.temporarilyPaused) Icons.Default.PlayArrow else Icons.Default.PauseCircle,
                                            contentDescription = if (sch.temporarilyPaused) "Resume schedule" else "Suspend schedule",
                                            tint = FocentraThemeTokens.colors.warning
                                        )
                                    }
                                    FocentraSwitch(checked = sch.isEnabled, onCheckedChange = { vm.toggleBlockingSchedule(sch, it) })
                                    IconButton(onClick = { vm.deleteBlockingSchedule(sch) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete schedule",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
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
}

