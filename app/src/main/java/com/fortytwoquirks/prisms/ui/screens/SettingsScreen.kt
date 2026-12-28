package com.fortytwoquirks.prisms.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fortytwoquirks.prisms.BuildConfig
import com.fortytwoquirks.prisms.data.local.AppSettings
import com.fortytwoquirks.prisms.data.local.SenderRuleEntity
import com.fortytwoquirks.prisms.domain.AccentTheme
import com.fortytwoquirks.prisms.domain.AutoCleanRules
import com.fortytwoquirks.prisms.domain.FontSizeOption
import com.fortytwoquirks.prisms.domain.LaunchFolder
import com.fortytwoquirks.prisms.domain.NotificationKind
import com.fortytwoquirks.prisms.domain.NotificationPreferences
import com.fortytwoquirks.prisms.domain.SmartNotificationSummary
import com.fortytwoquirks.prisms.domain.SmsThreadSummary
import com.fortytwoquirks.prisms.domain.SwipeAction
import com.fortytwoquirks.prisms.domain.ThemeMode
import com.fortytwoquirks.prisms.domain.TimeFormatOption
import com.fortytwoquirks.prisms.notifications.NotificationHelper
import com.fortytwoquirks.prisms.ui.components.LocalUse24HourFormat
import com.fortytwoquirks.prisms.ui.components.formatFullDateTime
import com.fortytwoquirks.prisms.ui.theme.AppPalette
import com.fortytwoquirks.prisms.ui.theme.accentColorsFor

