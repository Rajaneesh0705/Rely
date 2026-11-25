package com.paperflight.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.paperflight.app.data.AndroidUsageAnalyzer
import com.paperflight.app.data.AppLimitsStorage
import com.paperflight.app.data.EmergencyPasscodeManager
import com.paperflight.app.data.LocalDemoCircleRepository
import com.paperflight.app.data.PaperFlightStorage
import com.paperflight.app.data.TeluguMessageRepository
import com.paperflight.app.data.ThemePreferences
import com.paperflight.app.data.UsagePreferencesStorage
import com.paperflight.app.ui.PaperFlightController
import com.paperflight.app.ui.navigation.PaperFlightShell
import com.paperflight.app.ui.theme.PaperFlightTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var requestedTabState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedTabState.value = intent?.getStringExtra(EXTRA_START_TAB)

        val themePreferences = ThemePreferences(applicationContext)
        val storage = PaperFlightStorage(applicationContext)
        val passcodeManager = EmergencyPasscodeManager(applicationContext)
        val teluguMessages = TeluguMessageRepository(applicationContext)
        val limitsStorage = AppLimitsStorage(applicationContext)
        val usageStorage = UsagePreferencesStorage(applicationContext)
        val usageAnalyzer = AndroidUsageAnalyzer(applicationContext, usageStorage)
        val circleRepository = LocalDemoCircleRepository(applicationContext)

        setContent {
            var themeMode by remember { mutableStateOf(themePreferences.loadThemeMode()) }
            val controller = remember {
                PaperFlightController(
                    appContext = applicationContext,
                    storage = storage,
                    passcodeManager = passcodeManager,
                    teluguMessages = teluguMessages,
                    limitsStorage = limitsStorage,
                    usageStorage = usageStorage,
                    usageAnalyzer = usageAnalyzer,
                    circleRepository = circleRepository
                )
            }
            var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

            LaunchedEffect(controller.activeSession?.sessionId, controller.activeSession?.isPaused, controller.activeSession?.phase) {
                while (controller.activeSession != null && controller.activeSession?.isPaused == false) {
                    nowMs = System.currentTimeMillis()
                    controller.tick(nowMs)
                    delay(1000L)
                }
                nowMs = System.currentTimeMillis()
            }

            PaperFlightTheme(themeMode = themeMode) {
                PaperFlightShell(
                    themeMode = themeMode,
                    controller = controller,
                    nowMs = nowMs,
                    requestedTab = requestedTabState.value,
                    onConsumeRequestedTab = { requestedTabState.value = null },
                    onSelectTheme = { selected ->
                        themeMode = selected
                        themePreferences.saveThemeMode(selected)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTabState.value = intent.getStringExtra(EXTRA_START_TAB)
    }

    companion object {
        const val EXTRA_START_TAB = "extra_start_tab"
    }
}
