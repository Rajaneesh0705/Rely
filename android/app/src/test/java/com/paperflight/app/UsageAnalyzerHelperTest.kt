package com.paperflight.app

import com.paperflight.app.domain.AppUsageEntry
import com.paperflight.app.domain.UsageAnalyzerHelper
import com.paperflight.app.domain.UsageBucketCategory
import com.paperflight.app.domain.UsageFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class UsageAnalyzerHelperTest {
    @Test
    fun filtersAppsByCategoryAndQuery() {
        val apps = listOf(
            AppUsageEntry("com.instagram.android", "Instagram", 3_600_000L, UsageBucketCategory.DISTRACTING),
            AppUsageEntry("com.notion.id", "Notion", 1_800_000L, UsageBucketCategory.PRODUCTIVE),
            AppUsageEntry("com.android.settings", "Settings", 600_000L, UsageBucketCategory.OTHER)
        )

        assertEquals(1, UsageAnalyzerHelper.filterApps(apps, "", UsageFilter.DISTRACTING).size)
        assertEquals(1, UsageAnalyzerHelper.filterApps(apps, "not", UsageFilter.PRODUCTIVE).size)
        assertEquals(0, UsageAnalyzerHelper.filterApps(apps, "not", UsageFilter.DISTRACTING).size)
    }

    @Test
    fun weeklyComparisonOmitsDeltaOnFirstWeekAndComputesDeltaWhenPriorWeekExists() {
        val today = LocalDate.of(2026, 11, 25)
        val firstWeekMap = mapOf(
            today to 3_600_000L,
            today.minusDays(1) to 1_800_000L
        )
        val firstWeek = UsageAnalyzerHelper.computeWeeklyComparison(firstWeekMap, today)
        assertEquals(5_400_000L, firstWeek.thisWeekTotalMs)
        assertNull(firstWeek.previousWeekTotalMs)
        assertNull(firstWeek.deltaMs)

        val twoWeeksMap = firstWeekMap + mapOf(
            today.minusDays(7) to 7_200_000L
        )
        val secondWeek = UsageAnalyzerHelper.computeWeeklyComparison(twoWeeksMap, today)
        assertEquals(5_400_000L, secondWeek.thisWeekTotalMs)
        assertEquals(7_200_000L, secondWeek.previousWeekTotalMs)
        assertEquals(-1_800_000L, secondWeek.deltaMs)
        assertEquals("-30m", UsageAnalyzerHelper.formatSignedDelta(secondWeek.deltaMs!!))
    }
}
