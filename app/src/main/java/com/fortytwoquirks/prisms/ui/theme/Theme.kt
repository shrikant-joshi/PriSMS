package com.fortytwoquirks.prisms.ui.theme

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
import com.fortytwoquirks.prisms.domain.AccentTheme
import com.fortytwoquirks.prisms.domain.FontSizeOption
import com.fortytwoquirks.prisms.domain.ThemeMode

object AppPalette {
    val Sky = Color(0xFF38BDF8)
    val SkyDark = Color(0xFF0284C7)
    val Emerald = Color(0xFF22C55E)
    val Amber = Color(0xFFF59E0B)
    val Rose = Color(0xFFF43F5E)
    val Violet = Color(0xFFA78BFA)
    val Teal = Color(0xFF2DD4BF)
}

data class AccentColors(
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
    val lightPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color
)

fun accentColorsFor(accent: AccentTheme): AccentColors = when (accent) {
    AccentTheme.SKY -> AccentColors(
        darkPrimary = Color(0xFF38BDF8),
        darkOnPrimary = Color(0xFF04141F),
        darkContainer = Color(0xFF0B2E42),
        darkOnContainer = Color(0xFFBDE8FF),
        lightPrimary = Color(0xFF0284C7),
        lightContainer = Color(0xFFE0F2FE),
        lightOnContainer = Color(0xFF0C4A6E)
    )
    AccentTheme.EMERALD -> AccentColors(
        darkPrimary = Color(0xFF34D399),
        darkOnPrimary = Color(0xFF022116),
        darkContainer = Color(0xFF0B3224),
        darkOnContainer = Color(0xFFB6F7DE),
        lightPrimary = Color(0xFF059669),
        lightContainer = Color(0xFFD1FAE5),
        lightOnContainer = Color(0xFF064E3B)
    )
    AccentTheme.VIOLET -> AccentColors(
        darkPrimary = Color(0xFFA78BFA),
        darkOnPrimary = Color(0xFF1A0E3D),
        darkContainer = Color(0xFF2A1D54),
        darkOnContainer = Color(0xFFE6DDFF),
        lightPrimary = Color(0xFF7C3AED),
        lightContainer = Color(0xFFEDE9FE),
        lightOnContainer = Color(0xFF4C1D95)
    )
    AccentTheme.AMBER -> AccentColors(
        darkPrimary = Color(0xFFFBBF24),
        darkOnPrimary = Color(0xFF261700),
        darkContainer = Color(0xFF3B2804),
        darkOnContainer = Color(0xFFFDE8B0),
        lightPrimary = Color(0xFFD97706),
        lightContainer = Color(0xFFFEF3C7),
        lightOnContainer = Color(0xFF78350F)
    )
    AccentTheme.ROSE -> AccentColors(
        darkPrimary = Color(0xFFFB7185),
        darkOnPrimary = Color(0xFF2E040E),
        darkContainer = Color(0xFF42101D),
        darkOnContainer = Color(0xFFFFDCE2),
        lightPrimary = Color(0xFFE11D48),
        lightContainer = Color(0xFFFFE4E6),
        lightOnContainer = Color(0xFF881337)
    )
    AccentTheme.TEAL -> AccentColors(
        darkPrimary = Color(0xFF2DD4BF),
        darkOnPrimary = Color(0xFF03201C),
        darkContainer = Color(0xFF0A332E),
        darkOnContainer = Color(0xFFB9F7EE),
        lightPrimary = Color(0xFF0D9488),
        lightContainer = Color(0xFFCCFBF1),
        lightOnContainer = Color(0xFF134E4A)
    )
}

private fun amoledScheme(accent: AccentColors) = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = accent.darkOnPrimary,
    primaryContainer = accent.darkContainer,
    onPrimaryContainer = accent.darkOnContainer,
    secondary = AppPalette.Emerald,
    onSecondary = Color(0xFF052412),
    secondaryContainer = Color(0xFF0D2E1C),
    onSecondaryContainer = Color(0xFFB8F5CE),
    tertiary = AppPalette.Amber,
    onTertiary = Color(0xFF261800),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF111318),
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF090B0E),
    surfaceContainer = Color(0xFF101318),
    surfaceContainerHigh = Color(0xFF161A21),
    surfaceContainerHighest = Color(0xFF1E232C),
    outline = Color(0xFF272D38),
    outlineVariant = Color(0xFF181C24),
    error = AppPalette.Rose,
    onError = Color(0xFFFFFFFF)
)

private fun darkScheme(accent: AccentColors) = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = accent.darkOnPrimary,
    primaryContainer = accent.darkContainer,
    onPrimaryContainer = accent.darkOnContainer,
    secondary = AppPalette.Emerald,
    onSecondary = Color(0xFF052412),
    secondaryContainer = Color(0xFF123622),
    onSecondaryContainer = Color(0xFFB8F5CE),
    tertiary = AppPalette.Amber,
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF0F172A),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainer = Color(0xFF162033),
    surfaceContainerHigh = Color(0xFF1E293B),
    outline = Color(0xFF334155),
    error = AppPalette.Rose
)

private fun lightScheme(accent: AccentColors) = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = Color.White,
    primaryContainer = accent.lightContainer,
    onPrimaryContainer = accent.lightOnContainer,
    secondary = Color(0xFF15803D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCFCE7),
    onSecondaryContainer = Color(0xFF14532D),
    tertiary = Color(0xFFB45309),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFE11D48)
)

private fun scaledTypography(scale: Float): Typography = Typography(
    titleLarge = TextStyle(
        fontSize = (19f * scale).sp,
        lineHeight = (24f * scale).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = (15f * scale).sp,
        lineHeight = (20f * scale).sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontSize = (13.5f * scale).sp,
        lineHeight = (18f * scale).sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = (14f * scale).sp,
        lineHeight = (19.5f * scale).sp
    ),
    bodyMedium = TextStyle(
        fontSize = (13f * scale).sp,
        lineHeight = (17.5f * scale).sp
    ),
    bodySmall = TextStyle(
        fontSize = (11.5f * scale).sp,
        lineHeight = (15.5f * scale).sp
    ),
    labelLarge = TextStyle(
        fontSize = (13f * scale).sp,
        lineHeight = (17f * scale).sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontSize = (11.5f * scale).sp,
        lineHeight = (15f * scale).sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = (10.5f * scale).sp,
        lineHeight = (13.5f * scale).sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun PriSmsTheme(
    themeMode: ThemeMode,
    accentTheme: AccentTheme = AccentTheme.SKY,
    fontSize: FontSizeOption = FontSizeOption.NORMAL,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val accent = accentColorsFor(accentTheme)
    val colors = when (themeMode) {
        ThemeMode.AMOLED -> amoledScheme(accent)
        ThemeMode.DARK -> darkScheme(accent)
        ThemeMode.LIGHT -> lightScheme(accent)
        ThemeMode.SYSTEM -> if (systemDark) amoledScheme(accent) else lightScheme(accent)
    }

    MaterialTheme(
        colorScheme = colors,
        typography = scaledTypography(fontSize.scale),
        content = content
    )
}
