package com.rely.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rely.app.domain.ActiveSessionState
import com.rely.app.domain.FocusEngine
import com.rely.app.domain.FocusMode
import com.rely.app.domain.FocusSessionConfig
import com.rely.app.domain.SessionPhase
import com.rely.app.domain.StarterBlockedApps
import com.rely.app.guardrail.BiometricLockStatus
import com.rely.app.ui.RelyController
import com.rely.app.ui.components.RelyCard
import com.rely.app.ui.components.RelyMark
import com.rely.app.ui.components.RelyPrimaryButton
import com.rely.app.ui.components.RelyScreenHeader
import com.rely.app.ui.components.RelySegmentedBar
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelyMotion
import com.rely.app.ui.theme.RelySpacing
import java.util.Locale

private enum class FocusSubTab(val label: String) {
    SESSION("Session"),
    SCHEDULES("Schedules")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTabScreen(
    controller: RelyController,
    nowMs: Long,
    onNavigateHome: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val active = controller.activeSession
    if (active != null) {
        ActiveFocusFullScreen(
            session = active,
            nowMs = nowMs,
            controller = controller,
            onNavigateHome = onNavigateHome,
            modifier = modifier
        )
        return
    }

    val palette = LocalRelyPalette.current
    var subTab by remember { mutableStateOf(FocusSubTab.SESSION) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = RelySpacing.screenHorizontal, vertical = RelySpacing.screenVertical),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RelyScreenHeader(
            title = "Focus",
            onRocketClick = onNavigateHome
        )

        RelySegmentedBar(
            items = FocusSubTab.entries,
            selected = subTab,
            labelOf = { it.label },
            onSelect = { subTab = it }
        )

        if (subTab == FocusSubTab.SCHEDULES) {
            SchedulesSection(
                controller = controller,
                onLaunchSchedule = { controller.startFromSchedule(it) }
            )
            return
        }

        var selectedMode by remember { mutableStateOf(FocusMode.POMODORO) }
        var focusMinutes by remember { mutableIntStateOf(25) }
        var useCustomDuration by remember { mutableStateOf(false) }
        var customHours by remember { mutableIntStateOf(0) }
        var customMinutes by remember { mutableIntStateOf(35) }
        var breakMinutes by remember { mutableIntStateOf(5) }
        var maxBreaks by remember { mutableIntStateOf(2) }
        var selectedApps by remember {
            mutableStateOf(setOf("com.google.android.youtube", "com.instagram.android"))
        }
        var showPasscodeSetup by remember { mutableStateOf(false) }
        var showFocusDurationPicker by remember { mutableStateOf(false) }
        var showBreakDurationPicker by remember { mutableStateOf(false) }
        var showBreakCountPicker by remember { mutableStateOf(false) }

        val effectiveFocusMinutes = if (useCustomDuration) (customHours * 60 + customMinutes) else focusMinutes
        val durationValid = selectedMode == FocusMode.STOPWATCH || effectiveFocusMinutes > 0

        val context = LocalContext.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(RelySpacing.sectionGap)
        ) {
            controller.visibleFocusNote?.let { note ->
                RelyCard(backgroundColor = palette.surfaceFold, modifier = Modifier.fillMaxWidth()) {
                    Text(note.badgeText, style = MaterialTheme.typography.labelMedium, color = palette.accentSage)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(note.title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(note.detail, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { controller.dismissFocusNote() }) {
                        Text("OK")
                    }
                }
            }

            RelySegmentedBar(
                items = FocusMode.entries,
                selected = selectedMode,
                labelOf = { it.label },
                onSelect = { selectedMode = it }
            )

            // Compact Tap-to-Open Duration & Breaks Selectors
            RelyCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                if (selectedMode != FocusMode.STOPWATCH) {
                    val labelHours = effectiveFocusMinutes / 60
                    val labelMins = effectiveFocusMinutes % 60
                    val formattedDuration = if (labelHours > 0) "${labelHours}h ${labelMins}m" else "${labelMins}m"
                    CompactSelectorRow(
                        label = "Focus duration",
                        value = formattedDuration,
                        onClick = { showFocusDurationPicker = true }
                    )
                    HorizontalDivider(color = palette.hairlineBorder)
                }
                CompactSelectorRow(
                    label = "Break duration",
                    value = "${breakMinutes}m",
                    onClick = { showBreakDurationPicker = true }
                )
                HorizontalDivider(color = palette.hairlineBorder)
                CompactSelectorRow(
                    label = "Breaks allowed",
                    value = if (maxBreaks == 0) "None" else "$maxBreaks",
                    onClick = { showBreakCountPicker = true }
                )
            }

            // Apps to pause
            RelyCard(modifier = Modifier.fillMaxWidth()) {
                Text("Apps to pause", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StarterBlockedApps.catalog.forEach { app ->
                        val picked = app.packageName in selectedApps
                        FilterChip(
                            selected = picked,
                            onClick = {
                                selectedApps = if (picked) selectedApps - app.packageName else selectedApps + app.packageName
                            },
                            label = { Text(app.displayName) }
                        )
                    }
                }
            }

            // Lock-screen option (Device Admin only when user enables Focus lock)
            RelyCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Require PIN / pattern / password", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        Text(
                            text = controller.biometricLockStatus.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (controller.biometricLockStatus == BiometricLockStatus.NEEDS_ADMIN_REACTIVATION) {
                                palette.accentDanger
                            } else {
                                palette.inkSecondary
                            }
                        )
                    }
                    Switch(
                        checked = controller.biometricLockEnabled,
                        enabled = controller.biometricLockStatus != BiometricLockStatus.NEEDS_ADMIN_REACTIVATION,
                        onCheckedChange = { controller.setBiometricLockDuringFocus(it) }
                    )
                }

                if (controller.biometricLockEnabled &&
                    controller.biometricLockStatus == BiometricLockStatus.NEEDS_ADMIN
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = { context.startActivity(controller.buildActivateDeviceAdminIntent()) }) {
                        Text("Activate Device Admin")
                    }
                }
                if (controller.biometricLockStatus == BiometricLockStatus.NEEDS_ADMIN_REACTIVATION) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        context.startActivity(controller.buildDeviceAdminSettingsIntent())
                    }) {
                        Text("Open Android security settings")
                    }
                }
            }

            // Secondary passcode row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (controller.hasEmergencyPasscode) "Override passcode set" else "No override passcode",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
                TextButton(onClick = { showPasscodeSetup = true }) {
                    Text(if (controller.hasEmergencyPasscode) "Change" else "Set passcode")
                }
            }

            RelyPrimaryButton(
                text = "Start focus",
                enabled = durationValid,
                onClick = {
                    if (!durationValid) return@RelyPrimaryButton
                    controller.startSession(
                        FocusSessionConfig(
                            mode = selectedMode,
                            focusMinutes = effectiveFocusMinutes,
                            breakMinutes = breakMinutes,
                            maxBreaks = maxBreaks,
                            selectedAppPackages = selectedApps
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        if (showPasscodeSetup) {
            EmergencyOverrideDialog(
                hasPasscode = false,
                onCreatePasscode = {
                    controller.setEmergencyPasscode(it)
                    showPasscodeSetup = false
                },
                onConfirmOverride = { _, _ -> false },
                onDismiss = { showPasscodeSetup = false }
            )
        }

        if (showFocusDurationPicker) {
            Dialog(onDismissRequest = { showFocusDurationPicker = false }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.hairlineBorder)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Focus duration", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 25, 45, 60, 90).forEach { mins ->
                                FilterChip(
                                    selected = !useCustomDuration && focusMinutes == mins,
                                    onClick = {
                                        useCustomDuration = false
                                        focusMinutes = mins
                                        showFocusDurationPicker = false
                                    },
                                    label = { Text("${mins}m") }
                                )
                            }
                            FilterChip(
                                selected = useCustomDuration,
                                onClick = { useCustomDuration = true },
                                label = { Text("Custom") }
                            )
                        }
                        if (useCustomDuration) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { if (customHours > 0) customHours-- }) { Text("-") }
                                    Text("${customHours}h", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                                    OutlinedButton(onClick = { if (customHours < 12) customHours++ }) { Text("+") }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = {
                                        customMinutes = if (customMinutes >= 5) customMinutes - 5 else 55
                                    }) { Text("-") }
                                    Text("${customMinutes}m", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                                    OutlinedButton(onClick = {
                                        customMinutes = (customMinutes + 5) % 60
                                    }) { Text("+") }
                                }
                            }
                            if (!durationValid) {
                                Text("Choose at least 5 minutes.", style = MaterialTheme.typography.bodyMedium, color = palette.accentRocket)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = { if (durationValid) showFocusDurationPicker = false },
                                enabled = durationValid
                            ) { Text("Done") }
                        }
                    }
                }
            }
        }

        if (showBreakDurationPicker) {
            CompactOptionPickerDialog(
                title = "Break duration",
                options = listOf(3, 5, 10, 15),
                selected = breakMinutes,
                labelOf = { "${it}m" },
                onSelect = {
                    breakMinutes = it
                    showBreakDurationPicker = false
                },
                onDismiss = { showBreakDurationPicker = false }
            )
        }

        if (showBreakCountPicker) {
            CompactOptionPickerDialog(
                title = "Breaks allowed",
                options = (0..4).toList(),
                selected = maxBreaks,
                labelOf = { if (it == 0) "No breaks" else "$it break${if (it == 1) "" else "s"}" },
                onSelect = {
                    maxBreaks = it
                    showBreakCountPicker = false
                },
                onDismiss = { showBreakCountPicker = false }
            )
        }
    }
}

