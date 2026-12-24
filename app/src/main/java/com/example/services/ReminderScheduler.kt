package com.example.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.FocentraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScheduleBlockEntity
import com.example.domain.PlannerEngine
import com.example.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Zero-cost local study reminder scheduler built on Android AlarmManager (inexact / allow-while-idle).
 * - Requires no exact-alarm special permission and no cloud push service.
 * - Supports customizable schedule lead time, daily goal check-in hour, exam countdown hour,
 *   and weekly progress summary (Sunday 20:00 local time).
 * - Respects master and per-category notification toggles and avoids repetitive notifications.
 */
object ReminderScheduler {
    const val REQ_GOAL = 5201
    const val REQ_SCHEDULE = 5202
    const val REQ_EXAM = 5203
    const val REQ_TIMER_COMPLETE = 5204
    const val REQ_BLOCK_SCHEDULE = 5205
    const val REQ_WEEKLY_SUMMARY = 5206
    const val REQ_TIMER_SNOOZE = 5207
    const val REQ_ALARM_STOP = 5208

    const val ACTION_TIMER_COMPLETE_ALARM = "com.example.focentra.ACTION_TIMER_COMPLETE_ALARM"
    const val ACTION_ALARM_STOP = "com.example.focentra.ACTION_ALARM_STOP"
    const val ACTION_ALARM_SNOOZE = "com.example.focentra.ACTION_ALARM_SNOOZE"
    const val ACTION_TIMER_SNOOZE_FIRED = "com.example.focentra.ACTION_TIMER_SNOOZE_FIRED"
    const val EXTRA_EXPECTED_STARTED_AT = "expected_started_at"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun syncAllAsync(context: Context) {
        val appCtx = context.applicationContext
        scope.launch {
            syncAll(appCtx)
        }
    }

