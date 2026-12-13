package com.autoshoplist.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.autoshoplist.AutoShopListApp
import com.autoshoplist.data.Store
import com.autoshoplist.prefs.Ranker
import java.util.concurrent.TimeUnit

/**
 * Runs in the background every few hours. IKI publishes new deals on Mondays and MAXIMA on
 * Tuesdays; checking several times a day means the new list is ready soon after either store updates.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as AutoShopListApp
        val result = app.repository.refresh()
        if (result.errors.size == Store.entries.size) {
            // Both stores failed (no internet, site down): try again later with WorkManager's backoff.
            return if (runAttemptCount < 3) Result.retry() else Result.success()
        }

        val prefs = app.preferencesStore.load()
        if (result.storesWithNewDeals.isNotEmpty() && prefs.notificationsEnabled) {
            val forYou = Ranker.forYou(result.snapshot.deals, prefs)
            val picks = result.storesWithNewDeals.associateWith { store -> forYou.count { it.deal.store == store } }
            Notifier.notifyNewDeals(applicationContext, picks)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "weekly-deals-refresh"

        /** Runs the same background check once, right away. */
        fun runNow(context: Context) {
            WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<RefreshWorker>().build())
        }

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
