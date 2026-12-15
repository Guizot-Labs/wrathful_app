package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.ui.currentLocale
import com.rinaldi.wrathful.core.ui.formatMonth
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle

/**
 * Pemilih bulan + tahun (mis. bulan angsuran pertama). Lebih jujur daripada pemilih tanggal penuh
 * ketika yang dipakai hanya bulannya.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthInput(month: YearMonth, onMonthChange: (YearMonth) -> Unit, label: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = WrathfulTheme.colors
    OutlinedTextField(
        value = formatMonth(month),
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Outlined.CalendarMonth, null) },
        modifier = modifier
            .fillMaxWidth()
            .semantics { role = Role.Button },
        singleLine = true,
        shape = Shapes.iconTile,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.hairline,
            focusedLabelColor = colors.accent,
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
        ),
        interactionSource = rememberTapToOpen { open = true },
    )
    if (open) MonthPickerDialog(month, label, onDismiss = { open = false }, onConfirm = { onMonthChange(it); open = false })
}

/** Baris inset (label kiri, bulan kanan) yang membuka [MonthPickerDialog]. */
@Composable
fun InsetMonthRow(label: String, month: YearMonth, onMonthChange: (YearMonth) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = WrathfulTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClickLabel = label) { open = true }
            .padding(horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Text(formatMonth(month), style = WrathfulTheme.type.rowTitle, color = colors.textSecondary)
        Icon(Icons.Outlined.CalendarMonth, null, tint = colors.textSecondary, modifier = Modifier.padding(start = Spacing.sm).size(18.dp))
    }
    if (open) MonthPickerDialog(month, label, onDismiss = { open = false }, onConfirm = { onMonthChange(it); open = false })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthPickerDialog(month: YearMonth, label: String, onDismiss: () -> Unit, onConfirm: (YearMonth) -> Unit) {
    val colors = WrathfulTheme.colors
    var year by rememberSaveable { mutableIntStateOf(month.year) }
    var selected by rememberSaveable { mutableIntStateOf(month.monthValue) }
    val locale = currentLocale()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { year-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_year)) }
                    Text(year.toString(), style = WrathfulTheme.type.sectionHeader, color = colors.textPrimary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    IconButton(onClick = { year++ }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_year)) }
                }
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    maxItemsInEachRow = 3,
                ) {
                    Month.entries.forEach { m ->
                        val isSelected = m.value == selected
                        Text(
                            m.getDisplayName(TextStyle.SHORT_STANDALONE, locale),
                            style = WrathfulTheme.type.rowTitle.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .background(if (isSelected) colors.accent.copy(alpha = 0.22f) else colors.surface, Shapes.pill)
                                .border(1.dp, if (isSelected) colors.accent else colors.hairline, Shapes.pill)
                                .selectable(selected = isSelected, role = Role.RadioButton) { selected = m.value }
                                .padding(vertical = Spacing.md),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(YearMonth.of(year, selected)) }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = colors.surfaceAlt,
    )
}
