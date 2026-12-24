package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocentraDatabase
import com.example.data.local.PersistedTimerState
import com.example.domain.TimerCalculator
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
class FocusTimerReliabilityTest {

    @Test
    fun `countdown snapshot uses ceil rounding and clamps on expiration`() {
        val start = 1_000_000L
        val state = PersistedTimerState(
            isActive = true,
            isPaused = false,
            mode = "COUNTDOWN",
            targetDurationSeconds = 1500, // 25m
            startedAtMillis = start,
            targetEndAtMillis = start + 1_500_000L,
            lastResumedAtMillis = start
        )

        val atStart = TimerCalculator.computeSnapshot(state, start)
        assertEquals(1500, atStart.remainingSeconds)
        assertEquals(0, atStart.elapsedSeconds)
        assertFalse(atStart.isExpired)

        val halfSecondIn = TimerCalculator.computeSnapshot(state, start + 500L)
        assertEquals(1500, halfSecondIn.remainingSeconds) // stays 25:00 until full second ticks
        assertFalse(halfSecondIn.isExpired)

        val tenMinIn = TimerCalculator.computeSnapshot(state, start + 600_000L)
        assertEquals(900, tenMinIn.remainingSeconds)
        assertEquals(600, tenMinIn.elapsedSeconds)
        assertEquals(0.4f, tenMinIn.progress, 0.001f)
        assertFalse(tenMinIn.isExpired)

        // Simulated sleep / process kill waking up 10 minutes past target end
        val expired = TimerCalculator.computeSnapshot(state, start + 2_100_000L)
        assertEquals(0, expired.remainingSeconds)
        assertEquals(1500, expired.elapsedSeconds)
        assertEquals(1f, expired.progress, 0.001f)
        assertTrue(expired.isExpired)

        // Must never over-credit beyond targetDurationSeconds on full countdown completion
        assertEquals(1500, TimerCalculator.computeActualSeconds(state, start + 2_100_000L, completedFull = true))
        assertEquals(start + 1_500_000L, TimerCalculator.computeEffectiveEndMillis(state, start + 2_100_000L, completedFull = true))
    }

    @Test
    fun `repeated sub-second pause and resume cycles preserve millisecond accuracy`() {
        var now = 10_000_000L
        var state = PersistedTimerState(
            isActive = true,
            isPaused = false,
            mode = "COUNTDOWN",
            targetDurationSeconds = 600, // 10m
            startedAtMillis = now,
            targetEndAtMillis = now + 600_000L,
            lastResumedAtMillis = now
        )

        // Run 10 cycles of 800ms active + 5000ms paused (total active = 8000ms = 8s)
        // Integer-second truncation would wrongly record 0s instead of 8s!
        repeat(10) {
            now += 800L
            state = TimerCalculator.applyPause(state, now)
            assertTrue(state.isPaused)
            now += 5000L
            state = TimerCalculator.applyResume(state, now)
            assertFalse(state.isPaused)
        }

        assertEquals(8_000L, state.accumulatedElapsedMillis)
        assertEquals(8, state.accumulatedElapsedSeconds)
        val snap = TimerCalculator.computeSnapshot(state, now)
        assertEquals(592, snap.remainingSeconds)
        assertEquals(8, snap.elapsedSeconds)
    }

    @Test
    fun `stopwatch counts accurately across background pause and resume`() {
        var now = 5_000_000L
        var state = PersistedTimerState(
            isActive = true,
            isPaused = false,
            mode = "STOPWATCH",
            targetDurationSeconds = 0,
            startedAtMillis = now,
            targetEndAtMillis = 0L,
            lastResumedAtMillis = now
        )

        // 12m active
        now += 720_400L
        state = TimerCalculator.applyPause(state, now)
        assertEquals(720, TimerCalculator.computeSnapshot(state, now + 60_000L).elapsedSeconds)
        assertFalse(TimerCalculator.computeSnapshot(state, now + 60_000L).isExpired)

        // Pause for 5m, resume for 3m
        now += 300_000L
        state = TimerCalculator.applyResume(state, now)
        now += 180_700L
        val actual = TimerCalculator.computeActualSeconds(state, now, completedFull = false)
        assertEquals(901, actual) // 720.4 + 180.7 = 901.1s
    }

