package com.example.services

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.FocentraApp
import com.example.MainActivity
import com.example.R
import com.example.domain.TimeUtils
import com.example.widget.FocentraWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    companion object {
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val appCtx = context.applicationContext
        val container = (appCtx as? FocentraApp)?.container

        when (intent.action) {
            ReminderScheduler.ACTION_ALARM_STOP -> {
                container?.soundManager?.stopAlarm()
                ReminderScheduler.cancelSnoozeAlarm(appCtx)
                NotificationHelper.cancelFocusAlarmNotification(appCtx)
                return
            }
            ReminderScheduler.ACTION_ALARM_SNOOZE -> {
                container?.soundManager?.stopAlarm()
                NotificationHelper.cancelFocusAlarmNotification(appCtx)
                val title = intent.getStringExtra("title") ?: "Focus session complete"
                val body = intent.getStringExtra("body") ?: "Your study session is finished."
                ReminderScheduler.scheduleSnoozeAlarm(appCtx, title, body, delayMinutes = 5)
                return
            }
            ReminderScheduler.ACTION_TIMER_SNOOZE_FIRED -> {
                val pendingResult = goAsync()
                receiverScope.launch {
                    try {
                        val prefs = container?.repository?.userPreferences?.first()
                        val title = intent.getStringExtra("title") ?: "Focus session reminder"
                        val body = intent.getStringExtra("body") ?: "Your study session finished 5 minutes ago."
                        if (prefs != null) {
                            container.soundManager.playFocusCompleteAlarm(
                                prefs = prefs,
                                sessionKey = "snooze_${System.currentTimeMillis() / 60_000L}"
                            )
                        }
                        NotificationHelper.showFocusCompleteAlarmNotification(
                            context = appCtx,
                            title = title,
                            body = body,
                            enableVibration = prefs?.alarmVibrationEnabled ?: true
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
                return
            }
            ReminderScheduler.ACTION_TIMER_COMPLETE_ALARM -> {
                val expectedStartedAt = intent.getLongExtra(ReminderScheduler.EXTRA_EXPECTED_STARTED_AT, 0L)
                val pendingResult = goAsync()
                receiverScope.launch {
                    try {
                        val appContainer = (appCtx as FocentraApp).container
                        val result = appContainer.sessionManager.reconcileExpired(expectedStartedAt)
                        val outcome = result.completedOutcome
                        val advanced = result.advancedPomodoroState
                        val prefs = appContainer.repository.userPreferences.first()
                        when {
                            outcome != null -> {
                                appContainer.ambientSoundEngine.stop()
                                FocentraWidgetProvider.refreshWidgets(appCtx)
                                val alarmKey = "session_${outcome.sessionId}_${outcome.durationSeconds}"
                                appContainer.soundManager.playFocusCompleteAlarm(prefs, sessionKey = alarmKey)
                                if (prefs.notificationsEnabled && prefs.completionRemindersEnabled) {
                                    NotificationHelper.showFocusCompleteAlarmNotification(
                                        context = appCtx,
                                        title = "Focus session complete",
                                        body = "${outcome.subjectName} • ${TimeUtils.formatDurationSecondsClock(outcome.durationSeconds)} finished.",
                                        enableVibration = prefs.alarmVibrationEnabled
                                    )
                                }
                                if (prefs.notificationsEnabled && prefs.achievementNotificationsEnabled) {
                                    val unseen = appContainer.repository.getUnseenUnlockedAchievements()
                                    unseen.take(2).forEach { ach ->
                                        NotificationHelper.showAchievementUnlockedNotification(
                                            appCtx,
                                            ach.code,
                                            ach.title,
                                            ach.description
                                        )
                                    }
                                }
                            }
                            advanced != null -> {
                                FocentraWidgetProvider.refreshWidgets(appCtx)
                                val isBreakTransition = advanced.pomodoroPhase != "FOCUS"
                                val allowed = prefs.notificationsEnabled &&
                                    if (isBreakTransition) prefs.breakRemindersEnabled else prefs.completionRemindersEnabled
                                appContainer.soundManager.playSfx(
                                    if (isBreakTransition) FocentraSfx.BREAK_START else FocentraSfx.BREAK_COMPLETE,
                                    prefs
                                )
                                if (allowed) {
                                    val msg = when {
                                        advanced.pomodoroPhase == "FOCUS" && advanced.isPaused ->
                                            "Break finished — tap to start your next focus cycle on ${advanced.subjectName}."
                                        advanced.pomodoroPhase == "FOCUS" ->
                                            "Break complete — time for the next focus cycle on ${advanced.subjectName}."
                                        advanced.isPaused ->
                                            "Focus cycle complete! Tap when ready for your ${advanced.targetDurationSeconds / 60}-minute break."
                                        else ->
                                            "Focus cycle complete! Enjoy a ${advanced.targetDurationSeconds / 60}-minute break."
                                    }
                                    NotificationHelper.showFocusCompleteAlarmNotification(
                                        context = appCtx,
                                        title = "Pomodoro Phase Complete",
                                        body = msg,
                                        enableVibration = prefs.alarmVibrationEnabled
                                    )
                                }
                                if (!advanced.isPaused) {
                                    ReminderScheduler.scheduleTimerCompleteAlarm(
                                        appCtx,
                                        advanced.targetEndAtMillis,
                                        advanced.startedAtMillis
                                    )
                                }
                            }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
                return
            }
        }

        val title = intent.getStringExtra("title") ?: "Time to Focus"
        val body = intent.getStringExtra("body") ?: "Your planned study session is ready in Focentra."
        val notifId = intent.getIntExtra("request_code", title.hashCode())
        val openTab = when (notifId) {
            ReminderScheduler.REQ_SCHEDULE -> "planner"
            ReminderScheduler.REQ_WEEKLY_SUMMARY -> "insights"
            ReminderScheduler.REQ_EXAM -> "home"
            else -> "focus"
        }
        postNotification(context, notifId, title, body, openTab)
        ReminderScheduler.syncAllAsync(context.applicationContext)
    }

    private fun postNotification(
        context: Context,
        notifId: Int,
        title: String,
        body: String,
        openTab: String = "focus"
    ) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        NotificationHelper.ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", openTab)
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, notif)
    }
}
