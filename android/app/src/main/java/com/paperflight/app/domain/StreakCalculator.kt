package com.paperflight.app.domain

import java.time.LocalDate

data class StreakSummary(
    val currentStreak: Int,
    val longestStreak: Int,
    val completedToday: Boolean,
    val totalCompletedDays: Int,
    val lostStreakYesterday: Boolean
)

object StreakCalculator {
    fun calculate(completedDates: Set<LocalDate>, today: LocalDate): StreakSummary {
        if (completedDates.isEmpty()) {
            return StreakSummary(
                currentStreak = 0,
                longestStreak = 0,
                completedToday = false,
                totalCompletedDays = 0,
                lostStreakYesterday = false
            )
        }

        val completedToday = today in completedDates
        var cursor = if (completedToday) today else today.minusDays(1)
        var current = 0
        while (cursor in completedDates) {
            current++
            cursor = cursor.minusDays(1)
        }

        val sorted = completedDates.sorted()
        var longest = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in sorted) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            if (run > longest) longest = run
            prev = d
        }

        val lostYesterday = !completedToday && current == 0 && completedDates.isNotEmpty()

        return StreakSummary(
            currentStreak = current,
            longestStreak = longest,
            completedToday = completedToday,
            totalCompletedDays = completedDates.size,
            lostStreakYesterday = lostYesterday
        )
    }
}
