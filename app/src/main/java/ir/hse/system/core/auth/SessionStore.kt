package ir.hse.system.core.auth

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "hse_session")

/** مدیریت نشست کاربر و تنظیمات کلیدی با DataStore */
class SessionStore(private val context: Context) {

    private object Keys {
        val USER_ID = stringPreferencesKey("user_id")
        val REMEMBERED_USERNAME = stringPreferencesKey("remembered_username")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val BIOMETRIC_USER_ID = stringPreferencesKey("biometric_user_id")
        val LAST_BACKUP = longPreferencesKey("last_backup_at")
        val LAST_SYNC = longPreferencesKey("last_sync_at")
        val CLOUD_SEEDED = booleanPreferencesKey("cloud_seeded")
    }

    /** شناسه کاربر واردشده؛ null یعنی بدون نشست */
    val sessionUserId: Flow<String?> = context.dataStore.data.map { it[Keys.USER_ID] }

    /** آخرین نام کاربری (برای پیش‌پرکردن فرم ورود) */
    val rememberedUsername: Flow<String> = context.dataStore.data.map { it[Keys.REMEMBERED_USERNAME] ?: "" }

    val biometricEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.BIOMETRIC] ?: false }

    /** کاربری که اجازه ورود بیومتریک روی این دستگاه را دارد */
    val biometricUserId: Flow<String> = context.dataStore.data.map { it[Keys.BIOMETRIC_USER_ID] ?: "" }

    val lastBackupAt: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_BACKUP] ?: 0L }

    val lastSyncAt: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_SYNC] ?: 0L }

    val cloudSeeded: Flow<Boolean> = context.dataStore.data.map { it[Keys.CLOUD_SEEDED] ?: false }

    suspend fun startSession(userId: String, rememberUsername: Boolean, username: String = "") {
        context.dataStore.edit {
            it[Keys.USER_ID] = userId
            if (rememberUsername) it[Keys.REMEMBERED_USERNAME] = username
            else it.remove(Keys.REMEMBERED_USERNAME)
        }
    }

    /** پایان نشست (تنظیمات بیومتریک دست‌نخورده می‌ماند) */
    suspend fun endSession() {
        context.dataStore.edit { it.remove(Keys.USER_ID) }
    }

    /** فعال/غیرفعال کردن ورود بیومتریک برای کاربر فعلی این دستگاه */
    suspend fun setBiometric(enabled: Boolean, userId: String) {
        context.dataStore.edit {
            it[Keys.BIOMETRIC] = enabled
            it[Keys.BIOMETRIC_USER_ID] = if (enabled) userId else ""
        }
    }

    suspend fun setLastBackup(time: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP] = time }
    }

    suspend fun setLastSync(time: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC] = time }
    }

    suspend fun setCloudSeeded() {
        context.dataStore.edit { it[Keys.CLOUD_SEEDED] = true }
    }

    suspend fun currentUserId(): String? = sessionUserId.first()
}
