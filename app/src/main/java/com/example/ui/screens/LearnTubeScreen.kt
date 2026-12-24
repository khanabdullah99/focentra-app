package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SavedStudyVideoEntity
import com.example.domain.StudyLibraryCollection
import com.example.domain.StudyLibraryFilter
import com.example.domain.YouTubeLinkType
import com.example.domain.YouTubeShieldStatus
import com.example.domain.YouTubeStudyEngine
import com.example.ui.FocentraViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectIconBadge
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens

@Composable
fun LearnTubeScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val ext = FocentraThemeTokens.colors

    val videos by vm.savedVideos.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val chapters by vm.chapters.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val timer by vm.persistedTimer.collectAsStateWithLifecycle()
    val blockedRules by vm.blockedAppRules.collectAsStateWithLifecycle()
    val blockingSchedules by vm.blockingSchedules.collectAsStateWithLifecycle()
    val customLists by vm.customBlockLists.collectAsStateWithLifecycle()
    val serviceHealth by vm.serviceHealth.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(StudyLibraryFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    var showEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<SavedStudyVideoEntity?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<SavedStudyVideoEntity?>(null) }

    val customCategories = remember(prefs.customStudyCategoriesCsv) {
        YouTubeStudyEngine.parseCustomCategoriesCsv(prefs.customStudyCategoriesCsv)
    }

    val allCategories = remember(prefs.customStudyCategoriesCsv, subjects, videos) {
        YouTubeStudyEngine.mergeCategories(
            customCategoriesCsv = prefs.customStudyCategoriesCsv,
            roomSubjects = subjects.map { it.name to (it.iconKey to it.colorHex) },
            savedItemSubjects = videos.map { it.subjectName }
        )
    }

    val stats = remember(videos) { YouTubeStudyEngine.computeStats(videos) }
    val collections = remember(allCategories, videos) {
        YouTubeStudyEngine.buildCollections(allCategories, videos)
    }
    val recentItems = remember(videos) { YouTubeStudyEngine.recentlyOpenedItems(videos, limit = 6) }
    val filteredItems = remember(videos, activeFilter, selectedCategory, searchQuery) {
        YouTubeStudyEngine.filterAndSort(videos, activeFilter, selectedCategory, searchQuery)
    }

    val shieldStatus = remember(prefs, timer, blockedRules, blockingSchedules, customLists, serviceHealth.isBound) {
        YouTubeStudyEngine.evaluateYouTubeShieldStatus(
            prefs = prefs,
            timer = timer,
            blockedRules = blockedRules,
            schedules = blockingSchedules,
            customLists = customLists,
            isAccessibilityBound = serviceHealth.isBound
        )
    }

    val openItem: (SavedStudyVideoEntity) -> Unit = { item ->
        val launched = vm.openStudyLibraryItem(item)
        if (!launched) {
            Toast.makeText(
                context,
                "Could not open this link. Verify it is a valid YouTube URL.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    if (showEditor) {
        StudyResourceEditorDialog(
            initial = editingItem,
            defaultSubject = selectedCategory ?: subjects.firstOrNull()?.name ?: "Mathematics",
            categories = allCategories,
            roomSubjects = subjects,
            roomChapters = chapters,
            onDismiss = {
                showEditor = false
                editingItem = null
            },
            onSave = { title, channel, url, preferredType, subject, chapter, notes, isCompleted ->
                vm.saveStudyLibraryItem(
                    existingId = editingItem?.id,
                    title = title,
                    channelName = channel,
                    rawUrl = url,
                    preferredType = preferredType,
                    subjectName = subject,
                    chapterName = chapter,
                    notes = notes,
                    isCompleted = isCompleted
                )
            }
        )
    }

    if (showCategoryDialog) {
        CustomCategoryDialog(
            customCategories = customCategories,
            onAddCategory = { name -> vm.addCustomStudyCategory(name) },
            onRemoveCategory = { name ->
                vm.removeCustomStudyCategory(name)
                if (selectedCategory.equals(name, ignoreCase = true)) {
                    selectedCategory = null
                }
            },
            onDismiss = { showCategoryDialog = false }
        )
    }

    itemToDelete?.let { target ->
        DeleteStudyResourceDialog(
            item = target,
            onConfirmDelete = {
                vm.deleteVideo(target)
                itemToDelete = null
            },
            onDismiss = { itemToDelete = null }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("learntube_fab_add")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Save YouTube study link")
            }
        }
    ) { pad ->
        FocentraBackdrop {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                    FocentraTopBar(
                        title = "YouTube Study Mode",
                        subtitle = "Saved study links",
                        onBack = onBack,
                        trailing = {
                            IconButton(
                                onClick = { showCategoryDialog = true },
                                modifier = Modifier.testTag("learntube_manage_categories_btn")
                            ) {
                                Icon(
                                    Icons.Default.CreateNewFolder,
                                    contentDescription = "Manage custom categories",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1. Focus Shield & Official Playback Distinction Banner
                        item {
                            YouTubeShieldBanner(
                                status = shieldStatus,
                                onOpenShield = { onNavigate(FocentraRoutes.FOCUS_SHIELD) },
                                onOpenScrollStop = { onNavigate(FocentraRoutes.SCROLL_STOP) }
                            )
                        }

                        // 2. Saved Learning Dashboard KPIs
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LibraryKpiCard(
                                        label = "Saved",
                                        value = "${stats.totalSaved}",
                                        sub = "All saved",
                                        accent = MaterialTheme.colorScheme.primary,
                                        selected = activeFilter == StudyLibraryFilter.ALL,
                                        onClick = { activeFilter = StudyLibraryFilter.ALL },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LibraryKpiCard(
                                        label = "Pending",
                                        value = "${stats.pendingCount}",
                                        sub = "To watch",
                                        accent = ext.warning,
                                        selected = activeFilter == StudyLibraryFilter.PENDING,
                                        onClick = { activeFilter = StudyLibraryFilter.PENDING },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LibraryKpiCard(
                                        label = "Completed",
                                        value = "${stats.completedCount}",
                                        sub = if (stats.totalSaved > 0) "${(stats.completedCount * 100 / stats.totalSaved)}% finished" else "0% finished",
                                        accent = ext.highlight,
                                        selected = activeFilter == StudyLibraryFilter.COMPLETED,
                                        onClick = { activeFilter = StudyLibraryFilter.COMPLETED },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LibraryKpiCard(
                                        label = "Opened",
                                        value = "${stats.recentlyOpenedCount}",
                                        sub = "Recent",
                                        accent = ext.info,
                                        selected = activeFilter == StudyLibraryFilter.RECENT,
                                        onClick = { activeFilter = StudyLibraryFilter.RECENT },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // 3. Recently Opened Strip
                        if (recentItems.isNotEmpty() && searchQuery.isBlank() && selectedCategory == null) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.History, contentDescription = null, tint = ext.info, modifier = Modifier.size(18.dp))
                                            Text("Recently Opened", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                                        }
                                        TextButton(onClick = { activeFilter = StudyLibraryFilter.RECENT }) {
                                            Text("See all", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        recentItems.forEach { item ->
                                            val meta = YouTubeStudyEngine.metaForCategory(item.subjectName)
                                            Surface(
                                                modifier = Modifier
                                                    .width(210.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { openItem(item) },
                                                shape = RoundedCornerShape(14.dp),
                                                color = ext.card,
                                                border = BorderStroke(1.dp, ext.cardBorder)
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            typeIconFor(YouTubeStudyEngine.itemType(item)),
                                                            contentDescription = null,
                                                            tint = Color(meta.colorHex),
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            YouTubeStudyEngine.formatRelativeTime(item.lastOpenedAtMillis),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = ext.textMuted,
                                                            maxLines = 1
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        item.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onBackground,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        item.subjectName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(meta.colorHex),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Subject-Wise Collections
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Subject Collections",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    if (selectedCategory != null) {
                                        TextButton(onClick = { selectedCategory = null }) {
                                            Text("Show All", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    collections.forEach { col ->
                                        SubjectCollectionCard(
                                            collection = col,
                                            selected = selectedCategory.equals(col.meta.name, ignoreCase = true),
                                            onClick = {
                                                selectedCategory = if (selectedCategory.equals(col.meta.name, ignoreCase = true)) {
                                                    null
                                                } else {
                                                    col.meta.name
                                                }
                                            }
                                        )
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .width(126.dp)
                                            .height(106.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { showCategoryDialog = true }
                                            .testTag("learntube_add_category_card"),
                                        shape = RoundedCornerShape(16.dp),
                                        color = ext.card,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize().padding(12.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                Icons.Default.Add,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(26.dp)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                "Custom\nCategory",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Easy Search + Filter Chips
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search title, channel, chapter, or notes") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = ext.cardBorder,
                                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                        focusedContainerColor = ext.card,
                                        unfocusedContainerColor = ext.card
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("learntube_search_input")
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StudyLibraryFilter.entries.forEach { f ->
                                        FocentraChip(
                                            label = f.label,
                                            selected = activeFilter == f,
                                            onClick = { activeFilter = f }
                                        )
                                    }
                                }
                            }
                        }

                        // 6. Active filter summary
                        if (selectedCategory != null || activeFilter != StudyLibraryFilter.ALL || searchQuery.isNotBlank()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val labelParts = buildList {
                                        selectedCategory?.let { add(it) }
                                        if (activeFilter != StudyLibraryFilter.ALL) add(activeFilter.label)
                                        if (searchQuery.isNotBlank()) add("\"${searchQuery.trim()}\"")
                                    }
                                    Text(
                                        "${filteredItems.size} result${if (filteredItems.size == 1) "" else "s"} • ${labelParts.joinToString(" · ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = {
                                        selectedCategory = null
                                        activeFilter = StudyLibraryFilter.ALL
                                        searchQuery = ""
                                    }) {
                                        Text("Reset", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        // 7. Saved Study Items
                        if (filteredItems.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.VideoLibrary,
                                    title = if (videos.isEmpty()) "No saved videos" else "No matching results",
                                    description = if (videos.isEmpty()) {
                                        "Add your first study video."
                                    } else {
                                        "Clear your search or filters to see saved links."
                                    },
                                    ctaText = if (videos.isEmpty()) "Add Video" else "Clear Filters",
                                    onCta = {
                                        if (videos.isEmpty()) {
                                            editingItem = null
                                            showEditor = true
                                        } else {
                                            selectedCategory = null
                                            activeFilter = StudyLibraryFilter.ALL
                                            searchQuery = ""
                                        }
                                    }
                                )
                            }
                        } else {
                            items(filteredItems, key = { it.id }) { item ->
                                StudyLibraryItemCard(
                                    item = item,
                                    onOpen = { openItem(item) },
                                    onToggleDone = { vm.toggleVideoCompleted(item) },
                                    onEdit = {
                                        editingItem = item
                                        showEditor = true
                                    },
                                    onDelete = { itemToDelete = item }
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
private fun YouTubeShieldBanner(
    status: YouTubeShieldStatus,
    onOpenShield: () -> Unit,
    onOpenScrollStop: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val accent = when {
        status.isYouTubeAppBlockedNow -> ext.warning
        status.isScrollStopYtShortsEnabled && status.isScrollStopServiceActive -> MaterialTheme.colorScheme.primary
        status.isFocusActive -> ext.info
        else -> MaterialTheme.colorScheme.primary
    }

    FocentraCard(
        elevated = true,
        highlightedBorder = status.isYouTubeAppBlockedNow || status.isFocusActive,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    status.summaryTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    status.summaryDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenShield() },
                shape = RoundedCornerShape(10.dp),
                color = ext.bgTop,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Box(
                    modifier = Modifier.height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Focus Shield",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenScrollStop() },
                shape = RoundedCornerShape(10.dp),
                color = ext.bgTop,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
            ) {
                Box(
                    modifier = Modifier.height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "ScrollStop Shorts",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryKpiCard(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.12f) else ext.card,
        border = BorderStroke(1.dp, if (selected) accent.copy(alpha = 0.55f) else ext.cardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                color = if (selected) accent else MaterialTheme.colorScheme.onBackground
            )
            Text(
                sub,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SubjectCollectionCard(
    collection: StudyLibraryCollection,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val accent = Color(collection.meta.colorHex)
    val progress = if (collection.totalCount > 0) {
        collection.completedCount.toFloat() / collection.totalCount.toFloat()
    } else 0f

    Surface(
        modifier = Modifier
            .width(138.dp)
            .height(106.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.14f) else ext.card,
        border = BorderStroke(1.dp, if (selected) accent else ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SubjectIconBadge(
                    iconKey = collection.meta.iconKey,
                    color = accent,
                    size = 34.dp,
                    iconSize = 18.dp
                )
                Text(
                    "${collection.totalCount}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (collection.totalCount > 0) accent else ext.textMuted
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    collection.meta.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (collection.totalCount > 0) {
                    FocentraProgressBar(progress = progress, accentColor = accent, height = 4.dp)
                } else {
                    Text("No links yet", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                }
            }
        }
    }
}

@Composable
private fun StudyLibraryItemCard(
    item: SavedStudyVideoEntity,
    onOpen: () -> Unit,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val type = YouTubeStudyEngine.itemType(item)
    val meta = YouTubeStudyEngine.metaForCategory(item.subjectName)
    val accent = Color(meta.colorHex)

    FocentraCard(
        elevated = true,
        highlightedBorder = item.isCompleted,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SubjectIconBadge(
                iconKey = meta.iconKey,
                color = accent,
                size = 44.dp,
                iconSize = 21.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    StatusPill(text = type.label, color = typeAccentFor(type), icon = typeIconFor(type))
                    StatusPill(text = item.subjectName, color = accent)
                    if (item.chapterName.isNotBlank()) {
                        StatusPill(text = item.chapterName, color = ext.textMuted)
                    }
                    if (item.isCompleted) {
                        StatusPill(text = "Done", color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    buildString {
                        append(item.channelName.ifBlank { "YouTube" })
                        if (item.lastOpenedAtMillis > 0L) {
                            append(" • ")
                            append(YouTubeStudyEngine.formatRelativeTime(item.lastOpenedAtMillis))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.bgTop,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            item.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Button(
                onClick = onOpen,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(48.dp)
                    .weight(1f)
                    .testTag("learntube_open_btn_${item.id}")
            ) {
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open", style = MaterialTheme.typography.labelLarge)
            }
            IconButton(onClick = onToggleDone) {
                Icon(
                    if (item.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (item.isCompleted) "Mark pending" else "Mark completed",
                    tint = if (item.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Edit resource",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete resource",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun typeIconFor(type: YouTubeLinkType): ImageVector = when (type) {
    YouTubeLinkType.VIDEO -> Icons.Default.PlayCircle
    YouTubeLinkType.PLAYLIST -> Icons.Default.PlaylistPlay
    YouTubeLinkType.CHANNEL -> Icons.Default.AccountCircle
}

@Composable
private fun typeAccentFor(type: YouTubeLinkType): Color {
    val ext = FocentraThemeTokens.colors
    return when (type) {
        YouTubeLinkType.VIDEO -> MaterialTheme.colorScheme.primary
        YouTubeLinkType.PLAYLIST -> ext.info
        YouTubeLinkType.CHANNEL -> ext.highlight
    }
}
