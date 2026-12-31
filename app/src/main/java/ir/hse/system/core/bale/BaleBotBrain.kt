package ir.hse.system.core.bale

import ir.hse.system.core.data.db.InsurancePolicyEntity
import ir.hse.system.core.data.model.InsuranceOwnerType
import ir.hse.system.core.data.model.InsurancePolicyType
import ir.hse.system.core.insurance.InsuranceRules
import ir.hse.system.core.util.JalaliDate
import java.util.TimeZone

enum class BaleIntent(val fa: String) {
    INSURANCE_INFO("اطلاعات بیمه‌نامه"),
    INSURANCE_STATUS("وضعیت بیمه")
}

data class BaleTrigger(
    val intent: BaleIntent,
    val companyQuery: String,
    val isComplex: Boolean
)

/**
 * مغز ربات بله: تشخیص پیام‌های خطاب به «همیار بیمه» و ساخت پاسخ از داده‌های واقعی ثبت‌شده.
 * هر پیامی که شامل عبارت «همیار بیمه» یا «همیار وضعیت بیمه» نباشد، نادیده گرفته می‌شود (پاسخ null).
 */
object BaleBotBrain {
    const val STATUS_TRIGGER = "همیار وضعیت بیمه"
    const val INFO_TRIGGER = "همیار بیمه"
    const val COMPLEX_HINT = "مجتمع فولاد بافق"

    private val mentionRegex = Regex("@[A-Za-z0-9_]+")
    private val punctuation = Regex("[\\p{Punct}؟،؛«»…–—]+")
    private val spaces = Regex("\\s+")

    private val leadingFillers = listOf(
        "وضعیت بیمه", "بیمه نامه", "لطفا", "لطفاً", "سلام", "وضعیت", "بیمه", "نامه",
        "شرکت محترم", "شرکت", "مجتمع", "پیمانکار", "کارخانه", "کارگاه", "واحد", "محترم", "و"
    )
    private val trailingFillers = listOf(
        "چه وضعیتی دارد", "چه خبر", "چطور است", "بیمه نامه", "وضعیت",
        "چیه", "چیست", "چطوره", "چطور", "بفرست", "دارد", "داره",
        "است", "هست", "را", "رو", "بگو", "بده", "بیمه", "نامه"
    )

    /** یکسان‌سازی حروف فارسی/عربی، اعداد و فاصله‌ها برای تطبیق مطمئن */
    fun normalize(input: String): String {
        val cleanedInput = mentionRegex.replace(input, " ")
        val sb = StringBuilder(cleanedInput.length)
        for (raw in cleanedInput) {
            when (raw) {
                'ي', 'ى', 'ئ' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ؤ' -> sb.append('و')
                'ة' -> sb.append('ه')
                '\u200C', '\u200D', '\u200E', '\u200F', '\uFEFF', '\u00A0' -> sb.append(' ')
                // کشیدگی (تطویل) و اعراب حذف می‌شوند تا «عَلِيّ» با «علی» یکسان تطبیق یابد
                '\u0640', '\u0670' -> Unit
                in '۰'..'۹' -> sb.append('0' + (raw - '۰'))
                in '٠'..'٩' -> sb.append('0' + (raw - '٠'))
                else -> if (raw !in '\u064B'..'\u065F') sb.append(raw)
            }
        }
        return sb.toString().replace(punctuation, " ").replace(spaces, " ").trim()
    }

    /** اگر پیام حاوی عبارت خطاب به همیار بیمه باشد، قصد و نام شرکت درخواستی را برمی‌گرداند */
    fun detectTrigger(rawText: String): BaleTrigger? {
        val text = normalize(rawText)
        if (text.isEmpty()) return null
        val statusIndex = text.indexOf(STATUS_TRIGGER)
        val infoIndex = text.indexOf(INFO_TRIGGER)
        if (statusIndex < 0 && infoIndex < 0) return null
        val useStatus = statusIndex >= 0 && (infoIndex < 0 || statusIndex <= infoIndex)
        val phrase = if (useStatus) STATUS_TRIGGER else INFO_TRIGGER
        val triggerStart = if (useStatus) statusIndex else infoIndex
        val remainder = text.substring(triggerStart + phrase.length).trim()
        val query = cleanCompanyQuery(remainder)
        val isComplex = remainder.contains("مجتمع") || remainder.contains("فولاد بافق") ||
            query == "بافق" || query == "فولاد بافق"
        return BaleTrigger(
            intent = if (useStatus) BaleIntent.INSURANCE_STATUS else BaleIntent.INSURANCE_INFO,
            companyQuery = query,
            isComplex = isComplex
        )
    }

