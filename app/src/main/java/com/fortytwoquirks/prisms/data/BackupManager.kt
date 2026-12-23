package com.fortytwoquirks.prisms.data

import android.content.Context
import android.net.Uri
import com.fortytwoquirks.prisms.data.local.MessageMetaEntity
import com.fortytwoquirks.prisms.data.local.ReminderEntity
import com.fortytwoquirks.prisms.data.local.ScheduledSmsEntity
import com.fortytwoquirks.prisms.data.local.ScheduledSmsStatus
import com.fortytwoquirks.prisms.data.local.SenderRuleEntity
import com.fortytwoquirks.prisms.domain.AccentTheme
import com.fortytwoquirks.prisms.domain.AutoCleanRules
import com.fortytwoquirks.prisms.domain.DEFAULT_QUICK_REPLY_PILLS
import com.fortytwoquirks.prisms.domain.FontSizeOption
import com.fortytwoquirks.prisms.domain.LaunchFolder
import com.fortytwoquirks.prisms.domain.NotificationPreferences
import com.fortytwoquirks.prisms.domain.SwipeAction
import com.fortytwoquirks.prisms.domain.ThemeMode
import com.fortytwoquirks.prisms.domain.TimeFormatOption
import com.fortytwoquirks.prisms.worker.AlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupSmsRecord(
    val address: String,
    val body: String,
    val timestamp: Long,
    val isIncoming: Boolean,
    val isRead: Boolean
)

@Serializable
data class PriSmsMessagesBackup(
    val schemaVersion: Int = 1,
    val backupType: String = "messages",
    val exportedAtMillis: Long,
    val messages: List<BackupSmsRecord> = emptyList()
)

@Serializable
data class PriSmsBackup(
    val schemaVersion: Int = 5,
    val backupType: String = "settings",
    val exportedAtMillis: Long,
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accentTheme: AccentTheme = AccentTheme.SKY,
    val fontSize: FontSizeOption = FontSizeOption.NORMAL,
    val timeFormat: TimeFormatOption = TimeFormatOption.SYSTEM,
    val launchFolder: LaunchFolder = LaunchFolder.PERSONAL,
    val signatureEnabled: Boolean = false,
    val signatureText: String = "",
    val quickReplyPills: List<String> = DEFAULT_QUICK_REPLY_PILLS,
    val notificationPrefs: NotificationPreferences = NotificationPreferences(),
    val swapMenuBars: Boolean = false,
    val leftSwipeAction: SwipeAction = SwipeAction.TAB_CHANGE,
    val rightSwipeAction: SwipeAction = SwipeAction.TAB_CHANGE,
    val edgeTabSwipeEnabled: Boolean = true,
    val edgeStripWidthDp: Int = 20,
    val archivedThreadIds: Set<Long> = emptySet(),
    val autoCleanRules: AutoCleanRules = AutoCleanRules(),
    val silencePromotions: Boolean = true,
    val autoCreateReminders: Boolean = true,
    val senderRules: List<SenderRuleEntity> = emptyList(),
    val messageMeta: List<MessageMetaEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val scheduledSms: List<ScheduledSmsEntity> = emptyList(),
    val messages: List<BackupSmsRecord> = emptyList()
)

data class BackupSummary(
    val messageCount: Int,
    val reminderCount: Int,
    val ruleCount: Int,
    val scheduledCount: Int,
    val backupType: String = "settings"
)

/**
 * Abstraction for cloud backup providers (e.g., Google Drive appDataFolder).
 * Keeps local backup 100% offline while making Drive sync a clean drop-in.
 */
interface CloudBackupProvider {
    val providerName: String
    val isConfigured: Boolean
    suspend fun uploadBackup(payloadJson: String): Result<Unit>
    suspend fun downloadLatestBackup(): Result<String>
}

class GoogleDriveBackupProvider : CloudBackupProvider {
    override val providerName: String = "Google Drive"
    override val isConfigured: Boolean = false

