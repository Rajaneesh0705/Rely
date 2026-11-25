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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.paperflight.app.domain.FocusMode
import com.paperflight.app.domain.FocusSchedule
import com.paperflight.app.domain.ScheduleConflict
import com.paperflight.app.domain.ScheduleValidationResult
import com.paperflight.app.domain.StarterBlockedApps
import com.paperflight.app.domain.formatMinutes
import com.paperflight.app.ui.PaperFlightController
import com.paperflight.app.ui.components.PaperCard
import com.paperflight.app.ui.theme.LocalPaperPalette
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

@Composable
fun SchedulesSection(
    controller: PaperFlightController,
    onLaunchSchedule: (FocusSchedule) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPaperPalette.current
    val scroll = rememberScrollState()
    var editingSchedule by remember { mutableStateOf<FocusSchedule?>(null) }
    var isNewSchedule by remember { mutableStateOf(false) }
    var conflictMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Focus Schedules",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = "4 editable starter blocks + your custom schedules.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
            Button(
                onClick = {
                    isNewSchedule = true
                    editingSchedule = FocusSchedule(
                        id = UUID.randomUUID().toString(),
                        title = "",
                        startMinuteOfDay = 9 * 60,
                        endMinuteOfDay = 11 * 60,
                        daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                        focusMode = FocusMode.POMODORO,
                        focusMinutes = 25,
                        breakMinutes = 5,
                        maxBreaks = 2,
                        isEnabled = true,
                        isStarter = false
                    )
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentRocket,
                    contentColor = palette.paperSheet
                )
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("New")
            }
        }

        if (conflictMessage != null) {
            PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = conflictMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.accentRocket
                )
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = { conflictMessage = null }) {
                    Text("Dismiss")
                }
            }
        }

        controller.schedules.forEach { schedule ->
            ScheduleItemCard(
                schedule = schedule,
                onToggle = { enabled ->
                    val res = controller.toggleScheduleEnabled(schedule.id, enabled)
                    if (res is ScheduleValidationResult.Invalid) {
                        conflictMessage = res.conflicts.joinToString("\n") { it.describe() }
                            .ifBlank { res.errors.joinToString("\n") }
                    } else {
                        conflictMessage = null
                    }
                },
                onEdit = {
                    isNewSchedule = false
                    editingSchedule = schedule
                },
                onDelete = { controller.deleteSchedule(schedule.id) },
                onRunNow = { onLaunchSchedule(schedule) }
            )
        }

        PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Reminder Status",
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = controller.reminderScheduler.statusNote(),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
            if (controller.schedules.count { it.isStarter } < 4) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { controller.restoreStarterSchedules() },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Restore Missing Starter Schedules")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    val currentEdit = editingSchedule
    if (currentEdit != null) {
        ScheduleEditorDialog(
            initial = currentEdit,
            isNew = isNewSchedule,
            controller = controller,
            onDismiss = { editingSchedule = null },
            onSaved = { editingSchedule = null }
        )
    }
}

