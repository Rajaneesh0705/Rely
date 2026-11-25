package com.paperflight.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.paperflight.app.MainActivity
import com.paperflight.app.R
import com.paperflight.app.data.AndroidUsageAnalyzer
import com.paperflight.app.data.AppLimitsStorage
import com.paperflight.app.data.LocalDemoCircleRepository
import com.paperflight.app.data.PaperFlightStorage
import com.paperflight.app.data.UsagePreferencesStorage
import com.paperflight.app.domain.BattleType
import com.paperflight.app.domain.FocusEngine
import com.paperflight.app.domain.FocusMode
import com.paperflight.app.domain.LocalUserRawMetrics
import com.paperflight.app.domain.SessionPhase
import com.paperflight.app.domain.ShortFormTrackingMode
import com.paperflight.app.domain.StreakCalculator
import com.paperflight.app.domain.UsageAnalyzerHelper
import com.paperflight.app.domain.formatMinutes
import java.time.LocalDate
import java.util.Locale

enum class WidgetDisplayMode(val label: String, val targetTab: String, val description: String) {
    SUMMARY("Overview (Focus, Streak & Usage)", "home", "Shows active focus state, daily streak, and today's usage."),
    FOCUS_AND_SCHEDULE("Focus & Next Schedule", "focus", "Shows active focus timer/mode and your next enabled schedule."),
    LIMITS_AND_REELS("App Limits & Reels Status", "limits", "Shows limit status and Shorts/Reels counter (marked unavailable or estimated)."),
    CIRCLE_SUMMARY("Group Competition Summary", "circle", "Shows your rank in your first Focus Battle group.")
}

class PaperFlightWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        appWidgetIds.forEach { prefs.remove("mode_$it") }
        prefs.apply()
    }

    companion object {
        private const val PREFS_NAME = "paperflight_widget_prefs"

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
            val ids = manager.getAppWidgetIds(ComponentName(context, PaperFlightWidgetProvider::class.java))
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
            val views = RemoteViews(context.packageName, R.layout.widget_paperflight)

            val focusStorage = PaperFlightStorage(context)
            val limitsStorage = AppLimitsStorage(context)
            val usageStorage = UsagePreferencesStorage(context)
            val usageAnalyzer = AndroidUsageAnalyzer(context, usageStorage)
            val circleRepo = LocalDemoCircleRepository(context)

            val nowMs = System.currentTimeMillis()
            val today = LocalDate.now()
            val active = focusStorage.loadActiveSession()
            val streak = StreakCalculator.calculate(focusStorage.loadCompletedDates(), today)

            val focusText = if (active == null) {
                "No active session"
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

            when (mode) {
                WidgetDisplayMode.SUMMARY -> {
                    val usageText = if (usageAnalyzer.hasUsageAccess()) {
                        val snap = usageAnalyzer.loadTodaySnapshot(today)
                        "Today: ${UsageAnalyzerHelper.formatHoursMinutes(snap?.totalPhoneUsageMs ?: 0L)}"
                    } else {
                        "Usage: Grant Usage Access"
                    }
                    views.setTextViewText(R.id.widget_eyebrow, "PAPERFLIGHT • OVERVIEW")
                    views.setTextViewText(R.id.widget_headline, focusText)
                    views.setTextViewText(R.id.widget_line_1, "Streak: ${streak.currentStreak}d (Best ${streak.longestStreak}d)")
                    views.setTextViewText(R.id.widget_line_2, usageText)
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
                    views.setTextViewText(R.id.widget_eyebrow, "PAPERFLIGHT • FOCUS")
                    views.setTextViewText(R.id.widget_headline, focusText)
                    views.setTextViewText(R.id.widget_line_1, scheduleLine)
                    views.setTextViewText(R.id.widget_line_2, "Tap to open Focus & Schedules")
                }

                WidgetDisplayMode.LIMITS_AND_REELS -> {
                    val limits = limitsStorage.loadLimits()
                    val enabledCount = limits.count { it.isEnabled }
                    val counter = limitsStorage.loadCounterState(today)
                    val reelsLine = if (counter.trackingMode == ShortFormTrackingMode.UNAVAILABLE_EXACT &&
                        counter.combinedCount == 0
                    ) {
                        "Shorts/Reels: Unavailable (Policy)"
                    } else {
                        "Shorts/Reels: ${counter.combinedCount}/350 (Est.)"
                    }
                    views.setTextViewText(R.id.widget_eyebrow, "PAPERFLIGHT • LIMITS")
                    views.setTextViewText(R.id.widget_headline, "$enabledCount active app limit(s)")
                    views.setTextViewText(R.id.widget_line_1, reelsLine)
                    views.setTextViewText(R.id.widget_line_2, "Tap to manage limits")
                }

                WidgetDisplayMode.CIRCLE_SUMMARY -> {
                    val firstGroup = circleRepo.getGroupsForCurrentUser().firstOrNull()
                    val counter = limitsStorage.loadCounterState(today)
                    val summaryLine = if (firstGroup != null) {
                        val metrics = LocalUserRawMetrics(
                            dateIso = today.toString(),
                            focusMinutes = focusStorage.loadTodayFocusMinutes(today),
                            completedSessions = focusStorage.loadTodayCompletedSessions(today),
                            streakDays = streak.currentStreak,
                            shortFormCount = if (counter.trackingMode == ShortFormTrackingMode.ESTIMATED_BY_SESSION) counter.combinedCount else null,
                            shortFormIsEstimated = true
                        )
                        circleRepo.getLeaderboard(firstGroup.groupId, BattleType.FOCUS_BATTLE, today.toString(), metrics)
                            ?.summaryLine ?: "Open Circle for battles"
                    } else {
                        "No focus groups joined yet"
                    }
                    views.setTextViewText(R.id.widget_eyebrow, "PAPERFLIGHT • CIRCLE")
                    views.setTextViewText(R.id.widget_headline, firstGroup?.name ?: "Friend Circle")
                    views.setTextViewText(R.id.widget_line_1, summaryLine)
                    views.setTextViewText(R.id.widget_line_2, "Local demo / consented summary")
                }
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_TAB, mode.targetTab)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
