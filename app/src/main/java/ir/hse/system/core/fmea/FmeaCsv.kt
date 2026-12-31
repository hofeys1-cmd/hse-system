package ir.hse.system.core.fmea

import ir.hse.system.core.data.db.FmeaRiskEntity
import ir.hse.system.core.data.model.ActionPriority
import ir.hse.system.core.data.model.FmeaActionStatus
import ir.hse.system.core.data.model.FmeaRiskType
import ir.hse.system.core.util.JalaliDate

/** خروجی CSV کاربرگ FMEA برای تحلیل در Excel (سازگار با UTF-8 BOM) */
object FmeaCsv {

    private val headers = listOf(
        "ردیف", "شماره کاربرگ", "گام فرایند / واحد", "تجهیز", "وظیفه / کارکرد",
        "حالت خرابی", "اثر خرابی", "S", "علت خرابی", "O", "کنترل پیشگیرانه", "کنترل کشفی", "D",
        "AP", "RPN", "حوزه‌های ریسک", "دسته جنبه زیست‌محیطی", "جنبه زیست‌محیطی", "پیامد زیست‌محیطی",
        "جنبه مهم", "معیار اهمیت", "اقدام اصلاحی پیشنهادی", "مسئول", "مهلت اقدام", "وضعیت اقدام",
        "اقدام انجام‌شده", "S'", "O'", "D'", "RPN باقیمانده", "AP باقیمانده",
        "ملاحظات", "ارزیاب", "تیم ارزیابی", "تاریخ ارزیابی", "ثبت‌کننده", "آخرین ویرایش"
    )

    private fun esc(value: String): String {
        val v = value.replace("\r\n", "\n").replace('\r', '\n')
        return if (v.any { it == ',' || it == '"' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    private fun date(millis: Long): String =
        if (millis <= 0) "" else JalaliDate.fromMillis(millis).let { "%04d/%02d/%02d".format(it.year, it.month, it.day) }

    fun build(rows: List<FmeaRiskEntity>): String {
        val sb = StringBuilder()
        sb.append(headers.joinToString(",") { esc(it) }).append("\n")
        rows.forEachIndexed { i, r ->
            val ap = FmeaScoring.actionPriority(r.severity, r.occurrence, r.detection)
            val hasEnv = FmeaRiskType.ENVIRONMENT.name in r.riskTypeList
            val significant = hasEnv && FmeaScoring.isEnvironmentalSignificant(
                r.riskTypeList, r.severity, r.occurrence, r.environmentalSignificant
            )
            val criteria = if (!hasEnv) "" else r.environmentalCriteria.ifBlank {
                FmeaScoring.environmentalCriteriaText(r.riskTypeList, r.severity, r.occurrence, significant)
            }
            val residualAp = r.residualActionPriority?.let { ActionPriority.from(it)?.short }.orEmpty()
            val row = listOf(
                (i + 1).toString(),
                r.worksheetNo,
                r.processStep,
                r.equipment,
                r.function,
                r.failureMode,
                r.failureEffect,
                r.severity.toString(),
                r.failureCause,
                r.occurrence.toString(),
                r.preventionControl,
                r.detectionControl,
                r.detection.toString(),
                ap.short,
                r.rpn.toString(),
                r.riskTypeList.mapNotNull { FmeaRiskType.from(it)?.fa }.joinToString("، "),
                r.aspectCategory,
                r.environmentalAspect,
                r.environmentalImpact,
                if (!hasEnv) "" else if (significant) "بله" else "خیر",
                criteria,
                r.recommendedAction,
                r.responsiblePerson,
                date(r.targetDate),
                FmeaActionStatus.from(r.actionStatus).fa,
                r.actionTaken,
                r.residualSeverity.takeIf { it in 1..10 }?.toString().orEmpty(),
                r.residualOccurrence.takeIf { it in 1..10 }?.toString().orEmpty(),
                r.residualDetection.takeIf { it in 1..10 }?.toString().orEmpty(),
                r.residualRpn?.toString().orEmpty(),
                residualAp,
                r.remarks,
                r.assessorName,
                r.teamMembers,
                date(r.assessmentDate),
                r.createdBy,
                date(r.updatedAt)
            )
            sb.append(row.joinToString(",") { esc(it) }).append("\n")
        }
        return sb.toString()
    }
}
