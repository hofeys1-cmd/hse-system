package ir.hse.system.core.data.repository

import android.content.Context
import android.net.Uri
import ir.hse.system.core.data.db.*
import ir.hse.system.core.data.model.*
import ir.hse.system.core.fmea.FmeaScoring
import ir.hse.system.core.insurance.InsurancePolicyInput
import ir.hse.system.core.sync.Cloud
import ir.hse.system.core.sync.Collections
import ir.hse.system.core.sync.SyncEngine
import java.io.File
import java.util.UUID

/** وضعیت همگام‌سازی مناسب برای رکورد جدید/ویرایش‌شده */
internal fun newSyncState(): String =
    if (Cloud.configured) SyncState.PENDING.name else SyncState.SYNCED.name

/** ذخیره تصاویر پیوست به‌صورت محلی (آپلود ابری در زمان همگام‌سازی توسط FileSync انجام می‌شود) */
object AttachmentStore {
    fun saveFromUri(context: Context, uri: Uri, extension: String = "jpg"): String {
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val ext = extension.trim().trimStart('.').ifBlank { "bin" }
        val file = File(dir, "${UUID.randomUUID()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return file.absolutePath
    }
}

/** ابزار مشترک اعلان‌های محلی */
class NotificationFacade(private val db: HseDatabase, private val shower: (title: String, body: String) -> Unit) {
    suspend fun notify(title: String, body: String, relatedId: String, type: String) {
        db.notificationDao().upsert(
            NotificationEntity(
                id = UUID.randomUUID().toString(), title = title, body = body,
                type = type, relatedId = relatedId, createdAt = System.currentTimeMillis()
            )
        )
        shower(title, body)
    }
}

/** ورودی لاگ فعالیت */
fun logEntry(user: UserEntity, action: String, detail: String) = ActivityLogEntity(
    id = UUID.randomUUID().toString(),
    userId = user.id, userName = user.fullName, action = action, detail = detail,
    timestamp = System.currentTimeMillis(), synced = !Cloud.configured
)

// ---------------- HSE ----------------

class HseRepository(private val db: HseDatabase, private val sync: SyncEngine, private val notifier: NotificationFacade) {
    fun observeAll() = db.hseDao().observeAll()
    fun observeUrgent() = db.hseDao().observeUrgentCount()
    fun observeOpen() = db.hseDao().observeOpenCount()
    fun observeIncidents() = db.hseDao().observeIncidentCount()

    suspend fun add(
        user: UserEntity, type: HseReportType, title: String, description: String,
        location: String, severity: Severity, assignee: UserEntity?, dueDate: Long, imagePath: String
    ) {
        val now = System.currentTimeMillis()
        val report = HseReportEntity(
            id = UUID.randomUUID().toString(), type = type.name, title = title,
            description = description, location = location, severity = severity.name,
            status = HseStatus.OPEN.name, assigneeId = assignee?.id ?: "", assigneeName = assignee?.fullName ?: "",
            dueDate = dueDate, imagePath = imagePath,
            createdAt = now, updatedAt = now, createdBy = user.fullName,
            syncState = newSyncState()
        )
        db.hseDao().upsert(report)
        sync.collection(Collections.HSE_REPORTS)?.let {
            sync.enqueueUpsert(it, report, 0)
        }
        if (severity.rank >= Severity.HIGH.rank) {
            notifier.notify("گزارش HSE با شدت بالا ثبت شد", "${type.fa}: $title — $location", report.id, "HSE")
        } else {
            notifier.notify("گزارش HSE جدید ثبت شد", "${type.fa}: $title", report.id, "HSE")
        }
        db.logDao().insert(logEntry(user, "ثبت گزارش HSE", "${type.fa}: $title"))
    }

    suspend fun updateStatus(user: UserEntity, report: HseReportEntity, status: HseStatus, actionTaken: String) {
        val updated = report.copy(
            status = status.name, actionTaken = actionTaken,
            updatedAt = System.currentTimeMillis(), version = report.version + 1, syncState = newSyncState()
        )
        db.hseDao().upsert(updated)
        sync.collection(Collections.HSE_REPORTS)?.let { sync.enqueueUpsert(it, updated, report.updatedAt) }
        db.logDao().insert(logEntry(user, "تغییر وضعیت گزارش", "${report.title} → ${status.fa}"))
    }

