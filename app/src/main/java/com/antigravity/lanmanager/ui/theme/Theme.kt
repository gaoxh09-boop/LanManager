package com.antigravity.lanmanager.ui.theme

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

val BrandBlue = Color(0xFF0F62FE)
val BrandTeal = Color(0xFF0E9F6E)
val BrandAmber = Color(0xFFD97706)
val BrandRed = Color(0xFFDC2626)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F5FA6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E8FF),
    onPrimaryContainer = Color(0xFF001C38),
    secondary = Color(0xFF0E9F6E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2F5E8),
    onSecondaryContainer = Color(0xFF002114),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF131922),
    surface = Color.White,
    onSurface = Color(0xFF131922),
    surfaceVariant = Color(0xFFEAF0F7),
    onSurfaceVariant = Color(0xFF4A5568),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF062547),
    primaryContainer = Color(0xFF173D66),
    onPrimaryContainer = Color(0xFFD7E8FF),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF003824),
    secondaryContainer = Color(0xFF0D4431),
    onSecondaryContainer = Color(0xFFD2F5E8),
    background = Color(0xFF0D1117),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF161B22),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF21262D),
    onSurfaceVariant = Color(0xFF9DA7B3),
    outline = Color(0xFF30363D),
    error = Color(0xFFF87171)
)

@Composable
fun LanManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
