package com.example.services

import android.app.AppOpsManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import android.util.LruCache
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.DailyMeasuredMinutes
import com.example.domain.FocusShieldEngine
import com.example.domain.HourlyMeasuredMinutes
import com.example.domain.MeasuredAppUsage
import com.example.domain.ScreenTimeAnalyticsEngine
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

data class AppUsageItem(
    val packageName: String,
    val appLabel: String,
    val totalMinutesToday: Int,
    val category: String
)

data class UsageStatsReport(
    val hasAccess: Boolean,
    val totalMinutesToday: Int,
    val socialMinutesToday: Int,
    val entertainmentMinutesToday: Int,
    val apps: List<AppUsageItem>,
    val gamingMinutesToday: Int = 0
)

data class UsageAnalyticsBundle(
    val hasAccess: Boolean = false,
    val fetchedAtMillis: Long = 0L,
    val todayApps: List<MeasuredAppUsage> = emptyList(),
    val todayHourly: List<HourlyMeasuredMinutes> = emptyList(),
    val todayTotalMinutes: Int = 0,
    val yesterdayTotalMinutes: Int = 0,
    val hasYesterdayData: Boolean = false,
    val weekApps: List<MeasuredAppUsage> = emptyList(),
    val weekDaily: List<DailyMeasuredMinutes> = emptyList(),
    val monthApps: List<MeasuredAppUsage> = emptyList(),
    val monthDaily: List<DailyMeasuredMinutes> = emptyList()
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val category: String
)

object PermissionHelper {
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val colonSplitter = TextUtils.SimpleStringSplitter(':')
        colonSplitter.setString(enabledServices)
        val expected = "${context.packageName}/${FocentraScrollStopService::class.java.canonicalName}"
        val expectedShort = "${context.packageName}/.services.FocentraScrollStopService"
        while (colonSplitter.hasNext()) {
            val component = colonSplitter.next()
            if (component.equals(expected, ignoreCase = true) || component.equals(expectedShort, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
            am?.canScheduleExactAlarms() ?: false
        } else {
            true
        }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        } else {
            openAppSettings(context)
        }
    }
}

object InstalledAppsHelper {
    private val socialPackages = setOf(
        "com.instagram.android", "com.facebook.katana", "com.facebook.orca",
        "com.snapchat.android", "com.twitter.android", "com.zhiliaoapp.musically",
        "com.reddit.frontpage", "com.whatsapp", "org.telegram.messenger", "com.pinterest"
    )
    private val entertainmentPackages = setOf(
        "com.google.android.youtube", "com.netflix.mediaclient", "in.startv.hotstar",
        "com.amazon.avod.thirdpartyclient", "com.spotify.music", "com.jio.media.jiobeats",
        "com.mxtech.videoplayer.ad", "tv.twitch.android.app"
    )
    private val browserPackages = setOf(
        "com.android.chrome", "org.mozilla.firefox", "com.microsoft.emmx",
        "com.opera.browser", "com.brave.browser", "com.sec.android.app.sbrowser"
    )

    fun categorize(packageName: String, label: String): String {
        val lowerPkg = packageName.lowercase()
        val lowerLabel = label.lowercase()
        return when {
            packageName in socialPackages || lowerPkg.contains("social") || lowerLabel.contains("instagram") -> "SOCIAL"
            packageName in entertainmentPackages || lowerPkg.contains("youtube") || lowerPkg.contains("video") || lowerPkg.contains("netflix") -> "ENTERTAINMENT"
            packageName in browserPackages || lowerPkg.contains("browser") || lowerPkg.contains("chrome") -> "BROWSER"
            lowerPkg.contains("game") || lowerPkg.contains("pubg") || lowerPkg.contains("freefire") || lowerPkg.contains("clash") -> "GAMES"
            else -> "OTHER"
        }
    }

