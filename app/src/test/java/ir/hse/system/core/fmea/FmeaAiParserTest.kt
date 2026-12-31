package ir.hse.system.core.fmea

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FmeaAiParserTest {

    private val input = FmeaAiInput(
        processStep = "خط نورد",
        equipment = "استند نورد",
        riskTypes = listOf("SAFETY")
    )

    private fun wrapped(content: String): String {
        val escaped = content.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        return """{"id":"x","choices":[{"index":0,"message":{"role":"assistant","content":"$escaped"}}]}"""
    }

    @Test fun `extracts content from openai compatible response`() {
        val content = """{"failureMode":"شکست غلتک","severity":8}"""
        val raw = wrapped(content)
        assertEquals(content, FmeaAiParser.extractContent(raw))
        val parsed = FmeaAiParser.parse(raw, "هوش مصنوعی رایگان آنلاین", input)
        assertNotNull(parsed)
        assertEquals("شکست غلتک", parsed!!.failureMode)
        assertEquals(8, parsed.severity)
        assertEquals("AI", parsed.source)
        assertEquals("هوش مصنوعی رایگان آنلاین", parsed.sourceLabel)
    }

    @Test fun `extracts content from markdown fenced response`() {
        val content = "متن اضافه\n```json\n{\"failureMode\":\"نشت روغن هیدرولیک\",\"failureEffect\":\"لغزندگی و آتش\",\"failureCause\":\"خرابی واشر\",\"severity\":7,\"occurrence\":5,\"detection\":4,\"recommendedAction\":\"تعویض واشر و بازرسی دوره‌ای\",\"responsibleRole\":\"تعمیرات\",\"targetDays\":10}\n```\nپایان"
        val parsed = FmeaAiParser.parse(content, "تست", input)
        assertNotNull(parsed)
        assertEquals("نشت روغن هیدرولیک", parsed!!.failureMode)
        assertEquals("لغزندگی و آتش", parsed.failureEffect)
        assertEquals("خرابی واشر", parsed.failureCause)
        assertEquals(7, parsed.severity)
        assertEquals(5, parsed.occurrence)
        assertEquals(4, parsed.detection)
        assertEquals(10, parsed.targetDays)
        assertEquals(listOf("SAFETY"), parsed.riskTypes)
    }

    @Test fun `sanitizes invalid domains ratings and target days`() {
        val content = """{"riskTypes":["safety","ENVIRONMENT","BOGUS"],"failureMode":"انتشار گردوغبار","failureEffect":"آلودگی هوا","failureCause":"خرابی بگ‌هاوس","severity":99,"occurrence":0,"detection":"7","targetDays":900,"environmentalSignificant":true,"aspectCategory":"انتشار به هوا","environmentalAspect":"انتشار ذرات معلق","environmentalImpact":"آلودگی هوا","environmentalCriteria":"معیار تیم"}"""
        val withRatings = input.copy(severity = 6, occurrence = 5, detection = 4)
        val parsed = FmeaAiParser.parse(content, "تست", withRatings)
        assertNotNull(parsed)
        assertEquals(listOf("SAFETY", "ENVIRONMENT"), parsed!!.riskTypes)
        assertEquals(6, parsed.severity) // مقدار نامعتبر ۹۹ → مقدار ورودی کاربر
        assertEquals(5, parsed.occurrence) // ۰ نامعتبر → مقدار ورودی
        assertEquals(7, parsed.detection)
        assertEquals(365, parsed.targetDays)
        assertTrue(parsed.environmentalSignificant)
        assertEquals("انتشار به هوا", parsed.aspectCategory)
        assertEquals("معیار تیم", parsed.environmentalCriteria)
    }

    @Test fun `falls back to defaults and clears env fields when environment not selected`() {
        val content = """{"riskTypes":["HEALTH"],"failureMode":"کمردرد","severity":-3,"occurrence":"abc","detection":null,"aspectCategory":"پساب","environmentalAspect":"تخلیه پساب","environmentalImpact":"آلودگی آب","environmentalSignificant":true,"targetDays":0}"""
        val parsed = FmeaAiParser.parse(content, "تست", input.copy(riskTypes = emptyList()))
        assertNotNull(parsed)
        assertEquals(listOf("HEALTH"), parsed!!.riskTypes)
        assertEquals(5, parsed.severity)
        assertEquals(4, parsed.occurrence)
        assertEquals(5, parsed.detection)
        assertEquals(1, parsed.targetDays)
        assertEquals("", parsed.aspectCategory)
        assertEquals("", parsed.environmentalAspect)
        assertEquals("", parsed.environmentalImpact)
        assertFalse(parsed.environmentalSignificant)
        assertEquals("", parsed.environmentalCriteria)
    }

    @Test fun `computes environmental significance and criteria when omitted by model`() {
        val content = """{"riskTypes":["ENVIRONMENT"],"failureMode":"نشت پساب اسیدی","severity":8,"occurrence":3,"detection":5}"""
        val parsed = FmeaAiParser.parse(content, "تست", FmeaAiInput())
        assertNotNull(parsed)
        assertTrue(parsed!!.environmentalSignificant)
        assertTrue(parsed.environmentalCriteria.contains("ISO 14001"))
    }

    @Test fun `rejects responses without any failure description or valid json`() {
        assertNull(FmeaAiParser.parse("سلام، من یک مدل هستم", "تست", input))
        assertNull(FmeaAiParser.parse("""{"severity":8,"occurrence":4,"detection":5}""", "تست", input))
        assertNull(FmeaAiParser.parse("""{"riskTypes":["SAFETY"],"severity":8}""", "تست", FmeaAiInput()))
        assertEquals("""{"a":1}""", FmeaAiParser.extractJsonObject("متن {\"a\":1} پایان"))
        assertNull(FmeaAiParser.extractJsonObject("بدون آکولاد"))
    }

    @Test fun `fills blank failure fields from user input`() {
        val content = """{"riskTypes":["SAFETY"],"severity":9,"occurrence":4,"detection":3}"""
        val withText = input.copy(failureMode = "برخورد با قطعه متحرک", failureEffect = "آسیب بدنی")
        val parsed = FmeaAiParser.parse(content, "تست", withText)
        assertNotNull(parsed)
        assertEquals("برخورد با قطعه متحرک", parsed!!.failureMode)
        assertEquals("آسیب بدنی", parsed.failureEffect)
    }

    @Test fun `mode enum parses safely`() {
        assertEquals(FmeaAiMode.OFFLINE, FmeaAiMode.from(null))
        assertEquals(FmeaAiMode.OFFLINE, FmeaAiMode.from("UNKNOWN"))
        assertEquals(FmeaAiMode.FREE_ONLINE, FmeaAiMode.from("FREE_ONLINE"))
        assertEquals(FmeaAiMode.CUSTOM, FmeaAiMode.from("CUSTOM"))
        assertEquals(FmeaAiMode.OFFLINE, FmeaAiConfig().modeEnum)
        assertEquals(FmeaAssistant.FREE_ENDPOINT, FmeaAssistant.defaultConfig(FmeaAiMode.FREE_ONLINE).endpoint)
        assertEquals(FmeaAssistant.CUSTOM_DEFAULT_ENDPOINT, FmeaAssistant.defaultConfig(FmeaAiMode.CUSTOM).endpoint)
        assertTrue(FmeaAssistant.systemPrompt().contains("JSON"))
        assertTrue(FmeaAssistant.userPrompt(input).contains("خط نورد"))
    }
}
