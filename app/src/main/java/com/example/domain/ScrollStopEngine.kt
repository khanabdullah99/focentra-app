package com.example.domain

import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.PersistedTimerState
import com.example.data.local.UserPreferences
import java.util.Calendar

enum class ScrollStopReliability(val label: String) {
    /** Uses established feed view-ID & selected-tab markers; updates can still change IDs. */
    BEST_EFFORT("Best-Effort"),
    /** Higher variability across app updates/regions; opt-in only with full-app blocking fallback. */
    EXPERIMENTAL("Experimental")
}

enum class ScrollStopTriggerMode(val label: String, val description: String) {
    FOCUS_OR_SCHEDULES(
        "Focus or Schedules",
        "Block short-video feeds during active focus sessions or selected schedules."
    ),
    FOCUS_ONLY(
        "Focus Sessions Only",
        "Block short-video feeds only while a focus timer is running."
    ),
    SCHEDULES_ONLY(
        "Selected Schedules",
        "Block short-video feeds only during active Focus Shield schedules."
    ),
    ALWAYS_ON(
        "Always On",
        "Block enabled short-video feeds whenever ScrollStop is turned on and not paused."
    )
}

enum class ScrollStopPlatform(
    val id: String,
    val displayName: String,
    val appLabel: String,
    val packageName: String,
    val reliability: ScrollStopReliability,
    val defaultEnabled: Boolean,
    val supportCaveat: String,
    val positiveViewIdMarkers: List<String>,
    val selectedTabLabels: Set<String>,
    val safeOrdinaryViewIdMarkers: List<String>
) {
    INSTAGRAM_REELS(
        id = "INSTAGRAM_REELS",
        displayName = "Instagram Reels",
        appLabel = "Instagram",
        packageName = "com.instagram.android",
        reliability = ScrollStopReliability.BEST_EFFORT,
        defaultEnabled = true,
        supportCaveat = "Matches Reels viewer IDs & selected Reels tab. Meta updates may alter view IDs without notice.",
        positiveViewIdMarkers = listOf("clips_viewer", "reel_viewer", "clips_tab_container", "clips_video_container"),
        selectedTabLabels = setOf("reels"),
        safeOrdinaryViewIdMarkers = listOf("direct_inbox", "thread_list", "message_list", "profile_header")
    ),
    YOUTUBE_SHORTS(
        id = "YOUTUBE_SHORTS",
        displayName = "YouTube Shorts",
        appLabel = "YouTube",
        packageName = "com.google.android.youtube",
        reliability = ScrollStopReliability.BEST_EFFORT,
        defaultEnabled = true,
        supportCaveat = "Targets Shorts player/tab only. Ordinary long-form lectures and educational videos are excluded.",
        positiveViewIdMarkers = listOf("reel_player_page_container", "reel_player_overlay_container", "reel_recycler", "reel_progress_bar"),
        selectedTabLabels = setOf("shorts"),
        safeOrdinaryViewIdMarkers = listOf("watch_player", "player_view", "single_column_watch_next", "video_info_view")
    ),
    FACEBOOK_REELS(
        id = "FACEBOOK_REELS",
        displayName = "Facebook Reels",
        appLabel = "Facebook",
        packageName = "com.facebook.katana",
        reliability = ScrollStopReliability.EXPERIMENTAL,
        defaultEnabled = false,
        supportCaveat = "Experimental: Facebook frequently changes layout containers. Disabled by default; use full-app blocking if unreliable.",
        positiveViewIdMarkers = listOf("reels_viewer", "fb_reels_viewer", "video_reels_container"),
        selectedTabLabels = setOf("reels"),
        safeOrdinaryViewIdMarkers = listOf("news_feed", "feed_story", "messenger_inbox", "groups_tab")
    ),
    SNAPCHAT_SPOTLIGHT(
        id = "SNAPCHAT_SPOTLIGHT",
        displayName = "Snapchat Spotlight",
        appLabel = "Snapchat",
        packageName = "com.snapchat.android",
        reliability = ScrollStopReliability.EXPERIMENTAL,
        defaultEnabled = false,
        supportCaveat = "Experimental: Snapchat uses dynamic rendering and few stable IDs. Disabled by default; use full-app blocking as fallback.",
        positiveViewIdMarkers = listOf("spotlight_feed", "spotlight_opera", "spotlight_page"),
        selectedTabLabels = setOf("spotlight"),
        safeOrdinaryViewIdMarkers = listOf("chat_feed", "camera_preview", "friends_feed")
    );

    companion object {
        fun forPackage(packageName: String): ScrollStopPlatform? =
            entries.firstOrNull { it.packageName == packageName }

        fun defaultCsv(): String =
            entries.filter { it.defaultEnabled }.joinToString(",") { it.id }

        fun allCsv(): String =
            entries.joinToString(",") { it.id }
    }
}

