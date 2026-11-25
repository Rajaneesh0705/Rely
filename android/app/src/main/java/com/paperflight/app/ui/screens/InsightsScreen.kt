package com.paperflight.app.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.paperflight.app.domain.AppUsageEntry
import com.paperflight.app.domain.UnlockCountResult
import com.paperflight.app.domain.UsageAnalyzerHelper
import com.paperflight.app.domain.UsageBucketCategory
import com.paperflight.app.domain.UsageFilter
import com.paperflight.app.ui.PaperFlightController
import com.paperflight.app.ui.components.PaperCard
import com.paperflight.app.ui.theme.LocalPaperPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(
    controller: PaperFlightController,
    modifier: Modifier = Modifier
) {
    val palette = LocalPaperPalette.current
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(UsageFilter.ALL) }
    var editingAppCategory by remember { mutableStateOf<AppUsageEntry?>(null) }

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
            Column {
                Text("LOCAL USAGE REPORTS", style = MaterialTheme.typography.labelMedium, color = palette.accentRocket)
                Text("Phone Insights", style = MaterialTheme.typography.headlineLarge, color = palette.inkPrimary)
            }
            OutlinedButton(onClick = { controller.refreshPermissionsAndUsage() }) {
                Text("Refresh")
            }
        }

        val snapshot = controller.usageSnapshot
        if (!controller.hasUsageAccess || snapshot == null) {
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Text("Usage Access Required", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Grant Android Usage Access so PaperFlight can read local daily and weekly app-usage totals on your device. Usage data stays on this phone and is never sent to any cloud service.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.paperSheet)
                ) {
                    Text("Open Usage Access Settings", fontWeight = FontWeight.SemiBold)
                }
            }
            return
        }

        // Daily Total & Unlock Estimate
        PaperCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("TODAY'S USAGE", style = MaterialTheme.typography.labelMedium, color = palette.accentCobalt)
                    Text(
                        text = UsageAnalyzerHelper.formatHoursMinutes(snapshot.totalPhoneUsageMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.inkPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("UNLOCKS", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                    when (val unlocks = snapshot.unlockCount) {
                        is UnlockCountResult.AvailableEstimate -> {
                            Text("${unlocks.count} (Est.)", style = MaterialTheme.typography.headlineMedium, color = palette.inkPrimary)
                        }
                        is UnlockCountResult.Unavailable -> {
                            Text("Unavailable", style = MaterialTheme.typography.titleMedium, color = palette.inkMuted)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            val unlockNote = when (val unlocks = snapshot.unlockCount) {
                is UnlockCountResult.AvailableEstimate -> unlocks.note
                is UnlockCountResult.Unavailable -> unlocks.reason
            }
            Text(unlockNote, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
        }

        // Weekly Comparison
        PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
            Text("WEEKLY COMPARISON", style = MaterialTheme.typography.labelMedium, color = palette.accentSage)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "This week: ${UsageAnalyzerHelper.formatHoursMinutes(snapshot.weeklyComparison.thisWeekTotalMs)}",
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
            val prevMs = snapshot.weeklyComparison.previousWeekTotalMs
            val deltaMs = snapshot.weeklyComparison.deltaMs
            if (prevMs != null && deltaMs != null) {
                Text(
                    text = "Previous week: ${UsageAnalyzerHelper.formatHoursMinutes(prevMs)} (${UsageAnalyzerHelper.formatSignedDelta(deltaMs)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            } else {
                Text(
                    text = "First week recorded—week-over-week comparison will appear once prior-week history is available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
        }

        // Search & Category Filters
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search apps") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UsageFilter.entries.forEach { filter ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { activeFilter = filter },
                    label = { Text(filter.label) }
                )
            }
        }

        val filteredApps = remember(snapshot.apps, searchQuery, activeFilter) {
            UsageAnalyzerHelper.filterApps(snapshot.apps, searchQuery, activeFilter)
        }

        if (filteredApps.isEmpty()) {
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Text("No apps match this filter today.", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            }
        } else {
            filteredApps.forEach { entry ->
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.appName, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                            Text(
                                text = "${entry.category.label}${if (entry.isUserCategorized) " (Edited)" else ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = UsageAnalyzerHelper.formatHoursMinutes(entry.totalForegroundMs),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary
                            )
                            TextButton(onClick = { editingAppCategory = entry }) {
                                Text("Edit Category")
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    val target = editingAppCategory
    if (target != null) {
        Dialog(onDismissRequest = { editingAppCategory = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.paperSheet,
                border = BorderStroke(1.dp, palette.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Category for ${target.appName}", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    UsageBucketCategory.entries.forEach { cat ->
                        OutlinedButton(
                            onClick = {
                                controller.setCategoryOverride(target.packageName, cat)
                                editingAppCategory = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(cat.label)
                        }
                    }
                    TextButton(onClick = { editingAppCategory = null }, modifier = Modifier.align(Alignment.End)) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