    suspend fun delete(user: UserEntity, report: HseReportEntity) {
        sync.moveToRecycleBin(Collections.HSE_REPORTS, report.id, user.id, user.fullName)
        db.logDao().insert(logEntry(user, "حذف گزارش HSE", report.title))
    }
}

// ---------------- بهداری ----------------

class MedicalRepository(private val db: HseDatabase, private val sync: SyncEngine) {
    fun observeAll() = db.medicalDao().observeAll()

    suspend fun add(
        user: UserEntity, type: MedicalType, personName: String,
        description: String, treatment: String, itemsUsed: String, followUpDate: Long
    ) {
        val now = System.currentTimeMillis()
        val record = MedicalRecordEntity(
            id = UUID.randomUUID().toString(), type = type.name, personName = personName,
            description = description, treatment = treatment, itemsUsed = itemsUsed, followUpDate = followUpDate,
            createdAt = now, updatedAt = now, createdBy = user.fullName, syncState = newSyncState()
        )
        db.medicalDao().upsert(record)
        sync.collection(Collections.MEDICAL_RECORDS)?.let { sync.enqueueUpsert(it, record, 0) }
        db.logDao().insert(logEntry(user, "ثبت رکورد بهداری", "${type.fa}: $personName"))
    }

    suspend fun delete(user: UserEntity, record: MedicalRecordEntity) {
        sync.moveToRecycleBin(Collections.MEDICAL_RECORDS, record.id, user.id, user.fullName)
        db.logDao().insert(logEntry(user, "حذف رکورد بهداری", record.personName))
    }
}

// ---------------- آتش‌نشانی ----------------

class FireRepository(private val db: HseDatabase, private val sync: SyncEngine, private val notifier: NotificationFacade) {
    fun observeEquipment() = db.fireDao().observeEquipment()
    fun observeInspections(equipmentId: String) = db.fireDao().observeInspections(equipmentId)
    fun observeRecentInspections() = db.fireDao().observeRecentInspections()
    fun observeEquipmentCount() = db.fireDao().observeEquipmentCount()
    fun observeFaultyCount() = db.fireDao().observeFaultyCount()

    suspend fun dueForService(days: Int = 30): List<FireEquipmentEntity> =
        db.fireDao().dueForService(System.currentTimeMillis() + days * 86_400_000L)

    suspend fun add(
        user: UserEntity, name: String, type: FireEquipmentType, location: String,
        status: FireStatus, lastService: Long, nextService: Long, notes: String
    ) {
        val now = System.currentTimeMillis()
        val eq = FireEquipmentEntity(
            id = UUID.randomUUID().toString(), name = name, type = type.name, location = location,
            status = status.name, lastServiceDate = lastService, nextServiceDate = nextService, notes = notes,
            createdAt = now, updatedAt = now, createdBy = user.fullName, syncState = newSyncState()
        )
        db.fireDao().upsertEquipment(eq)
        sync.collection(Collections.FIRE_EQUIPMENT)?.let { sync.enqueueUpsert(it, eq, 0) }
        db.logDao().insert(logEntry(user, "ثبت تجهیز آتش‌نشانی", "${type.fa}: $name"))
    }

    suspend fun delete(user: UserEntity, eq: FireEquipmentEntity) {
        sync.moveToRecycleBin(Collections.FIRE_EQUIPMENT, eq.id, user.id, user.fullName)
        db.logDao().insert(logEntry(user, "حذف تجهیز آتش‌نشانی", eq.name))
    }

