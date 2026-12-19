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

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = OnDarkEmerald,
    primaryContainer = DarkForestContainer,
    onPrimaryContainer = OnDarkForestContainer,
    secondary = DarkSageSecondary,
    onSecondary = OnDarkSage,
    secondaryContainer = DarkMossContainer,
    onSecondaryContainer = OnDarkMossContainer,
    tertiary = DarkAmberTertiary,
    onTertiary = OnDarkAmber,
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = OnDarkAmberContainer,
    background = NightCanopyBg,
    onBackground = OnNightCanopy,
    surface = NightLeafSurface,
    onSurface = OnNightCanopy,
    surfaceVariant = NightElevatedSurface,
    onSurfaceVariant = MutedNightSage,
    outline = OutlineNight,
    error = DarkAlertRed,
    errorContainer = DarkAlertContainer
)

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = OnForestPrimary,
    primaryContainer = SageContainer,
    onPrimaryContainer = OnSageContainer,
    secondary = LeafSecondary,
    onSecondary = OnLeafSecondary,
    secondaryContainer = MossContainer,
    onSecondaryContainer = OnMossContainer,
    tertiary = HarvestAmber,
    onTertiary = OnHarvestAmber,
    tertiaryContainer = AmberWash,
    onTertiaryContainer = OnAmberWash,
    background = ParchmentBg,
    onBackground = OnParchment,
    surface = CreamSurface,
    onSurface = OnParchment,
    surfaceVariant = SoftLeafSurface,
    onSurfaceVariant = MutedPine,
    outline = OutlineBotanical,
    error = AlertTerracotta,
    onError = OnAlertTerracotta,
    errorContainer = AlertRoseWash,
    onErrorContainer = OnAlertRoseWash
)

val DaunSehatShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DaunSehatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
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
        shapes = DaunSehatShapes,
        content = content
    )
}
