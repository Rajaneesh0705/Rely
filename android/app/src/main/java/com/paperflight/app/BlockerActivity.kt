package com.paperflight.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.paperflight.app.data.AppLimitsStorage
import com.paperflight.app.data.EmergencyPasscodeManager
import com.paperflight.app.data.PaperFlightStorage
import com.paperflight.app.data.ThemePreferences
import com.paperflight.app.domain.FocusEngine
import com.paperflight.app.domain.FocusMode
import com.paperflight.app.domain.OverrideRecord
import com.paperflight.app.guardrail.BlockSource
import com.paperflight.app.ui.components.PaperCard
import com.paperflight.app.ui.components.PaperRocketMark
import com.paperflight.app.ui.screens.EmergencyOverrideDialog
import com.paperflight.app.ui.theme.LocalPaperPalette
import com.paperflight.app.ui.theme.PaperFlightTheme
import java.util.UUID

class BlockerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blockedPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "App Held Back"
        val detail = intent.getStringExtra(EXTRA_DETAIL) ?: "PaperFlight is holding this app back."
        val sourceName = intent.getStringExtra(EXTRA_SOURCE) ?: BlockSource.APP_LIMIT.name
        val blockSource = runCatching { BlockSource.valueOf(sourceName) }.getOrDefault(BlockSource.APP_LIMIT)

        val themePreferences = ThemePreferences(applicationContext)
        val passcodeManager = EmergencyPasscodeManager(applicationContext)
        val focusStorage = PaperFlightStorage(applicationContext)
        val limitsStorage = AppLimitsStorage(applicationContext)

        setContent {
            val themeMode = remember { themePreferences.loadThemeMode() }
            var showOverride by remember { mutableStateOf(false) }
            var hasPasscode by remember { mutableStateOf(passcodeManager.hasPasscode()) }

            PaperFlightTheme(themeMode = themeMode) {
                val palette = LocalPaperPalette.current
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = palette.paperCanvas
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PaperCard(modifier = Modifier.fillMaxWidth()) {
                            PaperRocketMark(modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "PAPERFLIGHT GUARDRAIL",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentRocket
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.inkPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.inkSecondary
                            )
                            Spacer(modifier = Modifier.height(20.dp))

                            Button(
                                onClick = {
                                    startActivity(
                                        Intent(this@BlockerActivity, MainActivity::class.java).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                        }
                                    )
                                    finish()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accentRocket,
                                    contentColor = palette.paperSheet
                                )
                            ) {
                                Text("Return to PaperFlight", fontWeight = FontWeight.SemiBold)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = { showOverride = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Emergency Override")
                            }
                        }
                    }

                    if (showOverride) {
                        EmergencyOverrideDialog(
                            hasPasscode = hasPasscode,
                            onCreatePasscode = {
                                passcodeManager.setPasscode(it)
                                hasPasscode = true
                            },
                            onConfirmOverride = { code, reason ->
                                if (!passcodeManager.verifyPasscode(code)) return@EmergencyOverrideDialog false

                                val nowMs = System.currentTimeMillis()
                                val active = focusStorage.loadActiveSession()
                                val mode = active?.config?.mode ?: FocusMode.TIMER
                                val focusedMins = if (active != null) {
                                    (FocusEngine.currentFocusElapsedMs(active, nowMs) / 60_000L).toInt()
                                } else 0

                                focusStorage.appendOverrideRecord(
                                    OverrideRecord(
                                        id = UUID.randomUUID().toString(),
                                        timestampMs = nowMs,
                                        mode = mode,
                                        reason = reason.ifBlank { "Blocker override ($title)" },
                                        focusedMinutesBeforeOverride = focusedMins
                                    )
                                )

                                if (blockSource == BlockSource.FOCUS_SESSION && active != null) {
                                    FocusEngine.override(active, nowMs)
                                    focusStorage.clearActiveSession()
                                } else if (blockedPackage.isNotBlank()) {
                                    limitsStorage.markPackageBypassedToday(blockedPackage)
                                }

                                showOverride = false
                                finish()
                                true
                            },
                            onDismiss = { showOverride = false }
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_DETAIL = "extra_detail"
        const val EXTRA_SOURCE = "extra_source"
    }
}
