package com.gl2027.antigvty01

import android.app.Application
import com.gl2027.antigvty01.data.db.AppDatabase
import com.gl2027.antigvty01.data.repository.AppRepository
import com.gl2027.antigvty01.data.repository.SettingsStore
import com.gl2027.antigvty01.notify.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GLApplication : Application() {
    val database by lazy { AppDatabase.getInstance(this) }
    val repository by lazy { AppRepository(database) }
    val settingsStore by lazy { SettingsStore(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.createChannels(this)
        ReminderScheduler.scheduleDailyEodSummary(this, hour = 19, minute = 0, enabled = true)
        appScope.launch {
            repository.seedDefaultRatesIfNeeded()
        }
    }
}
