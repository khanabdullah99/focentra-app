package com.example.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.widget.FocentraWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Reschedules local study reminders and refreshes home-screen widgets after reboot or clock changes.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            receiverScope.launch {
                try {
                    val container = (appCtx as? com.example.FocentraApp)?.container
                    if (container != null) {
                        val res = container.sessionManager.reconcileExpired()
                        val outcome = res.completedOutcome
                        if (outcome != null) {
                            val prefs = container.repository.userPreferences.first()
                            if (prefs.notificationsEnabled && prefs.completionRemindersEnabled) {
                                NotificationHelper.showFocusCompleteAlarmNotification(
                                    context = appCtx,
                                    title = "Focus session complete",
                                    body = "Your study session finished while the device restarted.",
                                    enableVibration = prefs.alarmVibrationEnabled
                                )
                            }
                        } else {
                            val timer = container.repository.timerState.first()
                            if (timer.isActive && !timer.isPaused && timer.mode != "STOPWATCH" && timer.targetEndAtMillis > System.currentTimeMillis()) {
                                ReminderScheduler.scheduleTimerCompleteAlarm(
                                    appCtx,
                                    timer.targetEndAtMillis,
                                    timer.startedAtMillis
                                )
                            }
                        }
                    }
                    ReminderScheduler.syncAll(appCtx)
                    FocentraWidgetProvider.refreshWidgets(appCtx)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    }
}
