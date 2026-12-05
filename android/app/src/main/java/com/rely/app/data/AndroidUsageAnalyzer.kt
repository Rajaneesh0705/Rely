package com.rely.app.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.rely.app.domain.AppUsageEntry
import com.rely.app.domain.DailyUsageSnapshot
import com.rely.app.domain.InstalledAppInfo
import com.rely.app.domain.RawUsageEvent
import com.rely.app.domain.ScrollReportAvailability
import com.rely.app.domain.ScrollSessionAnalyzer
import com.rely.app.domain.ScrollSessionEvent
import com.rely.app.domain.UnlockCountResult
import com.rely.app.domain.UsageAnalyzerHelper
import com.rely.app.domain.UsageBucketCategory
import com.rely.app.domain.UsageEventAggregator
import com.rely.app.domain.UsageEventKind
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

class UsagePreferencesStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadCategoryOverrides(): Map<String, UsageBucketCategory> {
        val raw = prefs.getString(KEY_CATEGORY_OVERRIDES, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    runCatching { UsageBucketCategory.valueOf(obj.getString(key)) }
                        .getOrNull()?.let { put(key, it) }
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun setCategoryOverride(packageName: String, category: UsageBucketCategory) {
        val updated = loadCategoryOverrides().toMutableMap()
        updated[packageName] = category
        val obj = JSONObject()
        updated.forEach { (k, v) -> obj.put(k, v.name) }
        prefs.edit().putString(KEY_CATEGORY_OVERRIDES, obj.toString()).apply()
    }

    fun loadDailyTotals(): Map<LocalDate, Long> {
        val raw = prefs.getString(KEY_DAILY_TOTALS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { dateStr ->
                    val date = runCatching { LocalDate.parse(dateStr) }.getOrNull()
                    if (date != null) put(date, obj.getLong(dateStr))
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveDailyTotals(totals: Map<LocalDate, Long>) {
        val cutoff = LocalDate.now(ZoneId.systemDefault()).minusDays(30)
        val obj = JSONObject()
        totals.filterKeys { !it.isBefore(cutoff) }.forEach { (date, ms) ->
            obj.put(date.toString(), ms)
        }
        prefs.edit().putString(KEY_DAILY_TOTALS, obj.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "rely_usage_prefs"
        const val KEY_CATEGORY_OVERRIDES = "category_overrides_json"
        const val KEY_DAILY_TOTALS = "daily_totals_json"
    }
}

class AndroidUsageAnalyzer(
    private val context: Context,
    private val storage: UsagePreferencesStorage
) {
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(context)

    fun listLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                InstalledAppInfo(packageName = pkg, appName = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase() }
    }

    fun loadTodaySnapshot(today: LocalDate = LocalDate.now(ZoneId.systemDefault())): DailyUsageSnapshot? {
        if (!hasUsageAccess()) return null

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null

        val zone = ZoneId.systemDefault()
        val startOfDayMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMs = System.currentTimeMillis()

        val aggregatedResult = queryForegroundUsageFromEvents(
            usm = usm,
            windowStartMs = startOfDayMs,
            windowEndMs = nowMs
        )
        val aggregatedByPkg = aggregatedResult.first
        val eventsUnavailableNote = aggregatedResult.second

        val pm = context.packageManager
        val overrides = storage.loadCategoryOverrides()

        val entries = aggregatedByPkg.entries
            .map { (pkg, fgMs) ->
                val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                val label = appInfo?.let { pm.getApplicationLabel(it).toString() } ?: pkg
                val overrideCat = overrides[pkg]
                val resolvedCat = overrideCat ?: UsageAnalyzerHelper.mapAndroidCategory(
                    appCategory = appInfo?.category ?: ApplicationInfo.CATEGORY_UNDEFINED,
                    packageName = pkg
                )
                AppUsageEntry(
                    packageName = pkg,
                    appName = label,
                    totalForegroundMs = fgMs,
                    category = resolvedCat,
                    isUserCategorized = overrideCat != null
                )
            }
            .sortedByDescending { it.totalForegroundMs }

        val totalTodayMs = entries.sumOf { it.totalForegroundMs }
        val dailyTotals = storage.loadDailyTotals().toMutableMap()
        if (eventsUnavailableNote == null) {
            dailyTotals[today] = totalTodayMs
        }

        // For older days not yet persisted locally, only populate from UsageEvents if Android
        // still retains event history for that day. Never mix in INTERVAL_DAILY bucket totals
        // or invent totals when event history has been purged.
        for (offset in 1..6) {
            val d = today.minusDays(offset.toLong())
            if (d !in dailyTotals) {
                val dStart = d.atStartOfDay(zone).toInstant().toEpochMilli()
                val dEnd = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val (pastMap, pastNote) = queryForegroundUsageFromEvents(usm, dStart, dEnd, requireEventInsideWindow = true)
                if (pastNote == null && pastMap.isNotEmpty()) {
                    dailyTotals[d] = pastMap.values.sum()
                }
            }
        }
        storage.saveDailyTotals(dailyTotals)

        val unlockCount = queryUnlockCount(usm, startOfDayMs, nowMs)
        val weekly = UsageAnalyzerHelper.computeWeeklyComparison(dailyTotals, today)

        return DailyUsageSnapshot(
            totalPhoneUsageMs = totalTodayMs,
            apps = entries,
            unlockCount = unlockCount,
            weeklyComparison = weekly,
            dataNote = eventsUnavailableNote
        )
    }

    private fun queryForegroundUsageFromEvents(
        usm: UsageStatsManager,
        windowStartMs: Long,
        windowEndMs: Long,
        requireEventInsideWindow: Boolean = false
    ): Pair<Map<String, Long>, String?> {
        val lookbackMs = 12 * 3_600_000L
        val events = usm.queryEvents((windowStartMs - lookbackMs).coerceAtLeast(0L), windowEndMs)
            ?: return emptyMap<String, Long>() to "Usage events are unavailable right now (unlock your device or verify Usage Access)."

        val rawEvents = mutableListOf<RawUsageEvent>()
        var hasEventInsideWindow = false
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.timeStamp in windowStartMs..windowEndMs) {
                hasEventInsideWindow = true
            }
            @Suppress("DEPRECATION")
            val kind = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED,
                UsageEvents.Event.MOVE_TO_FOREGROUND -> UsageEventKind.FOREGROUND_START
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.MOVE_TO_BACKGROUND,
                UsageEvents.Event.ACTIVITY_STOPPED -> UsageEventKind.FOREGROUND_END
                UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                UsageEvents.Event.KEYGUARD_SHOWN,
                UsageEvents.Event.DEVICE_SHUTDOWN -> UsageEventKind.SCREEN_OFF_OR_LOCK
                else -> null
            }
            if (kind != null) {
                rawEvents.add(
                    RawUsageEvent(
                        packageName = event.packageName.orEmpty(),
                        kind = kind,
                        timestampMs = event.timeStamp,
                        className = event.className.orEmpty()
                    )
                )
            }
        }

        if (requireEventInsideWindow && !hasEventInsideWindow) {
            return emptyMap<String, Long>() to "Event history not retained for this day."
        }

        val aggregated = UsageEventAggregator.aggregateForInterval(
            events = rawEvents,
            windowStartMs = windowStartMs,
            windowEndMs = windowEndMs,
            selfPackageName = context.packageName
        )
        return aggregated to null
    }

    fun getCurrentForegroundPackage(lookbackMs: Long = 6 * 3_600_000L): String? {
        if (!hasUsageAccess()) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val nowMs = System.currentTimeMillis()
        val events = usm.queryEvents((nowMs - lookbackMs).coerceAtLeast(0L), nowMs) ?: return null
        val event = UsageEvents.Event()
        var activePkg: String? = null
        val activeClasses = mutableSetOf<String>()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val clsKey = event.className.orEmpty().ifBlank { "_default_" }
            @Suppress("DEPRECATION")
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED,
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    val pkg = event.packageName
                    if (pkg != activePkg) {
                        activePkg = pkg
                        activeClasses.clear()
                    }
                    activeClasses.add(clsKey)
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.MOVE_TO_BACKGROUND,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    if (activePkg == event.packageName) {
                        activeClasses.remove(clsKey)
                        if (activeClasses.isEmpty()) {
                            activePkg = null
                        }
                    }
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                UsageEvents.Event.KEYGUARD_SHOWN,
                UsageEvents.Event.DEVICE_SHUTDOWN -> {
                    activePkg = null
                    activeClasses.clear()
                }
            }
        }
        return activePkg
    }

    private fun queryUnlockCount(
        usm: UsageStatsManager,
        startOfDayMs: Long,
        nowMs: Long
    ): UnlockCountResult {
        val events = usm.queryEvents(startOfDayMs, nowMs)
            ?: return UnlockCountResult.Unavailable(
                "Usage events are unavailable before first device unlock or when restricted by the OS."
            )
        val event = UsageEvents.Event()
        var keyguardHiddenCount = 0
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.KEYGUARD_HIDDEN) {
                keyguardHiddenCount++
            }
        }
        return UnlockCountResult.AvailableEstimate(
            count = keyguardHiddenCount,
            note = "Estimated from Android UsageEvents.KEYGUARD_HIDDEN; may differ slightly with Smart Lock or no-PIN wakeups."
        )
    }

    fun analyzeTodayScrollSessions(
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): ScrollReportAvailability {
        if (!hasUsageAccess()) {
            return ScrollReportAvailability.Unavailable(
                "Grant Usage Access in Limits or Insights to calculate peak scrolling periods and longest sessions."
            )
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return ScrollReportAvailability.Unavailable("UsageStatsManager unavailable on this device.")

        val zone = ZoneId.systemDefault()
        val startOfDayMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMs = System.currentTimeMillis()
        val events = usm.queryEvents(startOfDayMs, nowMs)
            ?: return ScrollReportAvailability.Unavailable(
                "Usage events are unavailable before first device unlock or when restricted by the OS."
            )

        val pm = context.packageManager
        val activeStartByPkg = mutableMapOf<String, Long>()
        val sessions = mutableListOf<ScrollSessionEvent>()
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg !in ScrollSessionAnalyzer.scrollTargetPackages) continue

            @Suppress("DEPRECATION")
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED,
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    activeStartByPkg.putIfAbsent(pkg, event.timeStamp)
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val started = activeStartByPkg.remove(pkg)
                    if (started != null && event.timeStamp > started) {
                        val label = runCatching {
                            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                        }.getOrDefault(pkg)
                        sessions.add(ScrollSessionEvent(pkg, label, started, event.timeStamp))
                    }
                }
            }
        }

        // Close any still-open foreground session up to nowMs
        activeStartByPkg.forEach { (pkg, started) ->
            if (nowMs > started) {
                val label = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                sessions.add(ScrollSessionEvent(pkg, label, started, nowMs))
            }
        }

        return ScrollSessionAnalyzer.analyze(sessions, zone)
    }
}
