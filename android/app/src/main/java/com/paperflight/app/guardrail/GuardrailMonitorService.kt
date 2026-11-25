package com.paperflight.app.guardrail

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.paperflight.app.BlockerActivity
import com.paperflight.app.MainActivity
import com.paperflight.app.data.AndroidUsageAnalyzer
import com.paperflight.app.data.AppLimitsStorage
import com.paperflight.app.data.PaperFlightStorage
import com.paperflight.app.data.UsagePreferencesStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GuardrailMonitorService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var lastBlockedPkg: String? = null
    private var lastBlockedLaunchMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (monitorJob?.isActive != true) {
            startMonitoringLoop()
        }
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        val limitsStorage = AppLimitsStorage(applicationContext)
        val focusStorage = PaperFlightStorage(applicationContext)
        val usageStorage = UsagePreferencesStorage(applicationContext)
        val analyzer = AndroidUsageAnalyzer(applicationContext, usageStorage)

        monitorJob = serviceScope.launch {
            while (isActive) {
                if (limitsStorage.isMonitoringEnabled() &&
                    analyzer.hasUsageAccess() &&
                    analyzer.hasOverlayPermission()
                ) {
                    val fgPkg = analyzer.getCurrentForegroundPackage()
                    val snapshot = analyzer.loadTodaySnapshot()
                    val usedMap = snapshot?.apps?.associate {
                        it.packageName to (it.totalForegroundMs / 60_000L).toInt()
                    }.orEmpty()

                    val decision = BlockDecisionEngine.evaluate(
                        foregroundPackage = fgPkg,
                        ownPackageName = applicationContext.packageName,
                        activeSession = focusStorage.loadActiveSession(),
                        limits = limitsStorage.loadLimits(),
                        usedMinutesByPackage = usedMap,
                        bypassedPackagesToday = limitsStorage.loadBypassedPackagesToday(),
                        counterState = limitsStorage.loadCounterState()
                    )

                    if (decision is BlockDecision.Blocked) {
                        val now = System.currentTimeMillis()
                        if (decision.packageName != lastBlockedPkg || now - lastBlockedLaunchMs > 2_500L) {
                            lastBlockedPkg = decision.packageName
                            lastBlockedLaunchMs = now
                            launchBlocker(decision)
                        }
                    } else {
                        lastBlockedPkg = null
                    }
                }
                delay(1_500L)
            }
        }
    }

    private fun launchBlocker(decision: BlockDecision.Blocked) {
        val intent = Intent(applicationContext, BlockerActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(BlockerActivity.EXTRA_PACKAGE_NAME, decision.packageName)
            putExtra(BlockerActivity.EXTRA_TITLE, decision.title)
            putExtra(BlockerActivity.EXTRA_DETAIL, decision.detail)
            putExtra(BlockerActivity.EXTRA_SOURCE, decision.source.name)
        }
        startActivity(intent)
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "PaperFlight Guardrail",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows when local app-limit and focus-session monitoring is active."
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("PaperFlight Guardrail Active")
            .setContentText("Monitoring your local focus & app limits. Tap to manage or turn off.")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "paperflight_guardrail_channel"
        private const val NOTIFICATION_ID = 301

        fun start(context: Context) {
            val intent = Intent(context, GuardrailMonitorService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GuardrailMonitorService::class.java))
        }
    }
}