    fun getLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        val seen = mutableSetOf<String>()
        return resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (!seen.add(pkg)) return@mapNotNull null
            // Never expose essential system/emergency/Settings/uninstall/launcher apps for blocking
            if (FocusShieldEngine.isEssentialOrProtectedPackage(pkg, context.packageName)) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
            InstalledAppInfo(
                packageName = pkg,
                label = label,
                category = categorize(pkg, label)
            )
        }.sortedWith(compareBy({ it.category }, { it.label }))
    }

    private val iconCache = object : LruCache<String, Bitmap>(80) {}

    fun getAppIconBitmap(context: Context, packageName: String, sizePx: Int = 96): Bitmap? {
        iconCache.get(packageName)?.let { return it }
        val drawable: Drawable = runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null
        val bitmap = drawableToBitmap(drawable, sizePx) ?: return null
        iconCache.put(packageName, bitmap)
        return bitmap
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap? {
        return runCatching {
            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                return drawable.bitmap
            }
            val w = sizePx.coerceAtLeast(32)
            val h = sizePx.coerceAtLeast(32)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }
}

object UsageStatsHelper {
    fun queryTodayUsage(context: Context): UsageStatsReport {
        if (!PermissionHelper.hasUsageAccess(context)) {
            return UsageStatsReport(
                hasAccess = false,
                totalMinutesToday = 0,
                socialMinutesToday = 0,
                entertainmentMinutesToday = 0,
                apps = emptyList()
            )
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        val end = System.currentTimeMillis()
        val durationsMs = queryForegroundDurationsViaEvents(usm, start, end).ifEmpty {
            val stats = runCatching {
                usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
            }.getOrDefault(emptyList())
            stats.groupBy { it.packageName }
                .mapValues { (_, list) -> list.maxOfOrNull { it.totalTimeInForeground } ?: 0L }
        }

        val pm = context.packageManager
        val aggregated = durationsMs
            .filter { (pkg, ms) -> ms >= 60_000L && pkg != context.packageName }
            .map { (pkg, ms) ->
                val label = runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
                AppUsageItem(
                    packageName = pkg,
                    appLabel = label,
                    totalMinutesToday = (ms / 60_000L).toInt(),
                    category = InstalledAppsHelper.categorize(pkg, label)
                )
            }
            .sortedByDescending { it.totalMinutesToday }

        return UsageStatsReport(
            hasAccess = true,
            totalMinutesToday = aggregated.sumOf { it.totalMinutesToday },
            socialMinutesToday = aggregated.filter { it.category == "SOCIAL" }.sumOf { it.totalMinutesToday },
            entertainmentMinutesToday = aggregated.filter { it.category == "ENTERTAINMENT" }.sumOf { it.totalMinutesToday },
            apps = aggregated,
            gamingMinutesToday = aggregated.filter { it.category == "GAMES" }.sumOf { it.totalMinutesToday }
        )
    }

    /**
     * Collects truthful on-device UsageStatsManager analytics across Today (hourly events),
     * Yesterday (for daily comparison), Last 7 Days, and Last 30 Days in a single off-main pass.
     * Never fabricates missing OS history or uploads usage data off-device.
     */
    fun queryAnalyticsBundle(context: Context, nowMillis: Long = System.currentTimeMillis()): UsageAnalyticsBundle {
        if (!PermissionHelper.hasUsageAccess(context)) {
            return UsageAnalyticsBundle(hasAccess = false, fetchedAtMillis = nowMillis)
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm = context.packageManager

        val startOfToday = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val startOfMonth = Calendar.getInstance().apply {
            timeInMillis = startOfToday
            add(Calendar.DAY_OF_YEAR, -29)
        }.timeInMillis

        // 1. Today precise foreground events + hourly buckets (splits durations crossing hour boundaries)
        val (todayByPkgMs, todayByHourMs) = queryTodayEventsWithHours(usm, startOfToday, nowMillis, context.packageName)
        val todayAppsMs = todayByPkgMs.ifEmpty {
            val stats = runCatching {
                usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfToday, nowMillis)
            }.getOrDefault(emptyList())
            stats.filter { it.packageName != context.packageName }
                .groupBy { it.packageName }
                .mapValues { (_, list) -> list.maxOfOrNull { it.totalTimeInForeground } ?: 0L }
        }

        val labelCache = mutableMapOf<String, String>()
        fun resolveApp(pkg: String, totalMs: Long): MeasuredAppUsage {
            val label = labelCache.getOrPut(pkg) {
                runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
            }
            return MeasuredAppUsage(
                packageName = pkg,
                appLabel = label,
                totalMinutes = (totalMs / 60_000L).toInt(),
                category = InstalledAppsHelper.categorize(pkg, label)
            )
        }

        val todayKey = ScreenTimeAnalyticsEngine.dayKeyAt(nowMillis, 0)
        val yesterdayKey = ScreenTimeAnalyticsEngine.dayKeyAt(nowMillis, 1)
        val weekKeys = (0..6).map { ScreenTimeAnalyticsEngine.dayKeyAt(nowMillis, it) }.toSet()

        val todayApps = todayAppsMs
            .filter { (_, ms) -> ms >= 60_000L }
            .map { (pkg, ms) -> resolveApp(pkg, ms) }
            .sortedByDescending { it.totalMinutes }

        val todayTotalMins = todayApps.sumOf { it.totalMinutes }
        val todayHourly = (0..23).map { hr ->
            HourlyMeasuredMinutes(hr, (todayByHourMs[hr] / 60_000L).toInt())
        }

        // 2. 30-day daily buckets deduplicated by (dayKey, packageName) so OS overlaps never double-count
        val dailyStats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfMonth, nowMillis)
        }.getOrDefault(emptyList())

