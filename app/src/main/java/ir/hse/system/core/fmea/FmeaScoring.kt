package ir.hse.system.core.fmea

import ir.hse.system.core.data.model.ActionPriority
import ir.hse.system.core.data.model.FmeaRiskType

/**
 * موتور امتیازدهی FMEA مطابق AIAG-VDA FMEA Handbook (ویرایش اول، ۲۰۱۹) و IEC 60812:2018:
 * - اولویت اقدام (AP) بر پایه جدول رسمی S×O×D ملاک اصلی تصمیم‌گیری و اولویت‌بندی است.
 * - RPN = S×O×D به‌عنوان شاخص مکمل (روند و مقایسه) حفظ می‌شود.
 * - امتیازها صحیح در بازه ۱ تا ۱۰ هستند.
 */
object FmeaScoring {
    const val MIN_RATING = 1
    const val MAX_RATING = 10

    fun isValidRating(value: Int): Boolean = value in MIN_RATING..MAX_RATING

    fun clamp(value: Int): Int = value.coerceIn(MIN_RATING, MAX_RATING)

    /** شاخص مکمل ریسک: حاصل‌ضرب شدت × وقوع × کشف (۱ تا ۱۰۰۰) */
    fun rpn(severity: Int, occurrence: Int, detection: Int): Int =
        clamp(severity) * clamp(occurrence) * clamp(detection)

    private fun row(vararg codes: Char): Array<ActionPriority> = Array(codes.size) { i ->
        when (codes[i]) {
            'H' -> ActionPriority.HIGH
            'M' -> ActionPriority.MEDIUM
            else -> ActionPriority.LOW
        }
    }

    /**
     * جدول رسمی AIAG-VDA (۲۰۱۹): [باند شدت][باند وقوع][باند کشف]
     * باندهای شدت: ۱ | ۲-۳ | ۴-۶ | ۷-۸ | ۹-۱۰
     * باندهای وقوع: ۱ | ۲-۳ | ۴-۵ | ۶-۷ | ۸-۱۰
     * باندهای کشف: ۱ | ۲-۴ | ۵-۶ | ۷-۱۰
     */
    private val AP: Array<Array<Array<ActionPriority>>> = arrayOf(
        // شدت ۱
        arrayOf(
            row('L', 'L', 'L', 'L'), // وقوع ۱
            row('L', 'L', 'L', 'L'), // وقوع ۲-۳
            row('L', 'L', 'L', 'L'), // وقوع ۴-۵
            row('L', 'L', 'L', 'L'), // وقوع ۶-۷
            row('L', 'L', 'L', 'L')  // وقوع ۸-۱۰
        ),
        // شدت ۲-۳
        arrayOf(
            row('L', 'L', 'L', 'L'), // وقوع ۱
            row('L', 'L', 'L', 'L'), // وقوع ۲-۳
            row('L', 'L', 'L', 'L'), // وقوع ۴-۵
            row('L', 'L', 'L', 'L'), // وقوع ۶-۷
            row('L', 'L', 'M', 'M')  // وقوع ۸-۱۰
        ),
        // شدت ۴-۶
        arrayOf(
            row('L', 'L', 'L', 'L'), // وقوع ۱
            row('L', 'L', 'L', 'L'), // وقوع ۲-۳
            row('L', 'L', 'L', 'M'), // وقوع ۴-۵
            row('L', 'M', 'M', 'M'), // وقوع ۶-۷
            row('M', 'M', 'H', 'H')  // وقوع ۸-۱۰
        ),
        // شدت ۷-۸
        arrayOf(
            row('L', 'L', 'L', 'L'), // وقوع ۱
            row('L', 'L', 'M', 'M'), // وقوع ۲-۳
            row('M', 'M', 'M', 'H'), // وقوع ۴-۵
            row('M', 'H', 'H', 'H'), // وقوع ۶-۷
            row('H', 'H', 'H', 'H')  // وقوع ۸-۱۰
        ),
        // شدت ۹-۱۰
        arrayOf(
            row('L', 'L', 'L', 'L'), // وقوع ۱
            row('L', 'L', 'M', 'H'), // وقوع ۲-۳
            row('M', 'H', 'H', 'H'), // وقوع ۴-۵
            row('H', 'H', 'H', 'H'), // وقوع ۶-۷
            row('H', 'H', 'H', 'H')  // وقوع ۸-۱۰
        )
    )

