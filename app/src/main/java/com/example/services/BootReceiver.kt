package com.example.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.widget.FocentraWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
            receiverScope.launch {
                try {
                    ReminderScheduler.syncAll(context.applicationContext)
                    FocentraWidgetProvider.refreshWidgets(context.applicationContext)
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
