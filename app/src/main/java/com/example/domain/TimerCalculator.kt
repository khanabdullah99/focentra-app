package com.example.domain

import com.example.data.local.PersistedTimerState
import kotlin.math.ceil

data class TimerSnapshot(
    val elapsedMillis: Long,
    val elapsedSeconds: Int,
    val remainingMillis: Long,
    val remainingSeconds: Int,
    val progress: Float,
    val isExpired: Boolean,
    val breakPauseRemainingSec: Int
)

/**
 * Pure, deterministic, millisecond-accurate timer state calculations.
 * Zero Android dependencies so all pause/resume, clock-drift, background-recovery,
 * and Pomodoro transition math can be unit tested directly.
 */
object TimerCalculator {

    private const val MIN_VALID_SESSION_SECONDS = 60

    fun effectiveAccumulatedMillis(state: PersistedTimerState): Long {
        return maxOf(
            state.accumulatedElapsedMillis.coerceAtLeast(0L),
            state.accumulatedElapsedSeconds.coerceAtLeast(0) * 1000L
        )
    }

    fun computeSnapshot(state: PersistedTimerState, nowMillis: Long): TimerSnapshot {
        if (!state.isActive) {
            return TimerSnapshot(
                elapsedMillis = 0L,
                elapsedSeconds = 0,
                remainingMillis = 0L,
                remainingSeconds = 0,
                progress = 0f,
                isExpired = false,
                breakPauseRemainingSec = 0
            )
        }

        val breakRemSec = if (state.isPaused && state.breakResumeAtMillis > 0L) {
            val diffMs = (state.breakResumeAtMillis - nowMillis).coerceAtLeast(0L)
            ceil(diffMs / 1000.0).toInt()
        } else {
            0
        }

        val baseAccumMs = effectiveAccumulatedMillis(state)
        val liveDeltaMs = if (!state.isPaused && state.lastResumedAtMillis > 0L) {
            (nowMillis - state.lastResumedAtMillis).coerceAtLeast(0L)
        } else {
            0L
        }

        if (state.mode == "STOPWATCH") {
            val elapsedMs = (baseAccumMs + liveDeltaMs).coerceAtLeast(0L)
            val elapsedSec = (elapsedMs / 1000L).toInt().coerceAtLeast(0)
            return TimerSnapshot(
                elapsedMillis = elapsedMs,
                elapsedSeconds = elapsedSec,
                remainingMillis = 0L,
                remainingSeconds = 0,
                progress = (elapsedSec % 3600) / 3600f,
                isExpired = false,
                breakPauseRemainingSec = breakRemSec
            )
        }

        val targetMs = state.targetDurationSeconds.coerceAtLeast(1) * 1000L
        val remainingMs = if (state.isPaused) {
            (targetMs - baseAccumMs).coerceIn(0L, targetMs)
        } else if (state.targetEndAtMillis > 0L) {
            (state.targetEndAtMillis - nowMillis).coerceIn(0L, targetMs)
        } else {
            (targetMs - (baseAccumMs + liveDeltaMs)).coerceIn(0L, targetMs)
        }

        val elapsedMs = (targetMs - remainingMs).coerceIn(0L, targetMs)
        val elapsedSec = (elapsedMs / 1000L).toInt().coerceAtLeast(0)
        // Ceil so countdown shows 25:00 -> 24:59 -> ... -> 00:01 -> 00:00 cleanly
        val remainingSec = if (remainingMs > 0L) ceil(remainingMs / 1000.0).toInt() else 0
        val progress = (elapsedMs.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
        val isExpired = !state.isPaused && remainingMs <= 0L

        return TimerSnapshot(
            elapsedMillis = elapsedMs,
            elapsedSeconds = elapsedSec,
            remainingMillis = remainingMs,
            remainingSeconds = remainingSec,
            progress = progress,
            isExpired = isExpired,
            breakPauseRemainingSec = breakRemSec
        )
    }

    fun applyPause(
        state: PersistedTimerState,
        nowMillis: Long,
        flexibleBreakMinutes: Int = 0
    ): PersistedTimerState {
        if (!state.isActive || state.isPaused) return state
        val deltaMs = if (state.lastResumedAtMillis > 0L) {
            (nowMillis - state.lastResumedAtMillis).coerceAtLeast(0L)
        } else {
            0L
        }
        val rawAccumMs = effectiveAccumulatedMillis(state) + deltaMs
        val clampedAccumMs = if (state.mode == "STOPWATCH") {
            rawAccumMs
        } else {
            rawAccumMs.coerceAtMost(state.targetDurationSeconds.coerceAtLeast(1) * 1000L)
        }
        return state.copy(
            isPaused = true,
            accumulatedElapsedMillis = clampedAccumMs,
            accumulatedElapsedSeconds = (clampedAccumMs / 1000L).toInt(),
            lastResumedAtMillis = 0L,
            pausedAtMillis = nowMillis,
            breakResumeAtMillis = if (flexibleBreakMinutes > 0) {
                nowMillis + flexibleBreakMinutes * 60_000L
            } else {
                0L
            }
        )
    }

    fun applyResume(
        state: PersistedTimerState,
        nowMillis: Long
    ): PersistedTimerState {
        if (!state.isActive || !state.isPaused) return state
        val baseAccumMs = effectiveAccumulatedMillis(state)
        val targetEnd = if (state.mode == "STOPWATCH") {
            0L
        } else {
            val targetMs = state.targetDurationSeconds.coerceAtLeast(1) * 1000L
            val remainingMs = (targetMs - baseAccumMs).coerceAtLeast(0L)
            nowMillis + remainingMs
        }
        return state.copy(
            isPaused = false,
            accumulatedElapsedMillis = baseAccumMs,
            accumulatedElapsedSeconds = (baseAccumMs / 1000L).toInt(),
            lastResumedAtMillis = nowMillis,
            pausedAtMillis = 0L,
            targetEndAtMillis = targetEnd,
            breakResumeAtMillis = 0L
        )
    }

    fun computeActualSeconds(
        state: PersistedTimerState,
        nowMillis: Long,
        completedFull: Boolean
    ): Int {
        if (state.pomodoroPhase != "FOCUS") return 0
        val baseAccumMs = effectiveAccumulatedMillis(state)
        val liveDeltaMs = if (!state.isPaused && state.lastResumedAtMillis > 0L) {
            (nowMillis - state.lastResumedAtMillis).coerceAtLeast(0L)
        } else {
            0L
        }
        val rawSec = ((baseAccumMs + liveDeltaMs) / 1000L).toInt().coerceAtLeast(0)
        if (state.mode == "STOPWATCH") return rawSec
        return if (completedFull) {
            // Never over-credit time if the phone woke up minutes after target end
            state.targetDurationSeconds.coerceAtLeast(0)
        } else {
            rawSec.coerceAtMost(state.targetDurationSeconds.coerceAtLeast(0))
        }
    }

    fun computeEffectiveEndMillis(
        state: PersistedTimerState,
        nowMillis: Long,
        completedFull: Boolean
    ): Long {
        if (completedFull && state.mode != "STOPWATCH" && state.targetEndAtMillis > 0L) {
            return minOf(nowMillis, state.targetEndAtMillis).coerceAtLeast(state.startedAtMillis)
        }
        return nowMillis.coerceAtLeast(state.startedAtMillis)
    }

    fun calculateXp(
        mode: String,
        actualSeconds: Int,
        completedFull: Boolean
    ): Int {
        if (actualSeconds < MIN_VALID_SESSION_SECONDS) return 0
        val baseMinutes = (actualSeconds / 60).coerceAtMost(180)
        val completionBonus = if (completedFull) 20 else 0
        val modeBonus = if (completedFull && mode == "DEEP_FOCUS") 10 else 0
        return baseMinutes * 2 + completionBonus + modeBonus
    }

    fun nextPomodoroState(
        state: PersistedTimerState,
        nowMillis: Long
    ): PersistedTimerState {
        val auto = state.pomodoroAutoTransition
        return if (state.pomodoroPhase == "FOCUS") {
            val newCycles = state.completedPomodoroCycles + 1
            val cyclesBeforeLong = state.pomodoroCyclesBeforeLong.coerceAtLeast(2)
            val isLong = newCycles % cyclesBeforeLong == 0
            val breakMinutes = if (isLong) {
                state.pomodoroLongBreakMinutes.coerceAtLeast(1)
            } else {
                state.pomodoroShortBreakMinutes.coerceAtLeast(1)
            }
            val breakSeconds = breakMinutes * 60
            state.copy(
                isPaused = !auto,
                pomodoroPhase = if (isLong) "LONG_BREAK" else "SHORT_BREAK",
                completedPomodoroCycles = newCycles,
                targetDurationSeconds = breakSeconds,
                startedAtMillis = nowMillis,
                targetEndAtMillis = if (auto) nowMillis + breakSeconds * 1000L else 0L,
                accumulatedElapsedSeconds = 0,
                accumulatedElapsedMillis = 0L,
                lastResumedAtMillis = if (auto) nowMillis else 0L,
                pausedAtMillis = if (auto) 0L else nowMillis,
                breakResumeAtMillis = 0L
            )
        } else {
            val focusSeconds = state.pomodoroFocusMinutes.coerceAtLeast(5) * 60
            state.copy(
                isPaused = !auto,
                pomodoroPhase = "FOCUS",
                targetDurationSeconds = focusSeconds,
                startedAtMillis = nowMillis,
                targetEndAtMillis = if (auto) nowMillis + focusSeconds * 1000L else 0L,
                accumulatedElapsedSeconds = 0,
                accumulatedElapsedMillis = 0L,
                lastResumedAtMillis = if (auto) nowMillis else 0L,
                pausedAtMillis = if (auto) 0L else nowMillis,
                breakResumeAtMillis = 0L
            )
        }
    }

    fun isMinValidSession(actualSeconds: Int): Boolean = actualSeconds >= MIN_VALID_SESSION_SECONDS
}
