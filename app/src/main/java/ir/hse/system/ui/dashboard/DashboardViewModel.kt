package ir.hse.system.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.core.data.model.Permission
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.data.model.RolePermissions
import ir.hse.system.core.sync.SyncEngine
import ir.hse.system.core.sync.SyncUiState
import ir.hse.system.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** داده‌های داشبورد */
data class DashboardStats(
    val instructions: Int = 0,
    val activeDocs: Int = 0,
    val checklistsApproved: Int = 0,
    val checklistsPending: Int = 0,
    val usersActive: Int = 0,
    val reportsTotal: Int = 0,
    val urgentReports: Int = 0,
    val openReports: Int = 0,
    val incidents: Int = 0,
    val fireEquipment: Int = 0,
    val faultyEquipment: Int = 0,
    val recentLogs: List<ir.hse.system.core.data.db.ActivityLogEntity> = emptyList(),
    val recentReports: List<ir.hse.system.core.data.db.HseReportEntity> = emptyList()
)

class DashboardViewModel(private val c: AppContainer) : ViewModel() {

    private val _user = MutableStateFlow<UserEntity?>(null)
    val user: StateFlow<UserEntity?> = _user

    val syncState: StateFlow<SyncUiState> = c.syncEngine.state

    private data class DomainCounts(
        val instructions: Int, val activeDocs: Int, val docsTotal: Int,
        val checklistsApproved: Int, val checklistsPending: Int, val usersActive: Int,
        val reports: List<ir.hse.system.core.data.db.HseReportEntity>,
        val equipment: Int, val faulty: Int
    )

    private data class LogsData(val logs: List<ir.hse.system.core.data.db.ActivityLogEntity>)

    private val domainFlow = combine(
        c.instructionRepo.observeAll(),
        c.docRepo.observeAll(),
        c.checklistRepo.observeEntries(),
        c.userRepo.observeActiveCount(),
        c.hseRepo.observeAll()
    ) { instructions, docs, entries, usersActive, reports ->
        DomainCounts(
            instructions = instructions.count { it.published },
            activeDocs = docs.count { it.status == "APPROVED" },
            docsTotal = docs.size,
            checklistsApproved = entries.count { it.approvalStatus == "APPROVED" },
            checklistsPending = entries.count { it.approvalStatus == "PENDING" },
            usersActive = usersActive,
            reports = reports,
            equipment = 0, faulty = 0
        )
    }

    private val extraFlow = combine(
        c.fireRepo.observeEquipmentCount(),
        c.fireRepo.observeFaultyCount(),
        c.db.logDao().observeRecent(8)
    ) { equipment, faulty, logs ->
        Triple(equipment, faulty, logs)
    }

    val stats: StateFlow<DashboardStats> = combine(domainFlow, extraFlow, c.hseRepo.observeUrgent()) { d, e, urgent ->
        DashboardStats(
            instructions = d.instructions,
            activeDocs = d.activeDocs,
            checklistsApproved = d.checklistsApproved,
            checklistsPending = d.checklistsPending,
            usersActive = d.usersActive,
            reportsTotal = d.reports.size,
            urgentReports = urgent,
            openReports = d.reports.count { it.status != "CLOSED" },
            incidents = d.reports.count { it.type in setOf("INCIDENT", "NEAR_MISS") },
            fireEquipment = e.first,
            faultyEquipment = e.second,
            recentLogs = e.third,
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
}
