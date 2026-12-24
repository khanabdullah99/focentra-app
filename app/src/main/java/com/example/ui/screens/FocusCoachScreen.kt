package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.CoachActionType
import com.example.domain.FocusCoachEngine
import com.example.domain.GoalBreakdownPlan
import com.example.domain.GoalBreakdownStep
import com.example.ui.FocentraViewModel
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraSegmentedTabs
import com.example.ui.components.FocentraTextField
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.StatusPill
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusCoachScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit = {}
) {
    BackHandler { onBack() }

    val messages by vm.coachMessages.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val chapters by vm.chapters.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val sessions by vm.focusSessions.collectAsStateWithLifecycle()
    val schedule by vm.scheduleBlocks.collectAsStateWithLifecycle()
    val distractions by vm.distractionLogs.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }

    // Goal breakdown state
    var goalInput by remember { mutableStateOf("") }
    var breakdownPlan by remember { mutableStateOf<GoalBreakdownPlan?>(null) }
    var editableSteps by remember { mutableStateOf<List<GoalBreakdownStep>>(emptyList()) }
    var savedFeedback by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val ext = FocentraThemeTokens.colors
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    val insightsReport = remember(subjects, chapters, tasks, sessions, schedule, distractions, prefs) {
        FocusCoachEngine.buildProductivityInsights(
            subjects = subjects,
            chapters = chapters,
            tasks = tasks,
            sessions = sessions,
            schedule = schedule,
            distractions = distractions,
            prefs = prefs
        )
    }

    LaunchedEffect(messages.size, selectedTab) {
        if (selectedTab == 0 && messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    fun handleCoachAction(action: CoachActionType) {
        when (action) {
            CoachActionType.OPEN_BREAKDOWN -> selectedTab = 1
            CoachActionType.OPEN_INSIGHTS -> selectedTab = 2
            CoachActionType.START_FOCUS -> onNavigate(FocentraRoutes.FOCUS)
            CoachActionType.OPEN_PLANNER -> onNavigate(FocentraRoutes.PLANNER)
            CoachActionType.OPEN_SUBJECTS -> onNavigate(FocentraRoutes.SUBJECTS)
            CoachActionType.OPEN_FOCUS_SHIELD -> onNavigate(FocentraRoutes.FOCUS_SHIELD)
            CoachActionType.OPEN_DISTRACTION_JOURNAL -> onNavigate(FocentraRoutes.DISTRACTION_JOURNAL)
            CoachActionType.OPEN_DAILY_GOALS -> onNavigate(FocentraRoutes.DAILY_GOALS)
        }
    }

    fun generateBreakdown(rawGoal: String) {
        val plan = FocusCoachEngine.parseAndBreakdownGoal(rawGoal, subjects, chapters, prefs)
        breakdownPlan = plan
        editableSteps = plan.steps
        savedFeedback = null
    }

    if (showClearConfirm) {
        FocentraDialog(
            title = "Clear Conversation?",
            onDismiss = { showClearConfirm = false },
            confirmButton = {
                Button(
                    onClick = {
                        vm.clearCoachChat()
                        showClearConfirm = false
                    },
                    modifier = Modifier.testTag("coach_confirm_clear_chat")
                ) {
                    Text("Clear Chat")
                }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        ) {
            Text(
                "This clears your chat history. Your study sessions, tasks, and goals won't be affected.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    FocentraBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                FocentraTopBar(
                    title = "Focus Coach",
                    subtitle = "Study assistant",
                    onBack = onBack,
                    trailing = {
                        if (selectedTab == 0) {
                            IconButton(
                                onClick = { showClearConfirm = true },
                                modifier = Modifier.testTag("coach_clear_chat_button")
                            ) {
                                Icon(
                                    Icons.Default.DeleteSweep,
                                    contentDescription = "Clear conversation history",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                )

                FocentraSegmentedTabs(
                    tabs = listOf("Chat", "Breakdown", "Insights"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )

                when (selectedTab) {
                    0 -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (!msg.isUser) {
                                            FocentraIconWell(
                                                icon = Icons.Default.AutoAwesome,
                                                size = 32.dp,
                                                iconSize = 16.dp,
                                                modifier = Modifier.padding(end = 8.dp, top = 2.dp)
                                            )
                                        }
                                        Column(
                                            horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(
                                                    topStart = if (msg.isUser) 18.dp else 6.dp,
                                                    topEnd = if (msg.isUser) 6.dp else 18.dp,
                                                    bottomStart = 18.dp,
                                                    bottomEnd = 18.dp
                                                ),
                                                color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else ext.card,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (msg.isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.36f) else ext.cardBorder
                                                ),
                                                modifier = Modifier.widthIn(max = 296.dp)
                                            ) {
                                                Text(
                                                    text = msg.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                timeFormatter.format(Date(msg.timestampMillis)),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = ext.textMuted,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                        }
                                    }

                                    if (!msg.isUser && msg.quickActions.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        FlowRow(
                                            modifier = Modifier.padding(start = 40.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            msg.quickActions.forEach { action ->
                                                OutlinedButton(
                                                    onClick = { handleCoachAction(action) },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                    modifier = Modifier.testTag("coach_action_${action.name}")
                                                ) {
                                                    Text(
                                                        action.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = ext.divider)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ext.bgBottom)
                                .padding(top = 10.dp, bottom = 10.dp)
                        ) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(FocusCoachEngine.SUGGESTED_QUESTIONS) { prompt ->
                                    FocentraChip(
                                        label = prompt,
                                        selected = false,
                                        onClick = { vm.sendCoachMessage(prompt) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FocentraTextField(
                                    value = input,
                                    onValueChange = { input = it },
                                    label = "Ask Focus Coach",
                                    placeholder = "Schedule, goals, tasks, consistency…",
                                    modifier = Modifier.weight(1f).testTag("coach_input_field")
                                )
                                IconButton(
                                    onClick = {
                                        if (input.isNotBlank()) {
                                            vm.sendCoachMessage(input)
                                            input = ""
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (input.isNotBlank()) MaterialTheme.colorScheme.primary
                                            else ext.cardElevated
                                        )
                                        .testTag("coach_send_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send message",
                                        tint = if (input.isNotBlank()) MaterialTheme.colorScheme.onPrimary else ext.textMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        CoachBreakdownTab(
                            goalInput = goalInput,
                            onGoalInputChange = { goalInput = it },
                            plan = breakdownPlan,
                            editableSteps = editableSteps,
                            savedFeedback = savedFeedback,
                            onGenerate = ::generateBreakdown,
                            onToggleStep = { id ->
                                editableSteps = editableSteps.map {
                                    if (it.id == id) it.copy(selected = !it.selected) else it
                                }
                            },
                            onUpdateStep = { updated ->
                                editableSteps = editableSteps.map {
                                    if (it.id == updated.id) updated else it
                                }
                            },
                            onRemoveStep = { id ->
                                editableSteps = editableSteps.filterNot { it.id == id }
                            },
                            onSaveSelected = {
                                vm.saveCoachBreakdownTasks(editableSteps) { count ->
                                    savedFeedback = if (count > 0) {
                                        "Added $count tasks."
                                    } else {
                                        "Select at least one step."
                                    }
                                }
                            },
                            onClearFeedback = { savedFeedback = null }
                        )
                    }

                    else -> {
                        CoachInsightsTab(
                            report = insightsReport,
                            onAction = ::handleCoachAction
                        )
                    }
                }
            }
        }
    }
}
