package com.fortytwoquirks.prisms.receiver

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.fortytwoquirks.prisms.data.SmsRepository
import com.fortytwoquirks.prisms.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, -1)
        val smsId = intent.getLongExtra(NotificationHelper.EXTRA_SMS_ID, -1L)
        val threadId = intent.getLongExtra(NotificationHelper.EXTRA_THREAD_ID, -1L)
        val address = intent.getStringExtra(NotificationHelper.EXTRA_ADDRESS).orEmpty()

        val repo = SmsRepository(context)
        val notifMgr = NotificationManagerCompat.from(context)

        when (intent.action) {
            NotificationHelper.ACTION_COPY_OTP -> {
                val otp = intent.getStringExtra(NotificationHelper.EXTRA_OTP_CODE).orEmpty()
                if (otp.isNotBlank()) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("OTP Code", otp))
                    Toast.makeText(context, "OTP $otp copied", Toast.LENGTH_SHORT).show()
                }
                if (notificationId != -1) notifMgr.cancel(notificationId)
                if (smsId > 0) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            repo.provider.markSmsRead(smsId)
                            repo.triggerRefresh()
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }

            NotificationHelper.ACTION_DELETE_SMS -> {
                if (notificationId != -1) notifMgr.cancel(notificationId)
                if (smsId > 0) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            repo.deleteSms(smsId)
                        } finally {
                            pending.finish()
                        }
                    }
                    Toast.makeText(context, "Message deleted", Toast.LENGTH_SHORT).show()
                }
            }

            NotificationHelper.ACTION_MARK_READ -> {
                if (notificationId != -1) notifMgr.cancel(notificationId)
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        if (threadId > 0) repo.markThreadRead(threadId)
                        else if (smsId > 0) repo.provider.markSmsRead(smsId)
                    } finally {
                        pending.finish()
                    }
                }
            }

            NotificationHelper.ACTION_BLOCK_SENDER -> {
                if (notificationId != -1) notifMgr.cancel(notificationId)
                if (address.isNotBlank()) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            repo.blockSender(address)
                        } finally {
                            pending.finish()
                        }
                    }
                    Toast.makeText(context, "Blocked $address", Toast.LENGTH_SHORT).show()
                }
            }

            NotificationHelper.ACTION_QUICK_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(NotificationHelper.KEY_QUICK_REPLY)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                if (notificationId != -1) notifMgr.cancel(notificationId)
                if (address.isNotBlank() && replyText.isNotBlank()) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            repo.sendOrSimulateReply(threadId, address, replyText)
                            if (threadId > 0) repo.markThreadRead(threadId)
                        } finally {
                            pending.finish()
                        }
                    }
                    Toast.makeText(context, "Reply sent to $address", Toast.LENGTH_SHORT).show()
                }
            }

            NotificationHelper.ACTION_REMIND_LATER -> {
                val displayName = intent.getStringExtra(NotificationHelper.EXTRA_DISPLAY_NAME).orEmpty().ifBlank { address }
                val body = intent.getStringExtra(NotificationHelper.EXTRA_BODY).orEmpty()
                val targetDueAt = intent.getLongExtra(NotificationHelper.EXTRA_REMIND_AT_MILLIS, -1L)
                    .takeIf { it > System.currentTimeMillis() }
                    ?: (System.currentTimeMillis() + 60L * 60L * 1000L)
                val label = intent.getStringExtra(NotificationHelper.EXTRA_REMIND_LABEL).orEmpty().ifBlank { "1 hour" }
                if (notificationId != -1) notifMgr.cancel(notificationId)
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val reminderId = repo.db.reminderDao().insert(
                            com.fortytwoquirks.prisms.data.local.ReminderEntity(
                                title = "Follow up: $displayName",
                                details = body.take(240),
                                type = com.fortytwoquirks.prisms.domain.ReminderType.CUSTOM,
                                dueAtMillis = targetDueAt,
                                sourceSmsId = smsId.takeIf { it > 0 },
                                sourceAddress = address.takeIf { it.isNotBlank() },
                                isAutoGenerated = false
                            )
                        )
                        val saved = repo.db.reminderDao().getById(reminderId)
                        if (saved != null) {
                            com.fortytwoquirks.prisms.worker.AlarmScheduler.scheduleReminder(context, saved)
                        }
                        repo.triggerRefresh()
                    } finally {
                        pending.finish()
                    }
                }
                Toast.makeText(context, "Reminder set ($label)", Toast.LENGTH_SHORT).show()
            }

            NotificationHelper.ACTION_COPY_VALUE -> {
                val value = intent.getStringExtra(NotificationHelper.EXTRA_COPY_VALUE).orEmpty()
                val label = intent.getStringExtra(NotificationHelper.EXTRA_COPY_LABEL).orEmpty().ifBlank { "Value" }
                if (value.isNotBlank()) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
                    Toast.makeText(context, "$label $value copied", Toast.LENGTH_SHORT).show()
                }
            }

            NotificationHelper.ACTION_STAR_SMS -> {
                if (smsId > 0) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val current = repo.db.messageMetaDao().getById(smsId)
                            val updated = (current ?: com.fortytwoquirks.prisms.data.local.MessageMetaEntity(smsId = smsId)).copy(
                                isStarred = true
                            )
                            repo.db.messageMetaDao().upsert(updated)
                            repo.triggerRefresh()
                        } finally {
                            pending.finish()
                        }
                    }
                    Toast.makeText(context, "Message starred", Toast.LENGTH_SHORT).show()
                }
            }

            NotificationHelper.ACTION_SNOOZE_REMINDER -> {
                val reminderId = intent.getLongExtra(NotificationHelper.EXTRA_REMINDER_ID, -1L)
                val targetDueAt = intent.getLongExtra(NotificationHelper.EXTRA_REMIND_AT_MILLIS, -1L)
                    .takeIf { it > System.currentTimeMillis() }
                    ?: (System.currentTimeMillis() + 60L * 60L * 1000L)
                val label = intent.getStringExtra(NotificationHelper.EXTRA_REMIND_LABEL).orEmpty().ifBlank { "1 hour" }
                if (notificationId != -1) notifMgr.cancel(notificationId)
                if (reminderId > 0) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val reminder = repo.db.reminderDao().getById(reminderId)
                            if (reminder != null && !reminder.isCompleted) {
                                val updated = reminder.copy(dueAtMillis = targetDueAt)
                                repo.db.reminderDao().update(updated)
                                com.fortytwoquirks.prisms.worker.AlarmScheduler.scheduleReminder(context, updated)
                                repo.triggerRefresh()
                            }
                        } finally {
                            pending.finish()
                        }
                    }
                    Toast.makeText(context, "Snoozed ($label)", Toast.LENGTH_SHORT).show()
                }
            }

            NotificationHelper.ACTION_COMPLETE_REMINDER -> {
                val reminderId = intent.getLongExtra(NotificationHelper.EXTRA_REMINDER_ID, -1L)
                if (notificationId != -1) notifMgr.cancel(notificationId)
                if (reminderId > 0) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val reminder = repo.db.reminderDao().getById(reminderId)
                            if (reminder != null && !reminder.isCompleted) {
                                repo.db.reminderDao().update(reminder.copy(isCompleted = true))
                                com.fortytwoquirks.prisms.worker.AlarmScheduler.cancelReminder(context, reminderId)
                                repo.triggerRefresh()
                            }
                        } finally {
                            pending.finish()
                        }
                    }
                    Toast.makeText(context, "Reminder marked done", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
