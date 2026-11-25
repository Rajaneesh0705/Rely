package com.paperflight.app

import com.paperflight.app.domain.FocusEngine
import com.paperflight.app.domain.FocusMode
import com.paperflight.app.domain.FocusSessionConfig
import com.paperflight.app.domain.SessionPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusEngineTest {
    @Test
    fun timerCountsDownAndRespectsPauseResume() {
        val cfg = FocusSessionConfig(mode = FocusMode.TIMER, focusMinutes = 25, breakMinutes = 5, maxBreaks = 1)
        var state = FocusEngine.startSession(cfg, nowMs = 1_000L)
        assertEquals(25 * 60_000L, FocusEngine.remainingFocusMs(state, 1_000L))

        state = FocusEngine.pause(state, nowMs = 61_000L)
        assertTrue(state.isPaused)
        // While paused for 10 minutes, remaining does not change
        assertEquals(24 * 60_000L, FocusEngine.remainingFocusMs(state, 661_000L))

        state = FocusEngine.resume(state, nowMs = 661_000L)
        assertFalse(state.isPaused)
        assertEquals(23 * 60_000L, FocusEngine.remainingFocusMs(state, 721_000L))
    }

    @Test
    fun stopwatchCountsUpAndHasNullRemaining() {
        val cfg = FocusSessionConfig(mode = FocusMode.STOPWATCH, breakMinutes = 5, maxBreaks = 2)
        val state = FocusEngine.startSession(cfg, nowMs = 0L)
        assertNull(FocusEngine.remainingFocusMs(state, 120_000L))
        assertEquals(120_000L, FocusEngine.currentFocusElapsedMs(state, 120_000L))
    }

    @Test
    fun breaksExhaustAndBlockExtraBreaks() {
        val cfg = FocusSessionConfig(mode = FocusMode.POMODORO, focusMinutes = 25, breakMinutes = 5, maxBreaks = 1)
        var state = FocusEngine.startSession(cfg, nowMs = 0L)
        assertTrue(FocusEngine.canTakeBreak(state))

        state = FocusEngine.startBreak(state, nowMs = 60_000L)
        assertEquals(SessionPhase.BREAK, state.phase)
        assertEquals(0, state.breaksRemaining)

        state = FocusEngine.returnToFocus(state, nowMs = 360_000L)
        assertEquals(SessionPhase.FOCUS, state.phase)
        assertEquals(2, state.pomodoroRound)
        assertFalse(FocusEngine.canTakeBreak(state))

        // Attempting another break returns unchanged state
        val unchanged = FocusEngine.startBreak(state, nowMs = 400_000L)
        assertEquals(SessionPhase.FOCUS, unchanged.phase)
    }
}
