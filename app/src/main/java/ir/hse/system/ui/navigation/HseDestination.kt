package ir.hse.system.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

/** مسیرهای ناوبری سامانه */
object HseDestination {
    const val LOGIN = "login"
    const val MAIN = "main"
    const val HOME = "home"
    const val REPORTS = "reports"
    const val NOTIFICATIONS = "notifications"
    const val SETTINGS = "settings"
    const val MORE = "more"
    const val HSE = "hse"
    const val MEDICAL = "medical"
    const val FIRE = "fire"
    const val DEFENSE = "defense"
    const val ENV = "environment"
    const val FMEA = "fmea"
    const val INSURANCE = "insurance"
    const val CHECKLISTS = "checklists"
    const val DOCUMENTS = "documents"
    const val INSTRUCTIONS = "instructions"
    const val USERS = "users"
    const val SYNC = "sync"
    const val LOGS = "logs"
}

/** تب‌های نوار پایین */
data class BottomTab(val route: String, val label: String, val icon: ImageVector)

val bottomTabs = listOf(
    BottomTab(HseDestination.HOME, "خانه", Icons.Rounded.Home),
    BottomTab(HseDestination.REPORTS, "گزارش‌ها", Icons.Rounded.BarChart),
    BottomTab(HseDestination.NOTIFICATIONS, "اعلان‌ها", Icons.Rounded.Notifications),
    BottomTab(HseDestination.SETTINGS, "تنظیمات", Icons.Rounded.Settings),
    BottomTab(HseDestination.MORE, "بیشتر", Icons.Rounded.MoreHoriz)
)

/** منوی بخش‌های بیشتر (داخل تب بیشتر) */
data class MoreItem(val route: String, val label: String, val icon: ImageVector, val colorHex: Long)
