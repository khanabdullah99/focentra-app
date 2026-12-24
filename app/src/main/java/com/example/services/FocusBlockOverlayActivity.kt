package com.example.services

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.FocentraApp
import com.example.MainActivity
import com.example.data.local.PersistedTimerState
import com.example.data.local.UserPreferences
import com.example.domain.TimeUtils
import com.example.domain.TimerCalculator
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraPrimaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.FocentraTheme
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay

/**
 * Non-trapping Focus Shield intervention screen.
 * Always provides "Return to Study" and a safe "Close & Go Home" exit.
 */
class FocusBlockOverlayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "BLOCKED_APP"
        val intentSubject = intent.getStringExtra(EXTRA_SUBJECT) ?: "Your Study Goal"
        val initialRemaining = intent.getIntExtra(EXTRA_REMAINING_SECONDS, 0)
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty()
        val scheduleTitle = intent.getStringExtra(EXTRA_SCHEDULE_TITLE).orEmpty()
        val repo = (application as FocentraApp).container.repository

        setContent {
            val prefs by repo.userPreferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
            val timer by repo.timerState.collectAsStateWithLifecycle(initialValue = PersistedTimerState())
            var liveRemaining by remember { mutableIntStateOf(initialRemaining) }

            LaunchedEffect(timer) {
                if (timer.isActive && timer.mode != "STOPWATCH") {
                    while (true) {
                        val snap = TimerCalculator.computeSnapshot(timer, System.currentTimeMillis())
                        liveRemaining = snap.remainingSeconds
                        if (snap.isExpired) break
                        delay(1000L)
                    }
                }
            }

            val displaySubject = if (timer.isActive && timer.subjectName.isNotBlank()) timer.subjectName else intentSubject
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !prefs.darkModeEnabled
            }
            FocentraTheme(darkTheme = prefs.darkModeEnabled) {
                FocentraBackdrop(bottomGlow = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        StatusPill(
                            text = when (reason) {
                                "SHORT_VIDEO" -> "SCROLLSTOP ACTIVE"
                                "DAILY_LIMIT" -> "DAILY LIMIT REACHED"
                                else -> "FOCUS SHIELD ACTIVE"
                            },
                            icon = Icons.Default.Shield
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Focus Shield",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = when (reason) {
                                "SHORT_VIDEO" -> "Take control of\nyour attention."
                                "DAILY_LIMIT" -> "Daily limit reached\nfor ${appLabel.ifBlank { "this app" }}."
                                else -> "Your goals deserve\nyour attention."
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (reason == "SHORT_VIDEO") {
                                "Your study session is waiting."
                            } else {
                                "Return to your study session."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        FocentraCard(elevated = true, highlightedBorder = true) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (appLabel.isNotBlank() && (reason == "BLOCKED_APP" || reason == "SHORT_VIDEO")) {
                                    Text(
                                        text = if (reason == "SHORT_VIDEO") "$appLabel paused" else "$appLabel is paused",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                                Text(
                                    text = buildString {
                                        append("Current focus: $displaySubject")
                                        if (scheduleTitle.isNotBlank()) append("\nSchedule: $scheduleTitle")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (liveRemaining > 0) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = TimeUtils.formatDurationSecondsClock(liveRemaining),
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "remaining in this session",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(28.dp))
                        FocentraPrimaryButton(
                            text = "RETURN TO STUDY",
                            onClick = {
                                val back = Intent(this@FocusBlockOverlayActivity, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra("open_tab", "focus")
                                }
                                startActivity(back)
                                finish()
                            },
                            testTag = "overlay_return_study_button"
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(onClick = { goHome() }) {
                            Text(
                                text = "Close & Go Home",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    private fun goHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
        finish()
    }

    companion object {
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_REMAINING_SECONDS = "extra_remaining_seconds"
        const val EXTRA_APP_LABEL = "extra_app_label"
        const val EXTRA_SCHEDULE_TITLE = "extra_schedule_title"
    }
}