    override suspend fun uploadBackup(payloadJson: String): Result<Unit> =
        Result.failure(IllegalStateException("Add a Google Cloud OAuth client ID with drive.appdata scope to enable live Google Drive sync."))

    override suspend fun downloadLatestBackup(): Result<String> =
        Result.failure(IllegalStateException("Add a Google Cloud OAuth client ID with drive.appdata scope to enable live Google Drive restore."))
}

class BackupManager(
    private val context: Context,
    private val repository: SmsRepository
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun buildBackupJson(includeMessages: Boolean = false): Pair<String, BackupSummary> =
        withContext(Dispatchers.IO) {
            val settings = repository.settingsStore.getSnapshot()
            val rules = repository.db.senderRuleDao().getAll()
            val metas = repository.db.messageMetaDao().getAll()
            val reminders = repository.db.reminderDao().getAll()
            val scheduled = repository.db.scheduledSmsDao().getAll()

            val messages = if (includeMessages) readBackupMessages() else emptyList()

            val payload = PriSmsBackup(
                exportedAtMillis = System.currentTimeMillis(),
                themeMode = settings.themeMode,
                accentTheme = settings.accentTheme,
                fontSize = settings.fontSize,
                timeFormat = settings.timeFormat,
                launchFolder = settings.launchFolder,
                signatureEnabled = settings.signatureEnabled,
                signatureText = settings.signatureText,
                quickReplyPills = settings.quickReplyPills,
                notificationPrefs = settings.notificationPrefs,
                swapMenuBars = settings.swapMenuBars,
                leftSwipeAction = settings.leftSwipeAction,
                rightSwipeAction = settings.rightSwipeAction,
                edgeTabSwipeEnabled = settings.edgeTabSwipeEnabled,
                edgeStripWidthDp = settings.edgeStripWidthDp,
                archivedThreadIds = settings.archivedThreadIds,
                autoCleanRules = settings.autoCleanRules,
                silencePromotions = settings.silencePromotions,
                autoCreateReminders = settings.autoCreateReminders,
                senderRules = rules,
                messageMeta = metas,
                reminders = reminders,
                scheduledSms = scheduled,
                messages = messages
            )
            val summary = BackupSummary(
                messageCount = messages.size,
                reminderCount = reminders.size,
                ruleCount = rules.size,
                scheduledCount = scheduled.size,
                backupType = if (includeMessages) "full" else "settings"
            )
            json.encodeToString(payload) to summary
        }

    private suspend fun readBackupMessages(): List<BackupSmsRecord> {
        val raw = if (repository.provider.hasReadSmsPermission()) {
            repository.provider.readAllMessages(limit = null)
        } else {
            repository.db.demoMessageDao().getAll().map {
                RawSms(it.id, it.threadId, it.address, it.body, it.timestamp, it.isIncoming, it.isRead)
            }
        }
        return raw.map {
            BackupSmsRecord(
                address = it.address,
                body = it.body,
                timestamp = it.timestamp,
                isIncoming = it.isIncoming,
                isRead = it.isRead
            )
        }
    }

    suspend fun exportToUri(uri: Uri, includeMessages: Boolean = false): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (encoded, summary) = buildBackupJson(includeMessages)
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: error("Could not open selected file for writing")
                stream.use { it.write(encoded.toByteArray(Charsets.UTF_8)) }
                repository.settingsStore.setLastBackupMillis(System.currentTimeMillis())
                summary
            }
        }

    suspend fun exportMessagesOnlyToUri(uri: Uri): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val messages = readBackupMessages()
                val payload = PriSmsMessagesBackup(
                    exportedAtMillis = System.currentTimeMillis(),
                    messages = messages
                )
                val encoded = json.encodeToString(payload)
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: error("Could not open selected file for writing")
                stream.use { it.write(encoded.toByteArray(Charsets.UTF_8)) }
                BackupSummary(
                    messageCount = messages.size,
                    reminderCount = 0,
                    ruleCount = 0,
                    scheduledCount = 0,
                    backupType = "messages"
                )
            }
        }

    suspend fun importFromUri(uri: Uri): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: error("Could not open selected backup file")
                val rawText = stream.use { it.bufferedReader(Charsets.UTF_8).readText() }
                val backup = json.decodeFromString<PriSmsBackup>(rawText)

                if (backup.backupType == "messages") {
                    val restoredMessages = restoreMessages(backup.messages)
                    repository.triggerRefresh()
                    return@runCatching BackupSummary(
                        messageCount = restoredMessages,
                        reminderCount = 0,
                        ruleCount = 0,
                        scheduledCount = 0,
                        backupType = "messages"
                    )
                }

                repository.settingsStore.setThemeMode(backup.themeMode)
                repository.settingsStore.setAccentTheme(backup.accentTheme)
                repository.settingsStore.setFontSize(backup.fontSize)
                repository.settingsStore.setTimeFormat(backup.timeFormat)
                repository.settingsStore.setLaunchFolder(backup.launchFolder)
                repository.settingsStore.setSignature(backup.signatureEnabled, backup.signatureText)
                repository.settingsStore.setQuickReplyPills(backup.quickReplyPills)
                repository.settingsStore.setNotificationPreferences(backup.notificationPrefs)
                repository.settingsStore.setSwapMenuBars(backup.swapMenuBars)
                repository.settingsStore.setLeftSwipeAction(backup.leftSwipeAction)
                repository.settingsStore.setRightSwipeAction(backup.rightSwipeAction)
                repository.settingsStore.setEdgeTabSwipeEnabled(backup.edgeTabSwipeEnabled)
                repository.settingsStore.setEdgeStripWidthDp(backup.edgeStripWidthDp)
                repository.settingsStore.setArchivedThreadIds(backup.archivedThreadIds)
                repository.settingsStore.setAutoCleanRules(backup.autoCleanRules)
                repository.settingsStore.setAutoCreateReminders(backup.autoCreateReminders)

                if (backup.senderRules.isNotEmpty()) {
                    repository.db.senderRuleDao().upsertAll(backup.senderRules)
                }
                if (backup.messageMeta.isNotEmpty()) {
                    repository.db.messageMetaDao().upsertAll(backup.messageMeta)
                }
                if (backup.reminders.isNotEmpty()) {
                    repository.db.reminderDao().insertAll(backup.reminders)
                    backup.reminders.filter { !it.isCompleted }.forEach {
                        AlarmScheduler.scheduleReminder(context, it)
                    }
                }
                if (backup.scheduledSms.isNotEmpty()) {
                    repository.db.scheduledSmsDao().insertAll(backup.scheduledSms)
                    backup.scheduledSms
                        .filter { it.status == ScheduledSmsStatus.PENDING }
                        .forEach { AlarmScheduler.scheduleSms(context, it) }
                }

                // Backwards compatibility: if importing an older v1-v4 backup that included SMS rows
                val restoredMessages = if (backup.messages.isNotEmpty()) {
                    restoreMessages(backup.messages)
                } else {
                    0
                }

                repository.triggerRefresh()
                BackupSummary(
                    messageCount = restoredMessages,
                    reminderCount = backup.reminders.size,
                    ruleCount = backup.senderRules.size,
                    scheduledCount = backup.scheduledSms.size,
                    backupType = if (restoredMessages > 0) "full" else "settings"
                )
            }
        }

    private suspend fun restoreMessages(records: List<BackupSmsRecord>): Int {
        if (records.isEmpty() || !repository.provider.isDefaultSmsApp()) return 0
        var restoredMessages = 0
        val existingKeys = repository.provider.readAllMessages(limit = null)
            .map { "${it.address}|${it.timestamp}" }
            .toSet()
        for (record in records) {
            val key = "${record.address}|${record.timestamp}"
            if (key in existingKeys) continue
            val inserted = if (record.isIncoming) {
                repository.provider.insertIncomingSms(record.address, record.body, record.timestamp)
            } else {
                repository.provider.insertSentSms(record.address, record.body, record.timestamp)
            }
            if (inserted != null) restoredMessages++
        }
        return restoredMessages
    }
}
