package ir.hse.system.core.auth

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.hse.system.core.bale.BaleBotConfig
import ir.hse.system.core.fmea.FmeaAiConfig
import ir.hse.system.core.fmea.FmeaAiMode
import ir.hse.system.core.fmea.FmeaAssistant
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
        val AI_MODE = stringPreferencesKey("fmea_ai_mode")
        val AI_ENDPOINT = stringPreferencesKey("fmea_ai_endpoint")
        val AI_MODEL = stringPreferencesKey("fmea_ai_model")
        val AI_API_KEY = stringPreferencesKey("fmea_ai_api_key")
        val BALE_ENABLED = booleanPreferencesKey("bale_bot_enabled")
        val BALE_TOKEN = stringPreferencesKey("bale_bot_token")
        val BALE_LAST_UPDATE = longPreferencesKey("bale_bot_last_update_id")
        val BALE_LAST_POLL = longPreferencesKey("bale_bot_last_poll_at")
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

    /** تنظیمات همیار هوشمند FMEA — فقط محلی روی همین دستگاه؛ هرگز به ابر ارسال نمی‌شود */
    val aiConfig: Flow<FmeaAiConfig> = context.dataStore.data.map { prefs ->
        val mode = FmeaAiMode.from(prefs[Keys.AI_MODE])
        val defaults = FmeaAssistant.defaultConfig(mode)
        FmeaAiConfig(
            mode = mode.name,
            endpoint = prefs[Keys.AI_ENDPOINT] ?: defaults.endpoint,
            model = prefs[Keys.AI_MODEL] ?: defaults.model,
            apiKey = prefs[Keys.AI_API_KEY] ?: ""
        )
    }

    /** تنظیمات ربات پیام‌رسان بله — فقط محلی روی همین دستگاه؛ توکن هرگز همگام‌سازی یا پشتیبان‌گیری نمی‌شود */
    val baleConfig: Flow<BaleBotConfig> = context.dataStore.data.map { prefs ->
        BaleBotConfig(
            token = prefs[Keys.BALE_TOKEN] ?: "",
            enabled = prefs[Keys.BALE_ENABLED] ?: false,
            lastUpdateId = prefs[Keys.BALE_LAST_UPDATE] ?: -1L,
            lastPollAt = prefs[Keys.BALE_LAST_POLL] ?: 0L
        )
    }

    suspend fun setBaleToken(token: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val oldToken = prefs[Keys.BALE_TOKEN] ?: ""
            val oldEnabled = prefs[Keys.BALE_ENABLED] ?: false
            prefs[Keys.BALE_TOKEN] = token
            prefs[Keys.BALE_ENABLED] = enabled
            // با تغییر توکن، فعال‌سازی مجدد یا غیرفعال‌سازی، مکان‌نمای پیام‌ها از نو تنظیم می‌شود
            if (token != oldToken || !enabled || (enabled && !oldEnabled)) {
                prefs[Keys.BALE_LAST_UPDATE] = -1L
            }
            if (token != oldToken) prefs[Keys.BALE_LAST_POLL] = 0L
        }
    }

    suspend fun setBaleLastUpdateId(id: Long) {
        context.dataStore.edit { it[Keys.BALE_LAST_UPDATE] = id }
    }

    suspend fun setBaleLastPollAt(time: Long) {
        context.dataStore.edit { it[Keys.BALE_LAST_POLL] = time }
    }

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

    suspend fun setAiConfig(config: FmeaAiConfig) {
        context.dataStore.edit {
            it[Keys.AI_MODE] = config.mode
            it[Keys.AI_ENDPOINT] = config.endpoint
            it[Keys.AI_MODEL] = config.model
            it[Keys.AI_API_KEY] = config.apiKey
        }
    }

    suspend fun currentUserId(): String? = sessionUserId.first()
}
