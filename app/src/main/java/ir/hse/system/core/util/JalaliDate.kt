package ir.hse.system.core.util

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * تبدیل تاریخ میلادی ↔ شمسی (الگوریتم استاندارد جلالی) و ابزار بازه‌های زمانی
 * هفته کاری از شنبه آغاز می‌شود.
 */
object JalaliDate {

    data class JDate(val year: Int, val month: Int, val day: Int) {
        val monthName: String get() = months[month - 1]
        override fun toString() = "${toFa(day)} $monthName ${toFa(year)}"
    }

    private val months = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    private const val DAY = 86_400_000L

    private fun calendar(millis: Long = System.currentTimeMillis()): Calendar =
        Calendar.getInstance(TimeZone.getDefault(), Locale.US).apply { timeInMillis = millis }

    /** تبدیل ارقام لاتین به فارسی */
    fun toFa(number: Long): String {
        val fa = "۰۱۲۳۴۵۶۷۸۹"
        val b = StringBuilder()
        for (ch in number.toString()) b.append(if (ch.isDigit()) fa[ch - '0'] else ch)
        return b.toString()
    }
    fun toFa(number: Int): String = toFa(number.toLong())

    /** تبدیل ارقام داخل متن به فارسی */
    fun toFa(text: String): String {
        val fa = "۰۱۲۳۴۵۶۷۸۹"
        val b = StringBuilder()
        for (ch in text) b.append(if (ch.isDigit()) fa[ch - '0'] else ch)
        return b.toString()
    }

    /** تبدیل متن حاوی ارقام فارسی/عربی به ارقام لاتین (برای ورودی کاربر) */
    fun normalizeDigits(text: String): String = buildString {
        for (ch in text) {
            append(
                when {
                    ch in '۰'..'۹' -> ('0' + (ch - '۰'))
                    ch in '٠'..'٩' -> ('0' + (ch - '٠'))
                    ch == '٫' -> '/'
                    else -> ch
                }
            )
        }
    }

    /** تبدیل timestamp میلادی به تاریخ شمسی */
    fun fromMillis(millis: Long): JDate {
        val cal = calendar(millis)
        return fromGregorian(
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /** نام روز هفته */
    fun weekDayName(millis: Long): String = when (calendar(millis).get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> "شنبه"
        Calendar.SUNDAY -> "یکشنبه"
        Calendar.MONDAY -> "دوشنبه"
        Calendar.TUESDAY -> "سه‌شنبه"
        Calendar.WEDNESDAY -> "چهارشنبه"
        Calendar.THURSDAY -> "پنج‌شنبه"
        else -> "جمعه"
    }

    /** تبدیل تاریخ میلادی به شمسی */
    fun fromGregorian(gy: Int, gm: Int, gd: Int): JDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var jy = if (gy <= 1600) 0 else 979
        val g = if (gy <= 1600) gy - 621 else gy - 1600
        val gLeap = if (gm > 2) g + 1 else g
        var days = 365 * g + (gLeap + 3) / 4 - (gLeap + 99) / 100 + (gLeap + 399) / 400 - 80 + gd + gdm[gm - 1]
        jy += 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + (if (days < 186) days % 31 else (days - 186) % 30)
        return JDate(jy, jm, jd)
    }

    /** تبدیل شمسی به میلادی: سال، ماه، روز میلادی */
    fun toGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        var gy = if (jy <= 979) 621 else 1600
        val j = if (jy <= 979) jy else jy - 979
        var days = 365 * j + (j / 33) * 8 + ((j % 33) + 3) / 4 + 78 + jd +
                (if (jm < 7) (jm - 1) * 31 else (jm - 7) * 30 + 186)
        gy += 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days--
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(
            0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    /** آیا سال شمسی کبیسه است */
    fun isLeap(jy: Int): Boolean = toGregorian(jy, 12, 30).let { (gy, gm, gd) ->
        val back = fromGregorian(gy, gm, gd)
        back.year == jy && back.month == 12 && back.day == 30
    }

    fun daysInMonth(jy: Int, jm: Int): Int = when {
        jm <= 6 -> 31
        jm <= 11 -> 30
        else -> if (isLeap(jy)) 30 else 29
    }

    /** تبدیل ورودی متنی شمسی (مثل ۱۴۰۵/۱۰/۰۴ یا 1405-10-4) به timestamp؛ در صورت نامعتبر بودن null */
    fun parseFa(text: String): Long? {
        val parts = normalizeDigits(text).trim().replace('-', '/').replace('.', '/').split('/')
        if (parts.size != 3) return null
        val jy = parts[0].trim().toIntOrNull() ?: return null
        val jm = parts[1].trim().toIntOrNull() ?: return null
        val jd = parts[2].trim().toIntOrNull() ?: return null
        if (jm !in 1..12 || jy !in 1300..1500) return null
        if (jd !in 1..daysInMonth(jy, jm)) return null
        val (gy, gm, gd) = toGregorian(jy, jm, jd)
        val cal = calendar()
        cal.clear()
        cal.set(gy, gm - 1, gd, 12, 0, 0)
        return cal.timeInMillis
    }

    // ---------- فرمت‌های نمایش ----------

    /** ۱۴۰۵/۱۰/۰۴ */
    fun numeric(millis: Long): String {
        if (millis <= 0) return "—"
        val j = fromMillis(millis)
        return "${toFa(j.year)}/${pad(j.month)}/${pad(j.day)}"
    }

    private fun pad(n: Int) = if (n < 10) toFa("0$n") else toFa(n)

    /** ۴ دی ۱۴۰۵ */
    fun short(millis: Long): String = if (millis <= 0) "—" else fromMillis(millis).toString()

    /** جمعه ۴ دی ۱۴۰۵ */
    fun full(millis: Long): String = if (millis <= 0) "—" else "${weekDayName(millis)} ${fromMillis(millis)}"

    /** ۴ دی ۱۴۰۵ - ۱۴:۳۰ */
    fun dateTime(millis: Long): String {
        if (millis <= 0) return "—"
        val cal = calendar(millis)
        val hm = String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        return "${short(millis)} - ${toFa(hm)}"
    }

    fun timeOnly(millis: Long): String {
        val cal = calendar(millis)
        return toFa(String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)))
    }

