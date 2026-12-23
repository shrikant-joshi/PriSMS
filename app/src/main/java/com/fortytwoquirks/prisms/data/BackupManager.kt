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
import com.fortytwoquirks.prisms.domain.FontSizeOption
import com.fortytwoquirks.prisms.domain.SwipeAction
import com.fortytwoquirks.prisms.domain.ThemeMode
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
data class PriSmsBackup(
    val schemaVersion: Int = 4,
    val exportedAtMillis: Long,
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accentTheme: AccentTheme = AccentTheme.SKY,
    val fontSize: FontSizeOption = FontSizeOption.NORMAL,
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
    val scheduledCount: Int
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

    suspend fun buildBackupJson(includeMessages: Boolean = true): Pair<String, BackupSummary> =
        withContext(Dispatchers.IO) {
            val settings = repository.settingsStore.getSnapshot()
            val rules = repository.db.senderRuleDao().getAll()
            val metas = repository.db.messageMetaDao().getAll()
            val reminders = repository.db.reminderDao().getAll()
            val scheduled = repository.db.scheduledSmsDao().getAll()

            val messages = if (includeMessages) {
                val raw = if (repository.provider.hasReadSmsPermission()) {
                    repository.provider.readAllMessages(limit = 5000)
                } else {
                    repository.db.demoMessageDao().getAll().map {
                        RawSms(it.id, it.threadId, it.address, it.body, it.timestamp, it.isIncoming, it.isRead)
                    }
                }
                raw.map {
                    BackupSmsRecord(
                        address = it.address,
                        body = it.body,
                        timestamp = it.timestamp,
                        isIncoming = it.isIncoming,
                        isRead = it.isRead
                    )
                }
            } else {
                emptyList()
            }

            val payload = PriSmsBackup(
                exportedAtMillis = System.currentTimeMillis(),
                themeMode = settings.themeMode,
                accentTheme = settings.accentTheme,
                fontSize = settings.fontSize,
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
                scheduledCount = scheduled.size
            )
            json.encodeToString(payload) to summary
        }

    suspend fun exportToUri(uri: Uri, includeMessages: Boolean = true): Result<BackupSummary> =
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

    suspend fun importFromUri(uri: Uri): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: error("Could not open selected backup file")
                val rawText = stream.use { it.bufferedReader(Charsets.UTF_8).readText() }
                val backup = json.decodeFromString<PriSmsBackup>(rawText)

                repository.settingsStore.setThemeMode(backup.themeMode)
                repository.settingsStore.setAccentTheme(backup.accentTheme)
                repository.settingsStore.setFontSize(backup.fontSize)
                repository.settingsStore.setSwapMenuBars(backup.swapMenuBars)
                repository.settingsStore.setLeftSwipeAction(backup.leftSwipeAction)
                repository.settingsStore.setRightSwipeAction(backup.rightSwipeAction)
                repository.settingsStore.setEdgeTabSwipeEnabled(backup.edgeTabSwipeEnabled)
                repository.settingsStore.setEdgeStripWidthDp(backup.edgeStripWidthDp)
                repository.settingsStore.setArchivedThreadIds(backup.archivedThreadIds)
                repository.settingsStore.setAutoCleanRules(backup.autoCleanRules)
                repository.settingsStore.setSilencePromotions(backup.silencePromotions)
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

                // Restore SMS bodies when app is Default SMS app
                var restoredMessages = 0
                if (backup.messages.isNotEmpty() && repository.provider.isDefaultSmsApp()) {
                    val existingKeys = repository.provider.readAllMessages(limit = 5000)
                        .map { "${it.address}|${it.timestamp}" }
                        .toSet()
                    for (record in backup.messages) {
                        val key = "${record.address}|${record.timestamp}"
                        if (key in existingKeys) continue
                        val inserted = if (record.isIncoming) {
                            repository.provider.insertIncomingSms(record.address, record.body, record.timestamp)
                        } else {
                            repository.provider.insertSentSms(record.address, record.body, record.timestamp)
                        }
                        if (inserted != null) restoredMessages++
                    }
                }

                repository.triggerRefresh()
                BackupSummary(
                    messageCount = restoredMessages,
                    reminderCount = backup.reminders.size,
                    ruleCount = backup.senderRules.size,
                    scheduledCount = backup.scheduledSms.size
                )
            }
        }
}
