package com.paperflight.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.paperflight.app.domain.AppLimitStatus
import com.paperflight.app.domain.MAX_APP_LIMIT_MINUTES
import com.paperflight.app.domain.SHORT_FORM_BLOCK_THRESHOLD
import com.paperflight.app.domain.ShortFormTrackingMode
import com.paperflight.app.ui.PaperFlightController
import com.paperflight.app.ui.components.PaperCard
import com.paperflight.app.ui.theme.LocalPaperPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LimitsScreen(
    controller: PaperFlightController,
    modifier: Modifier = Modifier
) {
    val palette = LocalPaperPalette.current
    val context = LocalContext.current
    var showAppPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        controller.refreshPermissionsAndUsage()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("APP LIMITS & GUARDRAILS", style = MaterialTheme.typography.labelMedium, color = palette.accentRocket)
                Text("Daily Limits", style = MaterialTheme.typography.headlineLarge, color = palette.inkPrimary)
            }
            Button(
                onClick = {
                    controller.loadInstalledAppsIfNeeded()
                    showAppPicker = true
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.paperSheet)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add App")
            }
        }

        controller.bannerMessage?.let { msg ->
            PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
                Text(msg.text, style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(msg.englishHint, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                TextButton(onClick = { controller.dismissBanner() }) { Text("Dismiss") }
            }
        }

        // Transparent Permissions & Monitoring Control
        PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
            Text("Local Guardrail Permissions", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "PaperFlight checks foreground apps locally on your phone to enforce limits. Screen contents are never read or transmitted, and you can disable permissions anytime.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (controller.hasUsageAccess) "Usage Access: On" else "Grant Usage Access")
                }
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (controller.hasOverlayPermission) "Overlay: On" else "Grant Overlay")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Active Blocking Monitor", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                    Text(
                        text = if (controller.hasUsageAccess && controller.hasOverlayPermission) {
                            "Prompts PaperFlight's blocker screen when a limited or focus-held app opens."
                        } else {
                            "Grant Usage Access and Overlay permission above to enable blocking."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
                Switch(
                    checked = controller.monitoringEnabled,
                    enabled = controller.hasUsageAccess && controller.hasOverlayPermission,
                    onCheckedChange = { controller.setGuardrailMonitoring(it) }
                )
            }
        }

        // Combined Shorts & Reels Counter (Honest Mode)
        val counter = controller.counterState
        PaperCard(modifier = Modifier.fillMaxWidth()) {
            Text("SHORTS & REELS GUARDRAIL", style = MaterialTheme.typography.labelMedium, color = palette.accentCobalt)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (counter.trackingMode == ShortFormTrackingMode.UNAVAILABLE_EXACT && counter.combinedCount == 0) {
                    "Automatic Count: Unavailable"
                } else {
                    "${counter.combinedCount} / $SHORT_FORM_BLOCK_THRESHOLD (Estimated)"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(counter.trackingMode.explanation, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)

            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShortFormTrackingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = counter.trackingMode == mode,
                        onClick = { controller.setShortFormTrackingMode(mode) },
                        label = { Text(if (mode == ShortFormTrackingMode.UNAVAILABLE_EXACT) "Strict (No Guessing)" else "Estimate + Check-in") }
                    )
                }
            }

            if (counter.trackingMode == ShortFormTrackingMode.ESTIMATED_BY_SESSION) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { controller.logManualShortFormCheckIn(shortsDelta = 10, reelsDelta = 0) }) {
                        Text("+10 Shorts")
                    }
                    OutlinedButton(onClick = { controller.logManualShortFormCheckIn(shortsDelta = 0, reelsDelta = 10) }) {
                        Text("+10 Reels")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.hairlineBorder)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Allow YouTube Learning", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Text(
                        text = "Never silently blocks YouTube when you need it for study. Only whole-app fallback blocks YouTube if turned off.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
                Switch(
                    checked = counter.youtubeLearningMode,
                    onCheckedChange = { controller.setYoutubeLearningMode(it) }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Whole-App Fallback at 350", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Text(
                        text = "Because Shorts/Reels feeds cannot be blocked separately without Accessibility inspection, block Instagram (and non-learning YouTube) at 350.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
                Switch(
                    checked = counter.wholeAppFallbackAt350,
                    onCheckedChange = { controller.setWholeAppFallbackAt350(it) }
                )
            }
        }

        // Per-App Daily Limits (up to 4 hours = 240 min)
        controller.limitStatuses().forEach { status ->
            AppLimitCard(
                status = status,
                hasUsageAccess = controller.hasUsageAccess,
                onChangeMinutes = { mins ->
                    controller.upsertAppLimit(
                        packageName = status.rule.packageName,
                        appName = status.rule.appName,
                        dailyLimitMinutes = mins,
                        isEnabled = status.rule.isEnabled
                    )
                },
                onToggle = { enabled ->
                    controller.upsertAppLimit(
                        packageName = status.rule.packageName,
                        appName = status.rule.appName,
                        dailyLimitMinutes = status.rule.dailyLimitMinutes,
                        isEnabled = enabled
                    )
                },
                onDelete = { controller.removeAppLimit(status.rule.packageName) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showAppPicker) {
        InstalledAppPickerDialog(
            apps = controller.installedApps,
            alreadyAdded = controller.appLimits.map { it.packageName }.toSet(),
            onPick = { app ->
                controller.upsertAppLimit(
                    packageName = app.packageName,
                    appName = app.appName,
                    dailyLimitMinutes = 60,
                    isEnabled = true
                )
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false }
        )
    }
}

@Composable
private fun AppLimitCard(
    status: AppLimitStatus,
    hasUsageAccess: Boolean,
    onChangeMinutes: (Int) -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalPaperPalette.current
    val rule = status.rule
    val progress = (status.usedMinutes.toFloat() / rule.dailyLimitMinutes.toFloat()).coerceIn(0f, 1f)

    PaperCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(rule.appName, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Text(
                    text = if (hasUsageAccess) {
                        "Used: ${status.usedMinutes}m • Remaining: ${status.remainingMinutes}m • Limit: ${rule.dailyLimitMinutes}m"
                    } else {
                        "Limit: ${rule.dailyLimitMinutes}m (Grant Usage Access to read usage)"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (status.isLimitReached) palette.accentRocket else palette.inkSecondary
                )
            }
            Switch(checked = rule.isEnabled, onCheckedChange = onToggle)
        }

        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = if (status.isLimitReached) palette.accentRocket else palette.accentSage,
            trackColor = palette.paperFold
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onChangeMinutes((rule.dailyLimitMinutes - 15).coerceAtLeast(15)) }) {
                    Text("-15m")
                }
                OutlinedButton(onClick = { onChangeMinutes((rule.dailyLimitMinutes + 15).coerceAtMost(MAX_APP_LIMIT_MINUTES)) }) {
                    Text("+15m")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (rule.isEnabled) "Active" else "Paused",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (rule.isEnabled) palette.accentSage else palette.inkMuted
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove limit", tint = palette.accentRocket)
                }
            }
        }
    }
}

@Composable
private fun InstalledAppPickerDialog(
    apps: List<com.paperflight.app.domain.InstalledAppInfo>,
    alreadyAdded: Set<String>,
    onPick: (com.paperflight.app.domain.InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPaperPalette.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query, alreadyAdded) {
        apps.filter {
            it.packageName !in alreadyAdded &&
                (query.isBlank() || it.appName.contains(query, ignoreCase = true))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.paperSheet,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Add App Limit (Max 4h)", style = MaterialTheme.typography.headlineMedium, color = palette.inkPrimary)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search installed apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filtered.isEmpty()) {
                        Text("No matching launchable apps found.", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                    } else {
                        filtered.take(40).forEach { app ->
                            OutlinedButton(
                                onClick = { onPick(app) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(app.appName, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Close")
                }
            }
        }
    }
}
