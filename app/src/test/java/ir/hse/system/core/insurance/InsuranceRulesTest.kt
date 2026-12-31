package ir.hse.system.core.insurance

import ir.hse.system.core.data.db.InsurancePolicyEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class InsuranceRulesTest {

    private val tz = TimeZone.getTimeZone("UTC")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(tz).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    private fun policy(
        expiry: Long,
        id: String = "p1",
        company: String = "شرکت آریا سازه",
        number: String = "POL-1404-17"
    ) = InsurancePolicyEntity(
        id = id, companyName = company, policyNumber = number,
        insurerName = "بیمه ایران", expiryDate = expiry, createdAt = 0, updatedAt = 0
    )

    @Test fun `daysUntil uses calendar days not 24 hour windows`() {
        val expiryDay = at(2026, 1, 10)
        assertEquals(0, InsuranceRules.daysUntil(expiryDay, at(2026, 1, 10, 1), tz))
        assertEquals(7, InsuranceRules.daysUntil(expiryDay, at(2026, 1, 3, 23), tz))
        // عبور از مرز ماه و سال میلادی
        assertEquals(7, InsuranceRules.daysUntil(at(2026, 1, 4), at(2025, 12, 28, 22), tz))
        assertEquals(-7, InsuranceRules.daysUntil(at(2025, 12, 25), at(2026, 1, 1), tz))
    }

    @Test fun `status thresholds match reminder window`() {
        assertEquals(InsuranceRules.Status.ACTIVE, InsuranceRules.statusFor(8))
        assertEquals(InsuranceRules.Status.EXPIRING_SOON, InsuranceRules.statusFor(7))
        assertEquals(InsuranceRules.Status.EXPIRING_SOON, InsuranceRules.statusFor(1))
        assertEquals(InsuranceRules.Status.EXPIRES_TODAY, InsuranceRules.statusFor(0))
        assertEquals(InsuranceRules.Status.EXPIRED, InsuranceRules.statusFor(-1))
    }

    @Test fun `due stages are emitted once at seven days before expiry day and seven days after`() {
        assertTrue(InsuranceRules.dueStages(8, emptySet()).isEmpty())
        assertEquals(listOf(InsuranceRules.Stage.D7), InsuranceRules.dueStages(7, emptySet()))
        assertEquals(
            listOf(InsuranceRules.Stage.D7),
            InsuranceRules.dueStages(3, emptySet())
        )
        assertTrue(InsuranceRules.dueStages(7, setOf(InsuranceRules.Stage.D7)).isEmpty())
        assertEquals(listOf(InsuranceRules.Stage.EXPIRY), InsuranceRules.dueStages(0, emptySet()))
        assertTrue(InsuranceRules.dueStages(0, setOf(InsuranceRules.Stage.EXPIRY)).isEmpty())
        // جبران اگر برنامه در روز انقضا اجرا نشده باشد
        assertEquals(listOf(InsuranceRules.Stage.EXPIRY), InsuranceRules.dueStages(-4, emptySet()))
        assertTrue(InsuranceRules.dueStages(-6, setOf(InsuranceRules.Stage.EXPIRY)).isEmpty())
        assertEquals(listOf(InsuranceRules.Stage.OVERDUE), InsuranceRules.dueStages(-7, emptySet()))
        assertEquals(listOf(InsuranceRules.Stage.OVERDUE), InsuranceRules.dueStages(-20, emptySet()))
        assertTrue(InsuranceRules.dueStages(-7, setOf(InsuranceRules.Stage.OVERDUE)).isEmpty())
        assertTrue(
            InsuranceRules.dueStages(
                -15,
                setOf(InsuranceRules.Stage.D7, InsuranceRules.Stage.EXPIRY, InsuranceRules.Stage.OVERDUE)
            ).isEmpty()
        )
    }

    @Test fun `full lifecycle sends exactly three alerts and renewal resets the cycle`() {
        val expiry = at(2026, 6, 15)
        val p = policy(expiry)
        val sent = mutableSetOf<InsuranceRules.Stage>()
        val sentDays = mutableListOf<Int>()
        // از ۱۵ روز قبل تا ۱۵ روز بعد، هر روز یک بررسی
        for (offset in -15..15) {
            val now = at(2026, 6, 15 + offset)
            val daysLeft = InsuranceRules.daysUntil(expiry, now, tz)
            assertEquals(-offset, daysLeft)
            for (stage in InsuranceRules.dueStages(daysLeft, sent)) {
                if (sent.add(stage)) sentDays.add(offset)
            }
        }
        assertEquals(3, sent.size)
        assertEquals(listOf(-7, 0, 7), sentDays)
        // تمدید: تاریخ انقضای جدید کلید هشدار جدید می‌سازد
        val renewedExpiry = at(2027, 6, 15)
        assertNotEquals(
            InsuranceRules.alertKey(p.id, expiry, InsuranceRules.Stage.OVERDUE),
            InsuranceRules.alertKey(p.id, renewedExpiry, InsuranceRules.Stage.OVERDUE)
        )
        assertEquals(
            listOf(InsuranceRules.Stage.D7),
            InsuranceRules.dueStages(7, emptySet())
        )
    }

    @Test fun `alert titles and bodies contain formal Persian wording and real policy data`() {
        val expiry = at(2026, 3, 20)
        val p = policy(expiry)
        val day7Title = InsuranceRules.alertTitle(InsuranceRules.Stage.D7)
        assertTrue(day7Title.contains("نزدیک به انقضا"))
        val day7Body = InsuranceRules.alertBody(p, InsuranceRules.Stage.D7, 7)
        assertTrue(day7Body.contains("۷ روز دیگر"))
        assertTrue(day7Body.contains("شرکت آریا سازه"))
        assertTrue(day7Body.contains("POL-1404-17"))
        val day2Body = InsuranceRules.alertBody(p, InsuranceRules.Stage.D7, 2)
        assertTrue(day2Body.contains("۲ روز دیگر"))

        val expiryTitle = InsuranceRules.alertTitle(InsuranceRules.Stage.EXPIRY)
        assertTrue(expiryTitle.contains("منقضی"))
        val expiryDayBody = InsuranceRules.alertBody(p, InsuranceRules.Stage.EXPIRY, 0)
        assertTrue(expiryDayBody.contains("امروز"))
        val expiryPastBody = InsuranceRules.alertBody(p, InsuranceRules.Stage.EXPIRY, -2)
        assertTrue(expiryPastBody.contains("منقضی شده است"))

        val overdueTitle = InsuranceRules.alertTitle(InsuranceRules.Stage.OVERDUE)
        assertTrue(overdueTitle.contains("تمدید"))
        val weekBody = InsuranceRules.alertBody(p, InsuranceRules.Stage.OVERDUE, -7)
        assertTrue(weekBody.contains("یک هفته"))
        assertTrue(weekBody.contains("تمدید نشده"))
        val laterBody = InsuranceRules.alertBody(p, InsuranceRules.Stage.OVERDUE, -10)
        assertTrue(laterBody.contains("بیش از یک هفته"))
        assertTrue(laterBody.contains("تمدید نشده است"))
    }

    @Test fun `status phrases describe expiry and overdue accurately`() {
        assertTrue(InsuranceRules.statusPhrase(0).contains("امروز"))
        assertTrue(InsuranceRules.statusPhrase(-7).contains("۷ روز"))
        assertTrue(InsuranceRules.statusPhrase(-7).contains("تمدید نشده"))
        assertTrue(InsuranceRules.statusPhrase(3).contains("۳ روز"))
        assertTrue(InsuranceRules.statusPhrase(40).contains("فعال"))
    }
}