private enum class SettingsSection {
    APPEARANCE,
    SWIPE,
    AUTO_CLEAN,
    NOTIFICATIONS,
    ARCHIVED,
    BLOCKED,
    BACKUP
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isDefaultSms: Boolean,
    archivedThreads: List<SmsThreadSummary>,
    blockedSenders: List<SenderRuleEntity>,
    onRequestDefaultSms: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAccent: (AccentTheme) -> Unit,
    onSelectFontSize: (FontSizeOption) -> Unit,
    onSelectTimeFormat: (TimeFormatOption) -> Unit,
    onSelectLaunchFolder: (LaunchFolder) -> Unit,
    onUpdateSignature: (Boolean, String) -> Unit,
    onUpdateQuickReplyPills: (List<String>) -> Unit,
    onUpdateNotificationPrefs: (NotificationPreferences) -> Unit,
    onToggleSwapMenuBars: (Boolean) -> Unit,
    onSelectLeftSwipe: (SwipeAction) -> Unit,
    onSelectRightSwipe: (SwipeAction) -> Unit,
    onToggleEdgeTabSwipe: (Boolean) -> Unit,
    onSelectEdgeStripWidth: (Int) -> Unit,
    onOpenArchivedThread: (Long) -> Unit,
    onUnarchiveThread: (Long) -> Unit,
    onUpdateAutoClean: (AutoCleanRules) -> Unit,
    onRunCleanupNow: () -> Unit,
    onToggleAutoReminders: (Boolean) -> Unit,
    onBlockSender: (String) -> Unit,
    onUnblockSender: (SenderRuleEntity) -> Unit,
    onExportSettingsBackup: () -> Unit,
    onExportMessagesBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onFeedback: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val use24Hour = LocalUse24HourFormat.current
    var expandedSection by remember { mutableStateOf<SettingsSection?>(null) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showConfirmCleanup by remember { mutableStateOf(false) }
    var previewPreset by remember { mutableStateOf(NotificationHelper.SampleNotificationPreset.DEBIT) }

    fun toggle(section: SettingsSection) {
        expandedSection = if (expandedSection == section) null else section
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Default SMS role status strip
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDefaultSms) MaterialTheme.colorScheme.surfaceContainerLow
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (isDefaultSms) AppPalette.Emerald else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isDefaultSms) "Default SMS App Active" else "Not Set as Default SMS",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            if (isDefaultSms) "Sorting, OTP delete & auto-clean enabled"
                            else "Required for live SMS reading & cleanup",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isDefaultSms) {
                        Button(onClick = onRequestDefaultSms) { Text("Set") }
                    }
                }
            }
        }

        // Accordion: Appearance, Layout & Font Size
        item {
            AccordionCard(
                icon = Icons.Default.Palette,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "Appearance & Layout",
                subtitle = "${settings.themeMode.label} • ${settings.accentTheme.label} • ${settings.fontSize.label}",
                expanded = expandedSection == SettingsSection.APPEARANCE,
                onToggle = { toggle(SettingsSection.APPEARANCE) }
            ) {
                Text("Theme", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccentTheme.entries.forEach { accent ->
                        val swatch = accentColorsFor(accent).darkPrimary
                        FilterChip(
                            selected = settings.accentTheme == accent,
                            onClick = { onSelectAccent(accent) },
                            label = { Text(accent.label, style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Font Size", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FontSizeOption.entries.forEach { option ->
                        FilterChip(
                            selected = settings.fontSize == option,
                            onClick = { onSelectFontSize(option) },
                            label = { Text(option.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Time Format", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimeFormatOption.entries.forEach { option ->
                        FilterChip(
                            selected = settings.timeFormat == option,
                            onClick = { onSelectTimeFormat(option) },
                            label = { Text(option.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Default Folder on Launch", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LaunchFolder.entries.forEach { folder ->
                        FilterChip(
                            selected = settings.launchFolder == folder,
                            onClick = { onSelectLaunchFolder(folder) },
                            label = { Text(folder.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = "Append signature to sent SMS",
                    subtitle = if (settings.signatureEnabled && settings.signatureText.isNotBlank())
                        "Current: \"${settings.signatureText}\""
                    else "Adds a short sign-off to replies & scheduled messages",
                    checked = settings.signatureEnabled,
                    onCheckedChange = { enabled -> onUpdateSignature(enabled, settings.signatureText) }
                )
                AnimatedVisibility(visible = settings.signatureEnabled) {
                    var draftSig by remember(settings.signatureText) { mutableStateOf(settings.signatureText) }
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        OutlinedTextField(
                            value = draftSig,
                            onValueChange = {
                                draftSig = it
                                onUpdateSignature(settings.signatureEnabled, it)
                            },
                            label = { Text("Signature text") },
                            placeholder = { Text("e.g. — Shrikant") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = "Swap menu bar positions",
                    subtitle = if (settings.swapMenuBars) "Message types on top • Actions on bottom"
                    else "Actions on top • Message types on bottom",
                    checked = settings.swapMenuBars,
                    onCheckedChange = onToggleSwapMenuBars
                )

                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Preview • HDFC Bank",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Your OTP is 482913. Never share this code with anyone.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        // Accordion: Swipe Actions (borrowed from SMS Organizer!)
        item {
            AccordionCard(
                icon = Icons.Default.Swipe,
                iconTint = AppPalette.Violet,
                title = "Swipe Actions",
                subtitle = "Left: ${settings.leftSwipeAction.label} • Right: ${settings.rightSwipeAction.label}",
                expanded = expandedSection == SettingsSection.SWIPE,
                onToggle = { toggle(SettingsSection.SWIPE) }
            ) {
                Text(
                    "Choose what swiping a message row does. Picking \"Switch Tab\" enables swiping across the whole inbox to flip between message types.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                SwipeActionRow(
                    label = "Left swipe",
                    selected = settings.leftSwipeAction,
                    onSelect = onSelectLeftSwipe
                )
                Spacer(Modifier.height(8.dp))
                SwipeActionRow(
                    label = "Right swipe",
                    selected = settings.rightSwipeAction,
                    onSelect = onSelectRightSwipe
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = "Edge strip switches tabs",
                    subtitle = "When row swipes are active, swipe inward from the left/right edge to change tabs.",
                    checked = settings.edgeTabSwipeEnabled,
                    onCheckedChange = onToggleEdgeTabSwipe
                )
                if (settings.edgeTabSwipeEnabled) {
                    Spacer(Modifier.height(6.dp))
                    Text("Edge strip width", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(12, 20, 28, 36).forEach { dpVal ->
                            FilterChip(
                                selected = settings.edgeStripWidthDp == dpVal,
                                onClick = { onSelectEdgeStripWidth(dpVal) },
                                label = { Text("${dpVal}dp", style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }
        }

        // Accordion: Auto-Clean Rules
        item {
            val r = settings.autoCleanRules
            val summary = "Promos ${fmtDays(r.promoDays)} • OTP ${fmtDays(r.otpDays)} • Blocked ${fmtDays(r.blockedDays)}"
            AccordionCard(
                icon = Icons.Default.CleaningServices,
                iconTint = AppPalette.Amber,
                title = "Auto-Clean Rules",
                subtitle = summary,
                expanded = expandedSection == SettingsSection.AUTO_CLEAN,
                onToggle = { toggle(SettingsSection.AUTO_CLEAN) }
            ) {
                Text(
                    "Starred messages are always protected and never auto-deleted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                RetentionRow(
                    label = "Promotional SMS",
                    selectedDays = r.promoDays,
                    options = listOf(0, 7, 15, 30, 90),
                    onSelect = { onUpdateAutoClean(r.copy(promoDays = it)) }
                )
                Spacer(Modifier.height(6.dp))
                RetentionRow(
                    label = "OTP Messages",
                    selectedDays = r.otpDays,
                    options = listOf(0, 1, 3, 7, 30),
                    onSelect = { onUpdateAutoClean(r.copy(otpDays = it)) }
                )
                Spacer(Modifier.height(6.dp))
                RetentionRow(
                    label = "Blocked Messages",
                    selectedDays = r.blockedDays,
                    options = listOf(0, 1, 7, 30),
                    onSelect = { onUpdateAutoClean(r.copy(blockedDays = it)) }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Last run: ${formatFullDateTime(settings.lastCleanupMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { showConfirmCleanup = true }) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Run now", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Accordion: Notifications & Smart Parsing
        item {
            val np = settings.notificationPrefs
            val enabledTypes = listOf(
                np.notifyPersonal,
                np.notifyOtp,
                np.notifyTransactions,
                np.notifyPromotions
            ).count { it }
            val notifSummary = "$enabledTypes/4 message types • ${if (settings.autoCreateReminders) "Auto-reminders on" else "Auto-reminders off"}"
            AccordionCard(
                icon = Icons.Default.Notifications,
                iconTint = AppPalette.Emerald,
                title = "Notifications & Smart Features",
                subtitle = notifSummary,
                expanded = expandedSection == SettingsSection.NOTIFICATIONS,
                onToggle = { toggle(SettingsSection.NOTIFICATIONS) }
            ) {
                Text("Message Types", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                ToggleRow(
                    title = "Personal messages",
                    subtitle = "Alerts for contacts and individual chats.",
                    checked = np.notifyPersonal,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(notifyPersonal = it)) }
                )
                ToggleRow(
                    title = "OTP & verification codes",
                    subtitle = "High-priority alerts for incoming codes.",
                    checked = np.notifyOtp,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(notifyOtp = it)) }
                )
                ToggleRow(
                    title = "Transactions & alerts",
                    subtitle = "Bank alerts, bookings, and deliveries.",
                    checked = np.notifyTransactions,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(notifyTransactions = it)) }
                )
                ToggleRow(
                    title = "Promotional SMS",
                    subtitle = "Off keeps offers silently sorted in Promotions.",
                    checked = np.notifyPromotions,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(notifyPromotions = it)) }
                )
                ToggleRow(
                    title = "Smart & custom reminders",
                    subtitle = "Bill due dates, travel, and follow-ups.",
                    checked = np.notifyReminders,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(notifyReminders = it)) }
                )
                ToggleRow(
                    title = "Scheduled SMS status",
                    subtitle = "Sent / failed alerts for scheduled messages.",
                    checked = np.notifyScheduledStatus,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(notifyScheduledStatus = it)) }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text("Smart Notification Cards", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                ToggleRow(
                    title = "Highlight key info cleanly",
                    subtitle = "Extract OTPs, debits, credits, balances & reminders while hiding boilerplate text.",
                    checked = np.smartNotifications,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(smartNotifications = it)) }
                )
                AnimatedVisibility(visible = np.smartNotifications) {
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NotificationHelper.SampleNotificationPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = previewPreset == preset,
                                    onClick = { previewPreset = preset },
                                    label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        val sampleSummary = remember(previewPreset, use24Hour) {
                            NotificationHelper.buildSampleSummary(previewPreset, use24Hour)
                        }
                        if (sampleSummary != null) {
                            SmartNotificationPreviewCard(
                                summary = sampleSummary,
                                onSendTest = {
                                    val posted = NotificationHelper.showSampleSmartNotification(
                                        context = context,
                                        sample = previewPreset,
                                        use24Hour = use24Hour
                                    )
                                    onFeedback(
                                        if (posted) "Sent sample ${previewPreset.label} alert to your shade"
                                        else "Grant notification permission to preview live alerts"
                                    )
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text("Notification Action Buttons", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Android shows up to 3 buttons per notification, ordered by relevance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                ToggleRow(
                    title = "Copy OTP",
                    subtitle = "One-tap clipboard copy on OTP alerts.",
                    checked = np.actionCopyOtp,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(actionCopyOtp = it)) }
                )
                ToggleRow(
                    title = "Delete OTP",
                    subtitle = "Remove OTP message directly from notification.",
                    checked = np.actionDeleteOtp,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(actionDeleteOtp = it)) }
                )
                ToggleRow(
                    title = "Reply",
                    subtitle = "Direct text reply from Personal notifications.",
                    checked = np.actionReply,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(actionReply = it)) }
                )
                ToggleRow(
                    title = "Quick-reply buttons",
                    subtitle = "Scrollable strip above the message box (first 3 also appear in notification Reply).",
                    checked = np.actionQuickReplyPills,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(actionQuickReplyPills = it)) }
                )
                AnimatedVisibility(visible = np.actionQuickReplyPills) {
                    var draftPills by remember(settings.quickReplyPills) {
                        mutableStateOf(settings.quickReplyPills.joinToString(", "))
                    }
                    OutlinedTextField(
                        value = draftPills,
                        onValueChange = { raw ->
                            draftPills = raw
                            val parsed = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            if (parsed.isNotEmpty()) onUpdateQuickReplyPills(parsed)
                        },
                        label = { Text("Quick replies (comma-separated)") },
                        placeholder = { Text("OK, Thanks!, On my way, Call you later") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )
                }
                ToggleRow(
                    title = "Mark Read",
                    subtitle = "Dismiss unread count from the shade.",
                    checked = np.actionMarkRead,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(actionMarkRead = it)) }
                )
                ToggleRow(
                    title = "Call sender",
                    subtitle = "Opens dialer for numeric Personal senders.",
                    checked = np.actionCall,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(actionCall = it)) }
                )
                ToggleRow(
                    title = "Remind +1h",
                    subtitle = "Schedules a follow-up reminder 1 hour later.",
                    checked = np.actionRemindLater,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(actionRemindLater = it)) }
                )
                ToggleRow(
                    title = "Block sender",
                    subtitle = "Shown on non-personal alerts.",
                    checked = np.actionBlock,
                    onCheckedChange = { onUpdateNotificationPrefs(np.copy(actionBlock = it)) }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = "Auto-detect smart reminders",
                    subtitle = "Parse bills, train/flight PNRs, movies & deliveries on device.",
                    checked = settings.autoCreateReminders,
                    onCheckedChange = onToggleAutoReminders
                )
            }
        }

        // Accordion: Archived Conversations
        item {
            AccordionCard(
                icon = Icons.Default.Archive,
                iconTint = AppPalette.Teal,
                title = "Archived Conversations",
                subtitle = if (archivedThreads.isEmpty()) "None archived" else "${archivedThreads.size} archived",
                expanded = expandedSection == SettingsSection.ARCHIVED,
                onToggle = { toggle(SettingsSection.ARCHIVED) }
            ) {
                if (archivedThreads.isEmpty()) {
                    Text(
                        "No archived conversations. Swipe right on any thread to archive it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        archivedThreads.forEach { thread ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenArchivedThread(thread.threadId) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(thread.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        thread.latestBody.replace("\n", " "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onUnarchiveThread(thread.threadId) }) {
                                    Icon(Icons.Default.Unarchive, contentDescription = "Unarchive", tint = AppPalette.Teal)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Accordion: Blocked Senders
        item {
            AccordionCard(
                icon = Icons.Default.Block,
                iconTint = AppPalette.Rose,
                title = "Blocked Senders",
                subtitle = if (blockedSenders.isEmpty()) "None blocked" else "${blockedSenders.size} blocked",
                expanded = expandedSection == SettingsSection.BLOCKED,
                onToggle = { toggle(SettingsSection.BLOCKED) }
            ) {
                if (blockedSenders.isEmpty()) {
                    Text(
                        "No blocked senders yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        blockedSenders.forEach { rule ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rule.displayAddress,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                TextButton(onClick = { onUnblockSender(rule) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { showBlockDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Block sender or header", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Accordion: Backup & Restore (split: Settings vs Optional SMS Messages)
        item {
            AccordionCard(
                icon = Icons.Default.Cloud,
                iconTint = AppPalette.Sky,
                title = "Backup & Restore",
                subtitle = "Last settings backup: ${formatFullDateTime(settings.lastBackupMillis)}",
                expanded = expandedSection == SettingsSection.BACKUP,
                onToggle = { toggle(SettingsSection.BACKUP) }
            ) {
                Text("Settings, Rules & Reminders", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Fast, lightweight JSON containing theme, time format, signature, swipe & notification preferences, sender rules, blocked/archived threads, stars, reminders, and scheduled SMS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onExportSettingsBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Export Settings", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Restore", style = MaterialTheme.typography.labelMedium)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text("SMS Messages (Optional)", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Most Android phones already back up SMS via Google Backup. Use this only if you keep cloud backup off or want a portable local archive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExportMessagesBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Export SMS", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Import SMS", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Cloud,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Older PriSMS backups (v1–v4) still restore cleanly with the Restore button.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // About PriSMS & open-source licenses entry
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAbout)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "About PriSMS",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} • Open-source licenses & credits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open About",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Version footer
        item {
            Text(
                text = "PriSMS v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
            )
        }
    }

    if (showBlockDialog) {
        var sender by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("Block Sender") },
            text = {
                OutlinedTextField(
                    value = sender,
                    onValueChange = { sender = it },
                    label = { Text("Header or phone number") },
                    placeholder = { Text("AD-SPAMMY-P") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (sender.isNotBlank()) {
                        onBlockSender(sender.trim())
                        showBlockDialog = false
                    }
                }) { Text("Block") }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showConfirmCleanup) {
        val r = settings.autoCleanRules
        AlertDialog(
            onDismissRequest = { showConfirmCleanup = false },
            title = { Text("Run auto-clean now?") },
            text = {
                Text(
                    "This will permanently remove non-starred messages older than your rules:\n• Promotions: ${fmtDays(r.promoDays)}\n• OTPs: ${fmtDays(r.otpDays)}\n• Blocked: ${fmtDays(r.blockedDays)}"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showConfirmCleanup = false
                    onRunCleanupNow()
                }) { Text("Clean Now") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmCleanup = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AccordionCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconTint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                ) {
                    HorizontalDivider(
                        modifier = Modifier.padding(bottom = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    content()
                }
            }
        }
    }
}

private fun fmtDays(days: Int): String = if (days == 0) "Never" else "${days}d"

@Composable
private fun SwipeActionRow(
    label: String,
    selected: SwipeAction,
    onSelect: (SwipeAction) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SwipeAction.entries.forEach { action ->
                FilterChip(
                    selected = selected == action,
                    onClick = { onSelect(action) },
                    label = { Text(action.label, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }
    }
}

@Composable
private fun RetentionRow(
    label: String,
    selectedDays: Int,
    options: List<Int>,
    onSelect: (Int) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { days ->
                FilterChip(
                    selected = selectedDays == days,
                    onClick = { onSelect(days) },
                    label = { Text(fmtDays(days), style = MaterialTheme.typography.labelMedium) }
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SmartNotificationPreviewCard(
    summary: SmartNotificationSummary,
    onSendTest: () -> Unit
) {
    val accent = when (summary.kind) {
        NotificationKind.OTP -> AppPalette.Sky
        NotificationKind.DEBIT -> AppPalette.Rose
        NotificationKind.CREDIT -> AppPalette.Emerald
        NotificationKind.BALANCE -> AppPalette.Teal
        NotificationKind.BILL_DUE -> AppPalette.Amber
        NotificationKind.TRAVEL -> AppPalette.Sky
        NotificationKind.MOVIE -> AppPalette.Violet
        NotificationKind.DELIVERY -> AppPalette.Teal
        NotificationKind.APPOINTMENT, NotificationKind.REMINDER -> AppPalette.Emerald
        NotificationKind.TRANSACTION -> if (summary.badgeLabel == "PAID") AppPalette.Emerald else AppPalette.Sky
    }
    val highlightSuffix = summary.kind in setOf(
        NotificationKind.DEBIT,
        NotificationKind.CREDIT,
        NotificationKind.BILL_DUE
    )

    val inlinePreviewIcons: List<Pair<ImageVector, Color>> = when (summary.kind) {
        NotificationKind.OTP -> listOf(Icons.Default.ContentCopy to AppPalette.Sky)
        NotificationKind.DEBIT, NotificationKind.CREDIT ->
            listOf(Icons.Default.ContentCopy to accent, Icons.Default.Share to AppPalette.Sky)
        NotificationKind.BALANCE ->
            listOf(Icons.Default.ContentCopy to accent, Icons.Outlined.StarOutline to AppPalette.Amber)
        NotificationKind.BILL_DUE -> listOf(Icons.Default.ContentCopy to AppPalette.Amber, Icons.Default.Event to AppPalette.Teal)
        NotificationKind.TRAVEL -> listOf(Icons.Default.ContentCopy to AppPalette.Sky, Icons.Default.Event to AppPalette.Teal)
        NotificationKind.MOVIE -> listOf(Icons.Default.Event to AppPalette.Teal, Icons.Default.Share to AppPalette.Sky)
        NotificationKind.DELIVERY -> buildList {
            if (!summary.primaryCopyValue.isNullOrBlank()) add(Icons.Default.ContentCopy to AppPalette.Teal)
            if (!summary.dialNumber.isNullOrBlank()) add(Icons.Default.Call to AppPalette.Emerald)
            if (isEmpty()) add(Icons.Outlined.StarOutline to AppPalette.Amber)
        }
        NotificationKind.APPOINTMENT -> buildList {
            add(Icons.Default.Event to AppPalette.Teal)
            if (!summary.dialNumber.isNullOrBlank()) add(Icons.Default.Call to AppPalette.Emerald)
            else add(Icons.Outlined.StarOutline to AppPalette.Amber)
        }
        else -> listOf(Icons.Outlined.StarOutline to AppPalette.Amber)
    }

    val bottomPills: List<Pair<String, Color>?> = when (summary.kind) {
        NotificationKind.OTP -> listOf(
            "Mark Read" to MaterialTheme.colorScheme.onSurface,
            null,
            "Delete" to AppPalette.Rose
        )
        NotificationKind.BILL_DUE -> listOf(
            "Mark Read" to MaterialTheme.colorScheme.onSurface,
            "Due day" to AppPalette.Amber,
            "Delete" to AppPalette.Rose
        )
        NotificationKind.TRAVEL,
        NotificationKind.MOVIE,
        NotificationKind.APPOINTMENT -> listOf(
            "Mark Read" to MaterialTheme.colorScheme.onSurface,
            "Remind 2h" to AppPalette.Sky,
            "Delete" to AppPalette.Rose
        )
        else -> listOf(
            "Mark Read" to MaterialTheme.colorScheme.onSurface,
            "Remind +1h" to AppPalette.Sky,
            "Delete" to AppPalette.Rose
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "PriSMS • now",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onSendTest,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Text("Test alert", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = accent.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = summary.badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.6.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = summary.senderLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = summary.headline,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = if (summary.isMonospaceHeadline) FontFamily.Monospace else FontFamily.SansSerif,
                                letterSpacing = if (summary.isMonospaceHeadline) 1.5.sp else 0.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!summary.headlineSuffix.isNullOrBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = summary.headlineSuffix,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (highlightSuffix) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                }
                if (inlinePreviewIcons.isNotEmpty()) {
                    Spacer(Modifier.width(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        inlinePreviewIcons.forEach { (iconVec, tintColor) ->
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(tintColor.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = null,
                                    tint = tintColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (summary.detailRows.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 7.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    summary.detailRows.take(3).forEach { (label, value) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(64.dp),
                                maxLines = 1
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Tap to view full SMS",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(9.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bottomPills.forEach { entry ->
                    if (entry != null) {
                        val (label, fgColor) = entry
                        val bgTint = if (label == "Mark Read") {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                        } else {
                            fgColor.copy(alpha = 0.18f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(bgTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = fgColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

