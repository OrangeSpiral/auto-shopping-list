package com.autoshoplist

import android.app.Application
import com.autoshoplist.data.DealRepository
import com.autoshoplist.prefs.PreferencesStore
import com.autoshoplist.work.Notifier
import com.autoshoplist.work.RefreshWorker

class AutoShopListApp : Application() {

    val repository: DealRepository by lazy { DealRepository(this) }
    val preferencesStore: PreferencesStore by lazy { PreferencesStore(this) }

    override fun onCreate() {
        super.onCreate()
        Notifier.createChannel(this)
        RefreshWorker.schedule(this)
    }
}
