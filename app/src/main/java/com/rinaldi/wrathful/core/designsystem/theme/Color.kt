package com.rinaldi.wrathful.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.rinaldi.wrathful.core.model.Accent

/**
 * Palet semantik Wrathful. Latar hitam murni, konten diangkat dengan kartu abu
 * (lihat docs/WORTHFUL_UI_SPEC.md §1.1 untuk alasan dark-first di OLED).
 */
@Immutable
data class WrathfulColors(
    val page: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceHigh: Color,
    val hairline: Color,
    val textPrimary: Color,
    /** Abu ~56% — ambang kontras 4.5:1 untuk caption 13sp di atas [page]. */
    val textSecondary: Color,
    val positive: Color,
    val negative: Color,
    val warning: Color,
    val accent: Color,
    val onAccent: Color,
    val isDark: Boolean,
)

private val DarkBase = WrathfulColors(
    page = Color(0xFF000000),
    surface = Color(0xFF1A1A1A),
    surfaceAlt = Color(0xFF1C1C1C),
    surfaceHigh = Color(0xFF2C2C2E),
    hairline = Color(0xFF3A3A3C),
    textPrimary = Color(0xFFF5F5F7),
    textSecondary = Color(0xFF8E8E93),
    positive = Color(0xFF4A9C73),
    negative = Color(0xFFE0524A),
    warning = Color(0xFFD9A441),
    accent = Color.Unspecified,
    onAccent = Color.White,
    isDark = true,
)

private val LightBase = WrathfulColors(
    page = Color(0xFFF2F2F7),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFE5E5EA),
    hairline = Color(0xFFD1D1D6),
    textPrimary = Color(0xFF111113),
    textSecondary = Color(0xFF6C6C70),
    positive = Color(0xFF2E7D57),
    negative = Color(0xFFC62E26),
    warning = Color(0xFFA8740F),
    accent = Color.Unspecified,
    onAccent = Color.White,
    isDark = false,
)

/** Hue aksen: desaturasi sedang supaya tenang meski banyak warna di satu layar. */
fun Accent.color(dark: Boolean): Color = when (this) {
    Accent.Graphite -> if (dark) Color(0xFFAEAEB2) else Color(0xFF48484A)
    Accent.Blue -> if (dark) Color(0xFF5A8FE3) else Color(0xFF2F6BD0)
    Accent.Burgundy -> if (dark) Color(0xFFB4566A) else Color(0xFF8E2F45)
    Accent.Green -> if (dark) Color(0xFF52A67C) else Color(0xFF2E7D57)
    Accent.Orange -> if (dark) Color(0xFFD06E42) else Color(0xFFB4501F)
    Accent.Pink -> if (dark) Color(0xFFCC6589) else Color(0xFFA83F66)
    Accent.Purple -> if (dark) Color(0xFF9479D6) else Color(0xFF6A4FB8)
    Accent.Teal -> if (dark) Color(0xFF45A3A6) else Color(0xFF1F7C80)
}

fun wrathfulColors(dark: Boolean, accent: Accent): WrathfulColors {
    val base = if (dark) DarkBase else LightBase
    val accentColor = accent.color(dark)
    val onAccent = if (accent == Accent.Graphite && dark) Color.Black else Color.White
    return base.copy(accent = accentColor, onAccent = onAccent)
}

/** Warna kategori — satu hue per kategori, dipakai ikon/tint/grafik. */
object CategoryPalette {
    val rose = Color(0xFFC75A7F)
    val green = Color(0xFF4A9C73)
    val blue = Color(0xFF4F85DE)
    val teal = Color(0xFF3E9C9F)
    val orange = Color(0xFFCA6135)
    val purple = Color(0xFF8A6FD1)
    val amber = Color(0xFFC9963A)
    val slate = Color(0xFF6E7A8A)

    val all = listOf(rose, green, blue, teal, orange, purple, amber, slate)
}

val LocalWrathfulColors = staticCompositionLocalOf { wrathfulColors(dark = true, accent = Accent.Default) }
