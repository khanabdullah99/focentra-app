package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.ArenaReportDoc
import com.example.domain.ArenaSocialEngine
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBottomSheet
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens

/**
 * Protected Moderator Review Sheet.
 * Only rendered when server-assigned /arena_moderators/{uid} exists (never client-writable).
 */
@Composable
fun ArenaModerationSheet(
    reports: List<ArenaReportDoc>,
    onReview: (reportId: String, status: String, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraBottomSheet(title = "Moderator Safety Review", onDismiss = onDismiss) {
        Text(
            "Authorized moderator view. Review submitted reports and record moderation outcomes.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        if (reports.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Shield,
                title = "No reports pending",
                description = "All submitted safety reports will appear here."
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                reports.forEach { report ->
                    var note by remember(report.id) { mutableStateOf(report.moderatorNote.orEmpty()) }
                    FocentraCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${report.contentType ?: "USER"} • ${report.reason}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                text = report.status,
                                color = when (report.status) {
                                    "ACTION_TAKEN" -> ext.danger
                                    "REVIEWED" -> MaterialTheme.colorScheme.primary
                                    "DISMISSED" -> ext.textMuted
                                    else -> ext.warning
                                }
                            )
                        }
                        if (!report.note.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(report.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val ts = report.createdAt?.toDate()?.time ?: 0L
                        if (ts > 0L) {
                            Text(ArenaSocialEngine.formatRelativeTime(ts), style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }
                        Spacer(Modifier.height(6.dp))
                        FocentraTextField(
                            value = note,
                            onValueChange = { if (it.length <= 300) note = it },
                            label = "Moderator note"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TextButton(onClick = { onReview(report.id, "REVIEWED", note.ifBlank { null }) }) { Text("Reviewed") }
                            TextButton(onClick = { onReview(report.id, "ACTION_TAKEN", note.ifBlank { null }) }) { Text("Action", color = ext.danger) }
                            TextButton(onClick = { onReview(report.id, "DISMISSED", note.ifBlank { null }) }) { Text("Dismiss", color = ext.textMuted) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
