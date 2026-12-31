package ir.hse.system.core.fmea

import ir.hse.system.core.data.model.ActionPriority
import ir.hse.system.core.data.model.FmeaRiskType
import ir.hse.system.core.util.PersianText

/**
 * دانشنامه داخلی (آفلاین) ریسک‌های FMEA صنعت فولاد.
 * همیار آفلاین همیشه و بدون اینترنت کار می‌کند و پیشنهادهای آن صرفاً جنبه راهنما دارد؛
 * تصمیم و تأیید نهایی با تیم ارزیابی ریسک است.
 */
object FmeaKnowledgeBase {

    data class Entry(
        val title: String,
        val keywords: List<String>,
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
        val aspectCategory: String = "",
        val environmentalAspect: String = "",
        val environmentalImpact: String = ""
    )

    private const val S = "SAFETY"
    private const val H = "HEALTH"
    private const val E = "ENVIRONMENT"

    val entries: List<Entry> = listOf(
        Entry(
            title = "کوره قوس الکتریکی (ذوب)",
            keywords = listOf("کوره قوس", "قوس الکتریکی", "EAF", "ذوب", "الکترود", "سرباره", "مذاب", "فولادسازی"),
            riskTypes = listOf(S, H, E),
            failureMode = "نفوذ آب به حمام مذاب / انفجار بخار و پاشش مذاب",
            failureEffect = "سوختگی شدید و آسیب جانی اپراتورها، آتش‌سوزی تجهیزات، توقف خط تولید",
            failureCause = "نشتی خطوط خنک‌کننده الکترود یا پنل، ترک دیواره کوره، شارژ مواد مرطوب",
            severity = 10, occurrence = 3, detection = 4,
            preventionControl = "بازرسی دوره‌ای سیستم خنک‌کننده و تست نشتی؛ ممنوعیت شارژ مواد مرطوب؛ اینترلاک فشار آب",
            detectionControl = "پایش پیوسته فشار و دبی آب خنک‌کننده با هشدار؛ چک‌لیست روزانه اپراتور",
            recommendedAction = "نصب اینترلاک قطع برق در افت فشار آب؛ پایش دمای پوسته کوره؛ آموزش واکنش اضطراری؛ بازرسی جوش و ترک دیواره",
            responsibleRole = "سرپرست فولادسازی / مسئول تعمیرات",
            targetDays = 14,
            aspectCategory = "انتشار به هوا",
            environmentalAspect = "انتشار گردوغبار و بخارات فلزی از دهانه کوره و هود",
            environmentalImpact = "آلودگی هوا و افزایش ذرات معلق و فلزات سنگین در محیط پیرامون"
        ),
        Entry(
            title = "واحد احیا مستقیم (آهن اسفنجی)",
            keywords = listOf("آهن اسفنجی", "احیا مستقیم", "DRI", "ریفرمر", "کوره دوار", "گاز سنتز", "گاز احیا"),
            riskTypes = listOf(S, H, E),
            failureMode = "نشت گاز CO و انفجار یا آتش‌سوزی",
            failureEffect = "مسمومیت کشنده پرسنل، انفجار و آتش‌سوزی، آسیب جدی به تجهیزات",
            failureCause = "خرابی آب‌بندی و فلنج‌ها، خوردگی خطوط گاز، عملکرد نادرست سیستم گازسوز",
            severity = 10, occurrence = 3, detection = 5,
            preventionControl = "بازرسی و تست نشتی دوره‌ای؛ گازسنجی و اینترلاک؛ آموزش پرسنل",
            detectionControl = "گازسنج ثابت CO با هشدار صوتی و قطع خودکار؛ بازرسی دستی دوره‌ای",
            recommendedAction = "نصب دتکتورهای ثابت CO در نقاط بحرانی؛ برنامه بازرسی آب‌بندی؛ نوسازی خطوط خورده؛ مانور واکنش اضطراری",
            responsibleRole = "سرپرست احیا مستقیم / مسئول ایمنی",
            targetDays = 14,
            aspectCategory = "انتشار به هوا",
            environmentalAspect = "انتشار CO و گردوغبار آهن اسفنجی در بارگیری و انتقال",
            environmentalImpact = "آلودگی هوا و مخاطرات تنفسی برای محیط و ساکنین"
        ),
        Entry(
            title = "ریخته‌گری پیوسته (CCM)",
            keywords = listOf("ریخته‌گری", "CCM", "تاندیش", "قالب", "شمش", "نازل"),
            riskTypes = listOf(S, H),
            failureMode = "نشت مذاب از تاندیش یا قالب و انفجار بخار در قالب",
            failureEffect = "سوختگی شدید، آتش‌سوزی تجهیزات، توقف تولید",
            failureCause = "خرابی نسوز تاندیش یا نازل، رطوبت در قالب، عدم پیش‌گرمایش صحیح",
            severity = 10, occurrence = 3, detection = 4,
            preventionControl = "بازرسی نسوز و پیش‌گرمایش؛ ممنوعیت مواد مرطوب؛ اینترلاک سطح مذاب",
            detectionControl = "پایش دما و سطح مذاب با هشدار؛ بازرسی چشمی اپراتور",
            recommendedAction = "کنترل خودکار سطح مذاب؛ تعویض دوره‌ای نسوز؛ محافظ حرارتی و آموزش پرسنل",
            responsibleRole = "سرپرست ریخته‌گری",
            targetDays = 14
        ),
        Entry(
            title = "خط نورد گرم و سرد",
            keywords = listOf("نورد", "غلتک", "رول", "کلاف", "ورق", "خط نورد", "تسمه"),
            riskTypes = listOf(S),
            failureMode = "گیرافتادن پرسنل بین غلتک‌ها یا پرتاب تسمه و قطعه داغ",
            failureEffect = "آسیب جدی یا قطع عضو، سوختگی، توقف خط",
            failureCause = "بای‌پس اینترلاک درب حفاظ، توقف اضطراری معیوب، دست‌زدن حین کار",
            severity = 9, occurrence = 4, detection = 3,
            preventionControl = "حفاظ و اینترلاک درب؛ دستورالعمل لاک‌اوت/تاگ‌اوت",
            detectionControl = "بازرسی چشمی و تست دوره‌ای اینترلاک و توقف اضطراری",
            recommendedAction = "اصلاح حفاظ؛ تست دوره‌ای اینترلاک و توقف اضطراری؛ آموزش LOTO؛ علامت‌گذاری مناطق خطر",
            responsibleRole = "سرپرست نورد / مسئول ایمنی",
            targetDays = 14
        ),
        Entry(
            title = "جرثقیل سقفی و حمل مذاب",
            keywords = listOf("جرثقیل", "سقفی", "پاتیل", "حمل مذاب", "لیفت", "بالابر", "سیم‌بکسل", "قلاب"),
            riskTypes = listOf(S),
            failureMode = "سقوط پاتیل یا بار معلق / پارگی سیم‌بکسل",
            failureEffect = "آسیب جانی مرگبار، سوختگی گسترده، تخریب تجهیزات",
            failureCause = "فرسودگی سیم‌بکسل و قلاب، اضافه‌بار، نقص ترمز، عدم بازرسی",
            severity = 10, occurrence = 2, detection = 4,
            preventionControl = "بازرسی روزانه و دوره‌ای؛ محدودکننده بار؛ ترمز اضطراری",
            detectionControl = "بازرسی چشمی و فنی دوره‌ای؛ تست بار",
            recommendedAction = "بازرسی تخصصی آویزها و سیم‌بکسل؛ نصب محدودکننده بار و ضدبرخورد؛ ممنوعیت عبور بار از روی افراد",
            responsibleRole = "سرپرست حمل و نقل / مسئول تعمیرات",
            targetDays = 14
        ),
        Entry(
            title = "شبکه و ایستگاه گاز طبیعی",
            keywords = listOf("گاز طبیعی", "خط گاز", "شیر گاز", "نشت گاز", "شبکه گاز", "ایستگاه گاز", "متان"),
            riskTypes = listOf(S, E),
            failureMode = "نشت گاز طبیعی و انفجار یا آتش‌سوزی",
            failureEffect = "انفجار، سوختگی شدید، خسارت گسترده؛ انتشار گاز متان",
            failureCause = "خوردگی خط، نقص اتصالات و شیرها، حفاری بدون مجوز",
            severity = 10, occurrence = 2, detection = 5,
            preventionControl = "بازرسی نشتی دوره‌ای؛ علامت‌گذاری مسیر؛ خطوط با پوشش محافظ",
            detectionControl = "گازسنج قابل‌حمل دوره‌ای؛ شیر قطع اضطراری",
            recommendedAction = "نصب گازسنج ثابت و شیر قطع اضطراری؛ بازرسی خوردگی؛ آموزش واکنش اضطراری",
            responsibleRole = "سرپرست تأسیسات / مسئول ایمنی",
            targetDays = 14,
            aspectCategory = "انتشار به هوا",
            environmentalAspect = "نشت متان از اتصالات و شیرها",
            environmentalImpact = "آلودگی هوا و تشدید تغییر اقلیم"
        ),
        Entry(
            title = "پست برق و تجهیزات فشار قوی",
            keywords = listOf("برق", "پست", "ترانسفورماتور", "فشار قوی", "قوس الکتریکی", "کابل", "تابلو", "شینه"),
            riskTypes = listOf(S, E),
            failureMode = "برق‌گرفتگی یا قوس الکتریکی در تابلو و پست",
            failureEffect = "مرگ یا سوختگی شدید، قطع برق واحد",
            failureCause = "نبود لاک‌اوت/تاگ‌اوت، دسترسی به تجهیز برق‌دار، عایق یا ارتینگ معیوب",
            severity = 10, occurrence = 2, detection = 3,
            preventionControl = "دستورالعمل LOTO؛ علائم هشدار؛ عایق‌بندی و ارتینگ",
            detectionControl = "بازرسی دوره‌ای؛ تست عایق؛ رله و کلید محافظ جان",
            recommendedAction = "اجرای کامل LOTO؛ نصب پوشش عایق روی شینه‌ها؛ آزمون دوره‌ای ارتینگ",
            responsibleRole = "مسئول برق / مسئول ایمنی",
            targetDays = 14,
            aspectCategory = "آلودگی خاک",
            environmentalAspect = "نشت روغن ترانسفورماتور",
            environmentalImpact = "آلودگی خاک و منابع آب زیرزمینی"
        ),
        Entry(
            title = "سیستم آب خنک‌کننده و برج خنک‌کننده",
            keywords = listOf("آب خنک‌کننده", "برج خنک‌کننده", "پمپ آب", "قطع آب", "سیستم خنک‌کاری", "خنک‌کننده"),
            riskTypes = listOf(S, E),
            failureMode = "قطع ناگهانی آب خنک‌کننده و داغ‌شدن تجهیزات / انفجار بخار",
            failureEffect = "آتش‌سوزی تجهیزات، توقف تولید، آسیب به تجهیزات گران‌قیمت",
            failureCause = "خرابی پمپ یا برق اضطراری، گرفتگی فیلتر، نشتی",
            severity = 8, occurrence = 3, detection = 4,
            preventionControl = "پمپ یدکی؛ دیزل ژنراتور؛ نگهداری پیشگیرانه",
            detectionControl = "پایش دبی و فشار با هشدار؛ بازرسی روزانه",
            recommendedAction = "نصب اینترلاک قطع خوراک کوره در افت جریان آب؛ مانور دوره‌ای پمپ یدکی",
            responsibleRole = "سرپرست تأسیسات",
            targetDays = 14,
            aspectCategory = "مصرف منابع (آب/انرژی/مواد)",
            environmentalAspect = "هدررفت آب و تخلیه آب بلودان برج خنک‌کننده",
            environmentalImpact = "کاهش منابع آب و آلودگی پساب تخلیه‌شده"
        ),
        Entry(
            title = "سیستم غبارگیر (بگ‌هاوس / ESP)",
            keywords = listOf("بگ‌هاوس", "غبارگیر", "فیلتر", "ESP", "رسوب‌گیر", "دودکش", "غبار"),
            riskTypes = listOf(H, E),
            failureMode = "پارگی یا گرفتگی کیسه‌های فیلتر و انتشار گردوغبار",
            failureEffect = "عدم انطباق با حدود مجاز انتشار، آلودگی هوا، بیماری تنفسی",
            failureCause = "فرسودگی کیسه‌ها، نبود سیستم تشخیص پارگی، بارگذاری بیش از ظرفیت",
            severity = 7, occurrence = 5, detection = 5,
            preventionControl = "برنامه تعویض دوره‌ای کیسه‌ها؛ کنترل دمای ورودی",
            detectionControl = "پایش بصری دودکش؛ اندازه‌گیری دوره‌ای ذرات",
            recommendedAction = "نصب سیستم تشخیص پارگی کیسه؛ پایش پیوسته ذرات و ثبت؛ برنامه تعویض پیشگیرانه",
            responsibleRole = "مسئول محیط زیست / سرپرست تأسیسات",
            targetDays = 30,
            aspectCategory = "انتشار به هوا",
            environmentalAspect = "انتشار ذرات معلق از دودکش",
            environmentalImpact = "آلودگی هوا و بیماری‌های تنفسی"
        ),
        Entry(
            title = "تصفیه‌خانه پساب صنعتی",
            keywords = listOf("پساب", "فاضلاب", "تصفیه‌خانه", "پساب صنعتی", "تخلیه پساب", "حوضچه"),
            riskTypes = listOf(E, H),
            failureMode = "تخلیه پساب تصفیه‌نشده یا نشتی حوضچه‌ها",
            failureEffect = "آلودگی آب‌های سطحی و زیرزمینی و خاک، جریمه و شکایت ذی‌نفعان",
            failureCause = "خرابی پمپ یا هوادهی، اضافه‌بار هیدرولیکی، نشتی حوضچه",
            severity = 8, occurrence = 4, detection = 5,
            preventionControl = "بازرسی روزانه؛ کنترل pH و COD؛ ظرفیت ذخیره اضطراری",
            detectionControl = "نمونه‌برداری و آنالیز دوره‌ای؛ پایش نشتی",
            recommendedAction = "تعمیر و آب‌بندی حوضچه؛ پایش پیوسته pH و دبی؛ برنامه واکنش در تخلیه غیرمجاز",
            responsibleRole = "مسئول محیط زیست",
            targetDays = 30,
            aspectCategory = "پساب",
            environmentalAspect = "تخلیه پساب صنعتی به محیط",
            environmentalImpact = "آلودگی منابع آب و خاک"
        ),
        Entry(
            title = "مدیریت پسماند و ضایعات صنعتی",
            keywords = listOf("پسماند", "سرباره", "لجن", "ضایعات", "گردوغبار کوره", "زباله صنعتی", "دفن", "شیرابه"),
            riskTypes = listOf(E),
            failureMode = "نگهداری یا دفع غیراصولی پسماند صنعتی و نشت شیرابه",
            failureEffect = "آلودگی خاک و آب زیرزمینی، جریمه، انتشار گردوغبار",
            failureCause = "نبود محل نگهداری استاندارد، اختلاط پسماند عادی و خطرناک، حمل غیرمجاز",
            severity = 7, occurrence = 5, detection = 4,
            preventionControl = "تفکیک پسماند؛ محل نگهداری سرپوشیده؛ قرارداد حمل با پیمانکار مجاز",
            detectionControl = "بازدید دوره‌ای؛ توزین و ثبت؛ پایش شیرابه",
            recommendedAction = "ایجاد محل نگهداری سرپوشیده با کف نفوذناپذیر؛ تفکیک پسماند خطرناک؛ ثبت سامانه‌ای و ارسال به پیمانکار مجاز",
            responsibleRole = "مسئول محیط زیست",
            targetDays = 30,
            aspectCategory = "پسماند",
            environmentalAspect = "انباشت سرباره و گردوغبار کوره",
            environmentalImpact = "آلودگی خاک و آب زیرزمینی"
        ),
        Entry(
            title = "انبار مواد شیمیایی، روغن و اسید",
            keywords = listOf("مواد شیمیایی", "روغن", "اسید", "قلیا", "بشکه", "انبار شیمیایی", "امولسیون", "نشت روغن"),
            riskTypes = listOf(S, H, E),
            failureMode = "نشت یا سرریز مواد شیمیایی و تماس یا انتشار",
            failureEffect = "سوختگی شیمیایی یا مسمومیت، آلودگی خاک و آب",
            failureCause = "نقص بشکه یا شیر، نبود سکوی نگهداری، انتقال نامناسب",
            severity = 8, occurrence = 3, detection = 4,
            preventionControl = "سکوی توقیف با کف نفوذناپذیر؛ برچسب و برگه ایمنی (MSDS)؛ کیت واکنش به نشت",
            detectionControl = "بازرسی روزانه انبار؛ پایش چشمی",
            recommendedAction = "نصب سکوی توقیف و تهویه؛ آموزش واکنش به نشت؛ تجهیزات حفاظت فردی شیمیایی؛ دفع مجاز پسماند",
            responsibleRole = "مسئول انبار / مسئول HSE",
            targetDays = 30,
            aspectCategory = "مواد خطرناک و شیمیایی",
            environmentalAspect = "نشت روغن و اسید از انبار",
            environmentalImpact = "آلودگی خاک و آب زیرزمینی"
        ),
        Entry(
            title = "عملیات جوشکاری، برش و سنگ‌زنی",
            keywords = listOf("جوشکاری", "برش", "سنگ‌زنی", "جرقه", "گاز استیلن", "دستگاه جوش", "کار گرم"),
            riskTypes = listOf(S, H),
            failureMode = "آتش‌سوزی ناشی از جرقه یا نقص گاز و مواجهه با پرتو و دود",
            failureEffect = "آتش‌سوزی، سوختگی، آسیب چشمی و تنفسی",
            failureCause = "نبود مجوز کار گرم، مواد قابل اشتعال در مجاورت، تهویه ناکافی",
            severity = 8, occurrence = 4, detection = 4,
            preventionControl = "مجوز کار گرم؛ پاک‌سازی محل؛ تجهیزات حفاظت فردی؛ تهویه",
            detectionControl = "بازرسی محل توسط مجوزدهنده؛ پایش گاز",
            recommendedAction = "اجرای سامانه مجوز کار گرم؛ تهویه موضعی؛ حفاظ پرتو و ماسک مناسب؛ آتش‌بان در محل",
            responsibleRole = "سرپرست کارگاه",
            targetDays = 30
        ),
        Entry(
            title = "ماشین‌آلات سنگین و لیفتراک",
            keywords = listOf("لیفتراک", "لودر", "کامیون", "ماشین‌آلات", "حمل مواد", "واژگونی", "برخورد"),
            riskTypes = listOf(S),
            failureMode = "برخورد یا واژگونی ماشین‌آلات با عابر یا بار",
            failureEffect = "آسیب جانی جدی یا مرگ، آسیب به تجهیزات",
            failureCause = "سرعت غیرمجاز، دید محدود، نبود مسیر جدا، نقص ترمز یا بوق",
            severity = 9, occurrence = 4, detection = 3,
            preventionControl = "مسیر تردد مجزا؛ محدودیت سرعت؛ آموزش راننده؛ چک‌لیست روزانه",
            detectionControl = "بازرسی روزانه؛ دوربین و ناظر",
            recommendedAction = "جداسازی مسیر پیاده و خودرو؛ نصب دوربین و آینه؛ آموزش و ارزیابی رانندگان؛ چک‌لیست روزانه",
            responsibleRole = "سرپرست حمل و نقل",
            targetDays = 14
        ),
        Entry(
            title = "کار در ارتفاع و فضای بسته",
            keywords = listOf("ارتفاع", "داربست", "نردبان", "فضای بسته", "مخزن", "منهول", "حصار"),
            riskTypes = listOf(S, H),
            failureMode = "سقوط از ارتفاع یا خفگی و انفجار در فضای بسته",
            failureEffect = "آسیب مرگبار، خفگی، مسمومیت",
            failureCause = "نبود حفاظ، مهاربندی نامناسب، نبود گازسنجی و تهویه، نجات غیرایمن",
            severity = 10, occurrence = 3, detection = 4,
            preventionControl = "سامانه مجوز کار؛ مهاربندی؛ گازسنجی و تهویه؛ نفر ناظر",
            detectionControl = "بازرسی پیش از کار؛ گازسنجی هنگام ورود",
            recommendedAction = "اجرای مجوز فضای بسته و کار در ارتفاع؛ ایستگاه نجات؛ گازسنجی قبل و حین کار؛ آموزش",
            responsibleRole = "مسئول ایمنی / مجوزدهنده",
            targetDays = 14
        ),
        Entry(
            title = "مواجهه با سروصدا و ارتعاش",
            keywords = listOf("سروصدا", "صدا", "ارتعاش", "نویز", "کم‌شنوایی", "سنگ‌شکن"),
            riskTypes = listOf(H),
            failureMode = "مواجهه شغلی با سروصدای بیش از حد مجاز",
            failureEffect = "کم‌شنوایی شغلی، وزوز گوش، کاهش تمرکز",
            failureCause = "نبود حفاظ یا عایق صدا، ماشین‌آلات فرسوده، مواجهه طولانی",
            severity = 5, occurrence = 7, detection = 5,
            preventionControl = "عایق‌بندی؛ محفظه صداگیر؛ حفاظ شنوایی؛ چرخش شغلی",
            detectionControl = "صداسنجی دوره‌ای؛ آزمون شنوایی‌سنجی",
            recommendedAction = "عایق‌بندی منبع صدا؛ الزام حفاظ شنوایی؛ پایش سالانه شنوایی؛ کاهش زمان مواجهه",
            responsibleRole = "مسئول بهداشت حرفه‌ای",
            targetDays = 30
        ),
        Entry(
            title = "استرس حرارتی و گرمازدگی",
            keywords = listOf("گرمازدگی", "گرما", "رطوبت", "تابستان", "کم‌آبی", "استرس حرارتی"),
            riskTypes = listOf(H),
            failureMode = "مواجهه با استرس حرارتی و گرمازدگی",
            failureEffect = "گرمازدگی، غش، کاهش هوشیاری، خطای انسانی",
            failureCause = "کار در محیط داغ، تعریق زیاد، دسترسی کم به آب، لباس نامناسب",
            severity = 6, occurrence = 6, detection = 5,
            preventionControl = "سایه‌بان؛ آب خنک؛ تناوب استراحت؛ آموزش",
            detectionControl = "پایش دمای محیط (WBGT)؛ مشاهده علائم توسط همکاران",
            recommendedAction = "برنامه کار و استراحت؛ ایستگاه آب و املاح؛ سایه‌بان و خنک‌کننده؛ آموزش علائم هشدار",
            responsibleRole = "مسئول بهداشت حرفه‌ای / سرپرست واحد",
            targetDays = 30
        ),
        Entry(
            title = "آتش‌سوزی و سیستم اعلام و اطفای حریق",
            keywords = listOf("آتش‌سوزی", "اعلام حریق", "کپسول", "آتش‌نشانی", "حریق", "اطفاء"),
            riskTypes = listOf(S),
            failureMode = "شروع حریق و ناتوانی در کنترل یا اعلام به‌موقع",
            failureEffect = "گسترش آتش، آسیب جانی و مالی گسترده",
            failureCause = "نقص سیستم اعلام و اطفاء، بار مواد قابل اشتعال، تأخیر در واکنش",
            severity = 9, occurrence = 2, detection = 5,
            preventionControl = "بازرسی دوره‌ای تجهیزات آتش‌نشانی؛ کنترل مواد قابل اشتعال؛ آموزش",
            detectionControl = "دتکتور دود و حرارت؛ گشت‌زنی",
            recommendedAction = "تست دوره‌ای سیستم اعلام و اطفاء؛ مانور واکنش؛ کنترل بار آتش",
            responsibleRole = "مسئول ایمنی و آتش‌نشانی",
            targetDays = 14
        ),
        Entry(
            title = "کوره آهک و کلسیناسیون",
            keywords = listOf("آهک", "کلسیناسیون", "کوره آهک", "دولومیت", "سنگ آهک"),
            riskTypes = listOf(S, H, E),
            failureMode = "پس‌زدگی شعله یا نشت گاز و انتشار گردوغبار آهک",
            failureEffect = "سوختگی، آسیب تنفسی و چشمی، آلودگی هوا",
            failureCause = "نقص مشعل یا کنترل هوا، آب‌بندی نامناسب، غبارگیر معیوب",
            severity = 8, occurrence = 3, detection = 5,
            preventionControl = "کنترل نسبت هوا و سوخت؛ بازرسی آب‌بندی؛ غبارگیر فعال",
            detectionControl = "دتکتور گاز؛ پایش بصری؛ اندازه‌گیری دوره‌ای ذرات",
            recommendedAction = "نصب یا ارتقای غبارگیر و اینترلاک مشعل؛ آموزش اپراتور؛ پایش دوره‌ای انتشار",
            responsibleRole = "سرپرست کوره آهک",
            targetDays = 30,
            aspectCategory = "انتشار به هوا",
            environmentalAspect = "انتشار گردوغبار آهک و گازهای احتراق",
            environmentalImpact = "آلودگی هوا و بیماری تنفسی"
        )
    )