    /** ثبت بازدید تجهیز و به‌روزرسانی وضعیت آن */
    suspend fun addInspection(
        user: UserEntity, equipment: FireEquipmentEntity,
        result: Boolean, deficiencies: String, newStatus: FireStatus, nextServiceDate: Long
    ) {
        val now = System.currentTimeMillis()
        val inspection = FireInspectionEntity(
            id = UUID.randomUUID().toString(), equipmentId = equipment.id, equipmentName = equipment.name,
            date = now, result = if (result) "PASS" else "FAIL", deficiencies = deficiencies,
            inspectorName = user.fullName, newStatus = newStatus.name,
            createdAt = now, updatedAt = now, createdBy = user.fullName, syncState = newSyncState()
        )
        db.fireDao().upsertInspection(inspection)
        sync.collection(Collections.FIRE_INSPECTIONS)?.let { sync.enqueueUpsert(it, inspection, 0) }

        val updated = equipment.copy(
            status = newStatus.name, lastServiceDate = now, nextServiceDate = nextServiceDate,
            updatedAt = now, version = equipment.version + 1, syncState = newSyncState()
        )
        db.fireDao().upsertEquipment(updated)
        sync.collection(Collections.FIRE_EQUIPMENT)?.let { sync.enqueueUpsert(it, updated, equipment.updatedAt) }
        if (!result) {
            val detail = deficiencies.trim().ifBlank { "نیازمند بررسی و اقدام اصلاحی" }
            notifier.notify("نقص در بازدید تجهیز آتش‌نشانی", "${equipment.name}: $detail", inspection.id, "FIRE")
        }
        db.logDao().insert(logEntry(user, "بازدید تجهیز آتش‌نشانی", "${equipment.name}: ${if (result) "سالم" else "نقص"}"))
    }
}

// ---------------- پدافند غیرعامل ----------------

class DefenseRepository(private val db: HseDatabase, private val sync: SyncEngine, private val notifier: NotificationFacade) {
    fun observeAll() = db.defenseDao().observeAll()

    suspend fun add(user: UserEntity, type: DefenseType, title: String, description: String, status: HseStatus, dueDate: Long) {
        val now = System.currentTimeMillis()
        val record = DefenseRecordEntity(
            id = UUID.randomUUID().toString(), type = type.name, title = title, description = description,
            status = status.name, dueDate = dueDate,
            createdAt = now, updatedAt = now, createdBy = user.fullName, syncState = newSyncState()
        )
        db.defenseDao().upsert(record)
        sync.collection(Collections.DEFENSE_RECORDS)?.let { sync.enqueueUpsert(it, record, 0) }
        notifier.notify("رکورد پدافند غیرعامل ثبت شد", "${type.fa}: $title", record.id, "DEFENSE")
        db.logDao().insert(logEntry(user, "ثبت رکورد پدافند غیرعامل", "${type.fa}: $title"))
    }

    suspend fun updateStatus(user: UserEntity, record: DefenseRecordEntity, status: HseStatus) {
        val updated = record.copy(
            status = status.name, updatedAt = System.currentTimeMillis(),
            version = record.version + 1, syncState = newSyncState()
        )
        db.defenseDao().upsert(updated)
        sync.collection(Collections.DEFENSE_RECORDS)?.let { sync.enqueueUpsert(it, updated, record.updatedAt) }
        db.logDao().insert(logEntry(user, "تغییر وضعیت پدافند", "${record.title} → ${status.fa}"))
    }

    suspend fun delete(user: UserEntity, record: DefenseRecordEntity) {
        sync.moveToRecycleBin(Collections.DEFENSE_RECORDS, record.id, user.id, user.fullName)
        db.logDao().insert(logEntry(user, "حذف رکورد پدافند", record.title))
    }
}

// ---------------- محیط زیست ----------------

class EnvironmentRepository(private val db: HseDatabase, private val sync: SyncEngine, private val notifier: NotificationFacade) {
    fun observeAll() = db.environmentDao().observeAll()
    fun observeTotalCount() = db.environmentDao().observeTotalCount()
    fun observeOpenCount() = db.environmentDao().observeOpenCount()

    suspend fun add(
        user: UserEntity, type: EnvironmentalType, title: String, description: String, location: String,
        parameter: String, measuredValue: String, standardLimit: String,
        severity: Severity, status: HseStatus, dueDate: Long
    ) {
        val now = System.currentTimeMillis()
        val record = EnvironmentalRecordEntity(
            id = UUID.randomUUID().toString(), type = type.name, title = title, description = description,
            location = location, parameter = parameter, measuredValue = measuredValue, standardLimit = standardLimit,
            severity = severity.name, status = status.name, dueDate = dueDate,
            createdAt = now, updatedAt = now, createdBy = user.fullName, syncState = newSyncState()
        )
        db.environmentDao().upsert(record)
        sync.collection(Collections.ENV_RECORDS)?.let { sync.enqueueUpsert(it, record, 0) }
        if (severity.rank >= Severity.HIGH.rank) {
            notifier.notify("رکورد محیط زیست با شدت بالا ثبت شد", "${type.fa}: $title — $location", record.id, "ENV")
        } else {
            notifier.notify("رکورد محیط زیست ثبت شد", "${type.fa}: $title", record.id, "ENV")
        }
        db.logDao().insert(logEntry(user, "ثبت رکورد محیط زیست", "${type.fa}: $title"))
    }

