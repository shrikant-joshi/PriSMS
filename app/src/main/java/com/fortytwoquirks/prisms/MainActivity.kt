package com.fortytwoquirks.prisms

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AllInbox
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.domain.TimeFormatOption
import com.fortytwoquirks.prisms.notifications.NotificationHelper
import com.fortytwoquirks.prisms.ui.AppTab
import com.fortytwoquirks.prisms.ui.InboxFilter
import com.fortytwoquirks.prisms.ui.MainViewModel
import com.fortytwoquirks.prisms.ui.components.LocalUse24HourFormat
import com.fortytwoquirks.prisms.ui.screens.InboxScreen
import com.fortytwoquirks.prisms.ui.screens.RemindersScreen
import com.fortytwoquirks.prisms.ui.screens.ScheduledScreen
import com.fortytwoquirks.prisms.ui.screens.SettingsScreen
import com.fortytwoquirks.prisms.ui.screens.ThreadScreen
import com.fortytwoquirks.prisms.ui.theme.PriSmsTheme
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as PriSmsApp
        MainViewModel.Factory(applicationContext, app.repository, app.backupManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLink(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            val activeTab by viewModel.activeTab.collectAsState()
            val inboxFilter by viewModel.inboxFilter.collectAsState()
            val unreadOnly by viewModel.unreadOnly.collectAsState()
            val searchQuery by viewModel.searchQuery.collectAsState()
            val threads by viewModel.threads.collectAsState()
            val messages by viewModel.messages.collectAsState()
            val reminders by viewModel.reminders.collectAsState()
            val scheduledSms by viewModel.scheduledSms.collectAsState()
            val blockedSenders by viewModel.blockedSenders.collectAsState()
            val openThreadId by viewModel.openThreadId.collectAsState()
            val isDefaultSms by viewModel.isDefaultSms.collectAsState()
            val hasSmsPermission by viewModel.hasSmsPermission.collectAsState()
            val pendingDeletedThreadIds by viewModel.pendingDeletedThreadIds.collectAsState()
            val pendingDeletedMessageIds by viewModel.pendingDeletedMessageIds.collectAsState()

            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(Unit) {
                viewModel.feedbackEvents.collectLatest { feedback ->
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = feedback.message,
                        actionLabel = feedback.actionLabel,
                        withDismissAction = feedback.actionLabel != null,
                        duration = if (feedback.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        feedback.onAction?.invoke()
                    }
                }
            }

            val permissionsLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.refreshEnvironmentState()
            }

            val defaultSmsRoleLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) {
                val perms = mutableListOf(
                    Manifest.permission.READ_SMS,
                    Manifest.permission.RECEIVE_SMS,
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.READ_CONTACTS
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    perms += Manifest.permission.POST_NOTIFICATIONS
                }
                permissionsLauncher.launch(perms.toTypedArray())
            }

            val exportSettingsLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) viewModel.exportSettingsBackup(uri)
            }

            val exportMessagesLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) viewModel.exportMessagesBackup(uri)
            }

            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) viewModel.importBackup(uri)
            }

            val requestDefaultSms: () -> Unit = {
                val roleIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val roleManager = getSystemService(RoleManager::class.java)
                    roleManager?.createRequestRoleIntent(RoleManager.ROLE_SMS)
                } else {
                    @Suppress("DEPRECATION")
                    Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                        putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName)
                    }
                }
                if (roleIntent != null) {
                    defaultSmsRoleLauncher.launch(roleIntent)
                } else {
                    viewModel.emit("Unable to open default SMS selector on this device")
                }
            }

            val visibleNonBlocked = remember(threads, settings.archivedThreadIds, pendingDeletedThreadIds) {
                threads.filter {
                    it.category != SmsCategory.BLOCKED &&
                        it.threadId !in settings.archivedThreadIds &&
                        it.threadId !in pendingDeletedThreadIds
                }
            }
            val archivedThreads = remember(threads, settings.archivedThreadIds, pendingDeletedThreadIds) {
                threads.filter { it.threadId in settings.archivedThreadIds && it.threadId !in pendingDeletedThreadIds }
            }
            val unreadByFilter = remember(visibleNonBlocked) {
                mapOf(
                    InboxFilter.PERSONAL to visibleNonBlocked.count { it.category == SmsCategory.PERSONAL && it.unreadCount > 0 },
                    InboxFilter.TRANSACTIONS to visibleNonBlocked.count { it.category == SmsCategory.TRANSACTIONS && it.unreadCount > 0 },
                    InboxFilter.PROMOTIONS to visibleNonBlocked.count { it.category == SmsCategory.PROMOTIONS && it.unreadCount > 0 },
                    InboxFilter.STARRED to visibleNonBlocked.count { it.isStarred && it.unreadCount > 0 },
                    InboxFilter.ALL to visibleNonBlocked.count { it.unreadCount > 0 }
                )
            }

            BackHandler(enabled = openThreadId != null || activeTab != AppTab.INBOX) {
                viewModel.navigateBack()
            }

            val use24Hour = when (settings.timeFormat) {
                TimeFormatOption.HOUR_24 -> true
                TimeFormatOption.HOUR_12 -> false
                TimeFormatOption.SYSTEM -> DateFormat.is24HourFormat(this)
            }

            PriSmsTheme(
                themeMode = settings.themeMode,
                accentTheme = settings.accentTheme,
                fontSize = settings.fontSize
            ) {
                CompositionLocalProvider(LocalUse24HourFormat provides use24Hour) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        if (openThreadId == null) {
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                ) {
                                    if (settings.swapMenuBars) {
                                        if (activeTab == AppTab.INBOX) {
                                            MessageTypeTabRow(
                                                selected = inboxFilter,
                                                unreadByFilter = unreadByFilter,
                                                onSelect = { viewModel.selectInboxFilter(it) }
                                            )
                                        }
                                    } else {
                                        ActionsTabRow(
                                            selected = activeTab,
                                            onSelect = { viewModel.selectTab(it) }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (openThreadId == null) {
                            if (settings.swapMenuBars) {
                                ActionsBottomBar(
                                    selected = activeTab,
                                    onSelect = { viewModel.selectTab(it) }
                                )
                            } else if (activeTab == AppTab.INBOX) {
                                MessageTypeBottomBar(
                                    selected = inboxFilter,
                                    unreadByFilter = unreadByFilter,
                                    onSelect = { viewModel.selectInboxFilter(it) }
                                )
                            }
                        }
                    }
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = if (openThreadId == null) padding.calculateTopPadding() else 0.dp,
                                bottom = padding.calculateBottomPadding()
                            )
                    ) {
                        val threadId = openThreadId
                        if (threadId != null) {
                            val threadMessages = remember(messages, threadId, pendingDeletedMessageIds) {
                                messages.filter { it.threadId == threadId && it.id !in pendingDeletedMessageIds }
                            }
                            ThreadScreen(
                                threadId = threadId,
                                messages = threadMessages,
                                onBack = { viewModel.closeThread() },
                                onSend = { tId, addr, body -> viewModel.sendMessage(tId, addr, body) },
                                onScheduleSend = { addr, name, body, atMs ->
                                    viewModel.scheduleSms(addr, name, body, atMs)
                                },
                                onToggleStar = { viewModel.toggleStar(it) },
                                onToggleStarMessages = { viewModel.toggleStarMessages(it) },
                                onDeleteMessage = { viewModel.deleteSms(it) },
                                onDeleteMessages = { viewModel.deleteMessages(it) },
                                onDeleteThread = { viewModel.deleteThread(it) },
                                onMoveCategory = { addr, cat -> viewModel.moveSenderCategory(addr, cat) },
                                onBlockSender = { viewModel.blockSender(it) },
                                onCreateReminder = { title, details, type, dueAt, smsId, addr ->
                                    viewModel.addReminder(title, details, type, dueAt, smsId, addr)
                                },
                                onCopyToast = { viewModel.emit(it) }
                            )
                        } else {
                            when (activeTab) {
                                AppTab.INBOX -> InboxScreen(
                                    threads = threads,
                                    archivedThreadIds = settings.archivedThreadIds,
                                    pendingDeletedThreadIds = pendingDeletedThreadIds,
                                    leftSwipeAction = settings.leftSwipeAction,
                                    rightSwipeAction = settings.rightSwipeAction,
                                    edgeTabSwipeEnabled = settings.edgeTabSwipeEnabled,
                                    edgeStripWidthDp = settings.edgeStripWidthDp,
                                    activeFilter = inboxFilter,
                                    unreadOnly = unreadOnly,
                                    searchQuery = searchQuery,
                                    isDefaultSms = isDefaultSms,
                                    hasSmsPermission = hasSmsPermission,
                                    onSelectFilter = { viewModel.selectInboxFilter(it) },
                                    onToggleUnread = { viewModel.toggleUnreadOnly() },
                                    onSearchChange = { viewModel.updateSearchQuery(it) },
                                    onOpenThread = { viewModel.openThread(it) },
                                    onNewMessage = { viewModel.openOrCreateThreadByAddress(it) },
                                    onCopyOtp = { otp -> viewModel.emit("Copied OTP $otp") },
                                    onDeleteThread = { viewModel.deleteThread(it) },
                                    onDeleteThreads = { viewModel.deleteThreads(it) },
                                    onArchiveThread = { viewModel.archiveThread(it) },
                                    onArchiveThreads = { viewModel.archiveThreads(it) },
                                    onMarkThreadsRead = { viewModel.markThreadsRead(it) },
                                    onToggleThreadStar = { viewModel.toggleThreadStar(it) },
                                    onMarkThreadRead = { viewModel.markThreadRead(it) },
                                    onMoveSenderCategory = { addr, cat -> viewModel.moveSenderCategory(addr, cat) },
                                    onRequestDefaultSms = requestDefaultSms
                                )

                                AppTab.REMINDERS -> RemindersScreen(
                                    reminders = reminders,
                                    onToggleComplete = { viewModel.toggleReminderComplete(it) },
                                    onOpenSource = { reminder ->
                                        if (!viewModel.openReminderSource(reminder)) {
                                            viewModel.emit("Original message was deleted or isn't in your inbox")
                                        }
                                    },
                                    onDelete = { viewModel.deleteReminder(it) },
                                    onRescan = { viewModel.rescanReminders() },
                                    onAddCustom = { title, details, type, dueAt ->
                                        viewModel.addReminder(title, details, type, dueAt)
                                    }
                                )

                                AppTab.SCHEDULED -> ScheduledScreen(
                                    items = scheduledSms,
                                    onScheduleNew = { addr, name, body, atMs ->
                                        viewModel.scheduleSms(addr, name, body, atMs)
                                    },
                                    onSendNow = { viewModel.sendScheduledNow(it) },
                                    onCancel = { viewModel.cancelScheduledSms(it) },
                                    onDelete = { viewModel.deleteScheduledSms(it) }
                                )

                                AppTab.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    isDefaultSms = isDefaultSms,
                                    archivedThreads = archivedThreads,
                                    blockedSenders = blockedSenders,
                                    onRequestDefaultSms = requestDefaultSms,
                                    onSelectTheme = { viewModel.setThemeMode(it) },
                                    onSelectAccent = { viewModel.setAccentTheme(it) },
                                    onSelectFontSize = { viewModel.setFontSize(it) },
                                    onSelectTimeFormat = { viewModel.setTimeFormat(it) },
                                    onSelectLaunchFolder = { viewModel.setLaunchFolder(it) },
                                    onUpdateSignature = { enabled, text -> viewModel.setSignature(enabled, text) },
                                    onUpdateQuickReplyPills = { viewModel.setQuickReplyPills(it) },
                                    onUpdateNotificationPrefs = { viewModel.setNotificationPreferences(it) },
                                    onToggleSwapMenuBars = { viewModel.setSwapMenuBars(it) },
                                    onSelectLeftSwipe = { viewModel.setLeftSwipeAction(it) },
                                    onSelectRightSwipe = { viewModel.setRightSwipeAction(it) },
                                    onToggleEdgeTabSwipe = { viewModel.setEdgeTabSwipeEnabled(it) },
                                    onSelectEdgeStripWidth = { viewModel.setEdgeStripWidthDp(it) },
                                    onOpenArchivedThread = { viewModel.openThread(it) },
                                    onUnarchiveThread = { viewModel.unarchiveThread(it) },
                                    onUpdateAutoClean = { viewModel.updateAutoCleanRules(it) },
                                    onRunCleanupNow = { viewModel.runCleanupNow() },
                                    onToggleAutoReminders = { viewModel.setAutoCreateReminders(it) },
                                    onBlockSender = { viewModel.blockSender(it) },
                                    onUnblockSender = { viewModel.unblockSender(it) },
                                    onExportSettingsBackup = {
                                        val stamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                                        exportSettingsLauncher.launch("prisms-settings-$stamp.json")
                                    },
                                    onExportMessagesBackup = {
                                        val stamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                                        exportMessagesLauncher.launch("prisms-messages-$stamp.json")
                                    },
                                    onImportBackup = {
                                        importLauncher.launch(arrayOf("application/json", "*/*"))
                                    }
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshEnvironmentState()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        if (intent == null) return
        val threadId = intent.getLongExtra(NotificationHelper.EXTRA_THREAD_ID, -1L)
        if (threadId > 0) {
            viewModel.openThread(threadId)
            return
        }
        val scheme = intent.data?.scheme
        if (scheme in setOf("sms", "smsto", "mms", "mmsto")) {
            val addr = intent.data?.schemeSpecificPart?.substringBefore('?').orEmpty()
            if (addr.isNotBlank()) {
                viewModel.openOrCreateThreadByAddress(addr)
            }
        }
    }
}

@Composable
private fun ActionsTabRow(selected: AppTab, onSelect: (AppTab) -> Unit) {
    TabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
    ) {
        AppTab.entries.forEach { tab ->
            val icon = when (tab) {
                AppTab.INBOX -> Icons.Default.Inbox
                AppTab.REMINDERS -> Icons.Default.Alarm
                AppTab.SCHEDULED -> Icons.AutoMirrored.Filled.ScheduleSend
                AppTab.SETTINGS -> Icons.Default.Settings
            }
            Tab(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = tab.label, modifier = Modifier.size(18.dp)) },
                text = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected == tab) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            )
        }
    }
}

