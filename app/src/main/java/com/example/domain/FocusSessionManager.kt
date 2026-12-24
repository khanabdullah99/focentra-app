package com.example.domain

import com.example.data.local.FocusSessionEntity
import com.example.data.local.PersistedTimerState
import com.example.data.repository.FocentraRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class TimerCompletionOutcome(
    val sessionId: Long,
    val subjectName: String,
    val taskTitle: String,
    val mode: String,
    val plannedDurationSeconds: Int,
    val durationSeconds: Int,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val xpEarned: Int,
    val completedFull: Boolean
)

data class TimerReconcileResult(
    val completedOutcome: TimerCompletionOutcome? = null,
    val advancedPomodoroState: PersistedTimerState? = null
)

/**
 * Single-flight, mutex-guarded coordinator for focus session lifecycle transitions.
 * Shared by FocentraViewModel, FocusTimerService, and ReminderReceiver so background
 * completions, Doze wakeups, and UI ticks never double-record a session or double-award XP.
 */
class FocusSessionManager(private val repo: FocentraRepository) {
    private val transitionMutex = Mutex()

    suspend fun startSession(
        mode: String,
        blockingMode: String,
        subjectId: Long?,
        subjectName: String,
        taskId: Long?,
        taskTitle: String,
        durationMinutes: Int,
        shortBreakMinutes: Int? = null,
        longBreakMinutes: Int? = null,
        cyclesBeforeLong: Int? = null,
        autoTransition: Boolean? = null,
        focusShieldEnabled: Boolean = true,
        chapterId: Long? = null,
        chapterName: String = ""
    ): PersistedTimerState = transitionMutex.withLock {
        val now = System.currentTimeMillis()
        val prefs = repo.userPreferences.first()
        val safeMin = durationMinutes.coerceIn(1, 360)
        val targetSec = safeMin * 60
        val newState = PersistedTimerState(
            isActive = true,
            isPaused = false,
            mode = mode,
            blockingMode = blockingMode,
            subjectId = subjectId ?: -1L,
            subjectName = subjectName.ifBlank { "General" },
            chapterId = chapterId ?: -1L,
            chapterName = chapterName.trim(),
            taskId = taskId ?: -1L,
            taskTitle = taskTitle,
            targetDurationSeconds = targetSec,
            startedAtMillis = now,
            targetEndAtMillis = if (mode == "STOPWATCH") 0L else now + targetSec * 1000L,
            accumulatedElapsedSeconds = 0,
            accumulatedElapsedMillis = 0L,
            lastResumedAtMillis = now,
            pausedAtMillis = 0L,
            pomodoroPhase = "FOCUS",
            completedPomodoroCycles = 0,
            pomodoroFocusMinutes = if (mode == "POMODORO") safeMin else 25,
            pomodoroShortBreakMinutes = (shortBreakMinutes ?: prefs.shortBreakMinutes).coerceIn(1, 30),
            pomodoroLongBreakMinutes = (longBreakMinutes ?: prefs.longBreakMinutes).coerceIn(5, 60),
            pomodoroCyclesBeforeLong = (cyclesBeforeLong ?: prefs.pomodoroCyclesBeforeLong).coerceIn(2, 8),
            pomodoroAutoTransition = autoTransition ?: prefs.pomodoroAutoTransition,
            focusShieldEnabled = focusShieldEnabled,
            breakResumeAtMillis = 0L
        )
        repo.prefs.saveTimerState(newState)
        newState
    }

    suspend fun togglePause(flexibleBreakMinutes: Int = 0): PersistedTimerState? = transitionMutex.withLock {
        val st = repo.timerState.first()
        if (!st.isActive) return@withLock null
        val now = System.currentTimeMillis()
        val updated = if (!st.isPaused) {
            TimerCalculator.applyPause(st, now, flexibleBreakMinutes)
        } else {
            TimerCalculator.applyResume(st, now)
        }
        repo.prefs.saveTimerState(updated)
        updated
    }

    suspend fun finishSession(completedFull: Boolean): TimerCompletionOutcome? = transitionMutex.withLock {
        val st = repo.timerState.first()
        if (!st.isActive) return@withLock null
        val now = System.currentTimeMillis()

        // Guard against stale automatic completion calls after phase already switched
        if (completedFull && st.mode != "STOPWATCH" && !st.isPaused && st.targetEndAtMillis > now + 1500L) {
            return@withLock null
        }

        val actualSec = TimerCalculator.computeActualSeconds(st, now, completedFull)
        val effectiveEnd = TimerCalculator.computeEffectiveEndMillis(st, now, completedFull)
        val xp = TimerCalculator.calculateXp(st.mode, actualSec, completedFull)

        // Only persist genuine study sessions >= 60s (avoids accidental taps inflating logs)
        val sessionId = if (st.pomodoroPhase == "FOCUS" && TimerCalculator.isMinValidSession(actualSec)) {
            repo.recordFocusSession(
                FocusSessionEntity(
                    subjectId = st.subjectId.takeIf { it > 0L },
                    subjectName = st.subjectName,
                    chapterId = st.chapterId.takeIf { it > 0L },
                    chapterName = st.chapterName,
                    taskId = st.taskId.takeIf { it > 0L },
                    taskTitle = st.taskTitle,
                    mode = st.mode,
                    blockingMode = st.blockingMode,
                    targetDurationSeconds = if (st.mode == "STOPWATCH") actualSec else st.targetDurationSeconds,
                    actualDurationSeconds = actualSec,
                    startedAtMillis = st.startedAtMillis,
                    endedAtMillis = effectiveEnd,
                    dayKey = TimeUtils.dayKeyForMillis(st.startedAtMillis),
                    completed = completedFull,
                    exitedEarly = !completedFull,
                    xpEarned = xp
                )
            )
        } else {
            0L
        }

        repo.prefs.saveTimerState(PersistedTimerState(isActive = false))

        if (sessionId > 0L) {
            TimerCompletionOutcome(
                sessionId = sessionId,
                subjectName = st.subjectName,
                taskTitle = st.taskTitle,
                mode = st.mode,
                plannedDurationSeconds = if (st.mode == "STOPWATCH") actualSec else st.targetDurationSeconds,
                durationSeconds = actualSec,
                startedAtMillis = st.startedAtMillis,
                endedAtMillis = effectiveEnd,
                xpEarned = xp,
                completedFull = completedFull
            )
        } else {
            null
        }
    }

