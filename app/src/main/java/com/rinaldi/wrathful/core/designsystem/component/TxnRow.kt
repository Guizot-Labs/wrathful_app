package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.money.SignDisplay

/** Tile ikon 44dp dengan latar tint kategori (bukan ikon berwarna di latar transparan). */
@Composable
fun IconTile(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, contentDescription: String? = null) {
    Box(
        modifier
            .size(Spacing.iconTile)
            .background(tint.copy(alpha = 0.22f), Shapes.iconTile),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/**
 * Baris transaksi. Tidak ada chevron (baris ini tidak bernavigasi ke layar lain secara visual);
 * pending ditandai ikon jam — bentuk, bukan hanya warna.
 */
@Composable
fun TxnRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String?,
    amountMinor: Long,
    modifier: Modifier = Modifier,
    isIncome: Boolean = false,
    pending: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = WrathfulTheme.colors
    val type = WrathfulTheme.type
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.rowHeight)
            .background(colors.surface, Shapes.card)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = type.rowTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = type.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        MoneyText(
            amountMinor = if (isIncome) amountMinor else -amountMinor,
            sign = SignDisplay.Always,
            color = if (isIncome) colors.positive else colors.textPrimary,
        )
        if (pending) {
            Icon(
                Icons.Outlined.Schedule,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier
                    .padding(start = Spacing.xs)
                    .size(16.dp),
            )
        }
    }
}

@Preview
@Composable
private fun TxnRowPreview() {
    WrathfulTheme {
        TxnRow(Icons.Outlined.ShoppingBag, CategoryPalette.orange, "Belanja bulanan", "Kartu Debit · 09.12", 1_250_000, pending = true)
    }
}
