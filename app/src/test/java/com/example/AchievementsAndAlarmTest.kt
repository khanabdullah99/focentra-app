package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AchievementEventEntity
import com.example.data.local.ChapterEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocentraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import com.example.data.repository.FocentraRepository
import com.example.domain.AchievementCatalog
import com.example.domain.AchievementCategory
import com.example.domain.AchievementStatsInput
import com.example.domain.AchievementTier
import com.example.domain.StreakMilestoneUtils
import com.example.domain.TimeUtils
import com.example.services.FocentraAlarmSound
import com.example.services.ReminderScheduler
import com.example.ui.components.FocentraMotionConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AchievementsAndAlarmTest {

    private fun fixedDayMillis(daysAgo: Int, hourOfDay: Int = 10): Long {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun session(
        id: Long,
        daysAgo: Int = 0,
        durationSeconds: Int = 1800,
        mode: String = "COUNTDOWN",
        subjectName: String = "Math",
        completed: Boolean = true,
        hourOfDay: Int = 10,
        reflectionRating: Int? = null
    ): FocusSessionEntity {
        val started = fixedDayMillis(daysAgo, hourOfDay)
        return FocusSessionEntity(
            id = id,
            subjectName = subjectName,
            taskTitle = "Practice $id",
            mode = mode,
            targetDurationSeconds = durationSeconds,
            actualDurationSeconds = durationSeconds,
            startedAtMillis = started,
            endedAtMillis = started + durationSeconds * 1000L,
            dayKey = TimeUtils.dayKeyForMillis(started),
            completed = completed,
            reflectionFocusRating = reflectionRating
        )
    }

    @Test
    fun achievementCatalog_has30UniqueCodes_andPreservesOriginal8() {
        val defs = AchievementCatalog.definitions()
        assertEquals(30, defs.size)
        assertEquals(30, defs.map { it.code }.toSet().size)

        val originalCodes = setOf(
            "first_session",
            "deep_focus_starter",
            "pomo_champ",
            "streak_3",
            "seven_day",
            "streak_30",
            "ten_hours",
            "five_chapters"
        )
        val allCodes = defs.map { it.code }.toSet()
        originalCodes.forEach { code ->
            assertTrue("Missing original achievement code: $code", code in allCodes)
        }

        // All 7 categories and 5 rarity tiers are represented
        assertEquals(
            AchievementCategory.entries.map { it.key }.toSet(),
            defs.map { it.category }.toSet()
        )
        assertEquals(
            AchievementTier.entries.map { it.key }.toSet(),
            defs.map { it.tier }.toSet()
        )
    }

    @Test
    fun achievementEvaluation_ignoresShortAndIncompleteSessions_andRewardsGenuineProgress() {
        val now = System.currentTimeMillis()
        val shortAndIncomplete = listOf(
            session(id = 1, durationSeconds = 45, completed = true),
            session(id = 2, durationSeconds = 1800, completed = false)
        )
        val emptyProgress = AchievementCatalog.evaluateAll(
            AchievementStatsInput(
                sessions = shortAndIncomplete,
                tasks = emptyList(),
                subjects = emptyList(),
                chapters = emptyList(),
                scheduleBlocks = emptyList(),
                prefs = UserPreferences(dailyGoalMinutes = 60),
                nowMillis = now
            )
        )

        assertEquals(0, emptyProgress.getValue("first_session"))
        assertEquals(0, emptyProgress.getValue("deep_focus_starter"))

        val realSessions = listOf(
            session(id = 10, daysAgo = 0, durationSeconds = 50 * 60, mode = "DEEP_FOCUS", subjectName = "Physics", hourOfDay = 7, reflectionRating = 5),
            session(id = 11, daysAgo = 1, durationSeconds = 25 * 60, mode = "POMODORO", subjectName = "Math", hourOfDay = 9),
            session(id = 12, daysAgo = 2, durationSeconds = 30 * 60, mode = "COUNTDOWN", subjectName = "Chemistry", hourOfDay = 14)
        )
        val tasks = (1..3).map { i ->
            StudyTaskEntity(
                id = i.toLong(),
                title = "Task $i",
                subjectName = "Math",
                category = if (i == 1) "REVISION" else "PRACTICE",
                status = "COMPLETED",
                estimatedMinutes = 30
            )
        }
        val chapters = listOf(
            ChapterEntity(id = 1, subjectId = 1, name = "Algebra", status = "MASTERED"),
            ChapterEntity(id = 2, subjectId = 1, name = "Calculus", status = "REVISED")
        )
        val schedule = listOf(
            ScheduleBlockEntity(
                id = 1,
                title = "Morning Block",
                subjectName = "Physics",
                dayOfWeek = 1,
                startHour = 8,
                startMinute = 0,
                durationMinutes = 45,
                completedDayKeys = "${TimeUtils.dayKeyForMillis(fixedDayMillis(0))},${TimeUtils.dayKeyForMillis(fixedDayMillis(1))}"
            )
        )

        val evaluated = AchievementCatalog.evaluateAll(
            AchievementStatsInput(
                sessions = realSessions,
                tasks = tasks,
                subjects = listOf(SubjectEntity(id = 1, name = "Math", colorHex = 0xFF5BB56FL)),
                chapters = chapters,
                scheduleBlocks = schedule,
                prefs = UserPreferences(dailyGoalMinutes = 45, restDaysMask = 0),
                nowMillis = now
            )
        )

        assertEquals(3, evaluated.getValue("first_session"))
        assertEquals(1, evaluated.getValue("deep_focus_starter"))
        assertEquals(3, evaluated.getValue("streak_3"))
        assertEquals(3, evaluated.getValue("seven_day"))
        assertEquals(3, evaluated.getValue("multi_subject"))
        assertEquals(3, evaluated.getValue("task_finisher"))
        assertEquals(2, evaluated.getValue("schedule_keeper"))
        assertEquals(1, evaluated.getValue("early_starter"))
        assertEquals(1, evaluated.getValue("mindful_focus"))
        assertEquals(1, evaluated.getValue("five_chapters"))
        assertEquals(3, evaluated.getValue("revision_master"))
    }

    @Test
    fun streakMilestoneUtils_checksExactThresholdsAndNextTargets() {
        assertEquals(listOf(3, 7, 14, 30, 50, 100), StreakMilestoneUtils.MILESTONES)
        assertNull(StreakMilestoneUtils.milestoneReached(2))
        assertEquals(3, StreakMilestoneUtils.milestoneReached(5))
        assertEquals(7, StreakMilestoneUtils.milestoneReached(7))
        assertEquals(100, StreakMilestoneUtils.milestoneReached(120))
        assertTrue(StreakMilestoneUtils.isExactMilestone(14))
        assertFalse(StreakMilestoneUtils.isExactMilestone(15))
        assertEquals(3, StreakMilestoneUtils.nextMilestone(0))
        assertEquals(14, StreakMilestoneUtils.nextMilestone(7))
        assertEquals(150, StreakMilestoneUtils.nextMilestone(100))
    }

    @Test
    fun migration7To8_preservesUnlockedAchievementsAndMarksThemViewed() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_7_8_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(7) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `achievements` (
                        `code` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `targetValue` INTEGER NOT NULL,
                        `currentValue` INTEGER NOT NULL,
                        `unlockedAtMillis` INTEGER,
                        `iconName` TEXT NOT NULL,
                        PRIMARY KEY(`code`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT INTO achievements (code, title, description, targetValue, currentValue, unlockedAtMillis, iconName) " +
                        "VALUES ('first_session', 'First Focus Session', 'Complete one', 1, 1, 1700000000000, 'spark')"
                )
                db.execSQL(
                    "INSERT INTO achievements (code, title, description, targetValue, currentValue, unlockedAtMillis, iconName) " +
                        "VALUES ('streak_7', '7-Day Streak', 'Seven days', 7, 2, NULL, 'flame')"
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val rawDb = helper.writableDatabase
        FocentraDatabase.MIGRATION_7_8.migrate(rawDb)

        rawDb.query(
            "SELECT code, unlockedAtMillis, celebrationViewed, category, tier FROM achievements ORDER BY code"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("first_session", c.getString(0))
            assertEquals(1700000000000L, c.getLong(1))
            assertEquals(1, c.getInt(2)) // Pre-existing unlocked row must NOT replay celebration
            assertEquals("FOCUS", c.getString(3))
            assertEquals("BRONZE", c.getString(4))

            assertTrue(c.moveToNext())
            assertEquals("streak_7", c.getString(0))
            assertTrue(c.isNull(1))
            assertEquals(0, c.getInt(2))
        }

        // Verify achievement_events table exists and accepts inserts
        rawDb.execSQL(
            "INSERT INTO achievement_events (achievementCode, eventType, sourceRecordId, eventTimestampMillis) " +
                "VALUES ('first_session', 'UNLOCKED', 'session_1', 1700000000000)"
        )
        rawDb.query("SELECT COUNT(*) FROM achievement_events").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }

        rawDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun repository_recomputeAchievements_neverDuplicatesUnlocksOrReplaysViewed() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FocentraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefsRepo = PreferencesRepository(context)
        prefsRepo.clearAllPreferences()
        val repo = FocentraRepository(context, db, prefsRepo)

        repo.seedAchievementsIfEmpty()
        assertEquals(30, db.achievementDao().getAllOnce().size)

        db.focusSessionDao().insert(session(id = 100, daysAgo = 0, durationSeconds = 50 * 60))

        val firstUnlock = repo.recomputeAchievements("session_100")
        assertTrue(firstUnlock.any { it.code == "first_session" })
        assertTrue(firstUnlock.any { it.code == "deep_focus_starter" })

        val eventCountAfterFirst = db.achievementEventDao().observeRecent().first().size
        assertEquals(firstUnlock.size, eventCountAfterFirst)

        // Running recompute again must NOT duplicate unlocks or events
        val secondUnlock = repo.recomputeAchievements("session_100")
        assertTrue(secondUnlock.isEmpty())
        assertEquals(eventCountAfterFirst, db.achievementEventDao().observeRecent().first().size)

        // Marking viewed removes them from unseen celebration queue
        val unseenBefore = repo.getUnseenUnlockedAchievements()
        assertTrue(unseenBefore.any { it.code == "first_session" })
        repo.markAllAchievementCelebrationsViewed()
        assertTrue(repo.getUnseenUnlockedAchievements().isEmpty())

        db.close()
    }

    @Test
    fun achievementEventDao_recordsAndQueriesEventsByCode() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FocentraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.achievementEventDao()
        dao.insert(
            AchievementEventEntity(
                achievementCode = "first_session",
                eventType = "UNLOCKED",
                sourceRecordId = "s_1",
                eventTimestampMillis = 1234L
            )
        )
        val events = dao.observeForAchievement("first_session").first()
        assertEquals(1, events.size)
        assertEquals("s_1", events.first().sourceRecordId)
        assertNotNull(dao.findEvent("first_session", "UNLOCKED"))
        db.close()
    }

    @Test
    fun preferencesRepository_persistsSoundAnimationAndCelebrationGuards() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = PreferencesRepository(context)
        prefsRepo.clearAllPreferences()

        prefsRepo.updatePreferences {
            it.copy(
                masterSoundEnabled = false,
                uiSoundsEnabled = false,
                selectedAlarmSound = "DEEP_FOCUS_BELL",
                alarmVibrationEnabled = false,
                timerWarningEnabled = true,
                timerWarningMinutes = 3,
                animationsEnabled = true,
                reducedMotion = true,
                celebrationEffectsEnabled = false,
                confettiEnabled = false,
                achievementNotificationsEnabled = false,
                lastDailyGoalCelebratedDayKey = "2026-12-24",
                lastCelebratedStreakMilestone = 7,
                lastStreakDayKeyCelebrated = "2026-12-24"
            )
        }

        // Unrelated edit must preserve every sound/animation/guard preference
        prefsRepo.updatePreferences { it.copy(nickname = "Riya") }
        val loaded = prefsRepo.userPreferences.first()

        assertEquals("Riya", loaded.nickname)
        assertFalse(loaded.masterSoundEnabled)
        assertFalse(loaded.uiSoundsEnabled)
        assertEquals("DEEP_FOCUS_BELL", loaded.selectedAlarmSound)
        assertFalse(loaded.alarmVibrationEnabled)
        assertTrue(loaded.timerWarningEnabled)
        assertEquals(3, loaded.timerWarningMinutes)
        assertTrue(loaded.animationsEnabled)
        assertTrue(loaded.reducedMotion)
        assertFalse(loaded.celebrationEffectsEnabled)
        assertFalse(loaded.confettiEnabled)
        assertFalse(loaded.achievementNotificationsEnabled)
        assertEquals("2026-12-24", loaded.lastDailyGoalCelebratedDayKey)
        assertEquals(7, loaded.lastCelebratedStreakMilestone)
        assertEquals("2026-12-24", loaded.lastStreakDayKeyCelebrated)
    }

    @Test
    fun alarmSound_andMotionConfig_andReminderActions_behaveSafely() {
        assertEquals(FocentraAlarmSound.SOFT_BELL, FocentraAlarmSound.fromKey("UNKNOWN_KEY"))
        assertEquals(FocentraAlarmSound.CLASSIC_CHIME, FocentraAlarmSound.fromKey("classic_chime"))
        assertEquals(FocentraAlarmSound.DEEP_FOCUS_BELL, FocentraAlarmSound.fromKey("DEEP_FOCUS_BELL"))

        val normal = FocentraMotionConfig()
        assertTrue(normal.allowMotion)
        assertTrue(normal.allowCelebrations)
        assertTrue(normal.allowConfetti)
        assertEquals(450, normal.durationMs(450))

        val reduced = FocentraMotionConfig(reducedMotion = true)
        assertFalse(reduced.allowMotion)
        assertTrue(reduced.allowCelebrations)
        assertFalse(reduced.allowConfetti)
        assertTrue(reduced.durationMs(450) in 80..200)

        val off = FocentraMotionConfig(animationsEnabled = false)
        assertFalse(off.allowMotion)
        assertFalse(off.allowCelebrations)
        assertFalse(off.allowConfetti)
        assertEquals(0, off.durationMs(450))

        val context = ApplicationProvider.getApplicationContext<Context>()
        ReminderScheduler.scheduleSnoozeAlarm(context, "Focus Complete!", "Physics session finished", delayMinutes = 5)
        ReminderScheduler.cancelSnoozeAlarm(context)
        assertNotNull(ReminderScheduler.ACTION_ALARM_STOP)
        assertNotNull(ReminderScheduler.ACTION_ALARM_SNOOZE)
        assertNotNull(ReminderScheduler.ACTION_TIMER_SNOOZE_FIRED)
    }
}