@Composable
private fun ActionsBottomBar(selected: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
        AppTab.entries.forEach { tab ->
            val icon = when (tab) {
                AppTab.INBOX -> Icons.Default.Inbox
                AppTab.REMINDERS -> Icons.Default.Alarm
                AppTab.SCHEDULED -> Icons.AutoMirrored.Filled.ScheduleSend
                AppTab.SETTINGS -> Icons.Default.Settings
            }
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = tab.label) },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            )
        }
    }
}

@Composable
private fun MessageTypeTabRow(
    selected: InboxFilter,
    unreadByFilter: Map<InboxFilter, Int>,
    onSelect: (InboxFilter) -> Unit
) {
    TabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
    ) {
        InboxFilter.entries.forEach { filter ->
            val isSelected = selected == filter
            val count = unreadByFilter[filter] ?: 0
            val label = messageTypeShortLabel(filter)
            Tab(
                selected = isSelected,
                onClick = { onSelect(filter) },
                text = {
                    if (count > 0) {
                        BadgedBox(badge = { Badge { Text("$count") } }) {
                            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    } else {
                        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            )
        }
    }
}

@Composable
private fun MessageTypeBottomBar(
    selected: InboxFilter,
    unreadByFilter: Map<InboxFilter, Int>,
    onSelect: (InboxFilter) -> Unit
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
        InboxFilter.entries.forEach { filter ->
            val isSelected = selected == filter
            val count = unreadByFilter[filter] ?: 0
            val icon = when (filter) {
                InboxFilter.PERSONAL -> Icons.Default.Person
                InboxFilter.TRANSACTIONS -> Icons.AutoMirrored.Filled.ReceiptLong
                InboxFilter.PROMOTIONS -> Icons.Default.LocalOffer
                InboxFilter.STARRED -> if (isSelected) Icons.Default.Star else Icons.Outlined.StarOutline
                InboxFilter.ALL -> Icons.Default.AllInbox
            }
            val shortLabel = messageTypeShortLabel(filter)
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(filter) },
                icon = {
                    if (count > 0) {
                        BadgedBox(badge = { Badge { Text("$count") } }) {
                            Icon(icon, contentDescription = filter.label)
                        }
                    } else {
                        Icon(icon, contentDescription = filter.label)
                    }
                },
                label = { Text(shortLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            )
        }
    }
}

private fun messageTypeShortLabel(filter: InboxFilter): String = when (filter) {
    InboxFilter.PERSONAL -> "Personal"
    InboxFilter.TRANSACTIONS -> "Txns"
    InboxFilter.PROMOTIONS -> "Promos"
    InboxFilter.STARRED -> "Starred"
    InboxFilter.ALL -> "All"
}
