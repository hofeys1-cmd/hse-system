package ir.hse.system.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JalaliDateTest {

    @Test fun `converts known Gregorian dates to Jalali`() {
        assertEquals(JalaliDate.JDate(1403, 1, 1), JalaliDate.fromGregorian(2024, 3, 20))
        assertEquals(JalaliDate.JDate(1404, 1, 1), JalaliDate.fromGregorian(2025, 3, 21))
        assertEquals(JalaliDate.JDate(1405, 1, 1), JalaliDate.fromGregorian(2026, 3, 21))
    }

    @Test fun `converts Jalali back to Gregorian`() {
        assertEquals(Triple(2024, 3, 20), JalaliDate.toGregorian(1403, 1, 1))
        assertEquals(Triple(2025, 3, 21), JalaliDate.toGregorian(1404, 1, 1))
        assertEquals(Triple(2026, 3, 21), JalaliDate.toGregorian(1405, 1, 1))
    }

    @Test fun `round trips Jalali dates through Gregorian`() {
        val dates = listOf(
            1403 to 12 to 30,
            1404 to 6 to 31,
            1404 to 7 to 1,
            1405 to 10 to 4,
            1405 to 12 to 29,
            1400 to 2 to 15
        )
        for ((ym, d) in dates) {
            val (jy, jm) = ym
            val (gy, gm, gd) = JalaliDate.toGregorian(jy, jm, d)
            assertEquals(JalaliDate.JDate(jy, jm, d), JalaliDate.fromGregorian(gy, gm, gd))
        }
    }

    @Test fun `leap year and month lengths`() {
        assertTrue(JalaliDate.isLeap(1403))
        assertEquals(30, JalaliDate.daysInMonth(1403, 12))
        assertEquals(29, JalaliDate.daysInMonth(1404, 12))
        assertEquals(31, JalaliDate.daysInMonth(1405, 6))
        assertEquals(30, JalaliDate.daysInMonth(1405, 7))
    }

    @Test fun `parseFa accepts Persian and Latin digits`() {
        val a = JalaliDate.parseFa("۱۴۰۵/۱۰/۰۴")
        val b = JalaliDate.parseFa("1405-10-4")
        assertNotNull(a)
        assertNotNull(b)
        assertEquals(JalaliDate.JDate(1405, 10, 4), JalaliDate.fromMillis(a!!))
        assertEquals(JalaliDate.JDate(1405, 10, 4), JalaliDate.fromMillis(b!!))
        assertEquals(JalaliDate.numeric(a), "۱۴۰۵/۱۰/۰۴")
        val leapDay = JalaliDate.parseFa("1403/12/30")
        assertNotNull(leapDay)
        assertEquals(JalaliDate.JDate(1403, 12, 30), JalaliDate.fromMillis(leapDay!!))
    }

    @Test fun `parseFa rejects invalid dates`() {
        assertNull(JalaliDate.parseFa("1405/13/01"))
        assertNull(JalaliDate.parseFa("1405/12/30"))
        assertNull(JalaliDate.parseFa("نامعتبر"))
        assertNull(JalaliDate.parseFa("1405/10"))
    }

    @Test fun `formats Persian numbers and short date`() {
        assertEquals("۱۴۰۵", JalaliDate.toFa(1405))
        val ts = JalaliDate.parseFa("1405/10/04")!!
        assertEquals("۴ دی ۱۴۰۵", JalaliDate.short(ts))
        assertEquals("—", JalaliDate.short(0))
    }

    @Test fun `week starts on Saturday`() {
        val now = JalaliDate.parseFa("1405/10/04")!!
        val week = JalaliDate.rangeThisWeek(now)
        assertEquals("شنبه", JalaliDate.weekDayName(week.from))
        assertEquals(JalaliDate.dayEnd(now), week.to)
        assertTrue(week.from <= now && now <= week.to)
    }

    @Test fun `today range covers now`() {
        val now = JalaliDate.parseFa("1405/10/04")!!
        val today = JalaliDate.rangeToday(now)
        assertTrue(today.from <= now && now <= today.to)
        val month = JalaliDate.rangeThisMonth(now)
        assertEquals(10, JalaliDate.fromMillis(month.from).month)
        assertEquals(10, JalaliDate.fromMillis(month.to).month)
    }
}
