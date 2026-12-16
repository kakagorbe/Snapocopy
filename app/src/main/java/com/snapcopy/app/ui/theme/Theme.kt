package com.snapcopy.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.snapcopy.app.R

private val BrandTeal = Color(0xFF0E7490)
private val BrandTealDark = Color(0xFF155E75)
private val BrandCyan = Color(0xFF67E8F9)
private val BrandGold = Color(0xFFD9A441)

private val LightColors = lightColorScheme(
    primary = BrandTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = BrandTealDark,
    secondary = BrandGold,
    background = Color(0xFFF8FAFC),
    surface = Color.White,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A)
)

private val DarkColors = darkColorScheme(
    primary = BrandCyan,
    onPrimary = Color(0xFF083344),
    primaryContainer = BrandTealDark,
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = BrandGold,
    background = Color(0xFF0B1220),
    surface = Color(0xFF111C2E),
    onBackground = Color(0xFFE2E8F0),
    onSurface = Color(0xFFE2E8F0)
)

// فونت فارسی استعداد داخل برنامه؛ متن‌های فارسی همیشه تمیز و درست دیده می‌شوند.
@OptIn(ExperimentalTextApi::class)
val Estedad = FontFamily(
    Font(
        R.font.estedad_variable,
        FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        R.font.estedad_variable,
        FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        R.font.estedad_variable,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

private val AppTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = Estedad),
        displayMedium = base.displayMedium.copy(fontFamily = Estedad),
        displaySmall = base.displaySmall.copy(fontFamily = Estedad),
        headlineLarge = base.headlineLarge.copy(fontFamily = Estedad),
        headlineMedium = base.headlineMedium.copy(fontFamily = Estedad),
        headlineSmall = base.headlineSmall.copy(fontFamily = Estedad),
        titleLarge = base.titleLarge.copy(fontFamily = Estedad),
        titleMedium = base.titleMedium.copy(fontFamily = Estedad),
        titleSmall = base.titleSmall.copy(fontFamily = Estedad),
        bodyLarge = base.bodyLarge.copy(fontFamily = Estedad),
        bodyMedium = base.bodyMedium.copy(fontFamily = Estedad),
        bodySmall = base.bodySmall.copy(fontFamily = Estedad),
        labelLarge = base.labelLarge.copy(fontFamily = Estedad),
        labelMedium = base.labelMedium.copy(fontFamily = Estedad),
        labelSmall = base.labelSmall.copy(fontFamily = Estedad)
    )
}

@Composable
fun SnapCopyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
