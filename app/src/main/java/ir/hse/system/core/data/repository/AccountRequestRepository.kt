package ir.hse.system.core.data.repository

import ir.hse.system.core.auth.AuthManager
import ir.hse.system.core.data.db.AccountRequestEntity
import ir.hse.system.core.data.db.HseDatabase
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.core.data.model.RequestKind
import ir.hse.system.core.data.model.RequestStatus
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.data.model.SyncState
import ir.hse.system.core.sync.Collections
import ir.hse.system.core.sync.SyncEngine

/**
 * گردش‌کار درخواست‌های حساب کاربری و بازیابی رمز:
 * مدیر کل سیستم درخواست‌های ثبت‌شده از صفحه ورود را تأیید (ایجاد حساب یا صدور رمز موقت) یا رد می‌کند.
 * هیچ رمز یا رمز موقتی در رکورد درخواست ذخیره یا همگام‌سازی نمی‌شود؛ رمز موقت فقط یک‌بار به مدیر نمایش داده می‌شود.
 */
class AccountRequestRepository(
    private val db: HseDatabase,
    private val sync: SyncEngine,
    private val auth: AuthManager
) {
    private val dao get() = db.accountRequestDao()

    fun observeAll() = dao.observeAll()

    fun observePendingCount() = dao.observePendingCount()

    /** تأیید درخواست ایجاد حساب: ساخت حساب با نقش انتخابی مدیر کل و صدور رمز موقت */
    suspend fun approveAccountRequest(
        byAdmin: UserEntity, request: AccountRequestEntity, role: Role
    ): Pair<String, String> {
        if (RequestStatus.from(request.status) != RequestStatus.PENDING) return "" to "این درخواست قبلاً بررسی شده است"
        if (RequestKind.from(request.kind) != RequestKind.ACCOUNT) return "" to "نوع درخواست با عملیات سازگار نیست"
        val temp = tempPassword()
        val (ok, error) = auth.createUser(
            byAdmin, request.username, request.fullName, request.phone, role, temp, mustChange = true
        )
        if (!ok) return "" to error.ifBlank { "ایجاد حساب انجام نشد" }
        val linkedId = db.userDao().findByLogin(request.username)?.id.orEmpty()
        resolve(
            byAdmin, request, RequestStatus.APPROVED,
            detail = "حساب «${request.fullName}» با نقش ${role.fa} ایجاد شد",
            linkedUserId = linkedId
        )
        return temp to ""
    }

    /** تأیید درخواست بازیابی رمز: صدور رمز موقت برای حساب موجود */
    suspend fun approvePasswordResetRequest(
        byAdmin: UserEntity, request: AccountRequestEntity
    ): Pair<String, String> {
        if (RequestStatus.from(request.status) != RequestStatus.PENDING) return "" to "این درخواست قبلاً بررسی شده است"
        if (RequestKind.from(request.kind) != RequestKind.PASSWORD_RESET) return "" to "نوع درخواست با عملیات سازگار نیست"
        val user = db.userDao().findByLogin(request.username)
            ?: return "" to "کاربری با نام کاربری یا شماره «${request.username}» یافت نشد"
        if (!user.enabled) return "" to "حساب این کاربر غیرفعال است؛ ابتدا آن را فعال کنید"
        val (temp, error) = auth.resetPassword(byAdmin, user)
        if (temp.isBlank()) return "" to error.ifBlank { "صدور رمز موقت انجام نشد" }
        resolve(
            byAdmin, request, RequestStatus.APPROVED,
            detail = "رمز موقت برای «${user.fullName}» صادر شد",
            linkedUserId = user.id
        )
        return temp to ""
    }

    /** رد درخواست با ذکر دلیل (اختیاری) */
    suspend fun rejectRequest(byAdmin: UserEntity, request: AccountRequestEntity, reason: String): Boolean {
        if (RequestStatus.from(request.status) != RequestStatus.PENDING) return false
        resolve(
            byAdmin, request, RequestStatus.REJECTED,
            reviewNote = reason.trim().take(500),
            detail = if (reason.isBlank()) "درخواست رد شد" else "دلیل: ${reason.trim()}"
        )
        return true
    }

    /** به‌روزرسانی نتیجه بررسی و همگام‌سازی با سایر دستگاه‌ها */
    private suspend fun resolve(
        byAdmin: UserEntity, request: AccountRequestEntity, status: RequestStatus,
        reviewNote: String = "", detail: String, linkedUserId: String = ""
    ) {
        val now = System.currentTimeMillis()
        val updated = request.copy(
            status = status.name,
            reviewNote = reviewNote,
            reviewedBy = byAdmin.id,
            reviewedByName = byAdmin.fullName,
            reviewedAt = now,
            linkedUserId = linkedUserId,
            updatedAt = now,
            version = request.version + 1,
            syncState = SyncState.SYNCED.name
        )
        dao.upsert(updated)
        sync.collection(Collections.ACCOUNT_REQUESTS)?.let {
            sync.enqueueUpsert(it, updated, baseUpdatedAt = request.updatedAt)
        }
        auth.log(
            byAdmin,
            if (status == RequestStatus.APPROVED) "تأیید درخواست حساب کاربری" else "رد درخواست حساب کاربری",
            "«${request.fullName}» (${request.username}) — $detail"
        )
    }

    companion object {
        /** رمز موقت ۶ رقمی؛ فقط یک‌بار به مدیر کل نمایش داده می‌شود و جایی ذخیره نمی‌گردد */
        fun tempPassword(): String = (100000..999999).random().toString()
    }
}
