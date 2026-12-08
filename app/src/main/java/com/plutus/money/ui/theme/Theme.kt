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

private val Light = lightColorScheme(
    primary = Color(0xFF13795B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EFE2),
    onPrimaryContainer = Color(0xFF06311F),
    secondaryContainer = Color(0xFFE9E6DD),
    onSecondaryContainer = Color(0xFF2B2A26),
    background = Color(0xFFF7F5F0),
    onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFF7F5F0),
    onSurface = Color(0xFF1B1C1A),
    onSurfaceVariant = Color(0xFF65675F),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF1EEE7),
    surfaceContainerHigh = Color(0xFFEAE7DF),
    outlineVariant = Color(0xFFE2DED4),
    error = Color(0xFFC2410C),
    errorContainer = Color(0xFFFDE7DC),
    onErrorContainer = Color(0xFF6B2306),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF5FD3A6),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF123B2F),
    onPrimaryContainer = Color(0xFFC6F0DC),
    secondaryContainer = Color(0xFF2A2B27),
    onSecondaryContainer = Color(0xFFE6E2D8),
    background = Color(0xFF0F1211),
    onBackground = Color(0xFFE6E3DC),
    surface = Color(0xFF0F1211),
    onSurface = Color(0xFFE6E3DC),
    onSurfaceVariant = Color(0xFFA3A69D),
    surfaceContainerLowest = Color(0xFF0B0D0C),
    surfaceContainerLow = Color(0xFF181C1A),
    surfaceContainer = Color(0xFF1C201E),
    surfaceContainerHigh = Color(0xFF242826),
    outlineVariant = Color(0xFF2E322F),
    error = Color(0xFFFF9466),
    errorContainer = Color(0xFF4A1E0B),
    onErrorContainer = Color(0xFFFFD9C8),
)

/** Amount style: tabular figures so digits don't jitter as values change. */
val AmountFeatures = "tnum"

private val Type = Typography().let { t ->
    t.copy(
        displayMedium = t.displayMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = AmountFeatures, letterSpacing = (-1).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = AmountFeatures),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

val TextStyle.amount get() = copy(fontFeatureSettings = AmountFeatures)

@Composable
fun PlutusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Type, content = content)
}