    suspend fun updateStatus(user: UserEntity, record: EnvironmentalRecordEntity, status: HseStatus, actionTaken: String) {
        val updated = record.copy(
            status = status.name, actionTaken = actionTaken,
            updatedAt = System.currentTimeMillis(), version = record.version + 1, syncState = newSyncState()
        )
        db.environmentDao().upsert(updated)
        sync.collection(Collections.ENV_RECORDS)?.let { sync.enqueueUpsert(it, updated, record.updatedAt) }
        db.logDao().insert(logEntry(user, "تغییر وضعیت رکورد محیط زیست", "${record.title} → ${status.fa}"))
    }

    suspend fun delete(user: UserEntity, record: EnvironmentalRecordEntity) {
        sync.moveToRecycleBin(Collections.ENV_RECORDS, record.id, user.id, user.fullName)
        db.logDao().insert(logEntry(user, "حذف رکورد محیط زیست", record.title))
    }
}

// ---------------- چک‌لیست‌ها ----------------

class ChecklistRepository(private val db: HseDatabase, private val sync: SyncEngine, private val notifier: NotificationFacade) {
    fun observeTemplates() = db.checklistDao().observeTemplates()
    fun observeEntries() = db.checklistDao().observeEntries()
    fun observeApprovedCount() = db.checklistDao().observeApprovedCount()
    fun observePendingApprovalCount() = db.checklistDao().observePendingApprovalCount()

    suspend fun addTemplate(user: UserEntity, title: String, category: String, items: List<String>) {
        val now = System.currentTimeMillis()
        val template = ChecklistTemplateEntity(
            id = UUID.randomUUID().toString(), title = title, category = category,
            itemsJson = ChecklistJson.encodeItems(items),
            active = true, createdAt = now, updatedAt = now, createdBy = user.fullName, syncState = newSyncState()
        )
        db.checklistDao().upsertTemplate(template)
        sync.collection(Collections.CHECKLIST_TEMPLATES)?.let { sync.enqueueUpsert(it, template, 0) }
        db.logDao().insert(logEntry(user, "تعریف چک‌لیست", "$title (${items.size} مورد)"))
    }

    suspend fun deleteTemplate(user: UserEntity, template: ChecklistTemplateEntity) {
        sync.moveToRecycleBin(Collections.CHECKLIST_TEMPLATES, template.id, user.id, user.fullName)
        db.logDao().insert(logEntry(user, "حذف چک‌لیست", template.title))
    }

    suspend fun submitEntry(
        user: UserEntity, template: ChecklistTemplateEntity,
        answers: List<ChecklistAnswer>, note: String, imagePaths: List<String>
    ) {
        val now = System.currentTimeMillis()
        val entry = ChecklistEntryEntity(
            id = UUID.randomUUID().toString(), templateId = template.id, templateTitle = template.title,
            category = template.category,
            answersJson = ChecklistJson.encodeAnswers(answers),
            imagePathsJson = ChecklistJson.encodeStrings(imagePaths),
            note = note, completedById = user.id, completedByName = user.fullName, submittedAt = now,
            approvalStatus = ApprovalStatus.PENDING.name,
            createdAt = now, updatedAt = now, createdBy = user.fullName, syncState = newSyncState()
        )
        db.checklistDao().upsertEntry(entry)
        sync.collection(Collections.CHECKLIST_ENTRIES)?.let { sync.enqueueUpsert(it, entry, 0) }
        notifier.notify("چک‌لیست تکمیل شد", "${template.title} توسط ${user.fullName}", entry.id, "CHECKLIST")
        db.logDao().insert(logEntry(user, "تکمیل چک‌لیست", template.title))
    }

