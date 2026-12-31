package ir.hse.system.core.sync

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage

/**
 * تشخیص حالت اجرا:
 * - اگر فایل google-services.json واقعی وجود داشته باشد Firebase مقداردهی می‌شود و برنامه در Cloud Mode اجرا می‌شود
 *   (همگام‌سازی بین همه گوشی‌ها).
 * - در غیر این صورت برنامه کاملاً مستقل و محلی (Local Mode) کار می‌کند.
 */
object Cloud {
    @Volatile
    var configured: Boolean = false
        private set

    /** Context برنامه برای ساخت نمونه‌های ثانویه FirebaseApp (ایجاد کاربر توسط مدیر) */
    @Volatile
    var appContext: Context? = null
        private set

    fun init(context: Context): Boolean {
        appContext = context.applicationContext
        configured = try {
            FirebaseApp.getApps(context).isNotEmpty() ||
                    FirebaseApp.initializeApp(context) != null
        } catch (e: Exception) {
            false
        }
        return configured
    }

    val auth: FirebaseAuth? get() = if (configured) FirebaseAuth.getInstance() else null

    val db: FirebaseFirestore? get() = if (configured) firestore else null

    val functions: FirebaseFunctions? get() = if (configured) FirebaseFunctions.getInstance() else null
    val storage: FirebaseStorage? get() = if (configured) FirebaseStorage.getInstance() else null
    val messaging: FirebaseMessaging? get() = if (configured) FirebaseMessaging.getInstance() else null

    /**
     * Room منبع حقیقت داده در حالت آفلاین است؛ بنابراین کش دیسک Firestore غیرفعال می‌شود
     * تا داده‌ها دوگانه ذخیره نشوند.
     */
    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(false)
                .build()
        }
    }
}
