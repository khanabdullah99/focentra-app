package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChapterEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocentraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import com.example.data.repository.FocentraRepository
import com.example.domain.StudyProgressCalculator
import com.example.domain.TimeUtils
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
class StudyManagementTest {

    @Test
    fun `subject progress accurately counts chapters sessions and tasks without double counting`() {
        val now = System.currentTimeMillis()
        val weekStart = StudyProgressCalculator.startOfWeekMillis(now)
        val todayStart = StudyProgressCalculator.startOfDayMillis(now)
        val subject = SubjectEntity(id = 1L, name = "Physics", colorHex = 0xFF36D978, targetHoursPerWeek = 5, priority = 3, iconKey = "science")

        val chapters = listOf(
            ChapterEntity(id = 1L, subjectId = 1L, name = "Kinematics", status = "MASTERED", completionPercent = 100),
            ChapterEntity(id = 2L, subjectId = 1L, name = "Laws of Motion", status = "REVISED", completionPercent = 60),
            ChapterEntity(id = 3L, subjectId = 1L, name = "Work & Energy", status = "NOT_STARTED", completionPercent = 0),
            ChapterEntity(id = 4L, subjectId = 2L, name = "Other Subject Chapter", status = "MASTERED", completionPercent = 100)
        )

        val tasks = listOf(
            StudyTaskEntity(id = 10L, title = "Solve HC Verma", subjectId = 1L, subjectName = "Physics", status = "COMPLETED"),
            StudyTaskEntity(id = 11L, title = "Derivations", subjectId = 1L, subjectName = "Physics", status = "IN_PROGRESS", deadlineMillis = todayStart - 86_400_000L),
            StudyTaskEntity(id = 12L, title = "Mock Test", subjectId = 1L, subjectName = "Physics", status = "RESCHEDULED", deadlineMillis = todayStart + 86_400_000L),
            StudyTaskEntity(id = 13L, title = "Revision Sheet", subjectId = 1L, subjectName = "Physics", status = "NOT_STARTED"),
            // Duplicate ID should never double-count
            StudyTaskEntity(id = 13L, title = "Revision Sheet", subjectId = 1L, subjectName = "Physics", status = "NOT_STARTED")
        )

        val sessions = listOf(
            FocusSessionEntity(id = 1L, subjectId = 1L, subjectName = "Physics", actualDurationSeconds = 3600, startedAtMillis = weekStart + 1000L),
            // Duplicate session id should be deduplicated
            FocusSessionEntity(id = 1L, subjectId = 1L, subjectName = "Physics", actualDurationSeconds = 3600, startedAtMillis = weekStart + 1000L),
            // Older session (still matched all-time)
            FocusSessionEntity(id = 2L, subjectId = 1L, subjectName = "Physics", actualDurationSeconds = 1800, startedAtMillis = weekStart - 20L * 86_400_000L),
            // Unrelated subject
            FocusSessionEntity(id = 3L, subjectId = 2L, subjectName = "Maths", actualDurationSeconds = 7200, startedAtMillis = weekStart + 2000L)
        )

        val summary = StudyProgressCalculator.computeSubjectProgress(subject, chapters, tasks, sessions, now)
        assertEquals(3, summary.totalChapters)
        assertEquals(1, summary.completedChapters)
        assertEquals(2, summary.remainingChapters)
        assertEquals(53, summary.avgChapterCompletionPercent) // (100+60+0)/3 = 53
        assertEquals(5400, summary.totalStudySecondsAllTime) // 3600 + 1800
        assertEquals(3600, summary.weeklyStudySeconds)
        assertEquals(20, summary.weeklyGoalPercent) // 1h / 5h = 20%
        assertEquals(1, summary.completedTasksCount)
        assertEquals(3, summary.pendingTasksCount)
        assertEquals(1, summary.overdueTasksCount)
    }

