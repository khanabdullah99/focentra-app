package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChapterEntity
import com.example.data.local.ExamProfileEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocentraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.repository.FocentraRepository
import com.example.domain.FocusSessionManager
import com.example.domain.PlannerEngine
import com.example.domain.PlannerGeneratorConfig
import com.example.domain.TimeWindow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlannerManagementTest {

    @Test
    fun `repetition rules match exact dates and date navigation shifts cleanly`() {
        // 2026-12-21 is a Monday (dayOfWeek1To7 == 1)
        val monday = "2026-12-21"
        val tuesday = PlannerEngine.shiftDateKey(monday, 1)
        val wednesday = PlannerEngine.shiftDateKey(monday, 2)
        val saturday = PlannerEngine.shiftDateKey(monday, 5)
        val sunday = PlannerEngine.shiftDateKey(monday, 6)
        val nextMonday = PlannerEngine.shiftDateKey(monday, 7)

        assertEquals(1, PlannerEngine.dayOfWeek1To7(monday))
        assertEquals(7, PlannerEngine.dayOfWeek1To7(sunday))
        assertEquals(7, PlannerEngine.weekDateKeys(wednesday).size)
        assertEquals(monday, PlannerEngine.startOfWeekDateKey(sunday))

        val once = ScheduleBlockEntity(title = "Mock", scheduledDateKey = tuesday, repeatRule = "ONCE")
        assertFalse(PlannerEngine.occursOnDate(once, monday))
        assertTrue(PlannerEngine.occursOnDate(once, tuesday))
        assertFalse(PlannerEngine.occursOnDate(once, nextMonday))

        val weekdays = ScheduleBlockEntity(title = "Core", scheduledDateKey = monday, repeatRule = "WEEKDAYS")
        assertTrue(PlannerEngine.occursOnDate(weekdays, monday))
        assertTrue(PlannerEngine.occursOnDate(weekdays, wednesday))
        assertFalse(PlannerEngine.occursOnDate(weekdays, saturday))
        assertFalse(PlannerEngine.occursOnDate(weekdays, sunday))

        val weekly = ScheduleBlockEntity(title = "Physics Lab", scheduledDateKey = monday, dayOfWeek = 1, repeatRule = "WEEKLY")
        assertTrue(PlannerEngine.occursOnDate(weekly, monday))
        assertFalse(PlannerEngine.occursOnDate(weekly, tuesday))
        assertTrue(PlannerEngine.occursOnDate(weekly, nextMonday))

        // Mon (bit0) + Wed (bit2) + Sat (bit5)
        val custom = ScheduleBlockEntity(title = "PYQs", scheduledDateKey = monday, repeatRule = "CUSTOM", repeatDaysMask = (1 shl 0) or (1 shl 2) or (1 shl 5))
        assertTrue(PlannerEngine.occursOnDate(custom, monday))
        assertFalse(PlannerEngine.occursOnDate(custom, tuesday))
        assertTrue(PlannerEngine.occursOnDate(custom, wednesday))
        assertTrue(PlannerEngine.occursOnDate(custom, saturday))
        assertFalse(PlannerEngine.occursOnDate(custom, sunday))

        // Monthly calendar always builds 42 cells (6x7 grid)
        val monthGrid = PlannerEngine.monthCalendarDays(monday, listOf(once, weekdays, custom), restDaysMask = 0b1000000)
        assertEquals(42, monthGrid.size)
        assertTrue(monthGrid.first { it.dateKey == tuesday }.sessionCount >= 2)
    }

    @Test
    fun `conflict detection flags exact overlap and suggests conflict-free alternative slots`() {
        val date = "2026-12-21"
        val existing = listOf(
            ScheduleBlockEntity(id = 1L, title = "Maths", scheduledDateKey = date, repeatRule = "ONCE", startHour = 17, startMinute = 0, durationMinutes = 60),
            ScheduleBlockEntity(id = 2L, title = "Chemistry", scheduledDateKey = date, repeatRule = "ONCE", startHour = 18, startMinute = 30, durationMinutes = 60)
        )

        val candidate = ScheduleBlockEntity(id = 0L, title = "Physics", scheduledDateKey = date, repeatRule = "ONCE", startHour = 17, startMinute = 30, durationMinutes = 45)
        val conflicts = PlannerEngine.findConflictsForCandidate(existing, candidate, date, checkDays = 1)
        assertEquals(1, conflicts.size)
        assertEquals(30, conflicts.first().overlapMinutes)

        // Editing block #1 at its own time should NOT conflict with itself
        val selfEdit = existing.first().copy(title = "Maths Updated")
        assertTrue(PlannerEngine.findConflictsForCandidate(existing, selfEdit, date, checkDays = 1).isEmpty())

        val unavailable = listOf(TimeWindow(8 * 60, 14 * 60 + 30))
        val alternatives = PlannerEngine.suggestAlternativeSlots(
            existingBlocks = existing,
            dateKey = date,
            durationMinutes = 45,
            preferredStartMinutes = 17 * 60 + 30,
            unavailableWindows = unavailable,
            maxSuggestions = 4
        )
        assertTrue(alternatives.isNotEmpty())
        for (slot in alternatives) {
            val slotStart = slot.startHour * 60 + slot.startMinute
            val slotEnd = slotStart + slot.durationMinutes
            // Must not overlap existing sessions or school hours
            for (b in existing) {
                val bs = b.startHour * 60 + b.startMinute
                val be = bs + b.durationMinutes
                assertFalse("Alt slot overlaps ${b.title}", slotStart < be && bs < slotEnd)
            }
            assertFalse("Alt slot overlaps school", unavailable.first().overlaps(slotStart, slotEnd))
        }
    }

    @Test
    fun `smart offline timetable generator satisfies all scheduling rules`() {
        val now = System.currentTimeMillis()
        val subjects = listOf(
            SubjectEntity(id = 1L, name = "Physics", priority = 3),
            SubjectEntity(id = 2L, name = "Maths", priority = 3),
            SubjectEntity(id = 3L, name = "English", priority = 1)
        )
        val chapters = listOf(
            ChapterEntity(id = 10L, subjectId = 1L, name = "Electrostatics", difficulty = 3, priority = 3, estimatedMinutes = 120),
            ChapterEntity(id = 11L, subjectId = 2L, name = "Integrals", difficulty = 3, priority = 3, estimatedMinutes = 150)
        )
        val exams = listOf(
            ExamProfileEntity(id = 1L, name = "Term Finals", examDateMillis = now + 10L * 86_400_000L)
        )
        val config = PlannerGeneratorConfig(
            dailyAvailableMinutes = 180,
            preferredStartHour = 16,
            schoolWindow = TimeWindow(8 * 60, 14 * 60),
            coachingWindow = TimeWindow(17 * 60, 18 * 60 + 30),
            wakeUpHour = 6,
            wakeUpMinute = 30,
            sleepStartHour = 22,
            sleepStartMinute = 0,
            maxContinuousMinutes = 50,
            breakMinutes = 10,
            flexBufferPercent = 15,
            restDaysMask = 0b1000000, // Sunday rest
            includeRevision = true,
            includePractice = true,
            spreadAcrossWeek = true
        )

        val summary = PlannerEngine.generateWeeklyTimetable(subjects, chapters, emptyList(), exams, config, now)
        assertTrue(summary.blocks.isNotEmpty())
        assertTrue(summary.revisionSessionsCount > 0)
        assertTrue(summary.practiceSessionsCount > 0)
        assertTrue(summary.flexBufferMinutesPerDay >= 15)
        assertTrue(summary.totalBreakMinutes > 0)
        assertEquals(0, PlannerEngine.countConflictsInWeek(summary.blocks, "2026-12-21"))

        for (b in summary.blocks) {
            assertTrue("Session exceeded max continuous length", b.durationMinutes <= config.maxContinuousMinutes)
            assertTrue("Rest day Sunday should stay open", b.dayOfWeek != 7)
            val start = b.startHour * 60 + b.startMinute
            val end = start + b.durationMinutes
            assertFalse("Overlaps school hours", config.schoolWindow!!.overlaps(start, end))
            assertFalse("Overlaps coaching hours", config.coachingWindow!!.overlaps(start, end))
            assertTrue("Starts before wake time", start >= 6 * 60 + 30)
            assertTrue("Ends after sleep time", end <= 22 * 60)
        }
    }

    @Test
    fun `rescheduling missed recurring occurrence keeps future schedule intact and supports multi-day completion`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FocentraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = FocentraRepository(context, db, PreferencesRepository(context))

        try {
            val recurringId = repo.addScheduleBlock(
                ScheduleBlockEntity(
                    title = "Daily Maths",
                    subjectName = "Mathematics",
                    scheduledDateKey = "2026-12-21",
                    dayOfWeek = 0,
                    startHour = 18,
                    startMinute = 0,
                    durationMinutes = 45,
                    repeatRule = "DAILY"
                )
            )
            val recurring = db.scheduleBlockDao().getById(recurringId)!!

            // Mark completed on Dec 21 only — Dec 22 must still be incomplete
            repo.toggleScheduleBlockCompleteOnDate(recurring, "2026-12-21")
            val afterToggle = db.scheduleBlockDao().getById(recurringId)!!
            assertTrue(PlannerEngine.isCompletedOn(afterToggle, "2026-12-21"))
            assertFalse(PlannerEngine.isCompletedOn(afterToggle, "2026-12-22"))

            // Reschedule missed Dec 22 occurrence to Dec 23 at 19:30 (60m)
            val recoveryId = repo.rescheduleScheduleOccurrence(
                block = afterToggle,
                fromDateKey = "2026-12-22",
                toDateKey = "2026-12-23",
                newStartHour = 19,
                newStartMinute = 30,
                newDurationMinutes = 60
            )
            val updatedRecurring = db.scheduleBlockDao().getById(recurringId)!!
            val recoveryBlock = db.scheduleBlockDao().getById(recoveryId)!!

            assertFalse(PlannerEngine.occursOnDate(updatedRecurring, "2026-12-22"))
            assertTrue(PlannerEngine.occursOnDate(updatedRecurring, "2026-12-23"))
            assertTrue(PlannerEngine.occursOnDate(recoveryBlock, "2026-12-23"))
            assertEquals("ONCE", recoveryBlock.repeatRule)
            assertEquals(19, recoveryBlock.startHour)
            assertEquals(30, recoveryBlock.startMinute)
            assertEquals(60, recoveryBlock.durationMinutes)
        } finally {
            db.close()
        }
    }

    @Test
    fun `focus session launched from scheduled block preserves subject chapter and task and credits chapter once`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FocentraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = PreferencesRepository(context)
        val repo = FocentraRepository(context, db, prefs)
        val manager = FocusSessionManager(repo)

        try {
            val subId = repo.addSubject("Physics", 0xFF36D978, 6, 3, "science")
            val chId = repo.addChapter(subId, "Optics", difficulty = 2, estMinutes = 90)
            val taskId = repo.addTask(
                StudyTaskEntity(
                    title = "Lens Formula Derivations",
                    subjectId = subId,
                    subjectName = "Physics",
                    chapterId = chId,
                    estimatedMinutes = 45
                )
            )

            val started = manager.startSession(
                mode = "COUNTDOWN",
                blockingMode = "NORMAL",
                subjectId = subId,
                subjectName = "Physics",
                chapterId = chId,
                chapterName = "Optics",
                taskId = taskId,
                taskTitle = "Lens Formula Derivations",
                durationMinutes = 45
            )
            assertEquals(subId, started.subjectId)
            assertEquals("Physics", started.subjectName)
            assertEquals(chId, started.chapterId)
            assertEquals("Optics", started.chapterName)
            assertEquals(taskId, started.taskId)
            assertEquals("Lens Formula Derivations", started.taskTitle)

            // Simulate 30m completed focus session recorded directly
            repo.recordFocusSession(
                FocusSessionEntity(
                    subjectId = subId,
                    subjectName = "Physics",
                    chapterId = chId,
                    chapterName = "Optics",
                    taskId = taskId,
                    taskTitle = "Lens Formula Derivations",
                    actualDurationSeconds = 1800,
                    startedAtMillis = System.currentTimeMillis() - 1_800_000L,
                    endedAtMillis = System.currentTimeMillis(),
                    completed = true
                )
            )

            // Credited ONCE (30m, NOT 60m) to linked chapter even though both taskId and chapterId are set
            assertEquals(30, db.chapterDao().getById(chId)!!.actualMinutes)
            assertEquals(30, db.studyTaskDao().getById(taskId)!!.actualMinutes)
            val persisted = prefs.persistedTimerState.first()
            assertEquals("Optics", persisted.chapterName)
        } finally {
            db.close()
        }
    }

    @Test
    fun `migration 3 to 4 preserves existing schedule blocks and focus sessions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_3_4_test.db"
        context.deleteDatabase(dbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `schedule_blocks` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `subjectId` INTEGER,
                            `subjectName` TEXT NOT NULL,
                            `dayOfWeek` INTEGER NOT NULL,
                            `startHour` INTEGER NOT NULL,
                            `startMinute` INTEGER NOT NULL,
                            `durationMinutes` INTEGER NOT NULL,
                            `slotType` TEXT NOT NULL,
                            `lastCompletedDayKey` TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `focus_sessions` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `subjectId` INTEGER,
                            `subjectName` TEXT NOT NULL,
                            `taskId` INTEGER,
                            `taskTitle` TEXT NOT NULL,
                            `mode` TEXT NOT NULL,
                            `blockingMode` TEXT NOT NULL,
                            `targetDurationSeconds` INTEGER NOT NULL,
                            `actualDurationSeconds` INTEGER NOT NULL,
                            `startedAtMillis` INTEGER NOT NULL,
                            `endedAtMillis` INTEGER NOT NULL,
                            `dayKey` TEXT NOT NULL,
                            `completed` INTEGER NOT NULL,
                            `exitedEarly` INTEGER NOT NULL,
                            `reflectionCompletedTarget` INTEGER,
                            `reflectionFocusRating` INTEGER,
                            `reflectionNote` TEXT NOT NULL,
                            `xpEarned` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO schedule_blocks VALUES (1, 'Morning Math', 1, 'Maths', 0, 7, 0, 45, 'MORNING', '2026-12-20')")
                    db.execSQL("INSERT INTO schedule_blocks VALUES (2, 'Wed Physics', 2, 'Physics', 3, 18, 0, 60, 'EVENING', '')")
                    db.execSQL("INSERT INTO focus_sessions VALUES (1, 1, 'Maths', null, '', 'COUNTDOWN', 'NORMAL', 2700, 2700, 1000, 2000, '2026-12-20', 1, 0, null, null, '', 45)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqlDb = helper.writableDatabase
        FocentraDatabase.MIGRATION_3_4.migrate(sqlDb)

        sqlDb.query("SELECT id, title, repeatRule, repeatDaysMask, completedDayKeys, priority, sessionKind FROM schedule_blocks ORDER BY id").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Morning Math", c.getString(1))
            assertEquals("DAILY", c.getString(2))
            assertEquals(127, c.getInt(3))
            assertEquals("2026-12-20", c.getString(4))
            assertEquals("MEDIUM", c.getString(5))
            assertEquals("STUDY", c.getString(6))

            assertTrue(c.moveToNext())
            assertEquals("Wed Physics", c.getString(1))
            assertEquals("WEEKLY", c.getString(2))
            assertEquals(1 shl 2, c.getInt(3))
            assertEquals("", c.getString(4))
        }

        sqlDb.query("SELECT id, subjectName, chapterName, actualDurationSeconds FROM focus_sessions WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Maths", c.getString(1))
            assertEquals("", c.getString(2))
            assertEquals(2700, c.getInt(3))
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `missed session flag marks past uncompleted session without failing future sessions`() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 21, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMillis = cal.timeInMillis
        val today = PlannerEngine.todayKey(nowMillis)
        val yesterday = PlannerEngine.shiftDateKey(today, -1)

        val blocks = listOf(
            ScheduleBlockEntity(id = 1L, title = "Past Morning", scheduledDateKey = today, repeatRule = "DAILY", startHour = 9, startMinute = 0, durationMinutes = 45),
            ScheduleBlockEntity(id = 2L, title = "Active Now", scheduledDateKey = today, repeatRule = "DAILY", startHour = 14, startMinute = 45, durationMinutes = 45),
            ScheduleBlockEntity(id = 3L, title = "Later Today", scheduledDateKey = today, repeatRule = "DAILY", startHour = 18, startMinute = 0, durationMinutes = 45)
        )

        val todayOcc = PlannerEngine.occurrencesForDate(blocks, today, nowMillis)
        assertTrue(todayOcc.first { it.block.id == 1L }.isMissed)
        assertTrue(todayOcc.first { it.block.id == 2L }.isInProgress)
        assertFalse(todayOcc.first { it.block.id == 3L }.isMissed)

        val missed = PlannerEngine.missedRecoveryQueue(blocks, lookbackDays = 2, nowMillis = nowMillis)
        assertNotNull(missed.find { it.block.id == 1L && it.dateKey == today })
        assertTrue(missed.none { it.dateKey == yesterday }) // scheduledDateKey starts today
    }
}
