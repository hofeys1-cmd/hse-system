# سامانه جامع مدیریت HSE

اپلیکیشن اندرویدی مستقل، چندکاربره و آنلاین/آفلاین برای مدیریت ایمنی، بهداشت و محیط زیست.

- **استقلال کامل از سایت PHP:** هیچ وابستگی به هاست یا دیتابیس فعلی وجود ندارد.
- **حالت محلی (پیشفرض):** برنامه بدون هیچ تنظیم ابری، کامل روی یک دستگاه کار میکند (Multi-User روی همان گوشی).
- **حالت ابری:** با افزودن `google-services.json` اطلاعات بین **همه گوشیهای نصبشده** بهصورت خودکار همگام میشود.

## نمای برنامه

صفحه ورود (اجراشده روی امولاتور ابری GitHub Actions):

<p align="center">
  <img src="docs/screenshots/login-screen.png" width="320" alt="صفحه ورود سامانه">
  <img src="docs/screenshots/login.png" width="320" alt="اعلان مجوز هنگام اولین اجرا">
</p>

## معماری

```
گوشیها (Kotlin + Jetpack Compose + Room)
        │  همگامسازی خودکار (Outbox + Real-time Listener)
        ▼
Firebase ── Authentication (ورود)
        ├─ Cloud Firestore  (دیتابیس مرکزی)
        ├─ Storage          (تصاویر و پیوستها)
        ├─ Cloud Messaging  (اعلانها)
        └─ Cloud Functions  (ایجاد کاربر/نقشها - عملیات ادمین)
```

- الگوی **Outbox**: هر تغییر محلی در صف `sync_ops` ثبت و پس از اتصال ارسال میشود.
- **Real-time**: تغییرات هر گوشی بلافاصله در سایر گوشیها ظاهر میشود.
- **تعارض**: ویرایش همزمان یک رکورد توسط چند کاربر شناسایی و نسخهها حفظ میشود (صفحه «وضعیت همگامسازی»).
- **سطل بازیافت**: حذفها تا ۳۰ روز قابل بازیابی هستند.
- امنیت سمت سرور با `firebase/firestore.rules` (کنترل نقشها) و Cloud Functions تضمین میشود.
- **هش رمز عبور هرگز به ابر ارسال نمیشود.**

## شروع سریع (حالت محلی — بدون سرور)

1. پروژه را در Android Studio باز کنید و `Run` بزنید (یا APK آماده را نصب کنید).
2. ورود اولیه: نام کاربری `admin` / رمز `Admin@123` (پس از ورود از بخش تنظیمات رمز را عوض کنید).
3. از «بیشتر ← مدیریت کاربران» کاربران و نقشها را تعریف کنید.

### حسابهای آماده اولیه (bootstrap خودکار در اولین اجرا)

| نقش | نام کاربری | رمز اولیه |
|---|---|---|
| سوپر ادمین | `admin` | `Admin@123` |
| مدیر HSE | `hse_manager` | `Hse@12345` |
| مدیر آتش‌نشانی | `fire_manager` | `Fire@12345` |
| مدیر بهداری | `medical_manager` | `Med@12345` |
| مدیر پدافند غیرعامل | `defense_manager` | `Def@12345` |
| کنترل اسناد | `doc_control` | `Doc@12345` |
| بازرس | `inspector` | `Insp@12345` |

> 🔴 بلافاصله پس از اولین ورود، از **تنظیمات ← تغییر رمز** رمز همه حسابها را عوض کنید.

### تنظیمات برنامه (بخش «تنظیمات»)

- **ورود با اثر انگشت:** فعالسازی با تأیید بیومتریک دستگاه؛ پس از آن ورود سریع فقط روی همان گوشی و برای همان کاربر مجاز است.
- **تغییر رمز:** رمز فعلی + رمز جدید (حداقل ۶ کاراکتر). در حالت ابری رمز از طریق Firebase Auth بهروزرسانی میشود.
- **پشتیبانگیری/بازیابی:** پشتیبان خودکار روزانه + پشتیبان دستی. فایل zip پشتیبان را میتوانید با دکمه «ارسال» به خارج گوشی منتقل و در هر دستگاه دیگری با دکمه «بازیابی» برگردانید. بازیابی، رکوردهای فایل پشتیبان را با دادههای فعلی ادغام میکند (نسخه جدیدتر حفظ میشود).

## فعالسازی حالت ابری (همگامسازی بین گوشیها)