    @Test
    fun `goals snapshot computes daily weekly monthly session and chapter rollups accurately`() {
        val now = System.currentTimeMillis()
        val todayKey = TimeUtils.dayKeyForMillis(now)
        val weekStart = StudyProgressCalculator.startOfWeekMillis(now)
        val monthStart = StudyProgressCalculator.startOfMonthMillis(now)

        val prefs = UserPreferences(
            dailyGoalMinutes = 120,
            weeklyGoalMinutes = 600,
            monthlyGoalMinutes = 2400,
            dailySessionGoal = 3,
            weeklyChapterGoal = 2
        )

        val sessions = listOf(
            FocusSessionEntity(id = 1L, actualDurationSeconds = 1800, dayKey = todayKey, startedAtMillis = now),
            FocusSessionEntity(id = 2L, actualDurationSeconds = 1800, dayKey = todayKey, startedAtMillis = now - 1000L),
            // Short abandoned 30s session shouldn't count toward valid daily session count
            FocusSessionEntity(id = 3L, actualDurationSeconds = 30, dayKey = todayKey, startedAtMillis = now - 2000L),
            // Duplicate session id shouldn't double-count
            FocusSessionEntity(id = 1L, actualDurationSeconds = 1800, dayKey = todayKey, startedAtMillis = now),
            // Earlier in week
            FocusSessionEntity(id = 4L, actualDurationSeconds = 3600, dayKey = "old-day", startedAtMillis = weekStart + 5000L),
            // Earlier in month
            FocusSessionEntity(id = 5L, actualDurationSeconds = 7200, dayKey = "month-day", startedAtMillis = monthStart + 5000L)
        )

        val chapters = listOf(
            ChapterEntity(id = 1L, subjectId = 1L, name = "A", status = "MASTERED", completionPercent = 100, completedAtMillis = weekStart + 1000L),
            // Duplicate chapter ID must not double-count weekly chapter goal
            ChapterEntity(id = 1L, subjectId = 1L, name = "A", status = "MASTERED", completionPercent = 100, completedAtMillis = weekStart + 1000L),
            ChapterEntity(id = 2L, subjectId = 1L, name = "B", status = "MASTERED", completionPercent = 100, completedAtMillis = weekStart - 10L * 86_400_000L),
            ChapterEntity(id = 3L, subjectId = 1L, name = "C", status = "LEARNING", completionPercent = 40, completedAtMillis = null)
        )

        val snap = StudyProgressCalculator.computeGoalsSnapshot(chapters, sessions, prefs, now)
        assertEquals(60, snap.dailyMinutesDone) // 1800 + 1800 + 30 = 3630s -> 60m
        assertEquals(0.5f, snap.dailyProgress, 0.001f)
        assertEquals(2, snap.todayCompletedSessions) // excludes 30s session & duplicate id
        assertEquals(1, snap.chaptersCompletedThisWeek)
        assertEquals(2, snap.totalMasteredChapters)
        assertEquals(3, snap.totalChapters)
        assertTrue(snap.weeklyMinutesDone >= 60)
        assertTrue(snap.monthlyMinutesDone >= 120)
    }

    @Test
    fun `filter and sort tasks prioritizes overdue high priority and pushes completed last`() {
        val now = System.currentTimeMillis()
        val todayStart = StudyProgressCalculator.startOfDayMillis(now)

        val tasks = listOf(
            StudyTaskEntity(id = 1L, title = "Done Math", subjectId = 1L, subjectName = "Maths", priority = "HIGH", status = "COMPLETED", deadlineMillis = todayStart - 86_400_000L),
            StudyTaskEntity(id = 2L, title = "Future Low", subjectId = 1L, subjectName = "Maths", priority = "LOW", status = "NOT_STARTED", deadlineMillis = todayStart + 172_800_000L),
            StudyTaskEntity(id = 3L, title = "Overdue Med", subjectId = 1L, subjectName = "Maths", priority = "MEDIUM", status = "IN_PROGRESS", deadlineMillis = todayStart - 86_400_000L),
            StudyTaskEntity(id = 4L, title = "Overdue High", subjectId = 2L, subjectName = "Physics", priority = "HIGH", status = "RESCHEDULED", deadlineMillis = todayStart - 86_400_000L)
        )

        val sortedAll = StudyProgressCalculator.filterAndSortTasks(tasks, query = "", statusFilter = "ALL", nowMillis = now)
        assertEquals(listOf(4L, 3L, 2L, 1L), sortedAll.map { it.id })

        val pendingOnly = StudyProgressCalculator.filterAndSortTasks(tasks, query = "", statusFilter = "PENDING", nowMillis = now)
        assertEquals(listOf(4L, 3L, 2L), pendingOnly.map { it.id })

        val searchPhys = StudyProgressCalculator.filterAndSortTasks(tasks, query = "phys", statusFilter = "ALL", nowMillis = now)
        assertEquals(listOf(4L), searchPhys.map { it.id })

        val bySubject = StudyProgressCalculator.filterAndSortTasks(tasks, query = "", statusFilter = "ALL", subjectIdFilter = 1L, priorityFilter = "MEDIUM", nowMillis = now)
        assertEquals(listOf(3L), bySubject.map { it.id })
    }

