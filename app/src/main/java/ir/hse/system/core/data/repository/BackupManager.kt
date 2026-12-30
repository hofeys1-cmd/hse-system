package ir.hse.system.core.data.repository

import android.content.Context
import ir.hse.system.core.data.db.HseDatabase
import ir.hse.system.core.data.db.Syncable
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.core.sync.Collections
import ir.hse.system.core.sync.syncJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * پشتیبان‌گیری و بازیابی اطلاعات محلی (فایل ZIP با JSON همه جدول‌ها)
 * - پشتیبان: همه مجموعه‌های همگام‌شونده به‌صورت JSON
 * - بازیابی: ادغام رکوردها با اولویت نسخه جدیدتر (جلوگیری از حذف ناخواسته)
 */
class BackupManager(private val context: Context, private val db: HseDatabase) {

    private val collections = ir.hse.system.core.sync.SyncRegistry.all(db)

    fun backupDir(): File = File(context.getExternalFilesDir(null) ?: context.filesDir, "backups").apply { mkdirs() }

    /** ساخت فایل پشتیبان ZIP و برگرداندن مسیر آن */
    suspend fun createLocalBackup(): String {
        val dir = backupDir()
        val stamp = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
            .withZone(java.time.ZoneId.systemDefault()).format(Instant.now())
        val file = File(dir, "hse_backup_$stamp.zip")

        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            for (collection in collections) {
                // پشتیبان محلی کاربران شامل هش نمک‌دار رمز است؛ این داده هرگز به ابر ارسال نمی‌شود
                // (UserCollection.serialize هنگام همگام‌سازی، هش و نمک را حذف می‌کند).
                val items: List<Syncable> =
                    if (collection.name == Collections.USERS) db.userDao().all()
                    else collection.allLocal()
                val arr = buildJsonArrayFrom(items.map { entity ->
                    val json = if (entity is UserEntity) syncJson.encodeToString(UserEntity.serializer(), entity)
                    else collection.serialize(entity)
                    syncJson.parseToJsonElement(json).jsonObject
                })
                if (arr.isNotEmpty()) {
                    zip.putNextEntry(ZipEntry("${collection.name}.json"))
                    zip.write(syncJson.encodeToString(JsonObject.serializer(), arr).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
            zip.putNextEntry(ZipEntry("meta.json"))
            val meta = buildJsonObject {
                put("createdAt", System.currentTimeMillis())
                put("app", "ir.hse.system")
                put("version", 1)
            }
            zip.write(syncJson.encodeToString(JsonObject.serializer(), meta).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        // نگهداری حداکثر ۱۰ پشتیبان اخیر
        dir.listFiles()?.filter { it.name.startsWith("hse_backup_") }
            ?.sortedByDescending { it.name }?.drop(10)?.forEach { it.delete() }
        return file.absolutePath
    }

    /** بازیابی از فایل پشتیبان: ادغام با رکوردهای محلی بر اساس updatedAt */
    suspend fun restoreFromBackup(zipPath: String): Pair<Boolean, String> {
        val file = File(zipPath)
        if (!file.exists()) return false to "فایل پشتیبان یافت نشد"
        return try {
            var restored = 0
            var skipped = 0
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.endsWith(".json") && entry.name != "meta.json") {
                        val collection = collections.firstOrNull { it.name == entry.name.removeSuffix(".json") }
                        if (collection != null) {
                            val text = zip.readBytes().toString(Charsets.UTF_8)
                            val items = try {
                                syncJson.decodeFromJsonElement(
                                    kotlinx.serialization.json.JsonObject.serializer(),
                                    syncJson.parseToJsonElement(text).jsonObject
                                )["items"]?.jsonArray ?: JsonArray(emptyList())
                            } catch (e: Exception) {
                                JsonArray(emptyList())
                            }
                            for (element in items) {
                                val remote = collection.deserialize(element.toString()) ?: continue
                                val local = collection.localById(remote.id)
                                if (local == null || remote.updatedAt > local.updatedAt) {
                                    collection.upsertAllRemote(listOf(remote))
                                    restored++
                                } else {
                                    skipped++
                                }
                            }
                        }
                    }
                    entry = zip.nextEntry
                }
            }
            true to "بازیابی انجام شد: $restored رکورد جدید" + if (skipped > 0) "، $skipped رکورد محلی جدیدتر حفظ شد" else ""
        } catch (e: Exception) {
            false to (e.message ?: "خطای بازیابی")
        }
    }

    /** فهرست پشتیبان‌های موجود (جدیدترین اول) */
    fun listBackups(): List<File> =
        backupDir().listFiles()?.filter { it.name.startsWith("hse_backup_") && it.extension == "zip" }
            ?.sortedByDescending { it.name } ?: emptyList()

    private fun buildJsonArrayFrom(items: List<JsonObject>): JsonObject = buildJsonObject {
        put("items", JsonArray(items))
    }
}
