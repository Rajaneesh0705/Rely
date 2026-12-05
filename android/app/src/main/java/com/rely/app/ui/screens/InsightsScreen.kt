package com.rely.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rely.app.domain.AppUsageEntry
import com.rely.app.domain.UnlockCountResult
import com.rely.app.domain.UsageAnalyzerHelper
import com.rely.app.domain.UsageBucketCategory
import com.rely.app.domain.UsageFilter
import com.rely.app.ui.RelyController
import com.rely.app.ui.components.RelyCard
import com.rely.app.ui.components.RelyHelpDialog
import com.rely.app.ui.components.RelyPrimaryButton
import com.rely.app.ui.components.RelyScreenHeader
import com.rely.app.ui.components.RelySegmentedBar
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelySpacing

private enum class UsagePeriodTab(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly")
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    controller: RelyController,
    onNavigateHome: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalRelyPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    var periodTab by remember { mutableStateOf(UsagePeriodTab.DAILY) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(UsageFilter.ALL) }
    var editingAppCategory by remember { mutableStateOf<AppUsageEntry?>(null) }
    var showHowItWorks by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        controller.refreshPermissionsAndUsage()
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            scope.launch {
                isRefreshing = true
                controller.refreshPermissionsAndUsage()
                delay(300)
                isRefreshing = false
            }
        },
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RelySpacing.screenHorizontal, vertical = RelySpacing.screenVertical),
            verticalArrangement = Arrangement.spacedBy(RelySpacing.sectionGap)
        ) {
        RelyScreenHeader(
            title = "Usage",
            subtitle = "Auto-updates",
            onRocketClick = onNavigateHome,
            trailing = {
                TextButton(onClick = { showHowItWorks = true }) {
                    Text("Help")
                }
            }
        )

        val snapshot = controller.usageSnapshot
        if (!controller.hasUsageAccess || snapshot == null) {
            RelyCard(modifier = Modifier.fillMaxWidth()) {
                Text("Usage access needed", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Allow Usage Access so Rely can show your app time. Everything stays on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                RelyPrimaryButton(
                    text = "Allow Usage Access",
                    onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                )
            }
            return@PullToRefreshBox
        }

        if (snapshot.dataNote != null) {
            RelyCard(backgroundColor = palette.surfaceFold, modifier = Modifier.fillMaxWidth()) {
                Text(snapshot.dataNote, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
                    Text("Open Usage Settings")
                }
            }
        }

        RelySegmentedBar(
            items = UsagePeriodTab.entries,
            selected = periodTab,
            labelOf = { it.label },
            onSelect = { periodTab = it }
        )

        if (periodTab == UsagePeriodTab.WEEKLY) {
            RelyCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "This week (${snapshot.weeklyComparison.thisWeekDaysCount}d)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentSage
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = UsageAnalyzerHelper.formatHoursMinutes(snapshot.weeklyComparison.thisWeekTotalMs),
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.inkPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                val prevMs = snapshot.weeklyComparison.previousWeekTotalMs
                val deltaMs = snapshot.weeklyComparison.deltaMs
                if (prevMs != null && deltaMs != null) {
                    Text(
                        text = "Last week (${snapshot.weeklyComparison.previousWeekDaysCount}d): ${UsageAnalyzerHelper.formatHoursMinutes(prevMs)} (${UsageAnalyzerHelper.formatSignedDelta(deltaMs)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                } else {
                    Text(
                        text = "Last week's history isn't available yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
                if (snapshot.weeklyComparison.isHistoryPartial) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Days without stored history are omitted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted
                    )
                }
            }
            return@PullToRefreshBox
        }

        // Daily Overview: Today's Total + Unlocks + Simple Category Summary
        val distractingMs = snapshot.apps.filter { it.category == UsageBucketCategory.DISTRACTING }.sumOf { it.totalForegroundMs }
        val productiveMs = snapshot.apps.filter { it.category == UsageBucketCategory.PRODUCTIVE }.sumOf { it.totalForegroundMs }
        val otherMs = snapshot.apps.filter { it.category == UsageBucketCategory.OTHER }.sumOf { it.totalForegroundMs }

        RelyCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text("Today", style = MaterialTheme.typography.labelMedium, color = palette.accentCobalt)
                    Text(
                        text = UsageAnalyzerHelper.formatHoursMinutes(snapshot.totalPhoneUsageMs),
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.inkPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Unlocks", style = MaterialTheme.typography.labelMedium, color = palette.inkMuted)
                    when (val unlocks = snapshot.unlockCount) {
                        is UnlockCountResult.AvailableEstimate -> {
                            Text("${unlocks.count}", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        }
                        is UnlockCountResult.Unavailable -> {
                            Text("Unavailable", style = MaterialTheme.typography.bodyMedium, color = palette.inkMuted)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CategoryStat("Distracting", UsageAnalyzerHelper.formatHoursMinutes(distractingMs), palette.accentRocket)
                CategoryStat("Productive", UsageAnalyzerHelper.formatHoursMinutes(productiveMs), palette.accentSage)
                CategoryStat("Other", UsageAnalyzerHelper.formatHoursMinutes(otherMs), palette.inkSecondary)
            }
        }

        // Search & Filter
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
            RelyCard(modifier = Modifier.fillMaxWidth()) {
                Text("No apps match this filter today.", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            }
        } else {
            filteredApps.forEach { entry ->
                UsageAppRow(
                    entry = entry,
                    onClick = { editingAppCategory = entry }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    val target = editingAppCategory
    if (target != null) {
        Dialog(onDismissRequest = { editingAppCategory = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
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
                    TextButton(
                        onClick = { editingAppCategory = null },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("Cancel") }
                }
            }
        }
    }
    }

    if (showHowItWorks) {
        RelyHelpDialog(
            title = "How usage works",
            bullets = listOf(
                "Today's totals come from Android app-switch and screen events clipped to local midnight.",
                "Unlocks are estimated from screen-unlock events and may differ slightly with Smart Lock.",
                "Usage refreshes automatically when you open this screen or return to Rely.",
                "All usage history stays on your device."
            ),
            onDismiss = { showHowItWorks = false }
        )
    }
}

@Composable
private fun CategoryStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    val palette = LocalRelyPalette.current
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = color)
        Text(value, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
    }
}

@Composable
private fun UsageAppRow(
    entry: AppUsageEntry,
    onClick: () -> Unit
) {
    val palette = LocalRelyPalette.current
    val context = LocalContext.current
    val iconBitmap = remember(entry.packageName) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(entry.packageName)
            drawable.toImageBitmap(96)
        }.getOrNull()
    }

    RelyCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = entry.appName,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceFold),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = entry.appName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.category.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }

            Text(
                text = UsageAnalyzerHelper.formatHoursMinutes(entry.totalForegroundMs),
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
            Text(
                text = "›",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.inkMuted
            )
        }
    }
}

private fun Drawable.toImageBitmap(sizePx: Int): ImageBitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, sizePx, sizePx)
    draw(canvas)
    return bmp.asImageBitmap()
}
