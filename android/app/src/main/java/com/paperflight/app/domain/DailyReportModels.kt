package com.paperflight.app.domain

import java.time.Instant
import java.time.ZoneId

data class ScrollSessionEvent(
    val packageName: String,
    val appLabel: String,
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long
        get() = (endMs - startMs).coerceAtLeast(0L)
}

enum class DayPeriodBucket(val label: String) {
    EARLY_MORNING("12 AM – 6 AM"),
    MORNING("6 AM – 9 AM"),
    MIDDAY("9 AM – 12 PM"),
    AFTERNOON("12 PM – 3 PM"),
    EVENING("3 PM – 6 PM"),
    PRIME_EVENING("6 PM – 9 PM"),
    LATE_NIGHT("9 PM – 12 AM");

    companion object {
        fun fromHour(hour24: Int): DayPeriodBucket = when (hour24) {
            in 0..5 -> EARLY_MORNING
            in 6..8 -> MORNING
            in 9..11 -> MIDDAY
            in 12..14 -> AFTERNOON
            in 15..17 -> EVENING
            in 18..20 -> PRIME_EVENING
            else -> LATE_NIGHT
        }
    }
}

sealed class ScrollReportAvailability {
    data class Available(
        val peakPeriod: DayPeriodBucket,
        val peakPeriodMinutes: Int,
        val longestSessionMinutes: Int,
        val longestSessionApp: String,
        val minutesByPeriod: Map<DayPeriodBucket, Int>
    ) : ScrollReportAvailability()

    data class Unavailable(val reason: String) : ScrollReportAvailability()
}

data class DailyHabitReport(
    val dateIso: String,
    val totalFocusMinutesToday: Int,
    val completedSessionsToday: Int,
    val breaksUsedToday: Int,
    val emergencyOverridesToday: Int,
    val streakSummary: StreakSummary,
    val counterState: ShortFormCounterState,
    val scrollAnalysis: ScrollReportAvailability,
    val groupSummaries: List<LeaderboardResult>
)

object ScrollSessionAnalyzer {
    val scrollTargetPackages = setOf(
        DefaultAppLimits.YOUTUBE_PACKAGE,
        DefaultAppLimits.INSTAGRAM_PACKAGE,
        "com.zhiliaoapp.musically",
        "com.twitter.android",
        "com.reddit.frontpage"
    )

    fun analyze(
        sessions: List<ScrollSessionEvent>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScrollReportAvailability {
        val valid = sessions.filter { it.durationMs > 0L }
        if (valid.isEmpty()) {
            return ScrollReportAvailability.Unavailable(
                "No video/social scroll sessions recorded in local usage events today."
            )
        }

        val minutesByPeriod = DayPeriodBucket.entries.associateWith { 0L }.toMutableMap()
        valid.forEach { session ->
            val hour = Instant.ofEpochMilli(session.startMs).atZone(zoneId).hour
            val bucket = DayPeriodBucket.fromHour(hour)
            minutesByPeriod[bucket] = (minutesByPeriod[bucket] ?: 0L) + session.durationMs
        }

        val roundedMap = minutesByPeriod.mapValues { (_, ms) -> (ms / 60_000L).toInt() }
        val peakEntry = roundedMap.maxByOrNull { it.value }!!
        val longest = valid.maxByOrNull { it.durationMs }!!

        return ScrollReportAvailability.Available(
            peakPeriod = peakEntry.key,
            peakPeriodMinutes = peakEntry.value,
            longestSessionMinutes = (longest.durationMs / 60_000L).toInt().coerceAtLeast(1),
            longestSessionApp = longest.appLabel,
            minutesByPeriod = roundedMap
        )
    }
}
