package com.rely.app.data

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.rely.app.widget.RelyWidgetProvider
import java.util.concurrent.TimeUnit

/**
 * Best-effort periodic background refresh for daily usage summaries and home-screen widgets.
 * Android WorkManager does not guarantee exact execution timing.
 */
class InsightsRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        val usageStorage = UsagePreferencesStorage(applicationContext)
        val analyzer = AndroidUsageAnalyzer(applicationContext, usageStorage)
        if (analyzer.hasUsageAccess()) {
            analyzer.loadTodaySnapshot()
            RelyWidgetProvider.requestRefresh(applicationContext)
        }
        return Result.success()
    }
}

object InsightsRefreshScheduler {
    private const val UNIQUE_WORK_NAME = "rely_insights_periodic_refresh"

    fun scheduleBestEffort(context: Context) {
        val request = PeriodicWorkRequestBuilder<InsightsRefreshWorker>(
            1, TimeUnit.HOURS
        ).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
