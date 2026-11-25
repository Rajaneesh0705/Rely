package com.paperflight.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperflight.app.domain.ActiveSessionState
import com.paperflight.app.domain.FocusEngine
import com.paperflight.app.domain.FocusMode
import com.paperflight.app.domain.FocusSessionConfig
import com.paperflight.app.domain.SessionPhase
import com.paperflight.app.domain.StarterBlockedApps
import com.paperflight.app.ui.PaperFlightController
import com.paperflight.app.ui.components.PaperCard
import com.paperflight.app.ui.components.PaperRocketMark
import com.paperflight.app.ui.theme.LocalPaperPalette
import java.util.Locale

private enum class FocusSubTab(val label: String) {
    SESSION("Session"),
    SCHEDULES("Schedules")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTabScreen(
    controller: PaperFlightController,
    nowMs: Long,
    modifier: Modifier = Modifier
) {
    val active = controller.activeSession
    if (active != null) {
        ActiveFocusFullScreen(
            session = active,
            nowMs = nowMs,
            controller = controller,
            modifier = modifier
        )
        return
    }

    val palette = LocalPaperPalette.current
    var subTab by remember { mutableStateOf(FocusSubTab.SESSION) }

    Column(modifier = modifier.fillMaxSize()) {
        // Sub-tab switcher: Session vs Schedules
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FocusSubTab.entries.forEach { tab ->
                val selected = tab == subTab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { subTab = tab },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) palette.inkPrimary else palette.paperFold,
                    border = BorderStroke(1.dp, if (selected) palette.inkPrimary else palette.hairlineBorder)
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) palette.paperSheet else palette.inkPrimary,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                    )
                }
            }
        }

        if (subTab == FocusSubTab.SCHEDULES) {
            SchedulesSection(
                controller = controller,
                onLaunchSchedule = { controller.startFromSchedule(it) }
            )
            return
        }

        var selectedMode by remember { mutableStateOf(FocusMode.POMODORO) }
        var focusMinutes by remember { mutableIntStateOf(25) }
        var breakMinutes by remember { mutableIntStateOf(5) }
        var maxBreaks by remember { mutableIntStateOf(2) }
        var selectedApps by remember {
            mutableStateOf(setOf("com.google.android.youtube", "com.instagram.android"))
        }
        var showPasscodeSetup by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            controller.bannerMessage?.let { msg ->
                PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
                    Text(msg.text, style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(msg.englishHint, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                    TextButton(onClick = { controller.dismissBanner() }) { Text("Dismiss") }
                }
            }

            // Mode selector
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Text("Focus Mode", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FocusMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(selectedMode.subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            }

            // Duration & Breaks
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                if (selectedMode != FocusMode.STOPWATCH) {
                    Text("Focus Duration: $focusMinutes min", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 25, 45, 60, 90).forEach { mins ->
                            FilterChip(
                                selected = focusMinutes == mins,
                                onClick = { focusMinutes = mins },
                                label = { Text("${mins}m") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Text("Break Duration: $breakMinutes min  •  Allowed Breaks: $maxBreaks", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10, 15).forEach { mins ->
                        FilterChip(
                            selected = breakMinutes == mins,
                            onClick = { breakMinutes = mins },
                            label = { Text("${mins}m break") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..4).forEach { count ->
                        FilterChip(
                            selected = maxBreaks == count,
                            onClick = { maxBreaks = count },
                            label = { Text("$count breaks") }
                        )
                    }
                }
            }

            // Blocked Apps Selection (Part 3 enforcement note)
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Text("Apps to Hold Back", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Saved with this session. System-level app blocking is wired in Part 3.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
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

            // Emergency Passcode status
            PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (controller.hasEmergencyPasscode) "Emergency Passcode Set" else "Set Emergency Passcode",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "App-specific passcode stored as a salted hash. Never uses your phone PIN.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                    OutlinedButton(onClick = { showPasscodeSetup = true }) {
                        Text(if (controller.hasEmergencyPasscode) "Change" else "Set")
                    }
                }
            }

            Button(
                onClick = {
                    controller.startSession(
                        FocusSessionConfig(
                            mode = selectedMode,
                            focusMinutes = focusMinutes,
                            breakMinutes = breakMinutes,
                            maxBreaks = maxBreaks,
                            selectedAppPackages = selectedApps
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentRocket,
                    contentColor = palette.paperSheet
                )
            ) {
                PaperRocketMark(modifier = Modifier.size(18.dp), strokeColor = palette.paperSheet, foldColor = palette.paperSheet)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Launch Focus Session", modifier = Modifier.padding(vertical = 6.dp), fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(16.dp))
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
    }
}

@Composable
private fun ActiveFocusFullScreen(
    session: ActiveSessionState,
    nowMs: Long,
    controller: PaperFlightController,
    modifier: Modifier = Modifier
) {
    val palette = LocalPaperPalette.current
    var showOverrideDialog by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "rocketGlide")
    val rocketOffsetY by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rocketFloat"
    )

    val isBreak = session.phase == SessionPhase.BREAK
    val displayMs = when {
        isBreak -> FocusEngine.remainingBreakMs(session, nowMs)
        session.config.mode == FocusMode.STOPWATCH -> FocusEngine.currentFocusElapsedMs(session, nowMs)
        else -> FocusEngine.remainingFocusMs(session, nowMs) ?: 0L
    }

    val blockedNames = StarterBlockedApps.catalog
        .filter { it.packageName in session.config.selectedAppPackages }
        .joinToString(", ") { it.displayName }
        .ifBlank { "None selected" }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        PaperRocketMark(
            modifier = Modifier
                .size(56.dp)
                .offset(y = if (session.isPaused || isBreak) 0.dp else rocketOffsetY.dp)
        )

        Text(
            text = when {
                isBreak -> "CALM BREAK"
                session.isPaused -> "${session.config.mode.label.uppercase()} • PAUSED"
                session.config.mode == FocusMode.POMODORO -> "POMODORO ROUND ${session.pomodoroRound}"
                else -> session.config.mode.label.uppercase()
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (isBreak) palette.accentSage else palette.accentRocket
        )

        Text(
            text = formatClock(displayMs),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 52.sp,
                lineHeight = 58.sp,
                fontFeatureSettings = "tnum"
            ),
            color = palette.inkPrimary
        )

        controller.bannerMessage?.let { msg ->
            PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(msg.englishHint, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            }
        }

        PaperCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Break Allowance: ${session.breaksRemaining} of ${session.config.maxBreaks} remaining",
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
            if (session.breaksRemaining == 0 && !isBreak) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "No more breaks are available for this session—stay in focus mode until you finish.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.accentRocket
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Held-back apps: $blockedNames",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { controller.togglePause() },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (session.isPaused) "Resume" else "Pause")
            }

            if (isBreak) {
                Button(
                    onClick = { controller.returnToFocus() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentSage,
                        contentColor = palette.paperSheet
                    )
                ) {
                    Text("Return to Focus")
                }
            } else {
                OutlinedButton(
                    onClick = { controller.takeBreak() },
                    enabled = session.breaksRemaining > 0,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (session.breaksRemaining > 0) "Take Break" else "No Breaks Left")
                }
            }
        }

        Button(
            onClick = { controller.completeSession() },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accentSage,
                contentColor = palette.paperSheet
            )
        ) {
            Text("Finish & Log Session", fontWeight = FontWeight.SemiBold)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = { controller.abandonSession() }) {
                Text("Abandon", color = palette.inkSecondary)
            }
            TextButton(onClick = { showOverrideDialog = true }) {
                Text("Emergency Override", color = palette.accentRocket)
            }
        }
    }

    if (showOverrideDialog) {
        EmergencyOverrideDialog(
            hasPasscode = controller.hasEmergencyPasscode,
            onCreatePasscode = { controller.setEmergencyPasscode(it) },
            onConfirmOverride = { code, reason ->
                val ok = controller.performEmergencyOverride(code, reason)
                if (ok) showOverrideDialog = false
                ok
            },
            onDismiss = { showOverrideDialog = false }
        )
    }
}

private fun formatClock(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
