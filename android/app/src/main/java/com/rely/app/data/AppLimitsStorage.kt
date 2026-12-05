package com.rely.app.data

import android.content.Context
import com.rely.app.domain.AppBreakState
import com.rely.app.domain.AppLimitRule
import com.rely.app.domain.DailyResetPolicy
import com.rely.app.domain.DefaultAppLimits
import com.rely.app.domain.EssentialApps
import com.rely.app.domain.InstalledAppInfo
import com.rely.app.domain.MAX_APP_LIMIT_MINUTES
import com.rely.app.domain.ShortFormCounterState
import com.rely.app.domain.ShortFormTrackingMode
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

class AppLimitsStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateInflatedCounterOnce()
    }

    /**
     * Clears only the legacy inflated Shorts/Reels counter once while preserving
     * app limits, daily usage totals, and unlock history.
     */
    private fun migrateInflatedCounterOnce() {
        if (prefs.getBoolean(KEY_COUNTER_MIGRATED_V2, false)) return
        val today = LocalDate.now(ZoneId.systemDefault())
        val prevRaw = prefs.getString(KEY_COUNTER, null)
        val prevFallback = prevRaw?.let {
            runCatching { JSONObject(it).optBoolean("wholeAppFallbackAt350", false) }.getOrNull()
        } ?: false
        val reset = ShortFormCounterState(
            dateIso = today.toString(),
            shortsCount = 0,
            reelsCount = 0,
            lastCelebratedMilestone = 0,
            trackingMode = ShortFormTrackingMode.ESTIMATED_BY_SESSION,
            youtubeLearningMode = false,
            wholeAppFallbackAt350 = prevFallback
        )
        saveCounterState(reset)
        prefs.edit().putBoolean(KEY_COUNTER_MIGRATED_V2, true).apply()
    }

    fun loadLimits(): List<AppLimitRule> {
        val raw = prefs.getString(KEY_LIMITS, null)
        if (raw == null) {
            val defaults = DefaultAppLimits.createDefaults()
            saveLimits(defaults)
            return defaults
        }
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        AppLimitRule(
                            packageName = o.getString("packageName"),
                            appName = o.getString("appName"),
                            dailyLimitMinutes = o.getInt("dailyLimitMinutes").coerceIn(1, MAX_APP_LIMIT_MINUTES),
                            isEnabled = o.getBoolean("isEnabled"),
                            isDefaultShortFormTarget = o.optBoolean("isDefaultShortFormTarget", false),
                            breakDurationMinutes = o.optInt("breakDurationMinutes", 5).coerceIn(1, 30),
                            maxBreaksPerDay = o.optInt("maxBreaksPerDay", 2).coerceIn(0, 10)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            DefaultAppLimits.createDefaults()
        }
    }

    fun saveLimits(limits: List<AppLimitRule>) {
        val arr = JSONArray()
        limits.forEach { rule ->
            arr.put(JSONObject().apply {
                put("packageName", rule.packageName)
                put("appName", rule.appName)
                put("dailyLimitMinutes", rule.dailyLimitMinutes)
                put("isEnabled", rule.isEnabled)
                put("isDefaultShortFormTarget", rule.isDefaultShortFormTarget)
                put("breakDurationMinutes", rule.breakDurationMinutes)
                put("maxBreaksPerDay", rule.maxBreaksPerDay)
            })
        }
        prefs.edit().putString(KEY_LIMITS, arr.toString()).apply()
    }

    fun loadCounterState(today: LocalDate = LocalDate.now(ZoneId.systemDefault())): ShortFormCounterState {
        ensureCalendarReset(today)
        val raw = prefs.getString(KEY_COUNTER, null)
        if (raw == null) {
            val initial = ShortFormCounterState(dateIso = today.toString())
            saveCounterState(initial)
            return initial
        }
        return try {
            val o = JSONObject(raw)
            ShortFormCounterState(
                dateIso = o.getString("dateIso"),
                shortsCount = o.getInt("shortsCount"),
                reelsCount = o.getInt("reelsCount"),
                lastCelebratedMilestone = o.getInt("lastCelebratedMilestone"),
                trackingMode = ShortFormTrackingMode.valueOf(o.getString("trackingMode")),
                youtubeLearningMode = o.optBoolean("youtubeLearningMode", true),
                wholeAppFallbackAt350 = o.optBoolean("wholeAppFallbackAt350", false)
            )
        } catch (_: Exception) {
            ShortFormCounterState(dateIso = today.toString())
        }
    }

    fun saveCounterState(state: ShortFormCounterState) {
        val o = JSONObject().apply {
            put("dateIso", state.dateIso)
            put("shortsCount", state.shortsCount)
            put("reelsCount", state.reelsCount)
            put("lastCelebratedMilestone", state.lastCelebratedMilestone)
            put("trackingMode", state.trackingMode.name)
            put("youtubeLearningMode", state.youtubeLearningMode)
            put("wholeAppFallbackAt350", state.wholeAppFallbackAt350)
        }
        prefs.edit()
            .putString(KEY_COUNTER, o.toString())
            .putString(KEY_LAST_RESET_DATE, state.dateIso)
            .apply()
    }

    @Synchronized
    fun incrementShortFormCount(
        isYoutube: Boolean,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): ShortFormCounterState {
        val current = loadCounterState(today)
        val updated = if (isYoutube) {
            current.copy(shortsCount = current.shortsCount + 1)
        } else {
            current.copy(reelsCount = current.reelsCount + 1)
        }
        saveCounterState(updated)
        return updated
    }

    fun loadBreakStatesToday(today: LocalDate = LocalDate.now(ZoneId.systemDefault())): Map<String, AppBreakState> {
        ensureCalendarReset(today)
        val raw = prefs.getString(KEY_BREAK_STATES_TODAY, null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { pkg ->
                    val o = root.getJSONObject(pkg)
                    put(
                        pkg,
                        AppBreakState(
                            packageName = pkg,
                            breaksUsedToday = o.optInt("breaksUsedToday", 0).coerceAtLeast(0),
                            activeBreakUntilMs = o.optLong("activeBreakUntilMs", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun startAppBreak(
        packageName: String,
        durationMinutes: Int,
        maxBreaksPerDay: Int,
        nowMs: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): AppBreakState? {
        ensureCalendarReset(today)
        val states = loadBreakStatesToday(today).toMutableMap()
        val current = states[packageName] ?: AppBreakState(packageName)
        if (current.breaksUsedToday >= maxBreaksPerDay) return null
        val updated = current.copy(
            breaksUsedToday = current.breaksUsedToday + 1,
            activeBreakUntilMs = nowMs + durationMinutes.coerceAtLeast(1) * 60_000L
        )
        states[packageName] = updated
        saveBreakStates(states)
        return updated
    }

    private fun saveBreakStates(states: Map<String, AppBreakState>) {
        val root = JSONObject()
        states.forEach { (pkg, s) ->
            root.put(pkg, JSONObject().apply {
                put("breaksUsedToday", s.breaksUsedToday)
                put("activeBreakUntilMs", s.activeBreakUntilMs)
            })
        }
        prefs.edit().putString(KEY_BREAK_STATES_TODAY, root.toString()).apply()
    }

    fun loadBypassedPackagesToday(today: LocalDate = LocalDate.now(ZoneId.systemDefault())): Set<String> {
        ensureCalendarReset(today)
        return prefs.getStringSet(KEY_BYPASSED_TODAY, emptySet()) ?: emptySet()
    }

    fun markPackageBypassedToday(packageName: String, today: LocalDate = LocalDate.now(ZoneId.systemDefault())) {
        ensureCalendarReset(today)
        val current = (prefs.getStringSet(KEY_BYPASSED_TODAY, emptySet()) ?: emptySet()).toMutableSet()
        current.add(packageName)
        prefs.edit().putStringSet(KEY_BYPASSED_TODAY, current).apply()
    }

    fun isMonitoringEnabled(): Boolean = prefs.getBoolean(KEY_MONITORING_ENABLED, false)

    fun setMonitoringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MONITORING_ENABLED, enabled).apply()
    }

    fun isShortFormAutoCounterEnabled(): Boolean = prefs.getBoolean(KEY_SHORT_FORM_AUTO_COUNTER_ENABLED, false)

    fun setShortFormAutoCounterEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHORT_FORM_AUTO_COUNTER_ENABLED, enabled).apply()
    }

    fun isFloatingCounterEnabled(): Boolean = prefs.getBoolean(KEY_FLOATING_COUNTER_ENABLED, false)

    fun setFloatingCounterEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_COUNTER_ENABLED, enabled).apply()
    }

    fun isShortFormSignalReliable(): Boolean = prefs.getBoolean(KEY_SHORT_FORM_SIGNAL_RELIABLE, true)

    fun setShortFormSignalReliable(reliable: Boolean) {
        prefs.edit().putBoolean(KEY_SHORT_FORM_SIGNAL_RELIABLE, reliable).apply()
    }

    fun isShortFormNotificationEnabled(): Boolean = prefs.getBoolean(KEY_SHORT_FORM_NOTIFICATION_ENABLED, false)

    fun setShortFormNotificationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHORT_FORM_NOTIFICATION_ENABLED, enabled).apply()
    }

    fun hasCompletedOnboarding(): Boolean = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)

    fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply()
    }

    fun isBankingModeEnabled(): Boolean = prefs.getBoolean(KEY_BANKING_MODE_ENABLED, false)

    fun setBankingModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BANKING_MODE_ENABLED, enabled).apply()
    }

    fun loadEssentialPackages(): Set<String> {
        val custom = prefs.getStringSet(KEY_ESSENTIAL_CUSTOM, emptySet()) ?: emptySet()
        val removed = prefs.getStringSet(KEY_ESSENTIAL_REMOVED, emptySet()) ?: emptySet()
        val suggested = prefs.getStringSet(KEY_ESSENTIAL_SUGGESTED, emptySet()) ?: emptySet()
        return ((EssentialApps.KNOWN_ESSENTIAL_PACKAGES + suggested + custom) - removed).toSet()
    }

    fun syncAutoSuggestedEssentials(installedApps: List<InstalledAppInfo>): Set<String> {
        val suggested = EssentialApps.autoSuggestPackages(installedApps)
        prefs.edit().putStringSet(KEY_ESSENTIAL_SUGGESTED, suggested).apply()
        return loadEssentialPackages()
    }

    fun addEssentialPackage(packageName: String) {
        if (packageName.isBlank()) return
        val custom = (prefs.getStringSet(KEY_ESSENTIAL_CUSTOM, emptySet()) ?: emptySet()).toMutableSet()
        custom.add(packageName)
        val removed = (prefs.getStringSet(KEY_ESSENTIAL_REMOVED, emptySet()) ?: emptySet()).toMutableSet()
        removed.remove(packageName)
        prefs.edit()
            .putStringSet(KEY_ESSENTIAL_CUSTOM, custom)
            .putStringSet(KEY_ESSENTIAL_REMOVED, removed)
            .apply()
    }

    fun removeEssentialPackage(packageName: String) {
        val custom = (prefs.getStringSet(KEY_ESSENTIAL_CUSTOM, emptySet()) ?: emptySet()).toMutableSet()
        custom.remove(packageName)
        val removed = (prefs.getStringSet(KEY_ESSENTIAL_REMOVED, emptySet()) ?: emptySet()).toMutableSet()
        removed.add(packageName)
        prefs.edit()
            .putStringSet(KEY_ESSENTIAL_CUSTOM, custom)
            .putStringSet(KEY_ESSENTIAL_REMOVED, removed)
            .apply()
    }

    fun ensureCalendarReset(today: LocalDate = LocalDate.now(ZoneId.systemDefault())) {
        val lastDate = prefs.getString(KEY_LAST_RESET_DATE, null)
        if (DailyResetPolicy.needsReset(lastDate, today)) {
            val prevRaw = prefs.getString(KEY_COUNTER, null)
            val prevMode = prevRaw?.let {
                runCatching { ShortFormTrackingMode.valueOf(JSONObject(it).getString("trackingMode")) }.getOrNull()
            } ?: ShortFormTrackingMode.UNAVAILABLE_EXACT
            val prevLearning = prevRaw?.let {
                runCatching { JSONObject(it).optBoolean("youtubeLearningMode", true) }.getOrNull()
            } ?: true
            val prevFallback = prevRaw?.let {
                runCatching { JSONObject(it).optBoolean("wholeAppFallbackAt350", false) }.getOrNull()
            } ?: false

            val resetState = ShortFormCounterState(
                dateIso = today.toString(),
                shortsCount = 0,
                reelsCount = 0,
                lastCelebratedMilestone = 0,
                trackingMode = prevMode,
                youtubeLearningMode = prevLearning,
                wholeAppFallbackAt350 = prevFallback
            )
            saveCounterState(resetState)
            prefs.edit()
                .putStringSet(KEY_BYPASSED_TODAY, emptySet())
                .remove(KEY_BREAK_STATES_TODAY)
                .putString(KEY_LAST_RESET_DATE, today.toString())
                .apply()
        }
    }

    private companion object {
        const val PREFS_NAME = "rely_limits_prefs"
        const val KEY_LIMITS = "app_limits_json"
        const val KEY_COUNTER = "short_form_counter_json"
        const val KEY_LAST_RESET_DATE = "last_reset_date_iso"
        const val KEY_BYPASSED_TODAY = "bypassed_packages_today"
        const val KEY_BREAK_STATES_TODAY = "break_states_today_json"
        const val KEY_MONITORING_ENABLED = "guardrail_monitoring_enabled"
        const val KEY_SHORT_FORM_AUTO_COUNTER_ENABLED = "short_form_auto_counter_enabled"
        const val KEY_FLOATING_COUNTER_ENABLED = "floating_counter_enabled"
        const val KEY_SHORT_FORM_SIGNAL_RELIABLE = "short_form_signal_reliable"
        const val KEY_SHORT_FORM_NOTIFICATION_ENABLED = "short_form_notification_enabled"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_BANKING_MODE_ENABLED = "banking_mode_enabled"
        const val KEY_ESSENTIAL_CUSTOM = "essential_packages_custom"
        const val KEY_ESSENTIAL_SUGGESTED = "essential_packages_suggested"
        const val KEY_ESSENTIAL_REMOVED = "essential_packages_removed"
        const val KEY_COUNTER_MIGRATED_V2 = "counter_migrated_v2"
    }
}
