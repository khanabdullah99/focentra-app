package com.example.services

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.FocentraApp
import com.example.MainActivity
import com.example.R
import com.example.data.local.PersistedTimerState
import com.example.domain.TimeUtils
import com.example.domain.TimerCalculator
import com.example.widget.FocentraWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Battery-friendly foreground timer service.
 * - Uses native Android chronometer notifications instead of 1-second polling/notify loops.
 * - Observes persisted DataStore state reactively via Flow and registers a Doze-safe backup alarm.
 * - Completes timers / advances Pomodoro phases through the mutex-guarded FocusSessionManager
 *   so background completions work reliably even when MainActivity is closed or killed.
 */
class FocusTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var observerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as FocentraApp).container
        when (intent?.action) {
            ACTION_STOP -> {
                ReminderScheduler.cancelTimerCompleteAlarm(applicationContext)
                stopTimerService()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_RESUME -> {
                serviceScope.launch {
                    val updated = container.sessionManager.togglePause()
                    if (updated?.isPaused == true) {
                        container.ambientSoundEngine.stop()
                        ReminderScheduler.cancelTimerCompleteAlarm(applicationContext)
                    } else if (updated != null && updated.mode != "STOPWATCH" && updated.targetEndAtMillis > 0L) {
                        ReminderScheduler.scheduleTimerCompleteAlarm(
                            applicationContext,
                            updated.targetEndAtMillis,
                            updated.startedAtMillis
                        )
                    }
                    FocentraWidgetProvider.refreshWidgets(applicationContext)
                }
                return START_STICKY
            }
            ACTION_SKIP_PHASE -> {
                serviceScope.launch {
                    val next = container.sessionManager.skipPomodoroPhase()
                    if (next != null && !next.isPaused && next.targetEndAtMillis > 0L) {
                        ReminderScheduler.scheduleTimerCompleteAlarm(
                            applicationContext,
                            next.targetEndAtMillis,
                            next.startedAtMillis
                        )
                    } else {
                        ReminderScheduler.cancelTimerCompleteAlarm(applicationContext)
                    }
                    FocentraWidgetProvider.refreshWidgets(applicationContext)
                }
                return START_STICKY
            }
            ACTION_FINISH -> {
                serviceScope.launch {
                    ReminderScheduler.cancelTimerCompleteAlarm(applicationContext)
                    val outcome = container.sessionManager.finishSession(completedFull = false)
                    container.ambientSoundEngine.stop()
                    FocentraWidgetProvider.refreshWidgets(applicationContext)
                    if (outcome != null && outcome.durationSeconds >= 60) {
                        postCompletionNotification(
                            "Session Saved • ${outcome.subjectName}",
                            "${TimeUtils.formatDurationSecondsClock(outcome.durationSeconds)} focused (+${outcome.xpEarned} XP)"
                        )
                    }
                    stopTimerService()
                }
                return START_NOT_STICKY
            }
        }

        // Immediately satisfy Android's startForeground requirement
        startForeground(
            NOTIF_ID,
            buildStatusNotification(
                state = PersistedTimerState(isActive = true, subjectName = "Focus Session"),
                title = "Focus Session Active",
                content = "Tap to return to Focentra"
            )
        )

        if (observerJob?.isActive != true) {
            observerJob = serviceScope.launch {
                container.repository.timerState.collectLatest { state ->
                    if (!state.isActive) {
                        ReminderScheduler.cancelTimerCompleteAlarm(applicationContext)
                        FocentraWidgetProvider.refreshWidgets(applicationContext)
                        stopTimerService()
                        return@collectLatest
                    }

                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    val now = System.currentTimeMillis()
                    val snap = TimerCalculator.computeSnapshot(state, now)

                    val title = when {
                        state.mode == "POMODORO" && state.pomodoroPhase == "SHORT_BREAK" ->
                            "Short Break • ${state.subjectName}"
                        state.mode == "POMODORO" && state.pomodoroPhase == "LONG_BREAK" ->
                            "Long Break • ${state.subjectName}"
                        state.mode == "POMODORO" ->
                            "Pomodoro #${state.completedPomodoroCycles + 1} • ${state.subjectName}"
                        state.mode == "DEEP_FOCUS" ->
                            "Deep Focus • ${state.subjectName}"
                        else -> "Studying ${state.subjectName}"
                    }
                    val content = when {
                        state.isPaused && state.mode != "STOPWATCH" -> {
                            "Paused • ${TimeUtils.formatDurationSecondsClock(snap.remainingSeconds)} left"
                        }
                        state.isPaused -> {
                            "Paused • ${TimeUtils.formatDurationSecondsClock(snap.elapsedSeconds)} elapsed"
                        }
                        state.mode == "STOPWATCH" -> "Stopwatch running • Tap to open"
                        state.pomodoroPhase != "FOCUS" -> "Rest your eyes before the next cycle"
                        state.focusShieldEnabled -> "Focus Shield active • Stay in flow"
                        else -> "Timer running • Tap to open"
                    }

                    nm.notify(NOTIF_ID, buildStatusNotification(state, title, content))

                    // Manage Doze-safe completion backup alarm
                    if (!state.isPaused && state.mode != "STOPWATCH" && state.targetEndAtMillis > now) {
                        ReminderScheduler.scheduleTimerCompleteAlarm(
                            applicationContext,
                            state.targetEndAtMillis,
                            state.startedAtMillis
                        )
                    } else {
                        ReminderScheduler.cancelTimerCompleteAlarm(applicationContext)
                    }

                    // Auto-resume Flexible mode pause
                    if (state.isPaused && state.breakResumeAtMillis > 0L) {
                        val waitMs = (state.breakResumeAtMillis - now).coerceAtLeast(0L)
                        delay(waitMs)
                        container.sessionManager.togglePause()
                        return@collectLatest
                    }

                    // Single-shot wait until countdown / Pomodoro end (zero polling)
                    if (!state.isPaused && state.mode != "STOPWATCH" && state.targetEndAtMillis > 0L) {
                        val remainingMs = (state.targetEndAtMillis - now).coerceAtLeast(0L)
                        if (remainingMs > 0L) {
                            delay(remainingMs)
                        }
                        ReminderScheduler.cancelTimerCompleteAlarm(applicationContext)
                        if (state.mode == "POMODORO") {
                            val next = container.sessionManager.advancePomodoroPhase()
                            if (next != null) {
                                FocentraWidgetProvider.refreshWidgets(applicationContext)
                                val prefs = container.repository.userPreferences.first()
                                val isBreakTransition = next.pomodoroPhase != "FOCUS"
                                val allowed = prefs.notificationsEnabled &&
                                    if (isBreakTransition) prefs.breakRemindersEnabled else prefs.completionRemindersEnabled
                                container.soundManager.playSfx(
                                    if (isBreakTransition) FocentraSfx.BREAK_START else FocentraSfx.BREAK_COMPLETE,
                                    prefs
                                )
                                if (allowed) {
                                    val msg = when {
                                        next.pomodoroPhase == "FOCUS" && next.isPaused ->
                                            "Break finished — tap Resume to start the next focus cycle on ${next.subjectName}."
                                        next.pomodoroPhase == "FOCUS" ->
                                            "Break complete — time for the next focus cycle on ${next.subjectName}."
                                        next.isPaused ->
                                            "Focus cycle complete! Tap Resume for your ${next.targetDurationSeconds / 60}-minute break."
                                        else ->
                                            "Focus cycle complete! Enjoy a ${next.targetDurationSeconds / 60}-minute break."
                                    }
                                    NotificationHelper.showFocusCompleteAlarmNotification(
                                        context = applicationContext,
                                        title = "Pomodoro Phase Complete",
                                        body = msg,
                                        enableVibration = prefs.alarmVibrationEnabled
                                    )
                                }
                            }
                        } else {
                            val outcome = container.sessionManager.finishSession(completedFull = true)
                            container.ambientSoundEngine.stop()
                            FocentraWidgetProvider.refreshWidgets(applicationContext)
                            val prefs = container.repository.userPreferences.first()
                            if (outcome != null) {
                                val alarmKey = "session_${outcome.sessionId}_${outcome.durationSeconds}"
                                container.soundManager.playFocusCompleteAlarm(prefs, sessionKey = alarmKey)
                                if (prefs.notificationsEnabled && prefs.completionRemindersEnabled) {
                                    NotificationHelper.showFocusCompleteAlarmNotification(
                                        context = applicationContext,
                                        title = "Focus session complete",
                                        body = "${outcome.subjectName} • ${TimeUtils.formatDurationSecondsClock(outcome.durationSeconds)} finished.",
                                        enableVibration = prefs.alarmVibrationEnabled
                                    )
                                }
                                if (prefs.notificationsEnabled && prefs.achievementNotificationsEnabled) {
                                    val unseen = container.repository.getUnseenUnlockedAchievements()
                                    unseen.take(2).forEach { ach ->
                                        NotificationHelper.showAchievementUnlockedNotification(
                                            applicationContext,
                                            ach.code,
                                            ach.title,
                                            ach.description
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun buildStatusNotification(
        state: PersistedTimerState,
        title: String,
        content: String
    ): android.app.Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "focus")
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeIntent = Intent(this, FocusTimerService::class.java).setAction(ACTION_PAUSE_RESUME)
        val pauseResumePending = PendingIntent.getService(
            this, 1, pauseResumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val finishIntent = Intent(this, FocusTimerService::class.java).setAction(ACTION_FINISH)
        val finishPending = PendingIntent.getService(
            this, 2, finishIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_FOCUS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openPending)
            .addAction(
                if (state.isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (state.isPaused) "Resume" else "Pause",
                pauseResumePending
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Finish",
                finishPending
            )

        if (state.mode == "POMODORO" && state.pomodoroPhase != "FOCUS") {
            val skipIntent = Intent(this, FocusTimerService::class.java).setAction(ACTION_SKIP_PHASE)
            val skipPending = PendingIntent.getService(
                this, 3, skipIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                android.R.drawable.ic_media_next,
                "Skip Break",
                skipPending
            )
        }

        if (!state.isPaused && state.isActive) {
            val now = System.currentTimeMillis()
            val snap = TimerCalculator.computeSnapshot(state, now)
            if (state.mode == "STOPWATCH") {
                builder.setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(false)
                    .setWhen(now - snap.elapsedMillis)
            } else if (state.targetEndAtMillis > now) {
                builder.setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(state.targetEndAtMillis)
            }
        } else {
            builder.setShowWhen(false).setUsesChronometer(false)
        }

        return builder.build()
    }

    private fun postCompletionNotification(title: String, body: String) {
        if (!PermissionHelper.hasNotificationPermission(this)) return
        NotificationHelper.ensureChannels(this)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "focus")
        }
        val pi = PendingIntent.getActivity(
            this,
            NOTIF_COMPLETE_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_COMPLETE_ID, notif)
    }

    private fun stopTimerService() {
        observerJob?.cancel()
        observerJob = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.focentra.ACTION_START_TIMER"
        const val ACTION_STOP = "com.example.focentra.ACTION_STOP_TIMER"
        const val ACTION_PAUSE_RESUME = "com.example.focentra.ACTION_PAUSE_RESUME_TIMER"
        const val ACTION_FINISH = "com.example.focentra.ACTION_FINISH_TIMER"
        const val ACTION_SKIP_PHASE = "com.example.focentra.ACTION_SKIP_PHASE_TIMER"
        private const val NOTIF_ID = 4101
        private const val NOTIF_COMPLETE_ID = 4102

        fun start(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).setAction(ACTION_START)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            ReminderScheduler.cancelTimerCompleteAlarm(context)
            val intent = Intent(context, FocusTimerService::class.java).setAction(ACTION_STOP)
            runCatching { context.stopService(intent) }
        }
    }
}
