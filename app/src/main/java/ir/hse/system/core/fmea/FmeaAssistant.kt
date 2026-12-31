package ir.hse.system.core.fmea

import ir.hse.system.core.data.model.FmeaRiskType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** حالت عملکرد همیار هوشمند FMEA */
enum class FmeaAiMode(val fa: String) {
    OFFLINE("همیار آفلاین داخلی"),
    FREE_ONLINE("هوش مصنوعی رایگان آنلاین"),
    CUSTOM("سرویس دلخواه (سازگار با OpenAI)");

    companion object {
        fun from(name: String?): FmeaAiMode = entries.firstOrNull { it.name == name } ?: OFFLINE
    }
}

/**
 * تنظیمات همیار هوشمند؛ فقط به‌صورت محلی روی همین دستگاه (DataStore) ذخیره می‌شود
 * و هرگز به Firestore ارسال یا همگام‌سازی نمی‌شود.
 */
data class FmeaAiConfig(
    val mode: String = FmeaAiMode.OFFLINE.name,
    val endpoint: String = FmeaAssistant.FREE_ENDPOINT,
    val model: String = FmeaAssistant.FREE_MODEL,
    val apiKey: String = ""
) {
    val modeEnum: FmeaAiMode get() = FmeaAiMode.from(mode)
}

/** ورودی تحلیل از فرم کاربر */
data class FmeaAiInput(
    val worksheetNo: String = "",
    val processStep: String = "",
    val equipment: String = "",
    val function: String = "",
    val failureMode: String = "",
    val failureEffect: String = "",
    val failureCause: String = "",
    val riskTypes: List<String> = emptyList(),
    val severity: Int = 0,
    val occurrence: Int = 0,
    val detection: Int = 0,
    val preventionControl: String = "",
    val detectionControl: String = "",
    val aspectCategory: String = "",
    val environmentalAspect: String = "",
    val environmentalImpact: String = "",
    val remarks: String = ""
)

/** پیشنهاد ساختاریافته همیار (آفلاین یا آنلاین) برای بازبینی و اعمال توسط کاربر */
data class FmeaAiSuggestion(
    val source: String,
    val sourceLabel: String,
    val riskTypes: List<String>,
    val failureMode: String,
    val failureEffect: String,
    val failureCause: String,
    val severity: Int,
    val occurrence: Int,
    val detection: Int,
    val preventionControl: String,
    val detectionControl: String,
    val recommendedAction: String,
    val responsibleRole: String,
    val targetDays: Int,
    val aspectCategory: String,
    val environmentalAspect: String,
    val environmentalImpact: String,
    val environmentalSignificant: Boolean,
    val environmentalCriteria: String,
    val severityRationale: String,
    val occurrenceRationale: String,
    val detectionRationale: String,
    val note: String
) {
    val actionPriority: ir.hse.system.core.data.model.ActionPriority
        get() = FmeaScoring.actionPriority(severity, occurrence, detection)
    val rpn: Int get() = FmeaScoring.rpn(severity, occurrence, detection)
}

sealed class FmeaAiOutcome {
    data class Success(val suggestion: FmeaAiSuggestion) : FmeaAiOutcome()
    data class Failure(val message: String) : FmeaAiOutcome()
}

