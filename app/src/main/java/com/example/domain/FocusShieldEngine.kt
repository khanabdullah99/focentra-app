package com.example.domain

import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.CustomBlockListEntity
import com.example.data.local.PersistedTimerState
import java.util.Calendar

enum class AccessibilityHealthState {
    /** Permission granted in Settings AND Android has actively bound the service. */
    CONNECTED_ACTIVE,
    /** Enabled in Settings, but OS has not bound (or killed) the service right now. */
    ENABLED_NOT_BOUND,
    /** Permission not granted / user has not consented in Android Settings. */
    NOT_GRANTED
}

data class ActiveBlockingDecision(
    val shouldBlock: Boolean,
    val reason: String, // "BLOCKED_APP", "SHORT_VIDEO", "DAILY_LIMIT", "NONE"
    val matchingScheduleTitle: String = "",
    val shouldSendLimitAlertOnly: Boolean = false
)

/**
 * Pure, deterministic Focus Shield policy & safety engine.
 * Guarantees emergency calling, Android Settings, uninstall controls, system UI,
 * and launchers can NEVER be restricted under any mode or schedule.
 */
object FocusShieldEngine {

    private val essentialExactPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
        "com.samsung.android.settings",
        "com.android.contacts",
        "com.google.android.contacts",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.launcher",
        "com.android.launcher2",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oneplus.launcher",
        "com.oppo.launcher",
        "com.vivo.launcher",
        "com.android.inputmethod.latin",
        "com.google.android.inputmethod.latin"
    )

    private val essentialPrefixes = listOf(
        "com.android.settings",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.systemui",
        "com.android.incallui",
        "com.samsung.android.emergency",
        "com.google.android.gms.emergency"
    )

    /**
     * Returns true for emergency dialers, Settings, permission/uninstall controllers,
     * system UI, launchers, and Focentra itself. These MUST never be blocked or selectable.
     */
    fun isEssentialOrProtectedPackage(packageName: String, selfPackageName: String): Boolean {
        val clean = packageName.trim().lowercase()
        if (clean.isEmpty()) return true
        if (clean == selfPackageName.lowercase()) return true
        if (clean in essentialExactPackages) return true
        if (essentialPrefixes.any { clean.startsWith(it) }) return true
        // Catch OEM variants of emergency/dialer/installer/settings safely
        if (clean.contains("emergency") || clean.contains("packageinstaller") || clean.contains("permissioncontroller")) {
            return true
        }
        return false
    }

    fun parsePackagesCsv(csv: String): Set<String> =
        csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun toPackagesCsv(packages: Collection<String>): String =
        packages.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().joinToString(",")

    fun computeAccessibilityHealth(
        enabledInSettings: Boolean,
        serviceBound: Boolean
    ): AccessibilityHealthState = when {
        !enabledInSettings -> AccessibilityHealthState.NOT_GRANTED
        serviceBound -> AccessibilityHealthState.CONNECTED_ACTIVE
        else -> AccessibilityHealthState.ENABLED_NOT_BOUND
    }

    fun isFocusBlockingActive(timer: PersistedTimerState, nowMillis: Long): Boolean {
        if (!timer.isActive || !timer.focusShieldEnabled) return false
        if (timer.mode == "POMODORO" && timer.pomodoroPhase != "FOCUS") return false
        // In Flexible mode, user-configured short breaks pause blocking until breakResumeAtMillis
        if (timer.isPaused) {
            return if (timer.blockingMode == "FLEXIBLE" && timer.breakResumeAtMillis > 0L && nowMillis >= timer.breakResumeAtMillis) {
                true // Break expired; automatically restore blocking
            } else {
                false
            }
        }
        return true
    }

    fun isScheduleActiveAt(
        schedule: BlockingScheduleEntity,
        dayOfWeekBitIndex: Int, // Mon=0..Sun=6
        minuteOfDay: Int // 0..1439
    ): Boolean {
        if (!schedule.isEnabled || schedule.temporarilyPaused) return false
        val startMin = schedule.startHour.coerceIn(0, 23) * 60 + schedule.startMinute.coerceIn(0, 59)
        val endMin = schedule.endHour.coerceIn(0, 23) * 60 + schedule.endMinute.coerceIn(0, 59)
        return if (startMin <= endMin) {
            if (((schedule.daysMask shr dayOfWeekBitIndex) and 1) == 0) return false
            minuteOfDay in startMin until endMin
        } else {
            // Overnight window (e.g. 22:00 - 06:00): after start uses today's mask; before end uses yesterday's mask
            if (minuteOfDay >= startMin) {
                ((schedule.daysMask shr dayOfWeekBitIndex) and 1) == 1
            } else if (minuteOfDay < endMin) {
                val prevBit = (dayOfWeekBitIndex + 6) % 7
                ((schedule.daysMask shr prevBit) and 1) == 1
            } else {
                false
            }
        }
    }

    fun resolveBlockedPackagesForSchedule(
        schedule: BlockingScheduleEntity,
        globalFocusBlockedPackages: Set<String>,
        customLists: List<CustomBlockListEntity>
    ): Set<String> {
        val listPackages = schedule.customListId?.let { id ->
            customLists.find { it.id == id }?.let { parsePackagesCsv(it.packagesCsv) }
        }
        val explicitPackages = parsePackagesCsv(schedule.blockedPackagesCsv)
        return when {
            !listPackages.isNullOrEmpty() -> listPackages + explicitPackages
            explicitPackages.isNotEmpty() -> explicitPackages
            else -> globalFocusBlockedPackages
        }
    }

    fun evaluateBlockingDecision(
        packageName: String,
        selfPackageName: String,
        timer: PersistedTimerState,
        globalBlockedRules: List<BlockedAppRuleEntity>,
        schedules: List<BlockingScheduleEntity>,
        customLists: List<CustomBlockListEntity>,
        scrollStopEnabled: Boolean,
        scrollStopOnlyInFocus: Boolean,
        isShortFeedMarker: Boolean,
        todayUsageMinutes: Int,
        nowMillis: Long = System.currentTimeMillis(),
        dayBitIndexOverride: Int? = null,
        minuteOfDayOverride: Int? = null
    ): ActiveBlockingDecision {
        // Hard safety invariant: never restrict essential OS/emergency/Settings/installer/self
        if (isEssentialOrProtectedPackage(packageName, selfPackageName)) {
            return ActiveBlockingDecision(shouldBlock = false, reason = "NONE")
        }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dayBit = dayBitIndexOverride ?: when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
        val minuteOfDay = minuteOfDayOverride ?: (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE))

        val focusActive = isFocusBlockingActive(timer, nowMillis)
        val globalFocusBlocked = globalBlockedRules
            .filter { it.isBlockedDuringFocus }
            .map { it.packageName }
            .toSet()

        val activeMatchingSchedule = schedules.firstOrNull { sch ->
            if (!isScheduleActiveAt(sch, dayBit, minuteOfDay)) return@firstOrNull false
            val targetPkgs = resolveBlockedPackagesForSchedule(sch, globalFocusBlocked, customLists)
            packageName in targetPkgs
        }
        val anyScheduleActive = schedules.any { isScheduleActiveAt(it, dayBit, minuteOfDay) }

        val blockedByFocus = focusActive && packageName in globalFocusBlocked
        val blockedBySchedule = activeMatchingSchedule != null
        val shouldBlockScrollStop = scrollStopEnabled && isShortFeedMarker &&
            (!scrollStopOnlyInFocus || focusActive || anyScheduleActive)

        val rule = globalBlockedRules.firstOrNull { it.packageName == packageName }
        val limitExceeded = rule != null && rule.dailyLimitMinutes > 0 && todayUsageMinutes >= rule.dailyLimitMinutes

        return when {
            blockedByFocus -> ActiveBlockingDecision(shouldBlock = true, reason = "BLOCKED_APP")
            blockedBySchedule -> ActiveBlockingDecision(
                shouldBlock = true,
                reason = "BLOCKED_APP",
                matchingScheduleTitle = activeMatchingSchedule!!.title
            )
            shouldBlockScrollStop -> ActiveBlockingDecision(shouldBlock = true, reason = "SHORT_VIDEO")
            limitExceeded -> ActiveBlockingDecision(
                shouldBlock = true,
                reason = "DAILY_LIMIT",
                shouldSendLimitAlertOnly = false
            )
            else -> ActiveBlockingDecision(shouldBlock = false, reason = "NONE")
        }
    }

    fun formatDaysMask(mask: Int): String {
        if (mask and 0b1111111 == 0b1111111) return "Every day"
        if (mask and 0b1111111 == 0b0011111) return "Weekdays (Mon–Fri)"
        if (mask and 0b1111111 == 0b1100000) return "Weekends (Sat–Sun)"
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val selected = labels.filterIndexed { idx, _ -> ((mask shr idx) and 1) == 1 }
        return if (selected.isEmpty()) "No days selected" else selected.joinToString(", ")
    }
}
