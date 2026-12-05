package com.rely.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rely.app.domain.AppLimitStatus
import com.rely.app.domain.InstalledAppInfo
import com.rely.app.domain.MAX_APP_LIMIT_MINUTES
import com.rely.app.domain.SHORT_FORM_BLOCK_THRESHOLD
import com.rely.app.ui.RelyController
import com.rely.app.ui.components.RelyCard
import com.rely.app.ui.components.RelyHelpDialog
import com.rely.app.ui.components.RelyScreenHeader
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelySpacing

@Composable
fun LimitsScreen(
    controller: RelyController,
    onNavigateHome: () -> Unit = {},
    onOpenCompatibility: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalRelyPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAppPicker by remember { mutableStateOf(false) }
    var showHowItWorks by remember { mutableStateOf(false) }
    var editingBreakRule by remember { mutableStateOf<com.rely.app.domain.AppLimitRule?>(null) }
    var overrideTargetPkg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        controller.refreshPermissionsAndUsage()
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = RelySpacing.screenHorizontal, vertical = RelySpacing.screenVertical),
        verticalArrangement = Arrangement.spacedBy(RelySpacing.sectionGap)
    ) {
        RelyScreenHeader(
            title = "Limits",
            onRocketClick = onNavigateHome,
            trailing = {
                Button(
                    onClick = {
                        controller.loadInstalledAppsIfNeeded()
                        showAppPicker = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentRocket,
                        contentColor = palette.surface
                    )
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add app")
                }
            }
        )

        // Distinct Permission & Enforcement Status Card
        val hasUsage = controller.hasUsageAccess
        val hasOverlay = controller.hasOverlayPermission
        val enforcementRunning = controller.monitoringEnabled && hasUsage

        RelyCard(backgroundColor = palette.surfaceFold, modifier = Modifier.fillMaxWidth()) {
            val statusText = when {
                !hasUsage -> "Usage monitoring off: allow Usage Access"
                enforcementRunning -> "Blocking active via Usage Access (no Accessibility or Overlay)"
                else -> "Blocking paused"
            }
            val statusColor = when {
                enforcementRunning -> palette.accentSage
                !hasUsage -> palette.accentRocket
                else -> palette.inkSecondary
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("App blocking", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Text(statusText, style = MaterialTheme.typography.bodyMedium, color = statusColor)
                }
                Switch(
                    checked = controller.monitoringEnabled,
                    enabled = hasUsage,
                    onCheckedChange = { controller.setGuardrailMonitoring(it) }
                )
            }

            if (!hasUsage) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Allow Usage Access")
                }
            } else {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onOpenCompatibility) {
                    Text("Banking compatibility & permissions")
                }
            }
        }

        // Per-App Daily Limits
        val statuses = controller.limitStatuses()
        if (statuses.isEmpty()) {
            RelyCard(modifier = Modifier.fillMaxWidth()) {
                Text("No app limits yet", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap Add app to set a calm daily time limit for any app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
        }
        statuses.forEach { status ->
            AppLimitCard(
                status = status,
                hasUsageAccess = hasUsage,
                enforcementRunning = enforcementRunning,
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
                onEditBreaks = { editingBreakRule = status.rule },
                onEmergencyOverride = if (status.isLimitReached && !status.isBypassedToday) {
                    { overrideTargetPkg = status.rule.packageName }
                } else null,
                onDelete = {
                    val removedRule = status.rule
                    controller.removeAppLimit(removedRule.packageName)
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = "Removed ${removedRule.appName} limit",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Short
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            controller.restoreAppLimit(removedRule)
                        }
                    }
                }
            )
        }

        // Concise Shorts & Reels Counter Card
        val counter = controller.counterState
        val hasAccessibility = controller.hasAccessibilityCounter
        RelyCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Shorts & Reels counter", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Text(
                        text = when {
                            controller.bankingModeEnabled ->
                                "${counter.combinedCount} / $SHORT_FORM_BLOCK_THRESHOLD today • Paused (Banking mode)"
                            hasAccessibility && !controller.shortFormSignalReliable ->
                                "Tracking unavailable"
                            hasAccessibility && controller.shortFormAutoCounterEnabled ->
                                "${counter.combinedCount} / $SHORT_FORM_BLOCK_THRESHOLD today • Active"
                            else ->
                                "${counter.combinedCount} / $SHORT_FORM_BLOCK_THRESHOLD today • Off"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            controller.bankingModeEnabled || (hasAccessibility && !controller.shortFormSignalReliable) -> palette.warning
                            hasAccessibility -> palette.accentSage
                            else -> palette.inkSecondary
                        }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showHowItWorks = true }) {
                        Text("Info")
                    }
                    Switch(
                        checked = controller.shortFormAutoCounterEnabled && hasAccessibility && !controller.bankingModeEnabled,
                        enabled = !controller.bankingModeEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                controller.toggleShortFormAutoCounter(true)
                                if (!hasAccessibility) {
                                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                }
                            } else {
                                controller.toggleShortFormAutoCounter(false)
                            }
                        }
                    )
                }
            }

            if (controller.bankingModeEnabled || (!hasAccessibility && controller.shortFormAutoCounterEnabled) || hasAccessibility) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasAccessibility) {
                        OutlinedButton(
                            onClick = { controller.pauseAccessibilityCounter() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Pause counter")
                        }
                    }
                    if (controller.bankingModeEnabled) {
                        OutlinedButton(
                            onClick = onOpenCompatibility,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Banking mode ON")
                        }
                    } else if (!hasAccessibility) {
                        OutlinedButton(
                            onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Enable in Settings")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.hairlineBorder)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Floating counter", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                    Text(
                        text = when {
                            controller.bankingModeEnabled -> "Paused in Banking mode"
                            hasOverlay && hasUsage -> "Over YouTube Shorts & Instagram Reels"
                            else -> "Needs Usage & Overlay permission"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
                Switch(
                    checked = controller.floatingCounterEnabled && !controller.bankingModeEnabled,
                    enabled = !controller.bankingModeEnabled && hasUsage && hasOverlay,
                    onCheckedChange = { controller.toggleFloatingCounter(it) }
                )
            }
            if (!hasOverlay && !controller.bankingModeEnabled) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Allow Display over other apps")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Count notification", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                    Text(
                        text = "Optional status-bar notification",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
                Switch(
                    checked = controller.shortFormNotificationEnabled,
                    onCheckedChange = { controller.toggleShortFormNotification(it) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pause apps at 350", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                Switch(
                    checked = counter.wholeAppFallbackAt350,
                    onCheckedChange = { controller.setWholeAppFallbackAt350(it) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(16.dp)
    )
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

    if (showHowItWorks) {
        RelyHelpDialog(
            title = "How limits & Shorts + Reels work",
            bullets = listOf(
                "Enabled app limits block once daily foreground time reaches your limit (up to 4 hours per app) via Usage Access.",
                "Shorts & Reels counting is item-based and observes only YouTube Shorts and Instagram Reels locally—never saving titles, captions, or screenshots.",
                "The floating counter appears only over YouTube Shorts or Instagram Reels when Banking mode is OFF, and hides immediately elsewhere.",
                "Troubleshooting: Some banking/UPI apps refuse to run if any Accessibility service or Display over other apps permission is enabled in Android. Use Pause counter or Banking mode in Compat to disable them."
            ),
            onDismiss = { showHowItWorks = false }
        )
    }

    val breakRule = editingBreakRule
    if (breakRule != null) {
        PerAppBreakDialog(
            rule = breakRule,
            onSave = { breakMins, maxBreaks ->
                controller.upsertAppLimit(
                    packageName = breakRule.packageName,
                    appName = breakRule.appName,
                    dailyLimitMinutes = breakRule.dailyLimitMinutes,
                    isEnabled = breakRule.isEnabled,
                    breakDurationMinutes = breakMins,
                    maxBreaksPerDay = maxBreaks
                )
                editingBreakRule = null
            },
            onDismiss = { editingBreakRule = null }
        )
    }

    val overridePkg = overrideTargetPkg
    if (overridePkg != null) {
        EmergencyOverrideDialog(
            hasPasscode = controller.hasEmergencyPasscode,
            onCreatePasscode = { controller.setEmergencyPasscode(it) },
            onConfirmOverride = { code, reason ->
                val ok = controller.performAppLimitOverride(overridePkg, code, reason)
                if (ok) overrideTargetPkg = null
                ok
            },
            onDismiss = { overrideTargetPkg = null }
        )
    }
}

@Composable
private fun PerAppBreakDialog(
    rule: com.rely.app.domain.AppLimitRule,
    onSave: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRelyPalette.current
    var breakMinutes by remember { mutableStateOf(rule.breakDurationMinutes) }
    var maxBreaks by remember { mutableStateOf(rule.maxBreaksPerDay) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("${rule.appName} breaks", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Break length", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { breakMinutes = (breakMinutes - 1).coerceAtLeast(1) }) { Text("-") }
                        Text("${breakMinutes}m", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        OutlinedButton(onClick = { breakMinutes = (breakMinutes + 1).coerceAtMost(30) }) { Text("+") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Breaks per day", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { maxBreaks = (maxBreaks - 1).coerceAtLeast(0) }) { Text("-") }
                        Text("$maxBreaks", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        OutlinedButton(onClick = { maxBreaks = (maxBreaks + 1).coerceAtMost(10) }) { Text("+") }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(breakMinutes, maxBreaks) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.surface)
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun AppLimitCard(
    status: AppLimitStatus,
    hasUsageAccess: Boolean,
    enforcementRunning: Boolean,
    onChangeMinutes: (Int) -> Unit,
    onToggle: (Boolean) -> Unit,
    onEditBreaks: () -> Unit,
    onEmergencyOverride: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val palette = LocalRelyPalette.current
    val rule = status.rule
    val progress = (status.usedMinutes.toFloat() / rule.dailyLimitMinutes.toFloat()).coerceIn(0f, 1f)

    RelyCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(rule.appName, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                val subtitle = when {
                    !hasUsageAccess -> "${rule.dailyLimitMinutes}m limit • needs Usage Access"
                    !rule.isEnabled -> "${status.usedMinutes}m used • Paused"
                    !enforcementRunning -> "${status.usedMinutes}m used • ${status.remainingMinutes}m left (needs Overlay to block)"
                    status.isBypassedToday -> "${status.usedMinutes}m used • Bypassed today"
                    else -> "${status.usedMinutes}m used • ${status.remainingMinutes}m left (${rule.dailyLimitMinutes}m limit)"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (status.isLimitReached && enforcementRunning) palette.accentRocket else palette.inkSecondary
                )
            }
            Switch(checked = rule.isEnabled, onCheckedChange = onToggle)
        }

        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = if (status.isLimitReached) palette.accentRocket else palette.accentSage,
            trackColor = palette.surfaceFold
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { onChangeMinutes((rule.dailyLimitMinutes - 15).coerceAtLeast(15)) },
                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
            ) {
                Text("-15m")
            }
            OutlinedButton(
                onClick = { onChangeMinutes((rule.dailyLimitMinutes + 15).coerceAtMost(MAX_APP_LIMIT_MINUTES)) },
                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
            ) {
                Text("+15m")
            }
            OutlinedButton(
                onClick = onEditBreaks,
                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
            ) {
                Text("Break ${rule.breakDurationMinutes}m×${rule.maxBreaksPerDay}")
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onEmergencyOverride != null) {
                TextButton(
                    onClick = onEmergencyOverride,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Emergency override", color = palette.inkSecondary)
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                border = BorderStroke(1.dp, palette.accentDanger.copy(alpha = 0.5f))
            ) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Remove ${rule.appName} limit",
                    tint = palette.accentDanger,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Remove", color = palette.accentDanger)
            }
        }
    }
}

@Composable
private fun InstalledAppPickerDialog(
    apps: List<InstalledAppInfo>,
    alreadyAdded: Set<String>,
    onPick: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRelyPalette.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query, alreadyAdded) {
        apps.filter {
            it.packageName !in alreadyAdded &&
                (query.isBlank() || it.appName.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Add app limit (${filtered.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search all apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text("No matching apps found.", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            OutlinedButton(
                                onClick = { onPick(app) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(app.appName, fontWeight = FontWeight.Medium)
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
