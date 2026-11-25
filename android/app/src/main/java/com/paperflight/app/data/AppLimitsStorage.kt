package com.paperflight.app.data

import android.content.Context
import com.paperflight.app.domain.AppLimitRule
import com.paperflight.app.domain.DailyResetPolicy
import com.paperflight.app.domain.DefaultAppLimits
import com.paperflight.app.domain.MAX_APP_LIMIT_MINUTES
import com.paperflight.app.domain.ShortFormCounterState
import com.paperflight.app.domain.ShortFormTrackingMode
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

class AppLimitsStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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
                            isDefaultShortFormTarget = o.optBoolean("isDefaultShortFormTarget", false)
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
                .putString(KEY_LAST_RESET_DATE, today.toString())
                .apply()
        }
    }

    private companion object {
        const val PREFS_NAME = "paperflight_limits_prefs"
        const val KEY_LIMITS = "app_limits_json"
        const val KEY_COUNTER = "short_form_counter_json"
        const val KEY_LAST_RESET_DATE = "last_reset_date_iso"
        const val KEY_BYPASSED_TODAY = "bypassed_packages_today"
        const val KEY_MONITORING_ENABLED = "guardrail_monitoring_enabled"
    }
}
