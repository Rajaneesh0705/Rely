package com.rely.app.domain

enum class FocusMode(val label: String, val subtitle: String) {
    TIMER("Timer", "Fixed focus countdown"),
    STOPWATCH("Stopwatch", "Open-ended upward count"),
    POMODORO("Pomodoro", "Focused intervals + breaks")
}

enum class SessionPhase {
    FOCUS,
    BREAK,
    COMPLETED,
    ABANDONED,
    OVERRIDDEN
}

data class BlockedAppOption(
    val packageName: String,
    val displayName: String,
    val categoryLabel: String
)

object StarterBlockedApps {
    val catalog: List<BlockedAppOption> = listOf(
        BlockedAppOption("com.google.android.youtube", "YouTube", "Video & Shorts"),
        BlockedAppOption("com.instagram.android", "Instagram", "Social & Reels"),
        BlockedAppOption("com.twitter.android", "X (Twitter)", "Social"),
        BlockedAppOption("com.reddit.frontpage", "Reddit", "Forums"),
        BlockedAppOption("com.android.chrome", "Chrome", "Browser"),
        BlockedAppOption("com.zhiliaoapp.musically", "Short Video Apps", "Short-Form")
    )
}

data class FocusSessionConfig(
    val mode: FocusMode = FocusMode.TIMER,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val maxBreaks: Int = 2,
    val selectedAppPackages: Set<String> = setOf(
        "com.google.android.youtube",
        "com.instagram.android"
    ),
    val scheduleId: String? = null
)

data class ActiveSessionState(
    val sessionId: String,
    val config: FocusSessionConfig,
    val phase: SessionPhase,
    val isPaused: Boolean,
    val startedAtMs: Long,
    val phaseStartedAtMs: Long,
    val accumulatedFocusMs: Long = 0L,
    val accumulatedBreakMs: Long = 0L,
    val breaksUsed: Int = 0,
    val pomodoroRound: Int = 1,
    val completedFocusIntervals: List<FocusInterval> = emptyList()
) {
    val breaksRemaining: Int
        get() = (config.maxBreaks - breaksUsed).coerceAtLeast(0)
}

data class OverrideRecord(
    val id: String,
    val timestampMs: Long,
    val mode: FocusMode,
    val reason: String,
    val focusedMinutesBeforeOverride: Int
)
