package ir.hse.system.core.sync

import android.util.Log
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import ir.hse.system.core.auth.SessionStore
import ir.hse.system.core.data.db.HseDatabase
import ir.hse.system.core.data.db.RecycleBinEntity
import ir.hse.system.core.data.db.SyncOpEntity
import ir.hse.system.core.data.db.Syncable
import ir.hse.system.core.data.model.SyncOpType
import ir.hse.system.core.data.model.SyncState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executors

data class SyncUiState(
    val cloudMode: Boolean = false,
    val syncing: Boolean = false,
    val online: Boolean = true,
    val pendingOps: Int = 0,
    val failedOps: Int = 0,
    val lastSyncAt: Long = 0,
    val lastError: String = ""
)

/**
 * موتور همگام‌سازی آفلاین/آنلاین
 *
 * ارسال (Outbox): هر تغییر محلی در جدول sync_ops ثبت می‌شود و پس از اتصال به اینترنت به Firestore ارسال می‌گردد.
 * دریافت (Real-time): برای هر مجموعه یک شنونده روی Firestore فعال است؛ تغییرات سایر دستگاه‌ها بلافاصله اعمال می‌شود.
 * تعارض: اگر رکورد سمت سرور پس از نسخه مبنای ویرایش محلی تغییر کرده باشد، نسخه محلی حفظ و با وضعیت
 *        CONFLICT برچسب می‌خورد؛ کاربر در صفحه «وضعیت همگام‌سازی» نسخه نهایی را انتخاب می‌کند.
 * حذف: رکوردهای حذف‌شده ابتدا به سطل بازیافت منتقل می‌شوند (۳۰ روز قابل بازیابی).
 */
