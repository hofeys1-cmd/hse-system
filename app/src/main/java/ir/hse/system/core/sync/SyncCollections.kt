package ir.hse.system.core.sync

import ir.hse.system.core.data.db.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** نام مجموعه‌ها در Cloud Firestore (همان نام جداول محلی) */
object Collections {
    const val USERS = "users"
    const val HSE_REPORTS = "hse_reports"
    const val MEDICAL_RECORDS = "medical_records"
    const val FIRE_EQUIPMENT = "fire_equipment"
    const val FIRE_INSPECTIONS = "fire_inspections"
    const val DEFENSE_RECORDS = "defense_records"
    const val ENV_RECORDS = "environmental_records"
    const val FMEA_RISKS = "fmea_risks"
    const val INSURANCE_POLICIES = "insurance_policies"
    const val ACCOUNT_REQUESTS = "account_requests"
    const val CHECKLIST_TEMPLATES = "checklist_templates"
    const val CHECKLIST_ENTRIES = "checklist_entries"
    const val DOCUMENTS = "documents"
    const val INSTRUCTIONS = "instructions"
    const val INSTRUCTION_READS = "instruction_reads"
    const val ACTIVITY_LOGS = "activity_logs"
}

val syncJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
}

/** برچسب فارسی هر مجموعه (برای نمایش در وضعیت همگام‌سازی و سطل بازیافت) */
fun collectionLabel(name: String): String = when (name) {
    Collections.USERS -> "کاربران"
    Collections.HSE_REPORTS -> "گزارش‌های HSE"
    Collections.MEDICAL_RECORDS -> "بهداری"
    Collections.FIRE_EQUIPMENT -> "تجهیزات آتش‌نشانی"
    Collections.FIRE_INSPECTIONS -> "بازدید تجهیزات"
    Collections.DEFENSE_RECORDS -> "پدافند غیرعامل"
    Collections.ENV_RECORDS -> "محیط زیست"
    Collections.FMEA_RISKS -> "ارزیابی ریسک FMEA"
    Collections.INSURANCE_POLICIES -> "بیمه‌نامه‌ها"
    Collections.ACCOUNT_REQUESTS -> "درخواست‌های حساب کاربری"
    Collections.CHECKLIST_TEMPLATES -> "قالب چک‌لیست"
    Collections.CHECKLIST_ENTRIES -> "چک‌لیست‌های تکمیل‌شده"
    Collections.DOCUMENTS -> "اسناد"
    Collections.INSTRUCTIONS -> "دستورالعمل‌ها"
    Collections.INSTRUCTION_READS -> "مطالعه دستورالعمل‌ها"
    Collections.ACTIVITY_LOGS -> "تاریخچه فعالیت"
    else -> name
}

/**
 * آداپتور هر مجموعه برای موتور همگام‌سازی
 */
interface SyncCollection<T : Syncable> {
    val name: String

    /** سریال‌سازی برای ارسال به Firestore یا نگهداری در سطل بازیافت */
    fun serialize(entity: T): String

    fun deserialize(json: String): T?

    /** ذخیره رکوردهای دریافتی از سایر دستگاه‌ها */
    suspend fun upsertAllRemote(entities: List<T>)

    suspend fun setSyncState(id: String, state: String)

    /** رکوردهای محلی با تغییر اعمال‌نشده (PENDING / FAILED / CONFLICT) */
    suspend fun pendingList(): List<T>

    suspend fun allLocal(): List<T>

    suspend fun deleteLocal(id: String)

    suspend fun localById(id: String): T?
}

/** پیاده‌سازی عمومی برای مجموعه‌های ساده */
class GenericCollection<T : Syncable>(
    override val name: String,
    private val serializer: KSerializer<T>,
    private val upsert: suspend (List<T>) -> Unit,
    private val setState: suspend (String, String) -> Unit,
    private val pending: suspend () -> List<T>,
    private val all: suspend () -> List<T>,
    private val delete: suspend (String) -> Unit,
    private val byId: suspend (String) -> T?
) : SyncCollection<T> {
    override fun serialize(entity: T): String = syncJson.encodeToString(serializer, entity)
    override fun deserialize(json: String): T? =
        try { syncJson.decodeFromString(serializer, json) } catch (e: Exception) { null }
    override suspend fun upsertAllRemote(entities: List<T>) = upsert(entities)
    override suspend fun setSyncState(id: String, state: String) = setState(id, state)
    override suspend fun pendingList(): List<T> = pending()
    override suspend fun allLocal(): List<T> = all()
    override suspend fun deleteLocal(id: String) = delete(id)
    override suspend fun localById(id: String): T? = byId(id)
}

/**
 * مجموعه کاربران: هش رمز عبور هرگز ارسال نمی‌شود و هش محلی هنگام دریافت پروفایل از ابر حفظ می‌شود
 */
class UserCollection(private val db: HseDatabase) : SyncCollection<UserEntity> {
    override val name = Collections.USERS

