package com.rely.app.guardrail

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rely.app.BlockerActivity
import com.rely.app.MainActivity
import com.rely.app.data.AndroidUsageAnalyzer
import com.rely.app.data.AppLimitsStorage
import com.rely.app.data.RelyStorage
import com.rely.app.data.UsagePreferencesStorage
import com.rely.app.domain.DefaultAppLimits
import com.rely.app.domain.MilestoneEvaluator
import com.rely.app.domain.SessionPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GuardrailMonitorService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var overlayManager: FloatingCounterOverlayManager? = null
    private var monitorJob: Job? = null
    private var lastBlockedPkg: String? = null
    private var lastBlockedLaunchMs: Long = 0L
    private var screenOffReceiverRegistered = false
    private var lastStrongAuthLockMs = 0L

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action != Intent.ACTION_SCREEN_OFF) return
            ShortFormAccessibilityService.cancelCounterNotification(applicationContext)
            ShortFormAccessibilityService.clearActiveFeed()
            mainHandler.post { overlayManager?.removeAll() }
            val now = System.currentTimeMillis()
            if (now - lastStrongAuthLockMs < SCREEN_OFF_LOCK_DEBOUNCE_MS) return

            val activeSession = RelyStorage(applicationContext).loadActiveSession() ?: return
            if (activeSession.phase != SessionPhase.FOCUS || activeSession.isPaused) return

            if (FocusBiometricPolicyManager(applicationContext).lockForStrongAuthentication()) {
                lastStrongAuthLockMs = now
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (overlayManager == null) {
            overlayManager = FloatingCounterOverlayManager(applicationContext)
        }
        if (intent?.action == ACTION_REMOVE_OVERLAYS) {
            mainHandler.post { overlayManager?.removeAll() }
            return START_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            val limitsStorage = AppLimitsStorage(applicationContext)
            limitsStorage.setMonitoringEnabled(false)
            limitsStorage.setFloatingCounterEnabled(false)
            ShortFormAccessibilityService.cancelCounterNotification(applicationContext)
            ShortFormAccessibilityService.clearActiveFeed()
            mainHandler.post { overlayManager?.removeAll() }
            val hasStrongAuthFocus = RelyStorage(applicationContext).loadActiveSession() != null &&
                FocusBiometricPolicyManager(applicationContext).let { policy ->
                    policy.isFeatureEnabledByUser() && policy.isAdminActive() && policy.isDeviceSecure()
                }
            if (hasStrongAuthFocus) {
                return START_STICKY
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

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

        registerScreenOffReceiver()

        if (monitorJob?.isActive != true) {
            startMonitoringLoop()
        }
        return START_STICKY
    }

    private fun registerScreenOffReceiver() {
        if (screenOffReceiverRegistered) return
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenOffReceiverRegistered = true
    }

    private fun startMonitoringLoop() {
        val limitsStorage = AppLimitsStorage(applicationContext)
        val focusStorage = RelyStorage(applicationContext)
        val usageStorage = UsagePreferencesStorage(applicationContext)
        val analyzer = AndroidUsageAnalyzer(applicationContext, usageStorage)

        monitorJob = serviceScope.launch {
            while (isActive) {
                val monitoringOn = limitsStorage.isMonitoringEnabled()
                val activeSession = focusStorage.loadActiveSession()
                val hasUsage = analyzer.hasUsageAccess()

                val nowMs = System.currentTimeMillis()
                val fgPkg = if (hasUsage) analyzer.getCurrentForegroundPackage() else null
                val essentialPackages = limitsStorage.loadEssentialPackages()

                // 1. Read persisted Shorts + Reels count & keep optional notification ONLY while YouTube/Instagram is foreground
                var counterState = limitsStorage.loadCounterState()
                val crossed = MilestoneEvaluator.nextCrossedMilestone(
                    lastCelebrated = counterState.lastCelebratedMilestone,
                    combinedCount = counterState.combinedCount
                )
                if (crossed != null) {
                    counterState = counterState.copy(lastCelebratedMilestone = crossed)
                    limitsStorage.saveCounterState(counterState)
                }

                val isShortFormAppForeground = fgPkg != null &&
                    fgPkg !in essentialPackages &&
                    (fgPkg == DefaultAppLimits.YOUTUBE_PACKAGE || fgPkg == DefaultAppLimits.INSTAGRAM_PACKAGE)
                val isAccessibilityActive = ShortFormAccessibilityService.isEnabled(applicationContext)
                val isBankingMode = limitsStorage.isBankingModeEnabled()
                val isFloatingOn = limitsStorage.isFloatingCounterEnabled()
                val hasOverlay = Settings.canDrawOverlays(applicationContext)
                val isInShortsOrReelsFeed = isShortFormAppForeground &&
                    ShortFormAccessibilityService.isFeedActiveFor(fgPkg!!, nowMs)

                if (!isBankingMode && isAccessibilityActive && isInShortsOrReelsFeed) {
                    if (isFloatingOn && hasOverlay) {
                        val prefix = if (fgPkg == DefaultAppLimits.YOUTUBE_PACKAGE) "Shorts" else "Reels"
                        withContext(Dispatchers.Main) {
                            overlayManager?.showOrUpdateCounterChip(
                                foregroundPackage = fgPkg!!,
                                label = "$prefix • ${counterState.combinedCount}"
                            )
                        }
                    } else {
                        withContext(Dispatchers.Main) { overlayManager?.removeAll() }
                    }
                    if (limitsStorage.isShortFormNotificationEnabled()) {
                        ShortFormAccessibilityService.postCounterNotification(applicationContext, counterState.combinedCount)
                    } else {
                        ShortFormAccessibilityService.cancelCounterNotification(applicationContext)
                    }
                } else {
                    withContext(Dispatchers.Main) { overlayManager?.removeAll() }
                    ShortFormAccessibilityService.cancelCounterNotification(applicationContext)
                }

                // 2. Enforce App Limits, 350 Pause & Focus Session Blocks via UsageStatsManager (no Accessibility or Overlay)
                val shouldEnforceBlocks = (monitoringOn || counterState.wholeAppFallbackAt350 || activeSession != null) && hasUsage
                if (shouldEnforceBlocks) {
                    val snapshot = analyzer.loadTodaySnapshot()
                    val usedMap = snapshot?.apps?.associate {
                        it.packageName to (it.totalForegroundMs / 60_000L).toInt()
                    }.orEmpty()

                    val decision = BlockDecisionEngine.evaluate(
                        foregroundPackage = fgPkg,
                        ownPackageName = applicationContext.packageName,
                        activeSession = activeSession,
                        limits = limitsStorage.loadLimits(),
                        usedMinutesByPackage = usedMap,
                        bypassedPackagesToday = limitsStorage.loadBypassedPackagesToday(),
                        counterState = counterState,
                        breakStatesByPackage = limitsStorage.loadBreakStatesToday(),
                        essentialPackages = essentialPackages,
                        nowMs = nowMs
                    )

                    if (decision is BlockDecision.Blocked) {
                        if (decision.packageName != lastBlockedPkg || nowMs - lastBlockedLaunchMs > 2_500L) {
                            lastBlockedPkg = decision.packageName
                            lastBlockedLaunchMs = nowMs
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
        runCatching { startActivity(intent) }

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val blockerChannel = NotificationChannel(
            BLOCKER_CHANNEL_ID,
            "Rely Blocker",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when an app limit or Focus session pauses an app."
        }
        nm.createNotificationChannel(blockerChannel)
        val fullScreenPending = PendingIntent.getActivity(
            this,
            BLOCKER_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(this, BLOCKER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(decision.title)
            .setContentText(decision.detail)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(fullScreenPending)
            .setFullScreenIntent(fullScreenPending, true)
            .build()
        runCatching { nm.notify(BLOCKER_NOTIFICATION_ID, notif) }
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Rely Active",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows when local app limits or focus sessions are running."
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
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, GuardrailMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Rely Active")
            .setContentText("Monitoring your focus and app limits locally.")
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        ShortFormAccessibilityService.cancelCounterNotification(applicationContext)
        ShortFormAccessibilityService.clearActiveFeed()
        mainHandler.post { overlayManager?.removeAll() }
        if (screenOffReceiverRegistered) {
            runCatching { unregisterReceiver(screenOffReceiver) }
            screenOffReceiverRegistered = false
        }
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "rely_guardrail_channel"
        private const val BLOCKER_CHANNEL_ID = "rely_blocker_channel"
        private const val NOTIFICATION_ID = 301
        private const val BLOCKER_NOTIFICATION_ID = 302
        private const val ACTION_STOP = "com.rely.app.action.STOP_GUARDRAIL"
        private const val ACTION_REMOVE_OVERLAYS = "com.rely.app.action.REMOVE_OVERLAYS"
        private const val SCREEN_OFF_LOCK_DEBOUNCE_MS = 2_000L

        fun start(context: Context) {
            val intent = Intent(context, GuardrailMonitorService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GuardrailMonitorService::class.java))
        }

        fun removeOverlays(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, GuardrailMonitorService::class.java).apply {
                        action = ACTION_REMOVE_OVERLAYS
                    }
                )
            }
        }
    }
}
