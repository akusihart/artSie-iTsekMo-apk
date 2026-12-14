package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

val LocalAppPalette = staticCompositionLocalOf { ThemePreset.DEEP_SPACE.palette }

val TeacherShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp)
)

private fun AppPalette.toColorScheme(): ColorScheme {
    val onAccent = if (accent.luminance() > 0.42f) Color(0xFF090A0F) else Color.White
    val onTeal = if (teal.luminance() > 0.42f) Color(0xFF052016) else Color.White
    return if (isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = text,
            secondary = teal,
            onSecondary = onTeal,
            secondaryContainer = teal.copy(alpha = 0.2f),
            onSecondaryContainer = teal,
            tertiary = teal,
            onTertiary = onTeal,
            background = bg,
            onBackground = text,
            surface = card,
            onSurface = text,
            surfaceContainerLow = card,
            surfaceContainer = cardElevated,
            surfaceContainerHigh = cardElevated,
            surfaceVariant = cardElevated,
            onSurfaceVariant = textMuted,
            outline = outline,
            outlineVariant = outline,
            error = Color(0xFFF87171),
            onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF450A0A),
            onErrorContainer = Color(0xFFFEE2E2)
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = text,
            secondary = teal,
            onSecondary = onTeal,
            secondaryContainer = Color(0xFFDCFCE7),
            onSecondaryContainer = Color(0xFF14532D),
            tertiary = teal,
            onTertiary = onTeal,
            background = bg,
            onBackground = text,
            surface = card,
            onSurface = text,
            surfaceContainerLow = card,
            surfaceContainer = cardElevated,
            surfaceContainerHigh = cardElevated,
            surfaceVariant = cardElevated,
            onSurfaceVariant = textMuted,
            outline = outline,
            outlineVariant = outline,
            error = Color(0xFFC83E37),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }
}

@Composable
fun TeacherAppTheme(
    palette: AppPalette = ThemePreset.DEEP_SPACE.palette,
    content: @Composable () -> Unit
) {
    val colorScheme = remember(palette) { palette.toColorScheme() }
    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TeacherTypography,
            shapes = TeacherShapes,
            content = content
        )
    }
}
