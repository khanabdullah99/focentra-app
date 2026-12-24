package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.TimeUtils
import com.example.services.PermissionHelper
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraIconWell
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.FocentraSecondaryButton
import com.example.ui.components.FocentraTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onComplete: (
        nickname: String,
        studentCategory: String,
        classOrGrade: String,
        board: String,
        examType: String,
        subjects: List<String>,
        dailyGoalMinutes: Int,
        sessionMinutes: Int,
        wakeUp: String,
        schoolTiming: String,
        coachingTiming: String,
        studyWindow: String,
        examDateMillis: Long
    ) -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    val ext = FocentraThemeTokens.colors

    // Step 1: Profile
    var nickname by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("School Student") }
    var classGrade by remember { mutableStateOf("Class 10") }
    var board by remember { mutableStateOf("CBSE") }
    var examType by remember { mutableStateOf("Board Exams") }
    var selectedSubjects by remember { mutableStateOf(setOf("Mathematics", "Physics", "Chemistry", "English")) }
    var customSubject by remember { mutableStateOf("") }

    // Step 2: Goals
    var dailyGoalMins by remember { mutableIntStateOf(240) }
    var sessionMins by remember { mutableIntStateOf(45) }

    // Step 3: Routine
    var wakeUp by remember { mutableStateOf("06:30 AM") }
    var schoolTiming by remember { mutableStateOf("08:00 AM - 02:30 PM") }
    var coachingTiming by remember { mutableStateOf("None") }
    var studyWindow by remember { mutableStateOf("Evening") }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val finishAction = {
        onComplete(
            nickname.ifBlank { "Student" },
            category,
            classGrade,
            board,
            examType,
            selectedSubjects.toList(),
            dailyGoalMins,
            sessionMins,
            wakeUp,
            schoolTiming,
            coachingTiming,
            studyWindow,
            0L
        )
    }

    FocentraBackdrop(bottomGlow = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Smooth animated top step indicator bar
                if (step > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(4) { idx ->
                            val barColor by animateColorAsState(
                                targetValue = if (idx < step) MaterialTheme.colorScheme.primary else ext.ringTrack,
                                animationSpec = tween(250),
                                label = "step_bar_$idx"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(barColor)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                AnimatedContent(
                    targetState = step,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    modifier = Modifier.weight(1f),
                    label = "onboarding_step"
                ) { currentStep ->
                    when (currentStep) {
                        0 -> WelcomeStep(
                            onGetStarted = { step = 1 },
                            onContinueGuest = { finishAction() }
                        )

                        1 -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            StatusPill(text = "Step 1 of 4")
                            Text("Tell us about you", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                            Text(
                                "Set up your subjects and track.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FocentraTextField(
                                value = nickname,
                                onValueChange = { nickname = it },
                                label = "Nickname",
                                modifier = Modifier.testTag("onboarding_nickname_input")
                            )
                            Text("Student Category", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("School Student", "College Student", "Competitive Exam", "Independent Learner").forEach { opt ->
                                    FocentraChip(label = opt, selected = category == opt, onClick = { category = opt }, showCheck = true)
                                }
                            }
                            Text("Board / Exam Track", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("CBSE", "ICSE", "State Board", "JEE", "NEET", "CUET", "Other").forEach { opt ->
                                    FocentraChip(
                                        label = opt,
                                        selected = board == opt,
                                        onClick = {
                                            board = opt
                                            examType = when (opt) {
                                                "JEE" -> "JEE Preparation"
                                                "NEET" -> "NEET Preparation"
                                                "CUET" -> "CUET Preparation"
                                                else -> "Board Exams"
                                            }
                                        },
                                        showCheck = true
                                    )
                                }
                            }
                            FocentraTextField(
                                value = classGrade,
                                onValueChange = { classGrade = it },
                                label = "Class / Grade / Semester"
                            )
                            Text("Subjects", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                            val defaults = listOf("Mathematics", "Physics", "Chemistry", "Biology", "English", "History", "Geography", "Computer Science")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                (defaults + selectedSubjects.filterNot { it in defaults }).forEach { sub ->
                                    FocentraChip(
                                        label = sub,
                                        selected = sub in selectedSubjects,
                                        onClick = {
                                            selectedSubjects = if (sub in selectedSubjects && selectedSubjects.size > 1) {
                                                selectedSubjects - sub
                                            } else {
                                                selectedSubjects + sub
                                            }
                                        },
                                        showCheck = true
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FocentraTextField(
                                    value = customSubject,
                                    onValueChange = { customSubject = it },
                                    label = "Add custom subject",
                                    modifier = Modifier.weight(1f)
                                )
                                FocentraSecondaryButton(
                                    text = "Add",
                                    onClick = {
                                        val c = customSubject.trim()
                                        if (c.isNotEmpty()) {
                                            selectedSubjects = selectedSubjects + c
                                            customSubject = ""
                                        }
                                    },
                                    modifier = Modifier.width(86.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        2 -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            StatusPill(text = "Step 2 of 4")
                            Text("Set your goals", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                            Text(
                                "Change anytime in Settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FocentraCard(elevated = true) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Daily Study Target", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                    Text(
                                        TimeUtils.formatDurationMinutes(dailyGoalMins),
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = dailyGoalMins.toFloat(),
                                    onValueChange = { dailyGoalMins = ((it / 15f).toInt() * 15).coerceIn(30, 480) },
                                    valueRange = 30f..480f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary,
                                        inactiveTrackColor = ext.ringTrack
                                    )
                                )
                                Text(
                                    "Weekly target: ${TimeUtils.formatDurationMinutes(dailyGoalMins * 6)} (1 rest day)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FocentraCard(elevated = true) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Preferred Session Length", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                    Text(
                                        "${sessionMins}m",
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(25, 40, 45, 60, 90).forEach { m ->
                                        FocentraChip(label = "${m} min", selected = sessionMins == m, onClick = { sessionMins = m }, showCheck = true)
                                    }
                                }
                            }
                        }

                        3 -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            StatusPill(text = "Step 3 of 4")
                            Text("Your daily rhythm", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                            Text(
                                "Helps shape your study timetable.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Best Focus Window", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Early Morning", "Afternoon", "Evening", "Late Night").forEach { w ->
                                    FocentraChip(label = w, selected = studyWindow == w, onClick = { studyWindow = w }, showCheck = true)
                                }
                            }
                            FocentraTextField(value = wakeUp, onValueChange = { wakeUp = it }, label = "Wake-up time")
                            FocentraTextField(value = schoolTiming, onValueChange = { schoolTiming = it }, label = "School / College")
                            FocentraTextField(value = coachingTiming, onValueChange = { coachingTiming = it }, label = "Coaching (optional)")
                        }

                        4 -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            StatusPill(text = "Step 4 of 4")
                            Text("Optional Permissions", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                            Text(
                                "Enable only what you need.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            PermissionSetupCard(
                                icon = Icons.Default.Notifications,
                                title = "Notifications",
                                desc = "Timer updates and study reminders.",
                                granted = PermissionHelper.hasNotificationPermission(context),
                                onAction = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            )
                            PermissionSetupCard(
                                icon = Icons.Default.QueryStats,
                                title = "Usage Access",
                                desc = "Tracks daily screen time on your device.",
                                granted = PermissionHelper.hasUsageAccess(context),
                                onAction = { PermissionHelper.openUsageAccessSettings(context) }
                            )
                            PermissionSetupCard(
                                icon = Icons.Default.Shield,
                                title = "ScrollStop",
                                desc = "Pauses Reels & Shorts in supported apps.",
                                granted = PermissionHelper.isAccessibilityServiceEnabled(context),
                                onAction = { PermissionHelper.openAccessibilitySettings(context) }
                            )
                        }
                    }
                }

                if (step > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FocentraSecondaryButton(
                            text = "Back",
                            onClick = { step -= 1 },
                            modifier = Modifier.width(96.dp)
                        )
                        FocentraPrimaryButton(
                            text = if (step < 4) "Continue" else "Enter Focentra",
                            onClick = {
                                if (step < 4) step += 1 else finishAction()
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "onboarding_next_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    onGetStarted: () -> Unit,
    onContinueGuest: () -> Unit
) {
    val ext = FocentraThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(48.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(ext.cardElevated)
                    .border(1.dp, ext.cardBorder, RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.focentra_icon_fg_1797864090352),
                    contentDescription = "Focentra",
                    modifier = Modifier.size(74.dp).clip(RoundedCornerShape(18.dp))
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "Focentra",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp, letterSpacing = (-0.8).sp),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Focus deeply. Study calmly.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FocentraPrimaryButton(
                text = "Get Started",
                onClick = onGetStarted,
                testTag = "welcome_get_started_button"
            )
            TextButton(
                onClick = onContinueGuest,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("welcome_guest_button")
            ) {
                Text(
                    text = "Skip for now",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PermissionSetupCard(
    icon: ImageVector,
    title: String,
    desc: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    FocentraCard(elevated = true, highlightedBorder = granted) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FocentraIconWell(icon = icon, size = 42.dp, iconSize = 21.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (granted) {
                StatusPill(text = "Granted")
            } else {
                TextButton(onClick = onAction) {
                    Text("Allow", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