@Composable
private fun CompactSelectorRow(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    val palette = LocalRelyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
        Text("$value  ›", style = MaterialTheme.typography.titleMedium, color = palette.accentRocket)
    }
}

@Composable
private fun <T> CompactOptionPickerDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRelyPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                options.forEach { opt ->
                    val isSelected = opt == selected
                    OutlinedButton(
                        onClick = { onSelect(opt) },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, if (isSelected) palette.accentRocket else palette.hairlineBorder)
                    ) {
                        Text(
                            text = labelOf(opt),
                            color = if (isSelected) palette.accentRocket else palette.inkPrimary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
private fun ActiveFocusFullScreen(
    session: ActiveSessionState,
    nowMs: Long,
    controller: RelyController,
    onNavigateHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRelyPalette.current
    val reducedMotion = RelyMotion.isReducedMotion()
    var showOverrideDialog by remember { mutableStateOf(false) }

    val isBreak = session.phase == SessionPhase.BREAK
    val displayMs = when {
        isBreak -> FocusEngine.remainingBreakMs(session, nowMs)
        session.config.mode == FocusMode.STOPWATCH -> FocusEngine.currentFocusElapsedMs(session, nowMs)
        else -> FocusEngine.remainingFocusMs(session, nowMs) ?: 0L
    }

    val totalTargetMs = when {
        isBreak -> session.config.breakMinutes * 60_000L
        session.config.mode == FocusMode.STOPWATCH -> 0L
        else -> session.config.focusMinutes * 60_000L
    }
    val rawProgress = if (totalTargetMs > 0L) {
        (1f - (displayMs.toFloat() / totalTargetMs.toFloat())).coerceIn(0f, 1f)
    } else 0f
    val progress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else RelyMotion.FAST_MS),
        label = "sessionProgress"
    )

    val blockedNames = StarterBlockedApps.catalog
        .filter { it.packageName in session.config.selectedAppPackages }
        .joinToString(", ") { it.displayName }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top bar: tappable rocket returns Home without ending session
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RelyMark(
                modifier = Modifier.size(30.dp),
                onClick = onNavigateHome
            )
            Text(
                text = when {
                    isBreak -> "Break"
                    session.isPaused -> "Paused"
                    session.config.mode == FocusMode.POMODORO -> "Round ${session.pomodoroRound}"
                    else -> session.config.mode.label
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (isBreak) palette.accentSage else palette.accentRocket
            )
        }

        // Calm centerpiece clock & progress
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = formatClock(displayMs),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 54.sp,
                    lineHeight = 60.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.inkPrimary
            )

            if (totalTargetMs > 0L) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(0.72f),
                    color = if (isBreak) palette.accentSage else palette.accentRocket,
                    trackColor = palette.surfaceFold
                )
            }

            if (blockedNames.isNotBlank()) {
                Text(
                    text = "Paused: $blockedNames",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
            if (session.config.maxBreaks > 0) {
                Text(
                    text = "${session.breaksRemaining} break${if (session.breaksRemaining == 1) "" else "s"} left",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkMuted
                )
            }

            if (isBreak) {
                controller.visibleFocusNote?.let { note ->
                    Spacer(modifier = Modifier.height(6.dp))
                    RelyCard(backgroundColor = palette.surfaceFold, modifier = Modifier.fillMaxWidth()) {
                        Text(note.badgeText, style = MaterialTheme.typography.labelMedium, color = palette.accentSage)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(note.title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(note.detail, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                        TextButton(onClick = { controller.dismissFocusNote() }) {
                            Text("OK")
                        }
                    }
                }
            }
        }

        // Primary controls & secondary override/abandon
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { controller.togglePause() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (session.isPaused) "Resume" else "Pause")
                }

                if (isBreak) {
                    Button(
                        onClick = { controller.returnToFocus() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentSage,
                            contentColor = palette.surface
                        )
                    ) {
                        Text("Back to focus")
                    }
                } else if (session.config.maxBreaks > 0) {
                    OutlinedButton(
                        onClick = { controller.takeBreak() },
                        enabled = session.breaksRemaining > 0,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (session.breaksRemaining > 0) "Take break" else "No breaks")
                    }
                }
            }

            RelyPrimaryButton(
                text = "Finish session",
                onClick = { controller.completeSession() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(onClick = { showOverrideDialog = true }) {
                    Text("Emergency override", color = palette.inkSecondary)
                }
                TextButton(onClick = { controller.abandonSession() }) {
                    Text("Abandon", color = palette.inkMuted)
                }
            }
        }
    }

    if (showOverrideDialog) {
        EmergencyOverrideDialog(
            hasPasscode = controller.hasEmergencyPasscode,
            onCreatePasscode = { controller.setEmergencyPasscode(it) },
            onConfirmOverride = { code, reason ->
                controller.performEmergencyOverride(passcode = code, reason = reason)
            },
            onDismiss = { showOverrideDialog = false }
        )
    }
}

private fun formatClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}
