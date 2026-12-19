package app.feedometer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.feedometer.brand.BrandIdentity

private val LightColors = lightColorScheme(
    primary = Color(BrandIdentity.CyanOnLight), onPrimary = Color.White,
    primaryContainer = Color(BrandIdentity.Cyan), onPrimaryContainer = Color(BrandIdentity.CyanInk),
    secondary = Color(0xFF4E6267), secondaryContainer = Color(0xFFDCEEF0), onSecondaryContainer = Color(0xFF22373B),
    background = Color(0xFFF5F7F8), onBackground = Color(0xFF202528),
    surface = Color(0xFFFCFDFD), onSurface = Color(0xFF202528),
    surfaceVariant = Color(0xFFE6ECEE), onSurfaceVariant = Color(0xFF536065),
    outline = Color(0xFF6F7A7E), outlineVariant = Color(0xFFD2DADD),
)
private val DarkColors = darkColorScheme(
    primary = Color(BrandIdentity.Cyan), onPrimary = Color(BrandIdentity.CyanInk),
    primaryContainer = Color(0xFF163C43), onPrimaryContainer = Color(0xFFC6F6FC),
    secondary = Color(0xFFB7C8CC), secondaryContainer = Color(0xFF29393D), onSecondaryContainer = Color(0xFFDDECEF),
    background = Color(0xFF16181B), onBackground = Color(0xFFE4E7EB),
    surface = Color(BrandIdentity.Charcoal), onSurface = Color(0xFFE4E7EB),
    surfaceVariant = Color(0xFF282D32), onSurfaceVariant = Color(0xFFBBC3CA),
    outline = Color(0xFF8F999F), outlineVariant = Color(0xFF3A4248),
)

@Composable
fun FeedometerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = Typography(
            headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
            headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 35.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp),
            titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
            titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 25.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
            labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        ), content = content)
}