    private fun cleanCompanyQuery(input: String): String {
        var tokens = input.split(' ').filter { it.isNotBlank() }
        var changed = true
        while (changed && tokens.isNotEmpty()) {
            changed = false
            val head = tokens.joinToString(" ")
            for (w in leadingFillers) {
                if (head == w || head.startsWith("$w ")) {
                    tokens = tokens.drop(w.split(' ').size)
                    changed = true
                    break
                }
            }
        }
        changed = true
        while (changed && tokens.isNotEmpty()) {
            changed = false
            val tail = tokens.joinToString(" ")
            for (w in trailingFillers) {
                if (tail == w || tail.endsWith(" $w")) {
                    tokens = tokens.dropLast(w.split(' ').size)
                    changed = true
                    break
                }
            }
        }
        return tokens.joinToString(" ")
    }

    fun findPolicies(trigger: BaleTrigger, policies: List<InsurancePolicyEntity>): List<InsurancePolicyEntity> {
        val q = normalize(trigger.companyQuery)
        return policies.filter { p ->
            val owner = InsuranceOwnerType.from(p.ownerType)
            when {
                trigger.isComplex && owner == InsuranceOwnerType.COMPLEX &&
                    (q.isBlank() || q == "بافق" || q == "فولاد بافق") -> true
                q.isBlank() -> false
                else -> {
                    val company = normalize(p.companyName)
                    val number = normalize(p.policyNumber).replace(" ", "")
                    val companyMatch = company.length >= 2 && q.length >= 2 &&
                        (company.contains(q) || q.contains(company))
                    val numberMatch = number.isNotBlank() && number == q.replace(" ", "")
                    companyMatch || numberMatch
                }
            }
        }
    }

    /** پاسخ کامل به یک پیام؛ اگر پیام خطاب به ربات نباشد null (هیچ واکنشی) */
    fun answer(
        rawText: String,
        policies: List<InsurancePolicyEntity>,
        now: Long = System.currentTimeMillis(),
        tz: TimeZone = TimeZone.getDefault()
    ): String? {
        val trigger = detectTrigger(rawText) ?: return null
        return replyFor(trigger, policies, now, tz)
    }

    fun replyFor(
        trigger: BaleTrigger,
        policies: List<InsurancePolicyEntity>,
        now: Long = System.currentTimeMillis(),
        tz: TimeZone = TimeZone.getDefault()
    ): String {
        if (trigger.companyQuery.isBlank() && !trigger.isComplex) {
            return "برای پرسش از همیار بیمه، نام شرکت را بعد از عبارت «همیار بیمه» یا «همیار وضعیت بیمه» بنویسید.\n" +
                "مثال: «همیار وضعیت بیمه شرکت آریا سازه» یا «همیار بیمه مجتمع»."
        }
        val matches = findPolicies(trigger, policies).sortedWith(
            compareBy({ urgencyRank(it, now, tz) }, { it.expiryDate }, { it.policyNumber })
        )
        if (matches.isEmpty()) {
            val label = trigger.companyQuery.ifBlank { COMPLEX_HINT }
            return "بیمه‌نامه‌ای برای «$label» در سامانه ثبت نشده است. نام شرکت را دقیق‌تر بنویسید یا ابتدا بیمه‌نامه را در برنامه ثبت کنید."
        }
        val limit = if (trigger.intent == BaleIntent.INSURANCE_STATUS) 10 else 5
        val shown = matches.take(limit)
        val title = shown.first().companyName.ifBlank { trigger.companyQuery.ifBlank { COMPLEX_HINT } }
        val header = when (trigger.intent) {
            BaleIntent.INSURANCE_STATUS -> buildString {
                val days = matches.map { InsuranceRules.daysUntil(it.expiryDate, now, tz) }
                val active = days.count { it > InsuranceRules.REMINDER_DAYS }
                val soon = days.count { it in 0..InsuranceRules.REMINDER_DAYS }
                val expired = days.count { it < 0 }
                appendLine("وضعیت بیمه «$title» — ${fa(matches.size)} بیمه‌نامه ثبت‌شده:")
                append("معتبر: ${fa(active)} | در آستانه انقضا (تا ۷ روز): ${fa(soon)} | منقضی‌شده: ${fa(expired)}")
            }
            BaleIntent.INSURANCE_INFO ->
                "بیمه‌نامه‌های «$title» (${fa(matches.size)} مورد):"
        }
        val body = shown.joinToString("\n") { policy ->
            val days = InsuranceRules.daysUntil(policy.expiryDate, now, tz)
            if (trigger.intent == BaleIntent.INSURANCE_STATUS) statusLine(policy, days)
            else detailBlock(policy, days)
        }
        val more = if (matches.size > shown.size) "\n… و ${fa(matches.size - shown.size)} بیمه‌نامه دیگر" else ""
        return "$header\n$body$more"
    }

