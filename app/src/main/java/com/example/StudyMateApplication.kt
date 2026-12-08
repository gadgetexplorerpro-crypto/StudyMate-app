package com.example

import android.app.Application
import com.example.billing.BillingManager
import com.example.data.backup.BackupAndExportManager
import com.example.data.local.StudyMateDatabase
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.StudyMateRepository
import com.example.notifications.ReminderNotificationHelper
import com.example.notifications.ReminderScheduler

class AppContainer(application: Application) {
    val database: StudyMateDatabase = StudyMateDatabase.getInstance(application)
    val repository: StudyMateRepository = StudyMateRepository(database)
    val preferences: PreferencesRepository = PreferencesRepository(application)
    val reminderScheduler: ReminderScheduler = ReminderScheduler(application)
    val billingManager: BillingManager = BillingManager(application)
    val backupManager: BackupAndExportManager = BackupAndExportManager(application, repository)

    init {
        ReminderNotificationHelper.ensureChannel(application)
        billingManager.connectAndRefresh()
    }
}

class StudyMateApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
