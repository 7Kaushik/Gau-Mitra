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
data class GauMitraSemanticColors(
    val healthy: Color = HealthyGreen,
    val healthyContainer: Color = HealthyGreenBg,
    val warning: Color = AttentionAmber,
    val warningContainer: Color = AttentionAmberBg,
    val critical: Color = CriticalRed,
    val criticalContainer: Color = CriticalRedBg,
    val info: Color = InfoTeal,
    val infoContainer: Color = InfoTealBg,
    val creamCanvas: Color = CreamBackground,
    val morningSeries: Color = ForestGreenPrimary,
    val eveningSeries: Color = HarvestGoldTertiary
)

val LocalGauMitraColors = staticCompositionLocalOf { GauMitraSemanticColors() }

private val LightColorScheme = lightColorScheme(
    primary = ForestGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = ForestGreenContainer,
    onPrimaryContainer = OnForestGreenContainer,
    secondary = WarmLeafSecondary,
    onSecondary = Color.White,
    secondaryContainer = WarmLeafContainer,
    onSecondaryContainer = OnWarmLeafContainer,
    tertiary = HarvestGoldTertiary,
    onTertiary = Color.White,
    tertiaryContainer = HarvestGoldContainer,
    onTertiaryContainer = OnHarvestGoldContainer,
    background = CreamBackground,
    onBackground = InkOnCream,
    surface = CreamSurface,
    onSurface = InkOnCream,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = MutedInkOnCream,
    outline = CreamOutline,
    outlineVariant = Color(0xFFE7E2D6),
    error = CriticalRed,
    onError = Color.White,
    errorContainer = CriticalRedBg,
    onErrorContainer = Color(0xFF690005)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkForestPrimary,
    onPrimary = DarkOnForestPrimary,
    primaryContainer = DarkForestContainer,
    onPrimaryContainer = DarkOnForestContainer,
    secondary = Color(0xFFAEC98A),
    onSecondary = Color(0xFF1F3708),
    secondaryContainer = Color(0xFF344E1A),
    onSecondaryContainer = Color(0xFFCBE7A6),
    tertiary = Color(0xFFFFB960),
    onTertiary = Color(0xFF472A00),
    tertiaryContainer = Color(0xFF663E00),
    onTertiaryContainer = Color(0xFFFFDDB7),
    background = DarkForestBackground,
    onBackground = DarkCreamText,
    surface = DarkForestSurface,
    onSurface = DarkCreamText,
    surfaceVariant = DarkForestSurfaceVariant,
    onSurfaceVariant = DarkMutedText,
    outline = Color(0xFF3E4E40),
    outlineVariant = Color(0xFF2B382D),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF56000A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val GauMitraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GauMitraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        GauMitraSemanticColors(
            healthy = Color(0xFF81C784),
            healthyContainer = Color(0xFF1B4321),
            warning = Color(0xFFFBBF24),
            warningContainer = Color(0xFF4A3206),
            critical = Color(0xFFFCA5A5),
            criticalContainer = Color(0xFF5C1919),
            info = Color(0xFF5EEAD4),
            infoContainer = Color(0xFF134E4A),
            creamCanvas = DarkForestBackground,
            morningSeries = Color(0xFF81C784),
            eveningSeries = Color(0xFFFFB960)
        )
    } else {
        GauMitraSemanticColors()
    }

    CompositionLocalProvider(LocalGauMitraColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GauMitraTypography,
            shapes = GauMitraShapes,
            content = content
        )
    }
}

object GauMitraThemeExtras {
    val colors: GauMitraSemanticColors
        @Composable get() = LocalGauMitraColors.current
}