data class ScrollStopDetectionResult(
    val matched: Boolean,
    val platform: ScrollStopPlatform?,
    val matchedSignal: String = "",
    val suppressedBySafeContent: Boolean = false
)

/**
 * Pure, narrowly scoped ScrollStop policy & detection engine.
 * - Evaluates only explicit view-ID resource names and selected tab labels passed in memory.
 * - Never captures screenshots, never reads text messages/captions, and never uploads data.
 * - Explicitly guards ordinary / educational content to avoid breaking normal app navigation.
 */
object ScrollStopEngine {

    fun parseTriggerMode(raw: String, legacyOnlyInFocus: Boolean): ScrollStopTriggerMode =
        ScrollStopTriggerMode.entries.firstOrNull { it.name == raw }
            ?: if (legacyOnlyInFocus) ScrollStopTriggerMode.FOCUS_OR_SCHEDULES else ScrollStopTriggerMode.ALWAYS_ON

    fun parseEnabledPlatforms(csv: String): Set<ScrollStopPlatform> {
        val ids = csv.split(',').map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
        return ScrollStopPlatform.entries.filter { it.id in ids }.toSet()
    }

    fun toPlatformsCsv(platforms: Collection<ScrollStopPlatform>): String =
        platforms.map { it.id }.distinct().sorted().joinToString(",")

    fun parseScheduleIds(csv: String): Set<Long> =
        csv.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()

    fun toScheduleIdsCsv(ids: Collection<Long>): String =
        ids.filter { it > 0L }.distinct().sorted().joinToString(",")

    fun isTemporarilyPaused(prefs: UserPreferences, nowMillis: Long): Boolean =
        prefs.scrollStopPausedUntilMillis > nowMillis

    fun remainingPauseMinutes(prefs: UserPreferences, nowMillis: Long): Int {
        val diff = prefs.scrollStopPausedUntilMillis - nowMillis
        if (diff <= 0L) return 0
        return ((diff + 59_999L) / 60_000L).toInt()
    }

    fun isInAllowedWindow(
        prefs: UserPreferences,
        minuteOfDay: Int // 0..1439
    ): Boolean {
        if (!prefs.scrollStopAllowedWindowEnabled) return false
        val start = prefs.scrollStopAllowedStartHour.coerceIn(0, 23) * 60 + prefs.scrollStopAllowedStartMinute.coerceIn(0, 59)
        val end = prefs.scrollStopAllowedEndHour.coerceIn(0, 23) * 60 + prefs.scrollStopAllowedEndMinute.coerceIn(0, 59)
        if (start == end) return false
        return if (start < end) {
            minuteOfDay in start until end
        } else {
            // Overnight allowed window (e.g., 23:00 - 00:30)
            minuteOfDay >= start || minuteOfDay < end
        }
    }

