package com.rely.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rely.app.data.RelyColorPalette
import com.rely.app.ui.RelyController
import com.rely.app.ui.components.RelyCard
import com.rely.app.ui.components.RelyScreenHeader
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelySpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompatibilityScreen(
    controller: RelyController,
    selectedPalette: RelyColorPalette = RelyColorPalette.ARCTIC,
    onSelectPalette: (RelyColorPalette) -> Unit = {},
    onReopenSetup: () -> Unit = {},
    onBack: () -> Unit,
    onNavigateHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRelyPalette.current
    val context = LocalContext.current
    var showAddEssentialDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        controller.refreshPermissionsAndUsage()
        controller.loadInstalledAppsIfNeeded()
    }

    val isBankingModeActive = controller.bankingModeEnabled || !controller.hasAccessibilityCounter

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = RelySpacing.screenHorizontal, vertical = RelySpacing.screenVertical),
        verticalArrangement = Arrangement.spacedBy(RelySpacing.sectionGap)
    ) {
        RelyScreenHeader(
            title = "Compatibility",
            subtitle = "Banking & permissions",
            onRocketClick = onNavigateHome,
            trailing = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.inkPrimary
                    )
                }
            }
        )

        // Color Palette Picker & Setup Shortcut
        RelyCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Color palette",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                TextButton(onClick = onReopenSetup) {
                    Text("Reopen setup")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RelyColorPalette.entries.forEach { option ->
                    val isSelected = option == selectedPalette
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectPalette(option) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) palette.accentSurface else palette.surfaceFold,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.accentRocket else palette.hairlineBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                listOf(option.tones[1], option.tones[3], option.tones[4]).forEach { hex ->
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                    )
                                }
                            }
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) palette.accentRocket else palette.inkPrimary
                            )
                        }
                    }
                }
            }
        }

        // Banking mode quick switch
        RelyCard(backgroundColor = palette.surfaceFold, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Banking mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = if (isBankingModeActive) {
                            "Overlays removed and optional Accessibility counter disabled. Android requires you to change system permissions in Settings; Rely cannot revoke them silently."
                        } else {
                            "Banking mode is OFF. Enable Usage Access, Display over other apps, and optional Accessibility below if you want the floating Shorts/Reels counter."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = isBankingModeActive,
                    onCheckedChange = { enabled ->
                        controller.setBankingMode(enabled)
                    }
                )
            }
            if (controller.bankingModeEnabled && controller.hasAccessibilityCounter) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Accessibility is still ON in Android Settings. Turn it off below so banking apps can run.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.accentDanger
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Turn off in Accessibility Settings")
                }
            }
        }

        // 1. Accessibility Service
        CapabilityCard(
            title = "Accessibility service",
            isOn = controller.hasAccessibilityCounter,
            impactLine = "Some banking and payment apps refuse to run while an accessibility service is on.",
            primaryLabel = if (controller.hasAccessibilityCounter) "Pause counter" else "Open settings",
            onPrimaryClick = {
                if (controller.hasAccessibilityCounter) {
                    controller.pauseAccessibilityCounter()
                } else {
                    controller.toggleShortFormAutoCounter(true)
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            },
            secondaryLabel = if (controller.hasAccessibilityCounter) "Settings" else null,
            onSecondaryClick = {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        )

        // 2. Display over other apps (SYSTEM_ALERT_WINDOW)
        CapabilityCard(
            title = "Display over other apps",
            isOn = controller.hasOverlayPermission,
            impactLine = "Used only for the optional Shorts/Reels counter over YouTube/Instagram when Banking mode is OFF. Never shown over banking or payment apps.",
            primaryLabel = if (controller.hasOverlayPermission) "Overlay settings" else "Allow overlay",
            onPrimaryClick = {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                )
            },
            trailingSwitchChecked = controller.floatingCounterEnabled && !controller.bankingModeEnabled,
            trailingSwitchEnabled = controller.hasOverlayPermission && !controller.bankingModeEnabled,
            onTrailingSwitchChange = { enabled ->
                controller.toggleFloatingCounter(enabled)
            }
        )

        // 3. Device Admin
        CapabilityCard(
            title = "Device Admin (Focus lock)",
            isOn = controller.isDeviceAdminActive,
            impactLine = "Locks screen for PIN/pattern/password during Focus; removed automatically when turned off.",
            primaryLabel = if (controller.isDeviceAdminActive) "Turn off & remove" else "Enable Focus lock",
            onPrimaryClick = {
                if (controller.isDeviceAdminActive) {
                    controller.setBiometricLockDuringFocus(false)
                } else {
                    controller.setBiometricLockDuringFocus(true)
                    context.startActivity(controller.buildActivateDeviceAdminIntent())
                }
            },
            secondaryLabel = "Security settings",
            onSecondaryClick = {
                context.startActivity(controller.buildDeviceAdminSettingsIntent())
            }
        )

        // 4. Usage Access
        CapabilityCard(
            title = "Usage access",
            isOn = controller.hasUsageAccess,
            impactLine = "Reads foreground app time locally for limits and Usage; does not trigger banking blocks.",
            primaryLabel = if (controller.hasUsageAccess) "Usage settings" else "Allow usage access",
            onPrimaryClick = {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        )

        // Essential Apps safety net
        RelyCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Essential apps safety net",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Never blocked, overlaid, or counted against limits (${controller.essentialPackages.size} apps).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
                Button(
                    onClick = {
                        controller.loadInstalledAppsIfNeeded()
                        showAddEssentialDialog = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentRocket,
                        contentColor = palette.surface
                    )
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add essential app")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.hairlineBorder)
            Spacer(modifier = Modifier.height(8.dp))

            val installedByPkg = remember(controller.installedApps) {
                controller.installedApps.associateBy { it.packageName }
            }
            val displayedPackages = remember(controller.essentialPackages, installedByPkg) {
                controller.essentialPackages
                    .filter { it in installedByPkg || it.contains("bank") || it.contains("pay") || it.contains("upi") }
                    .sortedBy { installedByPkg[it]?.appName ?: it }
            }

            if (displayedPackages.isEmpty()) {
                Text(
                    text = "Known banking, UPI, wallet, authenticator, SMS, phone, and maps apps are protected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            } else {
                displayedPackages.take(16).forEach { pkg ->
                    val label = installedByPkg[pkg]?.appName ?: pkg
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pkg,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { controller.removeEssentialPackage(pkg) }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Remove $label from essential apps",
                                tint = palette.inkSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddEssentialDialog) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(controller.installedApps, controller.essentialPackages, query) {
            controller.installedApps
                .filter { it.packageName !in controller.essentialPackages }
                .filter {
                    query.isBlank() ||
                        it.appName.contains(query, ignoreCase = true) ||
                        it.packageName.contains(query, ignoreCase = true)
                }
        }
        Dialog(onDismissRequest = { showAddEssentialDialog = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairlineBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Add essential app",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Search installed apps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = {
                                    controller.addEssentialPackage(app.packageName)
                                    showAddEssentialDialog = false
                                }) {
                                    Text("Add")
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddEssentialDialog = false }) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityCard(
    title: String,
    isOn: Boolean,
    impactLine: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    trailingSwitchChecked: Boolean? = null,
    trailingSwitchEnabled: Boolean = true,
    onTrailingSwitchChange: ((Boolean) -> Unit)? = null
) {
    val palette = LocalRelyPalette.current
    RelyCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Text(
                        text = if (isOn) "ON" else "OFF",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isOn) palette.accentSage else palette.inkMuted
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(impactLine, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            }
            if (trailingSwitchChecked != null && onTrailingSwitchChange != null) {
                Switch(
                    checked = trailingSwitchChecked,
                    enabled = trailingSwitchEnabled,
                    onCheckedChange = onTrailingSwitchChange
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onPrimaryClick,
                modifier = Modifier.weight(1f)
            ) {
                Text(primaryLabel)
            }
            if (secondaryLabel != null && onSecondaryClick != null) {
                OutlinedButton(
                    onClick = onSecondaryClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}
