package ir.hse.system.core.insurance

import ir.hse.system.core.data.db.InsurancePolicyEntity
import ir.hse.system.core.data.model.InsuranceOwnerType
import ir.hse.system.core.data.model.InsurancePolicyType
import ir.hse.system.core.util.JalaliDate
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** ورودی مشترک فرم ثبت و ویرایش بیمه‌نامه */
data class InsurancePolicyInput(
    val ownerType: InsuranceOwnerType = InsuranceOwnerType.CONTRACTOR,
    val companyName: String = "",
    val policyNumber: String = "",
    val insurerName: String = "",
    val policyType: InsurancePolicyType = InsurancePolicyType.LIABILITY,
    val subject: String = "",
    val coverageAmount: String = "",
    val premiumAmount: String = "",
    val startDate: Long = 0,
    val expiryDate: Long = 0,
    val contactPerson: String = "",
    val contactPhone: String = "",
    val notes: String = ""
)

/**
 * قواعد محاسبه وضعیت و هشدارهای انقضای بیمه‌نامه
 * مبنای محاسبه، اختلاف روزهای تقویمی محلی است (نه ۲۴ ساعت)، تا هشدار «روز انقضا» در همان روز تقویمی صادر شود.
 */
object InsuranceRules {
    const val REMINDER_DAYS = 7
    const val DEFAULT_COMPLEX_NAME = "مجتمع فولاد بافق"

    enum class Stage { D7, EXPIRY, OVERDUE }

    enum class Status(val fa: String) {
        ACTIVE("فعال"),
        EXPIRING_SOON("در آستانه انقضا"),
        EXPIRES_TODAY("انقضای امروز"),
        EXPIRED("منقضی شده");
        companion object {
            fun from(name: String?): Status = entries.firstOrNull { it.name == name } ?: ACTIVE
        }
    }

    /** تعداد روزهای تقویمی مانده تا انقضا؛ صفر یعنی همان روز، منفی یعنی گذشته است */
    fun daysUntil(expiryDate: Long, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Int =
        if (expiryDate <= 0) Int.MIN_VALUE else (epochDay(expiryDate, tz) - epochDay(now, tz)).toInt()

    private fun epochDay(millis: Long, tz: TimeZone): Long {
        val cal = Calendar.getInstance(tz, Locale.US).apply { timeInMillis = millis }
        val y = cal.get(Calendar.YEAR).toLong()
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH).toLong()
        val yy = if (m <= 2) y - 1 else y
        val era = (if (yy >= 0) yy else yy - 399) / 400
        val yoe = yy - era * 400
        val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun statusFor(daysLeft: Int): Status = when {
        daysLeft < 0 -> Status.EXPIRED
        daysLeft == 0 -> Status.EXPIRES_TODAY
        daysLeft <= REMINDER_DAYS -> Status.EXPIRING_SOON
        else -> Status.ACTIVE
    }

    fun status(policy: InsurancePolicyEntity, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Status =
        statusFor(daysUntil(policy.expiryDate, now, tz))

    fun statusPhrase(daysLeft: Int): String = when {
        daysLeft < 0 -> "منقضی شده؛ ${fa(-daysLeft)} روز از پایان اعتبار گذشته و تمدید نشده است"
        daysLeft == 0 -> "امروز منقضی می‌شود و هنوز تمدید نشده است"
        daysLeft <= REMINDER_DAYS -> "${fa(daysLeft)} روز تا پایان اعتبار باقی مانده است"
        else -> "فعال است؛ ${fa(daysLeft)} روز تا پایان اعتبار باقی مانده است"
    }

    /**
     * مراحل هشدار سررسید که باید در این بررسی ارسال شوند:
     * ۷ روز پیش از انقضا، روز انقضا و ۷ روز پس از انقضا (در صورت تمدیدنشدن).
     * اگر بررسی در روز دقیق انجام نشود، در بازه بعدی جبران می‌شود و هر مرحله برای هر
     * (بیمه‌نامه، تاریخ انقضا) فقط یک بار صادر می‌گردد. با تمدید، تاریخ انقضا عوض شده و دوره جدید از نو آغاز می‌شود.
     */
    fun dueStages(daysLeft: Int, sent: Set<Stage>): List<Stage> = buildList {
        when {
            daysLeft > REMINDER_DAYS -> Unit
            daysLeft in 1..REMINDER_DAYS -> if (Stage.D7 !in sent) add(Stage.D7)
            daysLeft in -6..0 -> if (Stage.EXPIRY !in sent) add(Stage.EXPIRY)
            daysLeft <= -7 -> if (Stage.OVERDUE !in sent) add(Stage.OVERDUE)
        }
    }

    fun alertKey(policyId: String, expiryDate: Long, stage: Stage): String = "$policyId|$expiryDate|${stage.name}"

    fun alertTitle(stage: Stage): String = when (stage) {
        Stage.D7 -> "هشدار: بیمه‌نامه نزدیک به انقضا"
        Stage.EXPIRY -> "بیمه‌نامه منقضی شد"
        Stage.OVERDUE -> "بیمه‌نامه منقضی و تمدیدنشده"
    }

    fun alertBody(policy: InsurancePolicyEntity, stage: Stage, daysLeft: Int): String {
        val name = listOf(policy.companyName, policy.policyNumber).filter { it.isNotBlank() }.joinToString(" — ")
        val expiry = JalaliDate.short(policy.expiryDate)
        return when (stage) {
            Stage.D7 -> if (daysLeft == REMINDER_DAYS)
                "بیمه‌نامه «$name» تا ۷ روز دیگر ($expiry) منقضی می‌شود. لطفاً برای تمدید آن اقدام کنید."
            else
                "بیمه‌نامه «$name» تا ${fa(daysLeft)} روز دیگر ($expiry) منقضی می‌شود. لطفاً برای تمدید آن اقدام کنید."
            Stage.EXPIRY -> if (daysLeft >= 0)
                "بیمه‌نامه «$name» امروز ($expiry) به پایان اعتبار خود رسید. در صورت عدم تمدید، نسبت به توقف فعالیت مرتبط اقدام کنید."
            else
                "بیمه‌نامه «$name» در تاریخ $expiry منقضی شده است. لطفاً نسبت به تمدید آن اقدام کنید."
            Stage.OVERDUE -> {
                val span = if (daysLeft == -REMINDER_DAYS) "یک هفته" else "بیش از یک هفته"
                "بیمه‌نامه «$name» $span از پایان اعتبار خود ($expiry) گذشته و هنوز تمدید نشده است. لطفاً فوراً نسبت به تمدید آن اقدام کنید."
            }
        }
    }

    private fun fa(n: Int) = JalaliDate.toFa(n)
}
