package com.rely.app.domain

enum class UsageEventKind {
    FOREGROUND_START,
    FOREGROUND_END,
    SCREEN_OFF_OR_LOCK
}

data class RawUsageEvent(
    val packageName: String,
    val kind: UsageEventKind,
    val timestampMs: Long,
    val className: String = ""
)

/**
 * Pure event-stream foreground aggregator.
 * Clips intervals strictly to [windowStartMs, windowEndMs], handles pre-window foreground apps,
 * multi-activity transitions within the same package, screen-off/lock events, and incomplete
 * intervals still open at [windowEndMs] without double-counting.
 */
object UsageEventAggregator {

    fun aggregateForInterval(
        events: List<RawUsageEvent>,
        windowStartMs: Long,
        windowEndMs: Long,
        selfPackageName: String
    ): Map<String, Long> {
        if (windowEndMs <= windowStartMs || events.isEmpty()) return emptyMap()

        val sorted = events.sortedBy { it.timestampMs }
        val totals = mutableMapOf<String, Long>()
        var activePackage: String? = null
        var activeStartMs = 0L
        val activeClasses = mutableSetOf<String>()

        fun closeActive(endMs: Long) {
            val pkg = activePackage ?: return
            if (pkg != selfPackageName) {
                val clippedStart = maxOf(activeStartMs, windowStartMs)
                val clippedEnd = minOf(endMs, windowEndMs)
                if (clippedEnd > clippedStart) {
                    totals[pkg] = (totals[pkg] ?: 0L) + (clippedEnd - clippedStart)
                }
            }
            activePackage = null
            activeClasses.clear()
        }

        for (event in sorted) {
            if (event.timestampMs > windowEndMs) break
            val clsKey = event.className.ifBlank { "_default_" }
            when (event.kind) {
                UsageEventKind.FOREGROUND_START -> {
                    if (activePackage == event.packageName) {
                        activeClasses.add(clsKey)
                    } else {
                        if (activePackage != null) {
                            closeActive(event.timestampMs)
                        }
                        activePackage = event.packageName
                        activeStartMs = event.timestampMs
                        activeClasses.clear()
                        activeClasses.add(clsKey)
                    }
                }
                UsageEventKind.FOREGROUND_END -> {
                    if (activePackage == event.packageName) {
                        activeClasses.remove(clsKey)
                        if (activeClasses.isEmpty()) {
                            closeActive(event.timestampMs)
                        }
                    }
                }
                UsageEventKind.SCREEN_OFF_OR_LOCK -> {
                    if (activePackage != null) {
                        closeActive(event.timestampMs)
                    }
                }
            }
        }

        if (activePackage != null) {
            closeActive(windowEndMs)
        }

        return totals.filterValues { it > 0L }
    }
}
