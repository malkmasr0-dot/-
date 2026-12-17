package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = OnTerracotta,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = OnTerracottaContainer,
    secondary = NileTealSecondary,
    onSecondary = OnNileTeal,
    secondaryContainer = NileTealContainer,
    onSecondaryContainer = OnNileTealContainer,
    tertiary = AmberGoldTertiary,
    onTertiary = OnAmberGold,
    tertiaryContainer = AmberGoldContainer,
    onTertiaryContainer = OnAmberGoldContainer,
    background = WarmLinenBackground,
    onBackground = EspressoOnBackground,
    surface = WarmLinenSurface,
    onSurface = EspressoOnSurface,
    surfaceVariant = WarmSandSurfaceContainer,
    onSurfaceVariant = ClayOnSurfaceVariant,
    surfaceContainerLowest = WarmSandSurfaceContainerLowest,
    surfaceContainerLow = WarmSandSurfaceContainerLow,
    surfaceContainer = WarmSandSurfaceContainer,
    surfaceContainerHigh = WarmSandSurfaceContainerHigh,
    surfaceContainerHighest = WarmSandSurfaceContainerHighest,
    outline = ClayOutline,
    outlineVariant = ClayOutlineVariant,
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorRedContainer,
    onErrorContainer = OnErrorRedContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkTerracottaPrimary,
    onPrimary = DarkOnTerracotta,
    primaryContainer = DarkTerracottaContainer,
    onPrimaryContainer = DarkOnTerracottaContainer,
    secondary = DarkNileTealSecondary,
    onSecondary = DarkOnNileTeal,
    secondaryContainer = DarkNileTealContainer,
    onSecondaryContainer = DarkOnNileTealContainer,
    tertiary = DarkAmberGoldTertiary,
    onTertiary = DarkOnAmberGold,
    tertiaryContainer = DarkAmberGoldContainer,
    onTertiaryContainer = DarkOnAmberGoldContainer,
    background = DarkEspressoBackground,
    onBackground = DarkLinenOnBackground,
    surface = DarkEspressoSurface,
    onSurface = DarkLinenOnBackground,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkMutedClayOnSurfaceVariant,
    surfaceContainerLowest = DarkEspressoBackground,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkClayOutline,
    outlineVariant = DarkClayOutlineVariant
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun DolabMasrTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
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

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
