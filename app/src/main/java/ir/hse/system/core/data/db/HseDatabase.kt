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
        ChecklistTemplateEntity::class, ChecklistEntryEntity::class,
        DocumentEntity::class, InstructionEntity::class, InstructionReadEntity::class,
        ActivityLogEntity::class, SyncOpEntity::class, NotificationEntity::class,
        RecycleBinEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class HseDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun hseDao(): HseDao
    abstract fun medicalDao(): MedicalDao
    abstract fun fireDao(): FireDao
    abstract fun defenseDao(): DefenseDao
    abstract fun checklistDao(): ChecklistDao
    abstract fun docDao(): DocDao
    abstract fun instructionDao(): InstructionDao
    abstract fun logDao(): LogDao
    abstract fun syncOpDao(): SyncOpDao
    abstract fun notificationDao(): NotificationDao
    abstract fun recycleBinDao(): RecycleBinDao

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

        fun get(context: Context): HseDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, HseDatabase::class.java, NAME
            )
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
