package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.TimeUtils
import com.example.ui.FocentraViewModel
import com.example.ui.components.FocusArcGauge
import com.example.ui.components.FocusControlDock
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraDialog
import com.example.ui.components.FocentraHeroCard
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraSwitch
import com.example.ui.components.FocentraTextField
import com.example.ui.components.IntervalMetricTiles
import com.example.ui.components.StatusPill
import com.example.ui.components.StripedDurationBar
import com.example.ui.navigation.FocentraRoutes
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    vm: FocentraViewModel,
    onNavigate: (String) -> Unit
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val timer by vm.timerDisplay.collectAsStateWithLifecycle()
    val completed by vm.completedSummary.collectAsStateWithLifecycle()
    val activeSound by vm.activeSound.collectAsStateWithLifecycle()
    val blockedApps by vm.blockedAppRules.collectAsStateWithLifecycle()

    // Battery efficiency: pause UI ticker whenever FocusScreen leaves foreground/visibility
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        vm.setTimerUiVisible(true)
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.setTimerUiVisible(true)
                Lifecycle.Event.ON_PAUSE -> vm.setTimerUiVisible(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            vm.setTimerUiVisible(false)
        }
    }

    var selectedMode by remember { mutableStateOf("COUNTDOWN") }
    var selectedBlockingMode by remember { mutableStateOf("NORMAL") }
    var selectedDurationMin by remember { mutableIntStateOf(prefs.preferredSessionMinutes) }
    var durationTouched by remember { mutableStateOf(false) }
    var selectedSubjectName by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "General") }
    var selectedSubjectId by remember { mutableStateOf<Long?>(subjects.firstOrNull()?.id) }
    var subjectTouched by remember { mutableStateOf(false) }
    var selectedTaskId by remember { mutableStateOf<Long?>(null) }
    var selectedTaskTitle by remember { mutableStateOf("") }

    // Mode-specific options
    var shortBreakMin by remember { mutableIntStateOf(prefs.shortBreakMinutes) }
    var longBreakMin by remember { mutableIntStateOf(prefs.longBreakMinutes) }
    var cyclesBeforeLong by remember { mutableIntStateOf(prefs.pomodoroCyclesBeforeLong) }
    var autoTransition by remember { mutableStateOf(prefs.pomodoroAutoTransition) }
    var pomoConfigTouched by remember { mutableStateOf(false) }
    var activateShieldForSession by remember { mutableStateOf(true) }

    LaunchedEffect(subjects) {
        if (!subjectTouched && selectedSubjectId == null && subjects.isNotEmpty()) {
            selectedSubjectName = subjects.first().name
            selectedSubjectId = subjects.first().id
        }
    }
    LaunchedEffect(prefs) {
        if (!durationTouched && selectedMode == "COUNTDOWN") {
            selectedDurationMin = prefs.preferredSessionMinutes
        }
        if (!pomoConfigTouched) {
            shortBreakMin = prefs.shortBreakMinutes
            longBreakMin = prefs.longBreakMinutes
            cyclesBeforeLong = prefs.pomodoroCyclesBeforeLong
            autoTransition = prefs.pomodoroAutoTransition
        }
    }

    var showEndDialog by remember { mutableStateOf(false) }
    var commitmentConfirmStep by remember { mutableIntStateOf(0) }
    var showDistractionDialog by remember { mutableStateOf(false) }

    val haptics = LocalHapticFeedback.current
    val ext = FocentraThemeTokens.colors
    val blockedCount = blockedApps.count { it.isBlockedDuringFocus }

    // Dedicated full-screen completion & optional reflection view
    completed?.let { summary ->
        if (!timer.isActive) {
            FocusCompletionScreen(
                summary = summary,
                shortBreakMinutes = prefs.shortBreakMinutes,
                onSaveReflection = { hitTarget, rating, note ->
                    vm.stopAlarm()
                    vm.submitReflection(summary.sessionId, hitTarget, rating, note)
                },
                onDone = {
                    vm.stopAlarm()
                    vm.dismissCompletedSummary()
                },
                onTakeBreak = { mins -> vm.startBreakFromSummary(mins) },
                onStartAnother = {
                    vm.stopAlarm()
                    vm.dismissCompletedSummary()
                }
            )
            return
        }
    }

    if (showEndDialog) {
        FocentraDialog(
            title = when {
                timer.blockingMode == "COMMITMENT" && commitmentConfirmStep == 0 -> "Commitment Mode Active"
                timer.blockingMode == "COMMITMENT" -> "Confirm Early Exit"
                else -> "End Focus Session?"
            },
            onDismiss = {
                showEndDialog = false
                commitmentConfirmStep = 0
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = MaterialTheme.colorScheme.onError),
                    onClick = {
                        if (timer.blockingMode == "COMMITMENT" && commitmentConfirmStep == 0) {
                            commitmentConfirmStep = 1
                        } else {
                            showEndDialog = false
                            commitmentConfirmStep = 0
                            vm.finishFocusSession(completedFull = false)
                        }
                    }
                ) {
                    Text(if (timer.blockingMode == "COMMITMENT" && commitmentConfirmStep == 0) "I Still Want to Exit" else "End Session")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEndDialog = false
                    commitmentConfirmStep = 0
                }) { Text("Keep Focusing") }
            }
        ) {
            Text(
                when {
                    timer.blockingMode == "COMMITMENT" && commitmentConfirmStep == 0 ->
                        "Exiting early is recorded in your session history."
                    timer.blockingMode == "COMMITMENT" ->
                        "End this committed session? Elapsed minutes are saved."
                    else -> "Elapsed time (1 min+) is saved automatically."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (showDistractionDialog) {
        DistractionQuickLogDialog(
            onDismiss = { showDistractionDialog = false },
            onLog = { reason, note ->
                vm.logDistraction(reason, note)
                showDistractionDialog = false
            }
        )
    }

    FocentraBackdrop(bottomGlow = timer.isActive) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                if (timer.isActive) "Active Session" else "Focus Studio",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                if (timer.isActive) {
                                    val modeName = when (timer.mode) {
                                        "POMODORO" -> "Pomodoro"
                                        "DEEP_FOCUS" -> "Deep Focus"
                                        "STOPWATCH" -> "Stopwatch"
                                        else -> "Countdown"
                                    }
                                    val blockName = timer.blockingMode.lowercase().replaceFirstChar { it.uppercase() }
                                    "$modeName • $blockName"
                                } else {
                                    "Timer & ambient audio"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { onNavigate(FocentraRoutes.FOCUS_SHIELD) },
                                modifier = Modifier.testTag("focus_shield_icon")
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = "Focus Shield", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { onNavigate(FocentraRoutes.LEARN_TUBE) },
                                modifier = Modifier.testTag("focus_learntube_icon")
                            ) {
                                Icon(Icons.Default.VideoLibrary, contentDescription = "LearnTube", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (timer.isActive) {
                    item {
                        val pulseTransition = rememberInfiniteTransition(label = "timer_status_pulse")
                        val pulseAlpha by pulseTransition.animateFloat(
                            initialValue = 0.55f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "pulse_dot_alpha"
                        )
                        val phaseLabel = when {
                            timer.isPaused && timer.breakPauseRemainingSec > 0 ->
                                "Break • ${TimeUtils.formatDurationSecondsClock(timer.breakPauseRemainingSec)}"
                            timer.isPaused && timer.mode == "POMODORO" && timer.pomodoroPhase != "FOCUS" ->
                                "Break Ready"
                            timer.isPaused -> "Paused"
                            timer.mode == "POMODORO" && timer.pomodoroPhase == "SHORT_BREAK" -> "Short Break"
                            timer.mode == "POMODORO" && timer.pomodoroPhase == "LONG_BREAK" -> "Long Break"
                            timer.mode == "POMODORO" -> "Pomodoro #${timer.completedPomodoroCycles + 1}"
                            timer.mode == "DEEP_FOCUS" -> "Deep Focus"
                            timer.mode == "STOPWATCH" -> "Stopwatch"
                            else -> "Focusing"
                        }
                        val clockText = TimeUtils.formatDurationSecondsClock(
                            if (timer.mode == "STOPWATCH") timer.elapsedSeconds else timer.remainingSeconds
                        )
                        val progressPct = (timer.progress * 100f).toInt().coerceIn(0, 100)
                        val isBreakPhase = timer.mode == "POMODORO" && timer.pomodoroPhase != "FOCUS"
                        val accentColor = if (isBreakPhase) ext.info else ext.amberAccent
                        val totalMinutes = ((timer.elapsedSeconds + timer.remainingSeconds) / 60).coerceAtLeast(1)
                        val pillCaption = when {
                            timer.mode == "STOPWATCH" -> "${TimeUtils.formatDurationSecondsClock(timer.elapsedSeconds)} elapsed • ${timer.subjectName}"
                            isBreakPhase -> "Rest & recharge • ${totalMinutes}m break"
                            else -> "Stay focused for $totalMinutes min"
                        }

                        // Compact Top Task Glass Card
                        FocentraCard(
                            elevated = true,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.16f))
                                        .border(1.dp, accentColor.copy(alpha = 0.32f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = timer.taskTitle.ifBlank {
                                            if (timer.chapterName.isNotBlank()) "${timer.subjectName} • ${timer.chapterName}"
                                            else timer.subjectName
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (timer.taskTitle.isNotBlank()) timer.subjectName else "$totalMinutes minutes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (timer.mode == "POMODORO") {
                                            "${timer.completedPomodoroCycles + 1}/${timer.pomodoroCyclesBeforeLong.coerceIn(2, 8)}"
                                        } else {
                                            "$progressPct%"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "${totalMinutes} min",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textMuted
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        FocentraHeroCard(
                            highlightedBorder = !timer.isPaused,
                            contentPadding = PaddingValues(vertical = 22.dp, horizontal = 18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Focus Progress",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                StatusPill(
                                    text = phaseLabel,
                                    color = if (timer.isPaused) ext.warning else accentColor
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            FocusArcGauge(
                                progress = if (timer.mode == "STOPWATCH") ((timer.elapsedSeconds % 3600) / 3600f) else timer.progress,
                                clockText = clockText,
                                centerLabel = when {
                                    timer.isPaused -> "Paused"
                                    isBreakPhase -> "Break Time"
                                    timer.mode == "STOPWATCH" -> "Elapsed"
                                    else -> "$progressPct% done"
                                },
                                pillText = pillCaption,
                                isBreakPhase = isBreakPhase,
                                isPaused = timer.isPaused
                            )

                            if (timer.mode == "POMODORO") {
                                Spacer(modifier = Modifier.height(14.dp))
                                val cycleCount = timer.pomodoroCyclesBeforeLong.coerceIn(2, 8)
                                val doneInRound = timer.completedPomodoroCycles % cycleCount
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(cycleCount) { idx ->
                                        val isDone = idx < doneInRound || (isBreakPhase && idx == doneInRound - 1)
                                        val isCurrent = idx == doneInRound && !isBreakPhase
                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 4.dp)
                                                .size(if (isCurrent) 11.dp else 9.dp)
                                                .alpha(if (isCurrent && !timer.isPaused) pulseAlpha else 1f)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isDone -> ext.amberAccent
                                                        isCurrent -> accentColor.copy(alpha = 0.7f)
                                                        else -> ext.ringTrack
                                                    }
                                                )
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${timer.completedPomodoroCycles} done",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                FocusControlDock(
                                    leftIcon = Icons.Default.ReportProblem,
                                    leftContentDescription = "Log distraction",
                                    onLeftClick = { showDistractionDialog = true },
                                    centerIcon = if (timer.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    centerContentDescription = if (timer.isPaused) "Resume timer" else "Pause timer",
                                    onCenterClick = {
                                        if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (timer.blockingMode == "FLEXIBLE" && !timer.isPaused) {
                                            vm.togglePauseTimer(flexibleBreakMinutes = 5)
                                        } else {
                                            vm.togglePauseTimer()
                                        }
                                    },
                                    rightIcon = if (timer.mode == "POMODORO") Icons.Default.SkipNext else Icons.Default.Stop,
                                    rightContentDescription = if (timer.mode == "POMODORO") "Skip phase" else "Finish session",
                                    onRightClick = {
                                        if (timer.mode == "POMODORO") vm.skipPomodoroPhase() else showEndDialog = true
                                    },
                                    leftTestTag = "timer_distracted_button",
                                    centerTestTag = "timer_pause_button",
                                    rightTestTag = if (timer.mode == "POMODORO") "timer_skip_phase_button" else "timer_stop_button"
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = if (timer.focusShieldEnabled) {
                                        "Shield On ($blockedCount)"
                                    } else {
                                        "Shield Off"
                                    },
                                    color = if (timer.focusShieldEnabled) MaterialTheme.colorScheme.primary else ext.textMuted,
                                    icon = Icons.Default.Shield
                                )
                                if (timer.mode == "POMODORO") {
                                    TextButton(
                                        onClick = { showEndDialog = true },
                                        modifier = Modifier.testTag("timer_stop_button")
                                    ) {
                                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.danger)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Finish", color = ext.danger, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        FocentraSecondaryButton(
                            text = "Study Library",
                            icon = Icons.Default.VideoLibrary,
                            tint = MaterialTheme.colorScheme.primary,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            onClick = { onNavigate(FocentraRoutes.LEARN_TUBE) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "timer_open_learntube_button"
                        )
                    }
                } else {
                    // Quick-Tap Numeric Timer Tiles (Focus / Short Break / Long Break)
                    item {
                        val focusPresets = listOf(15, 25, 35, 45, 50, 60, 90)
                        val shortPresets = listOf(3, 5, 10, 15)
                        val longPresets = listOf(10, 15, 20, 30)
                        IntervalMetricTiles(
                            focusMinutes = selectedDurationMin,
                            shortBreakMinutes = shortBreakMin,
                            longBreakMinutes = longBreakMin,
                            onCycleFocus = {
                                durationTouched = true
                                val idx = focusPresets.indexOfFirst { it >= selectedDurationMin }
                                selectedDurationMin = focusPresets[(idx + 1) % focusPresets.size]
                            },
                            onCycleShortBreak = {
                                pomoConfigTouched = true
                                val idx = shortPresets.indexOfFirst { it >= shortBreakMin }
                                shortBreakMin = shortPresets[(idx + 1) % shortPresets.size]
                            },
                            onCycleLongBreak = {
                                pomoConfigTouched = true
                                val idx = longPresets.indexOfFirst { it >= longBreakMin }
                                longBreakMin = longPresets[(idx + 1) % longPresets.size]
                            }
                        )
                    }

                    // Session Mode & Duration Card
                    item {
                        FocentraCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                            Text("Session Mode", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "COUNTDOWN" to "Countdown",
                                    "POMODORO" to "Pomodoro",
                                    "DEEP_FOCUS" to "Deep Focus",
                                    "STOPWATCH" to "Stopwatch"
                                ).forEach { (key, label) ->
                                    FocentraChip(
                                        label = label,
                                        selected = selectedMode == key,
                                        onClick = {
                                            selectedMode = key
                                            if (key == "POMODORO") selectedDurationMin = 25
                                            if (key == "DEEP_FOCUS") {
                                                selectedDurationMin = 60
                                                activateShieldForSession = true
                                            }
                                        }
                                    )
                                }
                            }

                            if (selectedMode == "STOPWATCH") {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    "Counts up. Saves sessions of 1 minute or more.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            if (selectedMode == "POMODORO") "Focus Length" else "Duration",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            if (selectedMode == "POMODORO") {
                                                "$cyclesBeforeLong cycles per round"
                                            } else {
                                                "Target duration"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "$selectedDurationMin min",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = ext.amberHighlight
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                StripedDurationBar(
                                    progress = (selectedDurationMin.toFloat() / 120f).coerceIn(0.08f, 1f)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Slider(
                                    value = selectedDurationMin.toFloat(),
                                    onValueChange = {
                                        durationTouched = true
                                        selectedDurationMin = ((it / 5f).toInt() * 5).coerceIn(5, 180)
                                    },
                                    valueRange = 5f..180f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = ext.amberAccent,
                                        activeTrackColor = ext.amberAccent,
                                        inactiveTrackColor = ext.ringTrack
                                    )
                                )
                                val presets = if (selectedMode == "DEEP_FOCUS") {
                                    listOf(45, 60, 90, 120, 150)
                                } else {
                                    listOf(15, 25, 45, 60, 90, 120)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    presets.forEach { m ->
                                        FocentraChip(
                                            label = "${m}m",
                                            selected = selectedDurationMin == m,
                                            onClick = {
                                                durationTouched = true
                                                selectedDurationMin = m
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Pomodoro Cycle Customization
                    if (selectedMode == "POMODORO") {
                        item {
                            FocentraCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Cycles", style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Short break", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${shortBreakMin}m", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(3, 5, 10, 15).forEach { m ->
                                        FocentraChip("${m}m", shortBreakMin == m, {
                                            pomoConfigTouched = true
                                            shortBreakMin = m
                                        })
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Long break", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${longBreakMin}m", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(10, 15, 20, 30).forEach { m ->
                                        FocentraChip("${m}m", longBreakMin == m, {
                                            pomoConfigTouched = true
                                            longBreakMin = m
                                        })
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Cycles per round", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("$cyclesBeforeLong", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(2, 3, 4, 5).forEach { c ->
                                        FocentraChip("$c", cyclesBeforeLong == c, {
                                            pomoConfigTouched = true
                                            cyclesBeforeLong = c
                                        })
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text("Auto-transition", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "Start breaks and next focus automatically.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    FocentraSwitch(
                                        checked = autoTransition,
                                        onCheckedChange = {
                                            pomoConfigTouched = true
                                            autoTransition = it
                                        },
                                        useTimerAccent = true
                                    )
                                }
                            }
                        }
                    }

                    // Subject & Task Card
                    item {
                        FocentraCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Subject", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(8.dp))
                            val subjectOptions = if (subjects.isEmpty()) listOf("General", "Mathematics", "Physics", "Chemistry")
                            else subjects.map { it.name }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                subjectOptions.forEach { name ->
                                    FocentraChip(
                                        label = name,
                                        selected = selectedSubjectName == name,
                                        onClick = {
                                            subjectTouched = true
                                            selectedSubjectName = name
                                            selectedSubjectId = subjects.find { it.name == name }?.id
                                        }
                                    )
                                }
                            }
                            val pendingTasks = tasks.filter { it.status != "COMPLETED" }.take(4)
                            if (pendingTasks.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text("Link a Task (optional)", style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    pendingTasks.forEach { t ->
                                        FocentraChip(
                                            label = t.title,
                                            selected = selectedTaskId == t.id,
                                            onClick = {
                                                if (selectedTaskId == t.id) {
                                                    selectedTaskId = null
                                                    selectedTaskTitle = ""
                                                } else {
                                                    selectedTaskId = t.id
                                                    selectedTaskTitle = t.title
                                                    selectedSubjectName = t.subjectName
                                                }
                                            },
                                            showCheck = true
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Blocking Mode & Focus Shield Activation Card
                    item {
                        FocentraCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(FocentraRoutes.FOCUS_SHIELD) },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Focus Shield", style = MaterialTheme.typography.titleSmall)
                                StatusPill(text = "$blockedCount apps", icon = Icons.Default.Shield)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Block apps", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Pause distracting apps during focus.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FocentraSwitch(
                                    checked = activateShieldForSession,
                                    onCheckedChange = { activateShieldForSession = it },
                                    useTimerAccent = true
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(
                                    "NORMAL" to "Normal",
                                    "COMMITMENT" to "Committed",
                                    "FLEXIBLE" to "Flexible"
                                ).forEach { (key, label) ->
                                    val selected = selectedBlockingMode == key
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else ext.bgTop)
                                            .border(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { selectedBlockingMode = key }
                                            .padding(horizontal = 6.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = when (selectedBlockingMode) {
                                    "COMMITMENT" -> "Extra prompt before ending early."
                                    "FLEXIBLE" -> "5-minute break that resumes automatically."
                                    else -> "Standard exit confirmation."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Primary Launch Button
                    item {
                        FocentraPrimaryButton(
                            text = when (selectedMode) {
                                "STOPWATCH" -> "Start Stopwatch"
                                "POMODORO" -> "Start Pomodoro (${selectedDurationMin}/${shortBreakMin}m)"
                                "DEEP_FOCUS" -> "Start ${selectedDurationMin}m Deep Focus"
                                else -> "Start ${selectedDurationMin}m Focus"
                            },
                            icon = Icons.Default.PlayArrow,
                            onClick = {
                                if (prefs.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (selectedMode == "POMODORO" && pomoConfigTouched) {
                                    vm.updatePreferences {
                                        it.copy(
                                            shortBreakMinutes = shortBreakMin,
                                            longBreakMinutes = longBreakMin,
                                            pomodoroCyclesBeforeLong = cyclesBeforeLong,
                                            pomodoroAutoTransition = autoTransition
                                        )
                                    }
                                }
                                vm.startFocusSession(
                                    mode = selectedMode,
                                    blockingMode = selectedBlockingMode,
                                    subjectId = selectedSubjectId,
                                    subjectName = selectedSubjectName,
                                    taskId = selectedTaskId,
                                    taskTitle = selectedTaskTitle,
                                    durationMinutes = selectedDurationMin,
                                    shortBreakMinutes = shortBreakMin,
                                    longBreakMinutes = longBreakMin,
                                    cyclesBeforeLong = cyclesBeforeLong,
                                    autoTransition = autoTransition,
                                    focusShieldEnabled = activateShieldForSession
                                )
                            },
                            testTag = "focus_begin_session_button"
                        )
                    }
                }

                // Ambient Focus Sound
                item {
                    FocentraCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ambient Focus Sound", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.weight(1f))
                            Text("Built-in", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                "OFF" to "Silent",
                                "RAIN" to "Soft Rain",
                                "BROWN_NOISE" to "Brown Noise",
                                "SOFT_WIND" to "Forest Wind"
                            ).forEach { (key, label) ->
                                FocentraChip(
                                    label = label,
                                    selected = activeSound == key,
                                    onClick = { vm.setAmbientSound(key) }
                                )
                            }
                        }
                        if (activeSound != "OFF") {
                            Spacer(modifier = Modifier.height(6.dp))
                            Slider(
                                value = prefs.soundVolume,
                                onValueChange = { vm.setSoundVolume(it) },
                                valueRange = 0.05f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = ext.ringTrack
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DistractionQuickLogDialog(
    onDismiss: () -> Unit,
    onLog: (reason: String, note: String) -> Unit
) {
    val reasons = listOf(
        "SOCIAL_MEDIA" to "Social Media",
        "NOTIFICATIONS" to "Notifications",
        "GAMING" to "Gaming",
        "BROWSING" to "Unplanned Browsing",
        "TIREDNESS" to "Tiredness",
        "ENVIRONMENT" to "Environment",
        "OTHER" to "Other"
    )
    var selectedReason by remember { mutableStateOf("SOCIAL_MEDIA") }
    var note by remember { mutableStateOf("") }

    FocentraDialog(
        title = "Log Distraction",
        onDismiss = onDismiss,
        confirmButton = {
            Button(onClick = { onLog(selectedReason, note) }) { Text("Save & Refocus") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        Text(
            "Spot patterns without guilt.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            reasons.forEach { (key, label) ->
                FocentraChip(label = label, selected = selectedReason == key, onClick = { selectedReason = key })
            }
        }
        FocentraTextField(
            value = note,
            onValueChange = { note = it },
            label = "Short note (optional)"
        )
    }
}
