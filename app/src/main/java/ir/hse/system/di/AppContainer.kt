package ir.hse.system.di

import android.content.Context
import ir.hse.system.core.auth.AuthManager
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
