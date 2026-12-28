package ir.hse.system.core.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.hse.system.di.AppContainer
import java.util.concurrent.TimeUnit

/** Worker دوره‌ای برای همگام‌سازی خودکار پس از اتصال اینترنت (فقط در حالت ابری) */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!Cloud.configured) return Result.success()
        return try {
            AppContainer.get(applicationContext).syncEngine.syncNow()
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        fun schedule(context: Context) {
            if (!Cloud.configured) return
            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "hse_sync", ExistingPeriodicWorkPolicy.KEEP, request
            )
        }
    }
}
