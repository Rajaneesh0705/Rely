package com.rely.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rely.app.data.AndroidUsageAnalyzer
import com.rely.app.data.AppLimitsStorage
import com.rely.app.data.ThemePreferences
import com.rely.app.data.UsagePreferencesStorage
import com.rely.app.guardrail.BlockSource
import com.rely.app.ui.components.RelyCard
import com.rely.app.ui.components.RelyMark
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelyTheme

class BlockerActivity : ComponentActivity() {

    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blockedPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "App paused"
        val detail = intent.getStringExtra(EXTRA_DETAIL) ?: "Rely is holding this app back."
        val sourceName = intent.getStringExtra(EXTRA_SOURCE) ?: BlockSource.APP_LIMIT.name
        val blockSource = runCatching { BlockSource.valueOf(sourceName) }.getOrDefault(BlockSource.APP_LIMIT)

        val themePreferences = ThemePreferences(applicationContext)
        val limitsStorage = AppLimitsStorage(applicationContext)
        if (blockedPackage.isNotBlank() && blockedPackage in limitsStorage.loadEssentialPackages()) {
            finish()
            return
        }
        val usageAnalyzer = AndroidUsageAnalyzer(applicationContext, UsagePreferencesStorage(applicationContext))

        val rule = limitsStorage.loadLimits().firstOrNull { it.packageName == blockedPackage }
        val breakState = limitsStorage.loadBreakStatesToday()[blockedPackage]
        val breaksUsed = breakState?.breaksUsedToday ?: 0
        val maxBreaks = rule?.maxBreaksPerDay ?: 0
        val breaksRemaining = (maxBreaks - breaksUsed).coerceAtLeast(0)
        val configuredBreakMins = (rule?.breakDurationMinutes ?: 5).coerceAtLeast(1)

        val usedMinutes = if (usageAnalyzer.hasUsageAccess() && blockedPackage.isNotBlank()) {
            val snap = usageAnalyzer.loadTodaySnapshot()
            ((snap?.apps?.firstOrNull { it.packageName == blockedPackage }?.totalForegroundMs ?: 0L) / 60_000L).toInt()
        } else 0

        val durationChoices = listOf(2, 5, configuredBreakMins)
            .filter { it in 1..configuredBreakMins }
            .distinct()
            .sorted()
            .ifEmpty { listOf(configuredBreakMins) }

        setContent {
            val themeMode = remember { themePreferences.loadThemeMode() }
            val colorPalette = remember { themePreferences.loadColorPalette() }
            var selectedBreakMinutes by remember { mutableIntStateOf(durationChoices.last()) }

            RelyTheme(themeMode = themeMode, colorPalette = colorPalette) {
                val palette = LocalRelyPalette.current
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = palette.canvas
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        RelyCard(modifier = Modifier.fillMaxWidth()) {
                            RelyMark(
                                modifier = Modifier.size(40.dp),
                                onClick = {
                                    startActivity(
                                        Intent(this@BlockerActivity, MainActivity::class.java).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                            putExtra(MainActivity.EXTRA_START_TAB, "home")
                                        }
                                    )
                                    finish()
                                }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.inkPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            if (blockSource == BlockSource.APP_LIMIT && rule != null) {
                                Text(
                                    text = "${rule.appName} • ${usedMinutes}m used / ${rule.dailyLimitMinutes}m limit",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (breaksRemaining > 0) {
                                        "$breaksRemaining of $maxBreaks breaks left today (up to ${configuredBreakMins}m)"
                                    } else {
                                        "No breaks left today"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (breaksRemaining > 0) palette.accentSage else palette.inkMuted
                                )

                                if (breaksRemaining > 0) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        durationChoices.forEach { mins ->
                                            FilterChip(
                                                selected = selectedBreakMinutes == mins,
                                                onClick = { selectedBreakMinutes = mins },
                                                label = { Text("${mins}m") }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            limitsStorage.startAppBreak(
                                                packageName = blockedPackage,
                                                durationMinutes = selectedBreakMinutes,
                                                maxBreaksPerDay = maxBreaks
                                            )
                                            finish()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accentRocket,
                                            contentColor = palette.surface
                                        )
                                    ) {
                                        Text("Take ${selectedBreakMinutes}m break", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            } else {
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.inkSecondary
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = {
                                    startActivity(
                                        Intent(Intent.ACTION_MAIN).apply {
                                            addCategory(Intent.CATEGORY_HOME)
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                        }
                                    )
                                    finish()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Close app")
                            }
                        }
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
