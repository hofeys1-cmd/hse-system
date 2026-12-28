package ir.hse.system.core.sync

import android.net.Uri
import android.util.Log
import ir.hse.system.core.data.db.HseDatabase
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.tasks.await
import java.io.File

/**
 * همگام‌سازی فایل‌های پیوست (تصویر و PDF) با Firebase Storage
 *
 * هر رکورد دو فیلد برای هر پیوست دارد: مسیر محلی (file_path) و مسیر ابری (file_url).
 * در زمان ارسال رکورد، اگر فایل محلی هنوز آپلود نشده باشد ابتدا آپلود و سپس رکورد ارسال می‌شود.
 * سایر دستگاه‌ها فایل را از مسیر ابری دریافت می‌کنند.
 */
object FileSync {
    private const val MAX_BYTES = 15L * 1024 * 1024

    /** آپلود فایل‌های محلی موجود در payload و درج مسیر ابری آن‌ها */
    suspend fun preparePayload(payload: JsonObject, collection: String, entityId: String): JsonObject {
        var obj = payload
        obj = uploadSingle(obj, "imagePath", "imageUrl", collection, entityId, "image")
        obj = uploadSingle(obj, "filePath", "fileUrl", collection, entityId, "file")
        obj = uploadList(obj, "imagePathsJson", "imageUrlsJson", collection, entityId)
        return obj
    }

    private suspend fun uploadSingle(
        obj: JsonObject, pathKey: String, urlKey: String, collection: String, entityId: String, prefix: String
    ): JsonObject {
        val prim = obj[pathKey] as? JsonPrimitive ?: return obj
        if (!prim.isString) return obj
        val path = prim.content
        val existingPrim = obj[urlKey] as? JsonPrimitive
        if (path.isBlank() || (existingPrim?.content?.isNotBlank() == true)) return obj
        val url = upload(File(path), "$collection/$entityId/$prefix-${File(path).name}") ?: return obj
        return JsonObject(obj + (urlKey to JsonPrimitive(url)))
    }

    private suspend fun uploadList(
        obj: JsonObject, pathsKey: String, urlsKey: String, collection: String, entityId: String
    ): JsonObject {
        val pathsJsonPrim = obj[pathsKey] as? JsonPrimitive ?: return obj
        if (!pathsJsonPrim.isString) return obj
        val paths = try {
            syncJson.decodeFromString(ListSerializer(String.serializer()), pathsJsonPrim.content)
        } catch (e: Exception) {
            return obj
        }
        if (paths.isEmpty() || paths.any { it.isBlank() }) return obj
        val urls = mutableListOf<String>()
        paths.forEachIndexed { i, p ->
            urls += upload(File(p), "$collection/$entityId/img-$i-${File(p).name}") ?: return obj
        }
        return JsonObject(
            obj + (urlsKey to JsonPrimitive(syncJson.encodeToString(ListSerializer(String.serializer()), urls)))
        )
    }

    private suspend fun upload(file: File, remotePath: String): String? {
        if (!file.exists() || file.length() > MAX_BYTES) return null
        val storage = Cloud.storage ?: return null
        val uid = Cloud.auth?.currentUser?.uid ?: return null
        val path = "files/$uid/$remotePath"
        val ref = storage.reference.child(path)
        ref.putFile(Uri.fromFile(file)).await()
        return path
    }

    /**
     * دریافت فایل ابری به کش محلی برای نمایش در سایر دستگاه‌ها
     * @param cloudPath مسیر در Firebase Storage
     */
    suspend fun fetchToCache(context: android.content.Context, cloudPath: String, fileName: String): File? {
        if (cloudPath.isBlank() || !Cloud.configured) return null
        val dir = File(context.cacheDir, "downloads").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val target = File(dir, "${cloudPath.hashCode()}_$safeName")
        if (target.exists() && target.length() > 0) return target
        return try {
            Cloud.storage?.getReference(cloudPath)?.getFile(target)?.await()
            target
        } catch (e: Exception) {
            null
        }
    }
}
