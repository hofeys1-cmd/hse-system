package ir.hse.system.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hse.system.core.data.db.ActivityLogEntity
import ir.hse.system.core.data.db.HseReportEntity
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.core.data.model.Permission
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.data.model.RolePermissions
import ir.hse.system.core.sync.SyncUiState
import ir.hse.system.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** داده‌های داشبورد */
data class DashboardStats(
    val instructions: Int = 0,
    val activeDocs: Int = 0,
    val docsTotal: Int = 0,
    val checklistsApproved: Int = 0,
    val checklistsCompleted: Int = 0,
    val checklistsPending: Int = 0,
    val usersActive: Int = 0,
    val reportsTotal: Int = 0,
    val urgentReports: Int = 0,
    val openReports: Int = 0,
    val incidents: Int = 0,
    val fireEquipment: Int = 0,
    val faultyEquipment: Int = 0,
    val envRecords: Int = 0,
    val envOpen: Int = 0,
    val fmeaRisks: Int = 0,
    val fmeaHigh: Int = 0,
    val insuranceActive: Int = 0,
    val insuranceAlerting: Int = 0,
    // درصد تغییر نسبت به ۳۰ روز قبل (null یعنی داده‌ای برای مقایسه نیست)
    val instructionsTrend: Int? = null,
    val checklistsTrend: Int? = null,
    val docsTrend: Int? = null,
    val incidentsTrend: Int? = null,
    val recentLogs: List<ActivityLogEntity> = emptyList(),
    val recentReports: List<HseReportEntity> = emptyList()
)

class DashboardViewModel(private val c: AppContainer) : ViewModel() {

    private val _user = MutableStateFlow<UserEntity?>(null)
    val user: StateFlow<UserEntity?> = _user

    val syncState: StateFlow<SyncUiState> = c.syncEngine.state

    private data class DomainCounts(
        val instructionsAll: List<ir.hse.system.core.data.db.InstructionEntity>,
        val docsAll: List<ir.hse.system.core.data.db.DocumentEntity>,
        val entriesAll: List<ir.hse.system.core.data.db.ChecklistEntryEntity>,
        val usersActive: Int,
        val reports: List<HseReportEntity>
    )

    private data class ExtraData(
        val equipment: Int,
        val faulty: Int,
        val logs: List<ActivityLogEntity>,
        val envTotal: Int,
        val envOpen: Int
    )

    private val domainFlow = combine(
        c.instructionRepo.observeAll(),
        c.docRepo.observeAll(),
        c.checklistRepo.observeEntries(),
        c.userRepo.observeActiveCount(),
        c.hseRepo.observeAll()
    ) { instructions, docs, entries, usersActive, reports ->
        DomainCounts(instructions, docs, entries, usersActive, reports)
    }

    private val extraFlow = combine(
        c.fireRepo.observeEquipmentCount(),
        c.fireRepo.observeFaultyCount(),
        c.db.logDao().observeRecent(8),
        c.envRepo.observeTotalCount(),
        c.envRepo.observeOpenCount()
    ) { equipment, faulty, logs, envTotal, envOpen ->
        ExtraData(equipment, faulty, logs, envTotal, envOpen)
    }

    val stats: StateFlow<DashboardStats> = combine(
        domainFlow, extraFlow, c.hseRepo.observeUrgent(), c.fmeaRepo.observeAll(), c.insuranceRepo.observeAll()
    ) { d, e, urgent, fmea, insurance ->
        val incidents = d.reports.filter { it.type in setOf("INCIDENT", "NEAR_MISS") }
        val fmeaSummary = ir.hse.system.core.fmea.FmeaSummary.from(fmea)
        val now = System.currentTimeMillis()
        val insuranceDays = insurance.map { ir.hse.system.core.insurance.InsuranceRules.daysUntil(it.expiryDate, now) }
        DashboardStats(
            instructions = d.instructionsAll.count { it.published },
            activeDocs = d.docsAll.count { it.status == "APPROVED" },
            docsTotal = d.docsAll.size,
            checklistsApproved = d.entriesAll.count { it.approvalStatus == "APPROVED" },
            checklistsCompleted = d.entriesAll.size,
            checklistsPending = d.entriesAll.count { it.approvalStatus == "PENDING" },
            usersActive = d.usersActive,
            reportsTotal = d.reports.size,
            urgentReports = urgent,
            openReports = d.reports.count { it.status != "CLOSED" },
            incidents = incidents.size,
            fireEquipment = e.equipment,
            faultyEquipment = e.faulty,
            envRecords = e.envTotal,
            envOpen = e.envOpen,
            fmeaRisks = fmeaSummary.total,
            fmeaHigh = fmeaSummary.highPriority,
            insuranceActive = insuranceDays.count { it in 0..Int.MAX_VALUE },
            insuranceAlerting = insuranceDays.count { it != Int.MIN_VALUE && it <= ir.hse.system.core.insurance.InsuranceRules.REMINDER_DAYS },
            instructionsTrend = trendPercent(d.instructionsAll.map { it.createdAt }),
            checklistsTrend = trendPercent(d.entriesAll.map { it.createdAt }),
            docsTrend = trendPercent(d.docsAll.map { it.createdAt }),
            incidentsTrend = trendPercent(incidents.map { it.createdAt }),
            recentLogs = e.logs,
            recentReports = d.reports.take(5)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    val unreadNotifications = c.db.notificationDao().observeUnreadCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun loadUser() {
        viewModelScope.launch {
            _user.value = c.session.currentUserId()?.let { c.db.userDao().byId(it) }
        }
    }

    fun hasPermission(p: Permission): Boolean =
        _user.value?.let { RolePermissions.of(Role.from(it.role)).contains(p) } == true

    fun refresh() { loadUser() }

    /** درصد تغییر تعداد رکوردهای ۳۰ روز اخیر نسبت به ۳۰ روز پیش از آن */
    private fun trendPercent(times: List<Long>): Int? {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val current = times.count { it in (now - 30 * day)..now }
        val previous = times.count { it in (now - 60 * day) until (now - 30 * day) }
        if (current == 0 && previous == 0) return null
        if (previous == 0) return 100
        return ((current - previous) * 100.0 / previous).roundToInt()
    }
}
