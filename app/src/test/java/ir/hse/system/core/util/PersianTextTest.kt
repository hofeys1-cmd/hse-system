package ir.hse.system.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class PersianTextTest {

    @Test fun `normalizes arabic yeh kaf and digits`() {
        assertEquals("بیماری کودک ۱۲۳", PersianText.normalize("بيماري كودك 123"))
        assertEquals("سلام دنیا", PersianText.normalize("سلام دنيـا"))
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianText.normalize("١٢٣٤٥٦٧٨٩٠"))
    }

    @Test fun `digits converts only latin digits`() {
        assertEquals("نسخه ۱.۲.۰ (۳)", PersianText.digits("نسخه 1.2.0 (3)"))
        assertEquals("۱۴۰۵/۱۰/۰۴", PersianText.digits("1405/10/04"))
        assertEquals("abc ۱۲", PersianText.digits("abc 12"))
    }

    @Test fun `fa converts integer`() {
        assertEquals("۰", PersianText.fa(0))
        assertEquals("۱۴۰۵", PersianText.fa(1405))
    }
}
