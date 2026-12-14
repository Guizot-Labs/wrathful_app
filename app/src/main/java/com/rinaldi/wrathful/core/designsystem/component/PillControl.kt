package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

/** Kontrol gabungan dalam satu kapsul, bukan chip terpisah (UI spec §2 aturan 4). */
@Composable
fun PillControl(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .height(40.dp)
            .background(WrathfulTheme.colors.surfaceHigh, Shapes.pill)
            .padding(horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun RowScope.PillSegment(
    onClick: () -> Unit,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .fillMaxHeight()
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick)
            .padding(horizontal = Spacing.md),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun PillDivider() {
    Box(
        Modifier
            .width(0.5.dp)
            .height(20.dp)
            .background(WrathfulTheme.colors.hairline),
    )
}

/** `‹ Des 2026 ›` — navigasi bulan. */
@Composable
fun MonthSwitcher(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    canGoNext: Boolean = true,
) {
    val colors = WrathfulTheme.colors
    PillControl(modifier) {
        PillSegment(onClick = onPrevious, contentDescription = stringResource(R.string.previous_month)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month), tint = colors.textPrimary)
        }
        Text(label, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary)
        PillSegment(onClick = { if (canGoNext) onNext() }, contentDescription = stringResource(R.string.next_month)) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                stringResource(R.string.next_month),
                tint = if (canGoNext) colors.textPrimary else colors.textSecondary,
            )
        }
    }
}

/** Badge status: teks + warna, warna tidak pernah jadi satu-satunya pembeda. */
@Composable
fun StatusPill(text: String, modifier: Modifier = Modifier, color: Color = WrathfulTheme.colors.surfaceHigh, textColor: Color = WrathfulTheme.colors.textPrimary) {
    Text(
        text = text,
        style = WrathfulTheme.type.micro,
        color = textColor,
        modifier = modifier
            .background(color, Shapes.pill)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Preview
@Composable
private fun MonthSwitcherPreview() {
    WrathfulTheme { MonthSwitcher("Des 2026", {}, {}) }
}
