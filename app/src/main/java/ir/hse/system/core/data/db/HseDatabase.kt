package ir.hse.system.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserEntity::class, HseReportEntity::class, MedicalRecordEntity::class,
        FireEquipmentEntity::class, FireInspectionEntity::class, DefenseRecordEntity::class,
        EnvironmentalRecordEntity::class, AccountRequestEntity::class,
        ChecklistTemplateEntity::class, ChecklistEntryEntity::class,
        DocumentEntity::class, InstructionEntity::class, InstructionReadEntity::class,
        ActivityLogEntity::class, SyncOpEntity::class, NotificationEntity::class,
        RecycleBinEntity::class, FmeaRiskEntity::class,
        InsurancePolicyEntity::class, InsuranceAlertEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class HseDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun hseDao(): HseDao
    abstract fun medicalDao(): MedicalDao
    abstract fun fireDao(): FireDao
    abstract fun defenseDao(): DefenseDao
    abstract fun environmentDao(): EnvironmentDao
    abstract fun accountRequestDao(): AccountRequestDao
    abstract fun checklistDao(): ChecklistDao
    abstract fun docDao(): DocDao
    abstract fun instructionDao(): InstructionDao
    abstract fun logDao(): LogDao
    abstract fun syncOpDao(): SyncOpDao
    abstract fun notificationDao(): NotificationDao
    abstract fun recycleBinDao(): RecycleBinDao
    abstract fun fmeaDao(): FmeaDao
    abstract fun insuranceDao(): InsuranceDao

    companion object {
        const val NAME = "hse_system.db"

        @Volatile
        private var instance: HseDatabase? = null

        /** افزودن فیلدهای قالب دستورالعمل و گردش تأیید (حفظ داده‌های موجود) */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                    "keywords", "purpose", "scope", "referencesText", "definitionsText",
                    "responsibilitiesText", "procedureText", "attachmentsText"
                ).forEach { col ->
                    db.execSQL("ALTER TABLE instructions ADD COLUMN $col TEXT NOT NULL DEFAULT ''")
                }
                db.execSQL("ALTER TABLE instructions ADD COLUMN revisionNote TEXT NOT NULL DEFAULT 'ایجاد مدرک'")
                db.execSQL("ALTER TABLE instructions ADD COLUMN approvalStatus TEXT NOT NULL DEFAULT 'DRAFT'")
                db.execSQL("ALTER TABLE instructions ADD COLUMN approvedBy TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE instructions ADD COLUMN approvedById TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE instructions ADD COLUMN approvedAt INTEGER NOT NULL DEFAULT 0")
                // دستورالعمل‌هایی که پیش‌تر منتشر شده‌اند، تأییدشده تلقی می‌شوند تا مهر تأیید داشته باشند
                db.execSQL(
                    "UPDATE instructions SET approvalStatus = 'APPROVED', approvedBy = createdBy, approvedAt = updatedAt " +
                        "WHERE published = 1 AND approvedAt = 0"
                )
            }
        }

        /** افزودن بخش محیط زیست (حفظ داده‌های موجود) */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `environmental_records` (" +
                        "`id` TEXT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                        "`description` TEXT NOT NULL, `location` TEXT NOT NULL, `parameter` TEXT NOT NULL, " +
                        "`measuredValue` TEXT NOT NULL, `standardLimit` TEXT NOT NULL, `severity` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, `actionTaken` TEXT NOT NULL, `dueDate` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, " +
                        "`syncState` TEXT NOT NULL, `version` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        /** افزودن درخواست‌های حساب کاربری و بازیابی رمز (حفظ داده‌های موجود) */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `account_requests` (" +
                        "`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `fullName` TEXT NOT NULL, " +
                        "`username` TEXT NOT NULL, `phone` TEXT NOT NULL, `requestedRole` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, `status` TEXT NOT NULL, `reviewNote` TEXT NOT NULL, " +
                        "`reviewedBy` TEXT NOT NULL, `reviewedByName` TEXT NOT NULL, `reviewedAt` INTEGER NOT NULL, " +
                        "`linkedUserId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "`createdBy` TEXT NOT NULL, `syncState` TEXT NOT NULL, `version` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        /** افزودن کاربرگ ارزیابی ریسک FMEA (حفظ داده‌های موجود) */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `fmea_risks` (" +
                        "`id` TEXT NOT NULL, `worksheetNo` TEXT NOT NULL, `processStep` TEXT NOT NULL, " +
                        "`equipment` TEXT NOT NULL, `function` TEXT NOT NULL, `failureMode` TEXT NOT NULL, " +
                        "`failureEffect` TEXT NOT NULL, `severity` INTEGER NOT NULL, `failureCause` TEXT NOT NULL, " +
                        "`occurrence` INTEGER NOT NULL, `preventionControl` TEXT NOT NULL, `detectionControl` TEXT NOT NULL, " +
                        "`detection` INTEGER NOT NULL, `riskTypes` TEXT NOT NULL, `aspectCategory` TEXT NOT NULL, " +
                        "`environmentalAspect` TEXT NOT NULL, `environmentalImpact` TEXT NOT NULL, " +
                        "`environmentalSignificant` INTEGER NOT NULL, `environmentalCriteria` TEXT NOT NULL, " +
                        "`recommendedAction` TEXT NOT NULL, `responsiblePerson` TEXT NOT NULL, `targetDate` INTEGER NOT NULL, " +
                        "`actionStatus` TEXT NOT NULL, `actionTaken` TEXT NOT NULL, `residualSeverity` INTEGER NOT NULL, " +
                        "`residualOccurrence` INTEGER NOT NULL, `residualDetection` INTEGER NOT NULL, `remarks` TEXT NOT NULL, " +
                        "`assessorName` TEXT NOT NULL, `teamMembers` TEXT NOT NULL, `assessmentDate` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, " +
                        "`syncState` TEXT NOT NULL, `version` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fmea_risks_worksheetNo` ON `fmea_risks` (`worksheetNo`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fmea_risks_updatedAt` ON `fmea_risks` (`updatedAt`)")
            }
        }

        /** افزودن مدیریت بیمه‌نامه‌ها و دفتر هشدارهای محلی (حفظ داده‌های موجود) */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `insurance_policies` (" +
                        "`id` TEXT NOT NULL, `ownerType` TEXT NOT NULL, `companyName` TEXT NOT NULL, " +
                        "`policyNumber` TEXT NOT NULL, `insurerName` TEXT NOT NULL, `policyType` TEXT NOT NULL, " +
                        "`subject` TEXT NOT NULL, `coverageAmount` TEXT NOT NULL, `premiumAmount` TEXT NOT NULL, " +
                        "`startDate` INTEGER NOT NULL, `expiryDate` INTEGER NOT NULL, `contactPerson` TEXT NOT NULL, " +
                        "`contactPhone` TEXT NOT NULL, `notes` TEXT NOT NULL, `renewalCount` INTEGER NOT NULL, " +
                        "`previousExpiryDate` INTEGER NOT NULL, `lastRenewedAt` INTEGER NOT NULL, " +
                        "`lastRenewedBy` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "`createdBy` TEXT NOT NULL, `syncState` TEXT NOT NULL, `version` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_insurance_policies_expiryDate` ON `insurance_policies` (`expiryDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_insurance_policies_updatedAt` ON `insurance_policies` (`updatedAt`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `insurance_alert_log` (" +
                        "`alertKey` TEXT NOT NULL, `policyId` TEXT NOT NULL, `stage` TEXT NOT NULL, " +
                        "`expiryDate` INTEGER NOT NULL, `sentAt` INTEGER NOT NULL, PRIMARY KEY(`alertKey`))"
                )
            }
        }

        fun get(context: Context): HseDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, HseDatabase::class.java, NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
