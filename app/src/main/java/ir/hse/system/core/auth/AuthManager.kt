package ir.hse.system.core.auth

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import ir.hse.system.core.data.db.AccountRequestEntity
import ir.hse.system.core.data.db.ActivityLogEntity
import ir.hse.system.core.data.db.HseDatabase
import ir.hse.system.core.data.db.UserEntity
import ir.hse.system.core.data.model.RequestKind
import ir.hse.system.core.data.model.RequestStatus
import ir.hse.system.core.data.model.Role
import ir.hse.system.core.data.model.SyncState
import ir.hse.system.core.sync.Cloud
import ir.hse.system.core.sync.Collections
import ir.hse.system.core.sync.SyncEngine
import ir.hse.system.core.sync.mapToJsonObject
import ir.hse.system.core.sync.setJsonField
import ir.hse.system.core.sync.syncJson
import ir.hse.system.core.sync.toFirestoreMap
import ir.hse.system.core.util.PasswordHasher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.jsonObject
import java.util.UUID

/** نتیجه ورود */
sealed class LoginResult {
    data class Success(val user: UserEntity) : LoginResult()
    data class Failure(val message: String) : LoginResult()
}

/**
 * احراز هویت دوحالته
 *
 * Cloud Mode: ورود با Firebase Authentication؛ پروفایل از Firestore خوانده و در Room کش می‌شود.
 *             برای ورود آفلاین، هش رمز ورود موفق آخر به‌صورت محلی نگهداری می‌شود.
 * Local Mode: احراز هویت کاملاً محلی با PBKDF2.
 *
 * هش رمز هرگز به ابر ارسال نمی‌شود. در حالت ابری، حساب‌های Firebase Auth از طریق نمونه ثانویه
 * FirebaseApp ساخته می‌شوند و پروفایل کاربر مستقیماً در Firestore (طبق قوانین امنیتی) ثبت می‌شود؛
 * بنابراین تأیید حساب نیازی به Cloud Functions ندارد و روی پلن رایگان Spark هم کار می‌کند.
 */
