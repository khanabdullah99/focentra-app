package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlockedAppRuleEntity
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.CustomBlockListEntity
import com.example.data.local.FocentraDatabase
import com.example.data.local.PersistedTimerState
import com.example.data.local.PreferencesRepository
import com.example.data.repository.FocentraRepository
import com.example.domain.AccessibilityHealthState
import com.example.domain.FocusShieldEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FocusShieldTest {

    @Test
    fun `safety allowlist never blocks essential system emergency settings installer or self`() {
        val self = "com.example"
        val protectedPkgs = listOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.samsung.android.settings",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.google.android.gms.emergency",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.google.android.apps.nexuslauncher",
            "com.example",
            "com.oem.custom.emergencyhelper"
        )
        protectedPkgs.forEach { pkg ->
            assertTrue("Expected $pkg to be protected", FocusShieldEngine.isEssentialOrProtectedPackage(pkg, self))
        }
        assertFalse(FocusShieldEngine.isEssentialOrProtectedPackage("com.instagram.android", self))
        assertFalse(FocusShieldEngine.isEssentialOrProtectedPackage("com.google.android.youtube", self))

        // Even if a protected package somehow appears inside blocked rules & schedules, decision MUST be NONE
        val forcedRule = BlockedAppRuleEntity("com.android.settings", "Settings", "OTHER", isBlockedDuringFocus = true, dailyLimitMinutes = 1)
        val forcedSchedule = BlockingScheduleEntity(
            id = 1L,
            title = "All Day",
            startHour = 0,
            endHour = 23,
            daysMask = 0b1111111,
            blockedPackagesCsv = "com.android.settings,com.android.dialer,com.example"
        )
        val decision = FocusShieldEngine.evaluateBlockingDecision(
            packageName = "com.android.settings",
            selfPackageName = self,
            timer = PersistedTimerState(isActive = true, focusShieldEnabled = true, blockingMode = "COMMITMENT"),
            globalBlockedRules = listOf(forcedRule),
            schedules = listOf(forcedSchedule),
            customLists = emptyList(),
            scrollStopEnabled = true,
            scrollStopOnlyInFocus = false,
            isShortFeedMarker = true,
            todayUsageMinutes = 999,
            dayBitIndexOverride = 0,
            minuteOfDayOverride = 600
        )
        assertFalse(decision.shouldBlock)
        assertEquals("NONE", decision.reason)
    }

    @Test
    fun `accessibility health truthfully requires both settings enablement and live service bind`() {
        assertEquals(
            AccessibilityHealthState.NOT_GRANTED,
            FocusShieldEngine.computeAccessibilityHealth(enabledInSettings = false, serviceBound = false)
        )
        assertEquals(
            AccessibilityHealthState.NOT_GRANTED,
            FocusShieldEngine.computeAccessibilityHealth(enabledInSettings = false, serviceBound = true)
        )
        assertEquals(
            AccessibilityHealthState.ENABLED_NOT_BOUND,
            FocusShieldEngine.computeAccessibilityHealth(enabledInSettings = true, serviceBound = false)
        )
        assertEquals(
            AccessibilityHealthState.CONNECTED_ACTIVE,
            FocusShieldEngine.computeAccessibilityHealth(enabledInSettings = true, serviceBound = true)
        )
    }

    @Test
    fun `focus blocking honors normal commitment pomodoro breaks and flexible auto-restore`() {
        val now = 1_000_000L
        assertTrue(
            FocusShieldEngine.isFocusBlockingActive(
                PersistedTimerState(isActive = true, focusShieldEnabled = true, blockingMode = "NORMAL"),
                now
            )
        )
        assertTrue(
            FocusShieldEngine.isFocusBlockingActive(
                PersistedTimerState(isActive = true, focusShieldEnabled = true, blockingMode = "COMMITMENT"),
                now
            )
        )
        // Pomodoro short break should NOT block apps
        assertFalse(
            FocusShieldEngine.isFocusBlockingActive(
                PersistedTimerState(isActive = true, focusShieldEnabled = true, mode = "POMODORO", pomodoroPhase = "SHORT_BREAK"),
                now
            )
        )
        // Flexible mode paused before break expiry -> NOT blocking
        val flexPaused = PersistedTimerState(
            isActive = true,
            focusShieldEnabled = true,
            blockingMode = "FLEXIBLE",
            isPaused = true,
            breakResumeAtMillis = now + 120_000L
        )
        assertFalse(FocusShieldEngine.isFocusBlockingActive(flexPaused, now))
        // Flexible mode after break expiry -> auto-restore blocking!
        assertTrue(FocusShieldEngine.isFocusBlockingActive(flexPaused, now + 120_001L))
    }

    @Test
    fun `schedule matching handles weekdays paused state and overnight windows accurately`() {
        // Overnight Mon-Thu 22:30 - 06:15
        val overnight = BlockingScheduleEntity(
            title = "Night Focus",
            startHour = 22,
            startMinute = 30,
            endHour = 6,
            endMinute = 15,
            daysMask = 0b0001111, // Mon(0), Tue(1), Wed(2), Thu(3)
            isEnabled = true
        )
        // Monday 22:29 -> false; Monday 22:30 -> true
        assertFalse(FocusShieldEngine.isScheduleActiveAt(overnight, dayOfWeekBitIndex = 0, minuteOfDay = 22 * 60 + 29))
        assertTrue(FocusShieldEngine.isScheduleActiveAt(overnight, dayOfWeekBitIndex = 0, minuteOfDay = 22 * 60 + 30))
        // Tuesday 05:00 (still Monday night's window) -> true
        assertTrue(FocusShieldEngine.isScheduleActiveAt(overnight, dayOfWeekBitIndex = 1, minuteOfDay = 5 * 60))
        // Friday 05:00 (still Thursday night's window) -> true
        assertTrue(FocusShieldEngine.isScheduleActiveAt(overnight, dayOfWeekBitIndex = 4, minuteOfDay = 5 * 60))
        // Saturday 05:00 (Friday was NOT selected) -> false
        assertFalse(FocusShieldEngine.isScheduleActiveAt(overnight, dayOfWeekBitIndex = 5, minuteOfDay = 5 * 60))
        // Temporarily paused -> false even inside window
        assertFalse(FocusShieldEngine.isScheduleActiveAt(overnight.copy(temporarilyPaused = true), 0, 23 * 60))
    }

    @Test
    fun `schedule resolves custom list override explicit csv and global fallback in priority order`() {
        val global = setOf("com.instagram.android")
        val list = CustomBlockListEntity(id = 7L, name = "Exam Week", packagesCsv = "com.google.android.youtube,com.netflix.mediaclient")

        val schGlobal = BlockingScheduleEntity(title = "Global", customListId = null, blockedPackagesCsv = "")
        assertEquals(global, FocusShieldEngine.resolveBlockedPackagesForSchedule(schGlobal, global, listOf(list)))

        val schApps = BlockingScheduleEntity(title = "Apps", customListId = null, blockedPackagesCsv = "com.reddit.frontpage")
        assertEquals(setOf("com.reddit.frontpage"), FocusShieldEngine.resolveBlockedPackagesForSchedule(schApps, global, listOf(list)))

        val schList = BlockingScheduleEntity(title = "List", customListId = 7L, blockedPackagesCsv = "com.reddit.frontpage")
        assertEquals(
            setOf("com.google.android.youtube", "com.netflix.mediaclient", "com.reddit.frontpage"),
            FocusShieldEngine.resolveBlockedPackagesForSchedule(schList, global, listOf(list))
        )
    }

    @Test
    fun `blocking decision enforces priority focus over schedule over scrollstop over daily limit`() {
        val rule = BlockedAppRuleEntity("com.google.android.youtube", "YouTube", "ENTERTAINMENT", isBlockedDuringFocus = true, dailyLimitMinutes = 30)
        val schedule = BlockingScheduleEntity(
            id = 1L,
            title = "Evening Study",
            startHour = 17,
            endHour = 20,
            daysMask = 0b1111111,
            blockedPackagesCsv = "com.google.android.youtube"
        )

        // Focus active wins first
        val dFocus = FocusShieldEngine.evaluateBlockingDecision(
            packageName = "com.google.android.youtube",
            selfPackageName = "com.example",
            timer = PersistedTimerState(isActive = true, focusShieldEnabled = true),
            globalBlockedRules = listOf(rule),
            schedules = listOf(schedule),
            customLists = emptyList(),
            scrollStopEnabled = true,
            scrollStopOnlyInFocus = false,
            isShortFeedMarker = true,
            todayUsageMinutes = 45,
            dayBitIndexOverride = 0,
            minuteOfDayOverride = 18 * 60
        )
        assertTrue(dFocus.shouldBlock)
        assertEquals("BLOCKED_APP", dFocus.reason)

        // No focus, schedule active wins second with schedule title
        val dSch = FocusShieldEngine.evaluateBlockingDecision(
            packageName = "com.google.android.youtube",
            selfPackageName = "com.example",
            timer = PersistedTimerState(isActive = false),
            globalBlockedRules = listOf(rule.copy(isBlockedDuringFocus = false)),
            schedules = listOf(schedule),
            customLists = emptyList(),
            scrollStopEnabled = true,
            scrollStopOnlyInFocus = false,
            isShortFeedMarker = true,
            todayUsageMinutes = 45,
            dayBitIndexOverride = 0,
            minuteOfDayOverride = 18 * 60
        )
        assertTrue(dSch.shouldBlock)
        assertEquals("BLOCKED_APP", dSch.reason)
        assertEquals("Evening Study", dSch.matchingScheduleTitle)

        // Outside focus/schedule: ScrollStop beats daily limit
        val dScroll = FocusShieldEngine.evaluateBlockingDecision(
            packageName = "com.google.android.youtube",
            selfPackageName = "com.example",
            timer = PersistedTimerState(isActive = false),
            globalBlockedRules = listOf(rule.copy(isBlockedDuringFocus = false)),
            schedules = emptyList(),
            customLists = emptyList(),
            scrollStopEnabled = true,
            scrollStopOnlyInFocus = false,
            isShortFeedMarker = true,
            todayUsageMinutes = 45,
            dayBitIndexOverride = 0,
            minuteOfDayOverride = 12 * 60
        )
        assertTrue(dScroll.shouldBlock)
        assertEquals("SHORT_VIDEO", dScroll.reason)

        // Only daily limit exceeded
        val dLimit = FocusShieldEngine.evaluateBlockingDecision(
            packageName = "com.google.android.youtube",
            selfPackageName = "com.example",
            timer = PersistedTimerState(isActive = false),
            globalBlockedRules = listOf(rule.copy(isBlockedDuringFocus = false)),
            schedules = emptyList(),
            customLists = emptyList(),
            scrollStopEnabled = false,
            scrollStopOnlyInFocus = true,
            isShortFeedMarker = false,
            todayUsageMinutes = 30,
            dayBitIndexOverride = 0,
            minuteOfDayOverride = 12 * 60
        )
        assertTrue(dLimit.shouldBlock)
        assertEquals("DAILY_LIMIT", dLimit.reason)
    }

    @Test
    fun `migration 4 to 5 preserves existing rules and schedules and creates custom block lists`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_4_5_test.db"
        context.deleteDatabase(dbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `blocked_app_rules` (
                            `packageName` TEXT NOT NULL PRIMARY KEY,
                            `appLabel` TEXT NOT NULL,
                            `category` TEXT NOT NULL,
                            `isBlockedDuringFocus` INTEGER NOT NULL,
                            `dailyLimitMinutes` INTEGER NOT NULL,
                            `isScrollStopEnabled` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `blocking_schedules` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `startHour` INTEGER NOT NULL,
                            `startMinute` INTEGER NOT NULL,
                            `endHour` INTEGER NOT NULL,
                            `endMinute` INTEGER NOT NULL,
                            `daysMask` INTEGER NOT NULL,
                            `isEnabled` INTEGER NOT NULL,
                            `temporarilyPaused` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO blocked_app_rules VALUES ('com.instagram.android', 'Instagram', 'SOCIAL', 1, 30, 1)")
                    db.execSQL("INSERT INTO blocking_schedules VALUES (1, 'Evening Block', 17, 0, 20, 30, 31, 1, 0)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqlDb = helper.writableDatabase
        FocentraDatabase.MIGRATION_4_5.migrate(sqlDb)

        sqlDb.query("SELECT packageName, appLabel, isBlockedDuringFocus, dailyLimitMinutes, limitAlertedDayKey FROM blocked_app_rules").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("com.instagram.android", c.getString(0))
            assertEquals("Instagram", c.getString(1))
            assertEquals(1, c.getInt(2))
            assertEquals(30, c.getInt(3))
            assertEquals("", c.getString(4))
        }

        sqlDb.query("SELECT id, title, startHour, endMinute, daysMask, blockedPackagesCsv, customListId FROM blocking_schedules").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Evening Block", c.getString(1))
            assertEquals(17, c.getInt(2))
            assertEquals(30, c.getInt(3))
            assertEquals(31, c.getInt(4))
            assertEquals("", c.getString(5))
            assertTrue(c.isNull(6))
        }

        // Verify custom_block_lists table exists and accepts rows
        sqlDb.execSQL("INSERT INTO custom_block_lists (name, description, packagesCsv, createdAtMillis) VALUES ('Detox', 'No socials', 'com.instagram.android', 1234)")
        sqlDb.query("SELECT name, packagesCsv FROM custom_block_lists").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Detox", c.getString(0))
            assertEquals("com.instagram.android", c.getString(1))
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `repository custom block list delete unlinks schedule safely and marks daily limit alert`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FocentraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = FocentraRepository(context, db, PreferencesRepository(context))

        try {
            repo.upsertAppRule(BlockedAppRuleEntity("com.instagram.android", "Instagram", "SOCIAL", true, dailyLimitMinutes = 25))
            repo.markAppLimitAlerted("com.instagram.android", "2026-12-22")
            val updatedRule = repo.getAllAppRulesOnce().first { it.packageName == "com.instagram.android" }
            assertEquals("2026-12-22", updatedRule.limitAlertedDayKey)

            val listId = repo.saveCustomBlockList(
                CustomBlockListEntity(name = "Exam Mode", description = "Strict", packagesCsv = "com.instagram.android")
            )
            assertTrue(listId > 0L)

            repo.addBlockingSchedule(
                BlockingScheduleEntity(title = "Board Prep", startHour = 18, endHour = 21, customListId = listId)
            )
            val savedList = repo.getCustomBlockListsOnce().first()
            repo.deleteCustomBlockList(savedList)

            // Schedule must remain intact with customListId cleanly unlinked
            assertTrue(repo.customBlockLists.first().isEmpty())
            val remainingSchedules = repo.getBlockingSchedulesOnce()
            assertEquals(1, remainingSchedules.size)
            assertEquals("Board Prep", remainingSchedules.first().title)
            assertNull(remainingSchedules.first().customListId)
        } finally {
            db.close()
        }
    }
}