    private fun statusLine(p: InsurancePolicyEntity, daysLeft: Int): String {
        val number = p.policyNumber.ifBlank { "بدون شماره" }
        val shortStatus = when {
            daysLeft < 0 -> "منقضی شده — ${fa(-daysLeft)} روز گذشته"
            daysLeft == 0 -> "امروز منقضی می‌شود"
            daysLeft <= InsuranceRules.REMINDER_DAYS -> "${fa(daysLeft)} روز تا انقضا"
            else -> "فعال — ${fa(daysLeft)} روز تا انقضا"
        }
        return "• «${p.companyName}» — بیمه‌نامه $number | ${InsurancePolicyType.from(p.policyType).fa}\n" +
            "  انقضا: ${JalaliDate.short(p.expiryDate)} — $shortStatus"
    }

    private fun detailBlock(p: InsurancePolicyEntity, daysLeft: Int): String = buildString {
        val number = p.policyNumber.ifBlank { "بدون شماره" }
        appendLine("• «${p.companyName}» — بیمه‌نامه $number")
        appendLine("  نوع: ${InsurancePolicyType.from(p.policyType).fa} | مالک: ${InsuranceOwnerType.from(p.ownerType).fa}")
        appendLine("  بیمه‌گر: ${p.insurerName.ifBlank { "ثبت نشده" }}")
        val start = if (p.startDate > 0) JalaliDate.short(p.startDate) else "ثبت نشده"
        appendLine("  شروع اعتبار: $start | انقضا: ${JalaliDate.short(p.expiryDate)}")
        appendLine("  وضعیت: ${InsuranceRules.statusPhrase(daysLeft)}")
        if (p.subject.isNotBlank()) appendLine("  موضوع: ${p.subject}")
        val amounts = buildList {
            if (p.coverageAmount.isNotBlank()) add("مبلغ پوشش: ${p.coverageAmount}")
            if (p.premiumAmount.isNotBlank()) add("حق بیمه: ${p.premiumAmount}")
        }
        if (amounts.isNotEmpty()) appendLine("  ${amounts.joinToString(" | ")}")
        if (p.renewalCount > 0) {
            val last = if (p.lastRenewedAt > 0) " (آخرین تمدید: ${JalaliDate.short(p.lastRenewedAt)})" else ""
            append("  تمدید: ${fa(p.renewalCount)} بار$last")
        }
        if (p.contactPerson.isNotBlank() || p.contactPhone.isNotBlank()) {
            if (isNotEmpty() && !endsWith("\n")) appendLine()
            append("  رابط: ${p.contactPerson.ifBlank { "ثبت نشده" }} — ${p.contactPhone.ifBlank { "ثبت نشده" }}")
        }
        trimEnd()
    }

    private fun urgencyRank(p: InsurancePolicyEntity, now: Long, tz: TimeZone): Int =
        when (InsuranceRules.statusFor(InsuranceRules.daysUntil(p.expiryDate, now, tz))) {
            InsuranceRules.Status.EXPIRES_TODAY -> 0
            InsuranceRules.Status.EXPIRING_SOON -> 1
            InsuranceRules.Status.EXPIRED -> 2
            InsuranceRules.Status.ACTIVE -> 3
        }

    private fun fa(n: Int): String = JalaliDate.toFa(n)
}
