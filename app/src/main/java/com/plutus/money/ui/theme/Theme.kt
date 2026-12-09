package com.plutus.money.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// iOS system palette: grouped background, secondary grouped cards, system green/red.
private val Light = lightColorScheme(
    primary = Color(0xFF34C759),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF6E3),
    onPrimaryContainer = Color(0xFF0B5A22),
    secondaryContainer = Color(0xFFE5E5EA),
    onSecondaryContainer = Color(0xFF1C1C1E),
    background = Color(0xFFF2F2F7),
    onBackground = Color.Black,
    surface = Color(0xFFF2F2F7),
    onSurface = Color.Black,
    onSurfaceVariant = Color(0xFF8A8A8E),
    surfaceContainerLowest = Color(0xFFF2F2F7),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFE5E5EA),
    surfaceContainerHighest = Color(0xFFD1D1D6),
    outline = Color(0xFFC6C6C8),
    outlineVariant = Color(0xFFE0E0E3),
    error = Color(0xFFFF3B30),
    onError = Color.White,
    errorContainer = Color(0xFFFFE5E3),
    onErrorContainer = Color(0xFF8A1209),
    tertiary = Color(0xFFFF9500),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF30D158),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF0F3A1C),
    onPrimaryContainer = Color(0xFF30D158),
    secondaryContainer = Color(0xFF2C2C2E),
    onSecondaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFF98989F),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF1C1C1E),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF2C2C2E),
    surfaceContainerHighest = Color(0xFF3A3A3C),
    outline = Color(0xFF545458),
    outlineVariant = Color(0xFF38383A),
    error = Color(0xFFFF453A),
    onError = Color.White,
    errorContainer = Color(0xFF3D1210),
    onErrorContainer = Color(0xFFFF6961),
    tertiary = Color(0xFFFF9F0A),
)

/** Amount style: tabular figures so digits don't jitter as values change. */
val AmountFeatures = "tnum"

// Sizes follow iOS text styles: large title 34, title 22, headline/body 17, subhead 15, footnote 13, caption 12.
private val Type = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = AmountFeatures, letterSpacing = (-1).sp),
        displayMedium = t.displayMedium.copy(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = AmountFeatures, letterSpacing = (-1).sp),
        displaySmall = t.displaySmall.copy(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = AmountFeatures, letterSpacing = (-0.5).sp),
        headlineLarge = t.headlineLarge.copy(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = t.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        titleSmall = t.titleSmall.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        bodyLarge = t.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
        bodyMedium = t.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
        bodySmall = t.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
        labelLarge = t.labelLarge.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        labelMedium = t.labelMedium.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
        labelSmall = t.labelSmall.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    )
}

val TextStyle.amount get() = copy(fontFeatureSettings = AmountFeatures)

@Composable
fun PlutusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Type, content = content)
}
