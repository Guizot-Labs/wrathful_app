package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

data class StatRow(val label: String, val amountMinor: Long, val suffix: String? = null)

/**
 * Kartu ringkasan dengan satu angka raksasa (UI spec §3.1).
 *
 * [progress] 0..1 = porsi terpakai; [expectedProgress] = porsi yang *seharusnya* terpakai
 * pada hari ini — digambar sebagai penanda vertikal, dasar badge "sesuai jalur".
 */
@Composable
fun HeroStatCard(
    label: String,
    amountMinor: Long,
    modifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null,
    progress: Float? = null,
    expectedProgress: Float? = null,
    progressColor: Color = WrathfulTheme.colors.accent,
    captionStart: String? = null,
    captionEnd: String? = null,
    rows: List<StatRow> = emptyList(),
    amountsHidden: Boolean = LocalAmountsHidden.current,
    onToggleHidden: (() -> Unit)? = null,
) {
    val colors = WrathfulTheme.colors
    val type = WrathfulTheme.type
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .padding(Spacing.cardPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = type.caption, color = colors.textSecondary, modifier = Modifier.weight(1f))
            if (onToggleHidden != null) {
                IconButton(onClick = onToggleHidden, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (amountsHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = stringResource(if (amountsHidden) R.string.show_amounts else R.string.hide_amounts),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        MoneyText(amountMinor, style = type.hero, hidden = amountsHidden)
        if (badge != null) {
            Spacer(Modifier.height(Spacing.sm))
            badge()
        }
        if (progress != null) {
            Spacer(Modifier.height(Spacing.lg))
            ProgressTrack(progress, expectedProgress, progressColor)
            if (captionStart != null || captionEnd != null) {
                Spacer(Modifier.height(Spacing.sm))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(captionStart.orEmpty(), style = type.caption, color = colors.textSecondary)
                    Text(captionEnd.orEmpty(), style = type.caption, color = colors.textSecondary)
                }
            }
        }
        if (rows.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.lg))
            HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
            rows.forEach { row ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(row.label, style = type.body, color = colors.textSecondary, modifier = Modifier.weight(1f))
                    MoneyText(row.amountMinor, hidden = amountsHidden)
                    if (row.suffix != null) {
                        Text(" ${row.suffix}", style = type.caption, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressTrack(progress: Float, expected: Float?, color: Color) {
    val track = WrathfulTheme.colors.surfaceHigh
    val marker = WrathfulTheme.colors.textPrimary
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f) },
    ) {
        val barH = 4.dp.toPx()
        val top = (size.height - barH) / 2
        val radius = CornerRadius(barH / 2)
        drawRoundRect(track, Offset(0f, top), Size(size.width, barH), radius)
        if (clamped > 0f) {
            drawRoundRect(color, Offset(0f, top), Size(size.width * clamped, barH), radius)
        }
        if (expected != null) {
            val x = size.width * expected.coerceIn(0f, 1f)
            val w = 2.dp.toPx()
            drawRect(marker, Offset(x - w / 2, 0f), Size(w, size.height))
        }
    }
}

@Preview
@Composable
private fun HeroStatCardPreview() {
    WrathfulTheme {
        HeroStatCard(
            label = "Sisa budget",
            amountMinor = 20_484_330,
            badge = { StatusPill("Sesuai jalur") },
            progress = 0.16f,
            expectedProgress = 0.86f,
            captionStart = "16% terpakai",
            captionEnd = "4 hari lagi",
            rows = listOf(
                StatRow("Budget", 24_500_000),
                StatRow("Terpakai", 4_015_670),
                StatRow("Aman dibelanjakan", 5_121_080, "/ hari"),
            ),
            onToggleHidden = {},
        )
    }
}
