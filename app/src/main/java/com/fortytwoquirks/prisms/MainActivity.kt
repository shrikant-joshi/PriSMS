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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AllInbox
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.TextButton
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.domain.TimeFormatOption
import com.fortytwoquirks.prisms.notifications.NotificationHelper
import com.fortytwoquirks.prisms.ui.AppTab
import com.fortytwoquirks.prisms.ui.InboxFilter
import com.fortytwoquirks.prisms.ui.MainViewModel
import com.fortytwoquirks.prisms.ui.components.LocalUse24HourFormat
import com.fortytwoquirks.prisms.ui.screens.AboutScreen
import com.fortytwoquirks.prisms.ui.screens.ArchivedScreen
import com.fortytwoquirks.prisms.ui.screens.BlockedScreen
import com.fortytwoquirks.prisms.ui.screens.ComposeScreen
import com.fortytwoquirks.prisms.ui.screens.InboxScreen
import com.fortytwoquirks.prisms.ui.screens.QuickRepliesScreen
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
            val isInitialLoad by viewModel.isInitialLoad.collectAsState()
            val messages by viewModel.messages.collectAsState()
            val reminders by viewModel.reminders.collectAsState()
            val scheduledSms by viewModel.scheduledSms.collectAsState()
            val blockedSenders by viewModel.blockedSenders.collectAsState()
            val openThreadId by viewModel.openThreadId.collectAsState()
            val openThreadAddress by viewModel.openThreadAddress.collectAsState()
            val openThreadDisplayName by viewModel.openThreadDisplayName.collectAsState()
            val threadInitialDraft by viewModel.threadInitialDraft.collectAsState()
            val isComposing by viewModel.isComposing.collectAsState()
            val composeInitialAddress by viewModel.composeInitialAddress.collectAsState()
            val composeInitialDraft by viewModel.composeInitialDraft.collectAsState()
            val contactSuggestions by viewModel.contactSuggestions.collectAsState()
            val availableSims by viewModel.availableSims.collectAsState()
            val defaultSmsSubId by viewModel.defaultSmsSubId.collectAsState()
            val highlightedSmsId by viewModel.highlightedSmsId.collectAsState()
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
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.READ_PHONE_STATE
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

            BackHandler(enabled = openThreadId != null || isComposing || activeTab != AppTab.INBOX) {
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
                var confirmMarkAllRead by remember { mutableStateOf(false) }
                val unreadTotal = remember(visibleNonBlocked) { visibleNonBlocked.count { it.unreadCount > 0 } }
                val isSubScreen = activeTab in setOf(
                    AppTab.SETTINGS,
                    AppTab.QUICK_REPLIES,
                    AppTab.ARCHIVED,
                    AppTab.BLOCKED,
                    AppTab.ABOUT
                )
                val isFullScreenOverlay = openThreadId != null || isComposing
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        if (!isFullScreenOverlay) {
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                ) {
                                    when {
                                        isSubScreen -> SubScreenHeader(
                                            title = when (activeTab) {
                                                AppTab.SETTINGS -> "Settings"
                                                AppTab.QUICK_REPLIES -> "Quick Replies"
                                                AppTab.ARCHIVED -> "Archived"
                                                AppTab.BLOCKED -> "Blocked Senders"
                                                AppTab.ABOUT -> "About PriSMS"
                                                else -> activeTab.label
                                            },
                                            onBack = { viewModel.navigateBack() }
                                        )
                                        settings.swapMenuBars -> {
                                            if (activeTab == AppTab.INBOX) {
                                                MessageTypePillsBar(
                                                    selected = inboxFilter,
                                                    unreadByFilter = unreadByFilter,
                                                    onSelect = { viewModel.selectInboxFilter(it) },
                                                    isBottomBar = false
                                                )
                                            }
                                        }
                                        else -> ActionsTabRow(
                                            selected = activeTab,
                                            unreadOnly = unreadOnly,
                                            onSelect = { viewModel.selectTab(it) },
                                            onToggleUnread = { viewModel.toggleUnreadOnly() },
                                            onMarkAllRead = {
                                                if (unreadTotal > 0) confirmMarkAllRead = true
                                                else viewModel.emit("All messages are already read")
                                            },
                                            onRefresh = { viewModel.refreshMessages() },
                                            onOpenArchived = { viewModel.selectTab(AppTab.ARCHIVED) },
                                            onOpenBlocked = { viewModel.selectTab(AppTab.BLOCKED) },
                                            onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!isFullScreenOverlay && !isSubScreen) {
                            if (settings.swapMenuBars) {
                                ActionsBottomBar(
                                    selected = activeTab,
                                    unreadOnly = unreadOnly,
                                    onSelect = { viewModel.selectTab(it) },
                                    onToggleUnread = { viewModel.toggleUnreadOnly() },
                                    onMarkAllRead = {
                                        if (unreadTotal > 0) confirmMarkAllRead = true
                                        else viewModel.emit("All messages are already read")
                                    },
                                    onRefresh = { viewModel.refreshMessages() },
                                    onOpenArchived = { viewModel.selectTab(AppTab.ARCHIVED) },
                                    onOpenBlocked = { viewModel.selectTab(AppTab.BLOCKED) },
                                    onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) }
                                )
                            } else if (activeTab == AppTab.INBOX) {
                                MessageTypePillsBar(
                                    selected = inboxFilter,
                                    unreadByFilter = unreadByFilter,
                                    onSelect = { viewModel.selectInboxFilter(it) },
                                    isBottomBar = true
                                )
                            }
                        }
                    }
                ) { padding ->
                    val appliedPadding = if (!isFullScreenOverlay) {
                        PaddingValues(
                            top = padding.calculateTopPadding(),
                            bottom = padding.calculateBottomPadding()
                        )
                    } else {
                        PaddingValues(0.dp)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(appliedPadding)
                            .consumeWindowInsets(appliedPadding)
                    ) {
                        val threadId = openThreadId
                        if (threadId != null) {
                            val threadMessages = remember(messages, threadId, pendingDeletedMessageIds) {
                                messages.filter { it.threadId == threadId && it.id !in pendingDeletedMessageIds }
                            }
                            ThreadScreen(
                                threadId = threadId,
                                messages = threadMessages,
                                fallbackAddress = openThreadAddress,
                                fallbackDisplayName = openThreadDisplayName,
                                initialDraft = threadInitialDraft,
                                onInitialDraftConsumed = { viewModel.clearThreadInitialDraft() },
                                quickReplies = if (settings.notificationPrefs.actionQuickReplyPills) {
                                    settings.quickReplyPills
                                } else {
                                    emptyList()
                                },
                                onManageQuickReplies = { viewModel.openQuickRepliesFromThread() },
                                availableSims = availableSims,
                                defaultSmsSubId = defaultSmsSubId,
                                highlightedSmsId = highlightedSmsId,
                                onHighlightConsumed = { viewModel.clearHighlightedSms() },
                                onBack = { viewModel.closeThread() },
                                onSend = { tId, addr, body, subId -> viewModel.sendMessage(tId, addr, body, subId) },
                                onRetryFailedMessage = { viewModel.retryFailedSms(it) },
                                onScheduleSend = { addr, name, body, atMs ->
                                    viewModel.scheduleSms(addr, name, body, atMs)
                                },
                                onToggleStar = { viewModel.toggleStar(it) },
                                onToggleStarMessages = { viewModel.toggleStarMessages(it) },
                                onDeleteMessage = { viewModel.deleteSms(it) },
                                onDeleteMessages = { viewModel.deleteMessages(it) },
                                onDeleteThread = { viewModel.deleteThread(it) },
                                onMarkUnread = { viewModel.markThreadUnread(it, closeIfOpen = true) },
                                onMoveCategory = { addr, cat -> viewModel.moveSenderCategory(addr, cat) },
                                onBlockSender = { viewModel.blockSender(it) },
                                onCreateReminder = { title, details, type, dueAt, smsId, addr ->
                                    viewModel.addReminder(title, details, type, dueAt, smsId, addr)
                                },
                                onCopyToast = { viewModel.emit(it) }
                            )
                        } else if (isComposing) {
                            ComposeScreen(
                                threads = threads,
                                contactSuggestions = contactSuggestions,
                                signatureEnabled = settings.signatureEnabled,
                                signatureText = settings.signatureText,
                                availableSims = availableSims,
                                defaultSmsSubId = defaultSmsSubId,
                                initialAddress = composeInitialAddress,
                                initialDraft = composeInitialDraft,
                                onSearchContacts = { viewModel.searchContacts(it) },
                                onOpenExistingThread = { id, draft ->
                                    viewModel.openExistingThreadFromCompose(id, draft)
                                },
                                onSendNew = { addr, name, body, subId ->
                                    viewModel.sendFromCompose(addr, name, body, subId)
                                },
                                onScheduleNew = { addr, name, body, atMs ->
                                    viewModel.scheduleSms(addr, name, body, atMs)
                                    viewModel.closeCompose()
                                },
                                onBack = { viewModel.closeCompose() }
                            )
                        } else {
                            when (activeTab) {
                                AppTab.INBOX -> InboxScreen(
                                    threads = threads,
                                    isLoading = isInitialLoad,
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
                                    onNewMessage = { viewModel.startCompose() },
                                    onCopyOtp = { otp -> viewModel.emit("Copied OTP $otp") },
                                    onDeleteThread = { viewModel.deleteThread(it) },
                                    onDeleteThreads = { viewModel.deleteThreads(it) },
                                    onArchiveThread = { viewModel.archiveThread(it) },
                                    onArchiveThreads = { viewModel.archiveThreads(it) },
                                    onMarkThreadsRead = { viewModel.markThreadsRead(it) },
                                    onToggleThreadStar = { viewModel.toggleThreadStar(it) },
                                    onMarkThreadRead = { viewModel.markThreadRead(it) },
                                    onMoveSenderCategory = { addr, cat -> viewModel.moveSenderCategory(addr, cat) },
                                    onMoveSendersCategory = { addrs, cat -> viewModel.moveSendersCategory(addrs, cat) },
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
                                    archivedCount = archivedThreads.size,
                                    blockedCount = blockedSenders.size,
                                    onRequestDefaultSms = requestDefaultSms,
                                    onSelectTheme = { viewModel.setThemeMode(it) },
                                    onSelectAccent = { viewModel.setAccentTheme(it) },
                                    onSelectFontSize = { viewModel.setFontSize(it) },
                                    onSelectTimeFormat = { viewModel.setTimeFormat(it) },
                                    onSelectLaunchFolder = { viewModel.setLaunchFolder(it) },
                                    onUpdateSignature = { enabled, text -> viewModel.setSignature(enabled, text) },
                                    onOpenQuickReplies = { viewModel.selectTab(AppTab.QUICK_REPLIES) },
                                    onUpdateNotificationPrefs = { viewModel.setNotificationPreferences(it) },
                                    onToggleSwapMenuBars = { viewModel.setSwapMenuBars(it) },
                                    onSelectLeftSwipe = { viewModel.setLeftSwipeAction(it) },
                                    onSelectRightSwipe = { viewModel.setRightSwipeAction(it) },
                                    onToggleEdgeTabSwipe = { viewModel.setEdgeTabSwipeEnabled(it) },
                                    onSelectEdgeStripWidth = { viewModel.setEdgeStripWidthDp(it) },
                                    onOpenArchived = { viewModel.selectTab(AppTab.ARCHIVED) },
                                    onUpdateAutoClean = { viewModel.updateAutoCleanRules(it) },
                                    onRunCleanupNow = { viewModel.runCleanupNow() },
                                    onToggleAutoReminders = { viewModel.setAutoCreateReminders(it) },
                                    onOpenBlocked = { viewModel.selectTab(AppTab.BLOCKED) },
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
                                    },
                                    onOpenAbout = { viewModel.selectTab(AppTab.ABOUT) },
                                    onFeedback = { viewModel.emit(it) }
                                )

                                AppTab.QUICK_REPLIES -> QuickRepliesScreen(
                                    enabled = settings.notificationPrefs.actionQuickReplyPills,
                                    replies = settings.quickReplyPills,
                                    onToggleEnabled = { enabled ->
                                        viewModel.setNotificationPreferences(
                                            settings.notificationPrefs.copy(actionQuickReplyPills = enabled)
                                        )
                                    },
                                    onUpdateReplies = { viewModel.setQuickReplyPills(it) },
                                    onFeedback = { viewModel.emit(it) }
                                )

                                AppTab.ARCHIVED -> ArchivedScreen(
                                    archivedThreads = archivedThreads,
                                    onOpenThread = { viewModel.openThread(it) },
                                    onUnarchiveThread = { viewModel.unarchiveThread(it) }
                                )

                                AppTab.BLOCKED -> BlockedScreen(
                                    blockedSenders = blockedSenders,
                                    onBlockSender = { viewModel.blockSender(it) },
                                    onUnblockSender = { viewModel.unblockSender(it) }
                                )

                                AppTab.ABOUT -> AboutScreen()
                            }
                        }
                    }
                }
                if (confirmMarkAllRead) {
                    AlertDialog(
                        onDismissRequest = { confirmMarkAllRead = false },
                        title = { Text("Mark all as read?") },
                        text = { Text("Mark all $unreadTotal unread conversation(s) as read?") },
                        confirmButton = {
                            Button(onClick = {
                                confirmMarkAllRead = false
                                viewModel.markAllAsRead()
                            }) { Text("Mark All Read") }
                        },
                        dismissButton = {
                            TextButton(onClick = { confirmMarkAllRead = false }) { Text("Cancel") }
                        }
                    )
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
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        if (intent == null) return
        val notifId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, -1)
        if (notifId != -1) {
            runCatching {
                androidx.core.app.NotificationManagerCompat.from(this).cancel(notifId)
            }
        }
        val threadId = intent.getLongExtra(NotificationHelper.EXTRA_THREAD_ID, -1L)
        val smsId = intent.getLongExtra(NotificationHelper.EXTRA_SMS_ID, -1L)
        val address = intent.getStringExtra(NotificationHelper.EXTRA_ADDRESS).orEmpty()
        if (threadId > 0 || smsId > 0) {
            viewModel.openThreadFromNotification(threadId, smsId, address)
            return
        }
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_UNREAD, false)) {
            viewModel.openUnreadInbox()
            return
        }
        if (intent.getStringExtra(NotificationHelper.EXTRA_OPEN_TAB) == "REMINDERS") {
            viewModel.selectTab(AppTab.REMINDERS)
            return
        }
        val scheme = intent.data?.scheme?.lowercase()
        if (scheme in setOf("sms", "smsto", "mms", "mmsto")) {
            val ssp = intent.data?.schemeSpecificPart.orEmpty()
            val addr = ssp.substringBefore('?').trim()
            val query = ssp.substringAfter('?', "")
            val bodyFromUri = query.split('&')
                .mapNotNull { part ->
                    val eq = part.indexOf('=')
                    if (eq <= 0) null
                    else {
                        val k = part.substring(0, eq).lowercase()
                        val v = android.net.Uri.decode(part.substring(eq + 1))
                        if (k == "body") v else null
                    }
                }.firstOrNull()
            val bodyExtra = intent.getStringExtra("sms_body")
                ?: intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: bodyFromUri
                ?: ""
            if (addr.isNotBlank() || bodyExtra.isNotBlank()) {
                viewModel.openOrCreateThreadByAddress(addr, bodyExtra)
            }
        }
    }
}

