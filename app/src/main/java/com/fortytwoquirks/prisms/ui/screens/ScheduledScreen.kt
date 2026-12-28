package com.fortytwoquirks.prisms.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ScheduleSend
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.fortytwoquirks.prisms.data.local.ScheduledSmsEntity
import com.fortytwoquirks.prisms.data.local.ScheduledSmsStatus
import com.fortytwoquirks.prisms.ui.components.CompactTag
import com.fortytwoquirks.prisms.ui.components.EmptyStateCard
import com.fortytwoquirks.prisms.ui.components.formatFullDateTime
import com.fortytwoquirks.prisms.ui.theme.AppPalette
import java.util.concurrent.TimeUnit

@Composable
fun ScheduledScreen(
    items: List<ScheduledSmsEntity>,
    onScheduleNew: (address: String, name: String, body: String, atMillis: Long) -> Unit,
    onSendNow: (ScheduledSmsEntity) -> Unit,
    onCancel: (ScheduledSmsEntity) -> Unit,
    onDelete: (ScheduledSmsEntity) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Schedule message")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            if (items.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Outlined.ScheduleSend,
                    title = "No scheduled messages",
                    subtitle = "Queue birthday wishes, reminders, or follow-ups to send automatically—survives phone reboots.",
                    actionLabel = "Schedule Message",
                    onAction = { showDialog = true }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        ScheduledCard(
                            item = item,
                            onSendNow = { onSendNow(item) },
                            onCancel = { onCancel(item) },
                            onDelete = { onDelete(item) }
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        var address by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var delayMs by remember { mutableLongStateOf(TimeUnit.HOURS.toMillis(1)) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Schedule SMS") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Phone number") },
                        placeholder = { Text("+91 98765 43210") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Label / Name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Message") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "+15m" to TimeUnit.MINUTES.toMillis(15),
                            "+1h" to TimeUnit.HOURS.toMillis(1),
                            "+6h" to TimeUnit.HOURS.toMillis(6),
                            "+1d" to TimeUnit.DAYS.toMillis(1)
                        ).forEach { (label, ms) ->
                            FilterChip(
                                selected = delayMs == ms,
                                onClick = { delayMs = ms },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (address.isNotBlank() && body.isNotBlank()) {
                        onScheduleNew(address.trim(), name.trim(), body.trim(), System.currentTimeMillis() + delayMs)
                        showDialog = false
                    }
                }) { Text("Schedule") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ScheduledCard(
    item: ScheduledSmsEntity,
    onSendNow: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (item.status) {
        ScheduledSmsStatus.PENDING -> AppPalette.Sky
        ScheduledSmsStatus.SENT -> AppPalette.Emerald
        ScheduledSmsStatus.FAILED -> AppPalette.Rose
        ScheduledSmsStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.recipientName.ifBlank { item.recipientAddress },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                CompactTag(label = item.status.name, color = badgeColor)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = formatFullDateTime(item.scheduledAtMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = item.body,
                style = MaterialTheme.typography.bodyMedium
            )
            if (!item.errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = item.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (item.status == ScheduledSmsStatus.PENDING) {
                    TextButton(onClick = onSendNow) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send now", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = onCancel) {
                        Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cancel", style = MaterialTheme.typography.labelMedium)
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
