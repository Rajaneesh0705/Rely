package com.rely.app.domain

import android.content.pm.ApplicationInfo
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

enum class UsageBucketCategory(val label: String) {
    DISTRACTING("Distracting"),
    PRODUCTIVE("Productive"),
    OTHER("Other")
}

enum class UsageFilter(val label: String) {
    ALL("All"),
    DISTRACTING("Distracting"),
    PRODUCTIVE("Productive"),
    OTHER("Other")
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String
)

data class AppUsageEntry(
    val packageName: String,
    val appName: String,
    val totalForegroundMs: Long,
    val category: UsageBucketCategory,
    val isUserCategorized: Boolean = false
)

sealed class UnlockCountResult {
    data class AvailableEstimate(val count: Int, val note: String) : UnlockCountResult()
    data class Unavailable(val reason: String) : UnlockCountResult()
}

data class WeeklyComparisonSummary(
    val thisWeekTotalMs: Long,
    val previousWeekTotalMs: Long?,
    val deltaMs: Long?,
    val thisWeekDaysCount: Int = 7,
    val previousWeekDaysCount: Int = 0,
    val isHistoryPartial: Boolean = false
)

data class DailyUsageSnapshot(
    val totalPhoneUsageMs: Long,
    val apps: List<AppUsageEntry>,
    val unlockCount: UnlockCountResult,
    val weeklyComparison: WeeklyComparisonSummary,
    val dataNote: String? = null
)

object UsageAnalyzerHelper {
    private val knownDistractingPackages = setOf(
        "com.google.android.youtube",
        "com.instagram.android",
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.zhiliaoapp.musically",
        "com.snapchat.android",
        "com.facebook.katana"
    )

    fun mapAndroidCategory(appCategory: Int, packageName: String): UsageBucketCategory {
        if (packageName in knownDistractingPackages) return UsageBucketCategory.DISTRACTING
        return when (appCategory) {
            ApplicationInfo.CATEGORY_GAME,
            ApplicationInfo.CATEGORY_SOCIAL,
            ApplicationInfo.CATEGORY_VIDEO -> UsageBucketCategory.DISTRACTING
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> UsageBucketCategory.PRODUCTIVE
            else -> UsageBucketCategory.OTHER
        }
    }

    fun filterApps(
        apps: List<AppUsageEntry>,
        query: String,
        filter: UsageFilter
    ): List<AppUsageEntry> {
        val trimmed = query.trim()
        return apps.filter { entry ->
            val matchesFilter = when (filter) {
                UsageFilter.ALL -> true
                UsageFilter.DISTRACTING -> entry.category == UsageBucketCategory.DISTRACTING
                UsageFilter.PRODUCTIVE -> entry.category == UsageBucketCategory.PRODUCTIVE
                UsageFilter.OTHER -> entry.category == UsageBucketCategory.OTHER
            }
            val matchesQuery = trimmed.isEmpty() ||
                entry.appName.contains(trimmed, ignoreCase = true) ||
                entry.packageName.contains(trimmed, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    /**
     * Computes 7-day total for [today-6..today] and compares against [today-13..today-7]
     * only if at least one day of prior-week history exists.
     */
    fun computeWeeklyComparison(
        dailyTotalsByDate: Map<LocalDate, Long>,
        today: LocalDate
    ): WeeklyComparisonSummary {
        var thisWeek = 0L
        var thisWeekDays = 0
        for (offset in 0..6) {
            val v = dailyTotalsByDate[today.minusDays(offset.toLong())]
            if (v != null) {
                thisWeek += v
                thisWeekDays++
            }
        }

        var prevWeekDays = 0
        var prevWeek = 0L
        for (offset in 7..13) {
            val date = today.minusDays(offset.toLong())
            val value = dailyTotalsByDate[date]
            if (value != null) {
                prevWeekDays++
                prevWeek += value
            }
        }

        return if (prevWeekDays > 0) {
            WeeklyComparisonSummary(
                thisWeekTotalMs = thisWeek,
                previousWeekTotalMs = prevWeek,
                deltaMs = thisWeek - prevWeek,
                thisWeekDaysCount = thisWeekDays,
                previousWeekDaysCount = prevWeekDays,
                isHistoryPartial = thisWeekDays < 7 || prevWeekDays < 7
            )
        } else {
            WeeklyComparisonSummary(
                thisWeekTotalMs = thisWeek,
                previousWeekTotalMs = null,
                deltaMs = null,
                thisWeekDaysCount = thisWeekDays,
                previousWeekDaysCount = 0,
                isHistoryPartial = thisWeekDays < 7
            )
        }
    }

    fun formatHoursMinutes(durationMs: Long): String {
        val totalMinutes = (durationMs / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    fun formatSignedDelta(deltaMs: Long): String {
        val sign = if (deltaMs >= 0) "+" else "-"
        return "$sign${formatHoursMinutes(abs(deltaMs))}"
    }
}
