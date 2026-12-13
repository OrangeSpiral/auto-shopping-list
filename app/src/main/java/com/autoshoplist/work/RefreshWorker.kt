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
import java.util.concurrent.TimeUnit

/**
 * Quietly downloads the latest deals twice a day so the list is ready when the app is opened.
 * IKI publishes new deals on Mondays and MAXIMA on Tuesdays. It only runs on Wi-Fi when the
 * battery is not low, and it never shows notifications. Opening the app also refreshes old data.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as AutoShopListApp
        val result = app.repository.refresh()
        if (result.errors.size == Store.entries.size) {
            // Both stores failed (no internet, site down): try again later with WorkManager's backoff.
            return if (runAttemptCount < 3) Result.retry() else Result.success()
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
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            // UPDATE replaces the schedule of older versions (every 6 hours, any network) in place.
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