private val primaryTabs = listOf(AppTab.INBOX, AppTab.REMINDERS, AppTab.SCHEDULED)

@Composable
private fun SubScreenHeader(title: String, onBack: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ActionsTabRow(
    selected: AppTab,
    unreadOnly: Boolean,
    onSelect: (AppTab) -> Unit,
    onToggleUnread: () -> Unit,
    onMarkAllRead: () -> Unit,
    onRefresh: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val selectedIdx = primaryTabs.indexOf(selected).coerceAtLeast(0)

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabRow(
                selectedTabIndex = selectedIdx,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                divider = {},
                modifier = Modifier.weight(1f)
            ) {
                primaryTabs.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.INBOX -> Icons.Default.Inbox
                        AppTab.REMINDERS -> Icons.Default.Alarm
                        AppTab.SCHEDULED -> Icons.AutoMirrored.Filled.ScheduleSend
                        else -> Icons.Default.Inbox
                    }
                    Tab(
                        selected = selected == tab,
                        onClick = { onSelect(tab) },
                        icon = { Icon(icon, contentDescription = tab.label, modifier = Modifier.size(19.dp)) },
                        text = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected == tab) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    )
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
                OverflowSettingsMenu(
                    expanded = menuExpanded,
                    unreadOnly = unreadOnly,
                    onDismiss = { menuExpanded = false },
                    onToggleUnread = {
                        menuExpanded = false
                        onToggleUnread()
                    },
                    onMarkAllRead = {
                        menuExpanded = false
                        onMarkAllRead()
                    },
                    onRefresh = {
                        menuExpanded = false
                        onRefresh()
                    },
                    onOpenArchived = {
                        menuExpanded = false
                        onOpenArchived()
                    },
                    onOpenBlocked = {
                        menuExpanded = false
                        onOpenBlocked()
                    },
                    onOpenSettings = {
                        menuExpanded = false
                        onOpenSettings()
                    }
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ActionsBottomBar(
    selected: AppTab,
    unreadOnly: Boolean,
    onSelect: (AppTab) -> Unit,
    onToggleUnread: () -> Unit,
    onMarkAllRead: () -> Unit,
    onRefresh: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
        primaryTabs.forEach { tab ->
            val icon = when (tab) {
                AppTab.INBOX -> Icons.Default.Inbox
                AppTab.REMINDERS -> Icons.Default.Alarm
                AppTab.SCHEDULED -> Icons.AutoMirrored.Filled.ScheduleSend
                else -> Icons.Default.Inbox
            }
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = tab.label) },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            )
        }
        NavigationBarItem(
            selected = false,
            onClick = { menuExpanded = true },
            icon = {
                Box {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                    OverflowSettingsMenu(
                        expanded = menuExpanded,
                        unreadOnly = unreadOnly,
                        onDismiss = { menuExpanded = false },
                        onToggleUnread = {
                            menuExpanded = false
                            onToggleUnread()
                        },
                        onMarkAllRead = {
                            menuExpanded = false
                            onMarkAllRead()
                        },
                        onRefresh = {
                            menuExpanded = false
                            onRefresh()
                        },
                        onOpenArchived = {
                            menuExpanded = false
                            onOpenArchived()
                        },
                        onOpenBlocked = {
                            menuExpanded = false
                            onOpenBlocked()
                        },
                        onOpenSettings = {
                            menuExpanded = false
                            onOpenSettings()
                        }
                    )
                }
            },
            label = { Text("More", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
        )
    }
}

