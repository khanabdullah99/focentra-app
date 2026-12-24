package com.example.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.FocentraApp
import com.example.domain.FocusShieldEngine
import com.example.domain.ScrollStopEngine
import com.example.domain.ScrollStopPlatform
import com.example.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

data class ShieldServiceHealth(
    val isBound: Boolean = false,
    val lastConnectedAtMillis: Long = 0L,
    val lastEventAtMillis: Long = 0L,
    val lastInterventionLabel: String = "",
    val lastInterventionAtMillis: Long = 0L
)

/**
 * Strictly local, opt-in AccessibilityService for Focus Shield & ScrollStop.
 * - Never blocks emergency calling, Android Settings, uninstall controls, system UI, or launchers.
 * - Enforces user-selected apps, custom blocking lists, schedules, and daily usage limits on-device.
 * - Inspects view-IDs and selected tab labels ONLY when ScrollStop is active, unpaused,
 *   outside allowed windows, and for user-enabled ScrollStop platforms.
 * - Never captures screenshots, never reads messages/captions, never stores UI trees,
 *   and never transmits data off-device.
 */
class FocentraScrollStopService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lastTriggerMillis = AtomicLong(0L)
    private val lastUsageCheckMillis = AtomicLong(0L)
    @Volatile
    private var cachedUsageByPkg: Map<String, Int> = emptyMap()

    override fun onServiceConnected() {
        super.onServiceConnected()
        _healthState.value = _healthState.value.copy(
            isBound = true,
            lastConnectedAtMillis = System.currentTimeMillis()
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        val now = System.currentTimeMillis()
        _healthState.value = _healthState.value.copy(isBound = true, lastEventAtMillis = now)

        // Hard safety invariant: never inspect or block essential OS, emergency, Settings, or Focentra
        if (FocusShieldEngine.isEssentialOrProtectedPackage(pkg, applicationContext.packageName)) return

        val prevTrigger = lastTriggerMillis.get()
        if (now - prevTrigger < 2500L) return

        scope.launch {
            val container = (applicationContext as FocentraApp).container
            val repo = container.repository
            val userPrefs = repo.userPreferences.first()
            val timer = repo.timerState.first()
            val allRules = repo.getAllAppRulesOnce()
            val schedules = repo.getBlockingSchedulesOnce()
            val customLists = repo.getCustomBlockListsOnce()

            // Inspect UI markers ONLY when ScrollStop policy says this specific platform is active
            val activePlatform = ScrollStopEngine.shouldInspectPackage(
                packageName = pkg,
                prefs = userPrefs,
                timer = timer,
                schedules = schedules,
                nowMillis = now
            )
            val scrollStopMatch = if (activePlatform != null) {
                inspectShortFeedMarkers(activePlatform)
            } else {
                null
            }

            val matchingRule = allRules.firstOrNull { it.packageName == pkg }
            val usedMins = if (matchingRule != null && matchingRule.dailyLimitMinutes > 0) {
                refreshUsageCacheIfStale(now)
                cachedUsageByPkg[pkg] ?: 0
            } else {
                0
            }

            // Use ScrollStopEngine's dedicated policy result for short-video matching
            val decision = FocusShieldEngine.evaluateBlockingDecision(
                packageName = pkg,
                selfPackageName = applicationContext.packageName,
                timer = timer,
                globalBlockedRules = allRules,
                schedules = schedules,
                customLists = customLists,
                scrollStopEnabled = activePlatform != null,
                scrollStopOnlyInFocus = false, // Already evaluated precisely by ScrollStopEngine.shouldInspectPackage
                isShortFeedMarker = scrollStopMatch?.matched == true,
                todayUsageMinutes = usedMins,
                nowMillis = now
            )

            if (!decision.shouldBlock) return@launch

            val expectedPrev = lastTriggerMillis.get()
            if (now - expectedPrev < 2500L) return@launch
            if (!lastTriggerMillis.compareAndSet(expectedPrev, now)) return@launch

            val appLabel = if (decision.reason == "SHORT_VIDEO" && activePlatform != null) {
                activePlatform.displayName
            } else {
                matchingRule?.appLabel?.ifBlank { null }
                    ?: runCatching {
                        val ai = packageManager.getApplicationInfo(pkg, 0)
                        packageManager.getApplicationLabel(ai).toString()
                    }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
            }

            // Send daily usage limit notification once per day per app
            if (decision.reason == "DAILY_LIMIT" && matchingRule != null) {
                val todayKey = TimeUtils.todayKey()
                if (matchingRule.limitAlertedDayKey != todayKey) {
                    NotificationHelper.showUsageLimitNotification(
                        context = applicationContext,
                        appLabel = appLabel,
                        limitMinutes = matchingRule.dailyLimitMinutes,
                        usedMinutes = usedMins
                    )
                    repo.markAppLimitAlerted(pkg, todayKey)
                }
            }

            _healthState.value = _healthState.value.copy(
                lastInterventionLabel = appLabel,
                lastInterventionAtMillis = now
            )

            val remaining = if (timer.isActive && timer.mode != "STOPWATCH" && !timer.isPaused) {
                ((timer.targetEndAtMillis - now) / 1000L).toInt().coerceAtLeast(0)
            } else {
                0
            }
            val overlayIntent = Intent(applicationContext, FocusBlockOverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(FocusBlockOverlayActivity.EXTRA_REASON, decision.reason)
                putExtra(FocusBlockOverlayActivity.EXTRA_SUBJECT, timer.subjectName.ifBlank { "Your Study Goal" })
                putExtra(FocusBlockOverlayActivity.EXTRA_REMAINING_SECONDS, remaining)
                putExtra(FocusBlockOverlayActivity.EXTRA_APP_LABEL, appLabel)
                putExtra(FocusBlockOverlayActivity.EXTRA_SCHEDULE_TITLE, decision.matchingScheduleTitle)
            }
            runCatching { startActivity(overlayIntent) }
        }
    }

    /**
     * Collects only transient view-ID resource names and selected tab labels (never text content),
     * evaluates them immediately in memory via ScrollStopEngine, and recycles every node.
     */
    private fun inspectShortFeedMarkers(platform: ScrollStopPlatform) =
        runCatching {
            val root = rootInActiveWindow ?: return@runCatching null
            val viewIds = mutableListOf<String>()
            val selectedDescs = mutableListOf<String>()
            try {
                collectMinimalSignals(root, viewIds, selectedDescs, depth = 0)
            } finally {
                safeRecycle(root)
            }
            ScrollStopEngine.detectPlatformFeed(platform, viewIds, selectedDescs)
        }.getOrNull()

    private fun collectMinimalSignals(
        node: AccessibilityNodeInfo,
        viewIds: MutableList<String>,
        selectedDescs: MutableList<String>,
        depth: Int
    ) {
        if (depth > 7 || viewIds.size > 160) return
        val viewId = node.viewIdResourceName
        if (!viewId.isNullOrBlank()) {
            viewIds.add(viewId)
        }
        if (node.isSelected) {
            val desc = node.contentDescription?.toString()
            if (!desc.isNullOrBlank() && desc.length <= 24) {
                selectedDescs.add(desc)
            }
        }
        val count = node.childCount.coerceAtMost(12)
        for (i in 0 until count) {
            val child = node.getChild(i) ?: continue
            try {
                collectMinimalSignals(child, viewIds, selectedDescs, depth + 1)
            } finally {
                safeRecycle(child)
            }
        }
    }

    private fun refreshUsageCacheIfStale(nowMillis: Long) {
        val prev = lastUsageCheckMillis.get()
        if (nowMillis - prev < 60_000L) return
        if (!lastUsageCheckMillis.compareAndSet(prev, nowMillis)) return
        val report = UsageStatsHelper.queryTodayUsage(applicationContext)
        if (report.hasAccess) {
            cachedUsageByPkg = report.apps.associate { it.packageName to it.totalMinutesToday }
        }
    }

    @Suppress("DEPRECATION")
    private fun safeRecycle(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { node.recycle() }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        _healthState.value = _healthState.value.copy(isBound = false)
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        _healthState.value = _healthState.value.copy(isBound = false)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _healthState = MutableStateFlow(ShieldServiceHealth())
        val healthState: StateFlow<ShieldServiceHealth> = _healthState.asStateFlow()
    }
}
