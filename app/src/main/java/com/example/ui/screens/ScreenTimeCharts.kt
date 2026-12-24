package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.AnalyticsDateRange
import com.example.domain.AnalyticsInsight
import com.example.domain.AnalyticsSeriesPoint
import com.example.domain.AppLimitProgressItem
import com.example.domain.AppUsageSort
import com.example.domain.CategoryUsageSummary
import com.example.domain.MeasuredAppUsage
import com.example.domain.StudyVsDistractionSummary
import com.example.domain.TimeUtils
import com.example.domain.UsageComparison
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun UsageAccessDisclosureDialog(
    onDismiss: () -> Unit,
    onContinueToSettings: () -> Unit
) {
    FocentraDialog(
        title = "Usage Access Permission",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = onContinueToSettings,
                modifier = Modifier.testTag("confirm_usage_access_button")
            ) {
                Text("Open Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not Now") }
        }
    ) {
        Text(
            "Focentra reads app usage only after you grant Usage Access in Android Settings.\n\n" +
                "• Shows actual screen time, category totals, and daily limits.\n" +
                "• Stays private on your device and is never uploaded.\n" +
                "• You can turn this off anytime in Android Settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AnalyticsSeriesBarChart(
    points: List<AnalyticsSeriesPoint>,
    accentColor: Color,
    height: Dp = 140.dp,
    emptyMessage: String = "No data yet."
) {
    val ext = FocentraThemeTokens.colors
    val hasAnyValue = points.any { it.value > 0f }
    if (points.isEmpty() || !hasAnyValue) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height * 0.65f)
                .clip(RoundedCornerShape(14.dp))
                .background(ext.bgTop),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        return
    }

    val maxVal = (points.maxOfOrNull { it.value } ?: 1f).coerceAtLeast(1f)
    val isDense = points.size > 10

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Peak: ${TimeUtils.formatDurationMinutes(maxVal.toInt())}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = ext.textMuted
            )
            Text(
                text = "Total: ${TimeUtils.formatDurationMinutes(points.sumOf { it.value.toInt() })}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = accentColor
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val count = points.size
            val slotW = size.width / count
            val barW = if (isDense) {
                (slotW * 0.68f).coerceIn(2.dp.toPx(), 12.dp.toPx())
            } else {
                (slotW * 0.48f).coerceAtMost(32.dp.toPx())
            }
            val maxBarH = size.height - 6.dp.toPx()

            drawLine(
                color = ext.divider,
                start = Offset(0f, size.height - maxBarH * 0.5f),
                end = Offset(size.width, size.height - maxBarH * 0.5f),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = ext.cardBorder,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1.dp.toPx()
            )

            points.forEachIndexed { idx, pt ->
                val ratio = (pt.value / maxVal).coerceIn(0f, 1f)
                val x = idx * slotW + (slotW - barW) / 2f
                val corner = if (isDense) 3.dp.toPx() else 7.dp.toPx()
                drawRoundRect(
                    color = if (ext.isDark) Color.White.copy(alpha = 0.05f) else ext.ringTrack,
                    topLeft = Offset(x, size.height - maxBarH),
                    size = Size(barW, maxBarH),
                    cornerRadius = CornerRadius(corner, corner)
                )
                if (pt.value > 0f) {
                    val barH = (maxBarH * ratio).coerceAtLeast(6.dp.toPx())
                    val y = size.height - barH
                    val highlightTop = androidx.compose.ui.graphics.lerp(accentColor, Color.White, 0.24f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                highlightTop,
                                accentColor,
                                accentColor.copy(alpha = 0.35f)
                            ),
                            startY = y,
                            endY = size.height
                        ),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(corner, corner)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { pt ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isDense && pt.valueLabel.isNotBlank()) {
                        Text(
                            text = pt.valueLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (pt.value > 0f) MaterialTheme.colorScheme.onBackground else ext.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                    if (pt.label.isNotBlank()) {
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScreenTimeDashboardCard(
    hasAccess: Boolean,
    range: AnalyticsDateRange,
    categorySummary: CategoryUsageSummary,
    dailyComparison: UsageComparison,
    onRequestPermission: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraCard(elevated = true, highlightedBorder = hasAccess) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                FocentraIconWell(icon = Icons.Default.QueryStats, size = 38.dp, iconSize = 19.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        "Screen Time",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        if (hasAccess) "Device usage" else "Permission needed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusPill(
                text = if (hasAccess) "Live" else "Off",
                color = if (hasAccess) MaterialTheme.colorScheme.primary else ext.warning
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (!hasAccess) {
            Text(
                "Allow Usage Access to see app usage and daily limits on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            FocentraSecondaryButton(
                text = "Enable Usage Access",
                tint = MaterialTheme.colorScheme.primary,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                onClick = onRequestPermission
            )
        } else {
            if (range == AnalyticsDateRange.TODAY && dailyComparison.hasBaselineData) {
                val isDown = dailyComparison.deltaMinutes <= 0
                val deltaColor = if (isDown) MaterialTheme.colorScheme.primary else ext.warning
                val absDiff = kotlin.math.abs(dailyComparison.deltaMinutes)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(deltaColor.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        if (isDown) Icons.Default.TrendingDown else Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = deltaColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (absDiff == 0) "Same as yesterday"
                        else "${TimeUtils.formatDurationMinutes(absDiff)} ${if (isDown) "less" else "more"} vs yesterday",
                        style = MaterialTheme.typography.labelSmall,
                        color = deltaColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile("Social", categorySummary.socialMinutes, ext.warning, Modifier.weight(1f))
                MetricTile("Video", categorySummary.entertainmentMinutes, ext.info, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile("Gaming", categorySummary.gamingMinutes, ext.danger, Modifier.weight(1f))
                MetricTile("Shield Apps", categorySummary.selectedAppsMinutes, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    minutes: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ext.bgTop)
            .border(1.dp, ext.cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = TimeUtils.formatDurationMinutes(minutes),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum"
            ),
            color = accent
        )
    }
}

@Composable
fun StudyVsDistractionCard(
    summary: StudyVsDistractionSummary,
    range: AnalyticsDateRange
) {
    val ext = FocentraThemeTokens.colors
    FocentraCard(elevated = true) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FocentraIconWell(icon = Icons.Default.Balance, size = 36.dp, iconSize = 18.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Study vs Distraction",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    range.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        val denominator = maxOf(
            summary.timerRecordedStudyMinutes,
            summary.measuredScreenTimeMinutes,
            1
        ).toFloat()

        ComparisonBarRow(
            label = "Focus study",
            minutes = summary.timerRecordedStudyMinutes,
            progress = summary.timerRecordedStudyMinutes / denominator,
            color = MaterialTheme.colorScheme.primary
        )
        if (summary.hasUsageAccess) {
            Spacer(modifier = Modifier.height(8.dp))
            ComparisonBarRow(
                label = "Screen time",
                minutes = summary.measuredScreenTimeMinutes,
                progress = summary.measuredScreenTimeMinutes / denominator,
                color = ext.info
            )
            Spacer(modifier = Modifier.height(8.dp))
            ComparisonBarRow(
                label = "Distracting apps",
                minutes = summary.distractingAppMinutes,
                progress = summary.distractingAppMinutes / denominator,
                color = ext.warning
            )
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Enable Usage Access to compare app usage with focus sessions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Based on focus timer sessions.",
            style = MaterialTheme.typography.labelSmall,
            color = ext.textMuted
        )
    }
}

@Composable
private fun ComparisonBarRow(
    label: String,
    minutes: Int,
    progress: Float,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                TimeUtils.formatDurationMinutes(minutes),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
        FocentraProgressBar(progress = progress.coerceIn(0f, 1f), height = 6.dp, accentColor = color)
    }
}

@Composable
fun UsageLimitsStatusCard(
    limits: List<AppLimitProgressItem>,
    hasUsageAccess: Boolean,
    onManageLimits: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                FocentraIconWell(icon = Icons.Default.HourglassTop, size = 36.dp, iconSize = 18.dp, tint = ext.warning)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("App Limits", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text("Daily allowance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = onManageLimits) { Text("Manage") }
        }
        Spacer(modifier = Modifier.height(10.dp))
        when {
            limits.isEmpty() -> {
                Text(
                    "No daily limits set.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            !hasUsageAccess -> {
                Text(
                    "Enable Usage Access to track daily limits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    limits.forEach { item ->
                        val over = item.overByMinutes > 0
                        val barColor = if (over) ext.danger else MaterialTheme.colorScheme.primary
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ShieldAppIcon(item.packageName, item.category, item.appLabel, size = 34.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        item.appLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (over) "Over by ${TimeUtils.formatDurationMinutes(item.overByMinutes)}"
                                        else "${TimeUtils.formatDurationMinutes(item.remainingMinutes)} left",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = barColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                FocentraProgressBar(progress = item.progress, height = 5.dp, accentColor = barColor)
                                Text(
                                    "Used ${TimeUtils.formatDurationMinutes(item.usedMinutes)} / Limit ${TimeUtils.formatDurationMinutes(item.limitMinutes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUsageBreakdownCard(
    apps: List<MeasuredAppUsage>,
    sort: AppUsageSort,
    onSortChange: (AppUsageSort) -> Unit,
    hasUsageAccess: Boolean,
    range: AnalyticsDateRange
) {
    val ext = FocentraThemeTokens.colors
    val maxMins = (apps.maxOfOrNull { it.totalMinutes } ?: 1).coerceAtLeast(1)

    FocentraCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FocentraIconWell(icon = Icons.Default.BarChart, size = 36.dp, iconSize = 18.dp, tint = ext.info)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "App Usage",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    if (hasUsageAccess) "${apps.size} apps" else "Permission needed",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppUsageSort.entries.forEach { option ->
                FocentraChip(
                    label = option.label,
                    selected = sort == option,
                    onClick = { onSortChange(option) }
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        when {
            !hasUsageAccess -> {
                Text(
                    "Enable Usage Access to view app usage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            apps.isEmpty() -> {
                Text(
                    "No app usage yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    apps.take(15).forEach { app ->
                        val accent = when (app.category) {
                            "SOCIAL" -> ext.warning
                            "ENTERTAINMENT" -> ext.info
                            "GAMES" -> ext.danger
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ShieldAppIcon(app.packageName, app.category, app.appLabel, size = 38.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        app.appLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        TimeUtils.formatDurationMinutes(app.totalMinutes),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = accent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    categoryDisplayLabel(app.category),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textMuted
                                )
                                FocentraProgressBar(
                                    progress = app.totalMinutes.toFloat() / maxMins,
                                    height = 4.dp,
                                    accentColor = accent
                                )
                            }
                        }
                    }
                    if (apps.size > 15) {
                        Text(
                            "Showing top 15 of ${apps.size} measured apps.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalizedInsightsCard(insights: List<AnalyticsInsight>) {
    val ext = FocentraThemeTokens.colors
    FocentraCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FocentraIconWell(icon = Icons.Default.AutoAwesome, size = 36.dp, iconSize = 18.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text("Observations", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                Text("From your activity", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (insights.isEmpty()) {
            Text(
                "Complete a few sessions to see trends.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                insights.forEachIndexed { idx, insight ->
                    val pillColor = when (insight.tone) {
                        "POSITIVE" -> MaterialTheme.colorScheme.primary
                        "WARNING" -> ext.warning
                        else -> ext.info
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.bgTop)
                            .border(1.dp, ext.cardBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        StatusPill(text = insight.title, color = pillColor)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            insight.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (idx < insights.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = ext.divider)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = ext.textMuted, modifier = Modifier.size(14.dp))
            Text(
                "Stays private on your device.",
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted
            )
        }
    }
}