        val dedupedByDayPkg = mutableMapOf<Pair<String, String>, Long>()
        for (st in dailyStats) {
            val pkg = st.packageName ?: continue
            if (pkg == context.packageName) continue
            val ms = st.totalTimeInForeground
            if (ms <= 0L) continue
            val dayKey = ScreenTimeAnalyticsEngine.dayKeyAt(st.firstTimeStamp, 0)
            val pair = dayKey to pkg
            val existing = dedupedByDayPkg[pair] ?: 0L
            if (ms > existing) {
                dedupedByDayPkg[pair] = ms
            }
        }

        val dailyTotalsMap = mutableMapOf<String, Long>()
        val weekPkgTotals = mutableMapOf<String, Long>()
        val monthPkgTotals = mutableMapOf<String, Long>()

        dedupedByDayPkg.forEach { (dayPkg, ms) ->
            val (dayKey, pkg) = dayPkg
            if (dayKey == todayKey) return@forEach // Replace today with precise event-based result below
            dailyTotalsMap[dayKey] = (dailyTotalsMap[dayKey] ?: 0L) + ms
            monthPkgTotals[pkg] = (monthPkgTotals[pkg] ?: 0L) + ms
            if (dayKey in weekKeys) {
                weekPkgTotals[pkg] = (weekPkgTotals[pkg] ?: 0L) + ms
            }
        }

        // Merge today's precise event totals into week & month maps
        todayAppsMs.forEach { (pkg, ms) ->
            if (ms >= 60_000L) {
                weekPkgTotals[pkg] = (weekPkgTotals[pkg] ?: 0L) + ms
                monthPkgTotals[pkg] = (monthPkgTotals[pkg] ?: 0L) + ms
            }
        }

        val yesterdayMs = dailyTotalsMap[yesterdayKey] ?: 0L
        val hasYesterdayData = yesterdayMs >= 60_000L

