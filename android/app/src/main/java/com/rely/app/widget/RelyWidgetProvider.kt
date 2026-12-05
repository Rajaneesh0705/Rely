package com.rely.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.rely.app.MainActivity
import com.rely.app.R
import com.rely.app.data.AndroidUsageAnalyzer
import com.rely.app.data.AppLimitsStorage
import com.rely.app.data.LocalDemoCircleRepository
import com.rely.app.data.RelyStorage
import com.rely.app.data.UsagePreferencesStorage
import com.rely.app.domain.BattleType
import com.rely.app.domain.FocusEngine
import com.rely.app.domain.FocusMode
import com.rely.app.domain.FocusTimeAttribution
import com.rely.app.domain.LocalUserRawMetrics
import com.rely.app.domain.SessionPhase
import com.rely.app.domain.ShortFormTrackingMode
import com.rely.app.domain.StreakCalculator
import com.rely.app.domain.UsageAnalyzerHelper
import com.rely.app.domain.formatMinutes
import java.time.LocalDate
import java.util.Locale

enum class WidgetDisplayMode(val label: String, val targetTab: String, val description: String) {
    SUMMARY("Overview (Focus, Streak & Reels)", "home", "Shows today's focus progress, streak, Shorts/Reels count, and Start Focus."),
    FOCUS_AND_SCHEDULE("Focus & Next Schedule", "focus", "Shows active focus timer/mode and your next enabled schedule."),
    LIMITS_AND_REELS("App Limits & Reels Status", "limits", "Shows limit status and Shorts/Reels counter."),
    CIRCLE_SUMMARY("Group Competition Summary", "circle", "Shows your rank in your first Focus Battle group.")
}

class RelyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingleWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        appWidgetIds.forEach { prefs.remove("mode_$it") }
        prefs.apply()
    }

    companion object {
        private const val PREFS_NAME = "rely_widget_prefs"

        fun saveMode(context: Context, appWidgetId: Int, mode: WidgetDisplayMode) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("mode_$appWidgetId", mode.name)
                .apply()
        }

        fun loadMode(context: Context, appWidgetId: Int): WidgetDisplayMode {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("mode_$appWidgetId", WidgetDisplayMode.SUMMARY.name)
            return runCatching { WidgetDisplayMode.valueOf(raw ?: "") }
                .getOrDefault(WidgetDisplayMode.SUMMARY)
        }

        fun requestRefresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, RelyWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                ids.forEach { updateSingleWidget(context, manager, it) }
            }
        }

        fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val mode = loadMode(context, appWidgetId)
            val focusStorage = RelyStorage(context)
            val limitsStorage = AppLimitsStorage(context)
            val usageStorage = UsagePreferencesStorage(context)
            val usageAnalyzer = AndroidUsageAnalyzer(context, usageStorage)
            val circleRepo = LocalDemoCircleRepository(context)

            val nowMs = System.currentTimeMillis()
            val today = LocalDate.now()
            val active = focusStorage.loadActiveSession()
            val streak = StreakCalculator.calculate(focusStorage.loadCompletedDates(), today)
            val dailyGoalMins = focusStorage.loadDailyGoalMinutes().coerceAtLeast(1)
            val todayFocusedMs = (focusStorage.loadDailyFocusMsMap()[today] ?: 0L) +
                FocusTimeAttribution.activeSessionFocusMsForDate(active, today, nowMs)
            val focusedMins = (todayFocusedMs / 60_000L).toInt()
            val progressPct = ((focusedMins * 100) / dailyGoalMins).coerceIn(0, 100)
            val counter = limitsStorage.loadCounterState(today)

            val focusText = if (active == null) {
                "${UsageAnalyzerHelper.formatHoursMinutes(todayFocusedMs)} / ${UsageAnalyzerHelper.formatHoursMinutes(dailyGoalMins * 60_000L)}"
            } else {
                val ms = when {
                    active.phase == SessionPhase.BREAK -> FocusEngine.remainingBreakMs(active, nowMs)
                    active.config.mode == FocusMode.STOPWATCH -> FocusEngine.currentFocusElapsedMs(active, nowMs)
                    else -> FocusEngine.remainingFocusMs(active, nowMs) ?: 0L
                }
                val mins = (ms / 60_000L).coerceAtLeast(0L)
                val secs = ((ms / 1000L) % 60L).coerceAtLeast(0L)
                val clock = String.format(Locale.US, "%02d:%02d", mins, secs)
                val phaseLabel = if (active.phase == SessionPhase.BREAK) "Break" else active.config.mode.label
                "$phaseLabel: $clock${if (active.isPaused) " (Paused)" else ""}"
            }

            val bodyIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_TAB, mode.targetTab)
            }
            val bodyPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                bodyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val startFocusIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_TAB, "focus")
                putExtra(MainActivity.EXTRA_QUICK_START_FOCUS, true)
            }
            val startFocusPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId + 10_000,
                startFocusIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Small 2x2 RemoteViews
            val smallViews = RemoteViews(context.packageName, R.layout.widget_rely_small).apply {
                setTextViewText(R.id.widget_eyebrow, "RELY")
                setTextViewText(
                    R.id.widget_focus_time,
                    if (active != null) focusText else "${UsageAnalyzerHelper.formatHoursMinutes(todayFocusedMs)} focused"
                )
                setTextViewText(R.id.widget_streak, "${streak.currentStreak}d streak")
                setOnClickPendingIntent(R.id.widget_root, bodyPendingIntent)
            }

            // Medium 4x2 RemoteViews
            val mediumViews = RemoteViews(context.packageName, R.layout.widget_rely).apply {
                setTextViewText(R.id.widget_streak, "${streak.currentStreak}d streak")
                setProgressBar(R.id.widget_progress_bar, 100, progressPct, false)
                setTextViewText(
                    R.id.widget_start_focus_btn,
                    if (active != null) "Open Focus" else "Start Focus"
                )
                setOnClickPendingIntent(R.id.widget_root, bodyPendingIntent)
                setOnClickPendingIntent(R.id.widget_start_focus_btn, startFocusPendingIntent)

                when (mode) {
                    WidgetDisplayMode.SUMMARY -> {
                        setTextViewText(R.id.widget_eyebrow, "RELY • TODAY")
                        setTextViewText(R.id.widget_headline, focusText)
                        setTextViewText(
                            R.id.widget_line_1,
                            "Shorts/Reels: ${counter.combinedCount}/350"
                        )
                    }

                    WidgetDisplayMode.FOCUS_AND_SCHEDULE -> {
                        val nextSchedule = focusStorage.loadSchedules()
                            .filter { it.isEnabled }
                            .minByOrNull { it.startMinuteOfDay }
                        val scheduleLine = if (nextSchedule != null) {
                            "Next: ${nextSchedule.title} (${formatMinutes(nextSchedule.startMinuteOfDay)})"
                        } else {
                            "No enabled schedules"
                        }
                        setTextViewText(R.id.widget_eyebrow, "RELY • FOCUS")
                        setTextViewText(R.id.widget_headline, focusText)
                        setTextViewText(R.id.widget_line_1, scheduleLine)
                    }

                    WidgetDisplayMode.LIMITS_AND_REELS -> {
                        val enabledCount = limitsStorage.loadLimits().count { it.isEnabled }
                        setTextViewText(R.id.widget_eyebrow, "RELY • LIMITS")
                        setTextViewText(R.id.widget_headline, "$enabledCount active limit(s)")
                        setTextViewText(R.id.widget_line_1, "Shorts/Reels: ${counter.combinedCount}/350")
                    }

                    WidgetDisplayMode.CIRCLE_SUMMARY -> {
                        val firstGroup = circleRepo.getGroupsForCurrentUser().firstOrNull()
                        val summaryLine = if (firstGroup != null) {
                            val metrics = LocalUserRawMetrics(
                                dateIso = today.toString(),
                                focusMinutes = focusedMins,
                                completedSessions = focusStorage.loadTodayCompletedSessions(today),
                                streakDays = streak.currentStreak,
                                shortFormCount = if (counter.trackingMode == ShortFormTrackingMode.ESTIMATED_BY_SESSION) counter.combinedCount else null,
                                shortFormIsEstimated = true
                            )
                            circleRepo.getLeaderboard(firstGroup.groupId, BattleType.FOCUS_BATTLE, today.toString(), metrics)
                                ?.summaryLine ?: "Open Friends"
                        } else {
                            "No focus groups joined yet"
                        }
                        setTextViewText(R.id.widget_eyebrow, "RELY • FRIENDS")
                        setTextViewText(R.id.widget_headline, firstGroup?.name ?: "Friends")
                        setTextViewText(R.id.widget_line_1, summaryLine)
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val sizedViews = RemoteViews(
                    mapOf(
                        SizeF(130f, 100f) to smallViews,
                        SizeF(250f, 100f) to mediumViews
                    )
                )
                manager.updateAppWidget(appWidgetId, sizedViews)
            } else {
                val minWidthDp = manager.getAppWidgetOptions(appWidgetId)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                manager.updateAppWidget(appWidgetId, if (minWidthDp < 210) smallViews else mediumViews)
            }
        }
    }
}
