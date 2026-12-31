package ir.hse.system.core.fmea

import ir.hse.system.core.data.db.FmeaRiskEntity
import ir.hse.system.core.data.model.ActionPriority
import ir.hse.system.core.data.model.FmeaActionStatus

/** خلاصه شاخص‌های FMEA برای داشبورد و گزارش‌های دوره‌ای */
data class FmeaSummary(
    val total: Int = 0,
    val highPriority: Int = 0,
    val mediumPriority: Int = 0,
    val lowPriority: Int = 0,
    val openActions: Int = 0
) {
    val byPriority: Map<ActionPriority, Int>
        get() = mapOf(
            ActionPriority.HIGH to highPriority,
            ActionPriority.MEDIUM to mediumPriority,
            ActionPriority.LOW to lowPriority
        )

    companion object {
        fun from(risks: List<FmeaRiskEntity>): FmeaSummary {
            var high = 0
            var medium = 0
            var low = 0
            var open = 0
            risks.forEach { risk ->
                when (FmeaScoring.actionPriority(risk.severity, risk.occurrence, risk.detection)) {
                    ActionPriority.HIGH -> high++
                    ActionPriority.MEDIUM -> medium++
                    ActionPriority.LOW -> low++
                }
                val status = FmeaActionStatus.from(risk.actionStatus)
                if (status == FmeaActionStatus.OPEN || status == FmeaActionStatus.IN_PROGRESS) open++
            }
            return FmeaSummary(
                total = risks.size,
                highPriority = high,
                mediumPriority = medium,
                lowPriority = low,
                openActions = open
            )
        }
    }
}