    suspend fun setApproval(user: UserEntity, entry: ChecklistEntryEntity, approved: ApprovalStatus) {
        val updated = entry.copy(
            approvalStatus = approved.name, approvedByName = user.fullName,
            updatedAt = System.currentTimeMillis(), version = entry.version + 1, syncState = newSyncState()
        )
        db.checklistDao().upsertEntry(updated)
        sync.collection(Collections.CHECKLIST_ENTRIES)?.let { sync.enqueueUpsert(it, updated, entry.updatedAt) }
        db.logDao().insert(logEntry(user, "بررسی چک‌لیست", "${entry.templateTitle}: ${approved.fa}"))
    }
}

// ---------------- اسناد ----------------

class DocumentRepository(private val db: HseDatabase, private val sync: SyncEngine) {
    fun observeAll() = db.docDao().observeAll()
    fun observeActiveCount() = db.docDao().observeActiveCount()
    fun observeTotalCount() = db.docDao().observeTotalCount()

    suspend fun add(
        user: UserEntity, docNumber: String, title: String, category: String,
        version: String, issueDate: Long, reviewDate: Long, status: DocStatus, filePath: String, notes: String
    ) {
        val now = System.currentTimeMillis()
        val doc = DocumentEntity(
            id = UUID.randomUUID().toString(), docNumber = docNumber, title = title, category = category,
            docVersion = version, issueDate = issueDate, reviewDate = reviewDate, status = status.name,
            filePath = filePath, notes = notes,
            createdAt = now, updatedAt = now, createdBy = user.fullName, syncState = newSyncState()
        )
        db.docDao().upsert(doc)
        sync.collection(Collections.DOCUMENTS)?.let { sync.enqueueUpsert(it, doc, 0) }
        db.logDao().insert(logEntry(user, "ثبت سند", "$docNumber - $title"))
    }

    suspend fun delete(user: UserEntity, doc: DocumentEntity) {
        sync.moveToRecycleBin(Collections.DOCUMENTS, doc.id, user.id, user.fullName)
        db.logDao().insert(logEntry(user, "حذف سند", doc.docNumber))
    }
}

// ---------------- دستورالعمل‌ها ----------------

class InstructionRepository(private val db: HseDatabase, private val sync: SyncEngine, private val notifier: NotificationFacade) {
    fun observeAll() = db.instructionDao().observeAll()
    fun observeReads(instructionId: String) = db.instructionDao().observeReads(instructionId)
    fun observeReadCount(instructionId: String) = db.instructionDao().observeReadCount(instructionId)

    private fun applyInput(base: InstructionEntity, input: InstructionInput): InstructionEntity = base.copy(
        code = input.code, title = input.title, category = input.category,
        docVersion = input.docVersion, validUntil = input.validUntil,
        keywords = input.keywords, summary = input.summary,
        purpose = input.purpose, scope = input.scope,
        referencesText = input.referencesText, definitionsText = input.definitionsText,
        responsibilitiesText = input.responsibilitiesText, procedureText = input.procedureText,
        attachmentsText = input.attachmentsText, revisionNote = input.revisionNote,
        body = input.procedureText,
        published = false,
        approvalStatus = InstructionStatus.DRAFT.name,
        approvedBy = "", approvedById = "", approvedAt = 0
    )

    suspend fun add(user: UserEntity, input: InstructionInput, submitForApproval: Boolean = false): InstructionEntity {
        val now = System.currentTimeMillis()
        val instruction = applyInput(
            InstructionEntity(
                id = UUID.randomUUID().toString(), code = input.code, title = input.title,
                createdAt = now, updatedAt = now, createdBy = user.fullName, syncState = newSyncState()
            ),
            input
        ).copy(
            approvalStatus = if (submitForApproval) InstructionStatus.PENDING.name else InstructionStatus.DRAFT.name
        )
        db.instructionDao().upsert(instruction)
        sync.collection(Collections.INSTRUCTIONS)?.let { sync.enqueueUpsert(it, instruction, 0) }
        if (submitForApproval) {
            notifier.notify("دستورالعمل در انتظار تأیید است", "${input.code} - ${input.title}", instruction.id, "INSTRUCTION")
        }
        db.logDao().insert(
            logEntry(user, if (submitForApproval) "ارسال دستورالعمل برای تأیید" else "ثبت پیش‌نویس دستورالعمل", "${input.code} - ${input.title}")
        )
        return instruction
    }

