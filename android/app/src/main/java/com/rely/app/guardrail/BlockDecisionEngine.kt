package com.rely.app.guardrail

import com.rely.app.domain.ActiveSessionState
import com.rely.app.domain.AppBreakState
import com.rely.app.domain.AppLimitRule
import com.rely.app.domain.DefaultAppLimits
import com.rely.app.domain.SessionPhase
import com.rely.app.domain.ShortFormCounterState

enum class BlockSource {
    FOCUS_SESSION,
    APP_LIMIT,
    SHORT_FORM_350
}

sealed class BlockDecision {
    data object Allowed : BlockDecision()
    data class Blocked(
        val packageName: String,
        val source: BlockSource,
        val title: String,
        val detail: String
    ) : BlockDecision()
}

object BlockDecisionEngine {
    fun evaluate(
        foregroundPackage: String?,
        ownPackageName: String,
        activeSession: ActiveSessionState?,
        limits: List<AppLimitRule>,
        usedMinutesByPackage: Map<String, Int>,
        bypassedPackagesToday: Set<String>,
        counterState: ShortFormCounterState,
        breakStatesByPackage: Map<String, AppBreakState> = emptyMap(),
        essentialPackages: Set<String> = emptySet(),
        nowMs: Long = System.currentTimeMillis()
    ): BlockDecision {
        if (foregroundPackage.isNullOrBlank() ||
            foregroundPackage == ownPackageName ||
            foregroundPackage in essentialPackages
        ) {
            return BlockDecision.Allowed
        }

        // 1. Active Focus Session (only while in FOCUS phase, not during BREAK)
        if (activeSession != null &&
            activeSession.phase == SessionPhase.FOCUS &&
            !activeSession.isPaused &&
            foregroundPackage in activeSession.config.selectedAppPackages
        ) {
            return BlockDecision.Blocked(
                packageName = foregroundPackage,
                source = BlockSource.FOCUS_SESSION,
                title = "Focus Session Active",
                detail = "Held back during your ${activeSession.config.mode.label} session. Finish, take an allowed break, or use Emergency Override."
            )
        }

        // 2. Daily App Limit (always enforces an enabled limit unless explicitly bypassed or on an active break)
        val rule = limits.firstOrNull { it.packageName == foregroundPackage && it.isEnabled }
        val activeBreak = breakStatesByPackage[foregroundPackage]?.isBreakActive(nowMs) == true
        if (rule != null && foregroundPackage !in bypassedPackagesToday && !activeBreak) {
            val usedMinutes = usedMinutesByPackage[foregroundPackage] ?: 0
            if (usedMinutes >= rule.dailyLimitMinutes) {
                return BlockDecision.Blocked(
                    packageName = foregroundPackage,
                    source = BlockSource.APP_LIMIT,
                    title = "${rule.appName} limit reached",
                    detail = "Used ${usedMinutes}m of your ${rule.dailyLimitMinutes}m daily limit. Resets at midnight."
                )
            }
        }

        // 3. 350 Short-Form Pause (when enabled and true count reaches 350)
        if (counterState.isThresholdReached &&
            counterState.wholeAppFallbackAt350 &&
            foregroundPackage !in bypassedPackagesToday &&
            !activeBreak
        ) {
            val isShortFormApp = foregroundPackage == DefaultAppLimits.INSTAGRAM_PACKAGE ||
                foregroundPackage == DefaultAppLimits.YOUTUBE_PACKAGE
            if (isShortFormApp) {
                return BlockDecision.Blocked(
                    packageName = foregroundPackage,
                    source = BlockSource.SHORT_FORM_350,
                    title = "350 Shorts + Reels limit",
                    detail = "Today's count reached ${counterState.combinedCount}/350."
                )
            }
        }

        return BlockDecision.Allowed
    }
}
