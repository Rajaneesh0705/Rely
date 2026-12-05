package com.rely.app.domain

import java.util.UUID

object FocusEngine {

    fun startSession(config: FocusSessionConfig, nowMs: Long): ActiveSessionState =
        ActiveSessionState(
            sessionId = UUID.randomUUID().toString(),
            config = config,
            phase = SessionPhase.FOCUS,
            isPaused = false,
            startedAtMs = nowMs,
            phaseStartedAtMs = nowMs,
            accumulatedFocusMs = 0L,
            accumulatedBreakMs = 0L,
            breaksUsed = 0,
            pomodoroRound = 1
        )

    fun currentFocusElapsedMs(state: ActiveSessionState, nowMs: Long): Long {
        val live = if (state.phase == SessionPhase.FOCUS && !state.isPaused) {
            (nowMs - state.phaseStartedAtMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return state.accumulatedFocusMs + live
    }

    fun currentBreakElapsedMs(state: ActiveSessionState, nowMs: Long): Long {
        val live = if (state.phase == SessionPhase.BREAK && !state.isPaused) {
            (nowMs - state.phaseStartedAtMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return state.accumulatedBreakMs + live
    }

    fun remainingFocusMs(state: ActiveSessionState, nowMs: Long): Long? {
        if (state.config.mode == FocusMode.STOPWATCH) return null
        val targetMs = state.config.focusMinutes * 60_000L
        val elapsed = if (state.config.mode == FocusMode.POMODORO) {
            val live = if (state.phase == SessionPhase.FOCUS && !state.isPaused) {
                (nowMs - state.phaseStartedAtMs).coerceAtLeast(0L)
            } else 0L
            // In Pomodoro, each round counts down its interval; accumulatedFocusMs tracks prior rounds
            // plus any paused portion of the current round.
            val currentRoundAccumulated = (state.accumulatedFocusMs % targetMs)
            currentRoundAccumulated + live
        } else {
            currentFocusElapsedMs(state, nowMs)
        }
        return (targetMs - elapsed).coerceAtLeast(0L)
    }

    fun remainingBreakMs(state: ActiveSessionState, nowMs: Long): Long {
        val targetMs = state.config.breakMinutes * 60_000L
        val live = if (state.phase == SessionPhase.BREAK && !state.isPaused) {
            (nowMs - state.phaseStartedAtMs).coerceAtLeast(0L)
        } else 0L
        val usedInBreak = state.accumulatedBreakMs + live
        return (targetMs - usedInBreak).coerceAtLeast(0L)
    }

    fun pause(state: ActiveSessionState, nowMs: Long): ActiveSessionState {
        if (state.isPaused || state.phase !in setOf(SessionPhase.FOCUS, SessionPhase.BREAK)) {
            return state
        }
        val delta = (nowMs - state.phaseStartedAtMs).coerceAtLeast(0L)
        return when (state.phase) {
            SessionPhase.FOCUS -> {
                val updatedIntervals = if (delta > 0L) {
                    state.completedFocusIntervals + FocusInterval(state.phaseStartedAtMs, nowMs)
                } else {
                    state.completedFocusIntervals
                }
                state.copy(
                    isPaused = true,
                    accumulatedFocusMs = state.accumulatedFocusMs + delta,
                    phaseStartedAtMs = nowMs,
                    completedFocusIntervals = updatedIntervals
                )
            }
            SessionPhase.BREAK -> state.copy(
                isPaused = true,
                accumulatedBreakMs = state.accumulatedBreakMs + delta,
                phaseStartedAtMs = nowMs
            )
            else -> state
        }
    }

    fun resume(state: ActiveSessionState, nowMs: Long): ActiveSessionState {
        if (!state.isPaused || state.phase !in setOf(SessionPhase.FOCUS, SessionPhase.BREAK)) {
            return state
        }
        return state.copy(
            isPaused = false,
            phaseStartedAtMs = nowMs
        )
    }

    fun canTakeBreak(state: ActiveSessionState): Boolean =
        state.phase == SessionPhase.FOCUS && state.breaksRemaining > 0

    fun startBreak(state: ActiveSessionState, nowMs: Long): ActiveSessionState {
        if (!canTakeBreak(state)) return state
        val focusDelta = if (!state.isPaused) {
            (nowMs - state.phaseStartedAtMs).coerceAtLeast(0L)
        } else 0L
        val updatedIntervals = if (!state.isPaused && focusDelta > 0L) {
            state.completedFocusIntervals + FocusInterval(state.phaseStartedAtMs, nowMs)
        } else {
            state.completedFocusIntervals
        }
        return state.copy(
            phase = SessionPhase.BREAK,
            isPaused = false,
            accumulatedFocusMs = state.accumulatedFocusMs + focusDelta,
            accumulatedBreakMs = 0L,
            phaseStartedAtMs = nowMs,
            breaksUsed = state.breaksUsed + 1,
            completedFocusIntervals = updatedIntervals
        )
    }

    fun returnToFocus(state: ActiveSessionState, nowMs: Long): ActiveSessionState {
        if (state.phase != SessionPhase.BREAK) return state
        val nextRound = if (state.config.mode == FocusMode.POMODORO) {
            state.pomodoroRound + 1
        } else {
            state.pomodoroRound
        }
        return state.copy(
            phase = SessionPhase.FOCUS,
            isPaused = false,
            accumulatedBreakMs = 0L,
            phaseStartedAtMs = nowMs,
            pomodoroRound = nextRound
        )
    }

    fun complete(state: ActiveSessionState, nowMs: Long): ActiveSessionState {
        val paused = pause(state, nowMs)
        return paused.copy(phase = SessionPhase.COMPLETED, isPaused = true)
    }

    fun abandon(state: ActiveSessionState, nowMs: Long): ActiveSessionState {
        val paused = pause(state, nowMs)
        return paused.copy(phase = SessionPhase.ABANDONED, isPaused = true)
    }

    fun override(state: ActiveSessionState, nowMs: Long): ActiveSessionState {
        val paused = pause(state, nowMs)
        return paused.copy(phase = SessionPhase.OVERRIDDEN, isPaused = true)
    }
}
