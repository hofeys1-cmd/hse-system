package ir.hse.system.core.bale

import ir.hse.system.core.data.db.InsurancePolicyEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class BaleBotBrainTest {

    private val tz = TimeZone.getTimeZone("UTC")

    private fun day(offset: Int): Long =
        Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.JUNE, 15, 12, 0, 0)
            add(Calendar.DAY_OF_MONTH, offset)
        }.timeInMillis

    private val now = day(0)

    private fun policy(
        id: String,
        company: String,
        ownerType: String,
        expiryOffsetDays: Int,
        number: String,
        type: String = "LIABILITY",
        insurer: String = "بیمه ایران",
        renewalCount: Int = 0
    ) = InsurancePolicyEntity(
        id = id,
        ownerType = ownerType,
        companyName = company,
        policyNumber = number,
        insurerName = insurer,
        policyType = type,
        subject = "پوشش حوادث کارگاهی",
        coverageAmount = "۱۰۰ میلیارد ریال",
        premiumAmount = "۵ میلیارد ریال",
        expiryDate = day(expiryOffsetDays),
        renewalCount = renewalCount,
        createdAt = 0, updatedAt = 0
    )

    private val policies = listOf(
        policy("p1", "شرکت آریا سازه", "CONTRACTOR", 30, "POL-101"),
        policy("p2", "شرکت آریا سازه", "CONTRACTOR", 5, "POL-102", type = "FIRE"),
        policy("p3", "شرکت پارس صنعت", "CONTRACTOR", -3, "POL-201", insurer = "بیمه آسیا", renewalCount = 1),
        policy("p4", "مجتمع فولاد بافق", "COMPLEX", 7, "MISCO-01", type = "EMPLOYER_LIABILITY"),
        policy("p5", "شرکت فولاد آریا", "CONTRACTOR", 60, "POL-301")
    )

    @Test fun `messages without trigger phrase are ignored completely`() {
        assertNull(BaleBotBrain.answer("سلام به همه اعضا", policies, now, tz))
        assertNull(BaleBotBrain.answer("وضعیت بیمه شرکت آریا سازه چطوره؟", policies, now, tz))
        assertNull(BaleBotBrain.answer("شرکت آریا سازه بیمه‌نامه ندارد", policies, now, tz))
        assertNull(BaleBotBrain.answer("همیار ایمنی شرکت آریا", policies, now, tz))
        assertNull(BaleBotBrain.answer("", policies, now, tz))
        assertNull(BaleBotBrain.answer("   ", policies, now, tz))
        assertNull(BaleBotBrain.detectTrigger("بیمه نامه مجتمع را بفرست"))
    }

    @Test fun `both trigger phrases are recognized with intent and company query`() {
        val status = BaleBotBrain.detectTrigger("همیار وضعیت بیمه شرکت آریا سازه")
        assertNotNull(status)
        assertEquals(BaleIntent.INSURANCE_STATUS, status!!.intent)
        assertEquals("اریا سازه", status.companyQuery)
        assertFalse(status.isComplex)

        val info = BaleBotBrain.detectTrigger("همیار بیمه شرکت آریا سازه")
        assertNotNull(info)
        assertEquals(BaleIntent.INSURANCE_INFO, info!!.intent)
        assertEquals("اریا سازه", info.companyQuery)

        val complex = BaleBotBrain.detectTrigger("همیار بیمه مجتمع")
        assertNotNull(complex)
        assertTrue(complex!!.isComplex)
        assertEquals("", complex.companyQuery)

        val complexFull = BaleBotBrain.detectTrigger("همیار وضعیت بیمه مجتمع فولاد بافق")
        assertNotNull(complexFull)
        assertTrue(complexFull!!.isComplex)
    }

    @Test fun `arabic letters digits zwnj punctuation and mentions are normalized`() {
        val arabic = BaleBotBrain.detectTrigger("هميار وضعيت بيمه شركت آريا سازه")
        assertNotNull(arabic)
        assertEquals(BaleIntent.INSURANCE_STATUS, arabic!!.intent)
        assertEquals("اریا سازه", arabic.companyQuery)

        assertEquals("علی شرکت اریا 123", BaleBotBrain.normalize("  عَلِيّ   شركت\u200C آريا ۱۲۳  "))

        val withMention = BaleBotBrain.detectTrigger("@misco_insurance_bot همیار وضعیت بیمه شرکت آریا سازه چطوره؟")
        assertNotNull(withMention)
        assertEquals("اریا سازه", withMention!!.companyQuery)

        val attached = BaleBotBrain.detectTrigger("همیار بیمه‌نامه شرکت آریا سازه")
        assertNotNull(attached)
        assertEquals("اریا سازه", attached!!.companyQuery)

        // «فولاد» در نام یک پیمانکار نباید آن را مجتمع فرض کند
        val contractor = BaleBotBrain.detectTrigger("همیار بیمه شرکت فولاد آریا")
        assertNotNull(contractor)
        assertEquals("فولاد اریا", contractor!!.companyQuery)
        assertFalse(contractor.isComplex)
    }

    @Test fun `empty company query without complex asks for company name`() {
        val reply = BaleBotBrain.answer("همیار بیمه", policies, now, tz)
        assertNotNull(reply)
        assertTrue(reply!!.contains("نام شرکت"))
        assertFalse(reply.contains("POL-"))
    }

    @Test fun `status query reports real counts and only matching company policies`() {
        val reply = BaleBotBrain.answer("همیار وضعیت بیمه شرکت آریا سازه", policies, now, tz)!!
        assertTrue(reply.contains("شرکت آریا سازه"))
        assertTrue(reply.contains("معتبر: ۱"))
        assertTrue(reply.contains("در آستانه انقضا (تا ۷ روز): ۱"))
        assertTrue(reply.contains("منقضی‌شده: ۰"))
        assertTrue(reply.contains("POL-101"))
        assertTrue(reply.contains("POL-102"))
        assertTrue(reply.contains("۵ روز تا انقضا"))
        assertFalse(reply.contains("POL-201"))
        assertFalse(reply.contains("MISCO-01"))
        assertFalse(reply.contains("POL-301"))
        // اولویت نمایش با بیمه‌نامه نزدیک انقضا است
        assertTrue(reply.indexOf("POL-102") < reply.indexOf("POL-101"))
    }

    @Test fun `info query returns full details for a single company including overdue`() {
        val reply = BaleBotBrain.answer("همیار بیمه شرکت پارس صنعت", policies, now, tz)!!
        assertTrue(reply.contains("POL-201"))
        assertTrue(reply.contains("بیمه آسیا"))
        assertTrue(reply.contains("منقضی شده"))
        assertTrue(reply.contains("۳ روز"))
        assertTrue(reply.contains("تمدید: ۱ بار"))
        assertTrue(reply.contains("مسئولیت مدنی"))
        assertFalse(reply.contains("POL-101"))
    }

    @Test fun `complex query matches complex policies and partial company name works`() {
        val complex = BaleBotBrain.answer("همیار وضعیت بیمه مجتمع", policies, now, tz)!!
        assertTrue(complex.contains("مجتمع فولاد بافق"))
        assertTrue(complex.contains("MISCO-01"))
        assertTrue(complex.contains("۷ روز تا انقضا"))
        assertFalse(complex.contains("POL-101"))

        val partial = BaleBotBrain.answer("همیار بیمه آریا", policies, now, tz)!!
        // هر دو شرکت دارای واژه «آریا» با داده واقعی نمایش داده می‌شوند
        assertTrue(partial.contains("POL-101") || partial.contains("POL-102"))
    }

    @Test fun `unknown company gets an honest no-data reply without fabricated policies`() {
        val reply = BaleBotBrain.answer("همیار بیمه شرکت ناموجود", policies, now, tz)!!
        assertTrue(reply.contains("ثبت نشده است"))
        assertTrue(reply.contains("ناموجود"))
        assertFalse(reply.contains("POL-"))
        assertFalse(reply.contains("MISCO-01"))
    }

    @Test fun `token format validation`() {
        assertTrue(isPlausibleBaleToken("123456789:abcdIuZmK5qNEm2A1BhUaAg7MPJv1O9KCcBQB2ro"))
        assertFalse(isPlausibleBaleToken(""))
        assertFalse(isPlausibleBaleToken("abc"))
        assertFalse(isPlausibleBaleToken("123:short"))
        assertFalse(isPlausibleBaleToken("123456789:has space inside"))
    }
}
