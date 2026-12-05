package com.rely.app

import com.rely.app.domain.ActiveSessionState
import com.rely.app.domain.AppLimitRule
import com.rely.app.domain.DefaultAppLimits
import com.rely.app.domain.EssentialApps
import com.rely.app.domain.FocusMode
import com.rely.app.domain.FocusSessionConfig
import com.rely.app.domain.InstalledAppInfo
import com.rely.app.domain.SessionPhase
import com.rely.app.domain.ShortFormCounterState
import com.rely.app.guardrail.BlockDecision
import com.rely.app.guardrail.BlockDecisionEngine
import com.rely.app.guardrail.BlockSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockDecisionEngineTest {
    private val ownPkg = "com.rely.app"
    private val defaults = DefaultAppLimits.createDefaults()

    @Test
    fun enforcesYoutubeDailyLimitEvenWhenLearningModeFlagIsTrue() {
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
        assertTrue(decision is BlockDecision.Blocked)
        assertEquals(BlockSource.APP_LIMIT, (decision as BlockDecision.Blocked).source)
    }

    @Test
    fun pausesYoutubeAndInstagramAt350WhenEnabledAndNotOnBreak() {
        val decision = BlockDecisionEngine.evaluate(
            foregroundPackage = DefaultAppLimits.YOUTUBE_PACKAGE,
            ownPackageName = ownPkg,
            activeSession = null,
            limits = emptyList(),
            usedMinutesByPackage = emptyMap(),
            bypassedPackagesToday = emptySet(),
            counterState = ShortFormCounterState(
                dateIso = "2026-11-25",
                shortsCount = 200,
                reelsCount = 150,
                wholeAppFallbackAt350 = true
            )
        )
        assertTrue(decision is BlockDecision.Blocked)
        assertEquals(BlockSource.SHORT_FORM_350, (decision as BlockDecision.Blocked).source)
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

    @Test
    fun skipsEssentialAppsEvenDuringFocusAndReachedLimit() {
        val bankPkg = "com.example.mybank"
        val session = ActiveSessionState(
            sessionId = "s2",
            config = FocusSessionConfig(
                mode = FocusMode.POMODORO,
                selectedAppPackages = setOf(bankPkg)
            ),
            phase = SessionPhase.FOCUS,
            isPaused = false,
            startedAtMs = 0L,
            phaseStartedAtMs = 0L
        )
        val decision = BlockDecisionEngine.evaluate(
            foregroundPackage = bankPkg,
            ownPackageName = ownPkg,
            activeSession = session,
            limits = listOf(AppLimitRule(packageName = bankPkg, appName = "My Bank", dailyLimitMinutes = 5, isEnabled = true)),
            usedMinutesByPackage = mapOf(bankPkg to 30),
            bypassedPackagesToday = emptySet(),
            counterState = ShortFormCounterState(dateIso = "2026-11-25"),
            essentialPackages = setOf(bankPkg)
        )
        assertEquals(BlockDecision.Allowed, decision)
    }

    @Test
    fun autoSuggestsBankingPaymentAndCoreEssentialApps() {
        val apps = listOf(
            InstalledAppInfo("com.custom.hdfcbank", "HDFC Mobile"),
            InstalledAppInfo("com.vendor.app", "FastPay UPI"),
            InstalledAppInfo("com.custom.vault", "My Password Vault"),
            InstalledAppInfo("in.gov.portal", "Gov Portal"),
            InstalledAppInfo("com.example.game", "Space Game")
        )
        val suggested = EssentialApps.autoSuggestPackages(apps)
        assertTrue("com.custom.hdfcbank" in suggested)
        assertTrue("com.vendor.app" in suggested)
        assertTrue("com.custom.vault" in suggested)
        assertTrue("in.gov.portal" in suggested)
        assertTrue("com.google.android.apps.nbu.paisa.user" in suggested)
        assertTrue("com.samsung.android.spay" in suggested)
        assertTrue("com.x8bit.bitwarden" in suggested)
        assertTrue("com.example.game" !in suggested)
    }
}