    suspend fun update(user: UserEntity, original: InstructionEntity, input: InstructionInput, submitForApproval: Boolean = false) {
        if (original.isApproved) return
        val now = System.currentTimeMillis()
        val updated = applyInput(original, input).copy(
            approvalStatus = if (submitForApproval) InstructionStatus.PENDING.name else InstructionStatus.DRAFT.name,
            updatedAt = now, version = original.version + 1, syncState = newSyncState()
        )
        db.instructionDao().upsert(updated)
        sync.collection(Collections.INSTRUCTIONS)?.let { sync.enqueueUpsert(it, updated, original.updatedAt) }
        db.logDao().insert(
            logEntry(user, if (submitForApproval) "ارسال دستورالعمل برای تأیید" else "ویرایش دستورالعمل", "${input.code} - ${input.title}")
        )
    }

    suspend fun submitForApproval(user: UserEntity, instruction: InstructionEntity) {
        if (instruction.isApproved) return
        val now = System.currentTimeMillis()
        val updated = instruction.copy(
            approvalStatus = InstructionStatus.PENDING.name, published = false,
            updatedAt = now, version = instruction.version + 1, syncState = newSyncState()
        )
        db.instructionDao().upsert(updated)
        sync.collection(Collections.INSTRUCTIONS)?.let { sync.enqueueUpsert(it, updated, instruction.updatedAt) }
        notifier.notify("دستورالعمل در انتظار تأیید است", "${instruction.code} - ${instruction.title}", instruction.id, "INSTRUCTION")
        db.logDao().insert(logEntry(user, "ارسال دستورالعمل برای تأیید", "${instruction.code} - ${instruction.title}"))
    }

    /** تأیید و انتشار توسط مدیر: مهر تأیید سبز روی صفحه اول PDF درج می‌شود */
    suspend fun approve(user: UserEntity, instruction: InstructionEntity) {
        val now = System.currentTimeMillis()
        val updated = instruction.copy(
            approvalStatus = InstructionStatus.APPROVED.name, published = true,
            approvedBy = user.fullName, approvedById = user.id, approvedAt = now,
            updatedAt = now, version = instruction.version + 1, syncState = newSyncState()
        )
        db.instructionDao().upsert(updated)
        sync.collection(Collections.INSTRUCTIONS)?.let { sync.enqueueUpsert(it, updated, instruction.updatedAt) }
        notifier.notify("دستورالعمل تأیید و منتشر شد", "${instruction.code} - ${instruction.title}", instruction.id, "INSTRUCTION")
        db.logDao().insert(logEntry(user, "تأیید و انتشار دستورالعمل", "${instruction.code} - ${instruction.title}"))
    }

    suspend fun returnToDraft(user: UserEntity, instruction: InstructionEntity) {
        val now = System.currentTimeMillis()
        val updated = instruction.copy(
            approvalStatus = InstructionStatus.DRAFT.name, published = false,
            approvedBy = "", approvedById = "", approvedAt = 0,
            updatedAt = now, version = instruction.version + 1, syncState = newSyncState()
        )
        db.instructionDao().upsert(updated)
        sync.collection(Collections.INSTRUCTIONS)?.let { sync.enqueueUpsert(it, updated, instruction.updatedAt) }
        db.logDao().insert(logEntry(user, "بازگرداندن دستورالعمل به پیش‌نویس", "${instruction.code} - ${instruction.title}"))
    }

    suspend fun delete(user: UserEntity, instruction: InstructionEntity) {
        sync.moveToRecycleBin(Collections.INSTRUCTIONS, instruction.id, user.id, user.fullName)
        db.logDao().insert(logEntry(user, "حذف دستورالعمل", instruction.code))
    }

    /** بررسی این‌که کاربر دستورالعمل را مطالعه کرده است */
    suspend fun isRead(userId: String, instructionId: String): Boolean =
        db.instructionDao().readsByUser(userId).any { it.instructionId == instructionId }

    /** ثبت مطالعه دستورالعمل توسط کاربر (هر کاربر یک بار) */
    suspend fun markRead(user: UserEntity, instruction: InstructionEntity) {
        if (db.instructionDao().readsByUser(user.id).any { it.instructionId == instruction.id }) return
        val now = System.currentTimeMillis()
        val read = InstructionReadEntity(
            id = UUID.randomUUID().toString(), instructionId = instruction.id,
            instructionCode = instruction.code, userId = user.id, userName = user.fullName, readAt = now,
            syncState = newSyncState()
        )
        db.instructionDao().upsertRead(read)
        sync.collection(Collections.INSTRUCTION_READS)?.let { sync.enqueueUpsert(it, read, 0) }
        db.logDao().insert(logEntry(user, "مطالعه دستورالعمل", instruction.code))
    }
}

// ---------------- کاربران ----------------

class UserRepository(private val db: HseDatabase, private val sync: SyncEngine, private val auth: ir.hse.system.core.auth.AuthManager) {
    fun observeAll() = db.userDao().observeAll()
    fun observeActiveCount() = db.userDao().observeActiveCount()

