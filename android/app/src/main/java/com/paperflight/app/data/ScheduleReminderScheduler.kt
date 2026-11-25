package com.paperflight.app.data

import com.paperflight.app.domain.FocusSchedule

/**
 * Platform-agnostic abstraction for schedule reminders.
 * Native Android AlarmManager / POST_NOTIFICATIONS and iOS UNUserNotificationCenter
 * wiring will plug into this interface in a later platform-integration step.
 */
interface ScheduleReminderScheduler {
    fun syncSchedules(schedules: List<FocusSchedule>)
    fun activeReminderCount(): Int
    fun statusNote(): String
}

class LocalScheduleReminderStub : ScheduleReminderScheduler {
    private var syncedIds: List<String> = emptyList()

    override fun syncSchedules(schedules: List<FocusSchedule>) {
        syncedIds = schedules.filter { it.isEnabled }.map { it.id }
    }

    override fun activeReminderCount(): Int = syncedIds.size

    override fun statusNote(): String =
        "Local reminder plan synced for ${syncedIds.size} enabled schedule(s). OS notification alarms require POST_NOTIFICATIONS & AlarmManager wiring."
}
