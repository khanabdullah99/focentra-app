package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlockingScheduleEntity
import com.example.data.local.ChapterEntity
import com.example.data.local.ExamProfileEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocentraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.repository.FocentraRepository
import com.example.domain.ExamPrepEngine
import com.example.domain.ExamPrepStage
import com.example.domain.PlannerEngine
import com.example.domain.TimeUtils
import com.example.services.ReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReleaseReadinessTest {

    @Test
    fun migration6To7_preservesExamProfilesAndAddsPrepTargetDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_6_7_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(6) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exam_profiles` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `boardOrType` TEXT NOT NULL,
                        `examDateMillis` INTEGER NOT NULL,
                        `targetHoursTotal` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT INTO exam_profiles (id, name, boardOrType, examDateMillis, targetHoursTotal, notes) " +
                        "VALUES (1, 'Board Physics', 'CBSE', 1800000000000, 120, 'Focus on Optics')"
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
        FocentraDatabase.MIGRATION_6_7.migrate(rawDb)

        rawDb.query(
            "SELECT name, boardOrType, targetHoursTotal, notes, subjectsCsv, revisionTargetCount, practiceTargetCount " +
                "FROM exam_profiles WHERE id = 1"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Board Physics", cursor.getString(0))
            assertEquals("CBSE", cursor.getString(1))
            assertEquals(120, cursor.getInt(2))
            assertEquals("Focus on Optics", cursor.getString(3))
            assertEquals("", cursor.getString(4))
            assertEquals(5, cursor.getInt(5))
            assertEquals(10, cursor.getInt(6))
        }
        rawDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun preferencesRepository_preservesCustomCategoriesAndNewNotificationPrefs() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = PreferencesRepository(context)
        prefsRepo.clearAllPreferences()

        prefsRepo.updatePreferences {
            it.copy(
                nickname = "Aarav",
                customStudyCategoriesCsv = "Olympiad,Robotics",
                preferredSessionMinutes = 50,
                shortBreakMinutes = 10,
                longBreakMinutes = 20,
                pomodoroAutoTransition = false,
                preferredStudyWindow = "Morning",
                languageCode = "hi",
                darkModeEnabled = false,
                scheduleReminderLeadMinutes = 15,
                goalReminderHour = 20,
                completionRemindersEnabled = false,
                examReminderHour = 8,
                weeklySummaryRemindersEnabled = false
            )
        }

        // Unrelated edit must NOT wipe customStudyCategoriesCsv or notification prefs
        prefsRepo.updatePreferences { it.copy(hapticsEnabled = false) }

        val loaded = prefsRepo.userPreferences.first()
        assertEquals("Aarav", loaded.nickname)
        assertEquals("Olympiad,Robotics", loaded.customStudyCategoriesCsv)
        assertEquals(50, loaded.preferredSessionMinutes)
        assertEquals(10, loaded.shortBreakMinutes)
        assertEquals(20, loaded.longBreakMinutes)
        assertEquals(false, loaded.pomodoroAutoTransition)
        assertEquals("Morning", loaded.preferredStudyWindow)
        assertEquals("hi", loaded.languageCode)
        assertEquals(false, loaded.darkModeEnabled)
        assertEquals(false, loaded.hapticsEnabled)
        assertEquals(15, loaded.scheduleReminderLeadMinutes)
        assertEquals(20, loaded.goalReminderHour)
        assertEquals(false, loaded.completionRemindersEnabled)
        assertEquals(8, loaded.examReminderHour)
        assertEquals(false, loaded.weeklySummaryRemindersEnabled)
    }

    @Test
    fun reminderScheduler_computesFutureTriggersAndRespectsLeadTime() {
        val baseCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 11, 16, 0, 0) // Monday 16:00
            set(Calendar.MILLISECOND, 0)
        }
        val now = baseCal.timeInMillis

        val dailyAt19 = ReminderScheduler.nextDailyHourTrigger(19, now)
        val dailyCal = Calendar.getInstance().apply { timeInMillis = dailyAt19 }
        assertEquals(19, dailyCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(Calendar.MAY, dailyCal.get(Calendar.MONTH))
        assertEquals(11, dailyCal.get(Calendar.DAY_OF_MONTH))

        val dailyAt9 = ReminderScheduler.nextDailyHourTrigger(9, now)
        val nextDayCal = Calendar.getInstance().apply { timeInMillis = dailyAt9 }
        assertEquals(9, nextDayCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(12, nextDayCal.get(Calendar.DAY_OF_MONTH))

        val weekly = ReminderScheduler.nextWeeklySummaryTrigger(now)
        val weeklyCal = Calendar.getInstance().apply { timeInMillis = weekly }
        assertTrue(weekly > now)
        assertEquals(Calendar.SUNDAY, weeklyCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(20, weeklyCal.get(Calendar.HOUR_OF_DAY))

        val block = ScheduleBlockEntity(
            id = 1L,
            title = "Mechanics Revision",
            scheduledDateKey = PlannerEngine.todayKey(now),
            startHour = 17,
            startMinute = 0,
            durationMinutes = 60,
            repeatRule = "ONCE"
        )
        val trigger5 = ReminderScheduler.findNextScheduleBlockTrigger(listOf(block), now, leadMinutes = 5)
        val trigger15 = ReminderScheduler.findNextScheduleBlockTrigger(listOf(block), now, leadMinutes = 15)
        assertNotNull(trigger5)
        assertNotNull(trigger15)
        assertEquals(TimeUnit.MINUTES.toMillis(10), trigger5!!.first - trigger15!!.first)

        val pausedSchedule = BlockingScheduleEntity(
            id = 1L,
            title = "Paused Block",
            startHour = 16,
            startMinute = 30,
            endHour = 18,
            endMinute = 0,
            isEnabled = true,
            temporarilyPaused = true
        )
        val activeSchedule = pausedSchedule.copy(id = 2L, title = "Evening Focus", temporarilyPaused = false)
        val blockTrigger = ReminderScheduler.findNextBlockingScheduleTrigger(
            listOf(pausedSchedule, activeSchedule),
            now
        )
        assertNotNull(blockTrigger)
        assertEquals("Evening Focus", blockTrigger!!.second)
    }

    @Test
    fun examPrepEngine_aggregatesAllSevenStagesSyllabusRevisionAndCountdowns() {
        val now = 1_700_000_000_000L
        val subjects = listOf(
            SubjectEntity(id = 1L, name = "Physics", priority = 3),
            SubjectEntity(id = 2L, name = "History", priority = 1)
        )
        val chapters = listOf(
            ChapterEntity(id = 10L, subjectId = 1L, name = "Optics", status = "MASTERED", completionPercent = 100, priority = 3),
            ChapterEntity(id = 11L, subjectId = 1L, name = "Waves", status = "REVISED", completionPercent = 60, priority = 2),
            ChapterEntity(id = 12L, subjectId = 1L, name = "Atoms", status = "NOT_STARTED", completionPercent = 0, priority = 3),
            ChapterEntity(id = 20L, subjectId = 2L, name = "Modern Era", status = "NOT_STARTED", completionPercent = 0, priority = 1)
        )
        val tasks = listOf(
            StudyTaskEntity(id = 1L, title = "Read Optics Concepts", subjectId = 1L, subjectName = "Physics", category = "LEARN_CONCEPTS", status = "COMPLETED"),
            StudyTaskEntity(id = 2L, title = "Revise Waves Notes", subjectId = 1L, subjectName = "Physics", category = "REVISION", status = "COMPLETED"),
            StudyTaskEntity(id = 3L, title = "Solve NCERT Qs", subjectId = 1L, subjectName = "Physics", category = "TEXTBOOK_QS", status = "COMPLETED"),
            StudyTaskEntity(id = 4L, title = "Case Study Qs", subjectId = 1L, subjectName = "Physics", category = "COMPETENCY_QS", status = "NOT_STARTED"),
            StudyTaskEntity(id = 5L, title = "2024 Physics PYQ", subjectId = 1L, subjectName = "Physics", category = "PYQ", status = "COMPLETED"),
            StudyTaskEntity(id = 6L, title = "CBSE Sample Paper 1", subjectId = 1L, subjectName = "Physics", category = "SAMPLE_PAPER", status = "NOT_STARTED"),
            StudyTaskEntity(id = 7L, title = "Full Mock 1", subjectId = 1L, subjectName = "Physics", category = "MOCK_TEST", status = "COMPLETED"),
            StudyTaskEntity(id = 8L, title = "History Essay", subjectId = 2L, subjectName = "History", category = "PYQ", status = "NOT_STARTED")
        )
        val physicsExam = ExamProfileEntity(
            id = 100L,
            name = "Physics Final",
            boardOrType = "CBSE",
            examDateMillis = now + TimeUnit.DAYS.toMillis(10),
            targetHoursTotal = 90,
            subjectsCsv = "Physics",
            revisionTargetCount = 4,
            practiceTargetCount = 6
        )

        val snapshot = ExamPrepEngine.computeExamPrepSnapshot(
            exams = listOf(physicsExam),
            subjects = subjects,
            chapters = chapters,
            tasks = tasks,
            selectedExamId = 100L,
            nowMillis = now
        )

        assertEquals(3, snapshot.totalChapters)
        assertEquals(1, snapshot.masteredChapters)
        assertEquals(2, snapshot.revisedOrAboveChapters)
        assertEquals(53, snapshot.avgCompletionPercent) // (100+60+0)/3
        assertEquals(2, snapshot.pendingChapters.size)
        assertEquals("Atoms", snapshot.pendingChapters.first().name) // highest priority pending first
        assertEquals(11L, snapshot.nextExamDaysLeft)

        val stageMap = snapshot.stageProgress.associateBy { it.stage }
        assertEquals(7, stageMap.size)
        assertEquals(1, stageMap[ExamPrepStage.CONCEPTS]!!.completedCount)
        assertEquals(1, stageMap[ExamPrepStage.NOTES]!!.completedCount)
        assertEquals(1, stageMap[ExamPrepStage.TEXTBOOK]!!.completedCount)
        assertEquals(0, stageMap[ExamPrepStage.COMPETENCY]!!.completedCount)
        assertEquals(1, stageMap[ExamPrepStage.PYQ]!!.completedCount)
        assertEquals(1, stageMap[ExamPrepStage.PYQ]!!.totalCount) // History PYQ excluded by exam scope
        assertEquals(0, stageMap[ExamPrepStage.SAMPLE_PAPER]!!.completedCount)
        assertEquals(1, stageMap[ExamPrepStage.MOCK_TEST]!!.completedCount)

        val summary = snapshot.examSummaries.single()
        assertEquals(3, summary.practiceDoneCount) // TEXTBOOK + PYQ + MOCK_TEST completed
        assertEquals(6, summary.practiceTargetCount)
        assertEquals(2, summary.revisedChaptersCount)
        assertEquals(4, summary.revisionTargetCount)
    }

    @Test
    fun endToEndRoomWorkflow_persistsExportsAndClearsHistorySafely() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FocentraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = PreferencesRepository(context)
        prefs.clearAllPreferences()
        val repo = FocentraRepository(context, db, prefs)

        try {
            val subjectId = repo.addSubject("Mathematics", 0xFF37D66FL, 6, 3, "calculate")
            repo.addChapter(subjectId, "Calculus", difficulty = 2, estMinutes = 90)
            repo.addTask(StudyTaskEntity(title = "Solve Integrals PYQ", subjectId = subjectId, subjectName = "Mathematics", category = "PYQ", status = "COMPLETED"))
            repo.addExam(
                ExamProfileEntity(
                    name = "JEE Main",
                    boardOrType = "JEE",
                    examDateMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(30),
                    targetHoursTotal = 150,
                    subjectsCsv = "Mathematics",
                    revisionTargetCount = 8,
                    practiceTargetCount = 20,
                    notes = "Timed mocks"
                )
            )
            db.focusSessionDao().insert(
                FocusSessionEntity(
                    subjectId = subjectId,
                    subjectName = "Mathematics",
                    mode = "POMODORO",
                    targetDurationSeconds = 1500,
                    actualDurationSeconds = 1500,
                    dayKey = TimeUtils.todayKey(),
                    completed = true,
                    xpEarned = 35
                )
            )
            prefs.addXp(35)
            repo.recomputeAchievements()

            val exportJson = JSONObject(repo.exportLocalDataAsJson())
            assertEquals(7, exportJson.getInt("schemaVersion"))
            assertEquals(1, exportJson.getJSONArray("subjects").length())
            assertEquals(1, exportJson.getJSONArray("chapters").length())
            assertEquals(1, exportJson.getJSONArray("tasks").length())
            assertEquals(1, exportJson.getJSONArray("sessions").length())
            val examJson = exportJson.getJSONArray("exams").getJSONObject(0)
            assertEquals("JEE Main", examJson.getString("name"))
            assertEquals("Mathematics", examJson.getString("subjectsCsv"))
            assertEquals(8, examJson.getInt("revisionTargetCount"))
            assertEquals(20, examJson.getInt("practiceTargetCount"))

            repo.clearStudyHistoryOnly()
            assertEquals(0, db.focusSessionDao().getAllOnce().size)
            assertEquals(0, prefs.userPreferences.first().totalXp)
            assertEquals(1, db.subjectDao().getAllOnce().size)
            assertEquals(1, db.studyTaskDao().getAllOnce().size)
            assertEquals(1, db.examProfileDao().getAllOnce().size)
        } finally {
            db.close()
        }
    }
}
