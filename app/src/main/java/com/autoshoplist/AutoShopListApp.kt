package com.autoshoplist

import android.app.Application
import android.app.NotificationManager
import com.autoshoplist.data.DealRepository
import com.autoshoplist.prefs.PreferencesStore
import com.autoshoplist.work.RefreshWorker

class AutoShopListApp : Application() {

    val repository: DealRepository by lazy { DealRepository(this) }
    val preferencesStore: PreferencesStore by lazy { PreferencesStore(this) }

    override fun onCreate() {
        super.onCreate()
        removeOldNotifications()
        RefreshWorker.schedule(this)
    }

    /** Version 1.0.0 had deal notifications; clear its leftover notification and channel. */
    private fun removeOldNotifications() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.cancelAll()
        manager.deleteNotificationChannel("new_deals")
    }
}