    private fun norm(s: String): String = PersianText.normalize(s).lowercase()

    private fun tokenize(s: String): Set<String> =
        norm(s).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()

    /** یافتن نزدیک‌ترین ردیف دانشنامه به ورودی کاربر (یا null در صورت نبود تطابق معنادار) */
    fun match(input: FmeaAiInput): Entry? {
        val text = norm(
            listOf(
                input.processStep, input.equipment, input.function, input.failureMode,
                input.failureEffect, input.failureCause, input.aspectCategory,
                input.environmentalAspect, input.environmentalImpact
            ).joinToString(" ")
        )
        if (text.isBlank()) return null
        val tokens = tokenize(text)
        var best: Entry? = null
        var bestScore = 0
        for (entry in entries) {
            var score = 0
            for (raw in entry.keywords + entry.title) {
                val k = norm(raw)
                if (k.length < 2) continue
                if (k.contains(' ')) {
                    if (text.contains(k)) score += 6
                } else if (k in tokens) {
                    score += 4
                } else if (k.length >= 5 && text.contains(k)) {
                    score += 2
                }
            }
            if (score > bestScore) {
                bestScore = score
                best = entry
            }
        }
        return if (bestScore >= 4) best else null
    }

    /** ساخت پیشنهاد آفلاین بر پایه دانشنامه داخلی و چارچوب AIAG-VDA */
    fun suggest(input: FmeaAiInput): FmeaAiSuggestion {
        val entry = match(input)
        val inputTypes = input.riskTypes.filter { FmeaRiskType.from(it) != null }
        val riskTypes = when {
            entry != null && inputTypes.isNotEmpty() -> (inputTypes + entry.riskTypes).distinct()
            entry != null -> entry.riskTypes
            inputTypes.isNotEmpty() -> inputTypes
            else -> listOf(S, H)
        }
        val hasEnv = E in riskTypes

        val failureMode = input.failureMode.ifBlank {
            entry?.failureMode ?: "خرابی عملکرد ${input.equipment.ifBlank { input.processStep.ifBlank { "تجهیز/فرایند" } }}"
        }
        val failureEffect = input.failureEffect.ifBlank {
            entry?.failureEffect ?: defaultEffect(riskTypes)
        }
        val failureCause = input.failureCause.ifBlank {
            entry?.failureCause ?: "نقص تجهیز، خطای انسانی یا شرایط عملیاتی نامناسب"
        }

        val userHasRatings = FmeaScoring.isValidRating(input.severity) &&
            FmeaScoring.isValidRating(input.occurrence) && FmeaScoring.isValidRating(input.detection)
        val severity = if (userHasRatings) input.severity else (entry?.severity ?: 5)
        val occurrence = if (userHasRatings) input.occurrence else (entry?.occurrence ?: 4)
        val detection = if (userHasRatings) input.detection else (entry?.detection ?: 5)

        val ap = FmeaScoring.actionPriority(severity, occurrence, detection)
        val preventionControl = input.preventionControl.ifBlank {
            entry?.preventionControl ?: "بازرسی دوره‌ای، رعایت دستورالعمل کار و آموزش پرسنل"
        }
        val detectionControl = input.detectionControl.ifBlank {
            entry?.detectionControl ?: "بازرسی و پایش دوره‌ای مستند"
        }
        val recommendedAction = entry?.recommendedAction ?: genericAction(riskTypes)
        val responsibleRole = entry?.responsibleRole ?: "مسئول واحد / مسئول HSE"
        val targetDays = entry?.targetDays ?: when (ap) {
            ActionPriority.HIGH -> 14
            ActionPriority.MEDIUM -> 30
            ActionPriority.LOW -> 60
        }

        val aspectCategory = if (hasEnv) input.aspectCategory.ifBlank { entry?.aspectCategory.orEmpty() } else ""
        val aspect = if (hasEnv) input.environmentalAspect.ifBlank { entry?.environmentalAspect.orEmpty() } else ""
        val impact = if (hasEnv) input.environmentalImpact.ifBlank { entry?.environmentalImpact.orEmpty() } else ""
        val significant = if (hasEnv) FmeaScoring.suggestedEnvironmentalSignificance(riskTypes, severity, occurrence) else false
        val criteria = if (hasEnv) FmeaScoring.environmentalCriteriaText(riskTypes, severity, occurrence, significant) else ""

        val ratingNote = if (entry != null && userHasRatings) {
            " امتیازهای واردشده شما حفظ شد؛ مقادیر مرجع دانشنامه برای «${entry.title}»: S=${entry.severity}، O=${entry.occurrence}، D=${entry.detection}."
        } else if (entry != null) {
            " امتیازهای مرجع از دانشنامه داخلی برای «${entry.title}» پیشنهاد شده است."
        } else {
            " مورد مشابهی در دانشنامه داخلی یافت نشد؛ مقادیر عمومی محافظه‌کارانه پیشنهاد شده و نیازمند بازبینی تیم ارزیابی است."
        }
        val note = buildString {
            if (entry != null) append("همیار آفلاین: تطابق با دانشنامه داخلی صنعت فولاد («${entry.title}»).")
            else append("همیار آفلاین: پیشنهاد عمومی بر پایه سلسله‌مراتب کنترل و چارچوب AIAG-VDA.")
            append(ratingNote)
            if (hasEnv) append(" جنبه زیست‌محیطی بر پایه معیار ISO 14001 ارزیابی شد.")
            append(" تصمیم و تأیید نهایی با تیم ارزیابی ریسک است.")
        }

        return FmeaAiSuggestion(
            source = "OFFLINE",
            sourceLabel = "همیار آفلاین داخلی",
            riskTypes = riskTypes,
            failureMode = failureMode,
            failureEffect = failureEffect,
            failureCause = failureCause,
            severity = severity,
            occurrence = occurrence,
            detection = detection,
            preventionControl = preventionControl,
            detectionControl = detectionControl,
            recommendedAction = recommendedAction,
            responsibleRole = responsibleRole,
            targetDays = targetDays,
            aspectCategory = aspectCategory,
            environmentalAspect = aspect,
            environmentalImpact = impact,
            environmentalSignificant = significant,
            environmentalCriteria = criteria,
            severityRationale = if (entry != null) "سطح مرجع شدت در دانشنامه برای «${entry.title}»: ${entry.severity}" else "سطح پیش‌فرض محافظه‌کارانه؛ لطفاً بر پایه بدترین پیامد قابل تصور بازبینی کنید",
            occurrenceRationale = if (entry != null) "بسامد مرجع در دانشنامه: ${entry.occurrence}" else "بسامد پیش‌فرض؛ سابقه رخداد واحد خود را لحاظ کنید",
            detectionRationale = if (entry != null) "توان کشف مرجع در دانشنامه: ${entry.detection}" else "توان کشف پیش‌فرض؛ کنترل‌های فعلی را ارزیابی کنید",
            note = note
        )
    }

    private fun defaultEffect(riskTypes: List<String>): String = buildList {
        if (S in riskTypes) add("آسیب به پرسنل و توقف ایمن کار")
        if (H in riskTypes) add("آسیب بهداشتی و مواجهه شغلی")
        if (E in riskTypes) add("پیامد منفی زیست‌محیطی و عدم انطباق")
        add("توقف تولید")
    }.distinct().joinToString("، ")

    private fun genericAction(riskTypes: List<String>): String = buildList {
        if (S in riskTypes) add("کنترل مهندسی در منبع (حفاظ، اینترلاک، تهویه) و آموزش دستورالعمل کار ایمن")
        if (H in riskTypes) add("کاهش مواجهه (تهویه، کاهش زمان مواجهه، تجهیزات حفاظت فردی) و پایش عوامل زیان‌آور")
        if (E in riskTypes) add("کنترل انتشار در منبع، پایش پارامترهای زیست‌محیطی و مدیریت پسماند و پساب")
        add("بازرسی دوره‌ای مستند و ثبت اثربخشی اقدام")
    }.distinct().joinToString("؛ ")
}
