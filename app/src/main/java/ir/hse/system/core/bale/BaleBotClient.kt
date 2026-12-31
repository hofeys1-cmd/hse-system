package ir.hse.system.core.bale

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL

/** تنظیمات ربات بله — فقط در حافظه محلی دستگاه (DataStore) نگهداری می‌شود */
data class BaleBotConfig(
    val token: String = "",
    val enabled: Boolean = false,
    val lastUpdateId: Long = -1L,
    val lastPollAt: Long = 0L
)

data class BaleBotInfo(val id: Long, val username: String, val name: String)

data class BaleMessage(
    val messageId: Long,
    val chatId: Long,
    val chatType: String,
    val messageThreadId: Long?,
    val fromId: Long,
    val fromIsBot: Boolean,
    val fromName: String,
    val text: String
)

data class BaleUpdate(val updateId: Long, val message: BaleMessage?)

class BaleApiException(val code: Int?, message: String) : Exception(message)

fun isPlausibleBaleToken(token: String): Boolean = Regex("^\\d+:[A-Za-z0-9_-]{10,}$").matches(token.trim())

/**
 * کلاینت سبک API پیام‌رسان بله (tapi.bale.ai) مبتنی بر HttpURLConnection.
 * توکن هرگز لاگ یا در متن خطا ذکر نمی‌شود.
 */
class BaleBotClient(private val baseUrl: String = BASE_URL) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun getMe(token: String): BaleBotInfo {
        val obj = call(token, "getMe", buildJsonObject { }).jsonObject
        return BaleBotInfo(
            id = obj["id"]?.jsonPrimitive?.longOrNull ?: 0L,
            username = obj["username"]?.jsonPrimitive?.contentOrNull ?: "",
            name = obj["first_name"]?.jsonPrimitive?.contentOrNull ?: ""
        )
    }

    fun getUpdates(token: String, offset: Long?, limit: Int = 100, timeoutSec: Int = 0): List<BaleUpdate> {
        val body = buildJsonObject {
            if (offset != null) put("offset", offset)
            put("limit", limit.coerceIn(1, 100))
            if (timeoutSec > 0) put("timeout", timeoutSec)
        }
        val result = call(token, "getUpdates", body, readTimeoutMs = (timeoutSec + 20) * 1000)
        val arr = result as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el -> runCatching { parseUpdate(el.jsonObject) }.getOrNull() }
    }

    fun sendMessage(
        token: String,
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null,
        messageThreadId: Long? = null
    ): Boolean {
        val body = buildJsonObject {
            put("chat_id", chatId)
            put("text", text.take(4000))
            if (replyToMessageId != null && replyToMessageId > 0) put("reply_to_message_id", replyToMessageId)
            if (messageThreadId != null && messageThreadId > 0) put("message_thread_id", messageThreadId)
        }
        val result = call(token, "sendMessage", body)
        return result !is JsonNull
    }

    private fun call(token: String, method: String, body: JsonObject, readTimeoutMs: Int = 25_000): JsonElement {
        val safeToken = token.trim()
        val conn = try {
            (URL("${baseUrl.trimEnd('/')}/bot$safeToken/$method").openConnection() as HttpURLConnection)
        } catch (e: Exception) {
            throw BaleApiException(null, "آدرس سرور بله معتبر نیست.")
        }
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = readTimeoutMs
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("Accept", "application/json")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: throw BaleApiException(code, "پاسخ نامعتبر از سرور بله (HTTP $code)")
            val ok = root["ok"]?.jsonPrimitive?.booleanOrNull == true
            if (!ok) {
                val errCode = root["error_code"]?.jsonPrimitive?.intOrNull ?: code
                val desc = root["description"]?.jsonPrimitive?.contentOrNull ?: "HTTP $code"
                throw BaleApiException(errCode, "خطای بله ($errCode): ${sanitize(desc, safeToken)}")
            }
            return root["result"] ?: JsonNull
        } catch (e: BaleApiException) {
            throw e
        } catch (e: Exception) {
            throw BaleApiException(null, "خطای ارتباط با سرور بله: ${sanitize(e.message ?: e.javaClass.simpleName, safeToken)}")
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun sanitize(text: String, token: String): String {
        var out = text
        if (token.isNotBlank()) out = out.replace(token, "***")
        return out.take(300)
    }

    private fun parseUpdate(obj: JsonObject): BaleUpdate? {
        val updateId = obj["update_id"]?.jsonPrimitive?.longOrNull ?: return null
        val msg = (obj["message"] as? JsonObject)?.let { m ->
            val chat = m["chat"] as? JsonObject
            val from = m["from"] as? JsonObject
            BaleMessage(
                messageId = m["message_id"]?.jsonPrimitive?.longOrNull ?: 0L,
                chatId = chat?.get("id")?.jsonPrimitive?.longOrNull ?: 0L,
                chatType = chat?.get("type")?.jsonPrimitive?.contentOrNull ?: "",
                messageThreadId = m["message_thread_id"]?.jsonPrimitive?.longOrNull,
                fromId = from?.get("id")?.jsonPrimitive?.longOrNull ?: 0L,
                fromIsBot = from?.get("is_bot")?.jsonPrimitive?.booleanOrNull == true,
                fromName = listOfNotNull(
                    from?.get("first_name")?.jsonPrimitive?.contentOrNull,
                    from?.get("last_name")?.jsonPrimitive?.contentOrNull
                ).joinToString(" ").ifBlank { from?.get("username")?.jsonPrimitive?.contentOrNull ?: "" },
                text = m["text"]?.jsonPrimitive?.contentOrNull ?: ""
            )
        }
        return BaleUpdate(updateId, msg)
    }

    companion object {
        const val BASE_URL = "https://tapi.bale.ai"
    }
}
