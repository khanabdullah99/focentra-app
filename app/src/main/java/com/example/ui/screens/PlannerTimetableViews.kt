package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.SubjectEntity
import com.example.domain.MonthCalendarDay
import com.example.domain.PlannerEngine
import com.example.domain.ScheduledOccurrence
import com.example.domain.TimeUtils
import com.example.ui.components.FocentraCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun PlannerDateNavigatorBar(
    label: String,
    isTodayHighlighted: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJumpToday: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ext.card)
            .border(1.dp, ext.cardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPrev, modifier = Modifier.testTag("planner_date_prev")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous", tint = MaterialTheme.colorScheme.onBackground)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onJumpToday)
                .padding(vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!isTodayHighlighted) {
                Text(
                    "Tap to jump to today",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        IconButton(onClick = onNext, modifier = Modifier.testTag("planner_date_next")) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
fun WeeklyDayStrip(
    weekKeys: List<String>,
    selectedDateKey: String,
    allBlocks: List<ScheduleBlockEntity>,
    restDaysMask: Int,
    onSelectDate: (String) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val today = PlannerEngine.todayKey()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        weekKeys.forEach { key ->
            val selected = key == selectedDateKey
            val isToday = key == today
            val isRest = PlannerEngine.isRestDay(key, restDaysMask)
            val blocks = PlannerEngine.blocksForDate(allBlocks, key)
            val doneCount = blocks.count { PlannerEngine.isCompletedOn(it, key) }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        when {
                            selected -> MaterialTheme.colorScheme.primary
                            isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else -> ext.card
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = when {
                            selected -> MaterialTheme.colorScheme.primary
                            isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else -> ext.cardBorder
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelectDate(key) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    PlannerEngine.shortDayLabel(key).take(2).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    PlannerEngine.dayNumberOfMonth(key).toString(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (blocks.isNotEmpty()) {
                        val dotColor = when {
                            selected -> MaterialTheme.colorScheme.onPrimary
                            doneCount == blocks.size -> MaterialTheme.colorScheme.primary
                            else -> ext.info
                        }
                        repeat(blocks.size.coerceAtMost(3)) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    } else if (isRest) {
                        Text(
                            "R",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else ext.textMuted
                        )
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyCalendarGrid(
    days: List<MonthCalendarDay>,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val headers = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    FocentraCard {
        Row(modifier = Modifier.fillMaxWidth()) {
            headers.forEach { day ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        day,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        days.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { cell ->
                    val selected = cell.dateKey == selectedDateKey
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    selected -> MaterialTheme.colorScheme.primary
                                    cell.isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    cell.isRestDay && cell.isCurrentMonth -> ext.cardElevated
                                    else -> Color.Transparent
                                }
                            )
                            .border(
                                width = if (cell.isToday && !selected) 1.dp else 0.dp,
                                color = if (cell.isToday && !selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectDate(cell.dateKey) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                cell.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = if (selected || cell.isToday) FontWeight.Bold else FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = when {
                                    selected -> MaterialTheme.colorScheme.onPrimary
                                    !cell.isCurrentMonth -> ext.textMuted.copy(alpha = 0.45f)
                                    else -> MaterialTheme.colorScheme.onBackground
                                }
                            )
                            if (cell.sessionCount > 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val dotColor = when {
                                        selected -> MaterialTheme.colorScheme.onPrimary
                                        cell.completedCount == cell.sessionCount -> MaterialTheme.colorScheme.primary
                                        cell.hasHighPriority -> ext.warning
                                        else -> ext.info
                                    }
                                    repeat(cell.sessionCount.coerceAtMost(3)) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerSessionCard(
    occurrence: ScheduledOccurrence,
    subjects: List<SubjectEntity>,
    onStartFocus: () -> Unit,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val block = occurrence.block
    val subjectColor = subjects.find {
        it.id == block.subjectId || it.name.equals(block.subjectName, ignoreCase = true)
    }?.colorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

    val stripeColor = when {
        occurrence.isCompleted -> MaterialTheme.colorScheme.primary
        occurrence.isInProgress -> MaterialTheme.colorScheme.primary
        occurrence.isMissed -> ext.warning
        else -> subjectColor
    }

    FocentraCard(
        elevated = !occurrence.isCompleted,
        highlightedBorder = occurrence.isInProgress || occurrence.isCompleted,
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(stripeColor)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        PlannerEngine.formatRange(block),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (occurrence.isMissed) ext.warning else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "${block.durationMinutes}m",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    block.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (occurrence.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (occurrence.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    buildString {
                        append(block.subjectName)
                        if (block.chapterName.isNotBlank()) append(" • ${block.chapterName}")
                        if (block.taskTitle.isNotBlank() && block.taskTitle != block.title) append(" • ${block.taskTitle}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (block.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        block.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(
                        text = when (block.sessionKind) {
                            "REVISION" -> "Revision"
                            "PRACTICE" -> "Practice Qs"
                            else -> "Study"
                        },
                        color = when (block.sessionKind) {
                            "REVISION" -> ext.info
                            "PRACTICE" -> Color(0xFFB388FF)
                            else -> subjectColor
                        }
                    )
                    StatusPill(
                        text = block.priority,
                        color = when (block.priority) {
                            "HIGH" -> ext.danger
                            "LOW" -> ext.info
                            else -> ext.warning
                        }
                    )
                    StatusPill(
                        text = PlannerEngine.repeatRuleLabel(block),
                        icon = Icons.Default.Repeat
                    )
                    if (occurrence.isInProgress) {
                        StatusPill(text = "Now", color = MaterialTheme.colorScheme.primary)
                    } else if (occurrence.isMissed) {
                        StatusPill(text = "Needs reschedule", color = ext.warning, icon = Icons.Default.Restore)
                    }
                }
            }
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier.testTag("planner_toggle_complete_${block.id}")
            ) {
                Icon(
                    if (occurrence.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (occurrence.isCompleted) "Mark incomplete" else "Mark completed",
                    tint = if (occurrence.isCompleted) MaterialTheme.colorScheme.primary else ext.textMuted
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!occurrence.isCompleted) {
                Button(
                    onClick = onStartFocus,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("planner_start_focus_${block.id}")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Focus Now", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                TextButton(onClick = onToggleComplete) {
                    Text("Completed", color = MaterialTheme.colorScheme.primary)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onReschedule, modifier = Modifier.testTag("planner_reschedule_${block.id}")) {
                    Icon(
                        if (occurrence.isMissed) Icons.Default.Restore else Icons.Default.CalendarToday,
                        contentDescription = "Reschedule session",
                        tint = if (occurrence.isMissed) ext.warning else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.testTag("planner_edit_${block.id}")) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit session", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("planner_delete_${block.id}")) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete session", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun MissedRecoveryBanner(
    missedCount: Int,
    onReviewMissed: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ext.warning.copy(alpha = 0.12f))
            .border(1.dp, ext.warning.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            .clickable(onClick = onReviewMissed)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Restore, contentDescription = null, tint = ext.warning, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "$missedCount session(s) ready to reschedule",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                "Plans shift — pick a fresh slot that works for you. Tap to reschedule.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ext.warning)
    }
}

@Composable
fun DaySummaryStrip(
    occurrences: List<ScheduledOccurrence>
) {
    val ext = FocentraThemeTokens.colors
    val plannedMin = occurrences.sumOf { it.block.durationMinutes }
    val doneMin = occurrences.filter { it.isCompleted }.sumOf { it.block.durationMinutes }
    val doneCount = occurrences.count { it.isCompleted }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TaskMetricPill("Planned", TimeUtils.formatDurationMinutes(plannedMin), MaterialTheme.colorScheme.onBackground, Modifier.weight(1f))
        TaskMetricPill("Done", "$doneCount/${occurrences.size}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        TaskMetricPill("Left", TimeUtils.formatDurationMinutes((plannedMin - doneMin).coerceAtLeast(0)), if (plannedMin > doneMin) ext.info else MaterialTheme.colorScheme.primary, Modifier.weight(1f))
    }
}
