package com.rely.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rely.app.data.AndroidUsageAnalyzer
import com.rely.app.data.AppLimitsStorage
import com.rely.app.data.EmergencyPasscodeManager
import com.rely.app.data.FirebaseCircleRepository
import com.rely.app.data.InsightsRefreshScheduler
import com.rely.app.data.LocalDemoCircleRepository
import com.rely.app.data.RelyStorage
import com.rely.app.data.TeluguMessageRepository
import com.rely.app.data.ThemePreferences
import com.rely.app.data.UsagePreferencesStorage
import com.rely.app.domain.InviteCodeParser
import com.rely.app.ui.RelyController
import com.rely.app.ui.navigation.RelyShell
import com.rely.app.ui.theme.RelyTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var requestedTabState = mutableStateOf<String?>(null)
    private var quickStartFocusState = mutableStateOf(false)
    private var pendingInviteCodeState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        InsightsRefreshScheduler.scheduleBestEffort(applicationContext)

        val themePreferences = ThemePreferences(applicationContext)
        val storage = RelyStorage(applicationContext)
        val passcodeManager = EmergencyPasscodeManager(applicationContext)
        val teluguMessages = TeluguMessageRepository(applicationContext)
        val limitsStorage = AppLimitsStorage(applicationContext)
        val usageStorage = UsagePreferencesStorage(applicationContext)
        val usageAnalyzer = AndroidUsageAnalyzer(applicationContext, usageStorage)
        val circleRepository = LocalDemoCircleRepository(applicationContext)
        val firebaseCircleRepository = FirebaseCircleRepository(applicationContext)

        setContent {
            var themeMode by remember { mutableStateOf(themePreferences.loadThemeMode()) }
            var colorPalette by remember { mutableStateOf(themePreferences.loadColorPalette()) }
            val controller = remember {
                RelyController(
                    appContext = applicationContext,
                    storage = storage,
                    passcodeManager = passcodeManager,
                    teluguMessages = teluguMessages,
                    limitsStorage = limitsStorage,
                    usageStorage = usageStorage,
                    usageAnalyzer = usageAnalyzer,
                    circleRepository = circleRepository,
                    firebaseCircleRepository = firebaseCircleRepository
                )
            }
            var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        nowMs = System.currentTimeMillis()
                        controller.refreshPermissionsAndUsage()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(controller.activeSession?.sessionId, controller.activeSession?.isPaused, controller.activeSession?.phase) {
                while (controller.activeSession != null && controller.activeSession?.isPaused == false) {
                    nowMs = System.currentTimeMillis()
                    controller.tick(nowMs)
                    delay(1000L)
                }
                nowMs = System.currentTimeMillis()
            }

            LaunchedEffect(quickStartFocusState.value) {
                if (quickStartFocusState.value) {
                    quickStartFocusState.value = false
                    if (controller.activeSession == null) {
                        controller.startSession(com.rely.app.domain.FocusSessionConfig())
                    }
                }
            }

            RelyTheme(themeMode = themeMode, colorPalette = colorPalette) {
                RelyShell(
                    themeMode = themeMode,
                    colorPalette = colorPalette,
                    controller = controller,
                    nowMs = nowMs,
                    requestedTab = requestedTabState.value,
                    onConsumeRequestedTab = { requestedTabState.value = null },
                    pendingInviteCode = pendingInviteCodeState.value,
                    onConsumePendingInviteCode = { pendingInviteCodeState.value = null },
                    onSelectTheme = { selected ->
                        themeMode = selected
                        themePreferences.saveThemeMode(selected)
                    },
                    onSelectPalette = { selected ->
                        colorPalette = selected
                        themePreferences.saveColorPalette(selected)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val tabExtra = intent.getStringExtra(EXTRA_START_TAB)
        if (!tabExtra.isNullOrBlank()) {
            requestedTabState.value = tabExtra
        }
        if (intent.getBooleanExtra(EXTRA_QUICK_START_FOCUS, false)) {
            quickStartFocusState.value = true
            requestedTabState.value = "focus"
        }
        val data = intent.data
        if (data != null &&
            (data.scheme.equals("rely", ignoreCase = true) || data.scheme.equals("rely", ignoreCase = true)) &&
            data.host.equals("join", ignoreCase = true)
        ) {
            val code = InviteCodeParser.normalize(data.toString())
            if (code.isNotBlank()) {
                pendingInviteCodeState.value = code
                requestedTabState.value = "circle"
            }
        }
    }

    companion object {
        const val EXTRA_START_TAB = "extra_start_tab"
        const val EXTRA_QUICK_START_FOCUS = "extra_quick_start_focus"
    }
}
