package com.rinaldi.wrathful.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import com.rinaldi.wrathful.core.model.Accent
import com.rinaldi.wrathful.core.model.ThemeMode

@Composable
fun WrathfulTheme(
    themeMode: ThemeMode = ThemeMode.Default,
    accent: Accent = Accent.Default,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
        ThemeMode.System -> isSystemInDarkTheme()
    }
    val colors = remember(dark, accent) { wrathfulColors(dark, accent) }
    val scheme = remember(colors) {
        if (colors.isDark) {
            darkColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                background = colors.page,
                onBackground = colors.textPrimary,
                surface = colors.page,
                onSurface = colors.textPrimary,
                surfaceVariant = colors.surfaceHigh,
                onSurfaceVariant = colors.textSecondary,
                surfaceContainerLowest = colors.page,
                surfaceContainerLow = colors.surface,
                surfaceContainer = colors.surface,
                surfaceContainerHigh = colors.surfaceAlt,
                surfaceContainerHighest = colors.surfaceHigh,
                outline = colors.hairline,
                outlineVariant = colors.hairline,
                error = colors.negative,
            )
        } else {
            lightColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                background = colors.page,
                onBackground = colors.textPrimary,
                surface = colors.page,
                onSurface = colors.textPrimary,
                surfaceVariant = colors.surfaceHigh,
                onSurfaceVariant = colors.textSecondary,
                surfaceContainerLowest = colors.surface,
                surfaceContainerLow = colors.surface,
                surfaceContainer = colors.surface,
                surfaceContainerHigh = colors.surface,
                surfaceContainerHighest = colors.surfaceHigh,
                outline = colors.hairline,
                outlineVariant = colors.hairline,
                error = colors.negative,
            )
        }
    }

    CompositionLocalProvider(
        LocalWrathfulColors provides colors,
        LocalWrathfulTypography provides DefaultWrathfulTypography,
    ) {
        MaterialTheme(colorScheme = scheme, typography = MaterialInterTypography, content = content)
    }
}

/** Akses token: `WrathfulTheme.colors.surface`, `WrathfulTheme.type.hero`. */
object WrathfulTheme {
    val colors: WrathfulColors
        @Composable @ReadOnlyComposable get() = LocalWrathfulColors.current
    val type: WrathfulTypography
        @Composable @ReadOnlyComposable get() = LocalWrathfulTypography.current
}
