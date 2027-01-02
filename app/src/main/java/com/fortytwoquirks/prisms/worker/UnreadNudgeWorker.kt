package com.fortytwoquirks.prisms.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fortytwoquirks.prisms.data.SmsRepository
import com.fortytwoquirks.prisms.notifications.NotificationHelper
import java.util.concurrent.TimeUnit

class UnreadNudgeWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val repo = SmsRepository(applicationContext)
            val prefs = repo.settingsStore.getSnapshot()
            if (prefs.unreadNudgeIntervalHours <= 0) {
                NotificationHelper.cancelUnreadNudge(applicationContext)
                return Result.success()
            }
            val matching = repo.getUnreadNudgeThreads()
            if (matching.isEmpty()) {
                NotificationHelper.cancelUnreadNudge(applicationContext)
            } else {
                NotificationHelper.showUnreadNudgeNotification(
                    context = applicationContext,
                    senderNames = matching.map { it.displayName },
                    totalCount = matching.size
                )
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "prisms_unread_nudge"

        fun syncSchedule(context: Context, intervalHours: Int) {
            val wm = WorkManager.getInstance(context)
            if (intervalHours <= 0) {
                wm.cancelUniqueWork(WORK_NAME)
                NotificationHelper.cancelUnreadNudge(context)
                return
            }
            val hours = intervalHours.coerceAtLeast(1).toLong()
            val request = PeriodicWorkRequestBuilder<UnreadNudgeWorker>(hours, TimeUnit.HOURS)
                .setInitialDelay(hours, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        suspend fun syncActiveNotification(
            context: Context,
            repo: SmsRepository,
            excludingThreadIds: Set<Long> = emptySet()
        ) {
            if (!NotificationHelper.isUnreadNudgeActive(context)) return
            val prefs = repo.settingsStore.getSnapshot()
            if (prefs.unreadNudgeIntervalHours <= 0) {
                NotificationHelper.cancelUnreadNudge(context)
                return
            }
            val remaining = repo.getUnreadNudgeThreads(excludingThreadIds = excludingThreadIds)
            if (remaining.isEmpty()) {
                NotificationHelper.cancelUnreadNudge(context)
            } else {
                NotificationHelper.showUnreadNudgeNotification(
                    context = context,
                    senderNames = remaining.map { it.displayName },
                    totalCount = remaining.size,
                    silent = true
                )
            }
        }
    }
}
