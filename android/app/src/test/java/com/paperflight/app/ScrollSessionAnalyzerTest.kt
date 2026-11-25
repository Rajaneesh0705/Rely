package com.paperflight.app

import com.paperflight.app.domain.DayPeriodBucket
import com.paperflight.app.domain.ScrollReportAvailability
import com.paperflight.app.domain.ScrollSessionAnalyzer
import com.paperflight.app.domain.ScrollSessionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ScrollSessionAnalyzerTest {
    @Test
    fun calculatesPeakPeriodAndLongestSession() {
        val zone = ZoneId.of("UTC")
        val day = LocalDate.of(2026, 11, 25)
        val morningStart = day.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
        val nightStart = day.atTime(21, 15).atZone(zone).toInstant().toEpochMilli()

        val sessions = listOf(
            ScrollSessionEvent("com.instagram.android", "Instagram", morningStart, morningStart + 10 * 60_000L),
            ScrollSessionEvent("com.google.android.youtube", "YouTube", nightStart, nightStart + 35 * 60_000L),
            ScrollSessionEvent("com.instagram.android", "Instagram", nightStart + 40 * 60_000L, nightStart + 55 * 60_000L)
        )

        val result = ScrollSessionAnalyzer.analyze(sessions, zone)
        assertTrue(result is ScrollReportAvailability.Available)
        val available = result as ScrollReportAvailability.Available
        assertEquals(DayPeriodBucket.LATE_NIGHT, available.peakPeriod)
        assertEquals(50, available.peakPeriodMinutes)
        assertEquals(35, available.longestSessionMinutes)
        assertEquals("YouTube", available.longestSessionApp)
    }

    @Test
    fun returnsUnavailableWhenNoSessionsExist() {
        val result = ScrollSessionAnalyzer.analyze(emptyList())
        assertTrue(result is ScrollReportAvailability.Unavailable)
    }
}
