package com.example.photoguardapp.ui.theme

import android.os.Build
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
    primary = NightSkyLightBlue,
    onPrimary = NightSkyDeepNavy,
    primaryContainer = NightSkyBlueGray,
    onPrimaryContainer = NightSkyCream,
    secondary = NightSkyCream,
    onSecondary = NightSkyDeepNavy,
    secondaryContainer = NightSkyCreamNeon,
    onSecondaryContainer = NightSkyDeepNavy,
    tertiary = NightSkySoftPurple,
    onTertiary = Color.White,
    tertiaryContainer = NightSkyBlueGray,
    onTertiaryContainer = NightSkyCream,
    background = NightSkyDeepNavy,
    onBackground = NightSkyCream,
    surface = NightSkyMidnightBlue,
    onSurface = NightSkyCream,
    surfaceVariant = NightSkyBlueGray,
    onSurfaceVariant = NightSkyLightBlue
)

private val LightColorScheme = lightColorScheme(
    primary = NightSkyLightBlue,
    onPrimary = NightSkyDeepNavy,
    primaryContainer = NightSkyBlueGray,
    onPrimaryContainer = NightSkyCream,
    secondary = NightSkyCream,
    onSecondary = NightSkyDeepNavy,
    secondaryContainer = NightSkyCreamNeon,
    onSecondaryContainer = NightSkyDeepNavy,
    tertiary = NightSkySoftPurple,
    onTertiary = Color.White,
    tertiaryContainer = NightSkyBlueGray,
    onTertiaryContainer = NightSkyCream,
    background = NightSkyDeepNavy,
    onBackground = NightSkyCream,
    surface = NightSkyMidnightBlue,
    onSurface = NightSkyCream,
    surfaceVariant = NightSkyBlueGray,
    onSurfaceVariant = NightSkyLightBlue
)

@Composable
fun PhotoguardAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            // 동적 색상을 밤하늘 테마와 블렌딩
            val dynamicScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            // 밤하늘 테마 색상과 블렌딩하여 사용
            darkColorScheme(
                primary = blendColors(dynamicScheme.primary, NightSkyLightBlue, 0.3f),
                onPrimary = NightSkyDeepNavy,
                primaryContainer = blendColors(dynamicScheme.primaryContainer, NightSkyBlueGray, 0.3f),
                onPrimaryContainer = NightSkyCream,
                secondary = blendColors(dynamicScheme.secondary, NightSkyCream, 0.3f),
                onSecondary = NightSkyDeepNavy,
                secondaryContainer = blendColors(dynamicScheme.secondaryContainer, NightSkyCreamNeon, 0.3f),
                onSecondaryContainer = NightSkyDeepNavy,
                tertiary = blendColors(dynamicScheme.tertiary, NightSkySoftPurple, 0.3f),
                onTertiary = Color.White,
                tertiaryContainer = NightSkyBlueGray,
                onTertiaryContainer = NightSkyCream,
                background = NightSkyDeepNavy,
                onBackground = NightSkyCream,
                surface = NightSkyMidnightBlue,
                onSurface = NightSkyCream,
                surfaceVariant = NightSkyBlueGray,
                onSurfaceVariant = NightSkyLightBlue
            )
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

/**
 * 두 색상을 블렌딩
 */
private fun blendColors(color1: Color, color2: Color, ratio: Float): Color {
    val inverseRatio = 1.0f - ratio
    val r = (color1.red * ratio + color2.red * inverseRatio).coerceIn(0f, 1f)
    val g = (color1.green * ratio + color2.green * inverseRatio).coerceIn(0f, 1f)
    val b = (color1.blue * ratio + color2.blue * inverseRatio).coerceIn(0f, 1f)
    return Color(r, g, b)
}