    suspend fun updateUserRole(byAdmin: UserEntity, user: UserEntity, role: Role) = auth.setRole(byAdmin, user, role)
    suspend fun setUserEnabled(byAdmin: UserEntity, user: UserEntity, enabled: Boolean) = auth.setUserEnabled(byAdmin, user, enabled)
    suspend fun createUser(byAdmin: UserEntity, username: String, fullName: String, phone: String, role: Role, password: String, mustChange: Boolean) =
        auth.createUser(byAdmin, username, fullName, phone, role, password, mustChange)
}

// ---------------- ارزیابی ریسک FMEA ----------------

class FmeaRepository(private val db: HseDatabase, private val sync: SyncEngine, private val notifier: NotificationFacade) {
    fun observeAll() = db.fmeaDao().observeAll()

    /** ثبت یا ویرایش ردیف کاربرگ FMEA؛ خروجی، رکورد ذخیره‌شده است */
    suspend fun save(user: UserEntity, draft: FmeaRiskEntity, existing: FmeaRiskEntity?): FmeaRiskEntity {
        val now = System.currentTimeMillis()
        val entity = if (existing == null) {
            draft.copy(
                id = draft.id.ifBlank { UUID.randomUUID().toString() },
                createdAt = now, updatedAt = now, createdBy = user.fullName,
                version = 1, syncState = newSyncState()
            )
        } else {
            draft.copy(
                id = existing.id, createdAt = existing.createdAt, updatedAt = now,
                createdBy = existing.createdBy, version = existing.version + 1, syncState = newSyncState()
            )
        }
        db.fmeaDao().upsert(entity)
        sync.collection(Collections.FMEA_RISKS)?.let { sync.enqueueUpsert(it, entity, existing?.updatedAt ?: 0) }
        if (existing == null) {
            val ap = FmeaScoring.actionPriority(entity.severity, entity.occurrence, entity.detection)
            val title = if (ap == ActionPriority.HIGH) "ریسک FMEA با اولویت بالا شناسایی شد" else "ارزیابی ریسک FMEA ثبت شد"
            notifier.notify(title, "${entity.worksheetNo} — ${entity.failureMode}", entity.id, "FMEA")
        }
        db.logDao().insert(
            logEntry(
                user,
                if (existing == null) "ثبت ارزیابی ریسک FMEA" else "ویرایش ارزیابی ریسک FMEA",
                "${entity.worksheetNo} - ${entity.failureMode}"
            )
        )
        return entity
    }

    suspend fun delete(user: UserEntity, risk: FmeaRiskEntity) {
        sync.moveToRecycleBin(Collections.FMEA_RISKS, risk.id, user.id, user.fullName)
        db.logDao().insert(logEntry(user, "حذف ارزیابی ریسک FMEA", "${risk.worksheetNo} - ${risk.failureMode}"))
    }
}

// ---------------- بیمه‌نامه‌های پیمانکاران و مجتمع ----------------

class InsuranceRepository(private val db: HseDatabase, private val sync: SyncEngine, private val notifier: NotificationFacade) {
    fun observeAll() = db.insuranceDao().observeAll()

    suspend fun add(user: UserEntity, input: InsurancePolicyInput): InsurancePolicyEntity {
        val now = System.currentTimeMillis()
        val entity = InsurancePolicyEntity(
            id = UUID.randomUUID().toString(),
            ownerType = input.ownerType.name,
            companyName = input.companyName.trim(),
            policyNumber = input.policyNumber.trim(),
            insurerName = input.insurerName.trim(),
            policyType = input.policyType.name,
            subject = input.subject.trim(),
            coverageAmount = input.coverageAmount.trim(),
            premiumAmount = input.premiumAmount.trim(),
            startDate = input.startDate,
            expiryDate = input.expiryDate,
            contactPerson = input.contactPerson.trim(),
            contactPhone = input.contactPhone.trim(),
            notes = input.notes.trim(),
            createdAt = now, updatedAt = now, createdBy = user.fullName,
            syncState = newSyncState(), version = 1
        )
        db.insuranceDao().upsert(entity)
        sync.collection(Collections.INSURANCE_POLICIES)?.let { sync.enqueueUpsert(it, entity, 0) }
        notifier.notify(
            "بیمه‌نامه جدید ثبت شد",
            "${entity.companyName} — ${input.policyType.fa} (شماره ${entity.policyNumber}) | انقضا: ${ir.hse.system.core.util.JalaliDate.short(entity.expiryDate)}",
            entity.id, "INSURANCE"
        )
        db.logDao().insert(logEntry(user, "ثبت بیمه‌نامه", "${entity.companyName} - ${entity.policyNumber}"))
        return entity
    }

