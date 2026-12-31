package ir.hse.system.ui.reports

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hse.system.core.data.db.*
import ir.hse.system.core.data.model.Permission
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.data.model.RolePermissions
import ir.hse.system.core.fmea.FmeaSummary
import ir.hse.system.core.util.ExportTable
import ir.hse.system.core.util.JalaliDate
import ir.hse.system.core.util.ReportExporter
import ir.hse.system.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** بازه گزارش */
data class ReportRange(val label: String, val range: JalaliDate.Range)

class ReportsViewModel(private val c: AppContainer) : ViewModel() {

    private val _user = MutableStateFlow<UserEntity?>(null)
    val user: StateFlow<UserEntity?> = _user

    private val _selected = MutableStateFlow<ReportRange?>(null)
    val selected: StateFlow<ReportRange?> = _selected

    private val _summary = MutableStateFlow<ReportSummary?>(null)
    val summary: StateFlow<ReportSummary?> = _summary

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message

    val canExport: Boolean
        get() = _user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EXPORT_REPORTS) } == true

    /** نسخه واکنشی مجوز خروجی برای Compose (بارگذاری کاربر غیرهمگام است) */
    val canExportFlow: StateFlow<Boolean> = _user
        .map { canExport }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch {
            _user.value = c.session.currentUserId()?.let { c.db.userDao().byId(it) }
            selectThisMonth()
        }
    }

    private val thisYearLabel = "این سال (${JalaliDate.toFa(JalaliDate.fromMillis(System.currentTimeMillis()).year)})"
    val rangeLabels = listOf("امروز", "این هفته", "این ماه", thisYearLabel, "۳۰ روز اخیر")

    fun selectByLabel(label: String) {
        when {
            label == "امروز" -> set(ReportRange(label, JalaliDate.rangeToday()))
            label == "این هفته" -> set(ReportRange(label, JalaliDate.rangeThisWeek()))
            label == "این ماه" -> set(ReportRange(label, JalaliDate.rangeThisMonth()))
            label.startsWith("این سال") -> set(ReportRange(thisYearLabel, JalaliDate.rangeThisYear()))
            label == "۳۰ روز اخیر" -> set(ReportRange(label, JalaliDate.rangeLastDays(30)))
        }
    }

    fun selectThisDay() = set(ReportRange("امروز", JalaliDate.rangeToday()))
    fun selectThisWeek() = set(ReportRange("این هفته", JalaliDate.rangeThisWeek()))
    fun selectThisMonth() = set(ReportRange("این ماه", JalaliDate.rangeThisMonth()))
    fun selectThisYear() = set(ReportRange(thisYearLabel, JalaliDate.rangeThisYear()))
    fun selectLast30() = set(ReportRange("۳۰ روز اخیر", JalaliDate.rangeLastDays(30)))

    private fun set(r: ReportRange) {
        _selected.value = r
        load(r)
    }

    private fun load(r: ReportRange) {
        val range = r.range
        viewModelScope.launch {
            val hse = c.db.hseDao().between(range.from, range.to)
            val medical = c.db.medicalDao().countBetween(range.from, range.to)
            val defense = c.db.defenseDao().countBetween(range.from, range.to)
            val env = c.db.environmentDao().between(range.from, range.to)
            val entries = c.db.checklistDao().entriesBetween(range.from, range.to)
            val docs = c.db.docDao().countBetween(range.from, range.to)
            val ins = c.db.instructionDao().countBetween(range.from, range.to)
            val fireInspections = c.db.fireDao().inspectionsBetween(range.from, range.to)
            val fmea = c.db.fmeaDao().between(range.from, range.to)
            val fmeaSummary = FmeaSummary.from(fmea)
            val logs = c.db.logDao().between(range.from, range.to)

            val prev = range.previous()
            val prevHse = c.db.hseDao().countBetween(prev.from, prev.to)

            _summary.value = ReportSummary(
                label = r.label,
                hseReports = hse,
                incidents = hse.count { it.type in setOf("INCIDENT", "NEAR_MISS") },
                openActions = hse.count { it.status != "CLOSED" },
                closedActions = hse.count { it.status == "CLOSED" },
                highSeverity = hse.count { it.severity in setOf("HIGH", "CRITICAL") },
                medicalCount = medical,
                defenseCount = defense,
                envCount = env.size,
                envOpen = env.count { it.status != "CLOSED" },
                checklists = entries.size,
                checklistsApproved = entries.count { it.approvalStatus == "APPROVED" },
                documents = docs,
                instructions = ins,
                fireInspections = fireInspections.size,
                fireFailures = fireInspections.count { it.result != "PASS" },
                logs = logs.size,
                trend = if (prevHse > 0) ((hse.size - prevHse) * 100) / prevHse else 0,
                byType = hse.groupingBy { it.type }.eachCount(),
                bySeverity = hse.groupingBy { it.severity }.eachCount(),
                topContributors = logs.groupingBy { it.userName }.eachCount()
                    .toList().sortedByDescending { it.second }.take(5),
                fmeaRisks = fmeaSummary.total,
                fmeaHigh = fmeaSummary.highPriority,
                fmeaOpen = fmeaSummary.openActions,
                fmeaByAp = fmeaSummary.byPriority.filterValues { it > 0 }.mapKeys { it.key.name }
            )
        }
    }

    /** ساخت جدول خروجی PDF/CSV */
    private fun buildTable(s: ReportSummary): ExportTable {
        val rows = mutableListOf<List<String>>()
        rows += listOf("شاخص", "مقدار")
        rows += listOf("گزارش‌های HSE", JalaliDate.toFa(s.hseReports.size))
        rows += listOf("حوادث و شبه‌حوادث", JalaliDate.toFa(s.incidents))
        rows += listOf("اقدامات باز", JalaliDate.toFa(s.openActions))
        rows += listOf("اقدامات بسته‌شده", JalaliDate.toFa(s.closedActions))
        rows += listOf("شدت زیاد/بحرانی", JalaliDate.toFa(s.highSeverity))
        rows += listOf("رکوردهای بهداری", JalaliDate.toFa(s.medicalCount))
        rows += listOf("رکوردهای پدافند غیرعامل", JalaliDate.toFa(s.defenseCount))
        rows += listOf("رکوردهای محیط زیست", JalaliDate.toFa(s.envCount))
        rows += listOf("موارد باز محیط زیست", JalaliDate.toFa(s.envOpen))
        rows += listOf("چک‌لیست‌های تکمیل‌شده", JalaliDate.toFa(s.checklists))
        rows += listOf("چک‌لیست‌های تأییدشده", JalaliDate.toFa(s.checklistsApproved))
        rows += listOf("بازدیدهای آتش‌نشانی", JalaliDate.toFa(s.fireInspections))
        rows += listOf("نقص‌های مشاهده‌شده", JalaliDate.toFa(s.fireFailures))
        rows += listOf("اسناد جدید", JalaliDate.toFa(s.documents))
        rows += listOf("دستورالعمل‌های جدید", JalaliDate.toFa(s.instructions))
        rows += listOf("ارزیابی‌های ریسک FMEA", JalaliDate.toFa(s.fmeaRisks))
        rows += listOf("ریسک‌های FMEA با اولویت بالا", JalaliDate.toFa(s.fmeaHigh))
        rows += listOf("اقدامات باز FMEA", JalaliDate.toFa(s.fmeaOpen))
        rows += listOf("فعالیت‌های کاربران", JalaliDate.toFa(s.logs))
        s.topContributors.forEach { (name, count) -> rows += listOf("فعالیت: $name", JalaliDate.toFa(count)) }
        return ExportTable(
            title = "گزارش عملکرد سامانه HSE",
            periodLabel = s.label,
            columns = listOf("شاخص", "مقدار"),
            rows = rows
        )
    }

    /** خروجی PDF با FilePicker */
    fun exportPdf(context: Context, uri: Uri) {
        val s = _summary.value ?: return
        if (!canExport) { _message.value = "مجوز خروجی گرفتن را ندارید"; return }
        _busy.value = true
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { ReportExporter.writePdf(context, uri, buildTable(s)) }
            _message.value = if (ok) "PDF با موفقیت ساخته شد" else "خطا در ساخت PDF"
            _busy.value = false
        }
    }

    /** خروجی CSV (Excel) با FilePicker */
    fun exportCsv(context: Context, uri: Uri) {
        val s = _summary.value ?: return
        if (!canExport) { _message.value = "مجوز خروجی گرفتن را ندارید"; return }
        _busy.value = true
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { ReportExporter.writeCsv(context, uri, buildTable(s)) }
            _message.value = if (ok) "فایل Excel با موفقیت ساخته شد" else "خطا در ساخت فایل"
            _busy.value = false
        }
    }

    fun share(context: Context, ext: String) {
        val s = _summary.value ?: return
        if (!canExport) { _message.value = "مجوز خروجی گرفتن را ندارید"; return }
        viewModelScope.launch(Dispatchers.IO) {
            val f = ReportExporter.toCacheFile(context, buildTable(s), ext)
            withContext(Dispatchers.Main) {
                if (f != null) {
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        context, "${context.packageName}.fileprovider", f
                    )
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = if (ext == "pdf") "application/pdf" else "text/csv"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(android.content.Intent.createChooser(intent, "اشتراک‌گذاری گزارش"))
                }
            }
        }
    }

    fun clearMessage() { _message.value = "" }
}

/** خلاصه آماری یک بازه */
data class ReportSummary(
    val label: String,
    val hseReports: List<HseReportEntity>,
    val incidents: Int,
    val openActions: Int,
    val closedActions: Int,
    val highSeverity: Int,
    val medicalCount: Int,
    val defenseCount: Int,
    val envCount: Int = 0,
    val envOpen: Int = 0,
    val checklists: Int,
    val checklistsApproved: Int,
    val documents: Int,
    val instructions: Int,
    val fireInspections: Int,
    val fireFailures: Int,
    val logs: Int,
    val trend: Int,
    val byType: Map<String, Int>,
    val bySeverity: Map<String, Int>,
    val topContributors: List<Pair<String, Int>>,
    val fmeaRisks: Int = 0,
    val fmeaHigh: Int = 0,
    val fmeaOpen: Int = 0,
    val fmeaByAp: Map<String, Int> = emptyMap()
)