class AuthManager(
    private val db: HseDatabase,
    private val session: SessionStore,
    private val syncEngine: SyncEngine
) {
    private val dao get() = db.userDao()

    /** ایجاد حساب مدیر اولیه در نخستین اجرا (فقط حالت محلی) */
    suspend fun ensureBootstrap() {
        if (Cloud.configured) return
        if (dao.count() > 0) return
        val salt = PasswordHasher.newSalt()
        val now = System.currentTimeMillis()
        dao.upsert(
            UserEntity(
                id = UUID.randomUUID().toString(),
                username = "admin",
                fullName = "مدیر سامانه",
                email = "admin@hse.local",
                role = Role.SUPER_ADMIN.name,
                passwordHash = PasswordHasher.hash(DEFAULT_ADMIN_PASSWORD, salt),
                passwordSalt = salt,
                mustChangePassword = true,
                createdAt = now,
                updatedAt = now,
                syncState = SyncState.SYNCED.name
            )
        )
        log(null, "ایجاد حساب مدیر اولیه", "حساب «admin» با نقش مدیر کل سیستم ساخته شد")
    }

    private enum class CloudSignIn { SUCCESS, WRONG_CREDENTIALS, NETWORK, ERROR }

    suspend fun login(identifier: String, password: String, remember: Boolean): LoginResult {
        val login = identifier.trim()
        val now = System.currentTimeMillis()

        if (Cloud.configured && Cloud.auth != null) {
            val email = resolveEmail(login)
            when (cloudSignIn(email, password)) {
                CloudSignIn.SUCCESS -> {
                    val firebaseUser = Cloud.auth!!.currentUser ?: return LoginResult.Failure("ورود انجام نشد")
                    val profile = fetchCloudProfile(firebaseUser.uid)
                    if (profile != null && !profile.enabled) {
                        Cloud.auth!!.signOut()
                        return LoginResult.Failure("حساب کاربری شما غیرفعال شده است")
                    }
                    val cached = dao.byId(firebaseUser.uid)
                    // بدون پروفایل تأییدشده (سند users در Firestore) ورود مجاز نیست
                    val baseProfile = profile ?: cached
                    if (baseProfile == null) {
                        Cloud.auth!!.signOut()
                        return LoginResult.Failure("حساب کاربری شما هنوز تأیید نشده است؛ اگر درخواست ثبت کرده‌اید منتظر تأیید مدیر کل سیستم باشید")
                    }
                    // ذخیره هش محلی رمز برای امکان ورود آفلاین در آینده
                    val salt = cached?.passwordSalt?.takeIf { it.isNotBlank() } ?: PasswordHasher.newSalt()
                    val localHash = PasswordHasher.hash(password, salt)
                    val local = baseProfile.copy(
                        passwordHash = localHash, passwordSalt = salt, lastLoginAt = now
                    )
                    dao.upsert(local)
                    // ثبت زمان آخرین ورود در ابر (بدون انتظار)
                    Cloud.db?.collection(Collections.USERS)?.document(local.id)
                        ?.update("lastLoginAt", now)
                    session.startSession(local.id, remember, local.username)
                    log(local, "ورود به سامانه", "ورود موفق (ابری)")
                    return LoginResult.Success(local)
                }
                CloudSignIn.WRONG_CREDENTIALS ->
                    return LoginResult.Failure("نام کاربری یا رمز عبور نادرست است")
                CloudSignIn.NETWORK, CloudSignIn.ERROR -> Unit // ادامه با احراز هویت محلی (ورود آفلاین)
            }
        }

        // احراز هویت محلی
        val user = dao.findByLogin(login)
            ?: return LoginResult.Failure("نام کاربری یا رمز عبور نادرست است")
        if (!PasswordHasher.verify(password, user.passwordSalt, user.passwordHash)) {
            if (Cloud.configured) {
                return LoginResult.Failure("اتصال به سرور برقرار نشد و این کاربر قبلاً روی این دستگاه وارد نشده است")
            }
            log(user, "ورود ناموفق", "رمز عبور نادرست")
            return LoginResult.Failure("نام کاربری یا رمز عبور نادرست است")
        }
        if (!user.enabled) return LoginResult.Failure("حساب کاربری شما غیرفعال شده است")
        val updated = user.copy(lastLoginAt = now)
        dao.upsert(updated)
        session.startSession(user.id, remember, user.username)
        log(updated, "ورود به سامانه", if (Cloud.configured) "ورود موفق (آفلاین)" else "ورود موفق")
        return LoginResult.Success(updated)
    }

    /** آخرین نام کاربری به‌خاطر سپرده‌شده روی این دستگاه */
    suspend fun rememberedUsername(): String = session.rememberedUsername.first()

    /** کاربری که ورود بیومتریک برایش روی این دستگاه فعال شده است */
    suspend fun biometricUserId(): String = session.biometricUserId.first()

    /** ثبت درخواست بازیابی رمز عبور (توسط کاربر در صفحه ورود؛ در صف بررسی مدیر کل سیستم) */
    suspend fun requestPasswordReset(identifier: String): String {
        val login = identifier.trim()
        if (!USERNAME_REGEX.matches(login)) {
            return "نام کاربری یا شماره موبایل را درست وارد کنید (فقط حروف لاتین، رقم، نقطه و زیرخط)"
        }
        val user = dao.findByLogin(login)
        val name = (user?.fullName ?: login).takeIf { it.length >= 3 } ?: "کاربر $login"
        db.logDao().insert(
            ActivityLogEntity(
                id = UUID.randomUUID().toString(),
                userId = user?.id ?: "guest",
                userName = name,
                action = "درخواست بازیابی رمز عبور",
                detail = "کاربر «$login» درخواست بازیابی رمز عبور ثبت کرد",
                timestamp = System.currentTimeMillis(),
                synced = false
            )
        )
        if (db.accountRequestDao().pendingByUsername(login) != null) {
            return "درخواست شما قبلاً ثبت شده و در انتظار بررسی مدیر کل سیستم است."
        }
        submitRequest(
            kind = RequestKind.PASSWORD_RESET,
            fullName = name,
            username = login,
            phone = user?.phone.orEmpty(),
            role = user?.let { Role.from(it.role) } ?: Role.USER,
            note = ""
        )
        return "درخواست شما برای مدیر کل سیستم ثبت شد. پس از بررسی، رمز موقت از طریق مدیر کل به شما اعلام می‌شود."
    }

    /** ثبت درخواست ایجاد حساب کاربری جدید (در صف بررسی مدیر کل سیستم) */
    suspend fun requestAccount(
        fullName: String, username: String, phone: String, requestedRole: Role, note: String
    ): Pair<Boolean, String> {
        val uname = username.trim()
        val name = fullName.trim()
        val mobile = phone.trim()
        val description = note.trim()
        if (name.length < 3) return false to "نام و نام خانوادگی را کامل وارد کنید"
        if (name.length > 80) return false to "نام و نام خانوادگی حداکثر ۸۰ کاراکتر است"
        if (!USERNAME_REGEX.matches(uname)) return false to "نام کاربری فقط با حروف لاتین، رقم، نقطه و زیرخط (حداقل ۳ کاراکتر)"
        if (mobile.length > 20) return false to "شماره موبایل معتبر نیست"
        if (description.length > 500) return false to "توضیح حداکثر ۵۰۰ کاراکتر است"
        if (requestedRole == Role.SUPER_ADMIN) return false to "این نقش فقط توسط مدیر کل سیستم قابل تعیین است"
        if (dao.findByLogin(uname) != null) {
            return false to "این نام کاربری قبلاً ثبت شده است؛ اگر رمز را فراموش کرده‌اید از «فراموشی رمز عبور» استفاده کنید"
        }
        if (db.accountRequestDao().pendingByUsername(uname) != null) {
            return false to "درخواست حساب برای این نام کاربری قبلاً ثبت شده و در انتظار بررسی مدیر کل سیستم است"
        }
        val detail = "نام: $name | نام کاربری: $uname | موبایل: ${mobile.ifBlank { "—" }} | نقش درخواستی: ${requestedRole.fa}" +
                (if (description.isBlank()) "" else " | توضیح: $description")
        db.logDao().insert(
            ActivityLogEntity(
                id = UUID.randomUUID().toString(),
                userId = "guest",
                userName = name,
                action = "درخواست حساب کاربری جدید",
                detail = detail,
                timestamp = System.currentTimeMillis(),
                synced = false
            )
        )
        submitRequest(RequestKind.ACCOUNT, name, uname, mobile, requestedRole, description)
        return true to "درخواست شما ثبت شد و برای مدیر کل سیستم ارسال شد. پس از تأیید مدیر کل، نام کاربری و رمز موقت به شما اعلام می‌شود."
    }

    /**
     * ثبت درخواست: ذخیره محلی + ارسال مستقیم به Firestore در حالت ابری.
     * درخواست از صفحه ورود (بدون ورود) ثبت می‌شود؛ اگر ارسال مستقیم ممکن نباشد، در صف ارسال قرار می‌گیرد.
     */
    private suspend fun submitRequest(
        kind: RequestKind, fullName: String, username: String, phone: String, role: Role, note: String
    ) {
        val now = System.currentTimeMillis()
        val request = AccountRequestEntity(
            id = UUID.randomUUID().toString(),
            kind = kind.name,
            fullName = fullName,
            username = username,
            phone = phone,
            requestedRole = role.name,
            note = note,
            status = RequestStatus.PENDING.name,
            createdAt = now,
            updatedAt = now,
            createdBy = username,
            syncState = if (Cloud.configured) SyncState.PENDING.name else SyncState.SYNCED.name
        )
        db.accountRequestDao().upsert(request)
        if (!Cloud.configured) return
        val collection = syncEngine.collection(Collections.ACCOUNT_REQUESTS) ?: return
        val firestore = Cloud.db
        if (firestore == null) {
            syncEngine.enqueueUpsert(collection, request, 0)
            return
        }
        val pushed = try {
            val payload = setJsonField(collection.serialize(request), "syncState", SyncState.SYNCED.name)
            firestore.collection(Collections.ACCOUNT_REQUESTS).document(request.id)
                .set(syncJson.parseToJsonElement(payload).jsonObject.toFirestoreMap()).await()
            true
        } catch (e: Exception) {
            false
        }
        if (pushed) {
            db.accountRequestDao().setSyncState(request.id, SyncState.SYNCED.name)
        } else {
            syncEngine.enqueueUpsert(collection, request, 0)
        }
    }

    /** ورود با اثر انگشت برای کاربری که قبلاً روی این دستگاه فعال کرده است */
    suspend fun loginWithBiometric(userId: String): LoginResult {
        val user = dao.byId(userId) ?: return LoginResult.Failure("کاربر یافت نشد")
        if (!user.enabled) return LoginResult.Failure("حساب کاربری شما غیرفعال شده است")
        val now = System.currentTimeMillis()
        val updated = user.copy(lastLoginAt = now)
        dao.upsert(updated)
        session.startSession(user.id, true, user.username)
        log(updated, "ورود به سامانه", "ورود با اثر انگشت")
        return LoginResult.Success(updated)
    }

    /** در حالت ابری نام کاربری به ایمیل حساب Firebase نگاشت می‌شود */
    private suspend fun resolveEmail(login: String): String {
        if (login.contains('@')) return login
        val byPhone = dao.findByLogin(login)
        return if (byPhone != null && byPhone.phone == login && byPhone.email.isNotBlank()) byPhone.email
        else "${login.lowercase()}@hse.local"
    }

    private suspend fun cloudSignIn(email: String, password: String): CloudSignIn = try {
        Cloud.auth!!.signInWithEmailAndPassword(email, password).await()
        CloudSignIn.SUCCESS
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        CloudSignIn.WRONG_CREDENTIALS
    } catch (e: FirebaseAuthInvalidUserException) {
        CloudSignIn.WRONG_CREDENTIALS
    } catch (e: FirebaseNetworkException) {
        CloudSignIn.NETWORK
    } catch (e: Exception) {
        CloudSignIn.ERROR
    }

    private suspend fun fetchCloudProfile(uid: String): UserEntity? {
        return try {
            val data = Cloud.db?.collection(Collections.USERS)?.document(uid)?.get()?.await()?.data ?: return null
            syncJson.decodeFromString(
                UserEntity.serializer(),
                syncJson.encodeToString(
                    kotlinx.serialization.json.JsonObject.serializer(), mapToJsonObject(data)
                )
            )
        } catch (e: Exception) {
            null
        }
    }

    suspend fun logout() {
        val userId = session.currentUserId()
        val user = userId?.let { dao.byId(it) }
        log(user, "خروج از سامانه", "")
        Cloud.auth?.signOut()
        session.endSession()
    }

    /** تغییر رمز توسط خود کاربر */
    suspend fun changePassword(userId: String, currentPassword: String, newPassword: String): Pair<Boolean, String> {
        val user = dao.byId(userId) ?: return false to "کاربر یافت نشد"
        if (newPassword.length < 6) return false to "رمز عبور جدید باید حداقل ۶ کاراکتر باشد"
        if (newPassword == currentPassword) return false to "رمز جدید باید با رمز فعلی متفاوت باشد"

        if (Cloud.configured) {
            val firebaseUser = Cloud.auth?.currentUser
                ?: return false to "نشست ابری منقضی شده است؛ دوباره با رمز عبور وارد شوید"
            try {
                firebaseUser.reauthenticate(
                    EmailAuthProvider.getCredential(user.email.ifBlank { "${user.username}@hse.local" }, currentPassword)
                ).await()
                firebaseUser.updatePassword(newPassword).await()
            } catch (e: FirebaseNetworkException) {
                return false to "برای تغییر رمز در حالت ابری به اینترنت نیاز است"
            } catch (e: Exception) {
                return false to "رمز عبور فعلی نادرست است"
            }
        } else if (!PasswordHasher.verify(currentPassword, user.passwordSalt, user.passwordHash)) {
            return false to "رمز عبور فعلی نادرست است"
        }

        val salt = PasswordHasher.newSalt()
        dao.updatePassword(userId, PasswordHasher.hash(newPassword, salt), salt, false, System.currentTimeMillis())
        if (Cloud.configured) {
            Cloud.db?.collection(Collections.USERS)?.document(userId)?.update("mustChangePassword", false)
        }
        log(user, "تغییر رمز عبور", "")
        return true to "رمز عبور با موفقیت تغییر کرد"
    }

    /** بازیابی رمز توسط مدیر: رمز موقت ۶ رقمی صادر می‌کند */
    suspend fun resetPassword(byAdmin: UserEntity, user: UserEntity): Pair<String, String> {
        val temp = (100000..999999).random().toString()
        if (Cloud.configured) {
            val (ok, serverError) = callFunctionDetailed(
                "resetUserPassword", mapOf("id" to user.id, "password" to temp)
            )
            if (!ok) {
                val message = if (serverError.contains("مستقر نشده")) {
                    "تغییر رمز کاربر دیگر در پلن رایگان Firebase (Spark) به Cloud Functions نیاز دارد که فعال نیست. " +
                            "راه‌حل: در Firebase Console → Authentication کاربر «${user.username}@hse.local» را باز کنید و رمز را دستی تغییر دهید، " +
                            "یا کاربر با نام کاربری جدید درخواست حساب ثبت کند."
                } else serverError
                return "" to message
            }
        }
        val salt = PasswordHasher.newSalt()
        dao.updatePassword(user.id, PasswordHasher.hash(temp, salt), salt, true, System.currentTimeMillis())
        log(byAdmin, "بازیابی رمز عبور", "رمز موقت برای «${user.fullName}» صادر شد")
        return temp to ""
    }

    /**
     * ایجاد کاربر توسط مدیر
     * در حالت ابری: حساب Firebase Auth با نمونه ثانویه ساخته می‌شود (نشست مدیر قطع نمی‌شود)،
     * سپس پروفایل بدون هیچ فیلد رمزی در Firestore نوشته می‌شود؛ بدون نیاز به Cloud Functions.
     */
    suspend fun createUser(
        byAdmin: UserEntity,
        username: String, fullName: String, phone: String,
        role: Role, password: String, mustChange: Boolean
    ): Pair<Boolean, String> {
        val uname = username.trim()
        when {
            !USERNAME_REGEX.matches(uname) -> return false to "نام کاربری فقط با حروف لاتین، رقم، نقطه و زیرخط (حداقل ۳ کاراکتر)"
            fullName.isBlank() -> return false to "نام و نام خانوادگی الزامی است"
            fullName.trim().length > 80 -> return false to "نام و نام خانوادگی حداکثر ۸۰ کاراکتر است"
            phone.trim().length > 20 -> return false to "شماره موبایل معتبر نیست"
            password.length < 6 -> return false to "رمز عبور باید حداقل ۶ کاراکتر باشد"
            dao.findByLogin(uname) != null -> return false to "نام کاربری تکراری است"
            phone.isNotBlank() && dao.findByLogin(phone.trim()) != null -> return false to "این شماره موبایل قبلاً ثبت شده است"
        }
        if (role == Role.SUPER_ADMIN && Role.from(byAdmin.role) != Role.SUPER_ADMIN) {
            return false to "فقط مدیر کل سیستم می‌تواند مدیر کل تعریف کند"
        }

        val now = System.currentTimeMillis()
        val baseUser = UserEntity(
            id = UUID.randomUUID().toString(),
            username = uname,
            fullName = fullName.trim(),
            phone = phone.trim(),
            email = "$uname@hse.local",
            role = role.name,
            mustChangePassword = mustChange,
            createdAt = now,
            updatedAt = now,
            createdBy = byAdmin.id,
            syncState = SyncState.SYNCED.name
        )

        if (Cloud.configured) {
            val (uid, authError) = createCloudAuthUser(baseUser.email, password)
            if (uid == null) return false to authError.ifBlank { "ایجاد حساب در سرور انجام نشد" }
            val cloudUser = baseUser.copy(id = uid)
            val saveError = writeCloudUser(cloudUser)
            if (saveError.isNotBlank()) return false to saveError
            dao.upsert(cloudUser)
        } else {
            val salt = PasswordHasher.newSalt()
            dao.upsert(baseUser.copy(passwordHash = PasswordHasher.hash(password, salt), passwordSalt = salt))
        }
        log(byAdmin, "ایجاد کاربر", "کاربر «${baseUser.fullName}» با نقش ${role.fa} ایجاد شد")
        return true to ""
    }

    /** ساخت حساب در Firebase Auth با نمونه ثانویه تا نشست مدیر کل سیستم دست‌نخورده بماند */
    private suspend fun createCloudAuthUser(email: String, password: String): Pair<String?, String> {
        val context = Cloud.appContext ?: return null to "پیکربندی سرور در دسترس نیست"
        val secondaryApp: FirebaseApp = try {
            FirebaseApp.getInstance(SECONDARY_APP)
        } catch (e: IllegalStateException) {
            try {
                FirebaseApp.initializeApp(context, FirebaseApp.getInstance().options, SECONDARY_APP)
                    ?: return null to "پیکربندی سرور در دسترس نیست"
            } catch (e2: Exception) {
                return null to "پیکربندی سرور در دسترس نیست"
            }
        }
        val auth = FirebaseAuth.getInstance(secondaryApp)
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid
            runCatching { auth.signOut() }
            if (uid.isNullOrBlank()) null to "ایجاد حساب در سرور انجام نشد" else uid to ""
        } catch (e: FirebaseAuthUserCollisionException) {
            null to "این نام کاربری در سرور Firebase قبلاً ثبت شده است"
        } catch (e: FirebaseAuthWeakPasswordException) {
            null to "رمز عبور باید حداقل ۶ کاراکتر باشد"
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            null to "نام کاربری برای ثبت در سرور معتبر نیست"
        } catch (e: FirebaseAuthException) {
            null to when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "ورود با ایمیل/رمز در Firebase Authentication فعال نیست؛ در کنسول Firebase بخش Authentication → Sign-in method گزینه Email/Password را فعال کنید"
                "ERROR_API_NOT_AVAILABLE", "ERROR_INTERNAL_ERROR" ->
                    "سرویس احراز هویت Firebase در دسترس نیست؛ اتصال اینترنت را بررسی کنید"
                else -> "خطای سرور احراز هویت: ${e.message ?: e.errorCode}"
            }
        } catch (e: FirebaseNetworkException) {
            null to "ارتباط با سرور برقرار نشد؛ اتصال اینترنت را بررسی کنید"
        } catch (e: Exception) {
            null to "ایجاد حساب روی سرور انجام نشد؛ اتصال اینترنت را بررسی کنید"
        }
    }

    /**
     * ثبت سند پروفایل کاربر در Firestore (بدون فیلدهای رمز).
     * در صورت خطای موقت شبکه، از صف همگام‌سازی ارسال می‌شود؛ خطای قوانین امنیتی برگردانده می‌شود.
     */
    private suspend fun writeCloudUser(user: UserEntity): String {
        val firestore = Cloud.db ?: return ""
        val collection = syncEngine.collection(Collections.USERS) ?: return "خطای داخلی همگام‌سازی کاربران"
        return try {
            val payload = collection.serialize(user)
            firestore.collection(Collections.USERS).document(user.id)
                .set(syncJson.parseToJsonElement(payload).jsonObject.toFirestoreMap()).await()
            ""
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                "قوانین امنیتی Firestore اجازه ثبت پروفایل کاربر را ندادند؛ قوانین جدید (firestore.rules) را مستقر کنید"
            } else {
                syncEngine.enqueueUpsert(collection, user, 0)
                ""
            }
        } catch (e: Exception) {
            syncEngine.enqueueUpsert(collection, user, 0)
            ""
        }
    }

    suspend fun setUserEnabled(byAdmin: UserEntity, user: UserEntity, enabled: Boolean): Boolean {
        if (user.id == byAdmin.id && !enabled) return false
        val now = System.currentTimeMillis()
        if (Cloud.configured && !updateCloudUser(user.id, mapOf("enabled" to enabled), now)) {
            return false
        }
        dao.setEnabled(user.id, enabled, now)
        log(byAdmin, if (enabled) "فعال‌سازی کاربر" else "غیرفعال‌سازی کاربر", user.username)
        return true
    }

    suspend fun setRole(byAdmin: UserEntity, user: UserEntity, role: Role): Boolean {
        val now = System.currentTimeMillis()
        if (Cloud.configured && !updateCloudUser(user.id, mapOf("role" to role.name), now)) {
            return false
        }
        dao.setRole(user.id, role.name, now)
        log(byAdmin, "تغییر نقش کاربر", "${user.username} → ${role.fa}")
        return true
    }

    /** به‌روزرسانی مستقیم سند کاربر در Firestore توسط مدیر کل سیستم (طبق قوانین سرور) */
    private suspend fun updateCloudUser(uid: String, fields: Map<String, Any>, now: Long): Boolean {
        val firestore = Cloud.db ?: return true
        return try {
            firestore.collection(Collections.USERS).document(uid)
                .update(fields + mapOf("updatedAt" to now, "version" to FieldValue.increment(1)))
                .await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun updateProfile(user: UserEntity, fullName: String, phone: String): Boolean {
        if (fullName.isBlank()) return false
        val now = System.currentTimeMillis()
        dao.updateProfile(user.id, fullName.trim(), phone.trim(), now)
        if (Cloud.configured) {
            try {
                Cloud.db?.collection(Collections.USERS)?.document(user.id)?.update(
                    mapOf(
                        "fullName" to fullName.trim(),
                        "phone" to phone.trim(),
                        "updatedAt" to now,
                        "version" to FieldValue.increment(1)
                    )
                )?.await()
            } catch (e: Exception) { }
        }
        return true
    }

    /** اجرای Cloud Function با تشخیص دقیق خطا (مستقرنشدن توابع، تداخل نام کاربری، شبکه و…) */
    private suspend fun callFunctionDetailed(name: String, data: Map<String, Any?>): Pair<Boolean, String> {
        val functions = Cloud.functions ?: return true to ""
        return try {
            functions.getHttpsCallable(name).call(data).await()
            true to ""
        } catch (e: FirebaseFunctionsException) {
            false to when (e.code) {
                FirebaseFunctionsException.Code.NOT_FOUND,
                FirebaseFunctionsException.Code.UNIMPLEMENTED ->
                    "توابع ابری (Cloud Functions) روی سرور مستقر نشده‌اند؛ اگر پلن Blaze فعال شود و توابع مستقر شوند این قابلیت فعال می‌شود"
                FirebaseFunctionsException.Code.ALREADY_EXISTS ->
                    "این نام کاربری در سرور Firebase قبلاً ثبت شده است"
                FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                    "فقط مدیر کل سیستم مجاز به این عملیات است"
                FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                    "نشست شما منقضی شده است؛ دوباره وارد شوید"
                FirebaseFunctionsException.Code.INVALID_ARGUMENT ->
                    "داده‌های ورودی نامعتبر است"
                FirebaseFunctionsException.Code.UNAVAILABLE,
                FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                    "ارتباط با سرور برقرار نشد؛ اتصال اینترنت را بررسی کنید"
                else -> "خطای سرور: ${e.message ?: e.code}"
            }
        } catch (e: FirebaseNetworkException) {
            false to "ارتباط با سرور برقرار نشد؛ اتصال اینترنت را بررسی کنید"
        } catch (e: Exception) {
            false to "عملیات روی سرور انجام نشد؛ اتصال اینترنت را بررسی کنید"
        }
    }

    /** ثبت لاگ فعالیت کاربران (محلی؛ ارسال به ابر توسط SyncEngine انجام می‌شود) */
    suspend fun log(user: UserEntity?, action: String, detail: String) {
        db.logDao().insert(
            ActivityLogEntity(
                id = UUID.randomUUID().toString(),
                userId = user?.id ?: "system",
                userName = user?.fullName ?: "سامانه",
                action = action,
                detail = detail,
                timestamp = System.currentTimeMillis(),
                synced = !Cloud.configured
            )
        )
    }

    companion object {
        const val DEFAULT_ADMIN_PASSWORD = "Admin@123"
        private const val SECONDARY_APP = "hse-provisioning"
        private val USERNAME_REGEX = Regex("^[A-Za-z0-9._]{3,32}$")
    }
}
