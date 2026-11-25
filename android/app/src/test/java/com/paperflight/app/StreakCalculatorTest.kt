package com.paperflight.app

import com.paperflight.app.domain.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {
    @Test
    fun calculatesActiveAndLongestStreaks() {
        val today = LocalDate.of(2026, 11, 25)
        val dates = setOf(
            today.minusDays(10),
            today.minusDays(9),
            today.minusDays(8),
            today.minusDays(7),
            today.minusDays(2),
            today.minusDays(1),
            today
        )
        val summary = StreakCalculator.calculate(dates, today)
        assertEquals(3, summary.currentStreak)
        assertEquals(4, summary.longestStreak)
        assertTrue(summary.completedToday)
        assertFalse(summary.lostStreakYesterday)
    }

    @Test
    fun flagsGentleResetWhenPreviousStreakMissedYesterday() {
        val today = LocalDate.of(2026, 11, 25)
        val dates = setOf(today.minusDays(3), today.minusDays(2))
        val summary = StreakCalculator.calculate(dates, today)
        assertEquals(0, summary.currentStreak)
        assertEquals(2, summary.longestStreak)
        assertFalse(summary.completedToday)
        assertTrue(summary.lostStreakYesterday)
    }
}
