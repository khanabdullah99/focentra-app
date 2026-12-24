package com.example.ui.theme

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
data class FocentraExtendedColors(
    val bgTop: Color,
    val bgBottom: Color,
    val bgGlow: Color,
    val forestDeep: Color,
    val emerald: Color,
    val card: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val cardBorderStrong: Color,
    val divider: Color,
    val ringTrack: Color,
    val highlight: Color,
    val amberAccent: Color,
    val amberHighlight: Color,
    val amberContainer: Color,
    val nightRoomBg: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val textMuted: Color,
    val isDark: Boolean
)

private val DarkExtended = FocentraExtendedColors(
    bgTop = ForestBgSecondary,
    bgBottom = ForestBgPrimary,
    bgGlow = ForestGlow,
    forestDeep = ForestDeep,
    emerald = ForestEmerald,
    card = CardDark,
    cardElevated = CardElevatedDark,
    cardBorder = CardBorderDark,
    cardBorderStrong = CardBorderStrongDark,
    divider = Color(0x18FFFFFF),
    ringTrack = TrackDark,
    highlight = EmeraldHighlight,
    amberAccent = AmberFocus,
    amberHighlight = AmberHighlight,
    amberContainer = AmberContainerDark,
    nightRoomBg = Color(0xFF07110D),
    warning = WarningGold,
    warningContainer = WarningGoldContainer,
    danger = DangerCoral,
    dangerContainer = DangerCoralContainer,
    info = InfoMint,
    textMuted = TextTertiaryDark,
    isDark = true
)

private val LightExtended = FocentraExtendedColors(
    bgTop = Color(0xFFE3F2EA),
    bgBottom = BackgroundLight,
    bgGlow = Color(0xFFBDE8D1),
    forestDeep = Color(0xFFD6EDE1),
    emerald = Color(0xFF087D55),
    card = SurfaceLight.copy(alpha = 0.94f),
    cardElevated = SurfaceElevatedLight.copy(alpha = 0.96f),
    cardBorder = BorderLight,
    cardBorderStrong = Color(0xFFB2CCC0),
    divider = Color(0xFFD9E6DE),
    ringTrack = TrackLight,
    highlight = EmeraldPrimaryLight,
    amberAccent = Color(0xFFE87717),
    amberHighlight = Color(0xFFD49218),
    amberContainer = Color(0xFFFFEFE0),
    nightRoomBg = Color(0xFF10201A),
    warning = Color(0xFFB47800),
    warningContainer = Color(0xFFFFF3D6),
    danger = Color(0xFFD63B3B),
    dangerContainer = Color(0xFFFFE5E5),
    info = Color(0xFF0C8B6E),
    textMuted = Color(0xFF5A7064),
    isDark = false
)

val LocalFocentraColors = staticCompositionLocalOf { DarkExtended }

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = ForestBgPrimary,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldHighlight,
    secondary = EmeraldHighlight,
    onSecondary = ForestBgPrimary,
    secondaryContainer = CardElevatedDark,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = AmberFocus,
    onTertiary = ForestBgPrimary,
    background = ForestBgPrimary,
    onBackground = TextPrimaryDark,
    surface = CardDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = CardElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = CardBorderDark,
    outlineVariant = TrackDark,
    error = DangerCoral,
    onError = ForestBgPrimary,
    errorContainer = DangerCoralContainer,
    onErrorContainer = DangerCoral
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = TextPrimaryLight,
    secondary = Color(0xFF087D55),
    onSecondary = Color.White,
    secondaryContainer = SurfaceElevatedLight,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = Color(0xFFE87717),
    onTertiary = Color.White,
    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = BorderLight,
    outlineVariant = TrackLight,
    error = Color(0xFFD63B3B),
    onError = Color.White,
    errorContainer = Color(0xFFFFE5E5),
    onErrorContainer = Color(0xFF8C1D1D)
)

val FocentraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object FocentraThemeTokens {
    val colors: FocentraExtendedColors
        @Composable get() = LocalFocentraColors.current
}

@Composable
fun FocentraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtended else LightExtended

    CompositionLocalProvider(LocalFocentraColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FocentraTypography,
            shapes = FocentraShapes,
            content = content
        )
    }
}
