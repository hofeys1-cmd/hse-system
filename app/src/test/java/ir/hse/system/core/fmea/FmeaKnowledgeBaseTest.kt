package ir.hse.system.core.fmea

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FmeaKnowledgeBaseTest {

    @Test fun `matches steel plant equipment from keywords`() {
        val eaf = FmeaKnowledgeBase.match(FmeaAiInput(processStep = "کوره قوس الکتریکی", equipment = "EAF"))
        assertNotNull(eaf)
        assertTrue(eaf!!.title.contains("کوره قوس"))

        val crane = FmeaKnowledgeBase.match(FmeaAiInput(equipment = "جرثقیل سقفی"))
        assertNotNull(crane)
        assertTrue(crane!!.title.contains("جرثقیل"))

        val baghouse = FmeaKnowledgeBase.match(FmeaAiInput(equipment = "بگ هاوس غبارگیر"))
        assertNotNull(baghouse)
        assertTrue(baghouse!!.title.contains("غبارگیر"))

        val forklift = FmeaKnowledgeBase.match(FmeaAiInput(equipment = "لیفتراک"))
        assertNotNull(forklift)
        assertTrue(forklift!!.title.contains("لیفتراک"))
    }

    @Test fun `returns null for unrelated input`() {
        assertNull(FmeaKnowledgeBase.match(FmeaAiInput()))
        assertNull(FmeaKnowledgeBase.match(FmeaAiInput(processStep = "qqq zzz")))
    }

    @Test fun `offline suggestion for eaf includes safety health and environment`() {
        val s = FmeaKnowledgeBase.suggest(FmeaAiInput(processStep = "کوره قوس الکتریکی", equipment = "EAF"))
        assertEquals("OFFLINE", s.source)
        assertTrue(s.riskTypes.contains("SAFETY"))
        assertTrue(s.riskTypes.contains("HEALTH"))
        assertTrue(s.riskTypes.contains("ENVIRONMENT"))
        assertTrue(s.failureMode.isNotBlank())
        assertTrue(s.failureEffect.isNotBlank())
        assertTrue(s.failureCause.isNotBlank())
        assertTrue(s.preventionControl.isNotBlank())
        assertTrue(s.detectionControl.isNotBlank())
        assertTrue(s.recommendedAction.isNotBlank())
        assertTrue(s.severity in 1..10 && s.occurrence in 1..10 && s.detection in 1..10)
        assertTrue(s.environmentalAspect.isNotBlank())
        assertTrue(s.environmentalImpact.isNotBlank())
        assertTrue(s.aspectCategory in FmeaReference.environmentalAspectCategories)
        assertTrue(s.environmentalSignificant)
        assertTrue(s.environmentalCriteria.contains("ISO 14001"))
        assertTrue(s.note.contains("کوره قوس"))
        assertEquals(FmeaScoring.actionPriority(s.severity, s.occurrence, s.detection), s.actionPriority)
    }

    @Test fun `offline suggestion preserves user ratings and selected domains`() {
        val input = FmeaAiInput(
            processStep = "کوره قوس الکتریکی",
            severity = 6, occurrence = 7, detection = 2,
            riskTypes = listOf("HEALTH")
        )
        val s = FmeaKnowledgeBase.suggest(input)
        assertEquals(6, s.severity)
        assertEquals(7, s.occurrence)
        assertEquals(2, s.detection)
        assertEquals(listOf("HEALTH", "SAFETY", "ENVIRONMENT"), s.riskTypes)
        assertTrue(s.note.contains("حفظ"))
    }

    @Test fun `unmatched input yields honest generic suggestion without fabricated env aspect`() {
        val s = FmeaKnowledgeBase.suggest(
            FmeaAiInput(processStep = "qqq zzz", riskTypes = listOf("SAFETY", "HEALTH"))
        )
        assertEquals("OFFLINE", s.source)
        assertEquals(listOf("SAFETY", "HEALTH"), s.riskTypes)
        assertEquals("", s.environmentalAspect)
        assertEquals("", s.environmentalImpact)
        assertFalse(s.environmentalSignificant)
        assertEquals("", s.environmentalCriteria)
        assertTrue(s.note.contains("یافت نشد"))
        assertTrue(s.severity in 1..10)
    }

    @Test fun `generic environment suggestion computes significance`() {
        val low = FmeaKnowledgeBase.suggest(FmeaAiInput(processStep = "qqq zzz", riskTypes = listOf("ENVIRONMENT")))
        assertEquals(listOf("ENVIRONMENT"), low.riskTypes)
        assertFalse(low.environmentalSignificant)
        assertTrue(low.environmentalCriteria.isNotBlank())
        assertTrue(low.recommendedAction.contains("پایش"))

        val high = FmeaKnowledgeBase.suggest(
            FmeaAiInput(processStep = "qqq zzz", riskTypes = listOf("ENVIRONMENT"), severity = 8, occurrence = 2, detection = 6)
        )
        assertTrue(high.environmentalSignificant)
        assertTrue(high.environmentalCriteria.contains("S=8"))
    }

    @Test fun `every knowledge entry is complete and valid`() {
        assertTrue(FmeaKnowledgeBase.entries.size >= 15)
        for (e in FmeaKnowledgeBase.entries) {
            assertTrue(e.title.isNotBlank())
            assertTrue(e.keywords.isNotEmpty())
            assertTrue(e.riskTypes.isNotEmpty())
            assertTrue(e.failureMode.isNotBlank() && e.failureEffect.isNotBlank() && e.failureCause.isNotBlank())
            assertTrue(e.severity in 1..10 && e.occurrence in 1..10 && e.detection in 1..10)
            assertTrue(e.preventionControl.isNotBlank() && e.detectionControl.isNotBlank())
            assertTrue(e.recommendedAction.isNotBlank() && e.responsibleRole.isNotBlank())
            assertTrue(e.targetDays in 1..365)
            if ("ENVIRONMENT" in e.riskTypes && e.environmentalAspect.isNotBlank()) {
                assertTrue(e.aspectCategory in FmeaReference.environmentalAspectCategories)
                assertTrue(e.environmentalImpact.isNotBlank())
            }
        }
    }
}