/** تجزیه پاسخ JSON مدل و تبدیل به پیشنهاد معتبر (قابل آزمون به‌صورت واحد) */
internal object FmeaAiParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** استخراج متن محتوا از پاسخ سازگار با OpenAI (یا JSON خام) */
    fun extractContent(raw: String): String {
        val trimmed = raw.trim()
        val root = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull()
        if (root != null) {
            val choices = root["choices"] as? JsonArray
            val content = (choices?.firstOrNull() as? JsonObject)
                ?.get("message")?.let { it as? JsonObject }
                ?.get("content")?.let { it as? JsonPrimitive }?.contentOrNull
            if (!content.isNullOrBlank()) return content
            if (root["failureMode"] != null || root["severity"] != null) return trimmed
        }
        return trimmed
    }

    /** جداسازی اولین شیء JSON از متن (حذف بلوک‌های Markdown و متن اضافه) */
    fun extractJsonObject(text: String): String? {
        var cleaned = text.trim()
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.removePrefix("```json").removePrefix("```JSON").removePrefix("```").trim()
            val fenceEnd = cleaned.lastIndexOf("```")
            if (fenceEnd >= 0) cleaned = cleaned.substring(0, fenceEnd).trim()
        }
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return cleaned.substring(start, end + 1)
    }

    fun parse(content: String, sourceLabel: String, input: FmeaAiInput): FmeaAiSuggestion? {
        val jsonText = extractJsonObject(extractContent(content)) ?: return null
        val obj = runCatching { json.parseToJsonElement(jsonText).jsonObject }.getOrNull() ?: return null

        fun str(key: String): String = (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
        fun int(key: String, def: Int): Int = (obj[key] as? JsonPrimitive)?.let {
            it.intOrNull ?: it.content.trim().toIntOrNull()
        } ?: def
        fun bool(key: String): Boolean? = (obj[key] as? JsonPrimitive)?.let {
            it.booleanOrNull ?: it.content.trim().lowercase().toBooleanStrictOrNull()
        }

        val rawTypes = (obj["riskTypes"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
        val riskTypes = rawTypes.mapNotNull { FmeaRiskType.from(it.trim().uppercase())?.name }.distinct()
            .ifEmpty { input.riskTypes.filter { FmeaRiskType.from(it) != null } }
            .ifEmpty { listOf(FmeaRiskType.SAFETY.name) }

        val severity = int("severity", 0).takeIf { it in 1..10 } ?: input.severity.takeIf { it in 1..10 } ?: 5
        val occurrence = int("occurrence", 0).takeIf { it in 1..10 } ?: input.occurrence.takeIf { it in 1..10 } ?: 4
        val detection = int("detection", 0).takeIf { it in 1..10 } ?: input.detection.takeIf { it in 1..10 } ?: 5

        val failureMode = str("failureMode").ifBlank { input.failureMode }
        val failureEffect = str("failureEffect").ifBlank { input.failureEffect }
        val failureCause = str("failureCause").ifBlank { input.failureCause }
        if (failureMode.isBlank() && failureEffect.isBlank() && failureCause.isBlank()) return null

        val hasEnv = FmeaRiskType.ENVIRONMENT.name in riskTypes
        val significant = if (hasEnv) {
            bool("environmentalSignificant")
                ?: FmeaScoring.suggestedEnvironmentalSignificance(riskTypes, severity, occurrence)
        } else false
        val criteria = if (hasEnv) {
            str("environmentalCriteria").ifBlank {
                FmeaScoring.environmentalCriteriaText(riskTypes, severity, occurrence, significant)
            }
        } else ""

        return FmeaAiSuggestion(
            source = "AI",
            sourceLabel = sourceLabel,
            riskTypes = riskTypes,
            failureMode = failureMode,
            failureEffect = failureEffect,
            failureCause = failureCause,
            severity = severity,
            occurrence = occurrence,
            detection = detection,
            preventionControl = str("preventionControl").ifBlank { input.preventionControl },
            detectionControl = str("detectionControl").ifBlank { input.detectionControl },
            recommendedAction = str("recommendedAction"),
            responsibleRole = str("responsibleRole"),
            targetDays = int("targetDays", 30).coerceIn(1, 365),
            aspectCategory = if (hasEnv) str("aspectCategory") else "",
            environmentalAspect = if (hasEnv) str("environmentalAspect") else "",
            environmentalImpact = if (hasEnv) str("environmentalImpact") else "",
            environmentalSignificant = significant,
            environmentalCriteria = criteria,
            severityRationale = str("severityRationale"),
            occurrenceRationale = str("occurrenceRationale"),
            detectionRationale = str("detectionRationale"),
            note = str("note")
        )
    }
}

/**
 * همیار ارزیابی ریسک FMEA:
 * ۱) همیار آفلاین داخلی (دانشنامه صنعت فولاد) — همیشه و بدون اینترنت.
 * ۲) هوش مصنوعی رایگان آنلاین (Pollinations، بدون کلید و ثبت‌نام) — با اعلام شفاف ارسال متن به سرویس بیرونی.
 * ۳) سرویس دلخواه سازگار با OpenAI (آدرس/مدل/کلید فقط روی دستگاه کاربر).
 * در صورت خطای شبکه یا پاسخ نامعتبر، به‌صورت خودکار پیشنهاد همیار آفلاین با ذکر دلیل ارائه می‌شود.
 */
object FmeaAssistant {
    const val FREE_ENDPOINT = "https://text.pollinations.ai/openai"
    const val FREE_MODEL = "openai"
    const val CUSTOM_DEFAULT_ENDPOINT = "https://api.openai.com/v1/chat/completions"
    const val CUSTOM_DEFAULT_MODEL = "gpt-4o-mini"

    fun defaultConfig(mode: FmeaAiMode): FmeaAiConfig = when (mode) {
        FmeaAiMode.OFFLINE -> FmeaAiConfig(mode = mode.name, endpoint = FREE_ENDPOINT, model = FREE_MODEL, apiKey = "")
        FmeaAiMode.FREE_ONLINE -> FmeaAiConfig(mode = mode.name, endpoint = FREE_ENDPOINT, model = FREE_MODEL, apiKey = "")
        FmeaAiMode.CUSTOM -> FmeaAiConfig(mode = mode.name, endpoint = CUSTOM_DEFAULT_ENDPOINT, model = CUSTOM_DEFAULT_MODEL, apiKey = "")
    }

    fun offline(input: FmeaAiInput): FmeaAiSuggestion = FmeaKnowledgeBase.suggest(input)

    internal fun systemPrompt(): String =
        "تو «همیار ارزیابی ریسک FMEA» برای مجتمع فولاد بافق (MISCO) هستی؛ متخصص ارشد ایمنی، بهداشت و محیط زیست (HSE) " +
            "و ارزیابی ریسک در صنعت فولاد. وظیفه تو تکمیل و بهبود تحلیل حالت خرابی و اثر آن (FMEA) مطابق " +
            "AIAG-VDA FMEA Handbook 2019، IEC 60812:2018، ISO 31000، ISO 45001 و ISO 14001 است و باید هر سه حوزه " +
            "ایمنی، بهداشت و محیط زیست را در نظر بگیری.\n" +
            "قواعد:\n" +
            "- شدت (severity)، وقوع (occurrence) و کشف (detection) اعداد صحیح ۱ تا ۱۰ هستند (۱۰ بدترین/بیشترین).\n" +
            "- حداقل حوزه‌های ریسک مرتبط را در riskTypes از میان SAFETY (ایمنی)، HEALTH (بهداشت)، ENVIRONMENT (محیط زیست) بنویس.\n" +
            "- اگر محیط زیست مرتبط است، جنبه زیست‌محیطی (فعالیت/محصول/خدمت در تعامل با محیط)، پیامد زیستمحیطی و دسته آن را " +
            "از میان «انتشار به هوا، پساب، پسماند، مصرف منابع (آب/انرژی/مواد)، آلودگی خاک، سروصدا و ارتعاش، تنوع زیستی و فضای سبز، " +
            "مواد خطرناک و شیمیایی» بنویس و اهمیت آن را طبق ISO 14001 (S>=7 یا S>=4 و O>=6) تعیین کن.\n" +
            "- اقدام اصلاحی باید بر سلسله‌مراتب کنترل (حذف، جایگزینی، کنترل مهندسی، کنترل اداری، تجهیزات حفاظت فردی) و " +
            "کاهش علت یا بهبود کشف تمرکز کند.\n" +
            "- مقادیر موجود کاربر را حفظ و تکمیل کن؛ اگر امتیازی را اصلاح می‌کنی دلیل آن را در فیلدهای rationale بنویس.\n" +
            "- پاسخ را فقط به‌صورت یک شیء JSON معتبر و بدون Markdown یا متن اضافه برگردان.\n" +
            "ساختار JSON: {\"riskTypes\":[\"SAFETY\"],\"failureMode\":\"...\",\"failureEffect\":\"...\",\"failureCause\":\"...\"," +
            "\"severity\":1,\"occurrence\":1,\"detection\":1,\"severityRationale\":\"...\",\"occurrenceRationale\":\"...\"," +
            "\"detectionRationale\":\"...\",\"preventionControl\":\"...\",\"detectionControl\":\"...\",\"recommendedAction\":\"...\"," +
            "\"responsibleRole\":\"...\",\"targetDays\":30,\"aspectCategory\":\"\",\"environmentalAspect\":\"\"," +
            "\"environmentalImpact\":\"\",\"environmentalSignificant\":false,\"environmentalCriteria\":\"\",\"note\":\"...\"}"

    internal fun userPrompt(input: FmeaAiInput): String = buildString {
        appendLine("اطلاعات ردیف FMEA برای تحلیل و تکمیل:")
        fun line(label: String, value: String) { if (value.isNotBlank()) appendLine("$label: $value") }
        line("شماره کاربرگ", input.worksheetNo)
        line("گام فرایند / واحد", input.processStep)
        line("تجهیز", input.equipment)
        line("وظیفه / کارکرد", input.function)
        line("حالت خرابی", input.failureMode)
        line("اثر خرابی", input.failureEffect)
        line("علت خرابی", input.failureCause)
        if (input.riskTypes.isNotEmpty()) {
            val fa = input.riskTypes.mapNotNull { FmeaRiskType.from(it)?.fa }
            if (fa.isNotEmpty()) appendLine("حوزه‌های ریسک انتخاب‌شده: ${fa.joinToString("، ")}")
        }
        if (input.severity in 1..10) appendLine("شدت فعلی: ${input.severity}")
        if (input.occurrence in 1..10) appendLine("وقوع فعلی: ${input.occurrence}")
        if (input.detection in 1..10) appendLine("کشف فعلی: ${input.detection}")
        line("کنترل پیشگیرانه فعلی", input.preventionControl)
        line("کنترل کشفی فعلی", input.detectionControl)
        line("دسته جنبه زیست‌محیطی", input.aspectCategory)
        line("جنبه زیست‌محیطی", input.environmentalAspect)
        line("پیامد زیست‌محیطی", input.environmentalImpact)
        line("ملاحظات", input.remarks)
        appendLine()
        append("پیشنهاد کامل را در قالب JSON خواسته‌شده ارائه بده.")
    }

    suspend fun suggest(config: FmeaAiConfig, input: FmeaAiInput): FmeaAiOutcome {
        return when (config.modeEnum) {
            FmeaAiMode.OFFLINE -> FmeaAiOutcome.Success(offline(input))
            FmeaAiMode.FREE_ONLINE -> try {
                FmeaAiOutcome.Success(requestOnline(FREE_ENDPOINT, config.model.ifBlank { FREE_MODEL }, "", "هوش مصنوعی رایگان آنلاین", input))
            } catch (e: Exception) {
                FmeaAiOutcome.Success(fallback(input, e))
            }
            FmeaAiMode.CUSTOM -> try {
                val endpoint = config.endpoint.trim()
                if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) {
                    throw IOException("آدرس سرویس نامعتبر است (باید با https:// یا http:// شروع شود)")
                }
                val model = config.model.trim().ifBlank { CUSTOM_DEFAULT_MODEL }
                val label = "سرویس ${runCatching { URL(endpoint).host }.getOrDefault("دلخواه")}"
                FmeaAiOutcome.Success(requestOnline(endpoint, model, config.apiKey.trim(), label, input))
            } catch (e: Exception) {
                FmeaAiOutcome.Success(fallback(input, e))
            }
        }
    }

    private fun fallback(input: FmeaAiInput, error: Exception): FmeaAiSuggestion {
        val base = offline(input)
        return base.copy(
            note = base.note + " (ارتباط با سرویس آنلاین برقرار نشد: ${friendlyError(error)}؛ پیشنهاد جایگزین از همیار آفلاین ارائه شد.)"
        )
    }

    private fun friendlyError(e: Exception): String = when (e) {
        is UnknownHostException -> "عدم دسترسی به اینترنت یا سرویس"
        is SocketTimeoutException -> "مهلت پاسخ سرویس به پایان رسید"
        else -> e.message?.take(120)?.ifBlank { null } ?: "خطای ارتباطی"
    }

    private suspend fun requestOnline(
        endpoint: String, model: String, apiKey: String, sourceLabel: String, input: FmeaAiInput
    ): FmeaAiSuggestion = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("model", model)
            put("temperature", 0.2)
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "system"); put("content", systemPrompt()) })
                add(buildJsonObject { put("role", "user"); put("content", userPrompt(input)) })
            })
        }.toString()

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("کد پاسخ سرویس $code")
            FmeaAiParser.parse(text, sourceLabel, input)
                ?: throw IOException("پاسخ سرویس قابل تفسیر نبود")
        } finally {
            conn.disconnect()
        }
    }
}
