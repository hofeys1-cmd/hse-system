package ir.hse.system.ui.common

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hse.system.core.checklists.StandardChecklist
import ir.hse.system.core.data.db.*
import ir.hse.system.core.data.model.*
import ir.hse.system.core.data.repository.AttachmentStore
import ir.hse.system.core.insurance.InsurancePolicyInput
import ir.hse.system.di.AppContainer
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** حالت فرم مشترک لیست + فرم ثبت */
data class ListUiState<T>(
    val items: List<T> = emptyList(),
    val query: String = "",
    val loading: Boolean = false
)

/** ViewModel پایه بخش‌های داده‌ای */
abstract class SectionViewModel(protected val c: AppContainer) : ViewModel() {
    abstract val canEdit: Boolean

    val context: android.content.Context get() = c.context

    private val _user = MutableStateFlow<UserEntity?>(null)
    val user: StateFlow<UserEntity?> = _user

    /** نسخه واکنشی مجوز ویرایش برای Compose (کاربر در init به‌صورت غیرهمگام بارگذاری می‌شود) */
    val canEditFlow: StateFlow<Boolean> = _user
        .map { canEdit }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch {
            _user.value = c.session.currentUserId()?.let { c.db.userDao().byId(it) }
        }
    }

    protected fun requireUser(): UserEntity = _user.value ?: throw IllegalStateException("کاربر وارد نشده")
}

// ================= HSE =================

class HseViewModel(c: AppContainer) : SectionViewModel(c) {
    private val repo = c.hseRepo

    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EDIT_HSE) } == true

    val reports = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val users = c.userRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(type: HseReportType, title: String, description: String, location: String,
            severity: Severity, assignee: UserEntity?, dueDate: Long, imageUri: Uri?) {
        viewModelScope.launch {
            val imagePath = imageUri?.let { AttachmentStore.saveFromUri(c.context, it) } ?: ""
            repo.add(requireUser(), type, title, description, location, severity, assignee, dueDate, imagePath)
        }
    }

    fun updateStatus(report: HseReportEntity, status: HseStatus, actionTaken: String) {
        viewModelScope.launch { repo.updateStatus(requireUser(), report, status, actionTaken) }
    }

    fun delete(report: HseReportEntity) {
        viewModelScope.launch { c.syncEngine.moveToRecycleBin("hse_reports", report.id, requireUser().id, requireUser().fullName) }
    }
}

// ================= بهداری =================

class MedicalViewModel(c: AppContainer) : SectionViewModel(c) {
    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EDIT_MEDICAL) } == true

    val records = c.medicalRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(type: MedicalType, personName: String, description: String, treatment: String, itemsUsed: String, followUpDate: Long) {
        viewModelScope.launch {
            c.medicalRepo.add(requireUser(), type, personName, description, treatment, itemsUsed, followUpDate)
        }
    }

    fun delete(record: MedicalRecordEntity) {
        viewModelScope.launch { c.syncEngine.moveToRecycleBin("medical_records", record.id, requireUser().id, requireUser().fullName) }
    }
}

// ================= آتش‌نشانی =================

class FireViewModel(c: AppContainer) : SectionViewModel(c) {
    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EDIT_FIRE) } == true

    val equipment = c.fireRepo.observeEquipment()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inspections = c.fireRepo.observeRecentInspections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun inspectionsOf(equipmentId: String): Flow<List<FireInspectionEntity>> =
        c.fireRepo.observeInspections(equipmentId)

    suspend fun dueForService(): List<FireEquipmentEntity> = c.fireRepo.dueForService(30)

    fun add(name: String, type: FireEquipmentType, location: String, status: FireStatus,
            lastService: Long, nextService: Long, notes: String) {
        viewModelScope.launch {
            c.fireRepo.add(requireUser(), name, type, location, status, lastService, nextService, notes)
        }
    }

    fun addInspection(eq: FireEquipmentEntity, result: Boolean, deficiencies: String, newStatus: FireStatus, nextServiceDate: Long) {
        viewModelScope.launch {
            c.fireRepo.addInspection(requireUser(), eq, result, deficiencies, newStatus, nextServiceDate)
        }
    }

    fun delete(eq: FireEquipmentEntity) {
        viewModelScope.launch { c.syncEngine.moveToRecycleBin("fire_equipment", eq.id, requireUser().id, requireUser().fullName) }
    }
}

// ================= پدافند غیرعامل =================

class DefenseViewModel(c: AppContainer) : SectionViewModel(c) {
    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EDIT_DEFENSE) } == true

    val records = c.defenseRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(type: DefenseType, title: String, description: String, status: HseStatus, dueDate: Long) {
        viewModelScope.launch { c.defenseRepo.add(requireUser(), type, title, description, status, dueDate) }
    }

    fun updateStatus(record: DefenseRecordEntity, status: HseStatus) {
        viewModelScope.launch { c.defenseRepo.updateStatus(requireUser(), record, status) }
    }

    fun delete(record: DefenseRecordEntity) {
        viewModelScope.launch { c.syncEngine.moveToRecycleBin("defense_records", record.id, requireUser().id, requireUser().fullName) }
    }
}

