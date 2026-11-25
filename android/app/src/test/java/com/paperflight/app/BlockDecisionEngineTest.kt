package com.paperflight.app

import com.paperflight.app.domain.ActiveSessionState
import com.paperflight.app.domain.AppLimitRule
import com.paperflight.app.domain.DefaultAppLimits
import com.paperflight.app.domain.FocusMode
import com.paperflight.app.domain.FocusSessionConfig
import com.paperflight.app.domain.SessionPhase
import com.paperflight.app.domain.ShortFormCounterState
import com.paperflight.app.guardrail.BlockDecision
import com.paperflight.app.guardrail.BlockDecisionEngine
import com.paperflight.app.guardrail.BlockSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockDecisionEngineTest {
    private val ownPkg = "com.paperflight.app"
    private val defaults = DefaultAppLimits.createDefaults()

    @Test
    fun allowsYoutubeWhenLearningModeIsEnabledEvenIfLimitOr350Reached() {
        val decision = BlockDecisionEngine.evaluate(
            foregroundPackage = DefaultAppLimits.YOUTUBE_PACKAGE,
            ownPackageName = ownPkg,
            activeSession = null,
            limits = defaults,
            usedMinutesByPackage = mapOf(DefaultAppLimits.YOUTUBE_PACKAGE to 120),
            bypassedPackagesToday = emptySet(),
            counterState = ShortFormCounterState(
                dateIso = "2026-11-25",
                shortsCount = 200,
                reelsCount = 160,
                youtubeLearningMode = true,
                wholeAppFallbackAt350 = true
            )
        )
        assertEquals(BlockDecision.Allowed, decision)
    }

    @Test
    fun blocksInstagramAtDailyLimitAndRespectsTodayBypass() {
        val blocked = BlockDecisionEngine.evaluate(
            foregroundPackage = DefaultAppLimits.INSTAGRAM_PACKAGE,
            ownPackageName = ownPkg,
            activeSession = null,
            limits = defaults,
            usedMinutesByPackage = mapOf(DefaultAppLimits.INSTAGRAM_PACKAGE to 45),
            bypassedPackagesToday = emptySet(),
            counterState = ShortFormCounterState(dateIso = "2026-11-25")
        )
        assertTrue(blocked is BlockDecision.Blocked)
        assertEquals(BlockSource.APP_LIMIT, (blocked as BlockDecision.Blocked).source)

        val bypassed = BlockDecisionEngine.evaluate(
            foregroundPackage = DefaultAppLimits.INSTAGRAM_PACKAGE,
            ownPackageName = ownPkg,
            activeSession = null,
            limits = defaults,
            usedMinutesByPackage = mapOf(DefaultAppLimits.INSTAGRAM_PACKAGE to 45),
            bypassedPackagesToday = setOf(DefaultAppLimits.INSTAGRAM_PACKAGE),
            counterState = ShortFormCounterState(dateIso = "2026-11-25")
        )
        assertEquals(BlockDecision.Allowed, bypassed)
    }

    @Test
    fun focusSessionBlocksDuringFocusAndAllowsDuringBreak() {
        val session = ActiveSessionState(
            sessionId = "s1",
            config = FocusSessionConfig(
                mode = FocusMode.POMODORO,
                selectedAppPackages = setOf(DefaultAppLimits.YOUTUBE_PACKAGE)
            ),
            phase = SessionPhase.FOCUS,
            isPaused = false,
            startedAtMs = 0L,
            phaseStartedAtMs = 0L
        )

        val blocked = BlockDecisionEngine.evaluate(
            foregroundPackage = DefaultAppLimits.YOUTUBE_PACKAGE,
            ownPackageName = ownPkg,
            activeSession = session,
            limits = emptyList(),
            usedMinutesByPackage = emptyMap(),
            bypassedPackagesToday = emptySet(),
            counterState = ShortFormCounterState(dateIso = "2026-11-25", youtubeLearningMode = true)
        )
        assertTrue(blocked is BlockDecision.Blocked)
        assertEquals(BlockSource.FOCUS_SESSION, (blocked as BlockDecision.Blocked).source)

        val onBreak = session.copy(phase = SessionPhase.BREAK)
        val allowed = BlockDecisionEngine.evaluate(
            foregroundPackage = DefaultAppLimits.YOUTUBE_PACKAGE,
            ownPackageName = ownPkg,
            activeSession = onBreak,
            limits = emptyList(),
            usedMinutesByPackage = emptyMap(),
            bypassedPackagesToday = emptySet(),
            counterState = ShortFormCounterState(dateIso = "2026-11-25", youtubeLearningMode = true)
        )
        assertEquals(BlockDecision.Allowed, allowed)
    }
}
