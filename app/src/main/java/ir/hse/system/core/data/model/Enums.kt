package ir.hse.system.core.data.model

/** نقش‌های کاربری سامانه */
enum class Role(val fa: String) {
    SUPER_ADMIN("مدیر کل سیستم"),
    HSE_MANAGER("مدیر HSE"),
    FIRE_MANAGER("مدیر آتش‌نشانی"),
    MEDICAL_MANAGER("مدیر بهداری"),
    DEFENSE_MANAGER("مدیر پدافند غیرعامل"),
    ENV_MANAGER("مدیر محیط زیست"),
    DOC_CONTROL("مسئول کنترل اسناد"),
    USER("کاربر عادی"),
    INSPECTOR("ناظر و بازرس");

    companion object {
        fun from(name: String?): Role = entries.firstOrNull { it.name == name } ?: USER
    }
}

/** مجوزهای سامانه - کنترل دسترسی در کل اپلیکیشن و در قوانین امنیتی Firestore */
enum class Permission {
    VIEW_DASHBOARD, VIEW_HSE, EDIT_HSE, VIEW_MEDICAL, EDIT_MEDICAL,
    VIEW_FIRE, EDIT_FIRE, VIEW_DEFENSE, EDIT_DEFENSE,
    VIEW_ENV, EDIT_ENV,
    VIEW_FMEA, EDIT_FMEA,
    VIEW_INSURANCE, EDIT_INSURANCE,
    VIEW_DOCS, MANAGE_CHECKLISTS, FILL_CHECKLISTS,
    MANAGE_DOCS, MANAGE_INSTRUCTIONS, VIEW_REPORTS, EXPORT_REPORTS,
    MANAGE_USERS, VIEW_LOGS, MANAGE_SYNC
}

/** ماتریس نقش → مجوزها */
object RolePermissions {
    private val base = setOf(
        Permission.VIEW_DASHBOARD, Permission.VIEW_DOCS, Permission.FILL_CHECKLISTS,
        Permission.VIEW_FMEA, Permission.VIEW_INSURANCE
    )
    private val reporter = setOf(Permission.VIEW_HSE, Permission.EDIT_HSE)
    private val reports = setOf(Permission.VIEW_REPORTS, Permission.EXPORT_REPORTS)
    private val fmeaEditor = setOf(Permission.VIEW_FMEA, Permission.EDIT_FMEA)

    private val map: Map<Role, Set<Permission>> = mapOf(
        Role.SUPER_ADMIN to Permission.entries.toSet(),
        Role.HSE_MANAGER to base + reporter + reports + fmeaEditor + setOf(
            Permission.VIEW_FIRE, Permission.VIEW_DEFENSE, Permission.VIEW_ENV, Permission.EDIT_ENV,
            Permission.EDIT_INSURANCE,
            Permission.MANAGE_CHECKLISTS, Permission.MANAGE_INSTRUCTIONS, Permission.VIEW_LOGS, Permission.MANAGE_SYNC
        ),
        Role.FIRE_MANAGER to base + reporter + reports + setOf(
            Permission.VIEW_FIRE, Permission.EDIT_FIRE, Permission.MANAGE_SYNC
        ),
        Role.MEDICAL_MANAGER to base + reports + setOf(
            Permission.VIEW_MEDICAL, Permission.EDIT_MEDICAL, Permission.MANAGE_SYNC
        ),
        Role.DEFENSE_MANAGER to base + reports + setOf(
            Permission.VIEW_DEFENSE, Permission.EDIT_DEFENSE, Permission.MANAGE_SYNC
        ),
        Role.ENV_MANAGER to base + reports + fmeaEditor + setOf(
            Permission.VIEW_ENV, Permission.EDIT_ENV, Permission.MANAGE_SYNC
        ),
        Role.DOC_CONTROL to base + setOf(
            Permission.MANAGE_DOCS, Permission.MANAGE_INSTRUCTIONS, Permission.VIEW_REPORTS,
            Permission.EXPORT_REPORTS, Permission.VIEW_LOGS
        ),
        Role.USER to base + reporter,
        Role.INSPECTOR to base + setOf(
            Permission.VIEW_HSE, Permission.VIEW_FIRE, Permission.VIEW_DEFENSE, Permission.VIEW_ENV,
            Permission.VIEW_REPORTS, Permission.EXPORT_REPORTS
        )
    )

    fun of(role: Role): Set<Permission> = map[role] ?: emptySet()

    /** نقش‌هایی که یک مجوز را دارند (برای اعلان‌های هدفمند) */
    fun rolesWith(permission: Permission): List<Role> =
        Role.entries.filter { map[it]?.contains(permission) == true }
}

/** وضعیت همگام‌سازی هر رکورد */
enum class SyncState { SYNCED, PENDING, FAILED, CONFLICT }

/** انواع گزارش HSE */
enum class HseReportType(val fa: String) {
    UNSAFE_CONDITION("شرایط ناایمن"),
    UNSAFE_BEHAVIOR("رفتار ناایمن"),
    INCIDENT("حادثه"),
    NEAR_MISS("شبه‌حادثه"),
    CORRECTIVE_ACTION("اقدام اصلاحی/پیشگیرانه");

    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: UNSAFE_CONDITION }
}

enum class Severity(val fa: String, val rank: Int) {
    LOW("کم", 1), MEDIUM("متوسط", 2), HIGH("زیاد", 3), CRITICAL("بحرانی", 4);
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: MEDIUM }
}

enum class HseStatus(val fa: String) {
    OPEN("باز"), IN_PROGRESS("در حال پیگیری"), CLOSED("بسته شده");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: OPEN }
}

