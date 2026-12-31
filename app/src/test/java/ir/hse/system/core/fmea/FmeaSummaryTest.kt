package ir.hse.system.core.fmea

import ir.hse.system.core.data.db.FmeaRiskEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class FmeaSummaryTest {

    private fun risk(
        id: String,
        severity: Int,
        occurrence: Int,
        detection: Int,
        actionStatus: String = "OPEN"
    ) = FmeaRiskEntity(
        id = id,
        failureMode = "حالت $id",
        severity = severity,
        occurrence = occurrence,
        detection = detection,
        actionStatus = actionStatus,
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L,
        createdBy = "کارشناس"
    )

    @Test
    fun countsPrioritiesUsingAiagVdaApTable() {
        val risks = listOf(
            risk("h1", 9, 5, 5, "OPEN"),       // H
            risk("h2", 8, 4, 7, "IN_PROGRESS"), // H
            risk("m1", 5, 6, 5, "DONE"),        // M
            risk("l1", 1, 10, 10, "DONE")       // L
        )
        val summary = FmeaSummary.from(risks)
        assertEquals(4, summary.total)
        assertEquals(2, summary.highPriority)
        assertEquals(1, summary.mediumPriority)
        assertEquals(1, summary.lowPriority)
        assertEquals(2, summary.openActions)
        assertEquals(2, summary.byPriority[ir.hse.system.core.data.model.ActionPriority.HIGH])
    }

    @Test
    fun emptyListGivesZeroes() {
        val summary = FmeaSummary.from(emptyList())
        assertEquals(0, summary.total)
        assertEquals(0, summary.highPriority)
        assertEquals(0, summary.openActions)
    }
}
