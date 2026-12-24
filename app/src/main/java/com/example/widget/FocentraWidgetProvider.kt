package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.FocentraDatabase
import com.example.data.local.PreferencesRepository
import com.example.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Battery-friendly Focentra home-screen widget.
 * - Uses a single shared SupervisorJob IO scope instead of allocating a new scope per refresh.
 * - Shows today's focused time, daily goal, completion percentage bar, and Quick Start Focus CTA.
 * - Updates immediately on session completion / goal edits, with a gentle 1-hour periodic fallback.
 */
class FocentraWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                updateAllSuspend(context.applicationContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun refreshWidgets(context: Context) {
            val appCtx = context.applicationContext
            val mgr = AppWidgetManager.getInstance(appCtx) ?: return
            val ids = mgr.getAppWidgetIds(ComponentName(appCtx, FocentraWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                widgetScope.launch {
                    updateAllSuspend(appCtx, mgr, ids)
                }
            }
        }

        private suspend fun updateAllSuspend(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val db = FocentraDatabase.getInstance(context)
            val prefs = PreferencesRepository(context).userPreferences.first()
            val todayKey = TimeUtils.todayKey()
            val todayMins = db.focusSessionDao().getTotalSecondsForDay(todayKey) / 60
            val goalMins = prefs.dailyGoalMinutes.coerceAtLeast(1)
            val remainingMins = (goalMins - todayMins).coerceAtLeast(0)
            val percent = ((todayMins.toFloat() / goalMins) * 100f).toInt().coerceIn(0, 100)

            val focusIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", "focus")
            }
            val focusPi = PendingIntent.getActivity(
                context, 102, focusIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val homeIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", "home")
            }
            val homePi = PendingIntent.getActivity(
                context, 103, homeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_focentra)
                views.setTextViewText(R.id.widget_percent, "$percent%")
                views.setTextViewText(
                    R.id.widget_progress,
                    "${TimeUtils.formatDurationMinutes(todayMins)} / ${TimeUtils.formatDurationMinutes(goalMins)}"
                )
                views.setProgressBar(R.id.widget_progress_bar, 100, percent, false)
                views.setTextViewText(
                    R.id.widget_remaining,
                    if (remainingMins == 0) "Daily goal complete!" else "${TimeUtils.formatDurationMinutes(remainingMins)} remaining today"
                )
                views.setOnClickPendingIntent(R.id.widget_root, homePi)
                views.setOnClickPendingIntent(R.id.widget_cta, focusPi)
                mgr.updateAppWidget(id, views)
            }
        }
    }
}
