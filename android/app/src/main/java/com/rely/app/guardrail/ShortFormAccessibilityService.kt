package com.rely.app.guardrail

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.app.NotificationCompat
import com.rely.app.MainActivity
import com.rely.app.data.AppLimitsStorage
import com.rely.app.domain.DefaultAppLimits
import com.rely.app.domain.FeedEventSignal
import com.rely.app.domain.SHORT_FORM_BLOCK_THRESHOLD
import com.rely.app.domain.ShortFormFeedDetector
import com.rely.app.domain.ShortFormTarget

/**
 * User-enabled AccessibilityService that observes ONLY YouTube and Instagram UI transitions
 * to detect when a new Shorts or Reels feed item becomes active.
 * Never reads, stores, or transmits video titles, captions, or screenshots.
 */
class ShortFormAccessibilityService : AccessibilityService() {
    private val detector = ShortFormFeedDetector()
    private lateinit var limitsStorage: AppLimitsStorage

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        limitsStorage = AppLimitsStorage(applicationContext)
        limitsStorage.setShortFormAutoCounterEnabled(true)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (activeInstance === this) {
            activeInstance = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != DefaultAppLimits.YOUTUBE_PACKAGE && pkg != DefaultAppLimits.INSTAGRAM_PACKAGE) {
            return
        }
        if (pkg in limitsStorage.loadEssentialPackages()) {
            return
        }

        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            return
        }

        val root = rootInActiveWindow ?: return
        val scan = scanForShortFormContainer(root, pkg)
        if (!scan.hasContainer) {
            if (activeFeedPackage == pkg) {
                activeFeedPackage = null
            }
            return
        }

        activeFeedPackage = pkg
        activeFeedSeenMs = System.currentTimeMillis()
        val hasItemSignal = scan.itemSignature != null || event.fromIndex >= 0
        limitsStorage.setShortFormSignalReliable(hasItemSignal)

        val signal = FeedEventSignal(
            packageName = pkg,
            isScrollEvent = type == AccessibilityEvent.TYPE_VIEW_SCROLLED,
            fromIndex = event.fromIndex,
            hasShortsOrReelsContainer = true,
            activeItemSignature = scan.itemSignature,
            timestampMs = System.currentTimeMillis()
        )

        val countedTarget = detector.onEvent(signal)
        if (countedTarget != null) {
            val updated = limitsStorage.incrementShortFormCount(
                isYoutube = countedTarget == ShortFormTarget.YOUTUBE_SHORTS
            )
            if (limitsStorage.isShortFormNotificationEnabled()) {
                postCounterNotification(applicationContext, updated.combinedCount)
            }
            sendBroadcast(Intent(ACTION_SHORT_FORM_UPDATED).setPackage(packageName))
        }
    }

    override fun onInterrupt() {
        activeFeedPackage = null
        detector.reset()
    }

    private data class ContainerScan(
        val hasContainer: Boolean,
        val itemSignature: String?
    )

    private fun scanForShortFormContainer(root: AccessibilityNodeInfo, pkg: String): ContainerScan {
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)
        var visited = 0
        var foundContainer = false
        var signature: String? = null
        val rect = Rect()

        while (queue.isNotEmpty() && visited < 120) {
            val (node, depth) = queue.removeFirst()
            visited++
            val resId = node.viewIdResourceName.orEmpty().lowercase()

            val isShortsOrReelsNode = when (pkg) {
                DefaultAppLimits.YOUTUBE_PACKAGE ->
                    resId.contains("reel_recycler") ||
                        resId.contains("reel_watch_fragment") ||
                        resId.contains("reel_player_page") ||
                        resId.contains("shorts_player")
                DefaultAppLimits.INSTAGRAM_PACKAGE ->
                    resId.contains("clips_viewer") ||
                        resId.contains("clips_video_container") ||
                        resId.contains("clips_swipe_refresh") ||
                        resId.contains("reels_viewer")
                else -> false
            }

            if (isShortsOrReelsNode) {
                foundContainer = true
                // Build a structural-only signature (resource id + child count + bounds), never storing text/titles
                if (signature == null && node.childCount > 0) {
                    val activeChild = node.getChild(0)
                    if (activeChild != null) {
                        activeChild.getBoundsInScreen(rect)
                        val childId = activeChild.viewIdResourceName.orEmpty()
                        signature = "${resId}:${childId}:${node.childCount}:${rect.top}:${rect.bottom}"
                    }
                }
            }

            if (depth < 10) {
                val count = node.childCount.coerceAtMost(12)
                for (i in 0 until count) {
                    node.getChild(i)?.let { queue.add(it to (depth + 1)) }
                }
            }
        }
        return ContainerScan(hasContainer = foundContainer, itemSignature = signature)
    }

    companion object {
        const val ACTION_SHORT_FORM_UPDATED = "com.rely.app.action.SHORT_FORM_UPDATED"
        private const val COUNTER_CHANNEL_ID = "rely_counter_channel"
        private const val COUNTER_NOTIFICATION_ID = 305

        @Volatile
        private var activeInstance: ShortFormAccessibilityService? = null

        @Volatile
        private var activeFeedPackage: String? = null

        @Volatile
        private var activeFeedSeenMs: Long = 0L

        fun isFeedActiveFor(packageName: String, nowMs: Long = System.currentTimeMillis()): Boolean {
            if (activeInstance == null) return false
            return activeFeedPackage == packageName && (nowMs - activeFeedSeenMs) <= 20_000L
        }

        fun clearActiveFeed() {
            activeFeedPackage = null
            activeFeedSeenMs = 0L
        }

        /**
         * Immediately disables the AccessibilityService via disableSelf() so banking/payment apps
         * no longer detect an active accessibility service.
         */
        fun pauseAndDisable(context: Context? = null): Boolean {
            clearActiveFeed()
            context?.let { cancelCounterNotification(it) }
            val instance = activeInstance ?: return false
            cancelCounterNotification(instance.applicationContext)
            instance.disableSelf()
            return true
        }

        fun postCounterNotification(context: Context, combinedCount: Int) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                COUNTER_CHANNEL_ID,
                "Shorts & Reels Counter",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Optional normal notification showing today's Shorts & Reels count without screen overlays."
            }
            nm.createNotificationChannel(channel)
            val openIntent = PendingIntent.getActivity(
                context,
                305,
                Intent(context, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_START_TAB, "limits")
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notif = NotificationCompat.Builder(context, COUNTER_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setContentTitle("Shorts & Reels: $combinedCount / $SHORT_FORM_BLOCK_THRESHOLD")
                .setContentText("Counting only inside YouTube and Instagram • No overlay")
                .setOnlyAlertOnce(true)
                .setOngoing(false)
                .setContentIntent(openIntent)
                .build()
            runCatching { nm.notify(COUNTER_NOTIFICATION_ID, notif) }
        }

        fun cancelCounterNotification(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { nm.cancel(COUNTER_NOTIFICATION_ID) }
        }

        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, ShortFormAccessibilityService::class.java).flattenToString()
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