    suspend fun update(user: UserEntity, existing: InsurancePolicyEntity, input: InsurancePolicyInput): InsurancePolicyEntity {
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            ownerType = input.ownerType.name,
            companyName = input.companyName.trim(),
            policyNumber = input.policyNumber.trim(),
            insurerName = input.insurerName.trim(),
            policyType = input.policyType.name,
            subject = input.subject.trim(),
            coverageAmount = input.coverageAmount.trim(),
            premiumAmount = input.premiumAmount.trim(),
            startDate = input.startDate,
            expiryDate = input.expiryDate,
            contactPerson = input.contactPerson.trim(),
            contactPhone = input.contactPhone.trim(),
            notes = input.notes.trim(),
            updatedAt = now, version = existing.version + 1, syncState = newSyncState()
        )
        db.insuranceDao().upsert(updated)
        // تغییر تاریخ انقضا، هشدارهای دوره قبلی را باطل می‌کند تا برای تاریخ جدید از نو صادر شوند
        if (updated.expiryDate != existing.expiryDate) db.insuranceDao().deleteAlerts(existing.id)
        sync.collection(Collections.INSURANCE_POLICIES)?.let { sync.enqueueUpsert(it, updated, existing.updatedAt) }
        db.logDao().insert(logEntry(user, "ویرایش بیمه‌نامه", "${updated.companyName} - ${updated.policyNumber}"))
        return updated
    }

    suspend fun renew(
        user: UserEntity,
        policy: InsurancePolicyEntity,
        newStartDate: Long,
        newExpiryDate: Long,
        newPremiumAmount: String,
        newNotes: String
    ): InsurancePolicyEntity {
        require(newExpiryDate > policy.expiryDate) { "تاریخ انقضای جدید باید پس از تاریخ انقضای فعلی باشد." }
        val now = System.currentTimeMillis()
        val updated = policy.copy(
            startDate = if (newStartDate > 0) newStartDate else policy.expiryDate,
            expiryDate = newExpiryDate,
            previousExpiryDate = policy.expiryDate,
            premiumAmount = newPremiumAmount.trim().ifBlank { policy.premiumAmount },
            notes = newNotes.trim(),
            renewalCount = policy.renewalCount + 1,
            lastRenewedAt = now,
            lastRenewedBy = user.fullName,
            updatedAt = now, version = policy.version + 1, syncState = newSyncState()
        )
        db.insuranceDao().upsert(updated)
        db.insuranceDao().deleteAlerts(policy.id)
        sync.collection(Collections.INSURANCE_POLICIES)?.let { sync.enqueueUpsert(it, updated, policy.updatedAt) }
        notifier.notify(
            "بیمه‌نامه تمدید شد",
            "${updated.companyName} — شماره ${updated.policyNumber} تا تاریخ ${ir.hse.system.core.util.JalaliDate.short(updated.expiryDate)} تمدید شد.",
            updated.id, "INSURANCE"
        )
        db.logDao().insert(
            logEntry(
                user, "تمدید بیمه‌نامه",
                "${updated.companyName} - ${updated.policyNumber} تا ${ir.hse.system.core.util.JalaliDate.short(updated.expiryDate)}"
            )
        )
        return updated
    }

    suspend fun delete(user: UserEntity, policy: InsurancePolicyEntity) {
        sync.moveToRecycleBin(Collections.INSURANCE_POLICIES, policy.id, user.id, user.fullName)
        db.insuranceDao().deleteAlerts(policy.id)
        db.logDao().insert(logEntry(user, "حذف بیمه‌نامه", "${policy.companyName} - ${policy.policyNumber}"))
    }
}
