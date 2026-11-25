package com.paperflight.app.domain

import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

data class ScheduleConflict(
    val conflictingSchedule: FocusSchedule,
    val overlappingDays: Set<DayOfWeek>
) {
    fun describe(): String {
        val dayLabels = overlappingDays
            .sortedBy { it.value }
            .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.US) }
        val range = "${formatMinutes(conflictingSchedule.startMinuteOfDay)}–${formatMinutes(conflictingSchedule.endMinuteOfDay)}"
        return "Overlaps with \"${conflictingSchedule.title}\" ($range) on $dayLabels"
    }
}

sealed class ScheduleValidationResult {
    data object Valid : ScheduleValidationResult()
    data class Invalid(val errors: List<String>, val conflicts: List<ScheduleConflict>) : ScheduleValidationResult()
}

object ScheduleValidator {
    fun validate(
        candidate: FocusSchedule,
        existingSchedules: List<FocusSchedule>
    ): ScheduleValidationResult {
        val errors = mutableListOf<String>()

        if (candidate.title.isBlank()) {
            errors.add("Schedule title cannot be empty.")
        }
        if (candidate.daysOfWeek.isEmpty()) {
            errors.add("Select at least one day of the week.")
        }
        if (candidate.startMinuteOfDay !in 0..1439 || candidate.endMinuteOfDay !in 1..1440) {
            errors.add("Start and end times must fall within the 24-hour day.")
        } else if (candidate.endMinuteOfDay <= candidate.startMinuteOfDay) {
            errors.add("End time must be after start time.")
        }
        if (candidate.focusMinutes !in 1..240) {
            errors.add("Focus interval must be between 1 and 240 minutes.")
        }
        if (candidate.breakMinutes !in 1..60) {
            errors.add("Break duration must be between 1 and 60 minutes.")
        }
        if (candidate.maxBreaks !in 0..6) {
            errors.add("Allowed breaks must be between 0 and 6.")
        }

        val conflicts = if (candidate.isEnabled && errors.isEmpty()) {
            findConflicts(candidate, existingSchedules)
        } else {
            emptyList()
        }

        return if (errors.isEmpty() && conflicts.isEmpty()) {
            ScheduleValidationResult.Valid
        } else {
            ScheduleValidationResult.Invalid(errors, conflicts)
        }
    }

    fun findConflicts(
        candidate: FocusSchedule,
        existingSchedules: List<FocusSchedule>
    ): List<ScheduleConflict> {
        if (!candidate.isEnabled) return emptyList()
        return existingSchedules.mapNotNull { other ->
            if (other.id == candidate.id || !other.isEnabled) return@mapNotNull null
            val sharedDays = candidate.daysOfWeek.intersect(other.daysOfWeek)
            if (sharedDays.isEmpty()) return@mapNotNull null
            val overlaps = candidate.startMinuteOfDay < other.endMinuteOfDay &&
                other.startMinuteOfDay < candidate.endMinuteOfDay
            if (overlaps) ScheduleConflict(other, sharedDays) else null
        }
    }
}

fun formatMinutes(minuteOfDay: Int): String {
    val clamped = minuteOfDay.coerceIn(0, 1440)
    val hour24 = (clamped / 60) % 24
    val minute = clamped % 60
    val period = if (hour24 < 12) "AM" else "PM"
    val hour12 = when (val h = hour24 % 12) {
        0 -> 12
        else -> h
    }
    return "%d:%02d %s".format(Locale.US, hour12, minute, period)
}
