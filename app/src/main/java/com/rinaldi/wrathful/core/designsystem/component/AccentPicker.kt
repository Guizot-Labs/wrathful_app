package com.rinaldi.wrathful.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.designsystem.theme.color
import com.rinaldi.wrathful.core.model.Accent

/** Pilihan warna aksen; tiap lingkaran punya nama untuk screen reader. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentPicker(selected: Accent, onSelect: (Accent) -> Unit, modifier: Modifier = Modifier) {
    val dark = WrathfulTheme.colors.isDark
    FlowRow(
        modifier.padding(top = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Accent.entries.forEach { accent ->
            val isSelected = accent == selected
            val label = stringResource(accent.labelRes)
            Box(
                Modifier
                    .size(40.dp)
                    .background(accent.color(dark), CircleShape)
                    .border(
                        width = if (isSelected) 2.dp else 0.dp,
                        color = if (isSelected) WrathfulTheme.colors.textPrimary else accent.color(dark),
                        shape = CircleShape,
                    )
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(accent) })
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@get:StringRes val Accent.labelRes: Int
    get() = when (this) {
        Accent.Graphite -> R.string.accent_graphite
        Accent.Blue -> R.string.accent_blue
        Accent.Burgundy -> R.string.accent_burgundy
        Accent.Green -> R.string.accent_green
        Accent.Orange -> R.string.accent_orange
        Accent.Pink -> R.string.accent_pink
        Accent.Purple -> R.string.accent_purple
        Accent.Teal -> R.string.accent_teal
    }
