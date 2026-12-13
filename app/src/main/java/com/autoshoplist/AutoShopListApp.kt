package com.autoshoplist

import android.app.Application
import android.app.NotificationManager
import android.app.job.JobScheduler
import android.os.Build
import com.autoshoplist.data.DealRepository
import com.autoshoplist.prefs.PreferencesStore

class AutoShopListApp : Application() {

    val repository: DealRepository by lazy { DealRepository(this) }
    val preferencesStore: PreferencesStore by lazy { PreferencesStore(this) }

    override fun onCreate() {
        super.onCreate()
        removeOldBackgroundWork()
    }

    /**
     * Deals are only downloaded while the app is open. Older versions had a background job and
     * notifications; remove whatever they left behind (the job, its database, the notification channel).
     */
    private fun removeOldBackgroundWork() {
        getSystemService(JobScheduler::class.java)?.let { scheduler ->
            // The old job lives in WorkManager's own namespace, which cancelAll() does not reach on Android 14+.
            if (Build.VERSION.SDK_INT >= 34) scheduler.cancelInAllNamespaces() else scheduler.cancelAll()
        }
        if (getDatabasePath("androidx.work.workdb").exists()) deleteDatabase("androidx.work.workdb")
        getSystemService(NotificationManager::class.java)?.run {
            cancelAll()
            deleteNotificationChannel("new_deals")
        }
    }
}
