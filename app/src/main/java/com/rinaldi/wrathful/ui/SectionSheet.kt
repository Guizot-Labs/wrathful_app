package com.rinaldi.wrathful.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.SheetModal
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

/**
 * Pemilih bagian (dibuka tombol grid di navigasi mengambang). Di sinilah label teks tiap bagian
 * terlihat, jadi navigasi tanpa label tetap mudah ditemukan.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SectionSheet(current: TopLevelDestination, onDismiss: () -> Unit, onSelect: (TopLevelDestination) -> Unit) {
    val colors = WrathfulTheme.colors
    SheetModal(onDismiss = onDismiss) {
        Text(
            stringResource(R.string.nav_sections),
            style = WrathfulTheme.type.sectionHeader,
            color = colors.textPrimary,
            modifier = Modifier.padding(bottom = Spacing.md),
        )
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            maxItemsInEachRow = 3,
        ) {
            TopLevelDestination.entries.forEach { dest ->
                val selected = dest == current
                Column(
                    Modifier
                        .weight(1f)
                        .background(if (selected) colors.accent.copy(alpha = 0.18f) else colors.surface, Shapes.card)
                        .border(1.dp, if (selected) colors.accent else colors.hairline, Shapes.card)
                        .selectable(selected = selected, role = Role.Tab) { onSelect(dest) }
                        .padding(vertical = Spacing.lg, horizontal = Spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        if (selected) dest.selectedIcon else dest.icon,
                        contentDescription = null,
                        tint = if (selected) colors.accent else colors.textPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        stringResource(dest.label),
                        style = WrathfulTheme.type.micro.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
