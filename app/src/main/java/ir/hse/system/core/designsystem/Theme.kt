package ir.hse.system.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = HseTypography,
        content = content
    )
}
