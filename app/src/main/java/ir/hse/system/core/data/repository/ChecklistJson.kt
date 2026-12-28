package ir.hse.system.core.data.repository

import ir.hse.system.core.data.db.ChecklistAnswer
import ir.hse.system.core.sync.syncJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** ابزار سریال‌سازی پاسخ‌ها و آیتم‌های چک‌لیست */
object ChecklistJson {
    private val itemsSerializer = ListSerializer(String.serializer())
    private val answersSerializer = ListSerializer(ChecklistAnswer.serializer())

    fun encodeItems(items: List<String>): String = syncJson.encodeToString(itemsSerializer, items)
    fun encodeStrings(values: List<String>): String = syncJson.encodeToString(itemsSerializer, values)
    fun encodeAnswers(answers: List<ChecklistAnswer>): String = syncJson.encodeToString(answersSerializer, answers)
    fun decodeItems(json: String): List<String> = try { syncJson.decodeFromString(itemsSerializer, json) } catch (e: Exception) { emptyList() }
    fun decodeStrings(json: String): List<String> = decodeItems(json)
    fun decodeAnswers(json: String): List<ChecklistAnswer> = try { syncJson.decodeFromString(answersSerializer, json) } catch (e: Exception) { emptyList() }
}