    @Test
    fun `completion percent and status helpers stay synchronized`() {
        assertEquals(100, StudyProgressCalculator.defaultCompletionForStatus("MASTERED"))
        assertEquals(80, StudyProgressCalculator.defaultCompletionForStatus("PRACTICED"))
        assertEquals(60, StudyProgressCalculator.defaultCompletionForStatus("REVISED"))
        assertEquals(30, StudyProgressCalculator.defaultCompletionForStatus("LEARNING"))
        assertEquals(0, StudyProgressCalculator.defaultCompletionForStatus("NOT_STARTED"))

        assertEquals("MASTERED", StudyProgressCalculator.statusForCompletion(100, "LEARNING"))
        assertEquals("NOT_STARTED", StudyProgressCalculator.statusForCompletion(0, "REVISED"))
        assertEquals("LEARNING", StudyProgressCalculator.statusForCompletion(45, "NOT_STARTED"))
        assertEquals("REVISED", StudyProgressCalculator.statusForCompletion(70, "REVISED"))
        assertEquals("LEARNING", StudyProgressCalculator.statusForCompletion(85, "MASTERED"))
    }

    @Test
    fun `migration 2 to 3 preserves existing records and backfills chapter completionPercent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_2_3_test.db"
        context.deleteDatabase(dbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `subjects` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `colorHex` INTEGER NOT NULL,
                            `targetHoursPerWeek` INTEGER NOT NULL,
                            `priority` INTEGER NOT NULL,
                            `examWeightPercent` INTEGER NOT NULL,
                            `createdAtMillis` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `chapters` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `subjectId` INTEGER NOT NULL,
                            `name` TEXT NOT NULL,
                            `status` TEXT NOT NULL,
                            `difficulty` INTEGER NOT NULL,
                            `estimatedMinutes` INTEGER NOT NULL,
                            `lastRevisedMillis` INTEGER
                        )
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO subjects (id, name, colorHex, targetHoursPerWeek, priority, examWeightPercent, createdAtMillis) VALUES (1, 'Chemistry', 4281784696, 6, 3, 25, 1000)")
                    db.execSQL("INSERT INTO chapters (id, subjectId, name, status, difficulty, estimatedMinutes, lastRevisedMillis) VALUES (1, 1, 'Atomic Structure', 'MASTERED', 2, 90, 2000)")
                    db.execSQL("INSERT INTO chapters (id, subjectId, name, status, difficulty, estimatedMinutes, lastRevisedMillis) VALUES (2, 1, 'Thermodynamics', 'PRACTICED', 3, 120, 3000)")
                    db.execSQL("INSERT INTO chapters (id, subjectId, name, status, difficulty, estimatedMinutes, lastRevisedMillis) VALUES (3, 1, 'Equilibrium', 'REVISED', 2, 60, null)")
                    db.execSQL("INSERT INTO chapters (id, subjectId, name, status, difficulty, estimatedMinutes, lastRevisedMillis) VALUES (4, 1, 'Redox', 'LEARNING', 1, 45, null)")
                    db.execSQL("INSERT INTO chapters (id, subjectId, name, status, difficulty, estimatedMinutes, lastRevisedMillis) VALUES (5, 1, 'Electrochemistry', 'NOT_STARTED', 3, 100, null)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqlDb = helper.writableDatabase
        FocentraDatabase.MIGRATION_2_3.migrate(sqlDb)

        sqlDb.query("SELECT name, iconKey, targetHoursPerWeek FROM subjects WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Chemistry", c.getString(0))
            assertEquals("book", c.getString(1))
            assertEquals(6, c.getInt(2))
        }

        val expectedById = mapOf(1 to 100, 2 to 80, 3 to 60, 4 to 30, 5 to 0)
        sqlDb.query("SELECT id, completionPercent, priority, actualMinutes, notes FROM chapters ORDER BY id").use { c ->
            var count = 0
            while (c.moveToNext()) {
                val id = c.getInt(0)
                assertEquals(expectedById[id], c.getInt(1))
                assertEquals(2, c.getInt(2))
                assertEquals(0, c.getInt(3))
                assertEquals("", c.getString(4))
                count++
            }
            assertEquals(5, count)
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `repository prevents duplicate chapter completion timestamp and cascades subject rename`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FocentraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = FocentraRepository(context, db, PreferencesRepository(context))

        try {
            val subjectId = repo.addSubject("Maths", 0xFF36D978, 8, 3, "math")
            assertTrue(subjectId > 0L)

            val chapterId = repo.addChapter(subjectId, "Calculus", difficulty = 3, estMinutes = 120, priority = 3)
            val taskId = repo.addTask(
                StudyTaskEntity(
                    title = "Integration Practice",
                    subjectId = subjectId,
                    subjectName = "Maths",
                    chapterId = chapterId
                )
            )
            repo.addScheduleBlock(
                ScheduleBlockEntity(
                    title = "Morning Calculus",
                    subjectId = subjectId,
                    subjectName = "Maths",
                    dayOfWeek = 1,
                    startHour = 8,
                    startMinute = 0,
                    durationMinutes = 60
                )
            )

            // Mark chapter mastered once, save timestamp, then edit notes while still mastered
            val initialCh = db.chapterDao().getById(chapterId)!!
            repo.updateChapter(initialCh.copy(status = "MASTERED", completionPercent = 100))
            val firstCompletedAt = db.chapterDao().getById(chapterId)!!.completedAtMillis
            assertNotNull(firstCompletedAt)

            repo.updateChapter(db.chapterDao().getById(chapterId)!!.copy(notes = "Revised all formulas"))
            val afterNoteEdit = db.chapterDao().getById(chapterId)!!
            assertEquals(firstCompletedAt, afterNoteEdit.completedAtMillis)

            // Revert below complete clears completedAtMillis
            repo.updateChapter(afterNoteEdit.copy(status = "LEARNING", completionPercent = 50))
            assertNull(db.chapterDao().getById(chapterId)!!.completedAtMillis)

            // Rename subject propagates cleanly to linked task and schedule block
            val renamed = repo.updateSubject(db.subjectDao().getById(subjectId)!!.copy(name = "Mathematics"))
            assertTrue(renamed)
            assertEquals("Mathematics", db.studyTaskDao().getById(taskId)!!.subjectName)
            assertEquals("Mathematics", db.scheduleBlockDao().getAllOnce().first().subjectName)

            // Adding duplicate subject name returns existing ID, rejecting rename conflicts
            val physicsId = repo.addSubject("Physics", 0xFF60A5FA, 6, 2, "science")
            val conflictRename = repo.updateSubject(db.subjectDao().getById(physicsId)!!.copy(name = "Mathematics"))
            assertFalse(conflictRename)

            // Deleting subject unlinks tasks rather than losing task records
            repo.deleteSubject(db.subjectDao().getById(subjectId)!!)
            val unlinkedTask = db.studyTaskDao().getById(taskId)!!
            assertNull(unlinkedTask.subjectId)
            assertNull(unlinkedTask.chapterId)
        } finally {
            db.close()
        }
    }
}
