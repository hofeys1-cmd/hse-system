package ir.hse.system.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ir.hse.system.core.data.model.SyncState
import ir.hse.system.core.fmea.FmeaScoring
import kotlinx.serialization.Serializable

/** رابط مشترک همه رکوردهای همگام‌شونده */
interface Syncable {
    val id: String
    val createdAt: Long
    val updatedAt: Long
    val createdBy: String
    val syncState: String
    val version: Long
}

/*
 * نکته امنیتی: passwordHash و passwordSalt فقط در دیتابیس محلی دستگاه نگهداری می‌شوند
 * و هرگز به Cloud Firestore ارسال نمی‌شوند (مدیریت کاربران ابری از طریق Cloud Functions انجام می‌شود).
 */
@Serializable
@Entity(tableName = "users", indices = [Index(value = ["username"], unique = true)])
data class UserEntity(
    @PrimaryKey override val id: String,
    val username: String,
    val fullName: String,
    val phone: String = "",
    val email: String = "",
    val role: String,
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val enabled: Boolean = true,
    val mustChangePassword: Boolean = false,
    val lastLoginAt: Long = 0,
    val fcmToken: String = "",
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String = "",
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
@Entity(tableName = "hse_reports")
data class HseReportEntity(
    @PrimaryKey override val id: String,
    val type: String,           // HseReportType
    val title: String,
    val description: String = "",
    val location: String = "",
    val severity: String,       // Severity
    val status: String,         // HseStatus
    val actionTaken: String = "",
    val assigneeId: String = "",
    val assigneeName: String = "",
    val dueDate: Long = 0,
    val imagePath: String = "",
    val imageUrl: String = "",
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
@Entity(tableName = "medical_records")
data class MedicalRecordEntity(
    @PrimaryKey override val id: String,
    val type: String,           // MedicalType
    val personName: String,
    val description: String = "",
    val treatment: String = "",
    val itemsUsed: String = "",
    val followUpDate: Long = 0,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
@Entity(tableName = "fire_equipment")
data class FireEquipmentEntity(
    @PrimaryKey override val id: String,
    val name: String,
    val type: String,           // FireEquipmentType
    val location: String = "",
    val status: String,         // FireStatus
    val lastServiceDate: Long = 0,
    val nextServiceDate: Long = 0,
    val notes: String = "",
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
@Entity(tableName = "fire_inspections")
data class FireInspectionEntity(
    @PrimaryKey override val id: String,
    val equipmentId: String,
    val equipmentName: String,
    val date: Long,
    val result: String,         // PASS / FAIL
    val deficiencies: String = "",
    val inspectorName: String = "",
    val newStatus: String = "",
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
@Entity(tableName = "defense_records")
data class DefenseRecordEntity(
    @PrimaryKey override val id: String,
    val type: String,           // DefenseType
    val title: String,
    val description: String = "",
    val status: String,         // HseStatus
    val dueDate: Long = 0,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
@Entity(tableName = "environmental_records")
data class EnvironmentalRecordEntity(
    @PrimaryKey override val id: String,
    val type: String,           // EnvironmentalType
    val title: String,
    val description: String = "",
    val location: String = "",
    val parameter: String = "",         // شاخص/پارامتر پایش (مثلاً COD، NOx، PM، صدا)
    val measuredValue: String = "",     // مقدار اندازه‌گیری‌شده
    val standardLimit: String = "",     // حد مجاز قانونی/استاندارد
    val severity: String = "MEDIUM",    // Severity
    val status: String = "OPEN",        // HseStatus
    val actionTaken: String = "",
    val dueDate: Long = 0,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
data class ChecklistAnswer(val item: String, val ok: Boolean?, val note: String = "")

@Serializable
@Entity(tableName = "checklist_templates")
data class ChecklistTemplateEntity(
    @PrimaryKey override val id: String,
    val title: String,
    val category: String = "",
    val itemsJson: String,      // JSON: List<String>
    val active: Boolean = true,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
@Entity(tableName = "checklist_entries")
data class ChecklistEntryEntity(
    @PrimaryKey override val id: String,
    val templateId: String,
    val templateTitle: String,
    val category: String = "",
    val answersJson: String,    // JSON: List<ChecklistAnswer>
    val imagePathsJson: String = "[]",
    val imageUrlsJson: String = "[]",
    val note: String = "",
    val completedById: String,
    val completedByName: String,
    val submittedAt: Long,
    val approvalStatus: String, // ApprovalStatus
    val approvedByName: String = "",
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey override val id: String,
    val docNumber: String,
    val title: String,
    val category: String = "",
    val docVersion: String = "1.0",
    val issueDate: Long = 0,
    val reviewDate: Long = 0,
    val status: String,         // DocStatus
    val filePath: String = "",  // مسیر محلی پیوست
    val fileUrl: String = "",   // آدرس ابری پیوست برای سایر دستگاه‌ها
    val notes: String = "",
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Serializable
@Entity(tableName = "instructions")
data class InstructionEntity(
    @PrimaryKey override val id: String,
    val code: String,
    val title: String,
    val category: String = "",
    val docVersion: String = "1.0",
    val validUntil: Long = 0,
    val summary: String = "",
    val body: String = "",
    val filePath: String = "",
    val fileUrl: String = "",
    val published: Boolean = false,
    // فیلدهای قالب مستندات (بخش‌های ۱ تا ۷ و فراداده)
    val keywords: String = "",
    val purpose: String = "",
    val scope: String = "",
    val referencesText: String = "",
    val definitionsText: String = "",
    val responsibilitiesText: String = "",
    val procedureText: String = "",
    val attachmentsText: String = "",
    val revisionNote: String = "ایجاد مدرک",
    val approvalStatus: String = "DRAFT",
    val approvedBy: String = "",
    val approvedById: String = "",
    val approvedAt: Long = 0,
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable {
    /** مهر تأیید سبز فقط برای دستورالعمل تأییدشده توسط مدیر درج می‌شود */
    val isApproved: Boolean
        get() = approvalStatus == ir.hse.system.core.data.model.InstructionStatus.APPROVED.name && approvedAt > 0
}

@Serializable
@Entity(tableName = "instruction_reads", indices = [Index("instructionId"), Index("userId")])
data class InstructionReadEntity(
    @PrimaryKey override val id: String,
    val instructionId: String,
    val instructionCode: String = "",
    val userId: String,
    val userName: String,
    val readAt: Long,
    override val createdAt: Long = readAt,
    override val updatedAt: Long = readAt,
    override val createdBy: String = userId,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

@Entity(tableName = "activity_logs", indices = [Index("timestamp")])
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val userName: String,
    val action: String,
    val detail: String = "",
    val timestamp: Long,
    val synced: Boolean = false
)

@Entity(tableName = "sync_ops", indices = [Index("createdAt")])
data class SyncOpEntity(
    @PrimaryKey val id: String,
    val collection: String,     // Firestore collection name
    val entityId: String,
    val payloadJson: String,
    val opType: String,         // SyncOpType
    val baseUpdatedAt: Long,    // نسخه سروری که این ویرایش بر مبنای آن انجام شده
    val createdAt: Long,
    val attempts: Int = 0,
    val lastError: String = "",
    val state: String = "PENDING",
    val force: Boolean = false  // رفع تعارض: نسخه محلی جایگزین سرور شود
)

@Serializable
@Entity(tableName = "notifications", indices = [Index("createdAt")])
data class NotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String = "",
    val type: String = "GENERAL",
    val relatedId: String = "",
    val createdAt: Long,
    val read: Boolean = false
)

/** سطل بازیافت: رکوردهای حذف‌شده تا ۳۰ روز قابل بازیابی هستند */
@Entity(tableName = "recycle_bin", indices = [Index("deletedAt")])
data class RecycleBinEntity(
    @PrimaryKey val id: String,
    val collection: String,
    val entityId: String,
    val title: String,
    val payloadJson: String,
    val deletedAt: Long,
    val deletedBy: String,
    val deletedByName: String
)

/*
 * درخواست حساب کاربری / بازیابی رمز که از صفحه ورود ثبت می‌شود و مدیر کل سیستم آن را بررسی می‌کند.
 * نکته امنیتی: هیچ رمز یا رمز موقتی در این رکورد ذخیره یا به ابر ارسال نمی‌شود؛ رمز موقت فقط پس از
 * تأیید مدیر تولید و یک‌بار به او نمایش داده می‌شود.
 */
@Serializable
@Entity(tableName = "account_requests")
data class AccountRequestEntity(
    @PrimaryKey override val id: String,
    val kind: String = "ACCOUNT",           // RequestKind: ACCOUNT | PASSWORD_RESET
    val fullName: String,
    val username: String,
    val phone: String = "",
    val requestedRole: String = "USER",
    val note: String = "",
    val status: String = "PENDING",         // RequestStatus: PENDING | APPROVED | REJECTED
    val reviewNote: String = "",
    val reviewedBy: String = "",
    val reviewedByName: String = "",
    val reviewedAt: Long = 0,
    val linkedUserId: String = "",
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String = "",
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

/*
 * کاربرگ ارزیابی ریسک FMEA (مطابق AIAG-VDA 2019 / IEC 60812 / ISO 45001 / ISO 14001)
 * هر ردیف یک حالت خرابی برای یک گام فرایند/تجهیز است و می‌تواند هم‌زمان ریسک ایمنی، بهداشت و
 * جنبه زیست‌محیطی را پوشش دهد. اولویت اقدام (AP) و RPN به‌صورت محاسبه‌شده از امتیازها به دست می‌آیند.
 */
@Serializable
@Entity(tableName = "fmea_risks", indices = [Index("worksheetNo"), Index("updatedAt")])
data class FmeaRiskEntity(
    @PrimaryKey override val id: String,
    val worksheetNo: String = "",             // شماره کاربرگ
    val processStep: String = "",             // گام فرایند / واحد
    val equipment: String = "",               // تجهیز / ماشین
    val function: String = "",                // وظیفه / کارکرد
    val failureMode: String = "",             // حالت خرابی
    val failureEffect: String = "",           // اثر خرابی
    val severity: Int = 1,                    // شدت ۱ تا ۱۰
    val failureCause: String = "",            // علت خرابی
    val occurrence: Int = 1,                  // وقوع ۱ تا ۱۰
    val preventionControl: String = "",       // کنترل پیشگیرانه فعلی
    val detectionControl: String = "",        // کنترل کشفی فعلی
    val detection: Int = 10,                  // کشف ۱ تا ۱۰
    val riskTypes: String = "SAFETY",         // SAFETY,HEALTH,ENVIRONMENT
    val aspectCategory: String = "",          // دسته جنبه زیست‌محیطی
    val environmentalAspect: String = "",     // جنبه زیست‌محیطی
    val environmentalImpact: String = "",     // پیامد زیست‌محیطی
    val environmentalSignificant: Boolean = false,
    val environmentalCriteria: String = "",   // معیارهای اهمیت جنبه
    val recommendedAction: String = "",       // اقدام اصلاحی پیشنهادی
    val responsiblePerson: String = "",       // مسئول اقدام
    val targetDate: Long = 0,                 // مهلت اقدام
    val actionStatus: String = "OPEN",        // FmeaActionStatus
    val actionTaken: String = "",             // اقدام انجام‌شده
    val residualSeverity: Int = 0,            // شدت پس از اقدام (۰ = ارزیابی نشده)
    val residualOccurrence: Int = 0,
    val residualDetection: Int = 0,
    val remarks: String = "",                 // ملاحظات
    val assessorName: String = "",            // ارزیاب
    val teamMembers: String = "",             // اعضای تیم ارزیابی
    val assessmentDate: Long = 0,             // تاریخ ارزیابی
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String,
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable {
    val rpn: Int get() = FmeaScoring.rpn(severity, occurrence, detection)
    val actionPriority: String get() = FmeaScoring.actionPriority(severity, occurrence, detection).name
    val residualRpn: Int? get() = FmeaScoring.residualRpn(residualSeverity, residualOccurrence, residualDetection)
    val residualActionPriority: String? get() = FmeaScoring.residualActionPriority(residualSeverity, residualOccurrence, residualDetection)?.name
    val riskTypeList: List<String> get() = riskTypes.split(',').map { it.trim() }.filter { it.isNotEmpty() }
}

/*
 * بیمه‌نامه پیمانکاران و مجتمع
 * هر رکورد یک بیمه‌نامه را نگهداری می‌کند؛ تمدید با به‌روزرسانی همان رکورد (افزایش renewalCount و
 * ثبت expiryDate قبلی) انجام می‌شود تا تاریخچه تمدید و هشدارها حفظ شوند.
 */
@Serializable
@Entity(tableName = "insurance_policies", indices = [Index("expiryDate"), Index("updatedAt")])
data class InsurancePolicyEntity(
    @PrimaryKey override val id: String,
    val ownerType: String = "CONTRACTOR",       // InsuranceOwnerType: CONTRACTOR | COMPLEX
    val companyName: String = "",               // نام پیمانکار یا مجتمع
    val policyNumber: String = "",              // شماره بیمه‌نامه
    val insurerName: String = "",               // شرکت بیمه‌گر
    val policyType: String = "LIABILITY",       // InsurancePolicyType
    val subject: String = "",                   // موضوع / شرح پوشش
    val coverageAmount: String = "",            // مبلغ پوشش (ریال)
    val premiumAmount: String = "",             // حق بیمه (ریال)
    val startDate: Long = 0,                    // شروع اعتبار
    val expiryDate: Long = 0,                   // پایان اعتبار (مبنای هشدارها)
    val contactPerson: String = "",             // رابط بیمه‌نامه
    val contactPhone: String = "",
    val notes: String = "",
    val renewalCount: Int = 0,                  // تعداد تمدیدها
    val previousExpiryDate: Long = 0,           // تاریخ انقضای دوره قبل
    val lastRenewedAt: Long = 0,
    val lastRenewedBy: String = "",
    override val createdAt: Long,
    override val updatedAt: Long,
    override val createdBy: String = "",
    override val syncState: String = SyncState.SYNCED.name,
    override val version: Long = 1
) : Syncable

/**
 * دفتر محلی هشدارهای ارسال‌شده (فقط روی همین دستگاه؛ همگام نمی‌شود و در پشتیبان‌گیری نیست).
 * کلید یکتا: policyId|expiryDate|stage — با تمدید بیمه‌نامه، expiryDate عوض می‌شود و هشدارهای دوره جدید از نو فعال می‌شوند.
 */
@Entity(tableName = "insurance_alert_log")
data class InsuranceAlertEntity(
    @PrimaryKey val alertKey: String,
    val policyId: String,
    val stage: String,
    val expiryDate: Long,
    val sentAt: Long
)