    fun isScrollStopActiveNow(
        prefs: UserPreferences,
        timer: PersistedTimerState,
        schedules: List<BlockingScheduleEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        dayBitIndexOverride: Int? = null,
        minuteOfDayOverride: Int? = null
    ): Boolean {
        if (!prefs.scrollStopEnabled) return false
        if (isTemporarilyPaused(prefs, nowMillis)) return false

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

        if (isInAllowedWindow(prefs, minuteOfDay)) return false

        val focusActive = FocusShieldEngine.isFocusBlockingActive(timer, nowMillis)
        val selectedScheduleIds = parseScheduleIds(prefs.scrollStopScheduleIdsCsv)
        val eligibleSchedules = if (selectedScheduleIds.isEmpty()) {
            schedules
        } else {
            schedules.filter { it.id in selectedScheduleIds }
        }
        val scheduleActive = eligibleSchedules.any { FocusShieldEngine.isScheduleActiveAt(it, dayBit, minuteOfDay) }

        return when (parseTriggerMode(prefs.scrollStopTriggerMode, prefs.scrollStopOnlyInFocus)) {
            ScrollStopTriggerMode.ALWAYS_ON -> true
            ScrollStopTriggerMode.FOCUS_ONLY -> focusActive
            ScrollStopTriggerMode.SCHEDULES_ONLY -> scheduleActive
            ScrollStopTriggerMode.FOCUS_OR_SCHEDULES -> focusActive || scheduleActive
        }
    }

    fun shouldInspectPackage(
        packageName: String,
        prefs: UserPreferences,
        timer: PersistedTimerState,
        schedules: List<BlockingScheduleEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        dayBitIndexOverride: Int? = null,
        minuteOfDayOverride: Int? = null
    ): ScrollStopPlatform? {
        val platform = ScrollStopPlatform.forPackage(packageName) ?: return null
        if (platform !in parseEnabledPlatforms(prefs.scrollStopPlatformsCsv)) return null
        return if (isScrollStopActiveNow(prefs, timer, schedules, nowMillis, dayBitIndexOverride, minuteOfDayOverride)) {
            platform
        } else {
            null
        }
    }

    /**
     * Pure detector tested independently for every supported platform.
     * Priority:
     * 1. Explicit short-video player view-ID markers match reliably.
     * 2. Safe ordinary/educational markers suppress ambiguous selected-tab hints so normal
     *    lectures, chats, and home feeds are never falsely interrupted.
     * 3. Selected navigation tab labels ("reels" / "shorts" / "spotlight") match only when no
     *    ordinary content marker is present.
     */
    fun detectPlatformFeed(
        platform: ScrollStopPlatform,
        viewIds: Collection<String>,
        selectedContentDescs: Collection<String>
    ): ScrollStopDetectionResult {
        val normalizedIds = viewIds.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val normalizedDescs = selectedContentDescs.map { it.trim().lowercase() }.filter { it.isNotEmpty() }

        // 1. Direct positive short-video player/feed view-ID marker
        val matchedViewId = normalizedIds.firstOrNull { id ->
            platform.positiveViewIdMarkers.any { marker -> id.contains(marker) }
        }
        if (matchedViewId != null) {
            // Double-check YouTube ordinary watch player isn't active simultaneously with no shorts overlay
            val isYtWatchConflict = platform == ScrollStopPlatform.YOUTUBE_SHORTS &&
                normalizedIds.any { id -> id.contains("single_column_watch_next") } &&
                !matchedViewId.contains("reel_player")
            if (!isYtWatchConflict) {
                return ScrollStopDetectionResult(
                    matched = true,
                    platform = platform,
                    matchedSignal = "view_id:$matchedViewId"
                )
            }
        }

        // 2. Safe ordinary / educational content guard
        val hasSafeOrdinaryMarker = normalizedIds.any { id ->
            platform.safeOrdinaryViewIdMarkers.any { safe -> id.contains(safe) }
        }
        if (hasSafeOrdinaryMarker) {
            return ScrollStopDetectionResult(
                matched = false,
                platform = platform,
                suppressedBySafeContent = true
            )
        }

        // 3. Selected short-video tab fallback marker
        val matchedTab = normalizedDescs.firstOrNull { desc ->
            platform.selectedTabLabels.any { tab -> desc == tab }
        }
        if (matchedTab != null) {
            return ScrollStopDetectionResult(
                matched = true,
                platform = platform,
                matchedSignal = "selected_tab:$matchedTab"
            )
        }

        return ScrollStopDetectionResult(matched = false, platform = platform)
    }
}
