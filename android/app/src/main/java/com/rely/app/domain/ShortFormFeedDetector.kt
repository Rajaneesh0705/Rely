package com.rely.app.domain

enum class ShortFormTarget {
    YOUTUBE_SHORTS,
    INSTAGRAM_REELS
}

data class FeedEventSignal(
    val packageName: String,
    val isScrollEvent: Boolean,
    val fromIndex: Int,
    val hasShortsOrReelsContainer: Boolean,
    val activeItemSignature: String?,
    val timestampMs: Long
)

/**
 * Detects when a new short-form video item becomes active inside YouTube Shorts
 * or Instagram Reels while deduplicating repeated layout/playback UI events.
 * Keeps no titles, captions, or content in persistent storage.
 */
class ShortFormFeedDetector {
    private var lastTarget: ShortFormTarget? = null
    private var lastFromIndex: Int = -1
    private var lastSignature: String? = null
    private var lastCountedAtMs: Long = 0L

    fun onEvent(signal: FeedEventSignal): ShortFormTarget? {
        if (!signal.hasShortsOrReelsContainer) {
            return null
        }
        val target = when (signal.packageName) {
            DefaultAppLimits.YOUTUBE_PACKAGE -> ShortFormTarget.YOUTUBE_SHORTS
            DefaultAppLimits.INSTAGRAM_PACKAGE -> ShortFormTarget.INSTAGRAM_REELS
            else -> return null
        }

        val sig = signal.activeItemSignature?.takeIf { it.isNotBlank() }
        val elapsed = signal.timestampMs - lastCountedAtMs
        val indexChanged = signal.isScrollEvent &&
            signal.fromIndex >= 0 &&
            (target != lastTarget || signal.fromIndex != lastFromIndex) &&
            elapsed >= 500L

        val signatureChanged = sig != null &&
            (target != lastTarget || sig != lastSignature) &&
            elapsed >= 900L

        if (!indexChanged && !signatureChanged) {
            return null
        }

        lastTarget = target
        if (signal.fromIndex >= 0) lastFromIndex = signal.fromIndex
        if (sig != null) lastSignature = sig
        lastCountedAtMs = signal.timestampMs
        return target
    }

    fun reset() {
        lastTarget = null
        lastFromIndex = -1
        lastSignature = null
        lastCountedAtMs = 0L
    }
}
