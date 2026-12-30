package ir.hse.system.core.util

/**
 * یکسان‌سازی نویسه‌های فارسی بر پایه قواعد نگارش (Aricept094/negaresh):
 * حذف «ك» و «ي» عربی، حذف کشیده، و یک‌دست‌سازی ارقام به فارسی.
 */
object PersianText {
    private val FA_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

    fun normalize(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                'ي', 'ى' -> append('ی')
                'ك' -> append('ک')
                'ـ' -> Unit
                '٠' -> append('۰'); '١' -> append('۱'); '٢' -> append('۲'); '٣' -> append('۳'); '٤' -> append('۴')
                '٥' -> append('۵'); '٦' -> append('۶'); '٧' -> append('۷'); '٨' -> append('۸'); '٩' -> append('۹')
                in '0'..'9' -> append(FA_DIGITS[ch - '0'])
                else -> append(ch)
            }
        }
    }

    fun digits(input: String): String = buildString(input.length) {
        for (ch in input) append(if (ch in '0'..'9') FA_DIGITS[ch - '0'] else ch)
    }

    fun fa(n: Int): String = digits(n.toString())
}
