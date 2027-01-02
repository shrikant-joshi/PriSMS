package com.fortytwoquirks.prisms.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fortytwoquirks.prisms.data.BackupManager
import com.fortytwoquirks.prisms.data.ContactSuggestion
import com.fortytwoquirks.prisms.data.SmsRepository
import com.fortytwoquirks.prisms.data.local.AppSettings
import com.fortytwoquirks.prisms.data.local.ReminderEntity
import com.fortytwoquirks.prisms.data.local.ScheduledSmsEntity
import com.fortytwoquirks.prisms.data.local.ScheduledSmsStatus
import com.fortytwoquirks.prisms.data.local.SenderRuleEntity
import com.fortytwoquirks.prisms.domain.AccentTheme
import com.fortytwoquirks.prisms.domain.AutoCleanRules
import com.fortytwoquirks.prisms.domain.FontSizeOption
import com.fortytwoquirks.prisms.domain.LaunchFolder
import com.fortytwoquirks.prisms.domain.NotificationPreferences
import com.fortytwoquirks.prisms.domain.ReminderType
import com.fortytwoquirks.prisms.domain.SignatureFormatter
import com.fortytwoquirks.prisms.domain.SimSlotInfo
import com.fortytwoquirks.prisms.domain.SmsAddressHelper
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.domain.SmsMessageModel
import com.fortytwoquirks.prisms.domain.SmsThreadSummary
import com.fortytwoquirks.prisms.domain.SwipeAction
import com.fortytwoquirks.prisms.domain.ThemeMode
import com.fortytwoquirks.prisms.domain.TimeFormatOption
import com.fortytwoquirks.prisms.notifications.NotificationHelper
import com.fortytwoquirks.prisms.worker.UnreadNudgeWorker
import com.fortytwoquirks.prisms.worker.AlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class AppTab(val label: String) {
    INBOX("Inbox"),
    REMINDERS("Reminders"),
    SCHEDULED("Scheduled"),
    SETTINGS("Settings"),
    QUICK_REPLIES("Quick Replies"),
    ARCHIVED("Archived"),
    BLOCKED("Blocked"),
    ABOUT("About")
}

enum class InboxFilter(val label: String) {
    PERSONAL("Personal"),
    TRANSACTIONS("Transactions"),
    PROMOTIONS("Promotions"),
    STARRED("Starred"),
    ALL("All")
}