    suspend fun advancePomodoroPhase(): PersistedTimerState? = transitionMutex.withLock {
        val st = repo.timerState.first()
        if (!st.isActive || st.mode != "POMODORO" || st.isPaused) return@withLock null
        val now = System.currentTimeMillis()
        // Prevent double-transition if another observer already advanced the phase
        if (st.targetEndAtMillis > now + 1500L) return@withLock null

        val effectiveEnd = TimerCalculator.computeEffectiveEndMillis(st, now, completedFull = true)
        if (st.pomodoroPhase == "FOCUS") {
            val actualSec = TimerCalculator.computeActualSeconds(st, now, completedFull = true)
            val xp = TimerCalculator.calculateXp("POMODORO", actualSec, completedFull = true)
            if (TimerCalculator.isMinValidSession(actualSec)) {
                repo.recordFocusSession(
                    FocusSessionEntity(
                        subjectId = st.subjectId.takeIf { it > 0L },
                        subjectName = st.subjectName,
                        taskId = st.taskId.takeIf { it > 0L },
                        taskTitle = st.taskTitle,
                        mode = "POMODORO",
                        blockingMode = st.blockingMode,
                        targetDurationSeconds = st.targetDurationSeconds,
                        actualDurationSeconds = actualSec,
                        startedAtMillis = st.startedAtMillis,
                        endedAtMillis = effectiveEnd,
                        dayKey = TimeUtils.dayKeyForMillis(st.startedAtMillis),
                        completed = true,
                        exitedEarly = false,
                        xpEarned = xp
                    )
                )
            }
        }
        val updated = TimerCalculator.nextPomodoroState(st, now)
        repo.prefs.saveTimerState(updated)
        updated
    }

    /**
     * Allows students to skip a Pomodoro break (or move forward from a paused focus cycle).
     * Records partial focus time if >= 60s when skipping a FOCUS phase.
     */
    suspend fun skipPomodoroPhase(): PersistedTimerState? = transitionMutex.withLock {
        val st = repo.timerState.first()
        if (!st.isActive || st.mode != "POMODORO") return@withLock null
        val now = System.currentTimeMillis()
        if (st.pomodoroPhase == "FOCUS") {
            val actualSec = TimerCalculator.computeActualSeconds(st, now, completedFull = false)
            if (TimerCalculator.isMinValidSession(actualSec)) {
                val xp = TimerCalculator.calculateXp("POMODORO", actualSec, completedFull = false)
                repo.recordFocusSession(
                    FocusSessionEntity(
                        subjectId = st.subjectId.takeIf { it > 0L },
                        subjectName = st.subjectName,
                        taskId = st.taskId.takeIf { it > 0L },
                        taskTitle = st.taskTitle,
                        mode = "POMODORO",
                        blockingMode = st.blockingMode,
                        targetDurationSeconds = st.targetDurationSeconds,
                        actualDurationSeconds = actualSec,
                        startedAtMillis = st.startedAtMillis,
                        endedAtMillis = now,
                        dayKey = TimeUtils.dayKeyForMillis(st.startedAtMillis),
                        completed = false,
                        exitedEarly = true,
                        xpEarned = xp
                    )
                )
            }
        }
        // Start next phase running immediately when user explicitly taps Skip
        val next = TimerCalculator.nextPomodoroState(st.copy(pomodoroAutoTransition = true), now)
            .copy(pomodoroAutoTransition = st.pomodoroAutoTransition)
        repo.prefs.saveTimerState(next)
        next
    }

    /**
     * Reconciles any active persisted timer that expired while backgrounded, locked, or killed.
     * Passing expectedStartedAtMillis ensures stale Doze alarms cannot affect newer sessions.
     */
    suspend fun reconcileExpired(expectedStartedAtMillis: Long? = null): TimerReconcileResult {
        val st = repo.timerState.first()
        if (!st.isActive) return TimerReconcileResult()
        if (expectedStartedAtMillis != null && expectedStartedAtMillis > 0L && st.startedAtMillis != expectedStartedAtMillis) {
            return TimerReconcileResult()
        }
        val now = System.currentTimeMillis()
        // Auto-resume Flexible mode pause if its scheduled break elapsed
        if (st.isPaused && st.breakResumeAtMillis > 0L && now >= st.breakResumeAtMillis) {
            togglePause()
            return TimerReconcileResult()
        }
        val snapshot = TimerCalculator.computeSnapshot(st, now)
        if (!snapshot.isExpired) return TimerReconcileResult()

        return if (st.mode == "POMODORO") {
            TimerReconcileResult(advancedPomodoroState = advancePomodoroPhase())
        } else {
            TimerReconcileResult(completedOutcome = finishSession(completedFull = true))
        }
    }
}
