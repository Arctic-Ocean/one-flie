package com.personal.timetable.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.personal.timetable.data.ThemeMode

@Immutable
data class AppColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val border: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val accent: Color,
    val onAccent: Color,
    val now: Color,
    val danger: Color,
    val isDark: Boolean,
)

val DarkColors = AppColors(
    bg = Color(0xFF191919),
    surface = Color(0xFF202020),
    surface2 = Color(0xFF2A2A2A),
    border = Color(0xFF2F2F2F),
    text = Color(0xFFEDEDED),
    text2 = Color(0xFF9B9B9B),
    text3 = Color(0xFF8A8A8A),
    accent = Color(0xFF7AA2F7),
    onAccent = Color(0xFF10131A),
    now = Color(0xFFF07A5A),
    danger = Color(0xFFF08A7A),
    isDark = true,
)

val LightColors = AppColors(
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF7F7F5),
    surface2 = Color(0xFFEDEDEB),
    border = Color(0xFFE6E6E3),
    text = Color(0xFF37352F),
    text2 = Color(0xFF6F6E69),
    text3 = Color(0xFF787774),
    accent = Color(0xFF2F6FE4),
    onAccent = Color(0xFFFFFFFF),
    now = Color(0xFFD0502F),
    danger = Color(0xFFC9442F),
    isDark = false,
)

val LocalAppColors = staticCompositionLocalOf { DarkColors }

object AppTheme {
    val colors: AppColors
        @Composable get() = LocalAppColors.current
}

@Composable
fun TimetableTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            background = c.bg, onBackground = c.text,
            surface = c.surface, onSurface = c.text,
            surfaceVariant = c.surface2, onSurfaceVariant = c.text2,
            surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface2,
            outline = c.border, error = c.danger,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent,
            background = c.bg, onBackground = c.text,
            surface = c.bg, onSurface = c.text,
            surfaceVariant = c.surface2, onSurfaceVariant = c.text2,
            surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface2,
            outline = c.border, error = c.danger,
        )
    }
    CompositionLocalProvider(LocalAppColors provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