@Composable
private fun ScheduleItemCard(
    schedule: FocusSchedule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRunNow: () -> Unit
) {
    val palette = LocalPaperPalette.current
    val dayText = schedule.daysOfWeek
        .sortedBy { it.value }
        .joinToString(" ") { it.getDisplayName(TextStyle.SHORT, Locale.US) }

    PaperCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = schedule.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    if (schedule.isStarter) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.paperFold,
                            border = BorderStroke(1.dp, palette.hairlineBorder)
                        ) {
                            Text(
                                text = "Starter",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentCobalt,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${formatMinutes(schedule.startMinuteOfDay)} – ${formatMinutes(schedule.endMinuteOfDay)}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.inkPrimary,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "$dayText • ${schedule.focusMode.label} (${schedule.focusMinutes}m) • ${schedule.maxBreaks} breaks",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
            Switch(
                checked = schedule.isEnabled,
                onCheckedChange = onToggle
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.hairlineBorder)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onRunNow) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Start Now")
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit schedule", tint = palette.inkSecondary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete schedule", tint = palette.accentRocket)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorDialog(
    initial: FocusSchedule,
    isNew: Boolean,
    controller: PaperFlightController,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val palette = LocalPaperPalette.current
    var title by remember { mutableStateOf(initial.title) }
    var startMin by remember { mutableIntStateOf(initial.startMinuteOfDay) }
    var endMin by remember { mutableIntStateOf(initial.endMinuteOfDay) }
    var days by remember { mutableStateOf(initial.daysOfWeek) }
    var mode by remember { mutableStateOf(initial.focusMode) }
    var focusMins by remember { mutableIntStateOf(initial.focusMinutes) }
    var breakMins by remember { mutableIntStateOf(initial.breakMinutes) }
    var maxBreaks by remember { mutableIntStateOf(initial.maxBreaks) }
    var blocked by remember { mutableStateOf(initial.blockedPackages) }
    var enabled by remember { mutableStateOf(initial.isEnabled) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var conflicts by remember { mutableStateOf<List<ScheduleConflict>>(emptyList()) }

    fun buildCandidate() = initial.copy(
        title = title.trim(),
        startMinuteOfDay = startMin,
        endMinuteOfDay = endMin,
        daysOfWeek = days,
        focusMode = mode,
        focusMinutes = focusMins,
        breakMinutes = breakMins,
        maxBreaks = maxBreaks,
        blockedPackages = blocked,
        isEnabled = enabled
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.paperSheet,
            border = BorderStroke(1.dp, palette.hairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isNew) "New Schedule" else "Edit Schedule",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.inkPrimary
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Start & End time steppers (30-min increments for reliable touch control)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Start: ${formatMinutes(startMin)}", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { startMin = (startMin - 30).coerceAtLeast(0) }) { Text("-30m") }
                            OutlinedButton(onClick = { startMin = (startMin + 30).coerceAtMost(23 * 60 + 30) }) { Text("+30m") }
                        }
                    }
                    Column {
                        Text("End: ${formatMinutes(endMin)}", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { endMin = (endMin - 30).coerceAtLeast(30) }) { Text("-30m") }
                            OutlinedButton(onClick = { endMin = (endMin + 30).coerceAtMost(24 * 60) }) { Text("+30m") }
                        }
                    }
                }

                Text("Days", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = day in days
                        FilterChip(
                            selected = selected,
                            onClick = { days = if (selected) days - day else days + day },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.US)) }
                        )
                    }
                }

                Text("Mode & Breaks", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FocusMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Focus: ${focusMins}m  •  Break: ${breakMins}m  •  Max breaks: $maxBreaks", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { focusMins = (focusMins + 5).coerceAtMost(120) }) { Text("+5m Focus") }
                    OutlinedButton(onClick = { maxBreaks = (maxBreaks + 1) % 6 }) { Text("Breaks: $maxBreaks") }
                }

                Text("Blocked Apps (enforced in Part 3)", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StarterBlockedApps.catalog.forEach { app ->
                        val selected = app.packageName in blocked
                        FilterChip(
                            selected = selected,
                            onClick = {
                                blocked = if (selected) blocked - app.packageName else blocked + app.packageName
                            },
                            label = { Text(app.displayName) }
                        )
                    }
                }

                if (errors.isNotEmpty() || conflicts.isNotEmpty()) {
                    PaperCard(backgroundColor = palette.paperFold, modifier = Modifier.fillMaxWidth()) {
                        errors.forEach { err ->
                            Text(err, style = MaterialTheme.typography.bodyMedium, color = palette.accentRocket)
                        }
                        conflicts.forEach { conflict ->
                            Text(conflict.describe(), style = MaterialTheme.typography.bodyMedium, color = palette.accentRocket)
                        }
                        if (conflicts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    controller.disableSchedules(conflicts.map { it.conflictingSchedule.id }.toSet())
                                    if (controller.saveSchedule(buildCandidate()) is ScheduleValidationResult.Valid) {
                                        onSaved()
                                    }
                                }
                            ) {
                                Text("Disable Conflicting & Save")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            when (val res = controller.saveSchedule(buildCandidate())) {
                                is ScheduleValidationResult.Valid -> onSaved()
                                is ScheduleValidationResult.Invalid -> {
                                    errors = res.errors
                                    conflicts = res.conflicts
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentRocket,
                            contentColor = palette.paperSheet
                        )
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
