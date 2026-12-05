package com.rely.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rely.app.ui.RelyController
import com.rely.app.ui.components.RelyMark
import com.rely.app.ui.components.RelyPrimaryButton
import com.rely.app.ui.theme.LocalRelyPalette

@Composable
fun OnboardingDialog(
    controller: RelyController,
    onDismiss: () -> Unit
) {
    val palette = LocalRelyPalette.current
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var choseBankingMode by remember { mutableStateOf(controller.bankingModeEnabled) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RelyMark(modifier = Modifier.size(32.dp), isFloating = true)
                    TextButton(onClick = onDismiss) {
                        Text("Skip")
                    }
                }

                AnimatedContent(
                    targetState = step,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "onboardingStep"
                ) { currentStep ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (currentStep == 0) {
                            Text(
                                text = "Choose your setup mode",
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "You can change this anytime in Settings → Compatibility.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )

                            ModeChoiceCard(
                                title = "Counter mode",
                                description = "Enables Shorts & Reels item counting in YouTube and Instagram plus the floating counter chip.",
                                selected = !choseBankingMode,
                                onClick = {
                                    choseBankingMode = false
                                    controller.setBankingMode(false)
                                }
                            )

                            ModeChoiceCard(
                                title = "Banking mode",
                                description = "Keeps the optional Shorts/Reels counter and overlays paused so banking/UPI apps remain unaffected. App limits, Focus, and Usage still work.",
                                selected = choseBankingMode,
                                onClick = {
                                    choseBankingMode = true
                                    controller.setBankingMode(true)
                                }
                            )
                        } else {
                            Text(
                                text = if (choseBankingMode) "Banking mode permissions" else "Counter mode permissions",
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "Android requires you to change system permissions in Settings; Rely cannot grant or revoke them silently.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )

                            SetupPermissionRow(
                                title = "Usage Access",
                                detail = "Needed for app limits, Usage stats, and hiding the counter outside YouTube/Instagram.",
                                isGranted = controller.hasUsageAccess,
                                buttonLabel = if (controller.hasUsageAccess) "Granted" else "Open Usage Settings",
                                onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                            )

                            if (!choseBankingMode) {
                                SetupPermissionRow(
                                    title = "Display over other apps",
                                    detail = "Optional: shows the floating Shorts/Reels chip only while YouTube Shorts or Instagram Reels is open.",
                                    isGranted = controller.hasOverlayPermission,
                                    buttonLabel = if (controller.hasOverlayPermission) "Granted" else "Open Overlay Settings",
                                    onClick = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                        )
                                    }
                                )
                                SetupPermissionRow(
                                    title = "Accessibility (Shorts & Reels)",
                                    detail = "Optional: detects new Shorts/Reels items locally. Some banking apps block Accessibility services.",
                                    isGranted = controller.hasAccessibilityCounter,
                                    buttonLabel = if (controller.hasAccessibilityCounter) "Enabled" else "Open Accessibility Settings",
                                    onClick = {
                                        controller.toggleShortFormAutoCounter(true)
                                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                    }
                                )
                            } else {
                                SetupPermissionRow(
                                    title = "Accessibility & Overlay",
                                    detail = "Paused in Banking mode. Open Settings if you need to turn off previously granted system permissions.",
                                    isGranted = !controller.hasAccessibilityCounter && !controller.hasOverlayPermission,
                                    grantedLabel = "OFF",
                                    missingLabel = "Review",
                                    buttonLabel = "Accessibility Settings",
                                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                                    secondaryButtonLabel = "Overlay Settings",
                                    onSecondaryClick = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > 0) {
                        TextButton(onClick = { step = 0 }) {
                            Text("Back")
                        }
                    } else {
                        Text(
                            text = "Step 1 of 2",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkMuted
                        )
                    }
                    RelyPrimaryButton(
                        text = if (step == 0) "Next" else "Finish setup",
                        onClick = {
                            if (step == 0) {
                                controller.setBankingMode(choseBankingMode)
                                step = 1
                            } else {
                                onDismiss()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeChoiceCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalRelyPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.accentSurface else palette.surfaceFold,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.accentRocket else palette.hairlineBorder
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Text(
                    text = if (selected) "Selected" else "Choose",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) palette.accentRocket else palette.inkMuted
                )
            }
            Text(description, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
        }
    }
}

@Composable
private fun SetupPermissionRow(
    title: String,
    detail: String,
    isGranted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit,
    grantedLabel: String = "ON",
    missingLabel: String = "OFF",
    secondaryButtonLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null
) {
    val palette = LocalRelyPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceFold,
        border = BorderStroke(1.dp, palette.hairlineBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Text(
                    text = if (isGranted) grantedLabel else missingLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isGranted) palette.accentSage else palette.inkMuted
                )
            }
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onClick, modifier = Modifier.weight(1f)) {
                    Text(buttonLabel)
                }
                if (secondaryButtonLabel != null && onSecondaryClick != null) {
                    OutlinedButton(onClick = onSecondaryClick, modifier = Modifier.weight(1f)) {
                        Text(secondaryButtonLabel)
                    }
                }
            }
        }
    }
}
