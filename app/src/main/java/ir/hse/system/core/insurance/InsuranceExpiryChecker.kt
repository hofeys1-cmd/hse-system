package ir.hse.system.core.insurance

import ir.hse.system.core.data.db.HseDatabase
import ir.hse.system.core.data.db.InsuranceAlertEntity
import ir.hse.system.core.data.repository.NotificationFacade
import java.util.concurrent.TimeUnit

/**
 * بررسی روزانه بیمه‌نامه‌ها و صدور اعلان‌های محلی:
 * ۷ روز پیش از انقضا، روز انقضا و ۷ روز پس از انقضا (در صورت تمدیدنشدن).
 * ثبت هشدار ارسالی با کلید یکتا (بیمه‌نامه|تاریخ انقضا|مرحله) مانع تکرار هشدار می‌شود.
 */
class InsuranceExpiryChecker(
    private val db: HseDatabase,
    private val notifier: NotificationFacade
) {
    suspend fun checkAndNotify(now: Long = System.currentTimeMillis()): Int {
        val dao = db.insuranceDao()
        var sentCount = 0
        for (policy in dao.all()) {
            if (policy.expiryDate <= 0) continue
            val daysLeft = InsuranceRules.daysUntil(policy.expiryDate, now)
            val alreadySent = dao.alertsFor(policy.id, policy.expiryDate)
                .mapNotNull { runCatching { InsuranceRules.Stage.valueOf(it.stage) }.getOrNull() }
                .toSet()
            for (stage in InsuranceRules.dueStages(daysLeft, alreadySent)) {
                val key = InsuranceRules.alertKey(policy.id, policy.expiryDate, stage)
                val inserted = dao.insertAlertIgnore(
                    InsuranceAlertEntity(
                        alertKey = key,
                        policyId = policy.id,
                        stage = stage.name,
                        expiryDate = policy.expiryDate,
                        sentAt = now
                    )
                )
                if (inserted == -1L) continue
                notifier.notify(
                    InsuranceRules.alertTitle(stage),
                    InsuranceRules.alertBody(policy, stage, daysLeft),
                    policy.id,
                    "INSURANCE"
                )
                sentCount++
            }
        }
        dao.purgeAlertsBefore(now - TimeUnit.DAYS.toMillis(400))
        return sentCount
    }
}
