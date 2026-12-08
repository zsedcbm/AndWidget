package com.widgetbox.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 极简配色：黑底白字 + 一个蓝色强调色，和小部件保持一致。 */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF4D9BFF),
    onPrimary = Color(0xFF04121F),
    secondary = Color(0xFF8A8A8A),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF0D0D0D),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF171717),
    onSurfaceVariant = Color(0xFF9A9A9A),
    outline = Color(0xFF2A2A2A),
    error = Color(0xFFFF6B6B),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6BFF),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF6E6E6E),
    background = Color(0xFFF6F6F6),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFF0F0F0),
    onSurfaceVariant = Color(0xFF6E6E6E),
    outline = Color(0xFFE0E0E0),
    error = Color(0xFFD14040),
)

@Composable
fun WidgetBoxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
