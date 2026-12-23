package com.fortytwoquirks.prisms.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.fortytwoquirks.prisms.data.local.ReminderEntity
import com.fortytwoquirks.prisms.data.local.ScheduledSmsEntity
import com.fortytwoquirks.prisms.receiver.ReminderAlarmReceiver
import com.fortytwoquirks.prisms.receiver.ScheduledSmsReceiver

object AlarmScheduler {

    const val EXTRA_SCHEDULED_ID = "extra_scheduled_id"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"

    fun scheduleSms(context: Context, sms: ScheduledSmsEntity) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = maxOf(sms.scheduledAtMillis, System.currentTimeMillis() + 5_000L)
        val pending = scheduledSmsPendingIntent(context, sms.id)
        scheduleExactOrFallback(alarmManager, triggerAt, pending)
    }

    fun cancelScheduledSms(context: Context, id: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(scheduledSmsPendingIntent(context, id))
    }

    fun scheduleReminder(context: Context, reminder: ReminderEntity) {
        if (reminder.isCompleted) return
        if (reminder.dueAtMillis <= System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = reminderPendingIntent(context, reminder.id)
        scheduleExactOrFallback(alarmManager, reminder.dueAtMillis, pending)
    }

    fun cancelReminder(context: Context, id: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(reminderPendingIntent(context, id))
    }

    private fun scheduleExactOrFallback(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    private fun scheduledSmsPendingIntent(context: Context, id: Long): PendingIntent {
        val intent = Intent(context, ScheduledSmsReceiver::class.java).apply {
            putExtra(EXTRA_SCHEDULED_ID, id)
        }
        return PendingIntent.getBroadcast(
            context,
            (20000 + id).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun reminderPendingIntent(context: Context, id: Long): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, id)
        }
        return PendingIntent.getBroadcast(
            context,
            (40000 + id).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
