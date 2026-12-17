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
import androidx.compose.ui.graphics.Color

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
    themeId: String = "rose",
    content: @Composable () -> Unit
) {
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val accent = when (themeId) {
        "violet" -> Color(0xFF7654A8)
        "ocean" -> Color(0xFF247A91)
        "sage" -> Color(0xFF527B68)
        else -> Color(0xFFC51C83)
    }
    val accentContainer = when {
        darkTheme -> when (themeId) {
            "violet" -> Color(0xFF49365F)
            "ocean" -> Color(0xFF244B57)
            "sage" -> Color(0xFF304A3A)
            else -> Color(0xFF63334D)
        }
        else -> when (themeId) {
            "violet" -> Color(0xFFEDE4F8)
            "ocean" -> Color(0xFFDCEFF3)
            "sage" -> Color(0xFFE2EFE6)
            else -> Color(0xFFF8E2EF)
        }
    }
    val colorScheme = baseScheme.copy(
        primary = accent,
        secondary = accent,
        tertiary = accent,
        primaryContainer = accentContainer,
        secondaryContainer = accentContainer,
        tertiaryContainer = accentContainer
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