@Composable
private fun OverflowSettingsMenu(
    expanded: Boolean,
    unreadOnly: Boolean,
    onDismiss: () -> Unit,
    onToggleUnread: () -> Unit,
    onMarkAllRead: () -> Unit,
    onRefresh: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenSettings: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Unread only") },
            leadingIcon = { Icon(Icons.Default.MarkEmailUnread, contentDescription = null) },
            trailingIcon = {
                Checkbox(
                    checked = unreadOnly,
                    onCheckedChange = { onToggleUnread() },
                    modifier = Modifier.size(20.dp)
                )
            },
            onClick = onToggleUnread
        )
        DropdownMenuItem(
            text = { Text("Mark All As Read") },
            leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
            onClick = onMarkAllRead
        )
        DropdownMenuItem(
            text = { Text("Refresh Messages") },
            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
            onClick = onRefresh
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        DropdownMenuItem(
            text = { Text("Archived") },
            leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null) },
            onClick = onOpenArchived
        )
        DropdownMenuItem(
            text = { Text("Blocked") },
            leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
            onClick = onOpenBlocked
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        DropdownMenuItem(
            text = { Text("Settings") },
            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
            onClick = onOpenSettings
        )
    }
}

@Composable
private fun MessageTypePillsBar(
    selected: InboxFilter,
    unreadByFilter: Map<InboxFilter, Int>,
    onSelect: (InboxFilter) -> Unit,
    isBottomBar: Boolean
) {
    val listState = rememberLazyListState()

    LaunchedEffect(selected) {
        listState.animateScrollToItem(index = selected.ordinal)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isBottomBar) Modifier.navigationBarsPadding() else Modifier)
        ) {
            if (isBottomBar) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(InboxFilter.entries, key = { _, f -> f.name }) { _, filter ->
                    val isSelected = selected == filter
                    val count = unreadByFilter[filter] ?: 0
                    val icon = when (filter) {
                        InboxFilter.PERSONAL -> Icons.Default.Person
                        InboxFilter.TRANSACTIONS -> Icons.AutoMirrored.Filled.ReceiptLong
                        InboxFilter.PROMOTIONS -> Icons.Default.LocalOffer
                        InboxFilter.STARRED -> if (isSelected) Icons.Default.Star else Icons.Outlined.StarOutline
                        InboxFilter.ALL -> Icons.Default.AllInbox
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (isSelected) null
                        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelect(filter) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            if (count > 0) {
                                Spacer(Modifier.width(7.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                                            else MaterialTheme.colorScheme.primary
                                        )
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (!isBottomBar) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
