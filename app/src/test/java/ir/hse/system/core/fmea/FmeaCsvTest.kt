package ir.hse.system.core.fmea

import ir.hse.system.core.data.db.FmeaRiskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FmeaCsvTest {

    private fun entity(
        id: String = "r1",
        riskTypes: String = "SAFETY",
        severity: Int = 9,
        occurrence: Int = 4,
        detection: Int = 2,
        environmentalSignificant: Boolean = false,
        environmentalCriteria: String = "",
        residualSeverity: Int = 0,
        residualOccurrence: Int = 0,
        residualDetection: Int = 0,
        worksheetNo: String = "FMEA-1404-01"
    ) = FmeaRiskEntity(
        id = id,
        worksheetNo = worksheetNo,
        processStep = "کوره قوس الکتریکی",
        equipment = "EAF",
        function = "ذوب",
        failureMode = "نشت آب خنک‌کننده، انفجار بخار \"شدید\"",
        failureEffect = "سوختگی\nو توقف خط",
        severity = severity,
        failureCause = "خوردگی پنل",
        occurrence = occurrence,
        preventionControl = "بازرسی دوره‌ای",
        detectionControl = "حسگر دما",
        detection = detection,
        riskTypes = riskTypes,
        aspectCategory = if ("ENVIRONMENT" in riskTypes) "انتشار به هوا" else "",
        environmentalAspect = if ("ENVIRONMENT" in riskTypes) "انتشار گردوغبار" else "",
        environmentalImpact = if ("ENVIRONMENT" in riskTypes) "آلودگی هوا" else "",
        environmentalSignificant = environmentalSignificant,
        environmentalCriteria = environmentalCriteria,
        recommendedAction = "نصب سیستم پایش",
        responsiblePerson = "سرپرست ذوب",
        actionStatus = "OPEN",
        residualSeverity = residualSeverity,
        residualOccurrence = residualOccurrence,
        residualDetection = residualDetection,
        assessorName = "کارشناس HSE",
        assessmentDate = 1_700_000_000_000L,
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L,
        createdBy = "مدیر HSE"
    )

    /** پارسر ساده CSV برای بررسی تعداد ستون‌ها و بازکردن فیلدهای نقل‌قول‌دار */
    private fun parse(csv: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csv.length) {
            val c = csv[i]
            when {
                inQuotes && c == '"' && i + 1 < csv.length && csv[i + 1] == '"' -> {
                    field.append('"'); i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    row.add(field.toString()); field.setLength(0)
                }
                (c == '\n' || c == '\r') && !inQuotes -> {
                    if (c == '\r' && i + 1 < csv.length && csv[i + 1] == '\n') i++
                    row.add(field.toString()); field.setLength(0)
                    rows.add(row); row = mutableListOf()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString()); rows.add(row)
        }
        return rows
    }

    @Test
    fun headersAndRowHave37Columns() {
        val rows = parse(FmeaCsv.build(listOf(entity())))
        assertEquals(2, rows.size)
        assertEquals(37, rows[0].size)
        assertEquals(37, rows[1].size)
        assertEquals("ردیف", rows[0][0])
        assertEquals("حالت خرابی", rows[0][5])
        assertEquals("AP", rows[0][13])
        assertEquals("RPN", rows[0][14])
        assertEquals("1", rows[1][0])
        assertEquals("FMEA-1404-01", rows[1][1])
    }

    @Test
    fun escapesCommasQuotesAndNewlines() {
        val csv = FmeaCsv.build(listOf(entity()))
        val row = parse(csv)[1]
        // حالت خرابی شامل کاما، نقل‌قول و فضای خالی است
        assertEquals("نشت آب خنک‌کننده، انفجار بخار \"شدید\"", row[5])
        assertEquals("سوختگی\nو توقف خط", row[6])
        assertEquals("H", row[13])
        assertEquals("72", row[14]) // 9 × 4 × 2
        assertTrue(csv.contains("\"نشت آب خنک‌کننده، انفجار بخار \"\"شدید\"\"\""))
    }

    @Test
    fun environmentalColumnsOnlyFilledForEnvironmentRisks() {
        val safetyRow = parse(FmeaCsv.build(listOf(entity(riskTypes = "SAFETY,HEALTH"))))[1]
        assertEquals("ایمنی، بهداشت", safetyRow[15])
        assertEquals("", safetyRow[18])
        assertEquals("", safetyRow[19]) // جنبه مهم

        // رکورد ذخیره‌شده با S=8 و اهمیت ثبت‌شده «مهم» (معیار خودکار S ≥ 7)
        val envRow = parse(
            FmeaCsv.build(listOf(entity(riskTypes = "ENVIRONMENT", severity = 8, occurrence = 3, detection = 5, environmentalSignificant = true)))
        )[1]
        assertEquals("محیط زیست", envRow[15])
        assertEquals("انتشار گردوغبار", envRow[17])
        assertEquals("بله", envRow[19])
        assertTrue(envRow[20].contains("S=8"))

        // S=3, O=2 و اهمیت ثبت‌شده «غیرمهم»
        val lowRow = parse(
            FmeaCsv.build(listOf(entity(riskTypes = "SAFETY,ENVIRONMENT", severity = 3, occurrence = 2, detection = 4, environmentalSignificant = false)))
        )[1]
        assertEquals("خیر", lowRow[19])
        assertTrue(lowRow[20].isNotBlank())
    }

    @Test
    fun residualColumnsAndDates() {
        val none = parse(FmeaCsv.build(listOf(entity())))[1]
        assertEquals("", none[26])
        assertEquals("", none[29])
        assertEquals("", none[30])

        val withResidual = parse(FmeaCsv.build(listOf(entity(residualSeverity = 6, residualOccurrence = 2, residualDetection = 3))))[1]
        assertEquals("6", withResidual[26])
        assertEquals("2", withResidual[27])
        assertEquals("3", withResidual[28])
        assertEquals("36", withResidual[29]) // RPN باقیمانده
        assertEquals(FmeaScoring.actionPriority(6, 2, 3).short, withResidual[30]) // AP باقیمانده
        // تاریخ شمسی به شکل yyyy/MM/dd
        assertTrue(Regex("^\\d{4}/\\d{2}/\\d{2}$").matches(withResidual[34]))
    }
}