        val weekDaily = (6 downTo 0).map { ago ->
            val key = ScreenTimeAnalyticsEngine.dayKeyAt(nowMillis, ago)
            val mins = if (key == todayKey) todayTotalMins else ((dailyTotalsMap[key] ?: 0L) / 60_000L).toInt()
            DailyMeasuredMinutes(
                dayKey = key,
                shortLabel = if (ago == 0) "Today" else ScreenTimeAnalyticsEngine.shortWeekdayLabel(key),
                totalMinutes = mins
            )
        }
        val monthDaily = (29 downTo 0).map { ago ->
            val key = ScreenTimeAnalyticsEngine.dayKeyAt(nowMillis, ago)
            val mins = if (key == todayKey) todayTotalMins else ((dailyTotalsMap[key] ?: 0L) / 60_000L).toInt()
            DailyMeasuredMinutes(
                dayKey = key,
                shortLabel = ScreenTimeAnalyticsEngine.shortDayNumberLabel(key),
                totalMinutes = mins
            )
        }

        val weekApps = weekPkgTotals
            .filter { (_, ms) -> ms >= 60_000L }
            .map { (pkg, ms) -> resolveApp(pkg, ms) }
            .sortedByDescending { it.totalMinutes }

        val monthApps = monthPkgTotals
            .filter { (_, ms) -> ms >= 60_000L }
            .map { (pkg, ms) -> resolveApp(pkg, ms) }
            .sortedByDescending { it.totalMinutes }

        return UsageAnalyticsBundle(
            hasAccess = true,
            fetchedAtMillis = nowMillis,
            todayApps = todayApps,
            todayHourly = todayHourly,
            todayTotalMinutes = todayTotalMins,
            yesterdayTotalMinutes = (yesterdayMs / 60_000L).toInt(),
            hasYesterdayData = hasYesterdayData,
            weekApps = weekApps,
            weekDaily = weekDaily,
            monthApps = monthApps,
            monthDaily = monthDaily
        )
    }

    private fun queryTodayEventsWithHours(
        usm: UsageStatsManager,
        startMillis: Long,
        endMillis: Long,
        selfPackage: String
    ): Pair<Map<String, Long>, LongArray> {
        val events = runCatching { usm.queryEvents(startMillis, endMillis) }.getOrNull()
            ?: return emptyMap<String, Long>() to LongArray(24)
        val event = android.app.usage.UsageEvents.Event()
        val activeStart = mutableMapOf<String, Long>()
        val totalsByPkg = mutableMapOf<String, Long>()
        val totalsByHour = LongArray(24)

        fun distributeIntoHours(fromMs: Long, toMs: Long) {
            var cursor = fromMs.coerceAtLeast(startMillis)
            val finish = toMs.coerceAtMost(endMillis)
            if (finish <= cursor) return
            val cal = Calendar.getInstance()
            while (cursor < finish) {
                cal.timeInMillis = cursor
                val hr = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val hourEnd = minOf(finish, cal.timeInMillis + 1L)
                val slice = (hourEnd - cursor).coerceAtLeast(0L)
                totalsByHour[hr] += slice
                cursor = hourEnd
            }
        }

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg == selfPackage) continue
            val ts = event.timeStamp
            if (ts < startMillis || ts > endMillis) continue
            when (event.eventType) {
                android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!activeStart.containsKey(pkg)) {
                        activeStart[pkg] = ts
                    }
                }
                android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED,
                android.app.usage.UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val began = activeStart.remove(pkg) ?: continue
                    val delta = (ts - began).coerceAtLeast(0L)
                    totalsByPkg[pkg] = (totalsByPkg[pkg] ?: 0L) + delta
                    distributeIntoHours(began, ts)
                }
            }
        }
        activeStart.forEach { (pkg, began) ->
            val delta = (endMillis - began).coerceAtLeast(0L)
            totalsByPkg[pkg] = (totalsByPkg[pkg] ?: 0L) + delta
            distributeIntoHours(began, endMillis)
        }
        return totalsByPkg to totalsByHour
    }

    private fun queryForegroundDurationsViaEvents(
        usm: UsageStatsManager,
        startMillis: Long,
        endMillis: Long
    ): Map<String, Long> {
        val events = runCatching { usm.queryEvents(startMillis, endMillis) }.getOrNull() ?: return emptyMap()
        val event = android.app.usage.UsageEvents.Event()
        val activeStart = mutableMapOf<String, Long>()
        val totals = mutableMapOf<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val ts = event.timeStamp
            if (ts < startMillis || ts > endMillis) continue
            when (event.eventType) {
                android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!activeStart.containsKey(pkg)) {
                        activeStart[pkg] = ts
                    }
                }
                android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED,
                android.app.usage.UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val began = activeStart.remove(pkg) ?: continue
                    val delta = (ts - began).coerceAtLeast(0L)
                    totals[pkg] = (totals[pkg] ?: 0L) + delta
                }
            }
        }
        // Account for the currently foreground app
        activeStart.forEach { (pkg, began) ->
            val delta = (endMillis - began).coerceAtLeast(0L)
            totals[pkg] = (totals[pkg] ?: 0L) + delta
        }
        return totals
    }
}

