package ir.hse.system.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

// رنگ‌های سازمانی سامانه HSE
object HseColors {
    val DarkBlue = Color(0xFF0A2540)      // آبی تیره
    val OrgBlue = Color(0xFF1E5F8A)       // آبی سازمانی
    val SafetyGreen = Color(0xFF198754)   // سبز ایمنی
    val WarningOrange = Color(0xFFF39C12) // نارنجی هشدار
    val DangerRed = Color(0xFFDC3545)     // قرمز خطر
    val Background = Color(0xFFF4F7FA)    // پس‌زمینه
    val LightBlue = Color(0xFFE8F1F8)
    val CardWhite = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFF12263A)
    val TextSecondary = Color(0xFF5B7083)
    val Purple = Color(0xFF6F42C1)
    val Teal = Color(0xFF20A39E)

    // رنگ‌های مکمل طراحی جدید
    val NavyDeep = Color(0xFF071A33)      // آبی بسیار تیره (پس‌زمینه صفحات تیره)
    val NavyBar = Color(0xFF0A2342)       // نوار پایین
    val BrightGreen = Color(0xFF22C55E)   // سبز روشن (تأکید)
    val BrightGreenSoft = Color(0xFF38D66B)
    val SkyBlue = Color(0xFF2563EB)       // آبی روشن (آیکون‌ها)
    val Violet = Color(0xFF7C3AED)        // بنفش (آیکون‌ها)
    val Amber = Color(0xFFF59E0B)         // نارنجی کهربایی (آیکون‌ها)
    val RedBright = Color(0xFFEF4444)     // قرمز روشن (آیکون‌ها)
    val TealBright = Color(0xFF14B8A6)    // فیروزه‌ای (آیکون‌ها)
    val FieldBorder = Color(0xFFD6E0EA)   // حاشیه فیلدهای ورود
    val SurfaceSoft = Color(0xFFF7FAFC)   // کارت‌های آماری
}

private val LightScheme: ColorScheme = lightColorScheme(
    primary = HseColors.OrgBlue,
    onPrimary = Color.White,
    primaryContainer = HseColors.LightBlue,
    onPrimaryContainer = HseColors.DarkBlue,
    secondary = HseColors.SafetyGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2F3EA),
    onSecondaryContainer = HseColors.SafetyGreen,
    tertiary = HseColors.WarningOrange,
    onTertiary = Color.White,
    error = HseColors.DangerRed,
    onError = Color.White,
    background = HseColors.Background,
    onBackground = HseColors.TextPrimary,
    surface = HseColors.CardWhite,
    onSurface = HseColors.TextPrimary,
    surfaceVariant = HseColors.LightBlue,
    onSurfaceVariant = HseColors.TextSecondary,
    outline = Color(0xFFC6D3DE)
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF7FB3D9),
    onPrimary = HseColors.DarkBlue,
    primaryContainer = HseColors.OrgBlue,
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF74C69D),
    onSecondary = HseColors.DarkBlue,
    tertiary = HseColors.WarningOrange,
    error = Color(0xFFFF6B7A),
    background = Color(0xFF0D1B26),
    onBackground = Color(0xFFE6EEF5),
    surface = Color(0xFF132430),
    onSurface = Color(0xFFE6EEF5),
    surfaceVariant = Color(0xFF1E3448),
    onSurfaceVariant = Color(0xFFA9BCCB),
    outline = Color(0xFF3E5A72)
)

@Composable
fun HseTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // رابط کاربری سامانه کاملاً فارسی و راست‌به‌چپ است
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = HseTypography,
            content = content
        )
    }
}
