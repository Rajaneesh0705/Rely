package com.paperflight.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GroupAdd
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.paperflight.app.domain.AvatarIcon
import com.paperflight.app.domain.BattleType
import com.paperflight.app.domain.FocusGroup
import com.paperflight.app.domain.GroupPrivacySettings
import com.paperflight.app.domain.ScrollReportAvailability
import com.paperflight.app.domain.ShortFormTrackingMode
import com.paperflight.app.ui.PaperFlightController
import com.paperflight.app.ui.components.PaperCard
import com.paperflight.app.ui.components.PaperRocketMark
import com.paperflight.app.ui.theme.LocalPaperPalette
import java.time.LocalDate

private enum class CircleSubTab(val label: String) {
    GROUPS("Groups & Battles"),
    DAILY_REPORT("Daily Report")
}

private val avatarColors = listOf(
    0xFFC4573AL,
    0xFF3F6E58L,
    0xFF2F5D8AL,
    0xFF8C5A3CL,
    0xFF5A4E7CL
)

@Composable
fun CircleScreen(
    controller: PaperFlightController,
    modifier: Modifier = Modifier
) {
    val palette = LocalPaperPalette.current
    var subTab by remember { mutableStateOf(CircleSubTab.GROUPS) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircleSubTab.entries.forEach { tab ->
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

        when (subTab) {
            CircleSubTab.GROUPS -> GroupsAndBattlesSection(controller = controller)
            CircleSubTab.DAILY_REPORT -> DailyReportSection(controller = controller)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupsAndBattlesSection(controller: PaperFlightController) {
    val palette = LocalPaperPalette.current
    val profile = controller.localProfile
    val groups = controller.memberGroups
    val selectedGroup = groups.firstOrNull { it.groupId == controller.selectedGroupId } ?: groups.firstOrNull()

    var battleType by remember { mutableStateOf(BattleType.FOCUS_BATTLE) }
    var showYesterday by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showJoinGroupDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf<FocusGroup?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Local Demo Notice
        PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
            Text("LOCAL DEMO MODE", style = MaterialTheme.typography.labelMedium, color = palette.accentCobalt)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Previewing with fictional local members (marked Demo). Cross-device friend groups require a future authenticated server; raw app usage never leaves your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
            if (groups.any { it.groupId in setOf("grp_monsoon_desk", "grp_night_owls", "grp_demo_sprint") }) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = { controller.removeAllDemoGroups() }) {
                    Text("Remove All Demo Groups")
                }
            }
        }

        // Local Profile Card
        PaperCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(profile.avatarColorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = profile.displayName.take(1).uppercase(),
                            color = palette.paperSheet,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        Text(
                            text = "ID: ${profile.userId} • ${profile.avatarIcon.label} • No email needed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                }
                IconButton(onClick = { showProfileDialog = true }) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit profile", tint = palette.inkSecondary)
                }
            }
        }

        // Group Actions & Selector
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { showCreateGroupDialog = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.paperSheet)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Create Group")
            }
            OutlinedButton(
                onClick = { showJoinGroupDialog = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Outlined.GroupAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Join Code")
            }
        }

        if (groups.isEmpty()) {
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Text("No Focus Groups Yet", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Create your own group or join with demo code PF-DEMO to preview independent group leaderboards.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                groups.forEach { group ->
                    FilterChip(
                        selected = selectedGroup?.groupId == group.groupId,
                        onClick = { controller.selectGroup(group.groupId) },
                        label = { Text(group.name) }
                    )
                }
            }
        }

        if (selectedGroup != null) {
            // Group Info & Invite Card
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(selectedGroup.name, style = MaterialTheme.typography.headlineMedium, color = palette.inkPrimary)
                        Text(
                            text = "Invite code: ${selectedGroup.inviteCode} • Link: ${selectedGroup.inviteLink()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = "${selectedGroup.memberIds.size} members • Isolated leaderboard",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkMuted
                        )
                    }
                    PaperRocketMark(
                        modifier = Modifier.size(28.dp),
                        foldColor = Color(selectedGroup.rocketColorHex)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showRenameDialog = selectedGroup }) {
                        Text("Rename")
                    }
                    OutlinedButton(onClick = { controller.leaveGroup(selectedGroup.groupId) }) {
                        Text("Leave")
                    }
                    if (selectedGroup.ownerUserId == profile.userId) {
                        TextButton(onClick = { controller.deleteGroup(selectedGroup.groupId) }) {
                            Text("Delete", color = palette.accentRocket)
                        }
                    }
                }
            }

            // Per-Group Privacy Controls
            var privacy by remember(selectedGroup.groupId) {
                mutableStateOf(controller.getPrivacyForGroup(selectedGroup.groupId))
            }
            PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
                Text("SHARING CONSENT FOR ${selectedGroup.name.uppercase()}", style = MaterialTheme.typography.labelMedium, color = palette.accentSage)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Only selected metrics are shared with this group. Raw app usage, schedules, app lists, and override passcodes stay strictly on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                PrivacyToggleRow("Completed focus minutes", privacy.shareFocusMinutes) {
                    privacy = privacy.copy(shareFocusMinutes = it)
                    controller.updatePrivacyForGroup(selectedGroup.groupId, privacy)
                }
                PrivacyToggleRow("Completed focus sessions", privacy.shareCompletedSessions) {
                    privacy = privacy.copy(shareCompletedSessions = it)
                    controller.updatePrivacyForGroup(selectedGroup.groupId, privacy)
                }
                PrivacyToggleRow("Daily streak length", privacy.shareStreakLength) {
                    privacy = privacy.copy(shareStreakLength = it)
                    controller.updatePrivacyForGroup(selectedGroup.groupId, privacy)
                }
                PrivacyToggleRow("Combined Shorts/Reels (estimated)", privacy.shareShortFormCount) {
                    privacy = privacy.copy(shareShortFormCount = it)
                    controller.updatePrivacyForGroup(selectedGroup.groupId, privacy)
                }
            }

            // Competition Leaderboard
            val targetDate = if (showYesterday) LocalDate.now().minusDays(1) else LocalDate.now()
            val leaderboard = controller.getLeaderboard(selectedGroup.groupId, battleType, targetDate)

            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Text("DAILY COMPETITION", style = MaterialTheme.typography.labelMedium, color = palette.accentRocket)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BattleType.entries.forEach { bt ->
                        FilterChip(
                            selected = battleType == bt,
                            onClick = { battleType = bt },
                            label = { Text(bt.label) }
                        )
                    }
                    FilterChip(
                        selected = !showYesterday,
                        onClick = { showYesterday = false },
                        label = { Text("Today") }
                    )
                    FilterChip(
                        selected = showYesterday,
                        onClick = { showYesterday = true },
                        label = { Text("Yesterday") }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(battleType.ruleDescription, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)

                if (leaderboard != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(leaderboard.summaryLine, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    leaderboard.entries.forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(color = palette.hairlineBorder, modifier = Modifier.padding(vertical = 6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val rankText = entry.rank?.let { "#$it${if (entry.isTied) " (Tie)" else ""}" } ?: "—"
                                Text(
                                    text = "$rankText  ${entry.displayName}${if (entry.isCurrentUser) " • You" else ""}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (entry.isCurrentUser) palette.accentRocket else palette.inkPrimary
                                )
                                Text(entry.secondaryLabel, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                            }
                            Text(
                                text = entry.primaryScoreLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showProfileDialog) {
        EditProfileDialog(
            initialName = profile.displayName,
            initialColor = profile.avatarColorHex,
            initialIcon = profile.avatarIcon,
            onSave = { name, color, icon ->
                controller.updateProfile(name, color, icon)
                showProfileDialog = false
            },
            onDismiss = { showProfileDialog = false }
        )
    }

    if (showCreateGroupDialog) {
        SimpleInputDialog(
            title = "Create Focus Group",
            label = "Group name",
            confirmLabel = "Create",
            onConfirm = { name ->
                controller.createGroup(name, avatarColors.first())
                showCreateGroupDialog = false
            },
            onDismiss = { showCreateGroupDialog = false }
        )
    }

    if (showJoinGroupDialog) {
        var joinError by remember { mutableStateOf<String?>(null) }
        SimpleInputDialog(
            title = "Join Group by Invite Code",
            label = "Code or link (try PF-DEMO)",
            confirmLabel = "Join",
            errorText = joinError,
            onConfirm = { code ->
                if (controller.joinGroupByCode(code)) {
                    showJoinGroupDialog = false
                } else {
                    joinError = "Invite code not found locally. Try PF-DEMO, PF-RAIN, or PF-OWLS."
                }
            },
            onDismiss = { showJoinGroupDialog = false }
        )
    }

    val renaming = showRenameDialog
    if (renaming != null) {
        SimpleInputDialog(
            title = "Rename Group",
            label = "New group name",
            initialValue = renaming.name,
            confirmLabel = "Save",
            onConfirm = { newName ->
                controller.renameGroup(renaming.groupId, newName)
                showRenameDialog = null
            },
            onDismiss = { showRenameDialog = null }
        )
    }
}

@Composable
private fun DailyReportSection(controller: PaperFlightController) {
    val palette = LocalPaperPalette.current
    val report = remember(
        controller.totalCompletedSessions,
        controller.overrideRecords.size,
        controller.counterState,
        controller.usageSnapshot,
        controller.memberGroups
    ) {
        controller.buildDailyHabitReport()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Focus & Discipline Summary
        PaperCard(modifier = Modifier.fillMaxWidth()) {
            Text("DAILY HABIT REPORT • ${report.dateIso}", style = MaterialTheme.typography.labelMedium, color = palette.accentRocket)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("Focus Time", "${report.totalFocusMinutesToday}m")
                MetricCol("Sessions", "${report.completedSessionsToday}")
                MetricCol("Breaks", "${report.breaksUsedToday}")
                MetricCol("Overrides", "${report.emergencyOverridesToday}")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Streak: ${report.streakSummary.currentStreak} day(s) • Best: ${report.streakSummary.longestStreak} day(s)",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        }

        // Shorts/Reels Status
        PaperCard(modifier = Modifier.fillMaxWidth()) {
            Text("SHORTS & REELS STATUS", style = MaterialTheme.typography.labelMedium, color = palette.accentCobalt)
            Spacer(modifier = Modifier.height(4.dp))
            val statusText = if (report.counterState.trackingMode == ShortFormTrackingMode.UNAVAILABLE_EXACT &&
                report.counterState.combinedCount == 0
            ) {
                "Unavailable (Automatic feed detection disabled/unsupported)"
            } else {
                "${report.counterState.combinedCount} / 350 (Estimated)"
            }
            Text(statusText, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(report.counterState.trackingMode.explanation, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
        }

        // Peak Scrolling Period & Longest Session
        PaperCard(modifier = Modifier.fillMaxWidth()) {
            Text("SCROLLING PATTERNS (LOCAL)", style = MaterialTheme.typography.labelMedium, color = palette.accentSage)
            Spacer(modifier = Modifier.height(6.dp))
            when (val analysis = report.scrollAnalysis) {
                is ScrollReportAvailability.Unavailable -> {
                    Text("Unavailable", style = MaterialTheme.typography.titleMedium, color = palette.inkMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(analysis.reason, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                }
                is ScrollReportAvailability.Available -> {
                    Text(
                        text = "Peak Period: ${analysis.peakPeriod.label} (${analysis.peakPeriodMinutes}m)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Longest Session: ${analysis.longestSessionMinutes}m in ${analysis.longestSessionApp}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val maxMins = (analysis.minutesByPeriod.values.maxOrNull() ?: 1).coerceAtLeast(1)
                    analysis.minutesByPeriod.forEach { (period, mins) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary,
                                modifier = Modifier.width(120.dp)
                            )
                            LinearProgressIndicator(
                                progress = { mins.toFloat() / maxMins.toFloat() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp),
                                color = if (period == analysis.peakPeriod) palette.accentRocket else palette.accentCobalt,
                                trackColor = palette.paperFold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${mins}m", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                        }
                    }
                }
            }
        }

        // Per-Group Competition Summaries (strictly member groups only)
        PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
            Text("YOUR GROUP SUMMARIES", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            if (report.groupSummaries.isEmpty()) {
                Text("Join or create a group to see daily competition summaries.", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            } else {
                report.groupSummaries.forEach { summary ->
                    Text(summary.summaryLine, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun MetricCol(label: String, value: String) {
    val palette = LocalPaperPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = palette.inkPrimary)
        Text(label, style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
    }
}

@Composable
private fun PrivacyToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalPaperPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditProfileDialog(
    initialName: String,
    initialColor: Long,
    initialIcon: AvatarIcon,
    onSave: (String, Long, AvatarIcon) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPaperPalette.current
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableLongStateOf(initialColor) }
    var icon by remember { mutableStateOf(initialIcon) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.paperSheet,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Local Profile", style = MaterialTheme.typography.headlineMedium, color = palette.inkPrimary)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    avatarColors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { color = hex }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvatarIcon.entries.forEach { ic ->
                        FilterChip(selected = icon == ic, onClick = { icon = ic }, label = { Text(ic.label) })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = { onSave(name, color, icon) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.paperSheet)
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun SimpleInputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    confirmLabel: String,
    errorText: String? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPaperPalette.current
    var value by remember { mutableStateOf(initialValue) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.paperSheet,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = palette.inkPrimary)
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(label) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(errorText, style = MaterialTheme.typography.bodyMedium, color = palette.accentRocket)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = { onConfirm(value) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.paperSheet)
                    ) { Text(confirmLabel) }
                }
            }
        }
    }
}
