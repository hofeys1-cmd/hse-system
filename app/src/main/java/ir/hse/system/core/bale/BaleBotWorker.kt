package ir.hse.system.core.bale

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.hse.system.di.AppContainer
import java.util.concurrent.TimeUnit

/**
 * بررسی دوره‌ای پیام‌های بله به‌عنوان پشتیبان حلقه زنده؛
 * پاسخ‌دهی بدون تأخیر نیازمند باز بودن برنامه یا Worker است (روی سرور رایگان، اجرای دائمی در پس‌زمینه تضمینی نیست).
 */
class BaleBotWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        AppContainer.get(applicationContext).baleBot.pollOnce()
        Result.success()
    } catch (e: Exception) {
        Log.w(TAG, "bale poll failed", e)
        Result.retry()
    }

    companion object {
        private const val TAG = "BaleBotWorker"
        private const val UNIQUE = "hse_bale_bot_poll"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<BaleBotWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
