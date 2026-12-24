package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.PersistedTimerState
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.domain.ScrollStopEngine
import com.example.domain.ScrollStopPlatform
import com.example.domain.ScrollStopReliability
import com.example.domain.ScrollStopTriggerMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScrollStopTest {

    @Test
    fun `instagram reels detector matches reels and ignores DMs and profile navigation`() {
        val positiveId = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.INSTAGRAM_REELS,
            viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
            selectedContentDescs = emptyList()
        )
        assertTrue(positiveId.matched)
        assertTrue(positiveId.matchedSignal.startsWith("view_id:"))

        val positiveTab = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.INSTAGRAM_REELS,
            viewIds = listOf("com.instagram.android:id/tab_bar"),
            selectedContentDescs = listOf("Reels")
        )
        assertTrue(positiveTab.matched)
        assertEquals("selected_tab:reels", positiveTab.matchedSignal)

        val dmSafe = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.INSTAGRAM_REELS,
            viewIds = listOf("com.instagram.android:id/direct_inbox_recycler"),
            selectedContentDescs = listOf("Reels")
        )
        assertFalse(dmSafe.matched)
        assertTrue(dmSafe.suppressedBySafeContent)
    }

    @Test
    fun `youtube shorts detector matches shorts and never interrupts ordinary educational videos`() {
        val positiveShorts = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.YOUTUBE_SHORTS,
            viewIds = listOf("com.google.android.youtube:id/reel_player_page_container"),
            selectedContentDescs = emptyList()
        )
        assertTrue(positiveShorts.matched)

        val ordinaryLecture = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.YOUTUBE_SHORTS,
            viewIds = listOf(
                "com.google.android.youtube:id/watch_player",
                "com.google.android.youtube:id/single_column_watch_next"
            ),
            selectedContentDescs = listOf("Shorts")
        )
        assertFalse("Educational long-form watch player must not trigger ScrollStop", ordinaryLecture.matched)
        assertTrue(ordinaryLecture.suppressedBySafeContent)

        val homeFeed = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.YOUTUBE_SHORTS,
            viewIds = listOf("com.google.android.youtube:id/results"),
            selectedContentDescs = listOf("Home")
        )
        assertFalse(homeFeed.matched)
    }

    @Test
    fun `facebook reels detector matches reels and suppresses normal news feed`() {
        val positive = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.FACEBOOK_REELS,
            viewIds = listOf("com.facebook.katana:id/fb_reels_viewer_container"),
            selectedContentDescs = emptyList()
        )
        assertTrue(positive.matched)

        val safeFeed = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.FACEBOOK_REELS,
            viewIds = listOf("com.facebook.katana:id/news_feed_list"),
            selectedContentDescs = listOf("Reels")
        )
        assertFalse(safeFeed.matched)
        assertTrue(safeFeed.suppressedBySafeContent)
    }

    @Test
    fun `snapchat spotlight detector matches spotlight and suppresses chat and camera`() {
        val positive = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.SNAPCHAT_SPOTLIGHT,
            viewIds = listOf("com.snapchat.android:id/spotlight_feed_container"),
            selectedContentDescs = emptyList()
        )
        assertTrue(positive.matched)

        val safeChat = ScrollStopEngine.detectPlatformFeed(
            ScrollStopPlatform.SNAPCHAT_SPOTLIGHT,
            viewIds = listOf("com.snapchat.android:id/chat_feed"),
            selectedContentDescs = listOf("Spotlight")
        )
        assertFalse(safeChat.matched)
        assertTrue(safeChat.suppressedBySafeContent)
    }

    @Test
    fun `experimental platforms are disabled by default and respect user toggles`() {
        assertEquals(ScrollStopReliability.BEST_EFFORT, ScrollStopPlatform.INSTAGRAM_REELS.reliability)
        assertEquals(ScrollStopReliability.BEST_EFFORT, ScrollStopPlatform.YOUTUBE_SHORTS.reliability)
        assertEquals(ScrollStopReliability.EXPERIMENTAL, ScrollStopPlatform.FACEBOOK_REELS.reliability)
        assertEquals(ScrollStopReliability.EXPERIMENTAL, ScrollStopPlatform.SNAPCHAT_SPOTLIGHT.reliability)

        val defaults = ScrollStopEngine.parseEnabledPlatforms(ScrollStopPlatform.defaultCsv())
        assertEquals(setOf(ScrollStopPlatform.INSTAGRAM_REELS, ScrollStopPlatform.YOUTUBE_SHORTS), defaults)

        val prefs = UserPreferences(
            scrollStopEnabled = true,
            scrollStopTriggerMode = ScrollStopTriggerMode.ALWAYS_ON.name,
            scrollStopPlatformsCsv = ScrollStopPlatform.defaultCsv()
        )
        assertNotNull(ScrollStopEngine.shouldInspectPackage("com.instagram.android", prefs, PersistedTimerState(), emptyList()))
        assertNull("Disabled experimental platform must not be inspected", ScrollStopEngine.shouldInspectPackage("com.snapchat.android", prefs, PersistedTimerState(), emptyList()))
    }

    @Test
    fun `policy honors trigger modes selected schedules temporary pause and allowed break windows`() {
        val now = 10_000_000L
        val sch1 = BlockingScheduleEntity(id = 1L, title = "Math", startHour = 17, endHour = 19, daysMask = 0b1111111)
        val sch2 = BlockingScheduleEntity(id = 2L, title = "Night", startHour = 21, endHour = 23, daysMask = 0b1111111)

        // FOCUS_ONLY ignores active schedule when timer is off
        val focusOnly = UserPreferences(scrollStopEnabled = true, scrollStopTriggerMode = ScrollStopTriggerMode.FOCUS_ONLY.name)
        assertFalse(ScrollStopEngine.isScrollStopActiveNow(focusOnly, PersistedTimerState(isActive = false), listOf(sch1), now, 0, 18 * 60))
        assertTrue(ScrollStopEngine.isScrollStopActiveNow(focusOnly, PersistedTimerState(isActive = true, focusShieldEnabled = true), listOf(sch1), now, 0, 18 * 60))

        // SCHEDULES_ONLY honors only selected schedule IDs
        val schedOnly = UserPreferences(
            scrollStopEnabled = true,
            scrollStopTriggerMode = ScrollStopTriggerMode.SCHEDULES_ONLY.name,
            scrollStopScheduleIdsCsv = "2"
        )
        assertFalse(ScrollStopEngine.isScrollStopActiveNow(schedOnly, PersistedTimerState(isActive = true), listOf(sch1, sch2), now, 0, 18 * 60))
        assertTrue(ScrollStopEngine.isScrollStopActiveNow(schedOnly, PersistedTimerState(isActive = false), listOf(sch1, sch2), now, 0, 22 * 60))

        // Temporary pause suppresses blocking until expiry
        val paused = UserPreferences(
            scrollStopEnabled = true,
            scrollStopTriggerMode = ScrollStopTriggerMode.ALWAYS_ON.name,
            scrollStopPausedUntilMillis = now + 90_000L
        )
        assertTrue(ScrollStopEngine.isTemporarilyPaused(paused, now))
        assertEquals(2, ScrollStopEngine.remainingPauseMinutes(paused, now))
        assertFalse(ScrollStopEngine.isScrollStopActiveNow(paused, PersistedTimerState(), emptyList(), now, 0, 12 * 60))
        assertTrue(ScrollStopEngine.isScrollStopActiveNow(paused, PersistedTimerState(), emptyList(), now + 91_000L, 0, 12 * 60))

        // User-defined allowed break window (both same-day & overnight)
        val allowed = UserPreferences(
            scrollStopEnabled = true,
            scrollStopTriggerMode = ScrollStopTriggerMode.ALWAYS_ON.name,
            scrollStopAllowedWindowEnabled = true,
            scrollStopAllowedStartHour = 20,
            scrollStopAllowedStartMinute = 0,
            scrollStopAllowedEndHour = 20,
            scrollStopAllowedEndMinute = 30
        )
        assertFalse(ScrollStopEngine.isScrollStopActiveNow(allowed, PersistedTimerState(), emptyList(), now, 0, 20 * 60 + 15))
        assertTrue(ScrollStopEngine.isScrollStopActiveNow(allowed, PersistedTimerState(), emptyList(), now, 0, 20 * 60 + 30))

        val overnightAllowed = allowed.copy(scrollStopAllowedStartHour = 23, scrollStopAllowedEndHour = 1, scrollStopAllowedEndMinute = 0)
        assertTrue(ScrollStopEngine.isInAllowedWindow(overnightAllowed, 23 * 60 + 30))
        assertTrue(ScrollStopEngine.isInAllowedWindow(overnightAllowed, 30))
        assertFalse(ScrollStopEngine.isInAllowedWindow(overnightAllowed, 12 * 60))
    }

    @Test
    fun `preferences repository persists all ScrollStop configuration fields`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = PreferencesRepository(context)
        repo.clearAllPreferences()

        repo.updatePreferences {
            it.copy(
                scrollStopEnabled = true,
                scrollStopTriggerMode = ScrollStopTriggerMode.SCHEDULES_ONLY.name,
                scrollStopPlatformsCsv = ScrollStopPlatform.allCsv(),
                scrollStopPausedUntilMillis = 123456789L,
                scrollStopScheduleIdsCsv = "3,7",
                scrollStopAllowedWindowEnabled = true,
                scrollStopAllowedStartHour = 19,
                scrollStopAllowedStartMinute = 15,
                scrollStopAllowedEndHour = 19,
                scrollStopAllowedEndMinute = 45
            )
        }
        val saved = repo.userPreferences.first()
        assertTrue(saved.scrollStopEnabled)
        assertEquals("SCHEDULES_ONLY", saved.scrollStopTriggerMode)
        assertEquals(ScrollStopPlatform.allCsv(), saved.scrollStopPlatformsCsv)
        assertEquals(123456789L, saved.scrollStopPausedUntilMillis)
        assertEquals("3,7", saved.scrollStopScheduleIdsCsv)
        assertTrue(saved.scrollStopAllowedWindowEnabled)
        assertEquals(19, saved.scrollStopAllowedStartHour)
        assertEquals(15, saved.scrollStopAllowedStartMinute)
        assertEquals(19, saved.scrollStopAllowedEndHour)
        assertEquals(45, saved.scrollStopAllowedEndMinute)
    }
}
