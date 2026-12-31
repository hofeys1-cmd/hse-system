package ir.hse.system.core.insurance

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.hse.system.di.AppContainer
import java.util.concurrent.TimeUnit

/** بررسی روزانه انقضای بیمه‌نامه‌ها در پس‌زمینه */
class InsuranceExpiryWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        AppContainer.get(applicationContext).insuranceChecker.checkAndNotify()
        Result.success()
    } catch (e: Exception) {
        Log.w(TAG, "insurance expiry check failed", e)
        Result.retry()
    }

    companion object {
        private const val TAG = "InsuranceExpiryWorker"
        private const val UNIQUE = "hse_insurance_expiry_daily"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<InsuranceExpiryWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
