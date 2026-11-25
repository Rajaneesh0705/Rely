package com.paperflight.app.data

import android.content.Context
import com.paperflight.app.domain.ActiveSessionState
import com.paperflight.app.domain.FocusMode
import com.paperflight.app.domain.FocusSchedule
import com.paperflight.app.domain.FocusSessionConfig
import com.paperflight.app.domain.OverrideRecord
import com.paperflight.app.domain.SessionPhase
import com.paperflight.app.domain.StarterSchedules
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate

class PaperFlightStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveActiveSession(state: ActiveSessionState) {
        val obj = JSONObject().apply {
            put("sessionId", state.sessionId)
            put("phase", state.phase.name)
            put("isPaused", state.isPaused)
            put("startedAtMs", state.startedAtMs)
            put("phaseStartedAtMs", state.phaseStartedAtMs)
            put("accumulatedFocusMs", state.accumulatedFocusMs)
            put("accumulatedBreakMs", state.accumulatedBreakMs)
            put("breaksUsed", state.breaksUsed)
            put("pomodoroRound", state.pomodoroRound)
            put("config", JSONObject().apply {
                put("mode", state.config.mode.name)
                put("focusMinutes", state.config.focusMinutes)
                put("breakMinutes", state.config.breakMinutes)
                put("maxBreaks", state.config.maxBreaks)
                put("scheduleId", state.config.scheduleId ?: JSONObject.NULL)
                put("selectedAppPackages", JSONArray(state.config.selectedAppPackages.toList()))
            })
        }
        prefs.edit().putString(KEY_ACTIVE_SESSION, obj.toString()).apply()
    }

    fun loadActiveSession(): ActiveSessionState? {
        val raw = prefs.getString(KEY_ACTIVE_SESSION, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val cfg = obj.getJSONObject("config")
            val pkgsArray = cfg.getJSONArray("selectedAppPackages")
            val pkgs = buildSet {
                for (i in 0 until pkgsArray.length()) add(pkgsArray.getString(i))
            }
            val scheduleId = if (cfg.isNull("scheduleId")) null else cfg.getString("scheduleId")
            ActiveSessionState(
                sessionId = obj.getString("sessionId"),
                config = FocusSessionConfig(
                    mode = FocusMode.valueOf(cfg.getString("mode")),
                    focusMinutes = cfg.getInt("focusMinutes"),
                    breakMinutes = cfg.getInt("breakMinutes"),
                    maxBreaks = cfg.getInt("maxBreaks"),
                    selectedAppPackages = pkgs,
                    scheduleId = scheduleId
                ),
                phase = SessionPhase.valueOf(obj.getString("phase")),
                isPaused = obj.getBoolean("isPaused"),
                startedAtMs = obj.getLong("startedAtMs"),
                phaseStartedAtMs = obj.getLong("phaseStartedAtMs"),
                accumulatedFocusMs = obj.getLong("accumulatedFocusMs"),
                accumulatedBreakMs = obj.getLong("accumulatedBreakMs"),
                breaksUsed = obj.getInt("breaksUsed"),
                pomodoroRound = obj.getInt("pomodoroRound")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun clearActiveSession() {
        prefs.edit().remove(KEY_ACTIVE_SESSION).apply()
    }

    fun loadSchedules(): List<FocusSchedule> {
        val raw = prefs.getString(KEY_SCHEDULES, null)
        if (raw == null) {
            val defaults = StarterSchedules.createDefaults()
            saveSchedules(defaults)
            return defaults
        }
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val daysArr = o.getJSONArray("daysOfWeek")
                    val days = buildSet {
                        for (j in 0 until daysArr.length()) {
                            add(DayOfWeek.valueOf(daysArr.getString(j)))
                        }
                    }
                    val pkgsArr = o.getJSONArray("blockedPackages")
                    val pkgs = buildSet {
                        for (j in 0 until pkgsArr.length()) add(pkgsArr.getString(j))
                    }
                    add(
                        FocusSchedule(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            startMinuteOfDay = o.getInt("startMinuteOfDay"),
                            endMinuteOfDay = o.getInt("endMinuteOfDay"),
                            daysOfWeek = days,
                            focusMode = FocusMode.valueOf(o.getString("focusMode")),
                            focusMinutes = o.getInt("focusMinutes"),
                            breakMinutes = o.getInt("breakMinutes"),
                            maxBreaks = o.getInt("maxBreaks"),
                            blockedPackages = pkgs,
                            isEnabled = o.getBoolean("isEnabled"),
                            isStarter = o.getBoolean("isStarter")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            StarterSchedules.createDefaults()
        }
    }

    fun saveSchedules(schedules: List<FocusSchedule>) {
        val arr = JSONArray()
        schedules.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("startMinuteOfDay", s.startMinuteOfDay)
                put("endMinuteOfDay", s.endMinuteOfDay)
                put("daysOfWeek", JSONArray(s.daysOfWeek.map { it.name }))
                put("focusMode", s.focusMode.name)
                put("focusMinutes", s.focusMinutes)
                put("breakMinutes", s.breakMinutes)
                put("maxBreaks", s.maxBreaks)
                put("blockedPackages", JSONArray(s.blockedPackages.toList()))
                put("isEnabled", s.isEnabled)
                put("isStarter", s.isStarter)
            })
        }
        prefs.edit().putString(KEY_SCHEDULES, arr.toString()).apply()
    }

    fun loadCompletedDates(): Set<LocalDate> {
        val raw = prefs.getStringSet(KEY_COMPLETED_DATES, emptySet()) ?: emptySet()
        return raw.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
    }

    fun loadTotalCompletedSessions(): Int = prefs.getInt(KEY_TOTAL_SESSIONS, 0)

    fun recordCompletedSession(
        date: LocalDate,
        focusedMinutes: Int = 0,
        breaksUsed: Int = 0
    ) {
        val dates = (prefs.getStringSet(KEY_COMPLETED_DATES, emptySet()) ?: emptySet()).toMutableSet()
        dates.add(date.toString())
        val total = loadTotalCompletedSessions() + 1

        val dateKey = date.toString()
        val prevDate = prefs.getString(KEY_DAILY_STATS_DATE, null)
        val prevFocus = if (prevDate == dateKey) prefs.getInt(KEY_TODAY_FOCUS_MINUTES, 0) else 0
        val prevSessions = if (prevDate == dateKey) prefs.getInt(KEY_TODAY_SESSIONS, 0) else 0
        val prevBreaks = if (prevDate == dateKey) prefs.getInt(KEY_TODAY_BREAKS, 0) else 0

        prefs.edit()
            .putStringSet(KEY_COMPLETED_DATES, dates)
            .putInt(KEY_TOTAL_SESSIONS, total)
            .putString(KEY_DAILY_STATS_DATE, dateKey)
            .putInt(KEY_TODAY_FOCUS_MINUTES, prevFocus + focusedMinutes.coerceAtLeast(0))
            .putInt(KEY_TODAY_SESSIONS, prevSessions + 1)
            .putInt(KEY_TODAY_BREAKS, prevBreaks + breaksUsed.coerceAtLeast(0))
            .apply()
    }

    fun loadTodayFocusMinutes(today: LocalDate = LocalDate.now()): Int =
        if (prefs.getString(KEY_DAILY_STATS_DATE, null) == today.toString()) {
            prefs.getInt(KEY_TODAY_FOCUS_MINUTES, 0)
        } else 0

    fun loadTodayCompletedSessions(today: LocalDate = LocalDate.now()): Int =
        if (prefs.getString(KEY_DAILY_STATS_DATE, null) == today.toString()) {
            prefs.getInt(KEY_TODAY_SESSIONS, 0)
        } else 0

    fun loadTodayBreaksUsed(today: LocalDate = LocalDate.now()): Int =
        if (prefs.getString(KEY_DAILY_STATS_DATE, null) == today.toString()) {
            prefs.getInt(KEY_TODAY_BREAKS, 0)
        } else 0

    fun loadOverrideRecords(): List<OverrideRecord> {
        val raw = prefs.getString(KEY_OVERRIDES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        OverrideRecord(
                            id = o.getString("id"),
                            timestampMs = o.getLong("timestampMs"),
                            mode = FocusMode.valueOf(o.getString("mode")),
                            reason = o.getString("reason"),
                            focusedMinutesBeforeOverride = o.getInt("focusedMinutesBeforeOverride")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun appendOverrideRecord(record: OverrideRecord) {
        val existing = loadOverrideRecords() + record
        val arr = JSONArray()
        existing.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("timestampMs", r.timestampMs)
                put("mode", r.mode.name)
                put("reason", r.reason)
                put("focusedMinutesBeforeOverride", r.focusedMinutesBeforeOverride)
            })
        }
        prefs.edit().putString(KEY_OVERRIDES, arr.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "paperflight_data_prefs"
        const val KEY_ACTIVE_SESSION = "active_session_json"
        const val KEY_SCHEDULES = "schedules_json"
        const val KEY_COMPLETED_DATES = "completed_dates"
        const val KEY_TOTAL_SESSIONS = "total_completed_sessions"
        const val KEY_OVERRIDES = "override_records_json"
        const val KEY_DAILY_STATS_DATE = "daily_stats_date_iso"
        const val KEY_TODAY_FOCUS_MINUTES = "today_focus_minutes"
        const val KEY_TODAY_SESSIONS = "today_completed_sessions"
        const val KEY_TODAY_BREAKS = "today_breaks_used"
    }
}
