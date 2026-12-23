package com.smsrevival.app

import android.app.Application
import com.smsrevival.app.data.BackupManager
import com.smsrevival.app.data.SmsRepository
import com.smsrevival.app.notifications.NotificationHelper
import com.smsrevival.app.worker.AutoCleanupWorker

class SmsRevivalApp : Application() {
    lateinit var repository: SmsRepository
        private set

    lateinit var backupManager: BackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        repository = SmsRepository(this)
        backupManager = BackupManager(this, repository)
        NotificationHelper.createChannels(this)
        AutoCleanupWorker.scheduleDaily(this)
    }
}