data class UiFeedback(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

class MainViewModel(
    private val appContext: Context,
    private val repository: SmsRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    private companion object {
        const val UNDO_WINDOW_MS = 6_000L
    }

    val settings: StateFlow<AppSettings> = repository.settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val messages: StateFlow<List<SmsMessageModel>> = repository.messagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val threads: StateFlow<List<SmsThreadSummary>> = repository.threadsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = repository.remindersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scheduledSms: StateFlow<List<ScheduledSmsEntity>> = repository.scheduledSmsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedSenders: StateFlow<List<SenderRuleEntity>> = repository.blockedSendersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeTab = MutableStateFlow(AppTab.INBOX)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _inboxFilter = MutableStateFlow(InboxFilter.PERSONAL)
    val inboxFilter: StateFlow<InboxFilter> = _inboxFilter.asStateFlow()

    private val _unreadOnly = MutableStateFlow(false)
    val unreadOnly: StateFlow<Boolean> = _unreadOnly.asStateFlow()

    private val _starredOnly = MutableStateFlow(false)
    val starredOnly: StateFlow<Boolean> = _starredOnly.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _openThreadId = MutableStateFlow<Long?>(null)
    val openThreadId: StateFlow<Long?> = _openThreadId.asStateFlow()

    private val _openThreadAddress = MutableStateFlow("")
    val openThreadAddress: StateFlow<String> = _openThreadAddress.asStateFlow()

    private val _openThreadDisplayName = MutableStateFlow<String?>(null)
    val openThreadDisplayName: StateFlow<String?> = _openThreadDisplayName.asStateFlow()

    private val _threadInitialDraft = MutableStateFlow("")
    val threadInitialDraft: StateFlow<String> = _threadInitialDraft.asStateFlow()

    private val _isComposing = MutableStateFlow(false)
    val isComposing: StateFlow<Boolean> = _isComposing.asStateFlow()

    private val _composeInitialAddress = MutableStateFlow("")
    val composeInitialAddress: StateFlow<String> = _composeInitialAddress.asStateFlow()

    private val _composeInitialDraft = MutableStateFlow("")
    val composeInitialDraft: StateFlow<String> = _composeInitialDraft.asStateFlow()

    private val _contactSuggestions = MutableStateFlow<List<ContactSuggestion>>(emptyList())
    val contactSuggestions: StateFlow<List<ContactSuggestion>> = _contactSuggestions.asStateFlow()

    private val _availableSims = MutableStateFlow(repository.provider.getActiveSimSlots())
    val availableSims: StateFlow<List<SimSlotInfo>> = _availableSims.asStateFlow()

    private val _defaultSmsSubId = MutableStateFlow(repository.provider.getDefaultSmsSubscriptionId())
    val defaultSmsSubId: StateFlow<Int?> = _defaultSmsSubId.asStateFlow()

    private val _highlightedSmsId = MutableStateFlow<Long?>(null)
    val highlightedSmsId: StateFlow<Long?> = _highlightedSmsId.asStateFlow()

    private val _isDefaultSms = MutableStateFlow(repository.provider.isDefaultSmsApp())
    val isDefaultSms: StateFlow<Boolean> = _isDefaultSms.asStateFlow()

    private val _hasSmsPermission = MutableStateFlow(repository.provider.hasReadSmsPermission())
    val hasSmsPermission: StateFlow<Boolean> = _hasSmsPermission.asStateFlow()

    // Delayed-delete queues so Undo restores messages/conversations with zero Telephony loss
    private val _pendingDeletedThreadIds = MutableStateFlow<Set<Long>>(emptySet())
    val pendingDeletedThreadIds: StateFlow<Set<Long>> = _pendingDeletedThreadIds.asStateFlow()
    private val pendingThreadDeleteJobs = mutableMapOf<Long, Job>()

    private val _pendingDeletedMessageIds = MutableStateFlow<Set<Long>>(emptySet())
    val pendingDeletedMessageIds: StateFlow<Set<Long>> = _pendingDeletedMessageIds.asStateFlow()
    private val pendingMessageDeleteJobs = mutableMapOf<Long, Job>()

    private val _feedbackEvents = MutableSharedFlow<UiFeedback>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<UiFeedback> = _feedbackEvents.asSharedFlow()

    private val _isInitialLoad = MutableStateFlow(true)
    val isInitialLoad: StateFlow<Boolean> = _isInitialLoad.asStateFlow()

    private var launchFolderApplied = false

    init {
        viewModelScope.launch {
            repository.purgeDemoDataIfLivePermissionGranted()
            repository.loadDemoMessagesIfEmpty()
            val initialThreads = withTimeoutOrNull(5_000L) {
                repository.threadsFlow.first()
            }.orEmpty()
            _isInitialLoad.value = false
            applyLaunchFolderOnce(initialThreads)
        }
    }

    private suspend fun applyLaunchFolderOnce(initialThreads: List<SmsThreadSummary>) {
        if (launchFolderApplied) return
        launchFolderApplied = true
        val snapshot = repository.settingsStore.getSnapshot()
        val target = when (snapshot.launchFolder) {
            LaunchFolder.PERSONAL -> InboxFilter.PERSONAL
            LaunchFolder.TRANSACTIONS -> InboxFilter.TRANSACTIONS
            LaunchFolder.PROMOTIONS -> InboxFilter.PROMOTIONS
            LaunchFolder.LAST_RECEIVED -> {
                val latestCategory = initialThreads
                    .filter { it.category != SmsCategory.BLOCKED && it.threadId !in snapshot.archivedThreadIds }
                    .maxByOrNull { it.latestTimestamp }
                    ?.category
                when (latestCategory) {
                    SmsCategory.TRANSACTIONS -> InboxFilter.TRANSACTIONS
                    SmsCategory.PROMOTIONS -> InboxFilter.PROMOTIONS
                    else -> InboxFilter.PERSONAL
                }
            }
        }
        _inboxFilter.value = target
    }

    override fun onCleared() {
        super.onCleared()
        // Commit any un-undone deletes cleanly when the app process finishes
        val threadsToCommit = _pendingDeletedThreadIds.value.toList()
        val messagesToCommit = _pendingDeletedMessageIds.value.toList()
        pendingThreadDeleteJobs.values.forEach { it.cancel() }
        pendingMessageDeleteJobs.values.forEach { it.cancel() }
        if (threadsToCommit.isNotEmpty() || messagesToCommit.isNotEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                threadsToCommit.forEach { repository.deleteThread(it) }
                messagesToCommit.forEach { repository.deleteSms(it) }
            }
        }
    }

    fun refreshEnvironmentState() {
        _isDefaultSms.value = repository.provider.isDefaultSmsApp()
        _hasSmsPermission.value = repository.provider.hasReadSmsPermission()
        _availableSims.value = repository.provider.getActiveSimSlots()
        _defaultSmsSubId.value = repository.provider.getDefaultSmsSubscriptionId()
        repository.triggerRefresh()
        viewModelScope.launch {
            repository.syncAutoRemindersFromCurrentMessages()
        }
    }

    private val tabHistory = ArrayDeque<AppTab>()

    fun selectTab(tab: AppTab) {
        val current = _activeTab.value
        if (current == tab) return
        if (tab == AppTab.INBOX) {
            tabHistory.clear()
        } else {
            tabHistory.remove(tab)
            tabHistory.addLast(current)
        }
        _activeTab.value = tab
    }

    fun navigateBack(): Boolean {
        if (_openThreadId.value != null) {
            closeThread()
            return true
        }
        if (_isComposing.value) {
            closeCompose()
            return true
        }
        if (tabHistory.isNotEmpty()) {
            _activeTab.value = tabHistory.removeLast()
            return true
        }
        if (_activeTab.value != AppTab.INBOX) {
            _activeTab.value = AppTab.INBOX
            return true
        }
        return false
    }

    fun selectInboxFilter(filter: InboxFilter) {
        _inboxFilter.value = filter
    }

    fun toggleUnreadOnly() {
        _unreadOnly.value = !_unreadOnly.value
    }

    fun toggleStarredOnly() {
        _starredOnly.value = !_starredOnly.value
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openThread(
        threadId: Long,
        highlightSmsId: Long? = null,
        fallbackAddress: String = "",
        fallbackDisplayName: String? = null,
        initialDraft: String = ""
    ) {
        val existingSummary = threads.value.firstOrNull { it.threadId == threadId }
        _openThreadAddress.value = fallbackAddress.ifBlank { existingSummary?.address.orEmpty() }
        _openThreadDisplayName.value = fallbackDisplayName ?: existingSummary?.displayName
        _threadInitialDraft.value = initialDraft
        _highlightedSmsId.value = highlightSmsId
        _isComposing.value = false
        _openThreadId.value = threadId
        NotificationHelper.cancelSmsNotificationsForThread(appContext, threadId)
        viewModelScope.launch {
            repository.markThreadRead(threadId)
            UnreadNudgeWorker.syncActiveNotification(
                context = appContext,
                repo = repository,
                excludingThreadIds = setOf(threadId)
            )
        }
    }

    fun clearHighlightedSms() {
        _highlightedSmsId.value = null
    }

    fun clearThreadInitialDraft() {
        _threadInitialDraft.value = ""
    }

    fun startCompose(initialAddress: String = "", initialDraft: String = "") {
        _openThreadId.value = null
        _highlightedSmsId.value = null
        _composeInitialAddress.value = initialAddress
        _composeInitialDraft.value = initialDraft
        _isComposing.value = true
        searchContacts(initialAddress)
    }

    fun closeCompose() {
        _isComposing.value = false
        _composeInitialAddress.value = ""
        _composeInitialDraft.value = ""
    }

    private var contactSearchJob: Job? = null

    fun searchContacts(query: String) {
        contactSearchJob?.cancel()
        contactSearchJob = viewModelScope.launch {
            _contactSuggestions.value = repository.searchContactSuggestions(query, limit = 20)
        }
    }

    fun openExistingThreadFromCompose(threadId: Long, draft: String) {
        _isComposing.value = false
        _composeInitialAddress.value = ""
        _composeInitialDraft.value = ""
        openThread(threadId, initialDraft = draft)
    }

    /**
     * Resolves a notification tap to the exact thread and SMS bubble, even on a cold launch
     * when the SMS provider flow has not finished its initial emission yet.
     */
    fun openThreadFromNotification(threadId: Long, smsId: Long, address: String) {
        if (threadId > 0) {
            openThread(threadId, highlightSmsId = smsId.takeIf { it > 0 }, fallbackAddress = address)
            return
        }
        val normalizedTarget = address.takeIf { it.isNotBlank() }?.let { repository.normalizeAddress(it) }
        viewModelScope.launch {
            val loadedMessages = messages.value.ifEmpty {
                withTimeoutOrNull(3_000L) {
                    repository.messagesFlow.first { it.isNotEmpty() }
                }.orEmpty()
            }
            val msgById = smsId.takeIf { it > 0 }?.let { id ->
                loadedMessages.firstOrNull { msg ->
                    msg.id == id && (normalizedTarget == null || repository.normalizeAddress(msg.address) == normalizedTarget)
                }
            }
            if (msgById != null) {
                openThread(msgById.threadId, highlightSmsId = msgById.id, fallbackAddress = msgById.address, fallbackDisplayName = msgById.displayName)
                return@launch
            }
            if (!normalizedTarget.isNullOrBlank()) {
                val msgByAddr = loadedMessages
                    .filter { SmsAddressHelper.sameRecipient(it.address, address) }
                    .maxByOrNull { it.timestamp }
                if (msgByAddr != null) {
                    openThread(msgByAddr.threadId, highlightSmsId = msgByAddr.id, fallbackAddress = msgByAddr.address, fallbackDisplayName = msgByAddr.displayName)
                    return@launch
                }
            }
            selectTab(AppTab.REMINDERS)
            emit("Original message was deleted or isn't in your inbox")
        }
    }

    fun openOrCreateThreadByAddress(address: String, prefillDraft: String = "") {
        val trimmed = address.trim()
        val existing = if (trimmed.isNotEmpty()) {
            threads.value.firstOrNull { SmsAddressHelper.sameRecipient(it.address, trimmed) }
        } else {
            null
        }
        if (existing != null) {
            openThread(existing.threadId, initialDraft = prefillDraft)
        } else {
            startCompose(initialAddress = trimmed, initialDraft = prefillDraft)
        }
    }

    fun openReminderSource(reminder: ReminderEntity): Boolean {
        val normalizedTarget = reminder.sourceAddress?.let { repository.normalizeAddress(it) }

        val msgById = reminder.sourceSmsId?.let { id ->
            messages.value.firstOrNull { msg ->
                msg.id == id && (normalizedTarget == null || repository.normalizeAddress(msg.address) == normalizedTarget)
            }
        }
        if (msgById != null) {
            openThread(msgById.threadId, highlightSmsId = msgById.id, fallbackAddress = msgById.address, fallbackDisplayName = msgById.displayName)
            return true
        }

        if (!normalizedTarget.isNullOrBlank()) {
            val existingThread = threads.value.firstOrNull {
                SmsAddressHelper.sameRecipient(it.address, reminder.sourceAddress)
            }
            if (existingThread != null) {
                openThread(existingThread.threadId)
                return true
            }
        }
        return false
    }

    fun closeThread() {
        _openThreadId.value = null
        _openThreadAddress.value = ""
        _openThreadDisplayName.value = null
        _threadInitialDraft.value = ""
        _highlightedSmsId.value = null
    }

    fun toggleStar(smsId: Long) {
        viewModelScope.launch {
            repository.toggleStar(smsId)
        }
    }

    fun toggleThreadStar(threadId: Long) {
        viewModelScope.launch {
            val latest = messages.value
                .filter { it.threadId == threadId }
                .maxByOrNull { it.timestamp } ?: return@launch
            repository.toggleStar(latest.id)
            emitWithUndo(
                message = if (latest.isStarred) "Unstarred conversation" else "Starred conversation"
            ) {
                toggleStar(latest.id)
            }
        }
    }

    fun markThreadRead(threadId: Long) {
        NotificationHelper.cancelSmsNotificationsForThread(appContext, threadId)
        viewModelScope.launch {
            repository.markThreadRead(threadId)
            UnreadNudgeWorker.syncActiveNotification(appContext, repository, excludingThreadIds = setOf(threadId))
            emit("Marked as read")
        }
    }

    fun markThreadsRead(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        NotificationHelper.cancelSmsNotificationsForThreads(appContext, threadIds)
        viewModelScope.launch {
            threadIds.forEach { repository.markThreadRead(it) }
            UnreadNudgeWorker.syncActiveNotification(appContext, repository, excludingThreadIds = threadIds)
            emit("Marked ${threadIds.size} conversation(s) as read")
        }
    }

    fun markThreadUnread(threadId: Long, closeIfOpen: Boolean = false) {
        viewModelScope.launch {
            val updated = repository.markThreadUnread(threadId)
            if (updated) {
                if (closeIfOpen && _openThreadId.value == threadId) {
                    _openThreadId.value = null
                    _highlightedSmsId.value = null
                }
                emitWithUndo("Marked as unread") {
                    NotificationHelper.cancelSmsNotificationsForThread(appContext, threadId)
                    viewModelScope.launch {
                        repository.markThreadRead(threadId)
                        UnreadNudgeWorker.syncActiveNotification(appContext, repository, excludingThreadIds = setOf(threadId))
                        emit("Marked as read")
                    }
                }
            } else {
                emit("No received message in this conversation to mark unread")
            }
        }
    }

    fun markThreadsUnread(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        viewModelScope.launch {
            val marked = mutableListOf<Long>()
            threadIds.forEach { id ->
                if (repository.markThreadUnread(id)) marked += id
            }
            if (marked.isEmpty()) {
                emit("No received messages to mark unread")
            } else {
                emitWithUndo("Marked ${marked.size} conversation(s) as unread") {
                    val markedSet = marked.toSet()
                    NotificationHelper.cancelSmsNotificationsForThreads(appContext, markedSet)
                    viewModelScope.launch {
                        marked.forEach { repository.markThreadRead(it) }
                        UnreadNudgeWorker.syncActiveNotification(appContext, repository, excludingThreadIds = markedSet)
                        emit("Marked ${marked.size} conversation(s) as read")
                    }
                }
            }
        }
    }

    fun markAllAsRead() {
        val unreadIds = threads.value.filter { it.unreadCount > 0 }.map { it.threadId }
        if (unreadIds.isEmpty()) {
            emit("All messages are already read")
            return
        }
        NotificationHelper.cancelAllSmsNotifications(appContext)
        NotificationHelper.cancelUnreadNudge(appContext)
        viewModelScope.launch {
            unreadIds.forEach { repository.markThreadRead(it) }
            NotificationHelper.cancelUnreadNudge(appContext)
            emit("Marked ${unreadIds.size} conversation(s) as read")
        }
    }

    fun openUnreadInbox() {
        _openThreadId.value = null
        _isComposing.value = false
        _highlightedSmsId.value = null
        _unreadOnly.value = true
        _inboxFilter.value = InboxFilter.ALL
        selectTab(AppTab.INBOX)
    }

    fun setUnreadNudgeIntervalHours(hours: Int) {
        viewModelScope.launch {
            repository.settingsStore.setUnreadNudgeIntervalHours(hours)
            UnreadNudgeWorker.syncSchedule(appContext, hours)
            emit(
                when (hours) {
                    0 -> "Unread nudges turned off"
                    24 -> "Unread summary nudge set to daily"
                    else -> "Unread summary nudge set to every ${hours}h"
                }
            )
        }
    }

    fun setUnreadNudgeIncludePersonal(include: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setUnreadNudgeIncludePersonal(include)
        }
    }

    fun sendTestUnreadNudge() {
        viewModelScope.launch {
            val prefs = repository.settingsStore.getSnapshot()
            val matching = repository.filterUnreadNudgeThreads(
                threads = threads.value,
                markedUnreadIds = prefs.markedUnreadThreadIds,
                archivedIds = prefs.archivedThreadIds,
                includePersonal = prefs.unreadNudgeIncludePersonal
            )
            val posted = if (matching.isNotEmpty()) {
                NotificationHelper.showUnreadNudgeNotification(
                    context = appContext,
                    senderNames = matching.map { it.displayName },
                    totalCount = matching.size
                )
            } else {
                NotificationHelper.showUnreadNudgeNotification(
                    context = appContext,
                    senderNames = listOf("Mom", "Vikram"),
                    totalCount = 2
                )
            }
            emit(
                when {
                    !posted -> "Grant notification permission to preview live nudges"
                    matching.isNotEmpty() -> "Sent live nudge for ${matching.size} unread conversation(s)"
                    else -> "No matching unread threads right now — sent sample nudge"
                }
            )
        }
    }

    fun refreshMessages() {
        refreshEnvironmentState()
        emit("Messages refreshed")
    }

    fun openQuickRepliesFromThread() {
        _openThreadId.value = null
        _highlightedSmsId.value = null
        selectTab(AppTab.QUICK_REPLIES)
    }

    fun archiveThread(threadId: Long) {
        viewModelScope.launch {
            repository.settingsStore.setThreadArchived(threadId, true)
            emitWithUndo("Conversation archived") {
                viewModelScope.launch {
                    repository.settingsStore.setThreadArchived(threadId, false)
                    emit("Conversation restored")
                }
            }
        }
    }

    fun archiveThreads(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        viewModelScope.launch {
            threadIds.forEach { repository.settingsStore.setThreadArchived(it, true) }
            val count = threadIds.size
            emitWithUndo("Archived $count conversation(s)") {
                viewModelScope.launch {
                    threadIds.forEach { repository.settingsStore.setThreadArchived(it, false) }
                    emit("Restored $count conversation(s)")
                }
            }
        }
    }

    fun unarchiveThread(threadId: Long) {
        viewModelScope.launch {
            repository.settingsStore.setThreadArchived(threadId, false)
            emitWithUndo("Conversation unarchived") {
                viewModelScope.launch {
                    repository.settingsStore.setThreadArchived(threadId, true)
                }
            }
        }
    }

    fun deleteSms(smsId: Long) {
        deleteMessages(setOf(smsId))
    }

    fun deleteMessages(smsIds: Set<Long>) {
        val targets = smsIds.filter { it !in _pendingDeletedMessageIds.value }.toSet()
        if (targets.isEmpty()) return
        _pendingDeletedMessageIds.update { it + targets }
        targets.forEach { smsId ->
            val job = viewModelScope.launch {
                delay(UNDO_WINDOW_MS)
                repository.deleteSms(smsId)
                pendingMessageDeleteJobs.remove(smsId)
                _pendingDeletedMessageIds.update { it - smsId }
            }
            pendingMessageDeleteJobs[smsId] = job
        }

        val label = if (targets.size == 1) "Message deleted" else "Deleted ${targets.size} messages"
        emitWithUndo(label) {
            targets.forEach { smsId -> pendingMessageDeleteJobs.remove(smsId)?.cancel() }
            _pendingDeletedMessageIds.update { it - targets }
            emit(if (targets.size == 1) "Message restored" else "Restored ${targets.size} messages")
        }
    }

    fun toggleStarMessages(smsIds: Set<Long>) {
        if (smsIds.isEmpty()) return
        viewModelScope.launch {
            val selected = messages.value.filter { it.id in smsIds }
            if (selected.isEmpty()) return@launch
            val shouldUnstar = selected.all { it.isStarred }
            selected.forEach { msg ->
                if (msg.isStarred == shouldUnstar) {
                    repository.toggleStar(msg.id)
                }
            }
            val verb = if (shouldUnstar) "Unstarred" else "Starred"
            emit("$verb ${selected.size} message(s)")
        }
    }

    fun deleteThread(threadId: Long) {
        deleteThreads(setOf(threadId))
    }

    fun deleteThreads(threadIds: Set<Long>) {
        val targets = threadIds.filter { it !in _pendingDeletedThreadIds.value }.toSet()
        if (targets.isEmpty()) return
        if (_openThreadId.value in targets) _openThreadId.value = null
        _pendingDeletedThreadIds.update { it + targets }
        targets.forEach { threadId ->
            val job = viewModelScope.launch {
                delay(UNDO_WINDOW_MS)
                repository.deleteThread(threadId)
                pendingThreadDeleteJobs.remove(threadId)
                _pendingDeletedThreadIds.update { it - threadId }
            }
            pendingThreadDeleteJobs[threadId] = job
        }

        val label = if (targets.size == 1) "Conversation deleted" else "Deleted ${targets.size} conversations"
        emitWithUndo(label) {
            targets.forEach { threadId -> pendingThreadDeleteJobs.remove(threadId)?.cancel() }
            _pendingDeletedThreadIds.update { it - targets }
            emit(if (targets.size == 1) "Conversation restored" else "Restored ${targets.size} conversations")
        }
    }

    fun moveSenderCategory(address: String, category: SmsCategory) {
        viewModelScope.launch {
            val key = repository.normalizeAddress(address)
            val previousRule = repository.db.senderRuleDao().getByKey(key)
            repository.setSenderCategoryOverride(address, category)
            emitWithUndo("Moved $address to ${category.label}") {
                viewModelScope.launch {
                    if (previousRule != null) {
                        repository.db.senderRuleDao().upsert(previousRule)
                    } else {
                        repository.db.senderRuleDao().deleteByKey(key)
                    }
                    repository.triggerRefresh()
                    emit("Restored previous category")
                }
            }
        }
    }

    fun moveSendersCategory(addresses: List<String>, category: SmsCategory) {
        val unique = addresses
            .filter { it.isNotBlank() }
            .distinctBy { repository.normalizeAddress(it) }
        if (unique.isEmpty()) return
        if (unique.size == 1) {
            moveSenderCategory(unique.first(), category)
            return
        }
        viewModelScope.launch {
            val previousRules = unique.map { addr ->
                val key = repository.normalizeAddress(addr)
                key to repository.db.senderRuleDao().getByKey(key)
            }
            unique.forEach { addr ->
                repository.setSenderCategoryOverride(addr, category)
            }
            emitWithUndo("Moved ${unique.size} senders to ${category.label}") {
                viewModelScope.launch {
                    previousRules.forEach { (key, prev) ->
                        if (prev != null) {
                            repository.db.senderRuleDao().upsert(prev)
                        } else {
                            repository.db.senderRuleDao().deleteByKey(key)
                        }
                    }
                    repository.triggerRefresh()
                    emit("Restored previous categories")
                }
            }
        }
    }

    fun blockSender(address: String) {
        viewModelScope.launch {
            val key = repository.normalizeAddress(address)
            val previousRule = repository.db.senderRuleDao().getByKey(key)
            repository.blockSender(address)
            emitWithUndo("Blocked $address") {
                viewModelScope.launch {
                    if (previousRule != null) {
                        repository.db.senderRuleDao().upsert(previousRule)
                    } else {
                        repository.db.senderRuleDao().deleteByKey(key)
                    }
                    repository.triggerRefresh()
                    emit("Unblocked $address")
                }
            }
        }
    }

    fun unblockSender(rule: SenderRuleEntity) {
        viewModelScope.launch {
            repository.unblockSender(rule.addressKey)
            emitWithUndo("Unblocked ${rule.displayAddress}") {
                viewModelScope.launch {
                    repository.db.senderRuleDao().upsert(rule)
                    repository.triggerRefresh()
                }
            }
        }
    }

    fun sendMessage(threadId: Long, address: String, body: String, subscriptionId: Int? = null) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) {
            emit("Write a message before sending")
            return
        }
        if (!SmsAddressHelper.isValidSendAddress(address)) {
            emit("Invalid recipient phone number")
            return
        }
        viewModelScope.launch {
            val s = repository.settingsStore.getSnapshot()
            val finalBody = SignatureFormatter.appendIfEnabled(trimmed, s.signatureEnabled, s.signatureText)
            val result = repository.sendOrSimulateReply(threadId, address, finalBody, subscriptionId)
            result.onSuccess {
                if (!repository.provider.hasReadSmsPermission()) {
                    emit("Saved to demo thread (grant SMS permission to send live)")
                } else {
                    emit("Sending…")
                }
            }.onFailure { err ->
                emit(err.message ?: "Failed to send SMS")
            }
        }
    }

    fun sendFromCompose(address: String, displayName: String, body: String, subscriptionId: Int? = null) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) {
            emit("Write a message before sending")
            return
        }
        if (!SmsAddressHelper.isValidSendAddress(address)) {
            emit("Enter a valid phone number")
            return
        }
        viewModelScope.launch {
            val s = repository.settingsStore.getSnapshot()
            val finalBody = SignatureFormatter.appendIfEnabled(trimmed, s.signatureEnabled, s.signatureText)
            val existing = threads.value.firstOrNull { SmsAddressHelper.sameRecipient(it.address, address) }
            val targetAddress = existing?.address ?: SmsAddressHelper.sanitizeForSend(address)
            val targetThreadId = existing?.threadId ?: -1L
            val result = repository.sendOrSimulateReply(targetThreadId, targetAddress, finalBody, subscriptionId)
            result.onSuccess { resolvedThreadId ->
                closeCompose()
                openThread(
                    threadId = resolvedThreadId,
                    fallbackAddress = targetAddress,
                    fallbackDisplayName = existing?.displayName ?: displayName.ifBlank { targetAddress }
                )
                if (!repository.provider.hasReadSmsPermission()) {
                    emit("Saved to demo thread (grant SMS permission to send live)")
                } else {
                    emit("Sending…")
                }
            }.onFailure { err ->
                // Stay in Compose so the user never loses their message!
                emit(err.message ?: "Failed to send SMS")
            }
        }
    }

    fun retryFailedSms(msg: SmsMessageModel) {
        viewModelScope.launch {
            val result = repository.sendOrSimulateReply(msg.threadId, msg.address, msg.body, msg.subscriptionId)
            result.onSuccess {
                repository.deleteSms(msg.id)
                emit("Retrying send…")
            }.onFailure { err ->
                emit(err.message ?: "Failed to retry SMS")
            }
        }
    }

    fun scheduleSms(address: String, name: String, body: String, scheduledAtMillis: Long) {
        if (body.isBlank()) {
            emit("Write a message before scheduling")
            return
        }
        if (!SmsAddressHelper.isValidSendAddress(address)) {
            emit("Enter a valid phone number before scheduling")
            return
        }
        val cleanAddress = SmsAddressHelper.sanitizeForSend(address)
        viewModelScope.launch {
            val s = repository.settingsStore.getSnapshot()
            val finalBody = SignatureFormatter.appendIfEnabled(body, s.signatureEnabled, s.signatureText)
            val saved = repository.addScheduledSms(cleanAddress, name.ifBlank { cleanAddress }, finalBody, scheduledAtMillis)
            AlarmScheduler.scheduleSms(appContext, saved)
            emit("Scheduled message for $cleanAddress")
        }
    }

    fun cancelScheduledSms(item: ScheduledSmsEntity) {
        viewModelScope.launch {
            AlarmScheduler.cancelScheduledSms(appContext, item.id)
            repository.cancelScheduledSms(item)
            emitWithUndo("Scheduled message cancelled") {
                viewModelScope.launch {
                    val restored = item.copy(status = ScheduledSmsStatus.PENDING)
                    repository.db.scheduledSmsDao().update(restored)
                    AlarmScheduler.scheduleSms(appContext, restored)
                    emit("Scheduled message restored")
                }
            }
        }
    }

    fun deleteScheduledSms(item: ScheduledSmsEntity) {
        viewModelScope.launch {
            AlarmScheduler.cancelScheduledSms(appContext, item.id)
            repository.deleteScheduledSms(item.id)
            emitWithUndo("Scheduled message deleted") {
                viewModelScope.launch {
                    val restoredId = repository.db.scheduledSmsDao().insert(item)
                    if (item.status == ScheduledSmsStatus.PENDING) {
                        AlarmScheduler.scheduleSms(appContext, item.copy(id = restoredId))
                    }
                    emit("Scheduled message restored")
                }
            }
        }
    }

    fun sendScheduledNow(item: ScheduledSmsEntity) {
        viewModelScope.launch {
            AlarmScheduler.cancelScheduledSms(appContext, item.id)
            val threadId = repository.provider.getOrCreateThreadId(item.recipientAddress)
            val res = repository.sendOrSimulateReply(threadId, item.recipientAddress, item.body)
            if (res.isSuccess) {
                repository.db.scheduledSmsDao().update(
                    item.copy(status = ScheduledSmsStatus.SENT)
                )
                emit("Sent scheduled message now")
            } else {
                emit(res.exceptionOrNull()?.message ?: "Could not send message")
            }
        }
    }

    fun addReminder(
        title: String,
        details: String,
        type: ReminderType,
        dueAtMillis: Long,
        sourceSmsId: Long? = null,
        sourceAddress: String? = null
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val id = repository.addReminder(title, details, type, dueAtMillis, sourceSmsId, sourceAddress)
            repository.db.reminderDao().getById(id)?.let { AlarmScheduler.scheduleReminder(appContext, it) }
            emit("Reminder added")
        }
    }

    fun toggleReminderComplete(reminder: ReminderEntity) {
        viewModelScope.launch {
            if (!reminder.isCompleted) {
                AlarmScheduler.cancelReminder(appContext, reminder.id)
            }
            repository.toggleReminderComplete(reminder)
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            AlarmScheduler.cancelReminder(appContext, reminder.id)
            repository.deleteReminder(reminder.id)
            emitWithUndo("Reminder removed") {
                viewModelScope.launch {
                    val restoredId = repository.db.reminderDao().insert(reminder)
                    if (!reminder.isCompleted) {
                        AlarmScheduler.scheduleReminder(appContext, reminder.copy(id = restoredId))
                    }
                    emit("Reminder restored")
                }
            }
        }
    }

    fun rescanReminders() {
        viewModelScope.launch {
            repository.syncAutoRemindersFromCurrentMessages()
            emit("Scanned inbox for smart reminders")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.settingsStore.setThemeMode(mode) }
    }

    fun setAccentTheme(accent: AccentTheme) {
        viewModelScope.launch { repository.settingsStore.setAccentTheme(accent) }
    }

    fun setFontSize(size: FontSizeOption) {
        viewModelScope.launch { repository.settingsStore.setFontSize(size) }
    }

    fun setTimeFormat(format: TimeFormatOption) {
        viewModelScope.launch { repository.settingsStore.setTimeFormat(format) }
    }

    fun setLaunchFolder(folder: LaunchFolder) {
        viewModelScope.launch { repository.settingsStore.setLaunchFolder(folder) }
    }

    fun setSignature(enabled: Boolean, text: String) {
        viewModelScope.launch { repository.settingsStore.setSignature(enabled, text) }
    }

    fun setQuickReplyPills(pills: List<String>) {
        viewModelScope.launch { repository.settingsStore.setQuickReplyPills(pills) }
    }

    fun setNotificationPreferences(prefs: NotificationPreferences) {
        viewModelScope.launch { repository.settingsStore.setNotificationPreferences(prefs) }
    }

    fun setSwapMenuBars(swapped: Boolean) {
        viewModelScope.launch { repository.settingsStore.setSwapMenuBars(swapped) }
    }

    fun setLeftSwipeAction(action: SwipeAction) {
        viewModelScope.launch { repository.settingsStore.setLeftSwipeAction(action) }
    }

    fun setRightSwipeAction(action: SwipeAction) {
        viewModelScope.launch { repository.settingsStore.setRightSwipeAction(action) }
    }

    fun setEdgeTabSwipeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setEdgeTabSwipeEnabled(enabled) }
    }

    fun setEdgeStripWidthDp(widthDp: Int) {
        viewModelScope.launch { repository.settingsStore.setEdgeStripWidthDp(widthDp) }
    }

    fun updateAutoCleanRules(rules: AutoCleanRules) {
        viewModelScope.launch {
            repository.settingsStore.setAutoCleanRules(rules)
            emit("Auto-clean rules updated")
        }
    }

    fun setSilencePromotions(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setSilencePromotions(enabled) }
    }

    fun setAutoCreateReminders(enabled: Boolean) {
        viewModelScope.launch { repository.settingsStore.setAutoCreateReminders(enabled) }
    }

    fun runCleanupNow() {
        viewModelScope.launch {
            val count = repository.runAutoCleanup()
            emit(if (count == 0) "Nothing old to clean right now" else "Cleaned $count old message(s)")
        }
    }

    fun exportSettingsBackup(uri: Uri) {
        viewModelScope.launch {
            val res = backupManager.exportToUri(uri, includeMessages = false)
            res.onSuccess { summary ->
                emit("Settings exported (${summary.reminderCount} reminders, ${summary.ruleCount} rules)")
            }.onFailure { err ->
                emit("Export failed: ${err.message}")
            }
        }
    }

    fun exportMessagesBackup(uri: Uri) {
        viewModelScope.launch {
            val res = backupManager.exportMessagesOnlyToUri(uri)
            res.onSuccess { summary ->
                emit("Exported ${summary.messageCount} SMS messages")
            }.onFailure { err ->
                emit("Export failed: ${err.message}")
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val res = backupManager.importFromUri(uri)
            res.onSuccess { summary ->
                val msg = when (summary.backupType) {
                    "messages" -> "Restored ${summary.messageCount} SMS messages"
                    "settings" -> "Restored settings (${summary.reminderCount} reminders, ${summary.ruleCount} rules)"
                    else -> "Restored ${summary.reminderCount} reminders, ${summary.ruleCount} rules, ${summary.messageCount} SMS"
                }
                emit(msg)
            }.onFailure { err ->
                emit("Restore failed: ${err.message}")
            }
        }
    }

    fun emit(message: String) {
        _feedbackEvents.tryEmit(UiFeedback(message))
    }

    private fun emitWithUndo(message: String, onUndo: () -> Unit) {
        _feedbackEvents.tryEmit(UiFeedback(message = message, actionLabel = "UNDO", onAction = onUndo))
    }

    class Factory(
        private val appContext: Context,
        private val repository: SmsRepository,
        private val backupManager: BackupManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(appContext, repository, backupManager) as T
        }
    }
}
