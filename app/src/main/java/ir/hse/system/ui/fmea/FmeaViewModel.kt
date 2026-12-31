package ir.hse.system.ui.fmea

import ir.hse.system.core.data.db.FmeaRiskEntity
import ir.hse.system.core.data.model.Permission
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.data.model.RolePermissions
import ir.hse.system.core.fmea.FmeaAiConfig
import ir.hse.system.core.fmea.FmeaAiInput
import ir.hse.system.core.fmea.FmeaAiMode
import ir.hse.system.core.fmea.FmeaAiOutcome
import ir.hse.system.core.fmea.FmeaAiSuggestion
import ir.hse.system.core.fmea.FmeaAssistant
import ir.hse.system.core.fmea.FmeaCsv
import ir.hse.system.core.util.FmeaPdfBuilder
import ir.hse.system.di.AppContainer
import ir.hse.system.ui.common.SectionViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** وضعیت همیار هوشمند FMEA در فرم */
sealed interface FmeaAiUiState {
    data object Idle : FmeaAiUiState
    data object Loading : FmeaAiUiState
    data class Result(val suggestion: FmeaAiSuggestion) : FmeaAiUiState
    data class Error(val message: String) : FmeaAiUiState
}

class FmeaViewModel(c: AppContainer) : SectionViewModel(c) {
    private val repo = c.fmeaRepo

    override val canEdit: Boolean
        get() = user.value?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EDIT_FMEA) } == true

    /** نسخه قابل مشاهده برای Compose (user در init به‌صورت غیرهمگام بارگذاری می‌شود) */
    val canEditFlow: StateFlow<Boolean> = user
        .map { u -> u?.let { RolePermissions.of(Role.from(it.role)).contains(Permission.EDIT_FMEA) } == true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val risks = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiConfig = c.session.aiConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FmeaAiConfig())

    private val _aiState = MutableStateFlow<FmeaAiUiState>(FmeaAiUiState.Idle)
    val aiState: StateFlow<FmeaAiUiState> = _aiState

    fun save(draft: FmeaRiskEntity, existing: FmeaRiskEntity?) {
        viewModelScope.launch { repo.save(requireUser(), draft, existing) }
    }

    fun delete(risk: FmeaRiskEntity) {
        viewModelScope.launch { repo.delete(requireUser(), risk) }
    }

    fun saveAiConfig(config: FmeaAiConfig) {
        viewModelScope.launch { c.session.setAiConfig(config) }
    }

    /** تغییر سریع حالت همیار از داخل فرم؛ تنظیمات اختصاصی سرویس دلخواه حفظ می‌شود */
    fun setAiMode(mode: FmeaAiMode) {
        val current = aiConfig.value
        if (current.modeEnum == mode) return
        val updated = when (mode) {
            FmeaAiMode.OFFLINE -> current.copy(mode = mode.name)
            FmeaAiMode.FREE_ONLINE -> current.copy(
                mode = mode.name, endpoint = FmeaAssistant.FREE_ENDPOINT, model = FmeaAssistant.FREE_MODEL
            )
            FmeaAiMode.CUSTOM -> if (current.endpoint == FmeaAssistant.FREE_ENDPOINT) {
                FmeaAssistant.defaultConfig(FmeaAiMode.CUSTOM)
            } else current.copy(mode = mode.name)
        }
        saveAiConfig(updated)
    }

    fun requestAi(input: FmeaAiInput) {
        if (_aiState.value is FmeaAiUiState.Loading) return
        _aiState.value = FmeaAiUiState.Loading
        viewModelScope.launch {
            _aiState.value = when (val outcome = FmeaAssistant.suggest(aiConfig.value, input)) {
                is FmeaAiOutcome.Success -> FmeaAiUiState.Result(outcome.suggestion)
                is FmeaAiOutcome.Failure -> FmeaAiUiState.Error(outcome.message)
            }
        }
    }

    fun resetAi() {
        _aiState.value = FmeaAiUiState.Idle
    }

    fun exportPdf(worksheetNo: String, rows: List<FmeaRiskEntity>, onReady: (File?) -> Unit) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching { FmeaPdfBuilder.build(c.context, worksheetNo, rows) }.getOrNull()
            }
            onReady(file)
        }
    }

    fun exportCsv(rows: List<FmeaRiskEntity>, onReady: (File?) -> Unit) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(c.context.filesDir, "fmea_csv").apply { mkdirs() }
                    val out = File(dir, "fmea_export_${System.currentTimeMillis()}.csv")
                    out.outputStream().use { stream ->
                        stream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                        stream.write(FmeaCsv.build(rows).toByteArray(Charsets.UTF_8))
                    }
                    out
                }.getOrNull()
            }
            onReady(file)
        }
    }
}
