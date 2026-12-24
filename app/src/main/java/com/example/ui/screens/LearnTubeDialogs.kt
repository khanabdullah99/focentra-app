package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChapterEntity
import com.example.data.local.SavedStudyVideoEntity
import com.example.data.local.SubjectEntity
import com.example.domain.StudyCategoryMeta
import com.example.domain.YouTubeLinkType
import com.example.domain.YouTubeStudyEngine
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyResourceEditorDialog(
    initial: SavedStudyVideoEntity?,
    defaultSubject: String,
    categories: List<StudyCategoryMeta>,
    roomSubjects: List<SubjectEntity>,
    roomChapters: List<ChapterEntity>,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        channel: String,
        url: String,
        preferredType: YouTubeLinkType?,
        subject: String,
        chapter: String,
        notes: String,
        isCompleted: Boolean
    ) -> Result<String>
) {
    val context = LocalContext.current
    val ext = FocentraThemeTokens.colors

    var url by remember(initial?.id) { mutableStateOf(initial?.url.orEmpty()) }
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var channel by remember(initial?.id) { mutableStateOf(initial?.channelName.orEmpty()) }
    var subject by remember(initial?.id) {
        mutableStateOf(
            initial?.subjectName?.ifBlank { null }
                ?: defaultSubject.ifBlank { categories.firstOrNull()?.name ?: "Mathematics" }
        )
    }
    var chapter by remember(initial?.id) { mutableStateOf(initial?.chapterName.orEmpty()) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var isCompleted by remember(initial?.id) { mutableStateOf(initial?.isCompleted ?: false) }
    var preferPlaylist by remember(initial?.id) {
        mutableStateOf(initial != null && YouTubeStudyEngine.itemType(initial) == YouTubeLinkType.PLAYLIST)
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedPreview = remember(url, preferPlaylist) {
        if (url.isBlank()) null
        else YouTubeStudyEngine.parseYouTubeUrl(
            url,
            preferredType = if (preferPlaylist) YouTubeLinkType.PLAYLIST else null
        )
    }

    val matchingSubjectId = remember(subject, roomSubjects) {
        roomSubjects.find { it.name.equals(subject, ignoreCase = true) }?.id
    }
    val suggestedChapters = remember(matchingSubjectId, roomChapters) {
        if (matchingSubjectId == null) emptyList()
        else roomChapters.filter { it.subjectId == matchingSubjectId }.map { it.name }.take(6)
    }

    FocentraDialog(
        title = if (initial == null) "Save Educational Link" else "Edit Study Resource",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val result = onSave(
                        title,
                        channel,
                        url,
                        if (preferPlaylist) YouTubeLinkType.PLAYLIST else null,
                        subject,
                        chapter,
                        notes,
                        isCompleted
                    )
                    if (result.isSuccess) {
                        onDismiss()
                    } else {
                        errorMsg = result.exceptionOrNull()?.message ?: "Could not save this link."
                    }
                },
                modifier = Modifier.testTag("learntube_save_button")
            ) {
                Text(if (initial == null) "Save" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        // URL input + Paste helper
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FocentraTextField(
                value = url,
                onValueChange = {
                    url = it
                    errorMsg = null
                },
                label = "YouTube Video, Playlist, or Channel URL",
                modifier = Modifier
                    .weight(1f)
                    .testTag("learntube_url_input")
            )
            IconButton(
                onClick = {
                    val clip = context.getSystemService(ClipboardManager::class.java)
                        ?.primaryClip
                        ?.getItemAt(0)
                        ?.coerceToText(context)
                        ?.toString()
                        ?.trim()
                    if (!clip.isNullOrBlank()) {
                        url = clip
                        errorMsg = null
                    }
                },
                modifier = Modifier.testTag("learntube_paste_button")
            ) {
                Icon(
                    Icons.Default.ContentPaste,
                    contentDescription = "Paste URL from clipboard",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Live URL detection feedback
        if (parsedPreview != null) {
            if (parsedPreview.isValid) {
                val (typeIcon, typeColor) = when (parsedPreview.type) {
                    YouTubeLinkType.VIDEO -> Icons.Default.PlayCircle to MaterialTheme.colorScheme.primary
                    YouTubeLinkType.PLAYLIST -> Icons.Default.PlaylistPlay to ext.info
                    YouTubeLinkType.CHANNEL -> Icons.Default.AccountCircle to ext.highlight
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = "${parsedPreview.type.label} detected",
                        color = typeColor,
                        icon = typeIcon
                    )
                    if (parsedPreview.isShortsUrl) {
                        StatusPill(
                            text = "Shorts link",
                            color = ext.warning,
                            icon = Icons.Default.WarningAmber
                        )
                    }
                }
                if (parsedPreview.isShortsUrl) {
                    Text(
                        "Heads up: This is a Shorts URL. It will be saved as a standard video link so it opens directly without the Shorts feed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.warning
                    )
                }
                if (parsedPreview.secondaryPlaylistId.isNotEmpty() || preferPlaylist) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { preferPlaylist = !preferPlaylist }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = preferPlaylist,
                            onCheckedChange = { preferPlaylist = it }
                        )
                        Text(
                            "Save the full playlist instead of just this video",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = ext.danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        parsedPreview.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.danger
                    )
                }
            }
        }

        FocentraTextField(
            value = title,
            onValueChange = {
                title = it
                errorMsg = null
            },
            label = "Custom Title",
            modifier = Modifier.testTag("learntube_title_input")
        )
        FocentraTextField(
            value = channel,
            onValueChange = { channel = it },
            label = "Channel / Educator Name (optional)"
        )

        Text(
            "Subject Category",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                FocentraChip(
                    label = cat.name,
                    selected = subject.equals(cat.name, ignoreCase = true),
                    onClick = { subject = cat.name }
                )
            }
        }

        FocentraTextField(
            value = chapter,
            onValueChange = { chapter = it },
            label = "Chapter or Topic (optional)"
        )
        if (suggestedChapters.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestedChapters.forEach { chName ->
                    FocentraChip(
                        label = chName,
                        selected = chapter.equals(chName, ignoreCase = true),
                        onClick = { chapter = chName }
                    )
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Personal Notes (stored offline)") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.cardBorder,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                focusedContainerColor = ext.bgTop,
                unfocusedContainerColor = ext.bgTop,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("learntube_notes_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { isCompleted = !isCompleted }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isCompleted,
                onCheckedChange = { isCompleted = it }
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (isCompleted) MaterialTheme.colorScheme.primary else ext.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                "Mark as completed",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (!errorMsg.isNullOrBlank()) {
            Text(
                errorMsg.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = ext.danger,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun CustomCategoryDialog(
    customCategories: List<String>,
    onAddCategory: (String) -> Result<String>,
    onRemoveCategory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    var input by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    FocentraDialog(
        title = "Custom Categories",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val res = onAddCategory(input)
                    if (res.isSuccess) {
                        input = ""
                        errorMsg = null
                    } else {
                        errorMsg = res.exceptionOrNull()?.message
                    }
                },
                modifier = Modifier.testTag("learntube_add_category_confirm")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    ) {
        Text(
            "Built-in subjects (Mathematics, Physics, Chemistry, Biology, English, History, Geography, Computer Science) are always included.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FocentraTextField(
            value = input,
            onValueChange = {
                input = it
                errorMsg = null
            },
            label = "New Category (e.g., Economics, Sanskrit)",
            modifier = Modifier.testTag("learntube_category_input")
        )
        if (!errorMsg.isNullOrBlank()) {
            Text(
                errorMsg.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = ext.danger
            )
        }
        if (customCategories.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Your custom categories",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                customCategories.forEach { cat ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ext.bgTop
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                cat,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = { onRemoveCategory(cat) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Remove category $cat",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteStudyResourceDialog(
    item: SavedStudyVideoEntity,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    FocentraDialog(
        title = "Remove Saved Item?",
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.dangerContainer,
                    contentColor = ext.danger
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp)
            ) {
                Text("Remove")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        Text(
            "\"${item.title}\" and its offline study notes will be removed from your Study Library.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
