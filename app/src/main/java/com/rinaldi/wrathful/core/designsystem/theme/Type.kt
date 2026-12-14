package com.rinaldi.wrathful.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.rinaldi.wrathful.R

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Angka tabular: lebar digit sama, supaya kolom nominal rata kanan tidak bergoyang. */
private const val TABULAR = "tnum"

@Immutable
data class WrathfulTypography(
    val hero: TextStyle,
    val pageTitle: TextStyle,
    val sectionHeader: TextStyle,
    val rowTitle: TextStyle,
    val rowValue: TextStyle,
    val body: TextStyle,
    val caption: TextStyle,
    val micro: TextStyle,
)

private fun inter(size: Int, weight: FontWeight, tabular: Boolean = false, tracking: Double = 0.0) =
    TextStyle(
        fontFamily = Inter,
        fontWeight = weight,
        fontSize = size.sp,
        letterSpacing = tracking.em,
        fontFeatureSettings = if (tabular) TABULAR else null,
    )

val DefaultWrathfulTypography = WrathfulTypography(
    hero = inter(38, FontWeight.Bold, tabular = true, tracking = -0.02),
    pageTitle = inter(34, FontWeight.Bold, tracking = -0.02),
    sectionHeader = inter(20, FontWeight.SemiBold, tracking = -0.01),
    rowTitle = inter(16, FontWeight.Medium),
    rowValue = inter(16, FontWeight.SemiBold, tabular = true),
    body = inter(15, FontWeight.Normal),
    caption = inter(13, FontWeight.Normal),
    micro = inter(12, FontWeight.Medium),
)

/** Typography Material 3 diturunkan dari Inter agar komponen bawaan (dialog, field) konsisten. */
val MaterialInterTypography: Typography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = Inter),
        displayMedium = base.displayMedium.copy(fontFamily = Inter),
        displaySmall = base.displaySmall.copy(fontFamily = Inter),
        headlineLarge = base.headlineLarge.copy(fontFamily = Inter, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = Inter, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontFamily = Inter, fontWeight = FontWeight.Medium),
        bodyLarge = base.bodyLarge.copy(fontFamily = Inter),
        bodyMedium = base.bodyMedium.copy(fontFamily = Inter),
        bodySmall = base.bodySmall.copy(fontFamily = Inter),
        labelLarge = base.labelLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontFamily = Inter, fontWeight = FontWeight.Medium),
        labelSmall = base.labelSmall.copy(fontFamily = Inter, fontWeight = FontWeight.Medium),
    )
}

val LocalWrathfulTypography = staticCompositionLocalOf { DefaultWrathfulTypography }
