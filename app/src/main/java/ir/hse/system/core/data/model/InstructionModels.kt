package ir.hse.system.core.data.model

/** وضعیت چرخه تأیید دستورالعمل */
enum class InstructionStatus(val fa: String) {
    DRAFT("پیش‌نویس"),
    PENDING("در انتظار تأیید"),
    APPROVED("تأیید و منتشر شده");

    companion object {
        fun from(name: String?): InstructionStatus = entries.firstOrNull { it.name == name } ?: DRAFT
    }
}

/** ورودی فرم دستورالعمل مطابق قالب مستندات (Document Template) */
data class InstructionInput(
    val code: String,
    val title: String,
    val category: String,
    val docVersion: String,
    val validUntil: Long,
    val keywords: String,
    val summary: String,
    val purpose: String,
    val scope: String,
    val referencesText: String,
    val definitionsText: String,
    val responsibilitiesText: String,
    val procedureText: String,
    val attachmentsText: String,
    val revisionNote: String
)
