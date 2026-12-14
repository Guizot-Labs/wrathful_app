package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

private val TileShape = RoundedCornerShape(28.dp)

/**
 * Tile Ringkasan: latar permukaan yang diberi rona [tint] + cahaya lembut di kiri atas, judul tebal
 * dengan ikon kecil, lalu isi bebas. Seluruh tile bisa diketuk untuk membuka halaman terkait.
 */
@Composable
fun InsightTile(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    minHeight: Dp = 148.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = WrathfulTheme.colors
    val base = lerp(colors.surface, tint, if (colors.isDark) 0.12f else 0.08f)
    val glow = tint.copy(alpha = if (colors.isDark) 0.38f else 0.22f)
    Column(
        modifier
            .heightIn(min = minHeight)
            .clip(TileShape)
            .drawBehind {
                drawRect(base)
                drawCircle(
                    Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset.Zero, radius = size.maxDimension * 0.75f),
                    radius = size.maxDimension * 0.75f,
                    center = Offset.Zero,
                )
            }
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = title, onClick = onClick) else Modifier)
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                title,
                style = WrathfulTheme.type.rowTitle.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        content()
    }
}

/**
 * Dua garis kumulatif: [current] (tebal, warna [color]) dan [previous] (putus-putus, abu).
 * Sumbu-x = hari periode ([days] titik), jadi garis periode berjalan berhenti di hari ini.
 */
@Composable
fun CompareLines(current: List<Long>, previous: List<Long>, days: Int, color: Color, description: String, modifier: Modifier = Modifier) {
    val muted = WrathfulTheme.colors.textSecondary.copy(alpha = 0.6f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(72.dp)
            .semantics { contentDescription = description },
    ) {
        val max = maxOf(current.maxOrNull() ?: 0L, previous.maxOrNull() ?: 0L).coerceAtLeast(1L).toFloat()
        val stepX = if (days > 1) size.width / (days - 1) else size.width
        fun path(values: List<Long>) = Path().apply {
            values.forEachIndexed { i, v ->
                val x = i * stepX
                val y = size.height - (v / max) * size.height
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        if (previous.size >= 2) {
            drawPath(path(previous), muted, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
        }
        if (current.size >= 2) {
            drawPath(path(current), color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
        current.lastOrNull()?.let { v ->
            drawCircle(color, 4.dp.toPx(), Offset((current.size - 1) * stepX, size.height - (v / max) * size.height))
        }
    }
}

/** Garis kecil tanpa sumbu untuk tren (mis. kekayaan bersih harian). */
@Composable
fun Sparkline(values: List<Long>, color: Color, description: String, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics { contentDescription = description },
    ) {
        if (values.size < 2) return@Canvas
        val min = values.min().toFloat()
        val span = (values.max() - values.min()).toFloat().takeIf { it > 0f } ?: 1f
        val stepX = size.width / (values.size - 1)
        val line = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - ((v - min) / span) * size.height
            if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent)))
        drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Dua batang horizontal untuk membandingkan dua nominal (mis. masuk vs keluar). */
@Composable
fun PairBars(first: Long, second: Long, firstColor: Color, secondColor: Color, modifier: Modifier = Modifier) {
    val max = maxOf(first, second).coerceAtLeast(1L).toFloat()
    val track = WrathfulTheme.colors.surfaceHigh
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(first to firstColor, second to secondColor).forEach { (value, color) ->
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            ) {
                drawRect(track)
                drawRect(color, size = size.copy(width = size.width * (value / max)))
            }
        }
    }
}