    override fun serialize(entity: UserEntity): String {
        // فیلدهای رمز هرگز در سند ابری نوشته نمی‌شوند (حتی به‌صورت خالی)
        val obj = syncJson.parseToJsonElement(
            syncJson.encodeToString(UserEntity.serializer(), entity.copy(passwordHash = "", passwordSalt = ""))
        ).jsonObject
        val cleaned = JsonObject(obj.filterKeys { it != "passwordHash" && it != "passwordSalt" })
        return syncJson.encodeToString(JsonObject.serializer(), cleaned)
    }

    override fun deserialize(json: String): UserEntity? =
        try { syncJson.decodeFromString(UserEntity.serializer(), json) } catch (e: Exception) { null }

    override suspend fun upsertAllRemote(entities: List<UserEntity>) {
        val dao = db.userDao()
        for (incoming in entities) {
            val local = dao.byId(incoming.id)
            try {
                dao.upsert(
                    if (local != null) incoming.copy(
                        passwordHash = local.passwordHash, passwordSalt = local.passwordSalt
                    ) else incoming
                )
            } catch (e: Exception) {
                android.util.Log.w("UserCollection", "upsert user ${incoming.id} skipped", e)
            }
        }
    }

    override suspend fun setSyncState(id: String, state: String) = db.userDao().setSyncState(id, state)
    override suspend fun pendingList(): List<UserEntity> = emptyList()
    override suspend fun allLocal(): List<UserEntity> = emptyList()
    override suspend fun deleteLocal(id: String) = db.userDao().delete(id)
    override suspend fun localById(id: String): UserEntity? = db.userDao().byId(id)
}

object SyncRegistry {
    /** فهرست همه مجموعه‌های همگام‌شونده */
    fun all(db: HseDatabase): List<SyncCollection<Syncable>> {
        val h = db.hseDao(); val m = db.medicalDao(); val f = db.fireDao(); val d = db.defenseDao()
        val env = db.environmentDao()
        val fmea = db.fmeaDao()
        val ins = db.insuranceDao()
        val req = db.accountRequestDao()
        val c = db.checklistDao(); val doc = db.docDao(); val i = db.instructionDao()
        val list: List<SyncCollection<*>> = listOf(
            UserCollection(db),
            GenericCollection(Collections.HSE_REPORTS, HseReportEntity.serializer(), h::upsertAll, h::setSyncState, h::pending, h::all, h::delete, h::byId),
            GenericCollection(Collections.MEDICAL_RECORDS, MedicalRecordEntity.serializer(), m::upsertAll, m::setSyncState, m::pending, m::all, m::delete, m::byId),
            GenericCollection(Collections.FIRE_EQUIPMENT, FireEquipmentEntity.serializer(), f::upsertEquipmentAll, f::setEquipmentSyncState, f::pendingEquipment, f::allEquipment, f::deleteEquipment, f::equipmentById),
            GenericCollection(Collections.FIRE_INSPECTIONS, FireInspectionEntity.serializer(), f::upsertInspectionAll, f::setInspectionSyncState, f::pendingInspections, f::allInspections, f::deleteInspection, f::inspectionById),
            GenericCollection(Collections.DEFENSE_RECORDS, DefenseRecordEntity.serializer(), d::upsertAll, d::setSyncState, d::pending, d::all, d::delete, d::byId),
            GenericCollection(Collections.ENV_RECORDS, EnvironmentalRecordEntity.serializer(), env::upsertAll, env::setSyncState, env::pending, env::all, env::delete, env::byId),
            GenericCollection(Collections.FMEA_RISKS, FmeaRiskEntity.serializer(), fmea::upsertAll, fmea::setSyncState, fmea::pending, fmea::all, fmea::delete, fmea::byId),
            GenericCollection(Collections.INSURANCE_POLICIES, InsurancePolicyEntity.serializer(), ins::upsertAll, ins::setSyncState, ins::pending, ins::all, ins::delete, ins::byId),
            GenericCollection(Collections.ACCOUNT_REQUESTS, AccountRequestEntity.serializer(), req::upsertAll, req::setSyncState, req::pending, req::all, req::delete, req::byId),
            GenericCollection(Collections.CHECKLIST_TEMPLATES, ChecklistTemplateEntity.serializer(), c::upsertTemplates, c::setTemplateSyncState, c::pendingTemplates, c::allTemplates, c::deleteTemplate, c::templateById),
            GenericCollection(Collections.CHECKLIST_ENTRIES, ChecklistEntryEntity.serializer(), c::upsertEntries, c::setEntrySyncState, c::pendingEntries, c::allEntries, c::deleteEntry, c::entryById),
            GenericCollection(Collections.DOCUMENTS, DocumentEntity.serializer(), doc::upsertAll, doc::setSyncState, doc::pending, doc::all, doc::delete, doc::byId),
            GenericCollection(Collections.INSTRUCTIONS, InstructionEntity.serializer(), i::upsertAll, i::setSyncState, i::pending, i::all, i::delete, i::byId),
            GenericCollection(Collections.INSTRUCTION_READS, InstructionReadEntity.serializer(), i::upsertReads, i::setReadSyncState, i::pendingReads, i::allReads, i::deleteRead, i::readById)
        )
        @Suppress("UNCHECKED_CAST")
        return list as List<SyncCollection<Syncable>>
    }
}