    @Test
    fun `pomodoro transitions respect auto vs manual and long break cadence`() {
        val now = 2_000_000L
        val autoFocus = PersistedTimerState(
            isActive = true,
            isPaused = false,
            mode = "POMODORO",
            pomodoroPhase = "FOCUS",
            completedPomodoroCycles = 0,
            pomodoroFocusMinutes = 25,
            pomodoroShortBreakMinutes = 5,
            pomodoroLongBreakMinutes = 15,
            pomodoroCyclesBeforeLong = 3,
            pomodoroAutoTransition = true,
            targetDurationSeconds = 1500,
            startedAtMillis = now,
            targetEndAtMillis = now + 1_500_000L,
            lastResumedAtMillis = now
        )

        // Cycle 1 -> SHORT_BREAK running automatically
        val b1 = TimerCalculator.nextPomodoroState(autoFocus, now + 1_500_000L)
        assertEquals("SHORT_BREAK", b1.pomodoroPhase)
        assertEquals(1, b1.completedPomodoroCycles)
        assertEquals(300, b1.targetDurationSeconds)
        assertFalse(b1.isPaused)
        assertTrue(b1.targetEndAtMillis > 0L)

        // Break -> Cycle 2 FOCUS
        val f2 = TimerCalculator.nextPomodoroState(b1, b1.targetEndAtMillis)
        assertEquals("FOCUS", f2.pomodoroPhase)
        assertEquals(1500, f2.targetDurationSeconds)
        assertFalse(f2.isPaused)

        // Cycle 3 -> LONG_BREAK (since completedPomodoroCycles reaches 3)
        val c3Manual = f2.copy(completedPomodoroCycles = 2, pomodoroAutoTransition = false)
        val longBreakPaused = TimerCalculator.nextPomodoroState(c3Manual, now + 5_000_000L)
        assertEquals("LONG_BREAK", longBreakPaused.pomodoroPhase)
        assertEquals(3, longBreakPaused.completedPomodoroCycles)
        assertEquals(900, longBreakPaused.targetDurationSeconds)
        assertTrue(longBreakPaused.isPaused) // manual transition waits for student to tap Resume
        assertEquals(0L, longBreakPaused.targetEndAtMillis)
    }

    @Test
    fun `negative clock drift never produces negative elapsed time`() {
        val start = 50_000_000L
        val state = PersistedTimerState(
            isActive = true,
            isPaused = false,
            mode = "STOPWATCH",
            startedAtMillis = start,
            lastResumedAtMillis = start
        )
        val snap = TimerCalculator.computeSnapshot(state, start - 30_000L)
        assertEquals(0, snap.elapsedSeconds)
        assertEquals(0L, snap.elapsedMillis)
    }

    @Test
    fun `xp calculation rewards completion and deep focus and ignores under 60s`() {
        assertEquals(0, TimerCalculator.calculateXp("COUNTDOWN", 59, completedFull = false))
        assertEquals(50, TimerCalculator.calculateXp("COUNTDOWN", 1500, completedFull = false))
        assertEquals(70, TimerCalculator.calculateXp("COUNTDOWN", 1500, completedFull = true))
        assertEquals(150, TimerCalculator.calculateXp("DEEP_FOCUS", 3600, completedFull = true))
    }

    @Test
    fun `focusSessionDao finds existing session by startTime and mode for duplicate prevention`() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FocentraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.focusSessionDao()
            val startedAt = 1_700_000_000_000L
            assertNull(dao.findByStartTimeAndMode(startedAt, "POMODORO"))

            val insertedId = dao.insert(
                FocusSessionEntity(
                    subjectName = "Physics",
                    taskTitle = "Kinematics problems",
                    mode = "POMODORO",
                    blockingMode = "NORMAL",
                    targetDurationSeconds = 1500,
                    actualDurationSeconds = 1500,
                    startedAtMillis = startedAt,
                    endedAtMillis = startedAt + 1_500_000L,
                    dayKey = "2026-12-21",
                    completed = true,
                    exitedEarly = false,
                    xpEarned = 70
                )
            )

            val found = dao.findByStartTimeAndMode(startedAt, "POMODORO")
            assertNotNull(found)
            assertEquals(insertedId, found!!.id)
            assertNull(dao.findByStartTimeAndMode(startedAt, "COUNTDOWN"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `legacy state without accumulatedElapsedMillis falls back cleanly to seconds`() {
        val now = 100_000L
        val legacyPaused = PersistedTimerState(
            isActive = true,
            isPaused = true,
            mode = "COUNTDOWN",
            targetDurationSeconds = 600,
            accumulatedElapsedSeconds = 125,
            accumulatedElapsedMillis = 0L,
            startedAtMillis = 0L
        )
        val snap = TimerCalculator.computeSnapshot(legacyPaused, now)
        assertEquals(125, snap.elapsedSeconds)
        assertEquals(475, snap.remainingSeconds)
    }
}
