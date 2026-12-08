package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AccentTheme(val label: String, val isPro: Boolean) {
    INDIGO("Academic Indigo", false),
    SAGE("Forest Sage", true),
    TERRACOTTA("Warm Terracotta", true),
    PLUM("Midnight Plum", true)
}

enum class FontSizePreference(val label: String, val scale: Float) {
    SMALL("Compact", 0.92f),
    NORMAL("Default", 1.0f),
    LARGE("Large", 1.12f)
}

private fun lightSchemeFor(accent: AccentTheme): ColorScheme {
    val primary: Color
    val primaryContainer: Color
    val onPrimaryContainer: Color
    when (accent) {
        AccentTheme.INDIGO -> {
            primary = IndigoPrimary
            primaryContainer = LavenderContainer
            onPrimaryContainer = IndigoDeep
        }
        AccentTheme.SAGE -> {
            primary = SagePrimary
            primaryContainer = SageContainerLight
            onPrimaryContainer = Color(0xFF12352B)
        }
        AccentTheme.TERRACOTTA -> {
            primary = TerracottaPrimary
            primaryContainer = TerracottaContainerLight
            onPrimaryContainer = Color(0xFF4F1D11)
        }
        AccentTheme.PLUM -> {
            primary = PlumPrimary
            primaryContainer = PlumContainerLight
            onPrimaryContainer = Color(0xFF331B52)
        }
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = LavenderSecondary,
        onSecondary = Color.White,
        secondaryContainer = SurfaceVariantLight,
        onSecondaryContainer = InkPrimary,
        tertiary = SlateTertiary,
        onTertiary = Color.White,
        tertiaryContainer = SlateTertiaryContainer,
        onTertiaryContainer = IndigoDeep,
        background = AlabasterBg,
        onBackground = InkPrimary,
        surface = SurfaceWhite,
        onSurface = InkPrimary,
        surfaceVariant = SurfaceVariantLight,
        onSurfaceVariant = InkSecondary,
        outline = HairlineLight,
        outlineVariant = Color(0xFFE7ECF5),
        error = DangerRed,
        onError = Color.White,
        errorContainer = DangerContainer,
        onErrorContainer = Color(0xFF6B1420),
        surfaceContainerLowest = SurfaceWhite,
        surfaceContainerLow = Color(0xFFFAFBFD),
        surfaceContainer = SurfaceWhite,
        surfaceContainerHigh = SurfaceVariantLight,
        surfaceContainerHighest = Color(0xFFE5EAF4)
    )
}

private fun darkSchemeFor(accent: AccentTheme): ColorScheme {
    val primary: Color
    val primaryContainer: Color
    when (accent) {
        AccentTheme.INDIGO -> {
            primary = IndigoPrimaryDark
            primaryContainer = LavenderContainerDark
        }
        AccentTheme.SAGE -> {
            primary = SagePrimaryDark
            primaryContainer = SageContainerDark
        }
        AccentTheme.TERRACOTTA -> {
            primary = TerracottaPrimaryDark
            primaryContainer = TerracottaContainerDark
        }
        AccentTheme.PLUM -> {
            primary = PlumPrimaryDark
            primaryContainer = PlumContainerDark
        }
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF0E1838),
        primaryContainer = primaryContainer,
        onPrimaryContainer = InkDarkPrimary,
        secondary = Color(0xFFB5C0E0),
        onSecondary = Color(0xFF1A223A),
        secondaryContainer = SurfaceVariantDark,
        onSecondaryContainer = InkDarkPrimary,
        tertiary = Color(0xFFCBB8F5),
        onTertiary = Color(0xFF281945),
        tertiaryContainer = Color(0xFF362859),
        onTertiaryContainer = InkDarkPrimary,
        background = MidnightBg,
        onBackground = InkDarkPrimary,
        surface = SurfaceDark,
        onSurface = InkDarkPrimary,
        surfaceVariant = SurfaceVariantDark,
        onSurfaceVariant = InkDarkSecondary,
        outline = HairlineDark,
        outlineVariant = Color(0xFF232C45),
        error = Color(0xFFFF8A96),
        onError = Color(0xFF5E0B18),
        errorContainer = Color(0xFF4D1A23),
        onErrorContainer = Color(0xFFFFD9DD),
        surfaceContainerLowest = MidnightBg,
        surfaceContainerLow = SurfaceDark,
        surfaceContainer = Color(0xFF1B2338),
        surfaceContainerHigh = SurfaceVariantDark,
        surfaceContainerHighest = Color(0xFF283452)
    )
}

val StudyMateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudyMateTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentTheme: AccentTheme = AccentTheme.INDIGO,
    fontSizePreference: FontSizePreference = FontSizePreference.NORMAL,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (isDark) darkSchemeFor(accentTheme) else lightSchemeFor(accentTheme)
    val typography = buildStudyMateTypography(fontSizePreference.scale)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = StudyMateShapes,
        content = content
    )
}
