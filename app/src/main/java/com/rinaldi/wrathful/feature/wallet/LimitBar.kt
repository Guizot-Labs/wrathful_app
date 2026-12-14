package com.rinaldi.wrathful.feature.wallet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

/** Bar pemakaian limit: aksen normal, amber ≥ 80%, merah ≥ 100%. */
@Composable
fun LimitBar(usedFraction: Float, modifier: Modifier = Modifier) {
    val colors = WrathfulTheme.colors
    val fill = when {
        usedFraction >= 1f -> colors.negative
        usedFraction >= 0.8f -> colors.warning
        else -> colors.accent
    }
    val track = colors.surfaceHigh
    Canvas(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(usedFraction, 0f..1f) },
    ) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, size = size, cornerRadius = r)
        if (usedFraction > 0f) drawRoundRect(fill, size = Size(size.width * usedFraction.coerceIn(0f, 1f), size.height), cornerRadius = r)
    }
}
