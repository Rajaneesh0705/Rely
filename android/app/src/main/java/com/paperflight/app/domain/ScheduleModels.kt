package com.paperflight.app.domain

import java.time.DayOfWeek

data class FocusSchedule(
    val id: String,
    val title: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysOfWeek: Set<DayOfWeek>,
    val focusMode: FocusMode = FocusMode.POMODORO,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val maxBreaks: Int = 2,
    val blockedPackages: Set<String> = setOf(
        "com.google.android.youtube",
        "com.instagram.android"
    ),
    val isEnabled: Boolean = true,
    val isStarter: Boolean = false
)

object StarterSchedules {
    private val weekdays = setOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY
    )

    fun createDefaults(): List<FocusSchedule> = listOf(
        FocusSchedule(
            id = "starter_morning_study",
            title = "Morning Study",
            startMinuteOfDay = 6 * 60,
            endMinuteOfDay = 8 * 60,
            daysOfWeek = weekdays,
            focusMode = FocusMode.POMODORO,
            focusMinutes = 25,
            breakMinutes = 5,
            maxBreaks = 2,
            isEnabled = true,
            isStarter = true
        ),
        FocusSchedule(
            id = "starter_afternoon_study",
            title = "Afternoon Study",
            startMinuteOfDay = 14 * 60,
            endMinuteOfDay = 16 * 60,
            daysOfWeek = weekdays,
            focusMode = FocusMode.TIMER,
            focusMinutes = 45,
            breakMinutes = 10,
            maxBreaks = 1,
            isEnabled = false,
            isStarter = true
        ),
        FocusSchedule(
            id = "starter_evening_study",
            title = "Evening Study",
            startMinuteOfDay = 18 * 60,
            endMinuteOfDay = 20 * 60,
            daysOfWeek = weekdays,
            focusMode = FocusMode.POMODORO,
            focusMinutes = 25,
            breakMinutes = 5,
            maxBreaks = 2,
            isEnabled = true,
            isStarter = true
        ),
        FocusSchedule(
            id = "starter_night_study",
            title = "Night Study",
            startMinuteOfDay = 20 * 60,
            endMinuteOfDay = 22 * 60,
            daysOfWeek = weekdays,
            focusMode = FocusMode.TIMER,
            focusMinutes = 50,
            breakMinutes = 10,
            maxBreaks = 1,
            isEnabled = false,
            isStarter = true
        )
    )
}
