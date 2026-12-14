package com.rinaldi.wrathful.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

enum class AddAction(
    @StringRes val title: Int,
    val icon: ImageVector,
    val tint: Color,
) {
    Transaction(R.string.add_transaction, Icons.Outlined.SwapVert, CategoryPalette.orange),
    Card(R.string.add_card, Icons.Outlined.CreditCard, CategoryPalette.blue),
    Bill(R.string.add_bill, Icons.AutoMirrored.Outlined.ReceiptLong, CategoryPalette.rose),
    Asset(R.string.add_asset, Icons.Outlined.Savings, CategoryPalette.green),
    Goal(R.string.add_goal, Icons.Outlined.Flag, CategoryPalette.teal),
    Installment(R.string.add_installment, Icons.Outlined.EventRepeat, CategoryPalette.amber),
    Mortgage(R.string.add_mortgage, Icons.Outlined.HomeWork, CategoryPalette.slate),
    Debt(R.string.add_debt, Icons.Outlined.Handshake, CategoryPalette.orange);

    companion object {
        /** Yang paling sering dicatat di atas garis pemisah, sisanya di bawah. */
        val primary = listOf(Transaction, Card, Bill, Asset)
        val secondary = listOf(Goal, Installment, Mortgage, Debt)
    }
}

/** Tinggi navigasi mengambang + jaraknya dari bawah; overlay muncul tepat di atasnya. */
private val NavTop = 16.dp + 64.dp + 12.dp

/** Lebar navigasi mengambang: 56 + 14 + 64 + 14 + 56. Pusat tombol kiri = tengah layar − 74dp. */
private val LeftButtonOffset = 74.dp

/** Latar gelap di belakang menu; ketuk untuk menutup. */
@Composable
fun NavScrim(visible: Boolean, onDismiss: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                // Ketuk di luar menu = tutup. Sengaja bukan node aksesibilitas: pembaca layar
                // menutup menu lewat tombol ✕ atau tombol kembali.
                .pointerInput(onDismiss) { detectTapGestures { onDismiss() } },
        )
    }
}

/**
 * Speed-dial tombol kiri: tombol bulat per bagian bertumpuk di atas tombol kiri, masing-masing
 * dengan label pill di kanannya. Muncul berurutan dari bawah.
 */
@Composable
fun SpeedDial(
    visible: Boolean,
    sections: List<TopLevelDestination>,
    current: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val circle = 52.dp
        val start: Dp = (maxWidth / 2 - LeftButtonOffset - circle / 2).coerceAtLeast(Spacing.gutter)
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = start, bottom = NavTop),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            sections.forEachIndexed { index, dest ->
                // Yang paling dekat tombol (paling bawah) muncul duluan.
                val delay = (sections.lastIndex - index) * 35
                AnimatedVisibility(
                    visible,
                    enter = fadeIn(tween(160, delayMillis = delay)) + slideInVertically(tween(220, delayMillis = delay)) { it / 2 },
                    exit = fadeOut(tween(100)) + slideOutVertically(tween(120)) { it / 3 },
                ) {
                    SpeedDialItem(dest, selected = dest == current, size = circle) { onSelect(dest) }
                }
            }
        }
    }
}

@Composable
private fun SpeedDialItem(dest: TopLevelDestination, selected: Boolean, size: Dp, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    val label = stringResource(dest.label)
    Row(
        Modifier
            .clip(Shapes.pill)
            .semantics { this.selected = selected }
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(size)
                .shadow(8.dp, CircleShape)
                .background(if (selected) colors.accent else colors.surfaceHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (selected) dest.selectedIcon else dest.icon,
                null,
                tint = if (selected) colors.onAccent else colors.textPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(Spacing.sm))
        Text(
            label,
            style = WrathfulTheme.type.rowTitle,
            color = colors.textPrimary,
            modifier = Modifier
                .background(colors.surfaceHigh, Shapes.pill)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/** Menu tambah: popover kecil di atas tombol tengah (bukan sheet), tumbuh dari tombolnya. */
@Composable
fun AddPopover(visible: Boolean, onSelect: (AddAction) -> Unit) {
    val colors = WrathfulTheme.colors
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = NavTop),
            enter = fadeIn(tween(140)) + scaleIn(tween(180), initialScale = 0.85f, transformOrigin = TransformOrigin(0.5f, 1f)),
            exit = fadeOut(tween(100)) + scaleOut(tween(120), targetScale = 0.9f, transformOrigin = TransformOrigin(0.5f, 1f)),
        ) {
            Column(
                Modifier
                    .widthIn(min = 220.dp, max = 280.dp)
                    .shadow(16.dp, RoundedCornerShape(24.dp))
                    .background(colors.surfaceAlt, RoundedCornerShape(24.dp))
                    .padding(vertical = Spacing.sm),
            ) {
                AddAction.primary.forEach { AddRow(it) { onSelect(it) } }
                HorizontalDivider(Modifier.padding(vertical = Spacing.xs, horizontal = Spacing.lg), color = colors.hairline)
                AddAction.secondary.forEach { AddRow(it) { onSelect(it) } }
            }
        }
    }
}

@Composable
private fun AddRow(action: AddAction, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(action.icon, null, tint = action.tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(Spacing.md))
        Text(stringResource(action.title), style = WrathfulTheme.type.rowTitle, color = colors.textPrimary)
    }
}
