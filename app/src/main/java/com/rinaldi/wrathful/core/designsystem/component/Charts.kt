package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

/** Ring progres 44dp: track abu + busur, ikon kategori di tengah (UI spec §3.3). */
@Composable
fun ProgressRing(fraction: Float, color: Color, icon: ImageVector, iconTint: Color, modifier: Modifier = Modifier, size: Dp = 46.dp) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(450), label = "ring")
    val track = WrathfulTheme.colors.surfaceHigh
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            if (animated > 0f) drawArc(color, -90f, 360f * animated, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
    }
}

data class ChartSlice(val label: String, val value: Long, val color: Color)

/**
 * Donut kategori + legend vertikal (bukan label radial: lebih mudah dibaca screen reader
 * dan tidak bertabrakan saat kategori > 8). [center] digambar di lubang donut.
 */
@Composable
fun DonutWithLegend(
    slices: List<ChartSlice>,
    centerLabel: String,
    centerValue: String,
    formatValue: @Composable (Long) -> String,
    modifier: Modifier = Modifier,
    maxLegend: Int = 6,
) {
    val total = slices.sumOf { it.value }.coerceAtLeast(1)
    val colors = WrathfulTheme.colors
    val sorted = slices.filter { it.value > 0 }.sortedByDescending { it.value }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(208.dp)
                .clearAndSetSemantics { contentDescription = "$centerLabel $centerValue" },
            contentAlignment = Alignment.Center,
        ) {
            val gap = if (sorted.size > 1) 1.6f else 0f
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 24.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                if (sorted.isEmpty()) {
                    drawArc(colors.surfaceHigh, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                }
                var start = -90f
                sorted.forEach { s ->
                    val sweep = 360f * s.value / total
                    drawArc(s.color, start + gap / 2, (sweep - gap).coerceAtLeast(0.5f), false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centerLabel, style = WrathfulTheme.type.caption, color = colors.textSecondary)
                Text(centerValue, style = WrathfulTheme.type.rowValue, color = colors.textPrimary, maxLines = 1)
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        val shown = sorted.take(maxLegend)
        val rest = sorted.drop(maxLegend)
        val legend = if (rest.isEmpty()) shown else shown + ChartSlice("…", rest.sumOf { it.value }, colors.textSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            legend.forEach { s ->
                val pct = (s.value * 100.0 / total).let { kotlin.math.round(it).toInt() }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(s.color, CircleShape))
                    Spacer(Modifier.width(Spacing.sm))
                    Text(s.label, style = WrathfulTheme.type.body, color = colors.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$pct%", style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.padding(end = Spacing.md))
                    Text(formatValue(s.value), style = WrathfulTheme.type.rowValue, color = colors.textPrimary)
                }
            }
        }
    }
}

/** Bar alokasi tersegmen + legend titik (portfolio, UI spec §4.5). */
@Composable
fun AllocationBar(slices: List<ChartSlice>, modifier: Modifier = Modifier) {
    val positive = slices.filter { it.value > 0 }
    val total = positive.sumOf { it.value }
    if (total <= 0) return
    val colors = WrathfulTheme.colors
    Column(modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .semantics { contentDescription = positive.joinToString { "${it.label} ${it.value * 100 / total}%" } },
        ) {
            val gap = 3.dp.toPx()
            var x = 0f
            positive.forEach { s ->
                val w = size.width * s.value / total
                drawRoundRect(s.color, Offset(x, 0f), Size((w - gap).coerceAtLeast(2f), size.height), CornerRadius(size.height / 2))
                x += w
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            positive.take(3).forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(s.color, CircleShape))
                    Spacer(Modifier.width(4.dp))
                    Text("${s.label} ${s.value * 100 / total}%", style = WrathfulTheme.type.micro, color = colors.textSecondary, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Garis tren kekayaan bersih. Skala vertikal dari min..max data (bukan dari 0) supaya
 * perubahan kecil tetap terlihat; garis nol digambar kalau rentangnya melewati nol.
 */
@Composable
fun TrendLine(values: List<Long>, modifier: Modifier = Modifier, description: String = "") {
    val colors = WrathfulTheme.colors
    val line = colors.accent
    Canvas(
        modifier
            .fillMaxWidth()
            .height(120.dp)
            .semantics { contentDescription = description },
    ) {
        if (values.size < 2) return@Canvas
        val min = values.min().toDouble()
        val max = values.max().toDouble()
        val span = (max - min).takeIf { it > 0 } ?: 1.0
        val padY = 8.dp.toPx()
        fun y(v: Double) = (padY + (size.height - 2 * padY) * (1 - (v - min) / span)).toFloat()
        val stepX = size.width / (values.size - 1)

        if (min < 0 && max > 0) {
            val zero = y(0.0)
            drawLine(colors.hairline, Offset(0f, zero), Offset(size.width, zero), strokeWidth = 1.dp.toPx())
        }
        val path = Path().apply {
            values.forEachIndexed { i, v -> if (i == 0) moveTo(0f, y(v.toDouble())) else lineTo(i * stepX, y(v.toDouble())) }
        }
        val fill = Path().apply {
            addPath(path)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(fill, line.copy(alpha = 0.12f))
        drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(line, 4.dp.toPx(), Offset(size.width, y(values.last().toDouble())))
    }
}
