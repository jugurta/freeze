package com.mystios.kiosk.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = IceCyan,
    onPrimary = Color(0xFF042235),
    primaryContainer = Color(0xFF0C3B5E),
    onPrimaryContainer = Color(0xFFD6EEFF),
    secondary = IceBorder,
    onSecondary = Color(0xFF072338),
    secondaryContainer = Color(0xFF163554),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFF67E8F9),
    onTertiary = Color(0xFF042934),
    tertiaryContainer = Color(0xFF0D4457),
    onTertiaryContainer = Color(0xFFCFFAFE),
    background = DeepArctic,
    onBackground = Color(0xFFE6F3FC),
    surface = ArcticSurface,
    onSurface = Color(0xFFE6F3FC),
    surfaceVariant = ArcticCard,
    onSurfaceVariant = Color(0xFFA9C7DF),
    surfaceContainerLowest = Color(0xFF05101C),
    surfaceContainerLow = Color(0xFF0A1B2E),
    surfaceContainer = ArcticSurface,
    surfaceContainerHigh = ArcticCard,
    surfaceContainerHighest = Color(0xFF19395C),
    outline = Color(0xFF3E6A8F),
    outlineVariant = Color(0xFF1E4366)
)

private val LightColorScheme = lightColorScheme(
    primary = GlacierBlue,
    onPrimary = Color.White,
    primaryContainer = FrostContainer,
    onPrimaryContainer = Color(0xFF082F49),
    secondary = Color(0xFF0369A1),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF0891B2),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF164E63),
    background = FrostLightBg,
    onBackground = Color(0xFF082032),
    surface = FrostLightBg,
    onSurface = Color(0xFF082032),
    surfaceVariant = Color(0xFFE1EFF8),
    onSurfaceVariant = Color(0xFF365973),
    surfaceContainerLowest = FrostLightCard,
    surfaceContainerLow = Color(0xFFF6FAFD),
    surfaceContainer = Color(0xFFECF5FB),
    surfaceContainerHigh = Color(0xFFE3F0F9),
    surfaceContainerHighest = Color(0xFFD6E9F6),
    outline = Color(0xFF6492B5),
    outlineVariant = Color(0xFFBDDDF2)
)

private val HighContrastLightColorScheme = lightColorScheme(
    primary = Color(0xFF0026A3),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF001457),
    onPrimaryContainer = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE5E7EB),
    onSurfaceVariant = Color.Black,
    outline = Color.Black
)

private val HighContrastDarkColorScheme = darkColorScheme(
    primary = Color(0xFF8AB4FF),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFFBDD4FF),
    onPrimaryContainer = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1F2937),
    onSurfaceVariant = Color.White,
    outline = Color.White
)

@Composable
fun FreezeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        highContrast && darkTheme -> HighContrastDarkColorScheme
        highContrast && !darkTheme -> HighContrastLightColorScheme
        dynamicColor -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
