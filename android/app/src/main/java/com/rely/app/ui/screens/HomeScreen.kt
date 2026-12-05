package com.rely.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rely.app.data.ThemeMode
import com.rely.app.domain.FocusEngine
import com.rely.app.domain.FocusMode
import com.rely.app.domain.SessionPhase
import com.rely.app.domain.UsageAnalyzerHelper
import com.rely.app.ui.RelyController
import com.rely.app.ui.components.AnimatedCountText
import com.rely.app.ui.components.RelyCard
import com.rely.app.ui.components.RelyHeroButton
import com.rely.app.ui.components.RelyMark
import com.rely.app.ui.components.RelyPrimaryButton
import com.rely.app.ui.components.RelyStaggeredEntrance
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelyMotion
import com.rely.app.ui.theme.RelySpacing
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    themeMode: ThemeMode,
    controller: RelyController,
    nowMs: Long = System.currentTimeMillis(),
    onSelectTheme: (ThemeMode) -> Unit,
    onOpenFocusTab: () -> Unit,
    onNavigateTab: (String) -> Unit = {},
    onOpenCompatibility: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalRelyPalette.current
    val scrollState = rememberScrollState()
    val reducedMotion = RelyMotion.isReducedMotion()
    var showEditGoalDialog by remember { mutableStateOf(false) }

    val todayFocusedMs = controller.todayFocusedMs(nowMs)
    val goalMinutes = controller.dailyGoalMinutes
    val goalMs = goalMinutes * 60_000L
    val rawProgress = if (goalMs > 0L) (todayFocusedMs.toFloat() / goalMs.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else RelyMotion.STANDARD_MS),
        label = "goalRing"
    )
    val goalReached = todayFocusedMs >= goalMs
    val weeklyProgress = controller.weeklyFocusProgress(nowMs)

    val activeSession = controller.activeSession
    val streak = controller.streakSummary

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = RelySpacing.screenHorizontal, vertical = RelySpacing.screenVertical),
        verticalArrangement = Arrangement.spacedBy(RelySpacing.sectionGap)
    ) {
        // Compact Today Header with Rely Rocket & Theme Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RelyMark(
                    modifier = Modifier.size(28.dp),
                    isFloating = true,
                    onClick = { /* Already on Home */ }
                )
                Column {
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.inkPrimary
                    )
                    if (streak.currentStreak > 0) {
                        Text(
                            text = "${streak.currentStreak}-day streak",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.streak
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenCompatibility),
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.hairlineBorder)
                ) {
                    Text(
                        text = "Compat",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                // Compact theme switcher pill (Dark primary, Light, System)
                val nextMode = when (themeMode) {
                    ThemeMode.DARK -> ThemeMode.LIGHT
                    ThemeMode.LIGHT -> ThemeMode.SYSTEM
                    ThemeMode.SYSTEM -> ThemeMode.DARK
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onSelectTheme(nextMode) },
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.hairlineBorder)
                ) {
                    Text(
                        text = themeMode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Daily Focus Goal Ring Card
        RelyStaggeredEntrance(index = 0) {
            RelyCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (goalReached) "Goal reached" else "${(rawProgress * 100).toInt()}% of daily goal",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (goalReached) palette.accentSage else palette.inkSecondary
                    )
                    TextButton(onClick = { showEditGoalDialog = true }) {
                        Text("Edit goal")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = palette.surfaceFold
                    val arcColor = if (goalReached) palette.accentSage else palette.accentRocket
                    Canvas(modifier = Modifier.size(176.dp)) {
                        val strokeWidth = 14.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        if (animatedProgress > 0f) {
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val focusedMinutesInt = (todayFocusedMs / 60_000L).toInt()
                        if (focusedMinutesInt < 60) {
                            AnimatedCountText(
                                targetValue = focusedMinutesInt,
                                suffix = "m",
                                style = MaterialTheme.typography.headlineLarge,
                                color = palette.inkPrimary
                            )
                        } else {
                            Text(
                                text = UsageAnalyzerHelper.formatHoursMinutes(todayFocusedMs),
                                style = MaterialTheme.typography.headlineLarge,
                                color = palette.inkPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Goal ${UsageAnalyzerHelper.formatHoursMinutes(goalMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                }

                if (activeSession == null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    RelyHeroButton(
                        text = "Start Focus",
                        onClick = onOpenFocusTab,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

            Spacer(modifier = Modifier.height(10.dp))

            // Compact 7-day weekday progress row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val today = LocalDate.now()
                weeklyProgress.forEach { (date, dayMs) ->
                    val met = dayMs >= goalMs
                    val hasAny = dayMs > 0L
                    val isToday = date == today
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        met -> palette.accentSage
                                        hasAny -> palette.accentRocket.copy(alpha = 0.25f)
                                        else -> palette.surfaceFold
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (met) "✓" else if (hasAny) "•" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (met) palette.surface else palette.inkPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isToday) palette.accentRocket else palette.inkMuted,
                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
        }

        // Single Primary Next Action (Active Session vs Start Focus)
        if (activeSession != null) {
            val isBreak = activeSession.phase == SessionPhase.BREAK
            val displayMs = when {
                isBreak -> FocusEngine.remainingBreakMs(activeSession, nowMs)
                activeSession.config.mode == FocusMode.STOPWATCH -> FocusEngine.currentFocusElapsedMs(activeSession, nowMs)
                else -> FocusEngine.remainingFocusMs(activeSession, nowMs) ?: 0L
            }
            val statusLabel = when {
                isBreak -> "Break"
                activeSession.isPaused -> "Paused"
                else -> "${activeSession.config.mode.label} running"
            }

            RelyCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = palette.surfaceFold
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isBreak) palette.accentSage else palette.accentRocket
                        )
                        Text(
                            text = formatCompactClock(displayMs),
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.inkPrimary
                        )
                    }
                    RelyPrimaryButton(
                        text = "Open session",
                        onClick = onOpenFocusTab
                    )
                }
            }
        } else {
            RelyPrimaryButton(
                text = "Start focus",
                onClick = onOpenFocusTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            )
        }

        // Meaningful Limits Summary (shown only when limits are enabled)
        val activeLimits = controller.limitStatuses().filter { it.rule.isEnabled }
        if (activeLimits.isNotEmpty()) {
            val topLimit = activeLimits.maxByOrNull { it.usedMinutes }
            RelyCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateTab("limits") }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Limits", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        val summary = if (topLimit != null && controller.hasUsageAccess) {
                            "${activeLimits.size} active • ${topLimit.rule.appName} ${topLimit.usedMinutes}/${topLimit.rule.dailyLimitMinutes}m"
                        } else {
                            "${activeLimits.size} active app limit${if (activeLimits.size == 1) "" else "s"}"
                        }
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("›", style = MaterialTheme.typography.headlineMedium, color = palette.inkMuted)
                }
            }
        }

        // Meaningful Friends Summary (shown only when user belongs to a group)
        val allGroups = controller.remoteGroups + controller.memberGroups
        val firstGroup = allGroups.firstOrNull()
        if (firstGroup != null) {
            RelyCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateTab("circle") }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Friends", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        val groupLabel = if (firstGroup.isDemo) "${firstGroup.name} (Demo)" else firstGroup.name
                        Text(
                            text = "$groupLabel • ${firstGroup.memberIds.size} members",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("›", style = MaterialTheme.typography.headlineMedium, color = palette.inkMuted)
                }
            }
        }
    }

    if (showEditGoalDialog) {
        EditDailyGoalDialog(
            initialTotalMinutes = goalMinutes,
            onSave = { newMinutes ->
                controller.updateDailyGoalMinutes(newMinutes)
                showEditGoalDialog = false
            },
            onDismiss = { showEditGoalDialog = false }
        )
    }
}

private fun formatCompactClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

@Composable
private fun EditDailyGoalDialog(
    initialTotalMinutes: Int,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRelyPalette.current
    var hours by remember { mutableIntStateOf((initialTotalMinutes / 60).coerceIn(0, 12)) }
    var minutes by remember { mutableIntStateOf(initialTotalMinutes % 60) }
    val totalMinutes = hours * 60 + minutes
    val isValid = totalMinutes > 0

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
                Text("Daily focus goal", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Hours", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = { if (hours > 0) hours-- }) { Text("-") }
                            Text("${hours}h", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                            OutlinedButton(onClick = { if (hours < 12) hours++ }) { Text("+") }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Minutes", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = {
                                minutes = if (minutes >= 5) minutes - 5 else 55
                            }) { Text("-") }
                            Text("${minutes}m", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                            OutlinedButton(onClick = {
                                minutes = (minutes + 5) % 60
                            }) { Text("+") }
                        }
                    }
                }

                if (!isValid) {
                    Text(
                        text = "Goal must be at least 5 minutes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.accentRocket
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(totalMinutes) },
                        enabled = isValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentRocket,
                            contentColor = palette.surface
                        )
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
