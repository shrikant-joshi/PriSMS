package com.fortytwoquirks.prisms.receiver

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.provider.Telephony
import android.telephony.SubscriptionManager
import com.fortytwoquirks.prisms.data.SmsRepository
import com.fortytwoquirks.prisms.data.local.MessageMetaEntity
import com.fortytwoquirks.prisms.data.local.ReminderEntity
import com.fortytwoquirks.prisms.domain.SmsClassifier
import com.fortytwoquirks.prisms.notifications.NotificationHelper
import com.fortytwoquirks.prisms.worker.AlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private fun extractSubscriptionId(intent: Intent): Int? {
    val subId = intent.getIntExtra("subscription", SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        .takeIf { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID && it >= 0 }
        ?: intent.getIntExtra(SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX, SubscriptionManager.INVALID_SUBSCRIPTION_ID)
            .takeIf { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID && it >= 0 }
    return subId
}

/**
 * Primary receiver used when PriSMS IS the default SMS app.
 */
class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return

        val address = messages.first().originatingAddress.orEmpty().ifBlank { "Unknown" }
        val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
        val timestamp = messages.first().timestampMillis.takeIf { it > 0 } ?: System.currentTimeMillis()
        val subscriptionId = extractSubscriptionId(intent)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleIncomingSms(context, address, body, timestamp, subscriptionId, insertIntoProvider = true)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * Fallback receiver when user has NOT set PriSMS as default SMS app yet,
 * so OTP copy notifications still work smoothly while testing.
 */
class SmsReceivedFallbackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val repo = SmsRepository(context)
        if (repo.provider.isDefaultSmsApp()) return // Avoid duplicate handling with SMS_DELIVER

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return
        val address = messages.first().originatingAddress.orEmpty().ifBlank { "Unknown" }
        val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
        val timestamp = messages.first().timestampMillis.takeIf { it > 0 } ?: System.currentTimeMillis()
        val subscriptionId = extractSubscriptionId(intent)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleIncomingSms(context, address, body, timestamp, subscriptionId, insertIntoProvider = false)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

private suspend fun handleIncomingSms(
    context: Context,
    address: String,
    body: String,
    timestamp: Long,
    subscriptionId: Int?,
    insertIntoProvider: Boolean
) {
    val repo = SmsRepository(context)
    val settings = repo.settingsStore.getSnapshot()
    val displayName = repo.resolveDisplayName(address)
    val isKnownContact = displayName != address
    val rule = repo.db.senderRuleDao().getByKey(repo.normalizeAddress(address))

    val classification = SmsClassifier.classify(
        address = address,
        body = body,
        timestampMillis = timestamp,
        isKnownContact = isKnownContact,
        isBlocked = rule?.isBlocked == true,
        manualOverride = rule?.categoryOverride
    )

    val smsId = if (insertIntoProvider) {
        repo.provider.insertIncomingSms(address, body, timestamp, subscriptionId) ?: timestamp
    } else {
        timestamp
    }
    val threadId = repo.provider.getOrCreateThreadId(address)

    if (classification.isOtp) {
        repo.db.messageMetaDao().upsert(
            MessageMetaEntity(
                smsId = smsId,
                isStarred = false,
                isOtp = true,
                otpCode = classification.otpCode
            )
        )
    }

    val parsedReminder = classification.parsedReminder
    if (settings.autoCreateReminders && parsedReminder != null && parsedReminder.dueAtMillis > System.currentTimeMillis()) {
        val reminderId = repo.db.reminderDao().insert(
            ReminderEntity(
                title = parsedReminder.title,
                details = parsedReminder.details,
                type = parsedReminder.type,
                dueAtMillis = parsedReminder.dueAtMillis,
                amountText = parsedReminder.amountText,
                referenceCode = parsedReminder.referenceCode,
                sourceSmsId = smsId,
                sourceAddress = address,
                isAutoGenerated = true
            )
        )
        val saved = repo.db.reminderDao().getById(reminderId)
        if (saved != null) AlarmScheduler.scheduleReminder(context, saved)
    }

    NotificationHelper.showIncomingSmsNotification(
        context = context,
        smsId = smsId,
        threadId = threadId,
        address = address,
        displayName = displayName,
        body = body,
        category = classification.category,
        otpCode = classification.otpCode,
        parsedReminder = parsedReminder,
        prefs = settings.notificationPrefs,
        quickReplyPills = settings.quickReplyPills,
        use24Hour = NotificationHelper.resolveUse24Hour(context, settings.timeFormat)
    )
    repo.triggerRefresh()
}

/**
 * Mandatory Default SMS app MMS WAP Push receiver.
 */
class MmsWapPushDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Placeholder satisfying Android Default SMS role requirements.
    }
}

/**
 * Mandatory Default SMS app quick-respond service (e.g., reject call with SMS).
 */
class RespondViaMessageService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == "android.intent.action.RESPOND_VIA_MESSAGE") {
            val recipient = intent.data?.schemeSpecificPart?.substringBefore('?').orEmpty()
            val message = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (recipient.isNotBlank() && message.isNotBlank()) {
                val repo = SmsRepository(applicationContext)
                repo.provider.sendSms(recipient, message)
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }
}
