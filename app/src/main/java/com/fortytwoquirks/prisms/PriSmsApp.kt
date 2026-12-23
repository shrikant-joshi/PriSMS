package com.fortytwoquirks.prisms

import android.app.Application
import com.fortytwoquirks.prisms.data.BackupManager
import com.fortytwoquirks.prisms.data.SmsRepository
import com.fortytwoquirks.prisms.notifications.NotificationHelper
import com.fortytwoquirks.prisms.worker.AutoCleanupWorker

class PriSmsApp : Application() {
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