class SyncEngine(
    private val db: HseDatabase,
    private val session: SessionStore,
    private val connectivity: ConnectivityObserver
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val drainMutex = Mutex()
    private val listenerExecutor = Executors.newSingleThreadExecutor()
    private val registrations = mutableListOf<ListenerRegistration>()
    private var drainJob: Job? = null

    val collections: List<SyncCollection<Syncable>> = SyncRegistry.all(db)

    private val _state = MutableStateFlow(SyncUiState(cloudMode = Cloud.configured))
    val state: StateFlow<SyncUiState> = _state.asStateFlow()

    fun collection(name: String): SyncCollection<Syncable>? =
        collections.firstOrNull { it.name == name }

    fun start() {
        _state.value = _state.value.copy(cloudMode = Cloud.configured)
        observeConnectivity()
        observeCounters()
        scope.launch {
            _state.update { it.copy(lastSyncAt = session.lastSyncAt.first()) }
            db.recycleBinDao().purgeOlderThan(System.currentTimeMillis() - RETENTION_MS)
            if (!Cloud.configured) return@launch
            // نخستین اجرای حالت ابری: داده‌های محلی موجود به ابر منتقل می‌شوند
            if (!session.cloudSeeded.first()) {
                seedLocalToCloud()
                session.setCloudSeeded()
            }
            startRealtimeListeners()
            observeAuth()
        }
    }

    private fun observeConnectivity() {
        scope.launch {
            connectivity.isOnline.collect { online ->
                _state.update { it.copy(online = online) }
                if (online) requestSync(delayMs = 500)
            }
        }
    }

    private fun observeCounters() {
        scope.launch {
            db.syncOpDao().observePendingCount().collect { pending ->
                _state.update { it.copy(pendingOps = pending) }
            }
        }
        scope.launch {
            db.syncOpDao().observeFailedCount().collect { failed ->
                _state.update { it.copy(failedOps = failed) }
            }
        }
    }

    /** با تغییر وضعیت ورود Firebase، شنونده‌ها از نو ثبت می‌شوند */
    private fun observeAuth() {
        val auth = Cloud.auth ?: return
        auth.addAuthStateListener { firebaseAuth ->
            scope.launch {
                if (firebaseAuth.currentUser != null) {
                    startRealtimeListeners()
                    requestSync(delayMs = 800)
                } else {
                    stopRealtimeListeners()
                }
            }
        }
    }

    // ---------------------------------------------------------------- ارسال

    /** ثبت تغییر در صف Outbox (فقط در حالت ابری) */
    suspend fun enqueueUpsert(
        collection: SyncCollection<in Syncable>, entity: Syncable, baseUpdatedAt: Long, force: Boolean = false
    ) {
        if (!Cloud.configured) return
        val payload = setJsonField(collection.serialize(entity), "syncState", SyncState.SYNCED.name)
        db.syncOpDao().enqueue(
            SyncOpEntity(
                id = UUID.randomUUID().toString(),
                collection = collection.name,
                entityId = entity.id,
                payloadJson = payload,
                opType = SyncOpType.UPSERT.name,
                baseUpdatedAt = baseUpdatedAt,
                createdAt = System.currentTimeMillis(),
                force = force
            )
        )
        requestSync()
    }

    suspend fun enqueueDelete(collectionName: String, entityId: String, baseUpdatedAt: Long) {
        if (!Cloud.configured) return
        db.syncOpDao().enqueue(
            SyncOpEntity(
                id = UUID.randomUUID().toString(),
                collection = collectionName,
                entityId = entityId,
                payloadJson = "",
                opType = SyncOpType.DELETE.name,
                baseUpdatedAt = baseUpdatedAt,
                createdAt = System.currentTimeMillis()
            )
        )
        requestSync()
    }

    /** همگام‌سازی با تأخیر کوتاه (ادغام چند تغییر پشت‌سرهم) */
    fun requestSync(delayMs: Long = 1500) {
        if (!Cloud.configured) return
        drainJob?.cancel()
        drainJob = scope.launch {
            delay(delayMs)
            drainOutbox()
        }
    }

    /** اجرای فوری همگام‌سازی (برای دکمه «همگام‌سازی اکنون») */
    suspend fun syncNow() = drainOutbox()

    /** ارسال همه عملیات صف به Firestore با کنترل تعارض و تلاش مجدد */
    private suspend fun drainOutbox() {
        if (!Cloud.configured) return
        if (!drainMutex.tryLock()) return
        try {
            if (Cloud.auth?.currentUser == null) return
            if (!connectivity.currentlyOnline()) return
            val firestore = Cloud.db ?: return
            _state.update { it.copy(syncing = true) }
            var lastError = ""
            val ops = db.syncOpDao().pending()
            try {
                for (op in ops) {
                    try {
                        val ref = firestore.collection(op.collection).document(op.entityId)
                        val server = ref.get(Source.SERVER).await()
                        val serverUpdatedAt = if (server.exists()) server.getLong("updatedAt") ?: 0L else -1L

                        if (op.opType == SyncOpType.UPSERT.name) {
                            var payload = syncJson.parseToJsonElement(op.payloadJson).jsonObject
                            val payloadUpdatedAt = payload["updatedAt"]?.jsonPrimitive?.longOrNull ?: 0L
                            if (!op.force && serverUpdatedAt > op.baseUpdatedAt && serverUpdatedAt != payloadUpdatedAt) {
                                conflict(op, lastErrorUpdate = { lastError = it })
                                continue
                            }
                            payload = FileSync.preparePayload(payload, op.collection, op.entityId)
                            ref.set(payload.toFirestoreMap()).await()
                        } else {
                            if (!op.force && serverUpdatedAt > op.baseUpdatedAt) {
                                conflict(op, lastErrorUpdate = { lastError = it })
                                continue
                            }
                            if (server.exists()) ref.delete().await()
                        }
                        db.syncOpDao().delete(op.id)
                        collection(op.collection)?.setSyncState(op.entityId, SyncState.SYNCED.name)
                    } catch (e: Exception) {
                        val stop = handleFailure(op, e)
                        if (stop is Stop) break
                        (stop as? Msg)?.let { lastError = it.text }
                    }
                }
            } finally {
                pushLogs(firestore)
                val now = System.currentTimeMillis()
                session.setLastSync(now)
                _state.update { it.copy(syncing = false, lastSyncAt = now, lastError = lastError) }
            }
        } finally {
            drainMutex.unlock()
        }
    }

    private suspend fun conflict(op: SyncOpEntity, lastErrorUpdate: (String) -> Unit) {
        collection(op.collection)?.setSyncState(op.entityId, SyncState.CONFLICT.name)
        db.syncOpDao().updateResult(
            op.id, op.attempts + 1, "CONFLICT: این رکورد توسط کاربر دیگری نیز ویرایش شده است", "FAILED"
        )
        lastErrorUpdate("تعارض در «${collectionLabel(op.collection)}»؛ برای تصمیم به صفحه وضعیت همگام‌سازی بروید")
    }

    /**
     * مدیریت خطای یک عملیات
     * @return Stop (بقیه صف متوقف شود) یا Msg (پیام خطا)
     */
    private suspend fun handleFailure(op: SyncOpEntity, e: Exception): Any {
        Log.w(TAG, "op ${op.collection}/${op.entityId} failed", e)
        val code = (e as? FirebaseFirestoreException)?.code
        return when {
            code == FirebaseFirestoreException.Code.UNAUTHENTICATED -> Stop
            code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                db.syncOpDao().updateResult(
                    op.id, op.attempts + 1,
                    "PERMISSION: قوانین امنیتی Firestore اجازه این تغییر را نمی‌دهند", "FAILED"
                )
                collection(op.collection)?.setSyncState(op.entityId, SyncState.FAILED.name)
                Msg("دسترسی غیرمجاز برای «${collectionLabel(op.collection)}»")
            }
            !connectivity.currentlyOnline() || e is IOException -> Stop
            else -> {
                val attempts = op.attempts + 1
                if (attempts >= MAX_ATTEMPTS) {
                    db.syncOpDao().updateResult(op.id, attempts, e.message ?: "خطای نامشخص", "FAILED")
                    collection(op.collection)?.setSyncState(op.entityId, SyncState.FAILED.name)
                } else {
                    db.syncOpDao().updateResult(op.id, attempts, e.message ?: "", "PENDING")
                }
                Msg(e.message ?: "خطای ارتباط با سرور")
            }
        }
    }

    private object Stop
    private data class Msg(val text: String)

    /** ارسال لاگ فعالیت‌های تأییدنشده (به‌صورت Batch) */
    private suspend fun pushLogs(firestore: com.google.firebase.firestore.FirebaseFirestore) {
        val uid = Cloud.auth?.currentUser?.uid ?: return
        val unsynced = db.logDao().unsyncedFor(uid)
        if (unsynced.isEmpty()) return
        for (chunk in unsynced.chunked(400)) {
            try {
                val batch = firestore.batch()
                chunk.forEach { entry ->
                    batch.set(
                        firestore.collection(Collections.ACTIVITY_LOGS).document(entry.id),
                        mapOf(
                            "id" to entry.id, "userId" to entry.userId, "userName" to entry.userName,
                            "action" to entry.action, "detail" to entry.detail, "timestamp" to entry.timestamp
                        )
                    )
                }
                batch.commit().await()
                db.logDao().markSynced(chunk.map { it.id })
            } catch (e: Exception) {
                Log.w(TAG, "pushLogs failed", e)
                return
            }
        }
    }

    /** انتقال رکوردهای محلی به ابر (فقط نخستین اجرای حالت ابری) */
    private suspend fun seedLocalToCloud() {
        for (c in collections) {
            for (entity in c.allLocal()) {
                try {
                    c.setSyncState(entity.id, SyncState.PENDING.name)
                    enqueueUpsert(c, entity, 0)
                } catch (e: Exception) {
                    Log.w(TAG, "seed ${c.name}/${entity.id}", e)
                }
            }
        }
    }

    // ---------------------------------------------------------------- دریافت

    fun startRealtimeListeners() {
        val firestore = Cloud.db ?: return
        stopRealtimeListeners()
        for (c in collections) {
            try {
                registrations += firestore.collection(c.name)
                    .addSnapshotListener(listenerExecutor) { snapshot, error ->
                        if (error != null) {
                            Log.w(TAG, "listen ${c.name}", error)
                            return@addSnapshotListener
                        }
                        val snap = snapshot ?: return@addSnapshotListener
                        scope.launch { applySnapshot(c, snap) }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "register ${c.name}", e)
            }
        }
        try {
            registrations += firestore.collection(Collections.ACTIVITY_LOGS)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(300)
                .addSnapshotListener(listenerExecutor) { snapshot, error ->
                    if (error != null || snapshot == null) {
                        if (error != null) Log.w(TAG, "listen activity_logs", error)
                        return@addSnapshotListener
                    }
                    val logs = snapshot.documents.mapNotNull { doc ->
                        try {
                            ir.hse.system.core.data.db.ActivityLogEntity(
                                id = doc.id,
                                userId = doc.getString("userId") ?: "",
                                userName = doc.getString("userName") ?: "",
                                action = doc.getString("action") ?: "",
                                detail = doc.getString("detail") ?: "",
                                timestamp = doc.getLong("timestamp") ?: 0L,
                                synced = true
                            )
                        } catch (e: Exception) {
                            null
                        }
                    }
                    if (logs.isNotEmpty()) scope.launch {
                        try { db.logDao().insertAll(logs) } catch (e: Exception) { Log.w(TAG, "insert logs", e) }
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "register activity_logs", e)
        }
    }

    fun stopRealtimeListeners() {
        synchronized(registrations) {
            registrations.forEach { runCatching { it.remove() } }
            registrations.clear()
        }
    }

    private suspend fun applySnapshot(c: SyncCollection<Syncable>, snapshot: com.google.firebase.firestore.QuerySnapshot) {
        for (change in snapshot.documentChanges) {
            val id = change.document.id
            try {
                if (change.type == DocumentChange.Type.REMOVED) {
                    // رکوردی که در این دستگاه ویرایش نشده باشد حذف می‌شود؛ در غیر این صورت نسخه محلی حفظ می‌شود
                    val local = c.localById(id) ?: continue
                    if (local.syncState == SyncState.SYNCED.name) c.deleteLocal(id)
                } else {
                    val data = change.document.data ?: continue
                    val json = setJsonField(
                        syncJson.encodeToString(JsonObject.serializer(), mapToJsonObject(data)),
                        "syncState", SyncState.SYNCED.name
                    )
                    val remote = c.deserialize(json) ?: continue
                    val local = c.localById(id)
                    when {
                        local == null -> c.upsertAllRemote(listOf(remote))
                        local.syncState == SyncState.SYNCED.name ->
                            if (remote.updatedAt >= local.updatedAt) c.upsertAllRemote(listOf(remote))
                        remote.updatedAt > local.updatedAt ->
                            c.setSyncState(id, SyncState.CONFLICT.name)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "apply ${c.name}/$id", e)
            }
        }
    }

    // ---------------------------------------------------------------- تعارض‌ها

    /** تلاش مجدد برای عملیات ناموفق غیرتعارضی */
    suspend fun retryFailed() {
        db.syncOpDao().retryFailedNonConflicts()
        requestSync(delayMs = 200)
    }

    /** رفع تعارض: نسخه این دستگاه جایگزین نسخه سرور شود */
    suspend fun resolveKeepMine(collectionName: String, entityId: String): Boolean {
        val c = collection(collectionName) ?: return false
        val local = c.localById(entityId) ?: return false
        db.syncOpDao().deleteAllFor(collectionName, entityId)
        c.setSyncState(entityId, SyncState.PENDING.name)
        enqueueUpsert(c, local, 0, force = true)
        return true
    }

    /** رفع تعارض: نسخه سرور جایگزین نسخه این دستگاه شود */
    suspend fun resolveTakeServer(collectionName: String, entityId: String): Boolean {
        val firestore = Cloud.db ?: return false
        val c = collection(collectionName) ?: return false
        return try {
            val snap = firestore.collection(collectionName).document(entityId).get(Source.SERVER).await()
            db.syncOpDao().deleteAllFor(collectionName, entityId)
            if (snap.exists()) {
                val json = setJsonField(
                    syncJson.encodeToString(JsonObject.serializer(), mapToJsonObject(snap.data ?: emptyMap())),
                    "syncState", SyncState.SYNCED.name
                )
                val remote = c.deserialize(json) ?: return false
                c.upsertAllRemote(listOf(remote))
            } else {
                c.deleteLocal(entityId)
            }
            c.setSyncState(entityId, SyncState.SYNCED.name)
            true
        } catch (e: Exception) {
            Log.w(TAG, "resolveTakeServer", e)
            false
        }
    }

    // ---------------------------------------------------------------- سطل بازیافت

    /** انتقال رکورد به سطل بازیافت (۳۰ روز قابل بازیابی) */
    suspend fun moveToRecycleBin(
        collectionName: String, entityId: String, deletedBy: String, deletedByName: String
    ) {
        val collection = collection(collectionName) ?: return
        val entity = collection.localById(entityId) ?: return
        db.recycleBinDao().insert(
            RecycleBinEntity(
                id = UUID.randomUUID().toString(),
                collection = collectionName,
                entityId = entityId,
                title = extractTitle(entity),
                payloadJson = collection.serialize(entity),
                deletedAt = System.currentTimeMillis(),
                deletedBy = deletedBy,
                deletedByName = deletedByName
            )
        )
        collection.deleteLocal(entityId)
        enqueueDelete(collectionName, entityId, entity.updatedAt)
    }

    /** بازیابی رکورد از سطل بازیافت */
    suspend fun restoreFromRecycleBin(binId: String): Boolean {
        val item = db.recycleBinDao().byId(binId) ?: return false
        val collection = collection(item.collection) ?: return false
        val entity = collection.deserialize(item.payloadJson) ?: return false
        val restored = bumpVersion(entity, System.currentTimeMillis())
        collection.upsertAllRemote(listOf(restored))
        enqueueUpsert(collection, restored, 0, force = true)
        db.recycleBinDao().delete(binId)
        return true
    }

    private fun extractTitle(entity: Syncable): String = when (entity) {
        is ir.hse.system.core.data.db.UserEntity -> entity.fullName
        is ir.hse.system.core.data.db.HseReportEntity -> entity.title
        is ir.hse.system.core.data.db.MedicalRecordEntity -> entity.personName
        is ir.hse.system.core.data.db.FireEquipmentEntity -> entity.name
        is ir.hse.system.core.data.db.FireInspectionEntity -> entity.equipmentName
        is ir.hse.system.core.data.db.DefenseRecordEntity -> entity.title
        is ir.hse.system.core.data.db.EnvironmentalRecordEntity -> entity.title
        is ir.hse.system.core.data.db.FmeaRiskEntity -> "${entity.worksheetNo} - ${entity.failureMode}"
        is ir.hse.system.core.data.db.InsurancePolicyEntity -> "${entity.companyName} - ${entity.policyNumber}"
        is ir.hse.system.core.data.db.ChecklistTemplateEntity -> entity.title
        is ir.hse.system.core.data.db.ChecklistEntryEntity -> entity.templateTitle
        is ir.hse.system.core.data.db.DocumentEntity -> "${entity.docNumber} - ${entity.title}"
        is ir.hse.system.core.data.db.InstructionEntity -> "${entity.code} - ${entity.title}"
        is ir.hse.system.core.data.db.InstructionReadEntity -> entity.instructionCode
        is ir.hse.system.core.data.db.AccountRequestEntity -> "درخواست ${entity.username}"
        else -> entity.id
    }

    private fun bumpVersion(entity: Syncable, time: Long): Syncable = when (entity) {
        is ir.hse.system.core.data.db.HseReportEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.MedicalRecordEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.FireEquipmentEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.FireInspectionEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.DefenseRecordEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.EnvironmentalRecordEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.FmeaRiskEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.InsurancePolicyEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.ChecklistTemplateEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.ChecklistEntryEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.DocumentEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.InstructionEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.InstructionReadEntity -> entity.copy(updatedAt = time)
        is ir.hse.system.core.data.db.UserEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        is ir.hse.system.core.data.db.AccountRequestEntity -> entity.copy(updatedAt = time, version = entity.version + 1)
        else -> entity
    }

    companion object {
        private const val TAG = "SyncEngine"
        const val MAX_ATTEMPTS = 8
        const val RETENTION_MS = 30L * 86_400_000L
    }
}