    suspend fun syncAll(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = PreferencesRepository(context).userPreferences.first()
        if (!prefs.notificationsEnabled) {
            cancelAll(context)
            return
        }

        val db = FocentraDatabase.getInstance(context)
        val now = System.currentTimeMillis()

        // 1. Daily goal encouragement reminder (customizable hour)
        if (prefs.goalRemindersEnabled) {
            val triggerAt = nextDailyHourTrigger(prefs.goalReminderHour.coerceIn(15, 22), now)
            val todayMins = db.focusSessionDao().getTotalSecondsForDay(TimeUtils.todayKey()) / 60
            val goalMins = prefs.dailyGoalMinutes.coerceAtLeast(15)
            val body = if (todayMins >= goalMins) {
                "Daily goal achieved! Rest well and keep your momentum steady."
            } else {
                "${TimeUtils.formatDurationMinutes(goalMins - todayMins)} left toward today's focus goal — even a short block counts."
            }
            scheduleOneShot(
                context = context,
                alarmManager = alarmManager,
                requestCode = REQ_GOAL,
                triggerAtMillis = triggerAt,
                title = "Daily Study Check-In",
                body = body
            )
        } else {
            cancel(context, alarmManager, REQ_GOAL)
        }

        // 2. Next upcoming study schedule block reminder (customizable lead time)
        if (prefs.scheduleRemindersEnabled) {
            val blocks = db.scheduleBlockDao().getAllOnce()
            val leadMins = prefs.scheduleReminderLeadMinutes.coerceIn(5, 30)
            val nextTrigger = findNextScheduleBlockTrigger(blocks, now, leadMins)
            if (nextTrigger != null) {
                scheduleOneShot(
                    context = context,
                    alarmManager = alarmManager,
                    requestCode = REQ_SCHEDULE,
                    triggerAtMillis = nextTrigger.first,
                    title = "Upcoming: ${nextTrigger.second}",
                    body = "Starts in $leadMins min (${nextTrigger.third}). Open Focentra to begin."
                )
            } else {
                cancel(context, alarmManager, REQ_SCHEDULE)
            }
        } else {
            cancel(context, alarmManager, REQ_SCHEDULE)
        }

        // 3. Upcoming exam countdown reminder (customizable morning/evening hour)
        if (prefs.examRemindersEnabled) {
            val exams = db.examProfileDao().getAllOnce()
                .filter { it.examDateMillis > now }
                .sortedBy { it.examDateMillis }
            val nearest = exams.firstOrNull()
            if (nearest != null) {
                val triggerAt = nextDailyHourTrigger(prefs.examReminderHour.coerceIn(6, 20), now)
                val daysLeft = TimeUnit.MILLISECONDS.toDays(nearest.examDateMillis - triggerAt)
                    .coerceAtLeast(0L)
                scheduleOneShot(
                    context = context,
                    alarmManager = alarmManager,
                    requestCode = REQ_EXAM,
                    triggerAtMillis = triggerAt,
                    title = "${nearest.name} in $daysLeft days",
                    body = "One focused revision block today keeps syllabus progress steady."
                )
            } else {
                cancel(context, alarmManager, REQ_EXAM)
            }
        } else {
            cancel(context, alarmManager, REQ_EXAM)
        }

        // 4. Weekly progress summary (Sunday 20:00 local time)
        if (prefs.weeklySummaryRemindersEnabled) {
            val triggerAt = nextWeeklySummaryTrigger(now)
            val oldestWeekKey = TimeUtils.dayKeyForOffset(6)
            val weekMins = db.focusSessionDao().getTotalSecondsSince(oldestWeekKey) / 60
            val goalMins = prefs.weeklyGoalMinutes.coerceAtLeast(60)
            val pct = ((weekMins.toFloat() / goalMins) * 100f).toInt().coerceIn(0, 200)
            val body = if (weekMins > 0) {
                "You focused ${TimeUtils.formatDurationMinutes(weekMins)} this week ($pct% of weekly goal). Tap to review your insights."
            } else {
                "Start fresh next week with one calm 25-minute session."
            }
            scheduleOneShot(
                context = context,
                alarmManager = alarmManager,
                requestCode = REQ_WEEKLY_SUMMARY,
                triggerAtMillis = triggerAt,
                title = "Weekly Study Summary",
                body = body
            )
        } else {
            cancel(context, alarmManager, REQ_WEEKLY_SUMMARY)
        }

        // 5. Next active Focus Shield blocking schedule start reminder
        if (prefs.scheduleRemindersEnabled) {
            val blockingSchedules = db.blockingScheduleDao().getAllOnce()
            val nextBlockTrigger = findNextBlockingScheduleTrigger(blockingSchedules, now)
            if (nextBlockTrigger != null) {
                scheduleOneShot(
                    context = context,
                    alarmManager = alarmManager,
                    requestCode = REQ_BLOCK_SCHEDULE,
                    triggerAtMillis = nextBlockTrigger.first,
                    title = "Focus Shield: ${nextBlockTrigger.second}",
                    body = "Distraction blocking window started (${nextBlockTrigger.third})."
                )
            } else {
                cancel(context, alarmManager, REQ_BLOCK_SCHEDULE)
            }
        } else {
            cancel(context, alarmManager, REQ_BLOCK_SCHEDULE)
        }
    }

