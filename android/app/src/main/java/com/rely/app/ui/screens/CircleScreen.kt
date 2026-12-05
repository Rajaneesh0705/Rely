package com.rely.app.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rely.app.domain.AvatarIcon
import com.rely.app.domain.BattleType
import com.rely.app.domain.FocusGroup
import com.rely.app.domain.GroupPrivacySettings
import com.rely.app.domain.JoinGroupResult
import com.rely.app.domain.ScrollReportAvailability
import com.rely.app.domain.ShortFormTrackingMode
import com.rely.app.ui.RelyController
import com.rely.app.ui.components.RelyCard
import com.rely.app.ui.components.RelyMark
import com.rely.app.ui.components.RelyHelpDialog
import com.rely.app.ui.components.RelyPrimaryButton
import com.rely.app.ui.components.RelyScreenHeader
import com.rely.app.ui.components.RelySegmentedBar
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelySpacing
import java.time.LocalDate

private enum class FriendsSubTab(val label: String) {
    GROUPS("Groups"),
    DAILY_REPORT("Report")
}

private val avatarColors = listOf(
    0xFF7396C8L,
    0xFF4A6FA5L,
    0xFF6FA88CL,
    0xFF8C7A5BL,
    0xFF5B7F95L
)

@Composable
fun CircleScreen(
    controller: RelyController,
    pendingInviteCode: String? = null,
    onConsumePendingInviteCode: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableStateOf(FriendsSubTab.GROUPS) }
    var showSetupHelp by remember { mutableStateOf(false) }

    LaunchedEffect(pendingInviteCode) {
        if (!pendingInviteCode.isNullOrBlank()) {
            subTab = FriendsSubTab.GROUPS
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = RelySpacing.screenHorizontal, vertical = RelySpacing.screenVertical),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RelyScreenHeader(
            title = "Friends",
            onRocketClick = onNavigateHome,
            trailing = {
                TextButton(onClick = { showSetupHelp = true }) {
                    Text("Help")
                }
            }
        )

        RelySegmentedBar(
            items = FriendsSubTab.entries,
            selected = subTab,
            labelOf = { it.label },
            onSelect = { subTab = it }
        )

        when (subTab) {
            FriendsSubTab.GROUPS -> GroupsAndBattlesSection(
                controller = controller,
                pendingInviteCode = pendingInviteCode,
                onConsumePendingInviteCode = onConsumePendingInviteCode,
                onNavigateHome = onNavigateHome,
                onOpenHelp = { showSetupHelp = true }
            )
            FriendsSubTab.DAILY_REPORT -> DailyReportSection(controller = controller)
        }
    }

    if (showSetupHelp) {
        RelyHelpDialog(
            title = "How Friends works",
            bullets = listOf(
                "Cross-phone groups use Firebase Anonymous Sign-In—no Google account or email needed. Uninstalling Rely or clearing app data loses your anonymous identity.",
                "Anyone with an active invite token or link can join that group until the owner revokes or replaces the invite.",
                "You choose what each group sees (focus minutes, sessions, streak, or Shorts/Reels count). Raw app usage never leaves your device.",
                "If cross-phone invites aren't enabled yet, add google-services.json and deploy firebase/firestore.rules (see firebase/README.md)."
            ),
            onDismiss = { showSetupHelp = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupsAndBattlesSection(
    controller: RelyController,
    pendingInviteCode: String? = null,
    onConsumePendingInviteCode: () -> Unit = {},
    onNavigateHome: () -> Unit,
    onOpenHelp: () -> Unit
) {
    val palette = LocalRelyPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val profile = controller.localProfile
    val remoteGroups = controller.remoteGroups
    val demoGroups = controller.memberGroups
    val allGroups = remoteGroups + demoGroups
    val selectedGroup = allGroups.firstOrNull { it.groupId == controller.selectedGroupId } ?: allGroups.firstOrNull()

    var battleType by remember { mutableStateOf(BattleType.FOCUS_BATTLE) }
    var showYesterday by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showJoinGroupDialog by remember { mutableStateOf(false) }
    var showInviteDialogFor by remember { mutableStateOf<FocusGroup?>(null) }
    var joinInitialCode by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf<FocusGroup?>(null) }
    var copyFeedback by remember { mutableStateOf<String?>(null) }
    var showPrivacyControls by remember { mutableStateOf(false) }

    LaunchedEffect(pendingInviteCode) {
        if (!pendingInviteCode.isNullOrBlank()) {
            joinInitialCode = pendingInviteCode
            controller.clearCircleStatus()
            showJoinGroupDialog = true
            onConsumePendingInviteCode()
        }
    }

    LaunchedEffect(selectedGroup?.groupId, battleType, showYesterday) {
        val g = selectedGroup
        if (g != null && !g.isDemo) {
            val targetDate = if (showYesterday) LocalDate.now().minusDays(1) else LocalDate.now()
            controller.refreshRemoteLeaderboard(g, battleType, targetDate)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(RelySpacing.sectionGap)
    ) {
        // Brief setup notice if Firebase isn't configured yet
        if (!controller.isFirebaseConfigured) {
            RelyCard(backgroundColor = palette.surfaceFold, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cross-phone invites need setup",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onOpenHelp) {
                        Text("Setup details")
                    }
                }
            }
        }

        controller.circleStatusMessage?.let { statusMsg ->
            RelyCard(backgroundColor = palette.surfaceFold, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { controller.clearCircleStatus() }) { Text("OK") }
                }
            }
        }

        copyFeedback?.let { copiedMsg ->
            RelyCard(backgroundColor = palette.surfaceFold, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(copiedMsg, style = MaterialTheme.typography.bodyMedium, color = palette.accentSage)
                    TextButton(onClick = { copyFeedback = null }) { Text("OK") }
                }
            }
        }

        // Profile Row
        RelyCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(profile.avatarColorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = profile.displayName.take(1).uppercase(),
                            color = palette.surface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                        Text(profile.avatarIcon.label, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                    }
                }
                IconButton(onClick = { showProfileDialog = true }) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit profile", tint = palette.inkSecondary)
                }
            }
        }

        // Primary Create & Join Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { showCreateGroupDialog = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(RelySpacing.buttonRadius),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.surface)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Create group", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    controller.clearCircleStatus()
                    showJoinGroupDialog = true
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(RelySpacing.buttonRadius)
            ) {
                Icon(Icons.Outlined.GroupAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Join group", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (allGroups.isEmpty()) {
            RelyCard(modifier = Modifier.fillMaxWidth()) {
                Text("Start a group with friends", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Create a group to invite friends, or join with an invite code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                allGroups.forEach { group ->
                    FilterChip(
                        selected = selectedGroup?.groupId == group.groupId,
                        onClick = { controller.selectGroup(group.groupId) },
                        label = { Text(if (group.isDemo) "${group.name} (Demo)" else group.name) }
                    )
                }
            }
        }

        if (selectedGroup != null) {
            // Selected Group Card
            RelyCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedGroup.isDemo) "${selectedGroup.name} (Demo)" else selectedGroup.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "${selectedGroup.memberIds.size} members",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                    RelyMark(
                        modifier = Modifier.size(26.dp),
                        foldColor = Color(selectedGroup.rocketColorHex),
                        onClick = onNavigateHome
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!selectedGroup.isDemo && selectedGroup.ownerUserId == profile.userId) {
                        RelyPrimaryButton(
                            text = if (selectedGroup.inviteCode.isNotBlank()) "Invite" else "New invite",
                            onClick = {
                                if (selectedGroup.inviteCode.isNotBlank()) {
                                    showInviteDialogFor = selectedGroup
                                } else {
                                    controller.regenerateRemoteInvite(selectedGroup.groupId)
                                }
                            }
                        )
                    } else if (!selectedGroup.isDemo && selectedGroup.inviteCode.isNotBlank()) {
                        RelyPrimaryButton(
                            text = "Invite",
                            onClick = { showInviteDialogFor = selectedGroup }
                        )
                    }
                    OutlinedButton(onClick = { showRenameDialog = selectedGroup }) {
                        Text("Rename")
                    }
                    OutlinedButton(onClick = { showPrivacyControls = !showPrivacyControls }) {
                        Text("Sharing")
                    }
                    TextButton(onClick = { controller.leaveGroup(selectedGroup.groupId) }) {
                        Text("Leave")
                    }
                    if (selectedGroup.ownerUserId == profile.userId) {
                        TextButton(onClick = { controller.deleteGroup(selectedGroup.groupId) }) {
                            Text("Delete", color = palette.accentRocket)
                        }
                    }
                }
            }

            if (showPrivacyControls) {
                var privacy by remember(selectedGroup.groupId) {
                    mutableStateOf(controller.getPrivacyForGroup(selectedGroup.groupId))
                }
                RelyCard(backgroundColor = palette.surfaceFold, modifier = Modifier.fillMaxWidth()) {
                    Text("What this group sees", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    PrivacyToggleRow("Focus minutes", privacy.shareFocusMinutes) {
                        privacy = privacy.copy(shareFocusMinutes = it)
                        controller.updatePrivacyForGroup(selectedGroup.groupId, privacy)
                    }
                    PrivacyToggleRow("Completed sessions", privacy.shareCompletedSessions) {
                        privacy = privacy.copy(shareCompletedSessions = it)
                        controller.updatePrivacyForGroup(selectedGroup.groupId, privacy)
                    }
                    PrivacyToggleRow("Daily streak", privacy.shareStreakLength) {
                        privacy = privacy.copy(shareStreakLength = it)
                        controller.updatePrivacyForGroup(selectedGroup.groupId, privacy)
                    }
                    PrivacyToggleRow("Shorts/Reels (est.)", privacy.shareShortFormCount) {
                        privacy = privacy.copy(shareShortFormCount = it)
                        controller.updatePrivacyForGroup(selectedGroup.groupId, privacy)
                    }
                }
            }

            // Leaderboard Card
            val targetDate = if (showYesterday) LocalDate.now().minusDays(1) else LocalDate.now()
            val leaderboard = controller.getLeaderboard(selectedGroup.groupId, battleType, targetDate)

            RelyCard(modifier = Modifier.fillMaxWidth()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BattleType.entries.forEach { bt ->
                        FilterChip(
                            selected = battleType == bt,
                            onClick = { battleType = bt },
                            label = { Text(if (bt == BattleType.FOCUS_BATTLE) "Focus" else "Scroll") }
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

                if (leaderboard != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    leaderboard.entries.forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(color = palette.hairlineBorder, modifier = Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = entry.rank?.let { "#$it" } ?: "—",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (entry.isCurrentUser) palette.accentRocket else palette.inkMuted
                                )
                                Text(
                                    text = "${entry.displayName}${if (entry.isCurrentUser) " (You)" else ""}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (entry.isCurrentUser) palette.accentRocket else palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = entry.primaryScoreLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("No entries yet for this day.", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                }
            }

            if (demoGroups.isNotEmpty() && selectedGroup.isDemo) {
                TextButton(onClick = { controller.removeAllDemoGroups() }) {
                    Text("Hide demo groups", color = palette.inkMuted)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    // Invite Sheet / Dialog
    val invitingGroup = showInviteDialogFor
    if (invitingGroup != null) {
        Dialog(onDismissRequest = { showInviteDialogFor = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Invite to ${invitingGroup.name}", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Text(
                        text = invitingGroup.inviteCode,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.accentRocket
                    )
                    Text(
                        text = invitingGroup.inviteLink(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(invitingGroup.inviteCode))
                                copyFeedback = "Copied invite code"
                                showInviteDialogFor = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = {
                                val shareText = "Join my Rely focus group \"${invitingGroup.name}\".\nCode: ${invitingGroup.inviteCode}\nLink: ${invitingGroup.inviteLink()}"
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Rely Invite"))
                                showInviteDialogFor = null
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.surface)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        if (invitingGroup.ownerUserId == profile.userId) {
                            Row {
                                TextButton(onClick = {
                                    controller.regenerateRemoteInvite(invitingGroup.groupId)
                                    showInviteDialogFor = null
                                }) { Text("New code") }
                                TextButton(onClick = {
                                    controller.revokeRemoteInvite(invitingGroup.groupId)
                                    showInviteDialogFor = null
                                }) { Text("Revoke", color = palette.accentDanger) }
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }
                        TextButton(onClick = { showInviteDialogFor = null }) { Text("Done") }
                    }
                }
            }
        }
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
            title = "Create group",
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
        val joinError = when (val res = controller.joinGroupResult) {
            is JoinGroupResult.InvalidCode -> res.message
            is JoinGroupResult.ExpiredCode -> res.message
            is JoinGroupResult.AlreadyUsedCode -> res.message
            is JoinGroupResult.DemoCodeRejected -> res.message
            is JoinGroupResult.NetworkUnavailable -> res.message
            is JoinGroupResult.AuthFailed -> res.message
            is JoinGroupResult.FirebaseNotConfigured -> res.message
            is JoinGroupResult.Success, null -> null
        }
        LaunchedEffect(controller.joinGroupResult) {
            if (controller.joinGroupResult is JoinGroupResult.Success) {
                showJoinGroupDialog = false
                joinInitialCode = ""
            }
        }
        SimpleInputDialog(
            title = "Join group",
            label = "Invite code or rely://join link",
            initialValue = joinInitialCode,
            confirmLabel = if (controller.isCircleBusy) "Joining..." else "Join",
            errorText = joinError,
            onConfirm = { code ->
                controller.joinRemoteGroupByCode(code)
            },
            onDismiss = {
                showJoinGroupDialog = false
                joinInitialCode = ""
                controller.clearCircleStatus()
            }
        )
    }

    val renaming = showRenameDialog
    if (renaming != null) {
        SimpleInputDialog(
            title = "Rename group",
            label = "Group name",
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
private fun DailyReportSection(controller: RelyController) {
    val palette = LocalRelyPalette.current
    val report = remember(
        controller.totalCompletedSessions,
        controller.overrideRecords.size,
        controller.counterState,
        controller.usageSnapshot,
        controller.memberGroups,
        controller.remoteGroups
    ) {
        controller.buildDailyHabitReport()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(RelySpacing.sectionGap)
    ) {
        RelyCard(modifier = Modifier.fillMaxWidth()) {
            Text("Today • ${report.dateIso}", style = MaterialTheme.typography.labelMedium, color = palette.accentRocket)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricCol("Focus", "${report.totalFocusMinutesToday}m")
                MetricCol("Sessions", "${report.completedSessionsToday}")
                MetricCol("Breaks", "${report.breaksUsedToday}")
                MetricCol("Overrides", "${report.emergencyOverridesToday}")
            }
        }

        RelyCard(modifier = Modifier.fillMaxWidth()) {
            Text("Scrolling", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            val reelsText = if (report.counterState.trackingMode == ShortFormTrackingMode.UNAVAILABLE_EXACT &&
                report.counterState.combinedCount == 0
            ) {
                "Shorts & Reels: Off"
            } else {
                "Shorts & Reels: ${report.counterState.combinedCount} (est.)"
            }
            Text(reelsText, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            when (val scroll = report.scrollAnalysis) {
                is ScrollReportAvailability.Available -> {
                    Text("Peak time: ${scroll.peakPeriod.label} (${scroll.peakPeriodMinutes}m)", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                    Text("Longest stretch: ${scroll.longestSessionMinutes}m (${scroll.longestSessionApp})", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                }
                is ScrollReportAvailability.Unavailable -> {
                    Text("Peak scroll times need Usage Access.", style = MaterialTheme.typography.bodyMedium, color = palette.inkMuted)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun MetricCol(label: String, value: String) {
    val palette = LocalRelyPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = palette.inkPrimary)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
    }
}

@Composable
private fun PrivacyToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalRelyPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary, modifier = Modifier.weight(1f))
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
    val palette = LocalRelyPalette.current
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableLongStateOf(initialColor) }
    var icon by remember { mutableStateOf(initialIcon) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Your profile", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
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
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.surface)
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
    val palette = LocalRelyPalette.current
    var value by remember { mutableStateOf(initialValue) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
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
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentRocket, contentColor = palette.surface)
                    ) { Text(confirmLabel) }
                }
            }
        }
    }
}
