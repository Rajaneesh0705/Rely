package com.rely.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rely.app.data.ThemePreferences
import com.rely.app.ui.components.RelyCard
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelyTheme

class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val themePreferences = ThemePreferences(applicationContext)

        setContent {
            val themeMode = remember { themePreferences.loadThemeMode() }
            val colorPalette = remember { themePreferences.loadColorPalette() }
            RelyTheme(themeMode = themeMode, colorPalette = colorPalette) {
                val palette = LocalRelyPalette.current
                Surface(modifier = Modifier.fillMaxSize(), color = palette.canvas) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("WIDGET SETUP", style = MaterialTheme.typography.labelMedium, color = palette.accentRocket)
                        Text("Choose Widget View", style = MaterialTheme.typography.headlineLarge, color = palette.inkPrimary)
                        Text(
                            text = "Home-screen widgets refresh periodically and open Rely on tap.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )

                        WidgetDisplayMode.entries.forEach { mode ->
                            RelyCard(modifier = Modifier.fillMaxWidth()) {
                                Text(mode.label, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(mode.description, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        RelyWidgetProvider.saveMode(applicationContext, appWidgetId, mode)
                                        RelyWidgetProvider.updateSingleWidget(
                                            applicationContext,
                                            AppWidgetManager.getInstance(applicationContext),
                                            appWidgetId
                                        )
                                        val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                        setResult(Activity.RESULT_OK, resultValue)
                                        finish()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accentRocket,
                                        contentColor = palette.onPrimary
                                    )
                                ) {
                                    Text("Use This Widget", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
