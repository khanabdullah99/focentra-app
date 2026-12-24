package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.CustomBlockListEntity
import com.example.domain.FocusShieldEngine
import com.example.services.InstalledAppInfo
import com.example.services.InstalledAppsHelper
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraTextField
import com.example.ui.theme.FocentraThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun categoryDisplayLabel(category: String): String = when (category) {
    "ALL" -> "All"
    "SOCIAL" -> "Social Media"
    "ENTERTAINMENT" -> "Entertainment"
    "GAMES" -> "Games"
    "BROWSER" -> "Browsers"
    else -> "Other"
}

internal fun categoryIcon(category: String): ImageVector = when (category) {
    "SOCIAL" -> Icons.Default.Share
    "ENTERTAINMENT" -> Icons.Default.VideoLibrary
    "GAMES" -> Icons.Default.SportsEsports
    "BROWSER" -> Icons.Default.Public
    else -> Icons.Default.Apps
}

internal fun formatShieldTimestamp(millis: Long): String {
    if (millis <= 0L) return "Not yet recorded"
    val fmt = SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault())
    return fmt.format(Date(millis))
}

@Composable
internal fun ShieldAppIcon(
    packageName: String,
    category: String,
    label: String,
    size: Dp = 40.dp
) {
    val context = LocalContext.current
    val ext = FocentraThemeTokens.colors
    val iconBitmap by produceState<Bitmap?>(initialValue = null, key1 = packageName) {
        value = withContext(Dispatchers.IO) {
            InstalledAppsHelper.getAppIconBitmap(context, packageName, sizePx = 96)
        }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(ext.bgTop)
            .border(1.dp, ext.cardBorder, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "$label icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size - 4.dp).clip(RoundedCornerShape(8.dp))
            )
        } else {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun CustomBlockListDialog(
    existing: CustomBlockListEntity?,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (CustomBlockListEntity) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var search by remember { mutableStateOf("") }
    var selectedPkgs by remember(existing) {
        mutableStateOf(existing?.let { FocusShieldEngine.parsePackagesCsv(it.packagesCsv) } ?: emptySet())
    }
    val filteredApps = remember(installedApps, search) {
        if (search.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(search, ignoreCase = true) ||
                categoryDisplayLabel(it.category).contains(search, ignoreCase = true)
        }
    }

    FocentraDialog(
        title = if (existing == null) "New Custom List" else "Edit Custom List",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val saved = (existing ?: CustomBlockListEntity(name = "")).copy(
                        name = name.trim(),
                        description = description.trim(),
                        packagesCsv = FocusShieldEngine.toPackagesCsv(selectedPkgs)
                    )
                    onSave(saved)
                },
                modifier = Modifier.testTag("save_custom_list_button")
            ) {
                Text("Save List")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        FocentraTextField(
            value = name,
            onValueChange = { name = it },
            label = "List name (e.g., Exam Week)"
        )
        FocentraTextField(
            value = description,
            onValueChange = { description = it },
            label = "Description (optional)"
        )
        HorizontalDivider(color = FocentraThemeTokens.colors.cardBorder)
        Text(
            "Select apps (${selectedPkgs.size} chosen)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        FocentraTextField(
            value = search,
            onValueChange = { search = it },
            label = "Filter apps"
        )
        if (filteredApps.isEmpty()) {
            Text(
                "No launchable apps matched your filter.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                filteredApps.take(40).forEach { app ->
                    val checked = app.packageName in selectedPkgs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedPkgs = if (checked) selectedPkgs - app.packageName else selectedPkgs + app.packageName
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShieldAppIcon(app.packageName, app.category, app.label, size = 32.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                categoryDisplayLabel(app.category),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { nowChecked ->
                                selectedPkgs = if (nowChecked) selectedPkgs + app.packageName else selectedPkgs - app.packageName
                            }
                        )
                    }
                }
                if (filteredApps.size > 40) {
                    Text(
                        "Showing first 40 apps. Use the filter box above to find others.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockingScheduleDialog(
    existing: BlockingScheduleEntity?,
    customLists: List<CustomBlockListEntity>,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (BlockingScheduleEntity) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    var title by remember(existing) { mutableStateOf(existing?.title ?: "Evening Study Block") }
    var startHourText by remember(existing) { mutableStateOf((existing?.startHour ?: 17).toString()) }
    var startMinText by remember(existing) { mutableStateOf((existing?.startMinute ?: 0).toString().padStart(2, '0')) }
    var endHourText by remember(existing) { mutableStateOf((existing?.endHour ?: 20).toString()) }
    var endMinText by remember(existing) { mutableStateOf((existing?.endMinute ?: 0).toString().padStart(2, '0')) }
    var daysMask by remember(existing) { mutableIntStateOf(existing?.daysMask ?: 0b1111111) }

    // Target assignment mode: "GLOBAL", "LIST", or "APPS"
    val initialMode = when {
        existing?.customListId != null -> "LIST"
        existing != null && existing.blockedPackagesCsv.isNotBlank() -> "APPS"
        else -> "GLOBAL"
    }
    var targetMode by remember(existing) { mutableStateOf(initialMode) }
    var selectedListId by remember(existing) {
        mutableStateOf(existing?.customListId ?: customLists.firstOrNull()?.id)
    }
    var selectedPkgs by remember(existing) {
        mutableStateOf(existing?.let { FocusShieldEngine.parsePackagesCsv(it.blockedPackagesCsv) } ?: emptySet())
    }
    var appFilter by remember { mutableStateOf("") }
    val filteredApps = remember(installedApps, appFilter) {
        if (appFilter.isBlank()) installedApps
        else installedApps.filter { it.label.contains(appFilter, ignoreCase = true) }
    }

    FocentraDialog(
        title = if (existing == null) "New Blocking Schedule" else "Edit Blocking Schedule",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && (daysMask and 0b1111111) != 0,
                onClick = {
                    val sH = (startHourText.toIntOrNull() ?: 17).coerceIn(0, 23)
                    val sM = (startMinText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val eH = (endHourText.toIntOrNull() ?: 20).coerceIn(0, 23)
                    val eM = (endMinText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val saved = (existing ?: BlockingScheduleEntity(title = "")).copy(
                        title = title.trim(),
                        startHour = sH,
                        startMinute = sM,
                        endHour = eH,
                        endMinute = eM,
                        daysMask = daysMask,
                        customListId = if (targetMode == "LIST") selectedListId else null,
                        blockedPackagesCsv = if (targetMode == "APPS") FocusShieldEngine.toPackagesCsv(selectedPkgs) else "",
                        isEnabled = existing?.isEnabled ?: true
                    )
                    onSave(saved)
                },
                modifier = Modifier.testTag("save_blocking_schedule_button")
            ) {
                Text("Save Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        FocentraTextField(
            value = title,
            onValueChange = { title = it },
            label = "Schedule Name"
        )
        Text("Start Time (24h)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocentraTextField(
                value = startHourText,
                onValueChange = { startHourText = it.filter { ch -> ch.isDigit() }.take(2) },
                label = "Hour (0–23)",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            FocentraTextField(
                value = startMinText,
                onValueChange = { startMinText = it.filter { ch -> ch.isDigit() }.take(2) },
                label = "Min (0–59)",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }
        Text("End Time (24h — overnight supported)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocentraTextField(
                value = endHourText,
                onValueChange = { endHourText = it.filter { ch -> ch.isDigit() }.take(2) },
                label = "Hour (0–23)",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            FocentraTextField(
                value = endMinText,
                onValueChange = { endMinText = it.filter { ch -> ch.isDigit() }.take(2) },
                label = "Min (0–59)",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        HorizontalDivider(color = ext.cardBorder)
        Text("Repeat Days", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FocentraChip(label = "Daily", selected = daysMask == 0b1111111, onClick = { daysMask = 0b1111111 })
            FocentraChip(label = "Weekdays", selected = daysMask == 0b0011111, onClick = { daysMask = 0b0011111 })
            FocentraChip(label = "Weekends", selected = daysMask == 0b1100000, onClick = { daysMask = 0b1100000 })
        }
        val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            dayLabels.forEachIndexed { idx, lbl ->
                val selected = ((daysMask shr idx) and 1) == 1
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary else ext.bgTop)
                        .border(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            daysMask = daysMask xor (1 shl idx)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Text(
            FocusShieldEngine.formatDaysMask(daysMask),
            style = MaterialTheme.typography.labelSmall,
            color = if ((daysMask and 0b1111111) == 0) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider(color = ext.cardBorder)
        Text("Apps to Restrict", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FocentraChip(label = "Focus List", selected = targetMode == "GLOBAL", onClick = { targetMode = "GLOBAL" })
            if (customLists.isNotEmpty()) {
                FocentraChip(label = "Custom List", selected = targetMode == "LIST", onClick = {
                    targetMode = "LIST"
                    if (selectedListId == null) selectedListId = customLists.firstOrNull()?.id
                })
            }
            FocentraChip(label = "Pick Apps", selected = targetMode == "APPS", onClick = { targetMode = "APPS" })
        }

        when (targetMode) {
            "GLOBAL" -> {
                Text(
                    "Uses the apps currently marked as blocked during focus sessions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            "LIST" -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customLists.forEach { list ->
                        val count = FocusShieldEngine.parsePackagesCsv(list.packagesCsv).size
                        FocentraChip(
                            label = "${list.name} ($count)",
                            selected = selectedListId == list.id,
                            onClick = { selectedListId = list.id },
                            showCheck = true
                        )
                    }
                }
            }
            "APPS" -> {
                FocentraTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    label = "Filter apps (${selectedPkgs.size} chosen)"
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    filteredApps.take(25).forEach { app ->
                        val checked = app.packageName in selectedPkgs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    selectedPkgs = if (checked) selectedPkgs - app.packageName else selectedPkgs + app.packageName
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ShieldAppIcon(app.packageName, app.category, app.label, size = 28.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                app.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { nowChecked ->
                                    selectedPkgs = if (nowChecked) selectedPkgs + app.packageName else selectedPkgs - app.packageName
                                }
                            )
                        }
                    }
                    if (filteredApps.size > 25) {
                        Text(
                            "Showing first 25 apps. Filter above to pick others.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
