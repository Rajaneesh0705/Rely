package com.paperflight.app

import com.paperflight.app.domain.AppLimitRule
import com.paperflight.app.domain.DailyResetPolicy
import com.paperflight.app.domain.DefaultAppLimits
import com.paperflight.app.domain.MAX_APP_LIMIT_MINUTES
import com.paperflight.app.domain.MilestoneEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AppLimitsAndCounterTest {
    @Test
    fun enforcesFourHourMaxLimitAndDefaultTargets() {
        val defaults = DefaultAppLimits.createDefaults()
        assertEquals(2, defaults.size)
        assertTrue(defaults.any { it.packageName == DefaultAppLimits.YOUTUBE_PACKAGE })
        assertTrue(defaults.any { it.packageName == DefaultAppLimits.INSTAGRAM_PACKAGE })

        val fourHours = AppLimitRule("com.example.app", "Example", MAX_APP_LIMIT_MINUTES)
        assertEquals(240, fourHours.dailyLimitMinutes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsLimitAboveFourHours() {
        AppLimitRule("com.example.app", "Example", 241)
    }

    @Test
    fun milestoneEvaluatorNeverRepeatsOrSkips() {
        assertNull(MilestoneEvaluator.nextCrossedMilestone(0, 49))
        assertEquals(50, MilestoneEvaluator.nextCrossedMilestone(0, 50))
        assertNull(MilestoneEvaluator.nextCrossedMilestone(50, 75))
        assertEquals(150, MilestoneEvaluator.nextCrossedMilestone(50, 155))
        assertEquals(350, MilestoneEvaluator.nextCrossedMilestone(300, 380))
        assertNull(MilestoneEvaluator.nextCrossedMilestone(350, 400))
    }

    @Test
    fun dailyResetDetectsCalendarOrTimezoneDayChange() {
        val today = LocalDate.of(2026, 11, 25)
        assertTrue(DailyResetPolicy.needsReset(null, today))
        assertTrue(DailyResetPolicy.needsReset("2026-11-24", today))
        assertFalse(DailyResetPolicy.needsReset("2026-11-25", today))
    }
}