    private fun severityBand(s: Int): Int = when (clamp(s)) {
        2, 3 -> 1
        in 4..6 -> 2
        in 7..8 -> 3
        else -> if (clamp(s) >= 9) 4 else 0
    }

    private fun occurrenceBand(o: Int): Int = when (clamp(o)) {
        2, 3 -> 1
        4, 5 -> 2
        6, 7 -> 3
        else -> if (clamp(o) >= 8) 4 else 0
    }

    private fun detectionBand(d: Int): Int = when (clamp(d)) {
        in 2..4 -> 1
        5, 6 -> 2
        else -> if (clamp(d) >= 7) 3 else 0
    }

    /** اولویت اقدام رسمی AIAG-VDA برای ترکیب S×O×D */
    fun actionPriority(severity: Int, occurrence: Int, detection: Int): ActionPriority =
        AP[severityBand(severity)][occurrenceBand(occurrence)][detectionBand(detection)]

    /** RPN و AP ریسک باقیمانده؛ تا زمانی که هر سه امتیاز وارد نشده باشد null است */
    fun residualRpn(rs: Int, ro: Int, rd: Int): Int? =
        if (isValidRating(rs) && isValidRating(ro) && isValidRating(rd)) rpn(rs, ro, rd) else null

    fun residualActionPriority(rs: Int, ro: Int, rd: Int): ActionPriority? =
        if (isValidRating(rs) && isValidRating(ro) && isValidRating(rd)) actionPriority(rs, ro, rd) else null

    /**
     * تعیین اهمیت جنبه زیست‌محیطی (ISO 14001:2015 — بند ۶.۱.۲):
     * سازمان باید جنبه‌های زیست‌محیطی را با معیارهای مستند ارزیابی کند. معیار پیش‌فرض این سامانه:
     * شدت پیامد زیست‌محیطی بالا (S ≥ ۷) یا ترکیب شدت متوسط و بسامد بالا (S ≥ ۴ و O ≥ ۶).
     * ارزیاب می‌تواند نتیجه را به‌صورت دستی بازنویسی کند (`manual`).
     */
    fun isEnvironmentalSignificant(
        riskTypes: Collection<String>, severity: Int, occurrence: Int, manual: Boolean? = null
    ): Boolean {
        if (FmeaRiskType.ENVIRONMENT.name !in riskTypes) return false
        if (manual != null) return manual
        return severity >= 7 || (severity >= 4 && occurrence >= 6)
    }

    fun suggestedEnvironmentalSignificance(riskTypes: Collection<String>, severity: Int, occurrence: Int): Boolean =
        isEnvironmentalSignificant(riskTypes, severity, occurrence, null)

    /** توضیح خودکار معیارهای اهمیت زیست‌محیطی برای درج در کاربرگ */
    fun environmentalCriteriaText(riskTypes: Collection<String>, severity: Int, occurrence: Int, significant: Boolean): String {
        if (FmeaRiskType.ENVIRONMENT.name !in riskTypes) return ""
        if (!significant) return "اثر زیست‌محیطی قابل جبران و محدود؛ در محدوده کنترل‌های موجود"
        val reasons = buildList {
            if (severity >= 7) add("شدت پیامد زیست‌محیطی بالا (S=${severity})")
            if (occurrence >= 6 && severity >= 4) add("بسامد/گستره بالای رخداد (O=${occurrence})")
            if (isEmpty()) add("تصمیم تیم ارزیابی بر پایه قضاوت حرفه‌ای")
            add("نیاز به کنترل عملیاتی و پایش (ISO 14001)")
        }
        return reasons.joinToString("؛ ")
    }
}