object NotificationHelper {
    const val CHANNEL_FOCUS = "focentra_focus_channel"
    const val CHANNEL_REMINDERS = "focentra_reminders_channel"
    const val CHANNEL_FOCUS_ALARM = "focentra_focus_alarm_channel"
    const val CHANNEL_ACHIEVEMENTS = "focentra_achievements_channel"

    const val NOTIF_FOCUS_ALARM_ID = 4102

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val focusChannel = NotificationChannel(
                CHANNEL_FOCUS,
                context.getString(com.example.R.string.notif_channel_focus_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(com.example.R.string.notif_channel_focus_desc)
                setShowBadge(false)
            }
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(com.example.R.string.notif_channel_reminders_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(com.example.R.string.notif_channel_reminders_desc)
            }
            val alarmChannel = NotificationChannel(
                CHANNEL_FOCUS_ALARM,
                context.getString(com.example.R.string.notif_channel_alarm_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(com.example.R.string.notif_channel_alarm_desc)
                enableVibration(true)
                setShowBadge(true)
                // We play the selected original Focentra alarm tone via FocentraSoundManager
                // so users can customize & preview tones without channel immutability limits.
                setSound(null, null)
            }
            val achievementChannel = NotificationChannel(
                CHANNEL_ACHIEVEMENTS,
                context.getString(com.example.R.string.notif_channel_achievements_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(com.example.R.string.notif_channel_achievements_desc)
                setShowBadge(true)
            }
            nm.createNotificationChannel(focusChannel)
            nm.createNotificationChannel(reminderChannel)
            nm.createNotificationChannel(alarmChannel)
            nm.createNotificationChannel(achievementChannel)
        }
    }

    fun showFocusCompleteAlarmNotification(
        context: Context,
        title: String = "Focus session complete",
        body: String = "Your study session is finished.",
        enableVibration: Boolean = true,
        openTab: String = "focus"
    ) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", openTab)
        }
        val openPi = PendingIntent.getActivity(
            context,
            NOTIF_FOCUS_ALARM_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_ALARM_STOP
        }
        val stopPi = PendingIntent.getBroadcast(
            context,
            ReminderScheduler.REQ_ALARM_STOP,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_ALARM_SNOOZE
            putExtra("title", title)
            putExtra("body", body)
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            ReminderScheduler.REQ_TIMER_SNOOZE,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_FOCUS_ALARM)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(openPi)
            .setDeleteIntent(stopPi)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop Alert",
                stopPi
            )
            .addAction(
                android.R.drawable.ic_popup_reminder,
                "Remind Me in 5 Minutes",
                snoozePi
            )
        if (enableVibration) {
            builder.setVibrate(longArrayOf(0, 180, 120, 220))
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_FOCUS_ALARM_ID, builder.build())
    }

    fun cancelFocusAlarmNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_FOCUS_ALARM_ID)
    }

    fun showAchievementUnlockedNotification(
        context: Context,
        achievementCode: String,
        title: String,
        description: String
    ) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "achievements")
        }
        val notifId = ("ach_$achievementCode").hashCode()
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ACHIEVEMENTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Achievement Unlocked: $title")
            .setContentText(description)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, notif)
    }

    fun showUsageLimitNotification(context: Context, appLabel: String, limitMinutes: Int, usedMinutes: Int) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            ("limit_$appLabel").hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Daily Limit Reached: $appLabel")
            .setContentText("You've used ${usedMinutes}m today (limit: ${limitMinutes}m). Return to your focus goals.")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(("limit_$appLabel").hashCode(), notif)
    }
}

