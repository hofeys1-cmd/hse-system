package ir.hse.system.core.fmea

import ir.hse.system.core.data.model.ActionPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FmeaScoringTest {

    // جدول مرجع مستقل AIAG-VDA (2019): [باند S][باند O] = ۴ کاراکتر برای باندهای D (۱ | ۲-۴ | ۵-۶ | ۷-۱۰)
    private val sBands = listOf(listOf(1), listOf(2, 3), listOf(4, 5, 6), listOf(7, 8), listOf(9, 10))
    private val oBands = listOf(listOf(1), listOf(2, 3), listOf(4, 5), listOf(6, 7), listOf(8, 9, 10))
    private val dBands = listOf(listOf(1), listOf(2, 3, 4), listOf(5, 6), listOf(7, 8, 9, 10))
    private val reference = listOf(
        listOf("LLLL", "LLLL", "LLLL", "LLLL", "LLLL"), // S 1
        listOf("LLLL", "LLLL", "LLLL", "LLLL", "LLMM"), // S 2-3
        listOf("LLLL", "LLLL", "LLLM", "LMMM", "MMHH"), // S 4-6
        listOf("LLLL", "LLMM", "MMMH", "MHHH", "HHHH"), // S 7-8
        listOf("LLLL", "LLMH", "MHHH", "HHHH", "HHHH")  // S 9-10
    )

    @Test fun `ap lookup matches official table for all 1000 combinations`() {
        for (s in 1..10) for (o in 1..10) for (d in 1..10) {
            val si = sBands.indexOfFirst { s in it }
            val oi = oBands.indexOfFirst { o in it }
            val di = dBands.indexOfFirst { d in it }
            val expected = when (reference[si][oi][di]) {
                'H' -> ActionPriority.HIGH
                'M' -> ActionPriority.MEDIUM
                else -> ActionPriority.LOW
            }
            assertEquals("S=$s O=$o D=$d", expected, FmeaScoring.actionPriority(s, o, d))
        }
    }

    @Test fun `worked aiag-vda examples map to expected action priority`() {
        val cases = listOf(
            Triple(9, 4, 2) to "H",
            Triple(4, 6, 3) to "M",
            Triple(6, 4, 3) to "L",
            Triple(10, 4, 2) to "H",
            Triple(3, 8, 5) to "M",
            Triple(10, 3, 4) to "L",
            Triple(10, 5, 6) to "H",
            Triple(10, 5, 3) to "H",
            Triple(10, 3, 6) to "M",
            Triple(10, 3, 3) to "L"
        )
        for ((t, letter) in cases) {
            assertEquals("S=${t.first} O=${t.second} D=${t.third}", letter, FmeaScoring.actionPriority(t.first, t.second, t.third).short)
        }
    }

    @Test fun `sanity rules hold`() {
        for (o in 1..10) for (d in 1..10) {
            assertEquals(ActionPriority.LOW, FmeaScoring.actionPriority(1, o, d))
            assertEquals(ActionPriority.LOW, FmeaScoring.actionPriority(10, 1, d))
            assertEquals(ActionPriority.LOW, FmeaScoring.actionPriority(3, 7, d))
            assertFalse("S=2-3 never High", FmeaScoring.actionPriority(2, o, d) == ActionPriority.HIGH)
            assertFalse("S=3 never High", FmeaScoring.actionPriority(3, o, d) == ActionPriority.HIGH)
        }
        assertTrue(FmeaScoring.actionPriority(4, 8, 5) == ActionPriority.HIGH)
        assertTrue(FmeaScoring.actionPriority(6, 10, 10) == ActionPriority.HIGH)
        assertTrue(FmeaScoring.actionPriority(4, 8, 4) == ActionPriority.MEDIUM)
        assertTrue(FmeaScoring.actionPriority(9, 4, 1) == ActionPriority.MEDIUM)
        assertTrue(FmeaScoring.actionPriority(9, 4, 2) == ActionPriority.HIGH)
        assertTrue(FmeaScoring.actionPriority(9, 6, 1) == ActionPriority.HIGH)
    }

    @Test fun `ratings are clamped and rpn computed from 1 to 1000`() {
        assertTrue(FmeaScoring.isValidRating(1))
        assertTrue(FmeaScoring.isValidRating(10))
        assertFalse(FmeaScoring.isValidRating(0))
        assertFalse(FmeaScoring.isValidRating(11))
        assertEquals(1, FmeaScoring.rpn(0, 0, 0))
        assertEquals(1000, FmeaScoring.rpn(10, 10, 10))
        assertEquals(120, FmeaScoring.rpn(4, 6, 5))
        assertEquals(10, FmeaScoring.rpn(99, 1, 1))
    }

    @Test fun `residual scores are null until complete`() {
        assertNull(FmeaScoring.residualRpn(0, 4, 4))
        assertNull(FmeaScoring.residualRpn(5, 0, 4))
        assertNull(FmeaScoring.residualRpn(5, 4, 11))
        assertNull(FmeaScoring.residualActionPriority(5, 4, 0))
        assertEquals(48, FmeaScoring.residualRpn(4, 3, 4))
        assertEquals(ActionPriority.LOW, FmeaScoring.residualActionPriority(4, 3, 4))
        assertEquals(ActionPriority.HIGH, FmeaScoring.residualActionPriority(9, 6, 5))
    }

    @Test fun `environmental significance follows iso 14001 criteria`() {
        val env = listOf("ENVIRONMENT")
        val both = listOf("SAFETY", "ENVIRONMENT")
        assertFalse(FmeaScoring.isEnvironmentalSignificant(listOf("SAFETY"), 10, 10))
        assertFalse(FmeaScoring.isEnvironmentalSignificant(emptyList(), 10, 10))
        assertFalse(FmeaScoring.suggestedEnvironmentalSignificance(env, 6, 5))
        assertTrue(FmeaScoring.suggestedEnvironmentalSignificance(env, 7, 1))
        assertTrue(FmeaScoring.suggestedEnvironmentalSignificance(both, 4, 6))
        assertFalse(FmeaScoring.suggestedEnvironmentalSignificance(both, 3, 10))
        assertTrue(FmeaScoring.isEnvironmentalSignificant(both, 2, 2, manual = true))
        assertFalse(FmeaScoring.isEnvironmentalSignificant(env, 9, 9, manual = false))

        val sigText = FmeaScoring.environmentalCriteriaText(env, 8, 5, true)
        assertTrue(sigText.contains("ISO 14001"))
        assertTrue(sigText.contains("S=8"))
        val moderateText = FmeaScoring.environmentalCriteriaText(env, 5, 7, true)
        assertTrue(moderateText.contains("O=7"))
        val notSigText = FmeaScoring.environmentalCriteriaText(env, 3, 2, false)
        assertTrue(notSigText.isNotBlank())
        assertEquals("", FmeaScoring.environmentalCriteriaText(listOf("SAFETY"), 8, 8, true))
    }

    @Test fun `reference scales cover 1 to 10 in descending order`() {
        for (scale in listOf(FmeaScales.severity, FmeaScales.occurrence, FmeaScales.detection)) {
            assertEquals(10, scale.size)
            assertEquals((10 downTo 1).toList(), scale.map { it.value })
            assertTrue(scale.all { it.title.isNotBlank() && it.description.isNotBlank() })
        }
        assertTrue(FmeaReference.standards.any { it.code.contains("AIAG-VDA") })
        assertTrue(FmeaReference.standards.any { it.code.contains("ISO 14001") })
        assertEquals(7, FmeaReference.steps.size)
        assertEquals(8, FmeaReference.environmentalAspectCategories.size)
        assertTrue(FmeaReference.apSummaryLines.all { it.isNotBlank() })
        assertFalse(FmeaReference.apGuidance(ActionPriority.HIGH).isBlank())
    }
}
