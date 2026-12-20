package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ShieldSemanticColors(
    val shieldActive: Color,
    val shieldActiveContainer: Color,
    val blocked: Color,
    val blockedContainer: Color,
    val safeSearch: Color,
    val safeSearchContainer: Color,
    val warning: Color,
    val subtleBorder: Color,
    val mutedText: Color,
)

val LocalShieldColors = staticCompositionLocalOf {
    ShieldSemanticColors(
        shieldActive = Emerald400,
        shieldActiveContainer = Emerald900.copy(alpha = 0.45f),
        blocked = Coral400,
        blockedContainer = Coral900.copy(alpha = 0.55f),
        safeSearch = Teal400,
        safeSearchContainer = Teal900.copy(alpha = 0.45f),
        warning = Amber400,
        subtleBorder = ObsidianBorder,
        mutedText = SlateTextMuted,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = Emerald400,
    onPrimary = Color(0xFF022C22),
    primaryContainer = Emerald900,
    onPrimaryContainer = Emerald100,
    secondary = Teal400,
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Teal900,
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Amber400,
    onTertiary = Color(0xFF451A03),
    error = Coral400,
    onError = Color(0xFF450A0A),
    errorContainer = Coral900,
    onErrorContainer = Color(0xFFFEE2E2),
    background = ObsidianBg,
    onBackground = SlateTextPrimary,
    surface = ObsidianSurface,
    onSurface = SlateTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = SlateTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF283549),
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder.copy(alpha = 0.6f),
)

private val LightColorScheme = lightColorScheme(
    primary = Emerald600,
    onPrimary = Color.White,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald900,
    secondary = Teal500,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Teal900,
    tertiary = Amber500,
    onTertiary = Color.White,
    error = Coral500,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Coral900,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFCBD5E1),
    outline = LightBorder,
    outlineVariant = LightBorder.copy(alpha = 0.7f),
)

private val SafeGuardShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SafeGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val shieldColors = if (darkTheme) {
        ShieldSemanticColors(
            shieldActive = Emerald400,
            shieldActiveContainer = Emerald900.copy(alpha = 0.45f),
            blocked = Coral400,
            blockedContainer = Coral900.copy(alpha = 0.55f),
            safeSearch = Teal400,
            safeSearchContainer = Teal900.copy(alpha = 0.45f),
            warning = Amber400,
            subtleBorder = ObsidianBorder,
            mutedText = SlateTextMuted,
        )
    } else {
        ShieldSemanticColors(
            shieldActive = Emerald600,
            shieldActiveContainer = Emerald100,
            blocked = Coral500,
            blockedContainer = Color(0xFFFEE2E2),
            safeSearch = Teal500,
            safeSearchContainer = Color(0xFFE0F2FE),
            warning = Amber500,
            subtleBorder = LightBorder,
            mutedText = LightTextMuted,
        )
    }

    CompositionLocalProvider(LocalShieldColors provides shieldColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SafeGuardTypography,
            shapes = SafeGuardShapes,
            content = content,
        )
    }
}