/**
 * Zero-cost, offline procedural ambient audio synthesizer using Android AudioTrack.
 * Generates soothing Rain, Brown Noise, and Soft Wind without any external audio files or APIs.
 */
class AmbientSoundEngine {
    private val lock = Any()
    private var job: Job? = null
    @Volatile
    private var track: AudioTrack? = null
    @Volatile
    private var currentType: String = "OFF"
    @Volatile
    private var volume: Float = 0.4f

    fun setVolume(vol: Float) {
        volume = vol.coerceIn(0f, 1f)
        synchronized(lock) {
            runCatching { track?.setVolume(volume) }
        }
    }

    fun play(type: String, initialVolume: Float) {
        synchronized(lock) {
            if (type == currentType && job?.isActive == true) {
                volume = initialVolume.coerceIn(0f, 1f)
                runCatching { track?.setVolume(volume) }
                return
            }
            stopLocked()
            if (type == "OFF") return
            currentType = type
            volume = initialVolume.coerceIn(0f, 1f)

            job = CoroutineScope(Dispatchers.Default).launch {
                val sampleRate = 22050
                val bufSize = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                val audioTrack = runCatching {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufSize)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                }.getOrNull() ?: return@launch

                synchronized(lock) {
                    if (!isActive || currentType != type) {
                        runCatching { audioTrack.release() }
                        return@launch
                    }
                    track = audioTrack
                    runCatching {
                        audioTrack.setVolume(volume)
                        audioTrack.play()
                    }
                }

                val samples = ShortArray(bufSize / 2)
                var lastOut = 0.0
                var phase = 0.0
                try {
                    while (isActive && currentType == type) {
                        for (i in samples.indices) {
                            val white = Random.nextDouble() * 2.0 - 1.0
                            val sample = when (type) {
                                "RAIN" -> {
                                    lastOut = (lastOut + 0.09 * white) / 1.09
                                    val drop = if (Random.nextInt(1800) == 0) white * 0.6 else 0.0
                                    (lastOut * 2.4 + white * 0.08 + drop).coerceIn(-0.9, 0.9)
                                }
                                "SOFT_WIND" -> {
                                    phase += 0.00018
                                    val swell = 0.45 + 0.35 * sin(phase)
                                    lastOut = (lastOut + 0.025 * white) / 1.025
                                    (lastOut * 3.8 * swell).coerceIn(-0.9, 0.9)
                                }
                                else -> { // BROWN_NOISE
                                    lastOut = (lastOut + 0.02 * white) / 1.02
                                    (lastOut * 3.2).coerceIn(-0.9, 0.9)
                                }
                            }
                            samples[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                        }
                        val written = synchronized(lock) {
                            val t = track
                            if (t !== audioTrack || !isActive) -1
                            else runCatching { t.write(samples, 0, samples.size) }.getOrDefault(-1)
                        }
                        if (written < 0) break
                    }
                } finally {
                    synchronized(lock) {
                        if (track === audioTrack) {
                            track = null
                        }
                        runCatching {
                            audioTrack.stop()
                            audioTrack.release()
                        }
                    }
                }
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            stopLocked()
        }
    }

    private fun stopLocked() {
        currentType = "OFF"
        job?.cancel()
        job = null
        val t = track
        track = null
        if (t != null) {
            runCatching {
                t.stop()
                t.release()
            }
        }
    }
}
