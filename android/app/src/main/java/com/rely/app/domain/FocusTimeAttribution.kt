package com.rely.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class FocusInterval(
    val startMs: Long,
    val endMs: Long
)

/**
 * Attributes completed or active focus intervals to local calendar dates,
 * splitting intervals that cross local midnight and respecting timezone changes.
 */
object FocusTimeAttribution {

    fun splitIntervalByLocalDate(
        startMs: Long,
        endMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, Long> {
        if (endMs <= startMs) return emptyMap()

        val result = mutableMapOf<LocalDate, Long>()
        var cursorMs = startMs
        while (cursorMs < endMs) {
            val localDate = Instant.ofEpochMilli(cursorMs).atZone(zoneId).toLocalDate()
            val nextMidnightMs = localDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val segmentEndMs = minOf(endMs, nextMidnightMs)
            val durationMs = (segmentEndMs - cursorMs).coerceAtLeast(0L)
            if (durationMs > 0L) {
                result[localDate] = (result[localDate] ?: 0L) + durationMs
            }
            if (segmentEndMs <= cursorMs) break
            cursorMs = segmentEndMs
        }
        return result
    }

    fun aggregateIntervalsByDate(
        intervals: List<FocusInterval>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, Long> {
        val totals = mutableMapOf<LocalDate, Long>()
        for (interval in intervals) {
            val split = splitIntervalByLocalDate(interval.startMs, interval.endMs, zoneId)
            split.forEach { (date, ms) ->
                totals[date] = (totals[date] ?: 0L) + ms
            }
        }
        return totals
    }

    /**
     * Returns only actual FOCUS time from [session] that falls on [targetDate]
     * (excludes breaks, paused time, abandoned/overridden sessions).
     */
    fun activeSessionFocusMsForDate(
        session: ActiveSessionState?,
        targetDate: LocalDate,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        if (session == null) return 0L
        if (session.phase == SessionPhase.ABANDONED || session.phase == SessionPhase.OVERRIDDEN) {
            return 0L
        }
        val dayStartMs = targetDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val dayEndMs = targetDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        var totalMs = 0L
        for (interval in session.completedFocusIntervals) {
            val clippedStart = maxOf(interval.startMs, dayStartMs)
            val clippedEnd = minOf(interval.endMs, dayEndMs)
            if (clippedEnd > clippedStart) {
                totalMs += (clippedEnd - clippedStart)
            }
        }

        if (session.phase == SessionPhase.FOCUS && !session.isPaused) {
            val clippedStart = maxOf(session.phaseStartedAtMs, dayStartMs)
            val clippedEnd = minOf(nowMs, dayEndMs)
            if (clippedEnd > clippedStart) {
                totalMs += (clippedEnd - clippedStart)
            }
        }
        return totalMs
    }
}