// ================= محیط زیست =================

class EnvironmentViewModel(c: AppContainer) : SectionViewModel(c) {
    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EDIT_ENV) } == true

    val records = c.envRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(
        type: EnvironmentalType, title: String, description: String, location: String,
        parameter: String, measuredValue: String, standardLimit: String,
        severity: Severity, status: HseStatus, dueDate: Long
    ) {
        viewModelScope.launch {
            c.envRepo.add(
                requireUser(), type, title, description, location,
                parameter, measuredValue, standardLimit, severity, status, dueDate
            )
        }
    }

    fun updateStatus(record: EnvironmentalRecordEntity, status: HseStatus, actionTaken: String) {
        viewModelScope.launch { c.envRepo.updateStatus(requireUser(), record, status, actionTaken) }
    }

    fun delete(record: EnvironmentalRecordEntity) {
        viewModelScope.launch { c.syncEngine.moveToRecycleBin("environmental_records", record.id, requireUser().id, requireUser().fullName) }
    }
}

// ================= چک‌لیست‌ها =================

class ChecklistViewModel(c: AppContainer) : SectionViewModel(c) {
    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.MANAGE_CHECKLISTS) } == true

    val canFill: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.FILL_CHECKLISTS) } == true

    val canFillFlow: StateFlow<Boolean> = user
        .map { canFill }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val templates = c.checklistRepo.observeTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val entries = c.checklistRepo.observeEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addTemplate(title: String, category: String, items: List<String>) {
        viewModelScope.launch { c.checklistRepo.addTemplate(requireUser(), title, category, items) }
    }

    /** افزودن قالب‌های استاندارد که هم‌عنوانشان از قبل وجود ندارد */
    fun addStandardTemplates(items: List<StandardChecklist>) {
        viewModelScope.launch {
            val u = user.value ?: return@launch
            val existing = templates.value.map { it.title }.toSet()
            items.filter { it.title !in existing }.forEach { t ->
                c.checklistRepo.addTemplate(u, t.title, t.category, t.items)
            }
        }
    }

    fun deleteTemplate(t: ChecklistTemplateEntity) {
        viewModelScope.launch { c.syncEngine.moveToRecycleBin("checklist_templates", t.id, requireUser().id, requireUser().fullName) }
    }

    fun submit(template: ChecklistTemplateEntity, answers: List<ChecklistAnswer>, note: String, imageUris: List<Uri>) {
        viewModelScope.launch {
            val paths = imageUris.mapNotNull { uri ->
                try { AttachmentStore.saveFromUri(c.context, uri) } catch (e: Exception) { null }
            }
            c.checklistRepo.submitEntry(requireUser(), template, answers, note, paths)
        }
    }

    fun setApproval(entry: ChecklistEntryEntity, approved: ApprovalStatus) {
        viewModelScope.launch { c.checklistRepo.setApproval(requireUser(), entry, approved) }
    }
}

// ================= اسناد =================

class DocumentsViewModel(c: AppContainer) : SectionViewModel(c) {
    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.MANAGE_DOCS) } == true

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    val documents = c.docRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun search(q: String) { _query.value = q }

    fun add(docNumber: String, title: String, category: String, version: String,
            issueDate: Long, reviewDate: Long, status: DocStatus, notes: String, attachmentUri: Uri? = null) {
        viewModelScope.launch {
            val filePath = attachmentUri?.let { uri ->
                runCatching {
                    val mime = c.context.contentResolver.getType(uri) ?: ""
                    val ext = when {
                        mime.contains("pdf") -> "pdf"
                        mime.startsWith("image/") -> mime.substringAfter('/').substringBefore('+').ifBlank { "jpg" }
                        mime.contains("word") -> "docx"
                        mime.contains("excel") || mime.contains("spreadsheet") -> "xlsx"
                        mime.startsWith("text/") -> "txt"
                        else -> "bin"
                    }
                    AttachmentStore.saveFromUri(c.context, uri, ext)
                }.getOrNull()
            } ?: ""
            c.docRepo.add(requireUser(), docNumber, title, category, version, issueDate, reviewDate, status, filePath, notes)
        }
    }

    fun delete(doc: DocumentEntity) {
        viewModelScope.launch { c.syncEngine.moveToRecycleBin("documents", doc.id, requireUser().id, requireUser().fullName) }
    }
}

// ================= دستورالعمل‌ها =================

