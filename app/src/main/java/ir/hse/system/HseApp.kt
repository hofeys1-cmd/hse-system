package ir.hse.system

import android.app.Application
import android.content.Context
import ir.hse.system.core.bale.BaleBotWorker
import ir.hse.system.core.insurance.InsuranceExpiryWorker
import ir.hse.system.core.notifications.NotificationHelper
import ir.hse.system.core.sync.Cloud
import ir.hse.system.core.sync.SyncWorker
import ir.hse.system.di.AppContainer
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.WorkManager

class HseApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer.get(this)
        NotificationHelper.createChannels(this)
        Cloud.init(this)
        container.initialize()
        SyncWorker.schedule(this)
        InsuranceExpiryWorker.schedule(this)
        BaleBotWorker.schedule(this)
    }
}
