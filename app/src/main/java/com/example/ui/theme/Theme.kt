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
import com.example.model.ThemePreference

@Immutable
data class ZenExtendedColors(
    val isDark: Boolean,
    val auraGlow: Color,
    val ringTrack: Color,
    val medallionRim: Color,
    val washiGradientTop: Color,
    val washiGradientBottom: Color
)

val LocalZenColors = staticCompositionLocalOf {
    ZenExtendedColors(
        isDark = false,
        auraGlow = WashiBronzePrimary,
        ringTrack = WashiOutline,
        medallionRim = WashiBronzeContainer,
        washiGradientTop = WashiBackground,
        washiGradientBottom = WashiSurfaceVariant
    )
}

private val WashiLightColorScheme = lightColorScheme(
    primary = WashiBronzePrimary,
    onPrimary = WashiOnPrimary,
    primaryContainer = WashiBronzeContainer,
    onPrimaryContainer = WashiOnBronzeContainer,
    secondary = WashiMossSecondary,
    onSecondary = WashiOnSecondary,
    secondaryContainer = WashiMossContainer,
    onSecondaryContainer = WashiOnMossContainer,
    tertiary = WashiSandalwoodTertiary,
    onTertiary = WashiOnPrimary,
    background = WashiBackground,
    onBackground = WashiSumiInk,
    surface = WashiSurface,
    onSurface = WashiSumiInk,
    surfaceVariant = WashiSurfaceVariant,
    onSurfaceVariant = WashiMutedInk,
    outline = WashiOutline,
    error = WashiError,
    onError = WashiOnPrimary
)

private val TempleNightColorScheme = darkColorScheme(
    primary = TempleLanternGold,
    onPrimary = TempleOnPrimary,
    primaryContainer = TempleGoldContainer,
    onPrimaryContainer = TempleOnGoldContainer,
    secondary = TempleSageSecondary,
    onSecondary = TempleOnSecondary,
    secondaryContainer = TempleSageContainer,
    onSecondaryContainer = TempleOnSageContainer,
    tertiary = TempleClayTertiary,
    onTertiary = TempleOnPrimary,
    background = TempleBackground,
    onBackground = TempleParchment,
    surface = TempleSurface,
    onSurface = TempleParchment,
    surfaceVariant = TempleSurfaceVariant,
    onSurfaceVariant = TempleMutedStone,
    outline = TempleOutline,
    error = TempleError,
    onError = TempleOnPrimary
)

private val ZenShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZazenBellTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.WASHI_LIGHT -> false
        ThemePreference.TEMPLE_DARK -> true
    }

    val colorScheme = if (useDark) TempleNightColorScheme else WashiLightColorScheme
    val zenExtended = if (useDark) {
        ZenExtendedColors(
            isDark = true,
            auraGlow = TempleLanternGold,
            ringTrack = TempleOutline,
            medallionRim = TempleGoldContainer,
            washiGradientTop = TempleBackground,
            washiGradientBottom = Color(0xFF1D1A16)
        )
    } else {
        ZenExtendedColors(
            isDark = false,
            auraGlow = WashiBronzePrimary,
            ringTrack = WashiOutline,
            medallionRim = WashiBronzeContainer,
            washiGradientTop = WashiBackground,
            washiGradientBottom = Color(0xFFEEE7D8)
        )
    }

    CompositionLocalProvider(LocalZenColors provides zenExtended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZenTypography,
            shapes = ZenShapes,
            content = content
        )
    }
}
