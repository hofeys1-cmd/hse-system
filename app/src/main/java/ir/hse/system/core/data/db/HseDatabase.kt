package ir.hse.system.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class, HseReportEntity::class, MedicalRecordEntity::class,
        FireEquipmentEntity::class, FireInspectionEntity::class, DefenseRecordEntity::class,
        ChecklistTemplateEntity::class, ChecklistEntryEntity::class,
        DocumentEntity::class, InstructionEntity::class, InstructionReadEntity::class,
        ActivityLogEntity::class, SyncOpEntity::class, NotificationEntity::class,
        RecycleBinEntity::class
    ],
    version = 1,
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

        fun get(context: Context): HseDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, HseDatabase::class.java, NAME
            ).fallbackToDestructiveMigration().build().also { instance = it }
        }
    }
}
