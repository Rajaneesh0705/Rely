package com.rely.app

import com.rely.app.domain.DefaultAppLimits
import com.rely.app.domain.FeedEventSignal
import com.rely.app.domain.ShortFormFeedDetector
import com.rely.app.domain.ShortFormTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShortFormFeedDetectorTest {
    @Test
    fun ignoresNonFeedBrowsingAndDeduplicatesSameItem() {
        val detector = ShortFormFeedDetector()

        // Browsing YouTube Home (no Shorts container) -> ignored
        assertNull(
            detector.onEvent(
                FeedEventSignal(
                    packageName = DefaultAppLimits.YOUTUBE_PACKAGE,
                    isScrollEvent = true,
                    fromIndex = 2,
                    hasShortsOrReelsContainer = false,
                    activeItemSignature = "home_2",
                    timestampMs = 1_000L
                )
            )
        )

        // First Shorts item becomes active -> counted once
        assertEquals(
            ShortFormTarget.YOUTUBE_SHORTS,
            detector.onEvent(
                FeedEventSignal(
                    packageName = DefaultAppLimits.YOUTUBE_PACKAGE,
                    isScrollEvent = true,
                    fromIndex = 0,
                    hasShortsOrReelsContainer = true,
                    activeItemSignature = "shorts_0",
                    timestampMs = 2_000L
                )
            )
        )

        // Repeated UI/layout event for same item -> deduplicated
        assertNull(
            detector.onEvent(
                FeedEventSignal(
                    packageName = DefaultAppLimits.YOUTUBE_PACKAGE,
                    isScrollEvent = false,
                    fromIndex = 0,
                    hasShortsOrReelsContainer = true,
                    activeItemSignature = "shorts_0",
                    timestampMs = 4_000L
                )
            )
        )

        // Scrolling to next Shorts item -> counted
        assertEquals(
            ShortFormTarget.YOUTUBE_SHORTS,
            detector.onEvent(
                FeedEventSignal(
                    packageName = DefaultAppLimits.YOUTUBE_PACKAGE,
                    isScrollEvent = true,
                    fromIndex = 1,
                    hasShortsOrReelsContainer = true,
                    activeItemSignature = "shorts_1",
                    timestampMs = 5_000L
                )
            )
        )
    }

    @Test
    fun detectsInstagramReelsTransitions() {
        val detector = ShortFormFeedDetector()
        assertEquals(
            ShortFormTarget.INSTAGRAM_REELS,
            detector.onEvent(
                FeedEventSignal(
                    packageName = DefaultAppLimits.INSTAGRAM_PACKAGE,
                    isScrollEvent = true,
                    fromIndex = 0,
                    hasShortsOrReelsContainer = true,
                    activeItemSignature = "clips_0",
                    timestampMs = 1_000L
                )
            )
        )
    }

    @Test
    fun elapsedTimeAloneAddsZeroAndEachNewItemAddsExactlyOne() {
        val detector = ShortFormFeedDetector()

        // First active Reel -> +1
        assertEquals(
            ShortFormTarget.INSTAGRAM_REELS,
            detector.onEvent(
                FeedEventSignal(
                    packageName = DefaultAppLimits.INSTAGRAM_PACKAGE,
                    isScrollEvent = false,
                    fromIndex = -1,
                    hasShortsOrReelsContainer = true,
                    activeItemSignature = "reel_A",
                    timestampMs = 1_000L
                )
            )
        )

        // 10 minutes pass with repeated events for the same active item -> 0
        for (minute in 1..10) {
            assertNull(
                detector.onEvent(
                    FeedEventSignal(
                        packageName = DefaultAppLimits.INSTAGRAM_PACKAGE,
                        isScrollEvent = false,
                        fromIndex = -1,
                        hasShortsOrReelsContainer = true,
                        activeItemSignature = "reel_A",
                        timestampMs = 1_000L + minute * 60_000L
                    )
                )
            )
        }

        // No reliable item signal (no scroll index, null signature) even after elapsed time -> 0
        assertNull(
            detector.onEvent(
                FeedEventSignal(
                    packageName = DefaultAppLimits.INSTAGRAM_PACKAGE,
                    isScrollEvent = false,
                    fromIndex = -1,
                    hasShortsOrReelsContainer = true,
                    activeItemSignature = null,
                    timestampMs = 700_000L
                )
            )
        )

        // New active item -> +1
        assertEquals(
            ShortFormTarget.INSTAGRAM_REELS,
            detector.onEvent(
                FeedEventSignal(
                    packageName = DefaultAppLimits.INSTAGRAM_PACKAGE,
                    isScrollEvent = true,
                    fromIndex = 1,
                    hasShortsOrReelsContainer = true,
                    activeItemSignature = "reel_B",
                    timestampMs = 701_000L
                )
            )
        )

        // Banking or third-party app -> 0
        assertNull(
            detector.onEvent(
                FeedEventSignal(
                    packageName = "com.snapwork.hdfc",
                    isScrollEvent = true,
                    fromIndex = 2,
                    hasShortsOrReelsContainer = true,
                    activeItemSignature = "bank_0",
                    timestampMs = 705_000L
                )
            )
        )
    }
}
