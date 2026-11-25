package com.paperflight.app.data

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
import com.paperflight.app.domain.AppUsageEntry
import com.paperflight.app.domain.DailyUsageSnapshot
import com.paperflight.app.domain.InstalledAppInfo
import com.paperflight.app.domain.ScrollReportAvailability
import com.paperflight.app.domain.ScrollSessionAnalyzer
import com.paperflight.app.domain.ScrollSessionEvent
import com.paperflight.app.domain.UnlockCountResult
import com.paperflight.app.domain.UsageAnalyzerHelper
import com.paperflight.app.domain.UsageBucketCategory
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
        const val PREFS_NAME = "paperflight_usage_prefs"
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

        val rawStats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDayMs, nowMs)
            .orEmpty()

        val aggregatedByPkg = mutableMapOf<String, Long>()
        for (stat in rawStats) {
            val fg = stat.totalTimeInForeground
            if (fg > 0L && stat.packageName != context.packageName) {
                aggregatedByPkg[stat.packageName] = (aggregatedByPkg[stat.packageName] ?: 0L) + fg
            }
        }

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
        dailyTotals[today] = totalTodayMs

        // Backfill recent days from Android's daily buckets if not already stored locally
        for (offset in 1..13) {
            val d = today.minusDays(offset.toLong())
            if (d !in dailyTotals) {
                val dStart = d.atStartOfDay(zone).toInstant().toEpochMilli()
                val dEnd = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val dayStats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dStart, dEnd).orEmpty()
                val daySum = dayStats
                    .filter { it.packageName != context.packageName && it.firstTimeStamp >= dStart - 3_600_000L }
                    .sumOf { it.totalTimeInForeground }
                if (daySum > 0L) {
                    dailyTotals[d] = daySum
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
            weeklyComparison = weekly
        )
    }

    fun getCurrentForegroundPackage(lookbackMs: Long = 10_000L): String? {
        if (!hasUsageAccess()) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val nowMs = System.currentTimeMillis()
        val events = usm.queryEvents(nowMs - lookbackMs, nowMs) ?: return null
        val event = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION")
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            ) {
                lastPkg = event.packageName
            }
        }
        return lastPkg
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
