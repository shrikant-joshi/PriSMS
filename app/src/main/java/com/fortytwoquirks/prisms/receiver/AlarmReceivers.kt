package com.fortytwoquirks.prisms.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fortytwoquirks.prisms.data.SmsRepository
import com.fortytwoquirks.prisms.data.local.ScheduledSmsStatus
import com.fortytwoquirks.prisms.notifications.NotificationHelper
import com.fortytwoquirks.prisms.worker.AlarmScheduler
import com.fortytwoquirks.prisms.worker.AutoCleanupWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ScheduledSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduledId = intent.getLongExtra(AlarmScheduler.EXTRA_SCHEDULED_ID, -1L)
        if (scheduledId <= 0) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = SmsRepository(context)
                val item = repo.db.scheduledSmsDao().getById(scheduledId) ?: return@launch
                if (item.status != ScheduledSmsStatus.PENDING) return@launch

                val settings = repo.settingsStore.getSnapshot()
                val threadId = repo.provider.getOrCreateThreadId(item.recipientAddress)
                val result = repo.sendOrSimulateReply(threadId, item.recipientAddress, item.body)
                if (result.isSuccess) {
                    repo.db.scheduledSmsDao().update(item.copy(status = ScheduledSmsStatus.SENT))
                    NotificationHelper.showScheduledStatusNotification(
                        context = context,
                        recipient = item.recipientName.ifBlank { item.recipientAddress },
                        success = true,
                        detail = item.body,
                        enabled = settings.notificationPrefs.notifyScheduledStatus
                    )
                } else {
                    val err = result.exceptionOrNull()?.message ?: "Failed to send SMS"
                    repo.db.scheduledSmsDao().update(
                        item.copy(status = ScheduledSmsStatus.FAILED, errorMessage = err)
                    )
                    NotificationHelper.showScheduledStatusNotification(
                        context = context,
                        recipient = item.recipientName.ifBlank { item.recipientAddress },
                        success = false,
                        detail = err,
                        enabled = settings.notificationPrefs.notifyScheduledStatus
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = SmsRepository(context)
                val settings = repo.settingsStore.getSnapshot()
                val reminder = repo.db.reminderDao().getById(reminderId) ?: return@launch
                if (!reminder.isCompleted) {
                    NotificationHelper.showReminderNotification(
                        context = context,
                        reminder = reminder,
                        enabled = settings.notificationPrefs.notifyReminders,
                        smartNotifications = settings.notificationPrefs.smartNotifications,
                        use24Hour = NotificationHelper.resolveUse24Hour(context, settings.timeFormat)
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AutoCleanupWorker.scheduleDaily(context)
                val repo = SmsRepository(context)
                repo.db.scheduledSmsDao().getPending().forEach { sms ->
                    AlarmScheduler.scheduleSms(context, sms)
                }
                repo.db.reminderDao().getAll().filter { !it.isCompleted }.forEach { reminder ->
                    AlarmScheduler.scheduleReminder(context, reminder)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
