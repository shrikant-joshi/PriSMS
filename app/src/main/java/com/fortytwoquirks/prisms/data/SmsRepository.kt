package com.fortytwoquirks.prisms.data

import android.content.Context
import android.provider.Telephony
import com.fortytwoquirks.prisms.data.local.AppDatabase
import com.fortytwoquirks.prisms.data.local.DemoMessageEntity
import com.fortytwoquirks.prisms.data.local.MessageMetaEntity
import com.fortytwoquirks.prisms.data.local.ReminderEntity
import com.fortytwoquirks.prisms.data.local.ScheduledSmsEntity
import com.fortytwoquirks.prisms.data.local.ScheduledSmsStatus
import com.fortytwoquirks.prisms.data.local.SenderRuleEntity
import com.fortytwoquirks.prisms.data.local.SettingsStore
import com.fortytwoquirks.prisms.domain.ReminderType
import com.fortytwoquirks.prisms.domain.SmsAddressHelper
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.domain.SmsClassifier
import com.fortytwoquirks.prisms.domain.SmsMessageModel
import com.fortytwoquirks.prisms.domain.SmsSendStatus
import com.fortytwoquirks.prisms.domain.SmsThreadSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class SmsRepository(
    private val context: Context,
    val db: AppDatabase = AppDatabase.getInstance(context),
    val provider: SmsProviderRepository = SmsProviderRepository(context),
    val settingsStore: SettingsStore = SettingsStore(context)
) {
    private val refreshTrigger = MutableStateFlow(0L)
    private val contactNameCache = mutableMapOf<String, String?>()

    fun triggerRefresh() {
        refreshTrigger.value = System.currentTimeMillis()
    }

    fun normalizeAddress(address: String): String =
        address.trim().lowercase().replace(Regex("[\\s-]"), "")

    val senderRulesFlow: Flow<List<SenderRuleEntity>> = db.senderRuleDao().observeAll()
    val blockedSendersFlow: Flow<List<SenderRuleEntity>> = db.senderRuleDao().observeBlocked()
    val remindersFlow: Flow<List<ReminderEntity>> = db.reminderDao().observeAll()
    val scheduledSmsFlow: Flow<List<ScheduledSmsEntity>> = db.scheduledSmsDao().observeAll()

    val messagesFlow: Flow<List<SmsMessageModel>> = combine(
        refreshTrigger,
        db.messageMetaDao().observeAll(),
        db.senderRuleDao().observeAll(),
        db.demoMessageDao().observeAll()
    ) { _, metas, rules, demoMessages ->
        withContext(Dispatchers.IO) {
            val useDeviceSms = provider.hasReadSmsPermission()
            val rawList = if (useDeviceSms) {
                provider.readAllMessages()
            } else {
                demoMessages.map {
                    RawSms(
                        id = it.id,
                        threadId = it.threadId,
                        address = it.address,
                        body = it.body,
                        timestamp = it.timestamp,
                        isIncoming = it.isIncoming,
                        isRead = it.isRead
                    )
                }
            }
            enrichMessages(rawList, metas, rules)
        }
    }

    val threadsFlow: Flow<List<SmsThreadSummary>> = combine(messagesFlow, senderRulesFlow) { msgs, _ ->
        msgs.groupBy { it.threadId }
            .map { (threadId, threadMsgs) ->
                val sorted = threadMsgs.sortedByDescending { it.timestamp }
                val latest = sorted.first()
                val unreadCount = threadMsgs.count { it.isIncoming && !it.isRead }
                val hasStarred = threadMsgs.any { it.isStarred }
                val otpMsg = sorted.firstOrNull { it.isOtp && it.otpCode != null }
                val reminderMsg = sorted.firstOrNull { it.reminderType != null }
                val lastSubId = sorted.firstOrNull { it.subscriptionId != null }?.subscriptionId
                SmsThreadSummary(
                    threadId = threadId,
                    address = latest.address,
                    displayName = latest.displayName,
                    latestBody = latest.body,
                    latestTimestamp = latest.timestamp,
                    unreadCount = unreadCount,
                    messageCount = threadMsgs.size,
                    category = latest.category,
                    isStarred = hasStarred,
                    hasOtp = otpMsg != null,
                    lastOtp = otpMsg?.otpCode,
                    reminderType = reminderMsg?.reminderType,
                    lastSubscriptionId = lastSubId
                )
            }
            .sortedByDescending { it.latestTimestamp }
    }

    suspend fun loadDemoMessagesIfEmpty() = withContext(Dispatchers.IO) {
        if (provider.hasReadSmsPermission()) return@withContext
        if (db.demoMessageDao().count() > 0) return@withContext

        val now = System.currentTimeMillis()
        val samples = listOf(
            DemoMessageEntity(
                threadId = 101,
                address = "+91 98200 11223",
                body = "Hey! Are we still meeting for coffee at 5 PM today?",
                timestamp = now - TimeUnit.MINUTES.toMillis(18),
                isIncoming = true,
                isRead = false
            ),
            DemoMessageEntity(
                threadId = 102,
                address = "VK-HDFCBK-S",
                body = "Your OTP for HDFC Bank NetBanking login is 482913. Do not share this OTP with anyone. Valid for 10 mins.",
                timestamp = now - TimeUnit.MINUTES.toMillis(4),
                isIncoming = true,
                isRead = false
            ),
            DemoMessageEntity(
                threadId = 103,
                address = "AX-IRCTCI-T",
                body = "PNR 4521897634 Train No 12952 confirmed for 29 Dec 2026 at 16:55 from MMCT to NDLS. Coach B4 Seat 22.",
                timestamp = now - TimeUnit.HOURS.toMillis(3),
                isIncoming = true,
                isRead = false
            ),
            DemoMessageEntity(
                threadId = 104,
                address = "JM-AIRTEL-S",
                body = "Your Airtel broadband bill of Rs. 1,178 is due on 05 Jan 2027. Pay before due date to avoid late fees.",
                timestamp = now - TimeUnit.HOURS.toMillis(10),
                isIncoming = true,
                isRead = true
            ),
            DemoMessageEntity(
                threadId = 105,
                address = "AD-AMAZON-P",
                body = "MEGA SALE! Flat 60% off on electronics & fashion. Use code SAVE60. Limited period offer. Shop now at https://amzn.in",
                timestamp = now - TimeUnit.DAYS.toMillis(34),
                isIncoming = true,
                isRead = false
            ),
            DemoMessageEntity(
                threadId = 106,
                address = "VM-SWIGGY-P",
                body = "Hungry? Get up to 50% off + free delivery on your next order! Exclusive voucher valid today only. T&C apply.",
                timestamp = now - TimeUnit.HOURS.toMillis(6),
                isIncoming = true,
                isRead = false
            ),
            DemoMessageEntity(
                threadId = 107,
                address = "AD-ICICIB-T",
                body = "INR 2,450.00 debited from A/C XX9012 via UPI to Zomato on 23-12-26. Avl Bal: INR 48,120.50.",
                timestamp = now - TimeUnit.DAYS.toMillis(1),
                isIncoming = true,
                isRead = true
            ),
            DemoMessageEntity(
                threadId = 108,
                address = "BG-BMSHOW-S",
                body = "Movie ticket confirmed! BookMyShow showtime on 27 Dec at 07:30 PM, PVR Orion Mall, Seat F12.",
                timestamp = now - TimeUnit.DAYS.toMillis(2),
                isIncoming = true,
                isRead = true
            ),
            DemoMessageEntity(
                threadId = 109,
                address = "+91 98111 55667",
                body = "Sent you the photos from last weekend's trip. Let me know when you get them!",
                timestamp = now - TimeUnit.DAYS.toMillis(1),
                isIncoming = true,
                isRead = true
            )
        )
        db.demoMessageDao().insertAll(samples)
        syncAutoRemindersFromCurrentMessages()
        triggerRefresh()
    }

    suspend fun purgeDemoDataIfLivePermissionGranted() = withContext(Dispatchers.IO) {
        if (!provider.hasReadSmsPermission()) return@withContext
        val demoRows = db.demoMessageDao().getAll()
        if (demoRows.isEmpty()) return@withContext

        val demoIds = demoRows.map { it.id }.toSet()
        val demoAddresses = demoRows.map { normalizeAddress(it.address) }.toSet()
        // Delete auto-generated reminders originated from demo rows before clearing demo_messages
        db.reminderDao().getAll()
            .filter { rem ->
                rem.isAutoGenerated &&
                    rem.sourceSmsId != null &&
                    rem.sourceSmsId in demoIds &&
                    (rem.sourceAddress == null || normalizeAddress(rem.sourceAddress) in demoAddresses)
            }
            .forEach { db.reminderDao().deleteById(it.id) }
        db.demoMessageDao().clearAll()
        triggerRefresh()
    }

    suspend fun syncAutoRemindersFromCurrentMessages() = withContext(Dispatchers.IO) {
        purgeDemoDataIfLivePermissionGranted()
        val prefs = settingsStore.getSnapshot()
        if (!prefs.autoCreateReminders) return@withContext
        val rawList = if (provider.hasReadSmsPermission()) {
            provider.readAllMessages(limit = 500)
        } else {
            db.demoMessageDao().getAll().map {
                RawSms(it.id, it.threadId, it.address, it.body, it.timestamp, it.isIncoming, it.isRead)
            }
        }
        val rulesMap = db.senderRuleDao().getAll().associateBy { it.addressKey }
        for (raw in rawList) {
            if (!raw.isIncoming) continue
            val rule = rulesMap[normalizeAddress(raw.address)]
            if (rule?.isBlocked == true) continue
            val existing = db.reminderDao().getBySourceSmsId(raw.id)
            if (existing != null &&
                existing.sourceAddress != null &&
                normalizeAddress(existing.sourceAddress) == normalizeAddress(raw.address)
            ) continue
            val result = SmsClassifier.classify(
                address = raw.address,
                body = raw.body,
                timestampMillis = raw.timestamp,
                isKnownContact = resolveDisplayName(raw.address) != raw.address,
                isBlocked = false,
                manualOverride = rule?.categoryOverride
            )
            val parsed = result.parsedReminder ?: continue
            // Only auto-add future or very recent reminders (last 1 day onward)
            if (parsed.dueAtMillis > System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)) {
                db.reminderDao().insert(
                    ReminderEntity(
                        title = parsed.title,
                        details = parsed.details,
                        type = parsed.type,
                        dueAtMillis = parsed.dueAtMillis,
                        amountText = parsed.amountText,
                        referenceCode = parsed.referenceCode,
                        sourceSmsId = raw.id,
                        sourceAddress = raw.address,
                        isAutoGenerated = true
                    )
                )
            }
        }
    }

    suspend fun toggleStar(smsId: Long) = withContext(Dispatchers.IO) {
        val current = db.messageMetaDao().getById(smsId)
        val updated = (current ?: MessageMetaEntity(smsId = smsId)).copy(
            isStarred = !(current?.isStarred ?: false)
        )
        db.messageMetaDao().upsert(updated)
    }

    suspend fun setSenderCategoryOverride(address: String, category: SmsCategory) = withContext(Dispatchers.IO) {
        val key = normalizeAddress(address)
        val existing = db.senderRuleDao().getByKey(key)
        db.senderRuleDao().upsert(
            (existing ?: SenderRuleEntity(addressKey = key, displayAddress = address)).copy(
                categoryOverride = category,
                isBlocked = category == SmsCategory.BLOCKED,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun blockSender(address: String) = withContext(Dispatchers.IO) {
        val key = normalizeAddress(address)
        db.senderRuleDao().upsert(
            SenderRuleEntity(
                addressKey = key,
                displayAddress = address,
                categoryOverride = SmsCategory.BLOCKED,
                isBlocked = true,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun unblockSender(addressKey: String) = withContext(Dispatchers.IO) {
        val existing = db.senderRuleDao().getByKey(addressKey) ?: return@withContext
        db.senderRuleDao().upsert(
            existing.copy(
                isBlocked = false,
                categoryOverride = null,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun markThreadRead(threadId: Long) = withContext(Dispatchers.IO) {
        if (provider.hasReadSmsPermission()) {
            provider.markThreadRead(threadId)
        } else {
            db.demoMessageDao().markThreadRead(threadId)
        }
        settingsStore.setThreadMarkedUnread(threadId, false)
        triggerRefresh()
    }

    suspend fun markThreadUnread(threadId: Long): Boolean = withContext(Dispatchers.IO) {
        val updated = if (provider.hasReadSmsPermission()) {
            provider.markThreadUnread(threadId)
        } else {
            db.demoMessageDao().markThreadUnread(threadId) > 0
        }
        if (updated) {
            settingsStore.setThreadMarkedUnread(threadId, true)
            triggerRefresh()
        }
        updated
    }

    suspend fun getUnreadNudgeThreads(excludingThreadIds: Set<Long> = emptySet()): List<SmsThreadSummary> = withContext(Dispatchers.IO) {
        val prefs = settingsStore.getSnapshot()
        if (prefs.unreadNudgeIntervalHours <= 0) return@withContext emptyList()
        val allThreads = threadsFlow.first().filter { it.threadId !in excludingThreadIds }
        filterUnreadNudgeThreads(
            threads = allThreads,
            markedUnreadIds = prefs.markedUnreadThreadIds - excludingThreadIds,
            archivedIds = prefs.archivedThreadIds,
            includePersonal = prefs.unreadNudgeIncludePersonal
        )
    }

    fun filterUnreadNudgeThreads(
        threads: List<SmsThreadSummary>,
        markedUnreadIds: Set<Long>,
        archivedIds: Set<Long>,
        includePersonal: Boolean
    ): List<SmsThreadSummary> = threads.filter { thread ->
        thread.unreadCount > 0 &&
            thread.category != SmsCategory.BLOCKED &&
            thread.threadId !in archivedIds &&
            (
                thread.threadId in markedUnreadIds ||
                    (includePersonal && thread.category == SmsCategory.PERSONAL && !thread.hasOtp)
                )
    }

    suspend fun deleteSms(smsId: Long) = withContext(Dispatchers.IO) {
        if (provider.hasReadSmsPermission()) {
            provider.deleteSms(smsId)
        } else {
            db.demoMessageDao().deleteById(smsId)
        }
        db.messageMetaDao().deleteById(smsId)
        triggerRefresh()
    }

    suspend fun deleteThread(threadId: Long) = withContext(Dispatchers.IO) {
        if (provider.hasReadSmsPermission()) {
            provider.deleteThread(threadId)
        } else {
            db.demoMessageDao().deleteThread(threadId)
        }
        triggerRefresh()
    }

    suspend fun sendOrSimulateReply(
        threadId: Long,
        address: String,
        body: String,
        subscriptionId: Int? = null
    ): Result<Long> =
        withContext(Dispatchers.IO) {
            if (!SmsAddressHelper.isValidSendAddress(address)) {
                return@withContext Result.failure(IllegalArgumentException("Enter a valid phone number"))
            }
            val cleanBody = body.trim()
            if (cleanBody.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Message cannot be empty"))
            }
            if (provider.hasSendSmsPermission()) {
                val res = provider.sendSms(address, cleanBody, subscriptionId)
                triggerRefresh()
                res
            } else if (!provider.hasReadSmsPermission()) {
                // Demo mode only (before READ_SMS is granted)
                val cleanAddr = SmsAddressHelper.sanitizeForSend(address)
                val resolvedThreadId = if (threadId > 0L) threadId else provider.getOrCreateThreadId(cleanAddr)
                db.demoMessageDao().insert(
                    DemoMessageEntity(
                        threadId = resolvedThreadId,
                        address = cleanAddr,
                        body = cleanBody,
                        timestamp = System.currentTimeMillis(),
                        isIncoming = false,
                        isRead = true
                    )
                )
                triggerRefresh()
                Result.success(resolvedThreadId)
            } else {
                Result.failure(SecurityException("SMS send permission is required. Enable it in App info → Permissions."))
            }
        }

    suspend fun searchContactSuggestions(query: String, limit: Int = 20): List<ContactSuggestion> =
        withContext(Dispatchers.IO) {
            provider.searchContacts(query, limit)
        }

    suspend fun addReminder(
        title: String,
        details: String,
        type: ReminderType,
        dueAtMillis: Long,
        sourceSmsId: Long? = null,
        sourceAddress: String? = null
    ): Long = withContext(Dispatchers.IO) {
        db.reminderDao().insert(
            ReminderEntity(
                title = title,
                details = details,
                type = type,
                dueAtMillis = dueAtMillis,
                sourceSmsId = sourceSmsId,
                sourceAddress = sourceAddress,
                isAutoGenerated = false
            )
        )
    }

    suspend fun toggleReminderComplete(reminder: ReminderEntity) = withContext(Dispatchers.IO) {
        db.reminderDao().update(reminder.copy(isCompleted = !reminder.isCompleted))
    }

    suspend fun deleteReminder(id: Long) = withContext(Dispatchers.IO) {
        db.reminderDao().deleteById(id)
    }

    suspend fun addScheduledSms(
        recipientAddress: String,
        recipientName: String,
        body: String,
        scheduledAtMillis: Long
    ): ScheduledSmsEntity = withContext(Dispatchers.IO) {
        val item = ScheduledSmsEntity(
            recipientAddress = recipientAddress.trim(),
            recipientName = recipientName.trim(),
            body = body.trim(),
            scheduledAtMillis = scheduledAtMillis,
            status = ScheduledSmsStatus.PENDING
        )
        val id = db.scheduledSmsDao().insert(item)
        item.copy(id = id)
    }

    suspend fun cancelScheduledSms(item: ScheduledSmsEntity) = withContext(Dispatchers.IO) {
        db.scheduledSmsDao().update(item.copy(status = ScheduledSmsStatus.CANCELLED))
    }

    suspend fun deleteScheduledSms(id: Long) = withContext(Dispatchers.IO) {
        db.scheduledSmsDao().deleteById(id)
    }

    /**
     * Runs auto-clean rules on Promotions, OTPs, and Blocked messages.
     * Starred messages are always preserved.
     */
    suspend fun runAutoCleanup(): Int = withContext(Dispatchers.IO) {
        val settings = settingsStore.getSnapshot()
        val rules = settings.autoCleanRules
        val now = System.currentTimeMillis()
        val metas = db.messageMetaDao().getAll().associateBy { it.smsId }
        val senderRules = db.senderRuleDao().getAll()

        val rawList = if (provider.hasReadSmsPermission()) {
            provider.readAllMessages()
        } else {
            db.demoMessageDao().getAll().map {
                RawSms(it.id, it.threadId, it.address, it.body, it.timestamp, it.isIncoming, it.isRead)
            }
        }
        val enriched = enrichMessages(rawList, metas.values.toList(), senderRules)

        var deletedCount = 0
        for (msg in enriched) {
            if (msg.isStarred) continue
            val ageDays = TimeUnit.MILLISECONDS.toDays(now - msg.timestamp)
            val shouldDelete = when {
                msg.category == SmsCategory.BLOCKED && rules.blockedDays > 0 && ageDays >= rules.blockedDays -> true
                msg.isOtp && rules.otpDays > 0 && ageDays >= rules.otpDays -> true
                msg.category == SmsCategory.PROMOTIONS && rules.promoDays > 0 && ageDays >= rules.promoDays -> true
                else -> false
            }
            if (shouldDelete) {
                deleteSms(msg.id)
                deletedCount++
            }
        }
        settingsStore.setLastCleanupMillis(now)
        triggerRefresh()
        deletedCount
    }

    private fun enrichMessages(
        rawList: List<RawSms>,
        metas: List<MessageMetaEntity>,
        rules: List<SenderRuleEntity>
    ): List<SmsMessageModel> {
        val metaMap = metas.associateBy { it.smsId }
        val ruleMap = rules.associateBy { it.addressKey }

        return rawList.map { raw ->
            val displayName = resolveDisplayName(raw.address)
            val isKnownContact = displayName != raw.address
            val rule = ruleMap[normalizeAddress(raw.address)]
            val meta = metaMap[raw.id]
            val result = SmsClassifier.classify(
                address = raw.address,
                body = raw.body,
                timestampMillis = raw.timestamp,
                isKnownContact = isKnownContact,
                isBlocked = rule?.isBlocked == true,
                manualOverride = rule?.categoryOverride
            )
            val sendStatus = when {
                raw.isIncoming -> SmsSendStatus.NORMAL
                raw.smsType == Telephony.Sms.MESSAGE_TYPE_OUTBOX ||
                    raw.smsType == Telephony.Sms.MESSAGE_TYPE_QUEUED -> SmsSendStatus.SENDING
                raw.smsType == Telephony.Sms.MESSAGE_TYPE_FAILED -> SmsSendStatus.FAILED
                else -> SmsSendStatus.NORMAL
            }
            SmsMessageModel(
                id = raw.id,
                threadId = raw.threadId,
                address = raw.address,
                displayName = displayName,
                body = raw.body,
                timestamp = raw.timestamp,
                isIncoming = raw.isIncoming,
                isRead = raw.isRead,
                category = result.category,
                isStarred = meta?.isStarred == true,
                isOtp = meta?.isOtp == true || result.isOtp,
                otpCode = meta?.otpCode ?: result.otpCode,
                reminderType = result.parsedReminder?.type,
                sendStatus = sendStatus,
                subscriptionId = raw.subscriptionId
            )
        }
    }

    fun resolveDisplayName(address: String): String {
        val key = address.trim()
        if (contactNameCache.containsKey(key)) {
            return contactNameCache[key] ?: key
        }
        val resolved = provider.resolveContactName(key)
        contactNameCache[key] = resolved
        return resolved ?: key
    }
}
