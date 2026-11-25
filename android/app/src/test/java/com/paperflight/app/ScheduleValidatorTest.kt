package com.paperflight.app

import com.paperflight.app.domain.FocusSchedule
import com.paperflight.app.domain.ScheduleValidationResult
import com.paperflight.app.domain.ScheduleValidator
import com.paperflight.app.domain.StarterSchedules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class ScheduleValidatorTest {
    @Test
    fun starterSchedulesHaveFourValidEntries() {
        val starters = StarterSchedules.createDefaults()
        assertEquals(4, starters.size)
        // Enabled starter schedules (Morning 6-8, Evening 6-8) should not conflict
        val morning = starters.first { it.id == "starter_morning_study" }
        assertEquals(ScheduleValidationResult.Valid, ScheduleValidator.validate(morning, starters))
    }

    @Test
    fun rejectsInvalidTimeRangeAndDetectsOverlap() {
        val existing = StarterSchedules.createDefaults()
        val badRange = FocusSchedule(
            id = "custom_bad",
            title = "Bad",
            startMinuteOfDay = 10 * 60,
            endMinuteOfDay = 9 * 60,
            daysOfWeek = setOf(DayOfWeek.MONDAY)
        )
        assertTrue(ScheduleValidator.validate(badRange, existing) is ScheduleValidationResult.Invalid)

        val overlapping = FocusSchedule(
            id = "custom_overlap",
            title = "Early Sprint",
            startMinuteOfDay = 7 * 60,
            endMinuteOfDay = 9 * 60,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
            isEnabled = true
        )
        val result = ScheduleValidator.validate(overlapping, existing)
        assertTrue(result is ScheduleValidationResult.Invalid)
        val invalid = result as ScheduleValidationResult.Invalid
        assertEquals(1, invalid.conflicts.size)
        assertEquals("starter_morning_study", invalid.conflicts.first().conflictingSchedule.id)
    }
}
