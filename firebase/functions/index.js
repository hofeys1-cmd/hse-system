// =====================================================================
// Cloud Functions — عملیات مدیریتی امن سامانه HSE
// ---------------------------------------------------------------------
// این توابع با Firebase Admin SDK اجرا می‌شوند و تنها مسیر مجاز برای:
//  - ایجاد کاربر (Authentication + Firestore + custom claims)
//  - تغییر نقش کاربر
//  - فعال/غیرفعال‌سازی کاربر
//  - بازیابی رمز عبور
// کلاینت هرگز کلید ادمین ندارد؛ این منطق فقط سمت سرور اجرا می‌شود.
//
// استقرار:
//   cd firebase/functions && npm install && firebase deploy --only functions
// =====================================================================

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");

admin.initializeApp();
const db = admin.firestore();
const auth = admin.auth();

/** اعتبارسنجی: درخواست‌دهنده باید SUPER_ADMIN باشد */
async function requireSuperAdmin(ctx) {
  if (!ctx.auth) throw new HttpsError("unauthenticated", "ورود الزامی است");
  if (ctx.auth.token.role === "SUPER_ADMIN") return;
  // برای ادمین اولیه که هنوز custom claim ندارد، نقش از سند کاربر در Firestore خوانده می‌شود
  const uid = ctx.auth.uid;
  const doc = uid ? await db.collection("users").doc(uid).get() : null;
  if (doc && doc.exists && doc.data().role === "SUPER_ADMIN") return;
  throw new HttpsError("permission-denied", "فقط مدیر کل سیستم مجاز است");
}

/** ایمیل یکتا برای هر کاربر */
function emailFor(username) {
  return `${username}@hse.local`;
}

/** ایجاد کاربر جدید توسط مدیر کل سیستم */
exports.createUser = onCall(async (request) => {
  await requireSuperAdmin({ auth: request.auth });
  const { id, username, fullName, phone, role, password, mustChangePassword } = request.data || {};
  if (!id || !username || !fullName || !role || !password || password.length < 6) {
    throw new HttpsError("invalid-argument", "داده‌های ورودی نامعتبر است");
  }
  const email = emailFor(username);

  // جلوگیری از تکرار
  try {
    await auth.getUserByEmail(email);
    throw new HttpsError("already-exists", "این نام کاربری قبلاً ثبت شده است");
  } catch (e) {
    if (e.code === "already-exists") throw e;
  }

  const userRecord = await auth.createUser({
    uid: id,
    email,
    password,
    displayName: fullName,
  });
  await auth.setCustomUserClaims(userRecord.uid, { role });
  await auth.updateUser(userRecord.uid, { disabled: false });

  await db.collection("users").doc(id).set(
    {
      id,
      username,
      fullName,
      phone: phone || "",
      email,
      role,
      enabled: true,
      mustChangePassword: !!mustChangePassword,
      createdAt: Date.now(),
      updatedAt: Date.now(),
      createdBy: request.auth.uid,
      syncState: "SYNCED",
      version: 1,
    },
    { merge: true }
  );
  return { ok: true };
});

/** تغییر نقش کاربر + به‌روزرسانی custom claim */
exports.setUserRole = onCall(async (request) => {
  await requireSuperAdmin({ auth: request.auth });
  const { id, role } = request.data || {};
  const allowedRoles = ["SUPER_ADMIN", "HSE_MANAGER", "FIRE_MANAGER", "MEDICAL_MANAGER", "DEFENSE_MANAGER", "ENV_MANAGER", "DOC_CONTROL", "USER", "INSPECTOR"];
  if (!id || !allowedRoles.includes(role)) {
    throw new HttpsError("invalid-argument", "نقش نامعتبر است");
  }
  await auth.setCustomUserClaims(id, { role });
  await db.collection("users").doc(id).update({ role, updatedAt: Date.now(), version: admin.firestore.FieldValue.increment(1) });
  return { ok: true };
});

/** فعال/غیرفعال‌سازی کاربر */
exports.setUserEnabled = onCall(async (request) => {
  await requireSuperAdmin({ auth: request.auth });
  const { id, enabled } = request.data || {};
  if (!id || typeof enabled !== "boolean") {
    throw new HttpsError("invalid-argument", "داده‌های ورودی نامعتبر است");
  }
  await auth.updateUser(id, { disabled: !enabled });
  await db.collection("users").doc(id).update({ enabled, updatedAt: Date.now() });
  return { ok: true };
});

/** بازیابی رمز عبور: صدور رمز موقت ۶ رقمی */
exports.resetUserPassword = onCall(async (request) => {
  await requireSuperAdmin({ auth: request.auth });
  const { id, password } = request.data || {};
  if (!id) throw new HttpsError("invalid-argument", "شناسه کاربر الزامی است");
  // رمز موقت ارسالی از اپ (۶ رقمی) استفاده می‌شود تا با رمز نمایش‌داده‌شده به کاربر یکسان باشد
  const temp = (typeof password === "string" && /^\d{6}$/.test(password))
    ? password
    : String(Math.floor(100000 + Math.random() * 900000));
  await auth.updateUser(id, { password: temp });
  await db.collection("users").doc(id).update({ mustChangePassword: true, updatedAt: Date.now() });
  return { ok: true, password: temp };
});