enum class FireEquipmentType(val fa: String) {
    EXTINGUISHER("کپسول آتش‌نشانی"), HOSE_BOX("جعبه آتش‌نشانی"),
    SPRINKLER("اسپرینکلر"), ALARM("سیستم اعلام حریق"), HYDRANT("هیدرانت"),
    DETECTOR("دتکتور دود و حرارت"), EMERGENCY_LIGHT("چراغ اضطراری");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: EXTINGUISHER }
}

enum class FireStatus(val fa: String) {
    OK("سالم"), NEEDS_SERVICE("نیاز به سرویس"), FAULTY("معیوب");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: OK }
}

enum class MedicalType(val fa: String) {
    VISIT("مراجعه"), MEDICAL_INCIDENT("حادثه پزشکی"), ACTION("اقدام انجام‌شده");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: VISIT }
}

enum class DefenseType(val fa: String) {
    INSPECTION("گزارش بازدید"), VULNERABILITY("آسیب‌پذیری"),
    PROTECTION_ACTION("اقدام حفاظتی"), READINESS("وضعیت آمادگی");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: INSPECTION }
}

/** انواع رکوردهای زیست‌محیطی (محیط زیست) مطابق جنبه‌های مهم زیست‌محیطی مجتمع فولاد */
enum class EnvironmentalType(val fa: String) {
    WASTE("پسماند و ضایعات صنعتی"),
    WASTEWATER("پساب و فاضلاب"),
    AIR_EMISSION("آلودگی هوا و انتشار گازها"),
    HAZARDOUS_MATERIAL("مواد شیمیایی و خطرناک"),
    WATER_ENERGY("مصرف آب و انرژی"),
    ENV_MONITORING("پایش زیست‌محیطی"),
    ENV_INSPECTION("بازدید و عدم‌انطباق"),
    ENV_INCIDENT("حادثه و شکایت زیست‌محیطی");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: ENV_MONITORING }
}

/** حوزه‌های ریسک در ارزیابی FMEA: ایمنی، بهداشت و محیط زیست */
enum class FmeaRiskType(val fa: String) {
    SAFETY("ایمنی"), HEALTH("بهداشت"), ENVIRONMENT("محیط زیست");
    companion object { fun from(name: String?): FmeaRiskType? = entries.firstOrNull { it.name == name } }
}

/** اولویت اقدام (Action Priority) مطابق AIAG-VDA FMEA Handbook (2019) */
enum class ActionPriority(val fa: String, val short: String) {
    HIGH("بالا", "H"), MEDIUM("متوسط", "M"), LOW("پایین", "L");
    companion object { fun from(name: String?): ActionPriority? = entries.firstOrNull { it.name == name } }
}

/** وضعیت اقدام اصلاحی FMEA */
enum class FmeaActionStatus(val fa: String) {
    OPEN("باز / برنامه‌ریزی‌نشده"), IN_PROGRESS("در حال اجرا"), DONE("انجام‌شده و اثربخشی تأییدشده");
    companion object { fun from(name: String?): FmeaActionStatus = entries.firstOrNull { it.name == name } ?: OPEN }
}

/** نوع بیمه‌گذار / دارنده بیمه‌نامه */
enum class InsuranceOwnerType(val fa: String) {
    CONTRACTOR("پیمانکار"),
    COMPLEX("مجتمع");
    companion object { fun from(name: String?): InsuranceOwnerType = entries.firstOrNull { it.name == name } ?: CONTRACTOR }
}

/** انواع بیمه‌نامه‌های پیمانکاران و مجتمع */
enum class InsurancePolicyType(val fa: String) {
    LIABILITY("مسئولیت مدنی"),
    EMPLOYER_LIABILITY("مسئولیت کارفرما در قبال کارکنان"),
    THIRD_PARTY("مسئولیت در قبال اشخاص ثالث"),
    FIRE("آتش‌سوزی و انفجار"),
    ACCIDENT("حوادث شخصی"),
    MEDICAL("درمان و تکمیلی"),
    MACHINERY("ماشین‌آلات و تجهیزات"),
    INSTALLATION("نصب و راه‌اندازی"),
    ENVIRONMENTAL("مسئولیت زیست‌محیطی"),
    OTHER("سایر");
    companion object { fun from(name: String?): InsurancePolicyType = entries.firstOrNull { it.name == name } ?: OTHER }
}

enum class DocStatus(val fa: String) {
    DRAFT("پیش‌نویس"), APPROVED("تأیید شده"), OBSOLETE("منسوخ");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: DRAFT }
}

enum class ApprovalStatus(val fa: String) {
    PENDING("در انتظار تأیید"), APPROVED("تأیید شده"), REJECTED("رد شده");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: PENDING }
}

/** نوع درخواست ثبت‌شده از صفحه ورود برای مدیر کل سیستم */
enum class RequestKind(val fa: String) {
    ACCOUNT("ایجاد حساب کاربری"),
    PASSWORD_RESET("بازیابی رمز عبور");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: ACCOUNT }
}

/** وضعیت بررسی درخواست توسط مدیر کل سیستم */
enum class RequestStatus(val fa: String) {
    PENDING("در انتظار بررسی"), APPROVED("تأیید شده"), REJECTED("رد شده");
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: PENDING }
}

enum class SyncOpType { UPSERT, DELETE }

/** دسته‌بندی‌های پیش‌فرض برای فیلترها */
object Categories {
    val document = listOf("HSE", "بهداری", "آتش‌نشانی", "پدافند غیرعامل", "مدیریتی", "فنی و مهندسی")
    val instruction = listOf("ایمنی", "بهداشت", "محیط زیست", "آتش‌نشانی", "پدافند غیرعامل", "اداری")
    val checklist = listOf("ایمنی", "بهداری", "آتش‌نشانی", "پدافند غیرعامل", "محیط زیست")
}