class InstructionsViewModel(c: AppContainer) : SectionViewModel(c) {
    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.MANAGE_INSTRUCTIONS) } == true

    /** تأیید و انتشار فقط توسط مدیر کل سیستم یا مدیر HSE انجام می‌شود */
    val canApprove: Boolean
        get() = user.value?.let { Role.from(it.role) in APPROVER_ROLES } == true

    val instructions = c.instructionRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(existing: InstructionEntity?, input: InstructionInput, submit: Boolean) {
        viewModelScope.launch {
            val u = requireUser()
            if (existing == null) c.instructionRepo.add(u, input, submit)
            else c.instructionRepo.update(u, existing, input, submit)
        }
    }

    fun addFromLibrary(item: ir.hse.system.core.instructions.LibraryInstruction) {
        viewModelScope.launch {
            c.instructionRepo.add(requireUser(), item.toInput(), submitForApproval = false)
        }
    }

    fun submitForApproval(instruction: InstructionEntity) {
        viewModelScope.launch { c.instructionRepo.submitForApproval(requireUser(), instruction) }
    }

    fun approve(instruction: InstructionEntity) {
        viewModelScope.launch { c.instructionRepo.approve(requireUser(), instruction) }
    }

    fun returnToDraft(instruction: InstructionEntity) {
        viewModelScope.launch { c.instructionRepo.returnToDraft(requireUser(), instruction) }
    }

    fun delete(instruction: InstructionEntity) {
        viewModelScope.launch { c.syncEngine.moveToRecycleBin("instructions", instruction.id, requireUser().id, requireUser().fullName) }
    }

    fun markRead(instruction: InstructionEntity) {
        viewModelScope.launch { c.instructionRepo.markRead(requireUser(), instruction) }
    }

    fun checkRead(instruction: InstructionEntity, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(c.instructionRepo.isRead(requireUser().id, instruction.id))
        }
    }

    companion object {
        val APPROVER_ROLES = setOf(Role.SUPER_ADMIN, Role.HSE_MANAGER)
    }
}

// ================= کاربران =================

class UsersViewModel(c: AppContainer) : SectionViewModel(c) {
    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.MANAGE_USERS) } == true

    val users = c.userRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs = c.db.logDao().observeRecent(100)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val requests = c.db.accountRequestDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingRequests = c.db.accountRequestDao().observePendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val syncOps = c.db.syncOpDao().observeFinished()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingSync = c.db.syncOpDao().observePendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun create(username: String, fullName: String, phone: String, role: Role, password: String, mustChange: Boolean, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val (ok, msg) = c.auth.createUser(requireUser(), username, fullName, phone, role, password, mustChange)
            onResult(ok, msg)
        }
    }

    fun setRole(user: UserEntity, role: Role, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onResult(c.auth.setRole(requireUser(), user, role)) }
    }

    fun setEnabled(user: UserEntity, enabled: Boolean, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onResult(c.auth.setUserEnabled(requireUser(), user, enabled)) }
    }

    fun resetPassword(user: UserEntity, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val (temp, error) = c.auth.resetPassword(requireUser(), user)
            onResult(if (temp.isNotBlank()) temp else error)
        }
    }

    /** تأیید درخواست ایجاد حساب: نتیجه (رمز موقت، پیام خطا) */
    fun approveAccountRequest(request: AccountRequestEntity, role: Role, onResult: (String, String) -> Unit) {
        viewModelScope.launch {
            val (temp, error) = c.requestRepo.approveAccountRequest(requireUser(), request, role)
            onResult(temp, error)
        }
    }

    /** تأیید درخواست بازیابی رمز: نتیجه (رمز موقت، پیام خطا) */
    fun approvePasswordResetRequest(request: AccountRequestEntity, onResult: (String, String) -> Unit) {
        viewModelScope.launch {
            val (temp, error) = c.requestRepo.approvePasswordResetRequest(requireUser(), request)
            onResult(temp, error)
        }
    }

    /** رد درخواست با ذکر دلیل */
    fun rejectRequest(request: AccountRequestEntity, reason: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(c.requestRepo.rejectRequest(requireUser(), request, reason)) }
    }
}

// ================= بیمه‌نامه‌ها =================

class InsuranceViewModel(c: AppContainer) : SectionViewModel(c) {
    private val repo = c.insuranceRepo

    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EDIT_INSURANCE) } == true

    val policies = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private suspend fun runExpiryCheck() {
        try {
            c.insuranceChecker.checkAndNotify()
        } catch (e: Exception) {
            android.util.Log.w("InsuranceViewModel", "expiry check failed", e)
        }
    }

    fun add(input: InsurancePolicyInput, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.add(requireUser(), input)
            runExpiryCheck()
            onDone()
        }
    }

    fun update(existing: InsurancePolicyEntity, input: InsurancePolicyInput, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.update(requireUser(), existing, input)
            runExpiryCheck()
            onDone()
        }
    }

    fun renew(
        policy: InsurancePolicyEntity,
        newStartDate: Long,
        newExpiryDate: Long,
        newPremiumAmount: String,
        newNotes: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.renew(requireUser(), policy, newStartDate, newExpiryDate, newPremiumAmount, newNotes)
            runExpiryCheck()
            onDone()
        }
    }

    fun delete(policy: InsurancePolicyEntity) {
        viewModelScope.launch { repo.delete(requireUser(), policy) }
    }
}