    /** «همین حالا»، «۲۰ دقیقه پیش»، «۵ ساعت پیش»، «۳ روز پیش» */
    fun relative(millis: Long): String {
        val min = (System.currentTimeMillis() - millis) / 60000
        return when {
            min < 1 -> "همین حالا"
            min < 60 -> "${toFa(min)} دقیقه پیش"
            min < 1440 -> "${toFa(min / 60)} ساعت پیش"
            min < 43200 -> "${toFa(min / 1440)} روز پیش"
            else -> short(millis)
        }
    }

    // ---------- بازه‌های زمانی گزارش‌گیری ----------

    data class Range(val from: Long, val to: Long) {
        val lengthDays: Long get() = ((to - from) / DAY).coerceAtLeast(1)
        /** بازه هم‌طول قبلی (برای مقایسه روند) */
        fun previous(): Range {
            val len = to - from
            return Range(from - len, from)
        }
    }

    private fun dayStart(millis: Long): Long {
        val cal = calendar(millis)
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun dayEnd(millis: Long): Long = dayStart(millis) + DAY - 1

    fun startOfDay(millis: Long = System.currentTimeMillis()): Long = dayStart(millis)

    /** آغاز هفته (شنبه) */
    fun startOfWeek(millis: Long = System.currentTimeMillis()): Long {
        val cal = calendar(dayStart(millis))
        val sinceSaturday = cal.get(Calendar.DAY_OF_WEEK) % 7
        return dayStart(millis) - sinceSaturday * DAY
    }

    /** آغاز ماه شمسی */
    fun startOfMonth(millis: Long = System.currentTimeMillis()): Long {
        val j = fromMillis(millis)
        val (gy, gm, gd) = toGregorian(j.year, j.month, 1)
        val cal = calendar(); cal.clear(); cal.set(gy, gm - 1, gd, 0, 0, 0)
        return cal.timeInMillis
    }

    /** آغاز سال شمسی */
    fun startOfYear(millis: Long = System.currentTimeMillis()): Long {
        val j = fromMillis(millis)
        val (gy, gm, gd) = toGregorian(j.year, 1, 1)
        val cal = calendar(); cal.clear(); cal.set(gy, gm - 1, gd, 0, 0, 0)
        return cal.timeInMillis
    }

    fun rangeToday(now: Long = System.currentTimeMillis()) = Range(dayStart(now), dayEnd(now))

    fun rangeThisWeek(now: Long = System.currentTimeMillis()) = Range(startOfWeek(now), dayEnd(now))

    fun rangeThisMonth(now: Long = System.currentTimeMillis()) = Range(startOfMonth(now), dayEnd(now))

    fun rangeThisYear(now: Long = System.currentTimeMillis()) = Range(startOfYear(now), dayEnd(now))

    fun rangeLastDays(days: Int, now: Long = System.currentTimeMillis()) =
        Range(dayStart(now) - (days - 1) * DAY, dayEnd(now))
}
