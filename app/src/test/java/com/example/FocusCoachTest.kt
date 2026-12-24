package com.example

import com.example.data.local.ChapterEntity
import com.example.data.local.DistractionLogEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.UserPreferences
import com.example.domain.CoachActionType
import com.example.domain.CoachMessage
import com.example.domain.FocusCoachEngine
import com.example.domain.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FocusCoachTest {

    private val defaultPrefs = UserPreferences(
        dailyGoalMinutes = 180,
        weeklyGoalMinutes = 900,
        preferredSessionMinutes = 35,
        shortBreakMinutes = 5,
        preferredStudyWindow = "Evening"
    )

    @Test
    fun parseAndBreakdownGoal_twoMathChaptersCreatesTenManageableSteps() {
        val plan = FocusCoachEngine.parseAndBreakdownGoal(
            goalText = "Complete two Mathematics chapters",
            subjects = listOf(SubjectEntity(id = 1L, name = "Mathematics", priority = 3)),
            chapters = emptyList(),
            prefs = defaultPrefs
        )

        assertEquals("Mathematics", plan.detectedSubject)
        assertEquals(2, plan.detectedCount)
        assertEquals(10, plan.steps.size)
        val phases = plan.steps.map { it.phase }.toSet()
        assertEquals(setOf("CONCEPTS", "NOTES", "EXAMPLES", "PRACTICE", "REVISION"), phases)
        assertTrue(plan.steps.any { it.title.contains("Understand concepts", ignoreCase = true) })
        assertTrue(plan.steps.any { it.title.contains("Read notes", ignoreCase = true) })
        assertTrue(plan.steps.any { it.title.contains("Solve examples", ignoreCase = true) })
        assertTrue(plan.steps.any { it.title.contains("Practice questions", ignoreCase = true) })
        assertTrue(plan.steps.any { it.title.contains("Revise important points", ignoreCase = true) })
    }

    @Test
    fun respondToPromptRich_coversPrivacyBoundaryHonestly() {
        val reply = FocusCoachEngine.respondToPromptRich(
            userQuery = "Can you watch me with my camera and predict my score?",
            subjects = emptyList(),
            chapters = emptyList(),
            tasks = emptyList(),
            sessions = emptyList(),
            schedule = emptyList(),
            distractions = emptyList(),
            exams = emptyList(),
            prefs = defaultPrefs
        )
        assertEquals("PRIVACY", reply.category)
        assertTrue(reply.text.contains("cannot", ignoreCase = true))
    }

    @Test
    fun respondToPromptRich_prioritizesPendingTasksAndProvidesActions() {
        val tasks = listOf(
            StudyTaskEntity(id = 1L, title = "Low reading", subjectName = "English", priority = "LOW", estimatedMinutes = 20, status = "NOT_STARTED"),
            StudyTaskEntity(id = 2L, title = "Solve Electrostatics numericals", subjectName = "Physics", priority = "HIGH", estimatedMinutes = 45, status = "NOT_STARTED")
        )
        val reply = FocusCoachEngine.respondToPromptRich(
            userQuery = "What pending tasks should I prioritize?",
            subjects = emptyList(),
            chapters = emptyList(),
            tasks = tasks,
            sessions = emptyList(),
            schedule = emptyList(),
            distractions = emptyList(),
            exams = emptyList(),
            prefs = defaultPrefs
        )
        assertEquals("TASKS", reply.category)
        assertTrue(reply.text.indexOf("Solve Electrostatics numericals") < reply.text.indexOf("Low reading"))
        assertTrue(CoachActionType.OPEN_SUBJECTS in reply.quickActions)
    }

    @Test
    fun buildProductivityInsights_zeroDataNeverFabricatesMetrics() {
        val report = FocusCoachEngine.buildProductivityInsights(
            subjects = emptyList(),
            chapters = emptyList(),
            tasks = emptyList(),
            sessions = emptyList(),
            schedule = emptyList(),
            distractions = emptyList(),
            prefs = defaultPrefs
        )
        assertEquals(0, report.completedSessionsWeek)
        assertEquals(0, report.actualMinutesWeek)
        assertNull(report.planAdherencePercent)
        assertTrue(report.subjectMinutesWeek.isEmpty())
        assertEquals(0, report.distractionCountWeek)
        assertTrue(report.recommendations.isNotEmpty())
    }

    @Test
    fun buildProductivityInsights_computesRealPlannedVsActualSubjectsAndDistractions() {
        val now = System.currentTimeMillis()
        val todayKey = TimeUtils.dayKeyForMillis(now)
        val sessions = listOf(
            FocusSessionEntity(
                id = 1L,
                subjectName = "Mathematics",
                targetDurationSeconds = 3600,
                actualDurationSeconds = 3000,
                startedAtMillis = now - 4_000_000L,
                endedAtMillis = now - 1_000_000L,
                dayKey = todayKey,
                completed = true
            ),
            FocusSessionEntity(
                id = 2L,
                subjectName = "Physics",
                targetDurationSeconds = 1800,
                actualDurationSeconds = 1800,
                startedAtMillis = now - 8_000_000L,
                endedAtMillis = now - 6_200_000L,
                dayKey = todayKey,
                completed = true
            )
        )
        val distractions = listOf(
            DistractionLogEntity(id = 1L, reason = "SOCIAL_MEDIA", note = "", timestampMillis = now, hourOfDay = 19, dayKey = todayKey),
            DistractionLogEntity(id = 2L, reason = "SOCIAL_MEDIA", note = "", timestampMillis = now, hourOfDay = 20, dayKey = todayKey)
        )
        val report = FocusCoachEngine.buildProductivityInsights(
            subjects = listOf(SubjectEntity(id = 1L, name = "Mathematics")),
            chapters = listOf(ChapterEntity(id = 1L, subjectId = 1L, name = "Quadratics", status = "LEARNING", completionPercent = 40)),
            tasks = listOf(StudyTaskEntity(id = 1L, title = "Practice sheet", status = "NOT_STARTED")),
            sessions = sessions,
            schedule = listOf(
                ScheduleBlockEntity(
                    id = 1L,
                    title = "Morning slot",
                    dayOfWeek = 0,
                    startHour = 0,
                    startMinute = 0,
                    durationMinutes = 30
                )
            ),
            distractions = distractions,
            prefs = defaultPrefs,
            nowMillis = now
        )

        assertEquals(2, report.completedSessionsWeek)
        assertEquals(80, report.actualMinutesWeek)
        assertEquals(90, report.plannedMinutesWeek)
        assertEquals(89, report.planAdherencePercent)
        assertEquals("Mathematics", report.subjectMinutesWeek.first().first)
        assertEquals(2, report.distractionCountWeek)
        assertEquals("Social media", report.topDistractionReason)
        assertEquals("evening", report.peakDistractionWindow)
    }

    @Test
    fun respondToPromptRich_inlineBreakdownAndMissedSessionRecoveryAreSupportive() {
        val breakdown = FocusCoachEngine.respondToPromptRich(
            userQuery = "Complete two Physics chapters",
            subjects = emptyList(),
            chapters = emptyList(),
            tasks = emptyList(),
            sessions = emptyList(),
            schedule = emptyList(),
            distractions = emptyList(),
            exams = emptyList(),
            prefs = defaultPrefs
        )
        assertEquals("BREAKDOWN", breakdown.category)
        assertTrue(CoachActionType.OPEN_BREAKDOWN in breakdown.quickActions)

        val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 15) }
        val recovery = FocusCoachEngine.respondToPromptRich(
            userQuery = "I missed my session and feel behind, help me recover",
            subjects = emptyList(),
            chapters = emptyList(),
            tasks = emptyList(),
            sessions = emptyList(),
            schedule = listOf(
                ScheduleBlockEntity(id = 1L, title = "Morning Math", dayOfWeek = 0, startHour = 6, startMinute = 0, durationMinutes = 45)
            ),
            distractions = emptyList(),
            exams = emptyList(),
            prefs = defaultPrefs,
            nowMillis = cal.timeInMillis
        )
        assertEquals("RECOVERY", recovery.category)
        assertTrue(recovery.text.contains("no guilt", ignoreCase = true))
    }

    @Test
    fun serializeAndDeserializeHistory_preservesMessagesAndQuickActions() {
        val original = listOf(
            CoachMessage(10L, true, "How is my schedule?", 1000L, "GENERAL", emptyList()),
            CoachMessage(11L, false, "All clear today!", 2000L, "SCHEDULE", listOf(CoachActionType.OPEN_PLANNER, CoachActionType.START_FOCUS))
        )
        val json = FocusCoachEngine.serializeHistory(original)
        val restored = FocusCoachEngine.deserializeHistory(json)
        assertEquals(original, restored)
    }
}
