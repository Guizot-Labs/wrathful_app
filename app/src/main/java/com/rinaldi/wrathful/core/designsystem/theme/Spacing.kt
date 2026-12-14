package com.rinaldi.wrathful.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Token tata letak (UI spec §2). */
object Spacing {
    val gutter = 16.dp
    val cardPadding = 20.dp
    val sectionGap = 28.dp
    val rowGap = 10.dp
    val rowHeight = 72.dp
    val iconTile = 44.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
}

object Shapes {
    val card = RoundedCornerShape(18.dp)
    val iconTile = RoundedCornerShape(14.dp)
    val pill = RoundedCornerShape(percent = 50)
    val sheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}
