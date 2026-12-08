package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class RadarColors(
    val border: Color,
    val glassHighlight: Color,
    val bountyBadgeBg: Color,
    val bountyBadgeFg: Color,
    val newBadgeBg: Color,
    val newBadgeFg: Color,
    val criticalBg: Color,
    val criticalFg: Color,
    val highBg: Color,
    val highFg: Color,
    val mediumBg: Color,
    val mediumFg: Color,
    val lowBg: Color,
    val lowFg: Color
)

private val DarkRadarColors = RadarColors(
    border = ObsidianBorder,
    glassHighlight = ObsidianGlassHighlight,
    bountyBadgeBg = SignalMintContainer,
    bountyBadgeFg = OnSignalMintContainer,
    newBadgeBg = CyberCyanContainer,
    newBadgeFg = OnCyberCyanContainer,
    criticalBg = CriticalCoralContainer,
    criticalFg = OnCriticalCoralContainer,
    highBg = BountyAmberContainer,
    highFg = OnBountyAmberContainer,
    mediumBg = CyberCyanContainer,
    mediumFg = OnCyberCyanContainer,
    lowBg = ObsidianSurfaceHighest,
    lowFg = TextSecondaryDark
)

private val LightRadarColors = RadarColors(
    border = PaperBorder,
    glassHighlight = PaperGlassHighlight,
    bountyBadgeBg = EmeraldLightContainer,
    bountyBadgeFg = OnEmeraldLightContainer,
    newBadgeBg = CyanLightContainer,
    newBadgeFg = OnCyanLightContainer,
    criticalBg = CoralLightContainer,
    criticalFg = OnCoralLightContainer,
    highBg = AmberLightContainer,
    highFg = OnAmberLightContainer,
    mediumBg = CyanLightContainer,
    mediumFg = OnCyanLightContainer,
    lowBg = PaperSurfaceHighest,
    lowFg = TextSecondaryLight
)

val LocalRadarColors = staticCompositionLocalOf { DarkRadarColors }

private val DarkColorScheme = darkColorScheme(
    primary = SignalMint,
    onPrimary = ObsidianBg,
    primaryContainer = SignalMintContainer,
    onPrimaryContainer = OnSignalMintContainer,
    secondary = CyberCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = CyberCyanContainer,
    onSecondaryContainer = OnCyberCyanContainer,
    tertiary = BountyAmber,
    onTertiary = ObsidianBg,
    tertiaryContainer = BountyAmberContainer,
    onTertiaryContainer = OnBountyAmberContainer,
    error = CriticalCoral,
    onError = ObsidianBg,
    errorContainer = CriticalCoralContainer,
    onErrorContainer = OnCriticalCoralContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldLight,
    onPrimary = Color.White,
    primaryContainer = EmeraldLightContainer,
    onPrimaryContainer = OnEmeraldLightContainer,
    secondary = CyanLight,
    onSecondary = Color.White,
    secondaryContainer = CyanLightContainer,
    onSecondaryContainer = OnCyanLightContainer,
    tertiary = AmberLight,
    onTertiary = Color.White,
    tertiaryContainer = AmberLightContainer,
    onTertiaryContainer = OnAmberLightContainer,
    error = CoralLight,
    onError = Color.White,
    errorContainer = CoralLightContainer,
    onErrorContainer = OnCoralLightContainer,
    background = PaperBg,
    onBackground = TextPrimaryLight,
    surface = PaperSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = PaperSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = PaperSurface,
    surfaceContainer = PaperSurfaceHigh,
    surfaceContainerHigh = PaperSurfaceHighest,
    outline = PaperBorder,
    outlineVariant = PaperBorder
)

val BountyPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BountyPulseTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val radarColors = if (darkTheme) DarkRadarColors else LightRadarColors

    CompositionLocalProvider(LocalRadarColors provides radarColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BountyPulseTypography,
            shapes = BountyPulseShapes,
            content = content
        )
    }
}