1. در [Firebase Console](https://console.firebase.google.com) یک پروژه بسازید (مثلاً `hse-system`).
2. یک اپلیکیشن **Android** با نام بسته `ir.hse.system` اضافه کنید.
3. فایل `google-services.json` دانلود و در مسیر `app/google-services.json` قرار دهید.
4. **Authentication ← Sign-in method ← Email/Password** را فعال کنید.
5. **Firestore Database** را بسازید و محتوای `firebase/firestore.rules` را در تب Rules جایگذاری کنید.
6. **Storage** را فعال کنید (برای تصاویر و پیوستها).
7. Cloud Functions را مستقر کنید (برای مدیریت کاربران در حالت ابری):

   ```bash
   cd firebase/functions
   npm install
   npm install -g firebase-tools
   firebase login
   firebase deploy --only functions
   ```

8. اپ را مجدد بیلد کنید؛ حالت ابری خودکار فعال میشود، حساب ادمین یکبار در ابر ساخته و دادههای محلی برای بار اول به ابر منتقل میشوند.

## نقشها و دسترسیها

| نقش | دسترسیهای اصلی |
|---|---|
| مدیر کل سیستم | همه بخشها + مدیریت کاربران |
| مدیر HSE | گزارشهای HSE، چکلیست، دستورالعمل، گزارشها |
| مدیر آتشنشانی | تجهیزات و بازدیدهای آتشنشانی |
| مدیر بهداری | رکوردهای پزشکی (محرمانه) |
| مدیر پدافند غیرعامل | آسیبپذیری و اقدامات حفاظتی |
| مسئول کنترل اسناد | اسناد و دستورالعملها |
| کاربر عادی | ثبت گزارش ناایمنی، تکمیل چکلیست |
| ناظر و بازرس | مشاهده همه بخشها + گزارشها |

دسترسی در دو لایه کنترل میشود: رابط کاربری (فیلتر منوها) و **قوانین امنیتی Firestore** (سمت سرور).

## ساختار پروژه

```
app/src/main/java/ir/hse/system/
├── core/
│   ├── auth/          احراز هویت دوحالته (Firebase + محلی)
│   ├── data/db/       Room (Entity/DAO/Database)
│   ├── data/repository/ Repositoryها + پشتیبانگیری
│   ├── data/model/    نقشها، مجوزها و enumها
│   ├── designsystem/  تم فارسی، رنگهای سازمانی، کامپوننتها
│   ├── notifications/ اعلانهای محلی + FCM
│   ├── sync/          موتور همگامسازی، تعارض، Firestore JSON
│   └── util/          تقویم شمسی، هش رمز، خروجی PDF/CSV
├── ui/                صفحات (ورود، داشبورد، ۸ بخش، مدیریت)
└── di/                کانتینر وابستگیها
firebase/
├── firestore.rules    قوانین امنیتی سرور
└── functions/         Cloud Functions (مدیریت کاربران)
```

## ساخت APK

```bat
set JAVA_HOME=D:\tools\jdk-17.0.21.1+2
D:\tools\gradle-8.10.2\bin\gradle.bat assembleDebug
```

خروجی: `app\build\outputs\apk\debug\app-debug.apk` (آخرین بیلد: ۲۵.۷MB)

## بیلد و اجرای خودکار روی GitHub (بدون نیاز به کامپیوتر شخصی)

دو ورک‌فلو در `.github/workflows/` تعریف شده است:

| ورک‌فلو | کار |
|---|---|
| `build-apk.yml` | با هر push به شاخه `main` (یا دستی از تب Actions) روی سرور GitHub APK را می‌سازد، در Artifacts می‌گذارد و Release با تگ `latest` به‌روزرسانی می‌کند |
| `emulator-smoke.yml` | اپ را روی **امولاتور اندروید ابری** نصب و اجرا می‌کند، اسکرین‌شات صفحه ورود و لاگ‌ها را در Artifacts ذخیره می‌کند |

پس از push روی GitHub:

- فایل APK از این آدرس قابل دانلود روی گوشی است:
  `https://github.com/<username>/<repo>/releases/latest/download/app-debug.apk`
- در تب **Actions** می‌توانید وضعیت بیلد و اسکرین‌شات‌های اجرای اپ روی امولاتور را ببینید.

> نکته: اپ اندروید در مرورگر اجرا نمی‌شود؛ «اجرا روی GitHub» یعنی بیلد در سرور GitHub انجام می‌شود و اختیاری اپ روی امولاتور ابری همان سرور اجرا و تست می‌شود. خودِ اپ روی گوشی نصب می‌شود و برای همگام‌سازی آنلاین بین گوشی‌ها از حالت ابری Firebase (بخش قبل) استفاده می‌کند.

### اتصال اولیه به GitHub

```bat
D:\tools\mingit\cmd\git.exe remote add origin https://github.com/<username>/<repo>.git
D:\tools\mingit\cmd\git.exe push -u origin main
```

(برای احراز هویت، هنگام push نام کاربری و یک Personal Access Token با دسترسی `repo` وارد می‌شود.)

## عیبیابی

| مشکل | راهحل |
|---|---|
| `SDK location not found` | فایل `local.properties` با `sdk.dir=D:/tools/android-sdk` |
| `JAVA_HOME is not set` | `set JAVA_HOME=D:\tools\jdk-17.0.21.1+2` قبل از بیلد |
| خطای دانلود وابستگیها | مخازن آینه (Tencent/Aliyun) در `settings.gradle.kts` تنظیم شده؛ در صورت نیاز ترتیب را عوض کنید |
| اپ در حالت محلی ماند | `google-services.json` باید در `app/` باشد و package دقیقاً `ir.hse.system`؛ سپس rebuild |
| ورود ابری شکست خورد | Email/Password در Firebase Authentication فعال باشد |
| تاریخ شمسی اشتباه | اپ تقویم را مستقل از سیستم محاسبه میکند؛ اگر مشکل داشتید نسخه را بهروزرسانی کنید |

## فناوریها

Kotlin 2.0 • Jetpack Compose + Material 3 • Room • DataStore • WorkManager • Firebase (Auth/Firestore/Storage/FCM/Functions) • kotlinx.serialization • Coil • Biometric • فونت وزیرمتن • تقویم شمسی
