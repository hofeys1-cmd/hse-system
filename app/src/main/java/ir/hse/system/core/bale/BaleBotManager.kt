package ir.hse.system.core.bale

import ir.hse.system.core.auth.SessionStore
import ir.hse.system.core.data.db.HseDatabase
import ir.hse.system.core.sync.ConnectivityObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class BaleBotUiState(
    val running: Boolean = false,
    val connected: Boolean = false,
    val botUsername: String = "",
    val lastPollAt: Long = 0L,
    val lastRepliedAt: Long = 0L,
    val repliedCount: Int = 0,
    val lastError: String = ""
)

/**
 * مدیریت چرخه ربات بله: اعتبارسنجی توکن، دریافت پیام‌های گروه با long-polling،
 * پاسخ فقط به پیام‌های خطاب به «همیار بیمه» و نادیده گرفتن سایر پیام‌ها.
 * توکن فقط محلی است و در هیچ پیام/خطایی بازتاب نمی‌یابد.
 */
class BaleBotManager(
    private val session: SessionStore,
    private val db: HseDatabase,
    private val connectivity: ConnectivityObserver,
    private val client: BaleBotClient = BaleBotClient(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val _state = MutableStateFlow(BaleBotUiState())
    val state: StateFlow<BaleBotUiState> = _state.asStateFlow()

    private var loopJob: Job? = null
    private val pollMutex = Mutex()

    suspend fun startIfEnabled() {
        val cfg = session.baleConfig.first()
        if (cfg.enabled && cfg.token.isNotBlank()) configure(cfg.token, true)
    }

    /** ذخیره توکن و فعال/غیرفعال کردن ربات؛ پیام فارسی وضعیت برای نمایش به کاربر */
    suspend fun configure(token: String, enabled: Boolean): String {
        val cleanToken = token.trim()
        session.setBaleToken(cleanToken, enabled && cleanToken.isNotBlank())
        loopJob?.cancel()
        loopJob = null
        if (!enabled) {
            _state.value = BaleBotUiState()
            return "ربات غیرفعال شد."
        }
        if (cleanToken.isBlank()) {
            _state.update { it.copy(running = false, connected = false, lastError = "توکن ربات را وارد کنید.") }
            return "توکن ربات را وارد کنید."
        }
        if (!isPlausibleBaleToken(cleanToken)) {
            _state.update { it.copy(running = false, connected = false, lastError = "قالب توکن ربات معتبر نیست.") }
            return "قالب توکن ربات معتبر نیست. توکن را از BotFather بله دریافت و کامل وارد کنید."
        }
        return try {
            val info = withContext(Dispatchers.IO) { client.getMe(cleanToken) }
            _state.update { it.copy(botUsername = info.username, connected = true, lastError = "") }
            ensureOffsetInitialized(cleanToken)
            startLoop()
            "ربات «${info.username.ifBlank { info.name }}» فعال شد و آماده پاسخگویی به پیام‌های گروه است."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = friendlyError(e)
            _state.update { it.copy(running = false, connected = false, lastError = msg) }
            if (!isPermanent(e)) {
                startLoop()
                "اتصال برقرار نشد: $msg — تلاش مجدد در پس‌زمینه ادامه دارد."
            } else {
                "اتصال برقرار نشد: $msg"
            }
        }
    }

    fun restart() {
        scope.launch { startIfEnabled() }
    }

    suspend fun testConnection(token: String): Result<BaleBotInfo> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        try {
            when {
                clean.isBlank() -> Result.failure(BaleApiException(null, "توکن ربات را وارد کنید."))
                !isPlausibleBaleToken(clean) -> Result.failure(BaleApiException(null, "قالب توکن ربات معتبر نیست."))
                else -> Result.success(client.getMe(clean))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** یک بار بررسی پیام‌های جدید (برای Worker دوره‌ای)؛ تعداد پاسخ‌های ارسالی را برمی‌گرداند */
    suspend fun pollOnce(): Int {
        val cfg = session.baleConfig.first()
        if (!cfg.enabled || cfg.token.isBlank() || !connectivity.currentlyOnline()) return 0
        return try {
            if (cfg.lastUpdateId < 0) {
                ensureOffsetInitialized(cfg.token)
                0
            } else {
                pollInternal(cfg.token, timeoutSec = 0)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(lastError = friendlyError(e)) }
            0
        }
    }

    private fun startLoop() {
        loopJob?.cancel()
        loopJob = scope.launch { runLoop() }
    }

    private suspend fun runLoop() {
        val self = currentCoroutineContext()[Job]
        _state.update { it.copy(running = true) }
        try {
            while (currentCoroutineContext().isActive) {
                val cfg = session.baleConfig.first()
                if (!cfg.enabled || cfg.token.isBlank()) break
                if (!connectivity.currentlyOnline()) {
                    _state.update { it.copy(running = false) }
                    connectivity.isOnline.first { it }
                    _state.update { it.copy(running = true) }
                    continue
                }
                if (cfg.lastUpdateId < 0) {
                    try {
                        ensureOffsetInitialized(cfg.token)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _state.update { it.copy(lastError = friendlyError(e)) }
                        if (isPermanent(e)) {
                            _state.update { it.copy(connected = false) }
                            break
                        }
                        delay(RETRY_MS)
                        continue
                    }
                }
                try {
                    pollInternal(cfg.token, timeoutSec = LONG_POLL_SECONDS)
                    _state.update { it.copy(running = true, connected = true, lastError = "") }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (isPermanent(e)) {
                        _state.update {
                            it.copy(
                                running = false,
                                connected = false,
                                lastError = "توکن ربات نامعتبر است یا دسترسی آن رد شد."
                            )
                        }
                        break
                    }
                    _state.update { it.copy(lastError = friendlyError(e)) }
                    delay(RETRY_MS)
                }
            }
        } finally {
            if (loopJob === self) _state.update { it.copy(running = false) }
        }
    }

    private suspend fun ensureOffsetInitialized(token: String) = pollMutex.withLock {
        val cfg = session.baleConfig.first()
        if (cfg.lastUpdateId >= 0) return@withLock
        // offset=-1 فقط آخرین به‌روزرسانی را برمی‌گرداند؛ پیام‌های قدیمی هنگام راه‌اندازی پاسخ داده نمی‌شوند
        val latest = withContext(Dispatchers.IO) { client.getUpdates(token, offset = -1, limit = 1, timeoutSec = 0) }
        val next = latest.maxOfOrNull { it.updateId }?.plus(1) ?: 0L
        session.setBaleLastUpdateId(next)
    }

    private suspend fun pollInternal(token: String, timeoutSec: Int): Int = pollMutex.withLock {
        val cfg = session.baleConfig.first()
        if (!cfg.enabled || cfg.token != token || cfg.token.isBlank()) return@withLock 0
        val offset = cfg.lastUpdateId.takeIf { it >= 0 }
        val updates = withContext(Dispatchers.IO) {
            client.getUpdates(token, offset = offset, limit = 100, timeoutSec = timeoutSec)
        }
        var replies = 0
        var nextOffset = cfg.lastUpdateId
        for (u in updates.sortedBy { it.updateId }) {
            currentCoroutineContext().ensureActive()
            val msg = u.message
            if (msg != null && !msg.fromIsBot && msg.chatId != 0L && msg.text.isNotBlank()) {
                val trigger = BaleBotBrain.detectTrigger(msg.text)
                if (trigger != null) {
                    val policies = db.insuranceDao().all()
                    val reply = BaleBotBrain.replyFor(trigger, policies)
                    try {
                        withContext(Dispatchers.IO) {
                            client.sendMessage(
                                token,
                                msg.chatId,
                                reply,
                                replyToMessageId = msg.messageId,
                                messageThreadId = msg.messageThreadId
                            )
                        }
                        replies++
                        _state.update { it.copy(lastRepliedAt = System.currentTimeMillis(), repliedCount = it.repliedCount + 1) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _state.update { it.copy(lastError = "ارسال پاسخ ناموفق بود: ${friendlyError(e)}") }
                    }
                }
            }
            // مکان‌نما برای همه پیام‌ها جلو می‌رود تا پیام‌های غیرمرتبط دوباره دریافت یا پردازش نشوند
            if (u.updateId + 1 > nextOffset) {
                nextOffset = u.updateId + 1
                session.setBaleLastUpdateId(nextOffset)
            }
        }
        val now = System.currentTimeMillis()
        session.setBaleLastPollAt(now)
        _state.update { it.copy(lastPollAt = now) }
        replies
    }

    private fun isPermanent(e: Exception): Boolean =
        e is BaleApiException && e.code in setOf(401, 403, 404)

    private fun friendlyError(e: Exception): String = when (e) {
        is BaleApiException -> e.message ?: "خطای سرور بله"
        else -> "خطای ارتباط با سرور بله"
    }

    companion object {
        private const val LONG_POLL_SECONDS = 20
        private const val RETRY_MS = 8_000L
    }
}
