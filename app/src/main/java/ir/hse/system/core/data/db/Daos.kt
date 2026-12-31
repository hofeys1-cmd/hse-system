package ir.hse.system.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE username = :login OR phone = :login LIMIT 1")
    suspend fun findByLogin(login: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id")
    suspend fun byId(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id")
    fun observeById(id: String): Flow<UserEntity?>

    @Query("SELECT * FROM users ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users ORDER BY createdAt ASC")
    suspend fun all(): List<UserEntity>

    @Query("SELECT COUNT(*) FROM users WHERE enabled = 1")
    fun observeActiveCount(): Flow<Int>

    @Upsert
    suspend fun upsert(user: UserEntity)

    @Upsert
    suspend fun upsertAll(users: List<UserEntity>)

    @Query("UPDATE users SET lastLoginAt = :time WHERE id = :id")
    suspend fun updateLastLogin(id: String, time: Long)

    @Query("UPDATE users SET enabled = :enabled, updatedAt = :time, version = version + 1 WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, time: Long)

    @Query("UPDATE users SET role = :role, updatedAt = :time, version = version + 1 WHERE id = :id")
    suspend fun setRole(id: String, role: String, time: Long)

    @Query("UPDATE users SET fullName = :fullName, phone = :phone, updatedAt = :time, version = version + 1 WHERE id = :id")
    suspend fun updateProfile(id: String, fullName: String, phone: String, time: Long)

    @Query("UPDATE users SET passwordHash = :hash, passwordSalt = :salt, mustChangePassword = :mustChange, updatedAt = :time, version = version + 1 WHERE id = :id")
    suspend fun updatePassword(id: String, hash: String, salt: String, mustChange: Boolean, time: Long)

    @Query("UPDATE users SET fcmToken = :token WHERE id = :id")
    suspend fun updateFcmToken(id: String, token: String)

    @Query("UPDATE users SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("UPDATE users SET mustChangePassword = :must WHERE id = :id")
    suspend fun setMustChangePassword(id: String, must: Boolean)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM users")
    suspend fun count(): Int
}

@Dao
interface HseDao {
    @Query("SELECT * FROM hse_reports ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<HseReportEntity>>

    @Query("SELECT * FROM hse_reports WHERE id = :id")
    suspend fun byId(id: String): HseReportEntity?

    @Query("SELECT * FROM hse_reports WHERE id = :id")
    fun observeById(id: String): Flow<HseReportEntity?>

    @Query("SELECT * FROM hse_reports WHERE syncState != 'SYNCED'")
    suspend fun pending(): List<HseReportEntity>

    @Query("UPDATE hse_reports SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("SELECT COUNT(*) FROM hse_reports WHERE status != 'CLOSED' AND severity IN ('HIGH','CRITICAL')")
    fun observeUrgentCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM hse_reports WHERE status != 'CLOSED'")
    fun observeOpenCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM hse_reports WHERE type IN ('INCIDENT','NEAR_MISS')")
    fun observeIncidentCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM hse_reports WHERE createdAt BETWEEN :from AND :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Query("SELECT * FROM hse_reports WHERE createdAt BETWEEN :from AND :to ORDER BY createdAt DESC")
    suspend fun between(from: Long, to: Long): List<HseReportEntity>

    @Query("SELECT * FROM hse_reports")
    suspend fun all(): List<HseReportEntity>

    @Query("SELECT * FROM hse_reports WHERE status != 'CLOSED' AND dueDate > 0 AND dueDate <= :threshold")
    suspend fun dueBefore(threshold: Long): List<HseReportEntity>

    @Upsert
    suspend fun upsert(report: HseReportEntity)

    @Upsert
    suspend fun upsertAll(reports: List<HseReportEntity>)

    @Query("DELETE FROM hse_reports WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface MedicalDao {
    @Query("SELECT * FROM medical_records ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MedicalRecordEntity>>

    @Query("SELECT * FROM medical_records WHERE id = :id")
    suspend fun byId(id: String): MedicalRecordEntity?

    @Query("SELECT * FROM medical_records WHERE syncState != 'SYNCED'")
    suspend fun pending(): List<MedicalRecordEntity>

    @Query("UPDATE medical_records SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("SELECT COUNT(*) FROM medical_records WHERE createdAt BETWEEN :from AND :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Query("SELECT * FROM medical_records WHERE createdAt BETWEEN :from AND :to ORDER BY createdAt DESC")
    suspend fun between(from: Long, to: Long): List<MedicalRecordEntity>

    @Query("SELECT * FROM medical_records")
    suspend fun all(): List<MedicalRecordEntity>

    @Upsert
    suspend fun upsert(record: MedicalRecordEntity)

    @Upsert
    suspend fun upsertAll(records: List<MedicalRecordEntity>)

    @Query("DELETE FROM medical_records WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface FireDao {
    @Query("SELECT * FROM fire_equipment ORDER BY name COLLATE NOCASE ASC")
    fun observeEquipment(): Flow<List<FireEquipmentEntity>>

    @Query("SELECT * FROM fire_equipment WHERE id = :id")
    suspend fun equipmentById(id: String): FireEquipmentEntity?

    @Query("SELECT * FROM fire_equipment WHERE id = :id")
    fun observeEquipmentById(id: String): Flow<FireEquipmentEntity?>

    @Query("SELECT * FROM fire_equipment WHERE syncState != 'SYNCED'")
    suspend fun pendingEquipment(): List<FireEquipmentEntity>

    @Query("UPDATE fire_equipment SET syncState = :state WHERE id = :id")
    suspend fun setEquipmentSyncState(id: String, state: String)

    @Query("SELECT * FROM fire_equipment WHERE nextServiceDate > 0 AND nextServiceDate < :threshold")
    suspend fun dueForService(threshold: Long): List<FireEquipmentEntity>

    @Query("SELECT COUNT(*) FROM fire_equipment")
    fun observeEquipmentCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM fire_equipment WHERE status = 'FAULTY'")
    fun observeFaultyCount(): Flow<Int>

    @Query("DELETE FROM fire_equipment WHERE id = :id")
    suspend fun deleteEquipment(id: String)

    @Query("SELECT * FROM fire_inspections WHERE equipmentId = :equipmentId ORDER BY date DESC")
    fun observeInspections(equipmentId: String): Flow<List<FireInspectionEntity>>

    @Query("SELECT * FROM fire_inspections ORDER BY date DESC LIMIT 100")
    fun observeRecentInspections(): Flow<List<FireInspectionEntity>>

    @Query("SELECT * FROM fire_inspections WHERE id = :id")
    suspend fun inspectionById(id: String): FireInspectionEntity?

    @Query("SELECT * FROM fire_inspections WHERE syncState != 'SYNCED'")
    suspend fun pendingInspections(): List<FireInspectionEntity>

    @Query("UPDATE fire_inspections SET syncState = :state WHERE id = :id")
    suspend fun setInspectionSyncState(id: String, state: String)

    @Query("SELECT * FROM fire_inspections WHERE date BETWEEN :from AND :to ORDER BY date DESC")
    suspend fun inspectionsBetween(from: Long, to: Long): List<FireInspectionEntity>

    @Query("SELECT * FROM fire_equipment")
    suspend fun allEquipment(): List<FireEquipmentEntity>

    @Query("SELECT * FROM fire_inspections")
    suspend fun allInspections(): List<FireInspectionEntity>

    @Upsert
    suspend fun upsertEquipment(equipment: FireEquipmentEntity)

    @Upsert
    suspend fun upsertEquipmentAll(items: List<FireEquipmentEntity>)

    @Upsert
    suspend fun upsertInspection(inspection: FireInspectionEntity)

    @Upsert
    suspend fun upsertInspectionAll(items: List<FireInspectionEntity>)

    @Query("DELETE FROM fire_inspections WHERE id = :id")
    suspend fun deleteInspection(id: String)
}

@Dao
interface DefenseDao {
    @Query("SELECT * FROM defense_records ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DefenseRecordEntity>>

    @Query("SELECT * FROM defense_records WHERE id = :id")
    suspend fun byId(id: String): DefenseRecordEntity?

    @Query("SELECT * FROM defense_records WHERE syncState != 'SYNCED'")
    suspend fun pending(): List<DefenseRecordEntity>

    @Query("UPDATE defense_records SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("SELECT COUNT(*) FROM defense_records WHERE createdAt BETWEEN :from AND :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Query("SELECT * FROM defense_records WHERE createdAt BETWEEN :from AND :to ORDER BY createdAt DESC")
    suspend fun between(from: Long, to: Long): List<DefenseRecordEntity>

    @Query("SELECT * FROM defense_records")
    suspend fun all(): List<DefenseRecordEntity>

    @Upsert
    suspend fun upsert(record: DefenseRecordEntity)

    @Upsert
    suspend fun upsertAll(records: List<DefenseRecordEntity>)

    @Query("DELETE FROM defense_records WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface EnvironmentDao {
    @Query("SELECT * FROM environmental_records ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<EnvironmentalRecordEntity>>

    @Query("SELECT * FROM environmental_records WHERE id = :id")
    suspend fun byId(id: String): EnvironmentalRecordEntity?

    @Query("SELECT * FROM environmental_records WHERE syncState != 'SYNCED'")
    suspend fun pending(): List<EnvironmentalRecordEntity>

    @Query("UPDATE environmental_records SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("SELECT COUNT(*) FROM environmental_records")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM environmental_records WHERE status != 'CLOSED'")
    fun observeOpenCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM environmental_records WHERE createdAt BETWEEN :from AND :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Query("SELECT * FROM environmental_records WHERE createdAt BETWEEN :from AND :to ORDER BY createdAt DESC")
    suspend fun between(from: Long, to: Long): List<EnvironmentalRecordEntity>

    @Query("SELECT * FROM environmental_records")
    suspend fun all(): List<EnvironmentalRecordEntity>

    @Upsert
    suspend fun upsert(record: EnvironmentalRecordEntity)

    @Upsert
    suspend fun upsertAll(records: List<EnvironmentalRecordEntity>)

    @Query("DELETE FROM environmental_records WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ChecklistDao {
    @Query("SELECT * FROM checklist_templates WHERE active = 1 ORDER BY createdAt DESC")
    fun observeTemplates(): Flow<List<ChecklistTemplateEntity>>

    @Query("SELECT * FROM checklist_templates WHERE id = :id")
    suspend fun templateById(id: String): ChecklistTemplateEntity?

    @Query("SELECT * FROM checklist_templates WHERE syncState != 'SYNCED'")
    suspend fun pendingTemplates(): List<ChecklistTemplateEntity>

    @Query("UPDATE checklist_templates SET syncState = :state WHERE id = :id")
    suspend fun setTemplateSyncState(id: String, state: String)

    @Upsert
    suspend fun upsertTemplate(template: ChecklistTemplateEntity)

    @Upsert
    suspend fun upsertTemplates(items: List<ChecklistTemplateEntity>)

    @Query("DELETE FROM checklist_templates WHERE id = :id")
    suspend fun deleteTemplate(id: String)

    @Query("SELECT * FROM checklist_entries ORDER BY submittedAt DESC")
    fun observeEntries(): Flow<List<ChecklistEntryEntity>>

    @Query("SELECT * FROM checklist_entries WHERE id = :id")
    suspend fun entryById(id: String): ChecklistEntryEntity?

    @Query("SELECT * FROM checklist_entries WHERE id = :id")
    fun observeEntryById(id: String): Flow<ChecklistEntryEntity?>

    @Query("SELECT * FROM checklist_entries WHERE syncState != 'SYNCED'")
    suspend fun pendingEntries(): List<ChecklistEntryEntity>

    @Query("UPDATE checklist_entries SET syncState = :state WHERE id = :id")
    suspend fun setEntrySyncState(id: String, state: String)

    @Query("SELECT COUNT(*) FROM checklist_entries WHERE approvalStatus = 'APPROVED'")
    fun observeApprovedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM checklist_entries WHERE approvalStatus = 'PENDING'")
    fun observePendingApprovalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM checklist_entries WHERE submittedAt BETWEEN :from AND :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Query("SELECT * FROM checklist_entries WHERE submittedAt BETWEEN :from AND :to ORDER BY submittedAt DESC")
    suspend fun entriesBetween(from: Long, to: Long): List<ChecklistEntryEntity>

    @Query("SELECT * FROM checklist_templates")
    suspend fun allTemplates(): List<ChecklistTemplateEntity>

    @Query("SELECT * FROM checklist_entries")
    suspend fun allEntries(): List<ChecklistEntryEntity>

    @Upsert
    suspend fun upsertEntry(entry: ChecklistEntryEntity)

    @Upsert
    suspend fun upsertEntries(items: List<ChecklistEntryEntity>)

    @Query("DELETE FROM checklist_entries WHERE id = :id")
    suspend fun deleteEntry(id: String)
}

@Dao
interface DocDao {
    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun byId(id: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE syncState != 'SYNCED'")
    suspend fun pending(): List<DocumentEntity>

    @Query("UPDATE documents SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("SELECT COUNT(*) FROM documents WHERE status = 'APPROVED'")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM documents")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM documents WHERE createdAt BETWEEN :from AND :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Upsert
    suspend fun upsert(doc: DocumentEntity)

    @Upsert
    suspend fun upsertAll(docs: List<DocumentEntity>)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    suspend fun all(): List<DocumentEntity>
}

@Dao
interface InstructionDao {
    @Query("SELECT * FROM instructions ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<InstructionEntity>>

    @Query("SELECT * FROM instructions WHERE id = :id")
    suspend fun byId(id: String): InstructionEntity?

    @Query("SELECT * FROM instructions WHERE syncState != 'SYNCED'")
    suspend fun pending(): List<InstructionEntity>

    @Query("UPDATE instructions SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("SELECT COUNT(*) FROM instructions WHERE published = 1")
    fun observePublishedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM instructions WHERE createdAt BETWEEN :from AND :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Upsert
    suspend fun upsert(instruction: InstructionEntity)

    @Upsert
    suspend fun upsertAll(items: List<InstructionEntity>)

    @Query("DELETE FROM instructions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM instruction_reads WHERE instructionId = :instructionId ORDER BY readAt DESC")
    fun observeReads(instructionId: String): Flow<List<InstructionReadEntity>>

    @Query("SELECT COUNT(DISTINCT userId) FROM instruction_reads WHERE instructionId = :instructionId")
    fun observeReadCount(instructionId: String): Flow<Int>

    @Query("SELECT * FROM instruction_reads WHERE userId = :userId")
    suspend fun readsByUser(userId: String): List<InstructionReadEntity>

    @Query("SELECT * FROM instruction_reads WHERE id = :id")
    suspend fun readById(id: String): InstructionReadEntity?

    @Query("SELECT * FROM instruction_reads")
    suspend fun allReads(): List<InstructionReadEntity>

    @Query("SELECT * FROM instructions")
    suspend fun all(): List<InstructionEntity>

    @Query("SELECT * FROM instruction_reads WHERE syncState != 'SYNCED'")
    suspend fun pendingReads(): List<InstructionReadEntity>

    @Query("UPDATE instruction_reads SET syncState = :state WHERE id = :id")
    suspend fun setReadSyncState(id: String, state: String)

    @Upsert
    suspend fun upsertRead(read: InstructionReadEntity)

    @Upsert
    suspend fun upsertReads(items: List<InstructionReadEntity>)

    @Query("DELETE FROM instruction_reads WHERE id = :id")
    suspend fun deleteRead(id: String)
}

@Dao
interface LogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActivityLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<ActivityLogEntity>)

    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp DESC")
    suspend fun between(from: Long, to: Long): List<ActivityLogEntity>

    @Query("SELECT * FROM activity_logs WHERE synced = 0 AND userId = :userId")
    suspend fun unsyncedFor(userId: String): List<ActivityLogEntity>

    @Query("UPDATE activity_logs SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("SELECT COUNT(*) FROM activity_logs")
    suspend fun count(): Int
}

@Dao
interface SyncOpDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(op: SyncOpEntity)

    @Query("SELECT * FROM sync_ops WHERE state = 'PENDING' ORDER BY createdAt ASC")
    suspend fun pending(): List<SyncOpEntity>

    @Query("SELECT * FROM sync_ops WHERE state != 'PENDING' ORDER BY createdAt DESC LIMIT 100")
    fun observeFinished(): Flow<List<SyncOpEntity>>

    @Query("SELECT COUNT(*) FROM sync_ops WHERE state = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_ops WHERE state = 'FAILED'")
    fun observeFailedCount(): Flow<Int>

    @Query("DELETE FROM sync_ops WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM sync_ops WHERE state = 'FAILED' AND collection = :collection AND entityId = :entityId")
    suspend fun deleteFailedFor(collection: String, entityId: String)

    @Query("DELETE FROM sync_ops WHERE collection = :collection AND entityId = :entityId")
    suspend fun deleteAllFor(collection: String, entityId: String)

    @Query("UPDATE sync_ops SET attempts = :attempts, lastError = :error, state = :state WHERE id = :id")
    suspend fun updateResult(id: String, attempts: Int, error: String, state: String)

    @Query("UPDATE sync_ops SET state = 'PENDING', lastError = '' WHERE state = 'FAILED' AND lastError NOT LIKE 'CONFLICT%'")
    suspend fun retryFailedNonConflicts()

    @Query("DELETE FROM sync_ops WHERE state = 'FAILED'")
    suspend fun clearFailed()

    @Query("SELECT * FROM sync_ops WHERE id = :id")
    suspend fun byId(id: String): SyncOpEntity?
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE read = 0")
    fun observeUnreadCount(): Flow<Int>

    @Upsert
    suspend fun upsert(notification: NotificationEntity)

    @Query("UPDATE notifications SET read = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE notifications SET read = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM notifications")
    suspend fun clear()
}

@Dao
interface RecycleBinDao {
    @Query("SELECT * FROM recycle_bin ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<RecycleBinEntity>>

    @Query("SELECT * FROM recycle_bin WHERE id = :id")
    suspend fun byId(id: String): RecycleBinEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RecycleBinEntity)

    @Query("DELETE FROM recycle_bin WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM recycle_bin WHERE deletedAt < :threshold")
    suspend fun purgeOlderThan(threshold: Long)
}

@Dao
interface AccountRequestDao {
    @Query("SELECT * FROM account_requests ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AccountRequestEntity>>

    @Query("SELECT COUNT(*) FROM account_requests WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM account_requests WHERE id = :id")
    suspend fun byId(id: String): AccountRequestEntity?

    @Query("SELECT * FROM account_requests WHERE username = :username AND status = 'PENDING' LIMIT 1")
    suspend fun pendingByUsername(username: String): AccountRequestEntity?

    @Query("SELECT * FROM account_requests WHERE syncState != 'SYNCED'")
    suspend fun pending(): List<AccountRequestEntity>

    @Query("SELECT * FROM account_requests")
    suspend fun all(): List<AccountRequestEntity>

    @Upsert
    suspend fun upsert(request: AccountRequestEntity)

    @Upsert
    suspend fun upsertAll(requests: List<AccountRequestEntity>)

    @Query("UPDATE account_requests SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("DELETE FROM account_requests WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface FmeaDao {
    @Query("SELECT * FROM fmea_risks ORDER BY worksheetNo ASC, updatedAt DESC")
    fun observeAll(): Flow<List<FmeaRiskEntity>>

    @Query("SELECT * FROM fmea_risks WHERE id = :id")
    suspend fun byId(id: String): FmeaRiskEntity?

    @Query("SELECT * FROM fmea_risks WHERE createdAt BETWEEN :from AND :to")
    suspend fun between(from: Long, to: Long): List<FmeaRiskEntity>

    @Query("SELECT * FROM fmea_risks WHERE syncState != 'SYNCED'")
    suspend fun pending(): List<FmeaRiskEntity>

    @Query("SELECT * FROM fmea_risks")
    suspend fun all(): List<FmeaRiskEntity>

    @Upsert
    suspend fun upsert(risk: FmeaRiskEntity)

    @Upsert
    suspend fun upsertAll(risks: List<FmeaRiskEntity>)

    @Query("UPDATE fmea_risks SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("DELETE FROM fmea_risks WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface InsuranceDao {
    @Query("SELECT * FROM insurance_policies ORDER BY expiryDate ASC")
    fun observeAll(): Flow<List<InsurancePolicyEntity>>

    @Query("SELECT * FROM insurance_policies WHERE id = :id")
    suspend fun byId(id: String): InsurancePolicyEntity?

    @Query("SELECT * FROM insurance_policies")
    suspend fun all(): List<InsurancePolicyEntity>

    @Query("SELECT * FROM insurance_policies WHERE syncState != 'SYNCED'")
    suspend fun pending(): List<InsurancePolicyEntity>

    @Upsert
    suspend fun upsert(policy: InsurancePolicyEntity)

    @Upsert
    suspend fun upsertAll(policies: List<InsurancePolicyEntity>)

    @Query("UPDATE insurance_policies SET syncState = :state WHERE id = :id")
    suspend fun setSyncState(id: String, state: String)

    @Query("DELETE FROM insurance_policies WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM insurance_alert_log WHERE policyId = :policyId AND expiryDate = :expiryDate")
    suspend fun alertsFor(policyId: String, expiryDate: Long): List<InsuranceAlertEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlertIgnore(alert: InsuranceAlertEntity): Long

    @Query("DELETE FROM insurance_alert_log WHERE policyId = :policyId")
    suspend fun deleteAlerts(policyId: String)

    @Query("DELETE FROM insurance_alert_log WHERE sentAt < :threshold")
    suspend fun purgeAlertsBefore(threshold: Long)
}
