package ir.hse.system.di

import android.content.Context
import ir.hse.system.core.auth.AuthManager
import ir.hse.system.core.bale.BaleBotManager
import ir.hse.system.core.insurance.InsuranceExpiryChecker
import ir.hse.system.core.data.repository.InsuranceRepository
import ir.hse.system.core.auth.SessionStore
import ir.hse.system.core.data.db.HseDatabase
import ir.hse.system.core.data.repository.BackupManager
import ir.hse.system.core.data.repository.ChecklistRepository
import ir.hse.system.core.data.repository.DefenseRepository
import ir.hse.system.core.data.repository.DocumentRepository
import ir.hse.system.core.data.repository.AccountRequestRepository
import ir.hse.system.core.data.repository.EnvironmentRepository
import ir.hse.system.core.data.repository.FireRepository
import ir.hse.system.core.data.repository.FmeaRepository
import ir.hse.system.core.data.repository.HseRepository
import ir.hse.system.core.data.repository.InstructionRepository
import ir.hse.system.core.data.repository.MedicalRepository
import ir.hse.system.core.data.repository.NotificationFacade
import ir.hse.system.core.data.repository.UserRepository
import ir.hse.system.core.notifications.NotificationHelper
import ir.hse.system.core.sync.Cloud
import ir.hse.system.core.sync.ConnectivityObserver
import ir.hse.system.core.sync.SyncEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** کانتینر وابستگی‌ها (DI سبک و بدون کتابخانه خارجی) */
class AppContainer private constructor(private val appContext: Context) {

    val context: Context get() = appContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val db: HseDatabase = HseDatabase.get(appContext)
    val session: SessionStore = SessionStore(appContext)
    val connectivity: ConnectivityObserver = ConnectivityObserver(appContext)
    val syncEngine: SyncEngine = SyncEngine(db, session, connectivity)
    val auth: AuthManager = AuthManager(db, session, syncEngine)

    private val notifier = NotificationFacade(db) { title, body ->
        NotificationHelper.show(appContext, title, body, alertsChannel = true)
    }

    val hseRepo = HseRepository(db, syncEngine, notifier)
    val medicalRepo = MedicalRepository(db, syncEngine)
    val fireRepo = FireRepository(db, syncEngine, notifier)
    val defenseRepo = DefenseRepository(db, syncEngine, notifier)
    val envRepo = EnvironmentRepository(db, syncEngine, notifier)
    val fmeaRepo = FmeaRepository(db, syncEngine, notifier)
    val insuranceRepo = InsuranceRepository(db, syncEngine, notifier)
    val insuranceChecker = InsuranceExpiryChecker(db, notifier)
    val baleBot = BaleBotManager(session, db, connectivity, scope = appScope)
    val requestRepo = AccountRequestRepository(db, syncEngine, auth)
    val checklistRepo = ChecklistRepository(db, syncEngine, notifier)
    val docRepo = DocumentRepository(db, syncEngine)
    val instructionRepo = InstructionRepository(db, syncEngine, notifier)
    val userRepo = UserRepository(db, syncEngine, auth)
    val backup = BackupManager(appContext, db)

    /** نخستین اجرا: ایجاد مدیر اولیه (حالت محلی) و شروع همگام‌سازی */
    fun initialize() {
        appScope.launch {
            auth.ensureBootstrap()
            syncEngine.start()
            try {
                insuranceChecker.checkAndNotify()
            } catch (e: Exception) {
                android.util.Log.w("AppContainer", "insurance check failed", e)
            }
            try {
                baleBot.startIfEnabled()
            } catch (e: Exception) {
                android.util.Log.w("AppContainer", "bale bot start failed", e)
            }
        }
    }

    fun onFcmToken(token: String) {
        appScope.launch {
            val userId = session.currentUserId() ?: return@launch
            db.userDao().updateFcmToken(userId, token)
            if (Cloud.configured) {
                try {
                    Cloud.db?.collection("users")?.document(userId)?.update("fcmToken", token)
                } catch (e: Exception) { }
            }
        }
    }

    companion object {
        @Volatile private var instance: AppContainer? = null

        fun get(context: Context): AppContainer = instance ?: synchronized(this) {
            instance ?: AppContainer(context.applicationContext).also { instance = it }
        }
    }
}
