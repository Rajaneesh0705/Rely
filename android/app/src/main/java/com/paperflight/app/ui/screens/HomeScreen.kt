package com.paperflight.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.paperflight.app.data.ThemeMode
import com.paperflight.app.ui.PaperFlightController
import com.paperflight.app.ui.components.PaperCard
import com.paperflight.app.ui.components.PaperRocketMark
import com.paperflight.app.ui.theme.LocalPaperPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    themeMode: ThemeMode,
    controller: PaperFlightController,
    onSelectTheme: (ThemeMode) -> Unit,
    onOpenFocusTab: () -> Unit,
    onNavigateTab: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalPaperPalette.current
    val scrollState = rememberScrollState()
    val streak = controller.streakSummary
    val enabledSchedules = controller.schedules.count { it.isEnabled }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Stationery masthead
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "PAPERFLIGHT",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentRocket
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Quiet Focus Desk",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.inkPrimary
                )
            }
            PaperRocketMark(modifier = Modifier.size(38.dp))
        }

        HorizontalDivider(color = palette.hairlineBorder, thickness = 1.dp)

        controller.bannerMessage?.let { msg ->
            PaperCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = palette.paperFold
            ) {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.inkPrimary,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = msg.englishHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
                TextButton(onClick = { controller.dismissBanner() }) {
                    Text("Dismiss")
                }
            }
        }

        // Streak & Daily Progress Card
        PaperCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = palette.paperSheet
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "FOCUS STREAK",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentSage
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${streak.currentStreak} day${if (streak.currentStreak == 1) "" else "s"}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.inkPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Best: ${streak.longestStreak}d",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "${controller.totalCompletedSessions} sessions logged",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (streak.completedToday) {
                    "Today's session is complete. A day counts toward your streak when you complete at least 1 focus session."
                } else {
                    "Complete at least 1 focus session today to count toward your streak."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        }

        // Primary paper-first launchpad card
        PaperCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = palette.paperSheet
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaperRocketMark(modifier = Modifier.size(20.dp))
                Text(
                    text = "Focus & Schedules",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$enabledSchedules active schedule(s) • Timer, Stopwatch & Pomodoro ready. Everything in PaperFlight is free—no paywalls or locked tiers.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onOpenFocusTab,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentRocket,
                    contentColor = palette.paperSheet
                )
            ) {
                Text(text = "Open Focus & Schedules", fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigateTab("limits") }) { Text("App Limits") }
                OutlinedButton(onClick = { onNavigateTab("circle") }) { Text("Groups & Reports") }
                OutlinedButton(onClick = { onNavigateTab("insights") }) { Text("Phone Insights") }
            }
        }

        // Theme selector card (System default, Light, Dark)
        PaperCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = palette.paperSheet
        ) {
            Text(
                text = "Paper Appearance",
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "System is the default. Switch anytime between warm archival paper and night-desk ink.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == themeMode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTheme(mode) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) palette.inkPrimary else palette.paperFold,
                        border = BorderStroke(
                            1.dp,
                            if (selected) palette.inkPrimary else palette.hairlineBorder
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.paperSheet else palette.inkPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
