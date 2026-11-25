package com.paperflight.app.guardrail

import com.paperflight.app.domain.ActiveSessionState
import com.paperflight.app.domain.AppLimitRule
import com.paperflight.app.domain.DefaultAppLimits
import com.paperflight.app.domain.SessionPhase
import com.paperflight.app.domain.ShortFormCounterState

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
        counterState: ShortFormCounterState
    ): BlockDecision {
        if (foregroundPackage.isNullOrBlank() || foregroundPackage == ownPackageName) {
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

        // 2. Daily App Limit (respects YouTube Learning Mode so ordinary learning isn't silently blocked)
        val rule = limits.firstOrNull { it.packageName == foregroundPackage && it.isEnabled }
        if (rule != null && foregroundPackage !in bypassedPackagesToday) {
            val isYoutubeProtected = foregroundPackage == DefaultAppLimits.YOUTUBE_PACKAGE &&
                counterState.youtubeLearningMode
            if (!isYoutubeProtected) {
                val usedMinutes = usedMinutesByPackage[foregroundPackage] ?: 0
                if (usedMinutes >= rule.dailyLimitMinutes) {
                    return BlockDecision.Blocked(
                        packageName = foregroundPackage,
                        source = BlockSource.APP_LIMIT,
                        title = "${rule.appName} Daily Limit Reached",
                        detail = "Used ${usedMinutes}m of your ${rule.dailyLimitMinutes}m daily limit. Resets at midnight."
                    )
                }
            }
        }

        // 3. 350 Short-Form Guardrail (only when user enabled whole-app fallback and Learning Mode allows)
        if (counterState.isThresholdReached &&
            counterState.wholeAppFallbackAt350 &&
            foregroundPackage !in bypassedPackagesToday
        ) {
            val isInstagram = foregroundPackage == DefaultAppLimits.INSTAGRAM_PACKAGE
            val isYoutubeWithoutLearning = foregroundPackage == DefaultAppLimits.YOUTUBE_PACKAGE &&
                !counterState.youtubeLearningMode
            if (isInstagram || isYoutubeWithoutLearning) {
                return BlockDecision.Blocked(
                    packageName = foregroundPackage,
                    source = BlockSource.SHORT_FORM_350,
                    title = "350 Short-Form Guardrail",
                    detail = "Combined short-form count reached ${counterState.combinedCount}/350 today."
                )
            }
        }

        return BlockDecision.Allowed
    }
}
