package com.rely.app.domain

import java.time.LocalDate

const val MAX_APP_LIMIT_MINUTES = 240 // 4 hours max per app
const val SHORT_FORM_MILESTONE_STEP = 50
const val SHORT_FORM_BLOCK_THRESHOLD = 350

enum class ShortFormTrackingMode(val label: String, val explanation: String) {
    UNAVAILABLE_EXACT(
        label = "Automatic feed detection unavailable",
        explanation = "Standard Android UsageStatsManager cannot distinguish YouTube Shorts or Instagram Reels from regular videos without AccessibilityService UI inspection, which conflicts with Google Play policy. Counts are not invented."
    ),
    ESTIMATED_BY_SESSION(
        label = "Estimated (un-exempted session + check-ins)",
        explanation = "Estimated locally (~2 short videos per un-exempted minute in Instagram or non-learning YouTube, plus any manual check-ins). Marked clearly as an estimate, never exact."
    )
}

data class AppLimitRule(
    val packageName: String,
    val appName: String,
    val dailyLimitMinutes: Int,
    val isEnabled: Boolean = true,
    val isDefaultShortFormTarget: Boolean = false,
    val breakDurationMinutes: Int = 5,
    val maxBreaksPerDay: Int = 2
) {
    init {
        require(dailyLimitMinutes in 1..MAX_APP_LIMIT_MINUTES) {
            "Daily limit must be between 1 and $MAX_APP_LIMIT_MINUTES minutes (4 hours)."
        }
    }
}

data class AppBreakState(
    val packageName: String,
    val breaksUsedToday: Int = 0,
    val activeBreakUntilMs: Long = 0L
) {
    fun isBreakActive(nowMs: Long): Boolean = activeBreakUntilMs > nowMs
}

object DefaultAppLimits {
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    const val INSTAGRAM_PACKAGE = "com.instagram.android"

    fun createDefaults(): List<AppLimitRule> = listOf(
        AppLimitRule(
            packageName = YOUTUBE_PACKAGE,
            appName = "YouTube",
            dailyLimitMinutes = 60,
            isEnabled = true,
            isDefaultShortFormTarget = true
        ),
        AppLimitRule(
            packageName = INSTAGRAM_PACKAGE,
            appName = "Instagram",
            dailyLimitMinutes = 45,
            isEnabled = true,
            isDefaultShortFormTarget = true
        )
    )
}

data class AppLimitStatus(
    val rule: AppLimitRule,
    val usedMinutes: Int,
    val isBypassedToday: Boolean,
    val breaksUsedToday: Int = 0,
    val activeBreakUntilMs: Long = 0L
) {
    val remainingMinutes: Int
        get() = (rule.dailyLimitMinutes - usedMinutes).coerceAtLeast(0)

    val breaksRemaining: Int
        get() = (rule.maxBreaksPerDay - breaksUsedToday).coerceAtLeast(0)

    val isLimitReached: Boolean
        get() = rule.isEnabled && usedMinutes >= rule.dailyLimitMinutes

    fun isActivelyBlocking(nowMs: Long): Boolean =
        isLimitReached && !isBypassedToday && activeBreakUntilMs <= nowMs

    val isActivelyBlocking: Boolean
        get() = isActivelyBlocking(System.currentTimeMillis())
}

data class ShortFormCounterState(
    val dateIso: String,
    val shortsCount: Int = 0,
    val reelsCount: Int = 0,
    val lastCelebratedMilestone: Int = 0,
    val trackingMode: ShortFormTrackingMode = ShortFormTrackingMode.ESTIMATED_BY_SESSION,
    val youtubeLearningMode: Boolean = false,
    val wholeAppFallbackAt350: Boolean = false
) {
    val combinedCount: Int
        get() = shortsCount + reelsCount

    val isThresholdReached: Boolean
        get() = combinedCount >= SHORT_FORM_BLOCK_THRESHOLD
}

object DailyResetPolicy {
    fun needsReset(lastResetDateIso: String?, today: LocalDate): Boolean {
        if (lastResetDateIso.isNullOrBlank()) return true
        val parsed = runCatching { LocalDate.parse(lastResetDateIso) }.getOrNull() ?: return true
        return parsed != today
    }
}

object MilestoneEvaluator {
    /**
     * Returns the highest newly crossed 50-count milestone (up to 350), or null if none crossed.
     * Persisting lastCelebratedMilestone ensures restarts never repeat or skip milestones.
     */
    fun nextCrossedMilestone(lastCelebrated: Int, combinedCount: Int): Int? {
        if (combinedCount < SHORT_FORM_MILESTONE_STEP) return null
        val highestReached = ((combinedCount / SHORT_FORM_MILESTONE_STEP) * SHORT_FORM_MILESTONE_STEP)
            .coerceAtMost(SHORT_FORM_BLOCK_THRESHOLD)
        return if (highestReached > lastCelebrated) highestReached else null
    }
}
