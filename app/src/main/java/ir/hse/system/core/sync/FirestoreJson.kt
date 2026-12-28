package ir.hse.system.core.sync

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** تبدیل امن بین JSON (kotlinx) و Map سازگار با Firestore */

fun anyToJsonElement(v: Any?): JsonElement = when (v) {
    null -> JsonPrimitive("")
    is String -> JsonPrimitive(v)
    is Boolean -> JsonPrimitive(v)
    is Long -> JsonPrimitive(v)
    is Int -> JsonPrimitive(v)
    is Double -> JsonPrimitive(v)
    is Float -> JsonPrimitive(v)
    is List<*> -> JsonArray(v.map { anyToJsonElement(it) })
    is Map<*, *> -> JsonObject((v as Map<String, Any?>).mapValues { anyToJsonElement(it.value) })
    else -> JsonPrimitive(v.toString())
}

fun mapToJsonObject(map: Map<String, Any?>): JsonObject =
    JsonObject(map.mapValues { anyToJsonElement(it.value) })

fun JsonObject.toFirestoreMap(): Map<String, Any?> = buildMap {
    for ((k, v) in this@toFirestoreMap) {
        val value: Any? = when (v) {
            is JsonPrimitive -> when {
                v.isString -> v.content
                v.content == "true" -> true
                v.content == "false" -> false
                v.content.contains('.') && v.content.toDoubleOrNull() != null -> v.content.toDouble()
                v.content.toLongOrNull() != null -> v.content.toLong()
                else -> v.content
            }
            is JsonObject -> v.toFirestoreMap()
            is JsonArray -> v.map { el ->
                when (el) {
                    is JsonObject -> el.toFirestoreMap()
                    is JsonPrimitive -> if (el.isString) el.content else (el.content.toLongOrNull() ?: el.content)
                    else -> el.toString()
                }
            }
            else -> v.toString()
        }
        put(k, value)
    }
}

fun setJsonField(json: String, field: String, value: String): String {
    return try {
        val obj = syncJson.parseToJsonElement(json).jsonObject.toMutableMap()
        obj[field] = JsonPrimitive(value)
        syncJson.encodeToString(JsonObject.serializer(), JsonObject(obj))
    } catch (e: Exception) {
        json
    }
}