    internal fun nextDailyHourTrigger(hourOfDay: Int, nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    internal fun nextWeeklySummaryTrigger(nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis + 60_000L) {
                add(Calendar.WEEK_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    internal fun findNextBlockingScheduleTrigger(
        schedules: List<BlockingScheduleEntity>,
        nowMillis: Long
    ): Triple<Long, String, String>? {
        val active = schedules.filter { it.isEnabled && !it.temporarilyPaused && (it.daysMask and 0b1111111) != 0 }
        if (active.isEmpty()) return null
        val today = PlannerEngine.todayKey(nowMillis)
        var best: Triple<Long, String, String>? = null
        for (dayOffset in 0..7) {
            val dateKey = PlannerEngine.shiftDateKey(today, dayOffset)
            val bitIdx = PlannerEngine.dayBitIndex(dateKey)
            for (sch in active) {
                if (((sch.daysMask shr bitIdx) and 1) == 0) continue
                val startCal = PlannerEngine.parseDateKeyToCalendar(dateKey).apply {
                    set(Calendar.HOUR_OF_DAY, sch.startHour.coerceIn(0, 23))
                    set(Calendar.MINUTE, sch.startMinute.coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val t = startCal.timeInMillis
                if (t > nowMillis + 30_000L && (best == null || t < best.first)) {
                    val range = "${TimeUtils.formatTimeOfDay(sch.startHour, sch.startMinute)}–${TimeUtils.formatTimeOfDay(sch.endHour, sch.endMinute)}"
                    best = Triple(t, sch.title, range)
                }
            }
        }
        return best
    }

    internal fun findNextScheduleBlockTrigger(
        blocks: List<ScheduleBlockEntity>,
        nowMillis: Long,
        leadMinutes: Int = 5
    ): Triple<Long, String, String>? {
        if (blocks.isEmpty()) return null
        val safeLead = leadMinutes.coerceIn(5, 30)
        val today = PlannerEngine.todayKey(nowMillis)
        var best: Triple<Long, String, String>? = null

        for (dayOffset in 0..7) {
            val dateKey = PlannerEngine.shiftDateKey(today, dayOffset)
            for (b in blocks) {
                if (!PlannerEngine.occursOnDate(b, dateKey)) continue
                if (PlannerEngine.isCompletedOn(b, dateKey)) continue
                val blockCal = PlannerEngine.parseDateKeyToCalendar(dateKey).apply {
                    set(Calendar.HOUR_OF_DAY, b.startHour)
                    set(Calendar.MINUTE, b.startMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MINUTE, -safeLead)
                }
                val t = blockCal.timeInMillis
                if (t > nowMillis + 30_000L) {
                    if (best == null || t < best.first) {
                        val timeLabel = TimeUtils.formatTimeOfDay(b.startHour, b.startMinute)
                        best = Triple(t, b.title, timeLabel)
                    }
                }
            }
        }
        return best
    }

    private fun scheduleOneShot(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerAtMillis: Long,
        title: String,
        body: String
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("title", title)
            putExtra("body", body)
            putExtra("request_code", requestCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun scheduleTimerCompleteAlarm(
        context: Context,
        triggerAtMillis: Long,
        expectedStartedAtMillis: Long
    ) {
        if (triggerAtMillis <= 0L) {
            cancelTimerCompleteAlarm(context)
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TIMER_COMPLETE_ALARM
            putExtra(EXTRA_EXPECTED_STARTED_AT, expectedStartedAtMillis)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_TIMER_COMPLETE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(context, alarmManager, triggerAtMillis, pi)
    }

    fun scheduleSnoozeAlarm(
        context: Context,
        title: String,
        body: String,
        delayMinutes: Int = 5
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = System.currentTimeMillis() + delayMinutes.coerceIn(1, 30) * 60_000L
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TIMER_SNOOZE_FIRED
            putExtra("title", title)
            putExtra("body", body)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_TIMER_SNOOZE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(context, alarmManager, triggerAt, pi)
    }

    fun cancelSnoozeAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TIMER_SNOOZE_FIRED
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_TIMER_SNOOZE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }

    private fun scheduleExactOrFallback(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pi: PendingIntent
    ) {
        runCatching {
            if (PermissionHelper.canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }.onFailure {
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }

    fun cancelTimerCompleteAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TIMER_COMPLETE_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_TIMER_COMPLETE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }

    fun cancelAll(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancel(context, alarmManager, REQ_GOAL)
        cancel(context, alarmManager, REQ_SCHEDULE)
        cancel(context, alarmManager, REQ_EXAM)
        cancel(context, alarmManager, REQ_WEEKLY_SUMMARY)
        cancel(context, alarmManager, REQ_BLOCK_SCHEDULE)
        cancelTimerCompleteAlarm(context)
        cancelSnoozeAlarm(context)
    }

    private fun cancel(context: Context, alarmManager: AlarmManager, requestCode: Int) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }
}
