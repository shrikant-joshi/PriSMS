package com.fortytwoquirks.prisms.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.fortytwoquirks.prisms.MainActivity
import com.fortytwoquirks.prisms.R
import com.fortytwoquirks.prisms.data.local.ReminderEntity
import com.fortytwoquirks.prisms.domain.DEFAULT_QUICK_REPLY_PILLS
import com.fortytwoquirks.prisms.domain.NotificationPreferences
import com.fortytwoquirks.prisms.domain.SmsCategory

object NotificationHelper {

    const val CHANNEL_PERSONAL = "personal_messages"
    const val CHANNEL_OTP = "otp_messages"
    const val CHANNEL_TRANSACTIONS = "transaction_messages"
    const val CHANNEL_PROMOTIONS = "promotional_messages"
    const val CHANNEL_REMINDERS = "reminders_channel"
    const val CHANNEL_SCHEDULED = "scheduled_status_channel"

    const val ACTION_COPY_OTP = "com.fortytwoquirks.prisms.ACTION_COPY_OTP"
    const val ACTION_DELETE_SMS = "com.fortytwoquirks.prisms.ACTION_DELETE_SMS"
    const val ACTION_MARK_READ = "com.fortytwoquirks.prisms.ACTION_MARK_READ"
    const val ACTION_BLOCK_SENDER = "com.fortytwoquirks.prisms.ACTION_BLOCK_SENDER"
    const val ACTION_QUICK_REPLY = "com.fortytwoquirks.prisms.ACTION_QUICK_REPLY"
    const val ACTION_REMIND_LATER = "com.fortytwoquirks.prisms.ACTION_REMIND_LATER"

    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_SMS_ID = "extra_sms_id"
    const val EXTRA_THREAD_ID = "extra_thread_id"
    const val EXTRA_ADDRESS = "extra_address"
    const val EXTRA_DISPLAY_NAME = "extra_display_name"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_OTP_CODE = "extra_otp_code"
    const val KEY_QUICK_REPLY = "key_quick_reply"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_OTP,
                context.getString(R.string.channel_otp),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Instant OTP alerts with Copy & Delete actions"
            },
            NotificationChannel(
                CHANNEL_PERSONAL,
                context.getString(R.string.channel_personal),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Personal messages from contacts and individuals"
            },
            NotificationChannel(
                CHANNEL_TRANSACTIONS,
                context.getString(R.string.channel_transactions),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Bank alerts, bookings, deliveries, and updates"
            },
            NotificationChannel(
                CHANNEL_PROMOTIONS,
                context.getString(R.string.channel_promotions),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Low-priority promotional messages"
                setSound(null, null)
                enableVibration(false)
            },
            NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.channel_reminders),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Bill due dates, travel, movies, and custom reminders"
            },
            NotificationChannel(
                CHANNEL_SCHEDULED,
                context.getString(R.string.channel_scheduled),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Delivery status for scheduled SMS"
            }
        )
        mgr.createNotificationChannels(channels)
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun isDialablePhoneNumber(address: String): Boolean {
        val digits = address.filter { it.isDigit() }
        return digits.length >= 7 && address.all { it.isDigit() || it == '+' || it == '-' || it == ' ' || it == '(' || it == ')' }
    }

    fun showIncomingSmsNotification(
        context: Context,
        smsId: Long,
        threadId: Long,
        address: String,
        displayName: String,
        body: String,
        category: SmsCategory,
        otpCode: String?,
        prefs: NotificationPreferences = NotificationPreferences(),
        quickReplyPills: List<String> = DEFAULT_QUICK_REPLY_PILLS
    ) {
        if (!canPostNotifications(context)) return
        if (category == SmsCategory.BLOCKED) return

        val isOtp = !otpCode.isNullOrBlank()
        // Check per-message-type toggles
        if (isOtp && !prefs.notifyOtp) return
        if (!isOtp) {
            when (category) {
                SmsCategory.PERSONAL -> if (!prefs.notifyPersonal) return
                SmsCategory.TRANSACTIONS -> if (!prefs.notifyTransactions) return
                SmsCategory.PROMOTIONS -> if (!prefs.notifyPromotions) return
                SmsCategory.BLOCKED -> return
            }
        }

        createChannels(context)
        val notificationId = ((smsId xor (threadId shl 8)).toInt() and 0x7FFFFFFF).coerceAtLeast(100)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_THREAD_ID, threadId)
            putExtra(EXTRA_ADDRESS, address)
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = when {
            isOtp -> CHANNEL_OTP
            category == SmsCategory.PERSONAL -> CHANNEL_PERSONAL
            category == SmsCategory.TRANSACTIONS -> CHANNEL_TRANSACTIONS
            else -> CHANNEL_PROMOTIONS
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)

        var actionsAdded = 0
        val maxActions = 3

        fun addMarkReadAction() {
            if (!prefs.actionMarkRead || actionsAdded >= maxActions) return
            val markReadIntent = Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_MARK_READ
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SMS_ID, smsId)
                putExtra(EXTRA_THREAD_ID, threadId)
            }
            val markReadPending = PendingIntent.getBroadcast(
                context,
                notificationId + 4,
                markReadIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Mark Read", markReadPending)
            actionsAdded++
        }

        fun addRemindLaterAction() {
            if (!prefs.actionRemindLater || actionsAdded >= maxActions) return
            val remindIntent = Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_REMIND_LATER
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SMS_ID, smsId)
                putExtra(EXTRA_THREAD_ID, threadId)
                putExtra(EXTRA_ADDRESS, address)
                putExtra(EXTRA_DISPLAY_NAME, displayName)
                putExtra(EXTRA_BODY, body)
            }
            val remindPending = PendingIntent.getBroadcast(
                context,
                notificationId + 6,
                remindIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Remind +1h", remindPending)
            actionsAdded++
        }

        fun addCallAction() {
            if (!prefs.actionCall || actionsAdded >= maxActions || !isDialablePhoneNumber(address)) return
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$address")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val dialPending = PendingIntent.getActivity(
                context,
                notificationId + 7,
                dialIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Call", dialPending)
            actionsAdded++
        }

        if (isOtp) {
            builder
                .setContentTitle("OTP: $otpCode • $displayName")
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)

            if (prefs.actionCopyOtp && actionsAdded < maxActions) {
                val copyIntent = Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                    action = ACTION_COPY_OTP
                    putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                    putExtra(EXTRA_OTP_CODE, otpCode)
                    putExtra(EXTRA_SMS_ID, smsId)
                    putExtra(EXTRA_THREAD_ID, threadId)
                }
                val copyPending = PendingIntent.getBroadcast(
                    context,
                    notificationId + 1,
                    copyIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, "Copy $otpCode", copyPending)
                actionsAdded++
            }

            if (prefs.actionDeleteOtp && actionsAdded < maxActions) {
                val deleteIntent = Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                    action = ACTION_DELETE_SMS
                    putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                    putExtra(EXTRA_SMS_ID, smsId)
                    putExtra(EXTRA_THREAD_ID, threadId)
                }
                val deletePending = PendingIntent.getBroadcast(
                    context,
                    notificationId + 2,
                    deleteIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, "Delete", deletePending)
                actionsAdded++
            }

            addMarkReadAction()
        } else {
            builder
                .setContentTitle(displayName)
                .setContentText(body)
                .setPriority(
                    if (category == SmsCategory.PERSONAL) NotificationCompat.PRIORITY_HIGH
                    else NotificationCompat.PRIORITY_DEFAULT
                )

            // Quick Reply action (RemoteInput + pill choices) for Personal / direct senders
            if (category == SmsCategory.PERSONAL && prefs.actionReply && actionsAdded < maxActions) {
                val remoteInputBuilder = RemoteInput.Builder(KEY_QUICK_REPLY)
                    .setLabel("Reply to $displayName...")
                if (prefs.actionQuickReplyPills) {
                    val choices = quickReplyPills
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .take(3)
                        .toTypedArray<CharSequence>()
                    if (choices.isNotEmpty()) {
                        remoteInputBuilder.setChoices(choices)
                    }
                }
                val replyIntent = Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                    action = ACTION_QUICK_REPLY
                    putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                    putExtra(EXTRA_ADDRESS, address)
                    putExtra(EXTRA_THREAD_ID, threadId)
                }
                val replyFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val replyPending = PendingIntent.getBroadcast(
                    context,
                    notificationId + 3,
                    replyIntent,
                    replyFlags
                )
                val replyAction = NotificationCompat.Action.Builder(0, "Reply", replyPending)
                    .addRemoteInput(remoteInputBuilder.build())
                    .build()
                builder.addAction(replyAction)
                actionsAdded++
            }

            addMarkReadAction()

            if (category == SmsCategory.PERSONAL) {
                addCallAction()
                addRemindLaterAction()
            } else {
                addRemindLaterAction()
                if (prefs.actionBlock && actionsAdded < maxActions) {
                    val blockIntent = Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                        action = ACTION_BLOCK_SENDER
                        putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                        putExtra(EXTRA_ADDRESS, address)
                    }
                    val blockPending = PendingIntent.getBroadcast(
                        context,
                        notificationId + 5,
                        blockIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    builder.addAction(0, "Block", blockPending)
                    actionsAdded++
                }
            }
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    fun showReminderNotification(
        context: Context,
        reminder: ReminderEntity,
        enabled: Boolean = true
    ) {
        if (!enabled || !canPostNotifications(context)) return
        createChannels(context)
        val notificationId = (50000 + reminder.id).toInt()
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setContentTitle("${reminder.type.label}: ${reminder.title}")
            .setContentText(reminder.details)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.details))
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun showScheduledStatusNotification(
        context: Context,
        recipient: String,
        success: Boolean,
        detail: String,
        enabled: Boolean = true
    ) {
        if (!enabled || !canPostNotifications(context)) return
        createChannels(context)
        val notificationId = (60000 + (System.currentTimeMillis() % 10000)).toInt()
        val notification = NotificationCompat.Builder(context, CHANNEL_SCHEDULED)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setContentTitle(if (success) "Scheduled SMS sent to $recipient" else "Scheduled SMS failed ($recipient)")
            .setContentText(detail)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
