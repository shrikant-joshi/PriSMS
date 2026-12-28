package com.fortytwoquirks.prisms.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.fortytwoquirks.prisms.data.local.ReminderEntity
import com.fortytwoquirks.prisms.domain.ReminderType
import com.fortytwoquirks.prisms.ui.components.CompactTag
import com.fortytwoquirks.prisms.ui.components.EmptyStateCard
import com.fortytwoquirks.prisms.ui.components.formatFullDateTime
import com.fortytwoquirks.prisms.ui.components.reminderColor
import java.util.concurrent.TimeUnit

@Composable
fun RemindersScreen(
    reminders: List<ReminderEntity>,
    onToggleComplete: (ReminderEntity) -> Unit,
    onOpenSource: (ReminderEntity) -> Unit,
    onDelete: (ReminderEntity) -> Unit,
    onRescan: () -> Unit,
    onAddCustom: (title: String, details: String, type: ReminderType, dueAtMillis: Long) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    val upcoming = remember(reminders) { reminders.filter { !it.isCompleted } }
    val completed = remember(reminders) { reminders.filter { it.isCompleted } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add reminder")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            // Compact action strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${upcoming.size} upcoming",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onRescan,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Scan SMS", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (reminders.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.Alarm,
                    title = "No reminders yet",
                    subtitle = "Bills, train/flight PNRs, movies, and deliveries are detected automatically—or tap + to add your own.",
                    actionLabel = "Scan Inbox Now",
                    onAction = onRescan
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (upcoming.isNotEmpty()) {
                        items(upcoming, key = { it.id }) { item ->
                            ReminderCard(item, onToggleComplete, onOpenSource, onDelete)
                        }
                    }

                    if (completed.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Completed (${completed.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        items(completed, key = { it.id }) { item ->
                            ReminderCard(item, onToggleComplete, onOpenSource, onDelete)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var selectedType by remember { mutableStateOf(ReminderType.CUSTOM) }
        var offsetMillis by remember { mutableLongStateOf(TimeUnit.DAYS.toMillis(1)) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        placeholder = { Text("Pay electricity bill") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Notes (optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "+2h" to TimeUnit.HOURS.toMillis(2),
                            "Tomorrow" to TimeUnit.DAYS.toMillis(1),
                            "+3d" to TimeUnit.DAYS.toMillis(3)
                        ).forEach { (label, ms) ->
                            FilterChip(
                                selected = offsetMillis == ms,
                                onClick = { offsetMillis = ms },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(ReminderType.BILL, ReminderType.TRAVEL, ReminderType.CUSTOM).forEach { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                label = { Text(type.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onAddCustom(
                            title.trim(),
                            details.trim().ifBlank { "Custom reminder" },
                            selectedType,
                            System.currentTimeMillis() + offsetMillis
                        )
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: ReminderEntity,
    onToggleComplete: (ReminderEntity) -> Unit,
    onOpenSource: (ReminderEntity) -> Unit,
    onDelete: (ReminderEntity) -> Unit
) {
    val accent = reminderColor(reminder.type)
    val hasSource = reminder.sourceSmsId != null || !reminder.sourceAddress.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (hasSource) Modifier.clickable { onOpenSource(reminder) } else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top
        ) {
            // ONLY the checkbox toggles completion
            Checkbox(
                checked = reminder.isCompleted,
                onCheckedChange = { onToggleComplete(reminder) },
                modifier = Modifier.size(38.dp)
            )
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactTag(label = reminder.type.label, color = accent)
                    if (reminder.isAutoGenerated) {
                        Text(
                            text = "Auto",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hasSource) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open source message",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (reminder.isCompleted) FontWeight.Normal else FontWeight.SemiBold,
                    textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = formatFullDateTime(reminder.dueAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = reminder.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            IconButton(
                onClick = { onDelete(reminder) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete reminder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
