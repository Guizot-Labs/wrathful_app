package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.currentLocale
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.domain.AmountParser
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Kerangka form yang tampil sebagai bottom sheet (lihat `BottomSheetScene`): header dengan tombol
 * bulat ✕ (batal) di kiri, judul atau [headerCenter] (mis. segmen jenis) di tengah, dan tombol
 * bulat ✓ (simpan) di kanan. Isi bergulir dan naik bersama keyboard; "Hapus" ada di paling bawah
 * saat mengubah data yang sudah ada.
 */
@Composable
fun FormScreen(
    title: String,
    onBack: () -> Unit,
    onSave: () -> Unit,
    saveEnabled: Boolean = true,
    onDelete: (() -> Unit)? = null,
    headerCenter: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = WrathfulTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Tutup keyboard sebelum meninggalkan form, supaya tidak tertinggal di layar sebelumnya.
    val leave: (() -> Unit) -> Unit = { action -> focusManager.clearFocus(); keyboard?.hide(); action() }
    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = Spacing.gutter, end = Spacing.gutter, bottom = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(Icons.Filled.Close, stringResource(R.string.cancel), onClick = { leave(onBack) })
            Box(
                Modifier
                    .weight(1f)
                    .padding(horizontal = Spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                if (headerCenter != null) {
                    headerCenter()
                } else {
                    Text(
                        title,
                        style = WrathfulTheme.type.rowTitle,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            RoundIconButton(
                Icons.Filled.Check,
                stringResource(R.string.save),
                onClick = { leave(onSave) },
                enabled = saveEnabled,
                filled = true,
            )
        }
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.xs, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            content()
            if (onDelete != null) {
                TextButton(
                    onClick = { leave(onDelete) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Delete, null, tint = colors.negative)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(stringResource(R.string.delete), color = colors.negative, style = WrathfulTheme.type.rowTitle)
                }
            }
        }
    }
}

/** Tombol bulat 44dp untuk header sheet; [filled] = aksi utama (simpan). */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = false,
) {
    val colors = WrathfulTheme.colors
    val bg = when {
        !enabled -> colors.surfaceHigh.copy(alpha = 0.5f)
        filled -> colors.textPrimary
        else -> colors.surfaceHigh
    }
    val fg = when {
        !enabled -> colors.textSecondary
        filled -> colors.page
        else -> colors.textPrimary
    }
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = fg, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = WrathfulTheme.colors.accent,
    unfocusedBorderColor = WrathfulTheme.colors.hairline,
    focusedLabelColor = WrathfulTheme.colors.accent,
    cursorColor = WrathfulTheme.colors.accent,
    focusedContainerColor = WrathfulTheme.colors.surface,
    unfocusedContainerColor = WrathfulTheme.colors.surface,
)

@Composable
fun TextInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    supporting: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    singleLine: Boolean = true,
    maxLength: Int? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (maxLength == null || it.length <= maxLength) onValueChange(it) },
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        isError = error != null,
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = capitalization, imeAction = if (singleLine) ImeAction.Next else ImeAction.Default),
        shape = Shapes.iconTile,
        colors = fieldColors(),
    )
}

/**
 * Field nominal: keyboard angka, simbol mata uang di depan, dan pratinjau hasil format
 * di bawah supaya pengguna yakin "1250000" terbaca Rp 1.250.000.
 */
@Composable
fun AmountInput(
    text: String,
    onTextChange: (String) -> Unit,
    label: String,
    currency: Currency,
    modifier: Modifier = Modifier,
    error: String? = null,
    supporting: String? = null,
) {
    val parsed = AmountParser.parse(text, currency)
    val preview = parsed?.takeIf { text.isNotBlank() }?.let { money(it, currency) }
    OutlinedTextField(
        value = text,
        onValueChange = { input -> if (input.all { it.isDigit() || it == '.' || it == ',' } && input.length <= 18) onTextChange(input) },
        label = { Text(label) },
        prefix = { Text(currency.symbol + " ", color = WrathfulTheme.colors.textSecondary) },
        modifier = modifier.fillMaxWidth(),
        textStyle = WrathfulTheme.type.rowValue,
        isError = error != null,
        supportingText = (error ?: preview ?: supporting)?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (currency.fractionDigits > 0) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Next),
        shape = Shapes.iconTile,
        colors = fieldColors(),
    )
}

/** Field pilihan berbasis menu (pengganti ExposedDropdownMenu yang masih eksperimental). */
@Composable
fun <T> SelectInput(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val interaction = rememberTapToOpen { expanded = true }
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = optionLabel(selected),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
            supportingText = supporting?.let { { Text(it) } },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { role = Role.DropdownList },
            singleLine = true,
            shape = Shapes.iconTile,
            colors = fieldColors(),
            interactionSource = interaction,
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { expanded = false; onSelect(option) },
                )
            }
        }
    }
}

/**
 * Pemilih tanggal. DatePicker bekerja dalam milidetik UTC tengah malam, jadi konversi
 * LocalDate ↔ millis selalu lewat UTC — tanggal tidak bergeser di zona waktu mana pun.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateInput(date: LocalDate, onDateChange: (LocalDate) -> Unit, label: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val locale = currentLocale()
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale) }
    OutlinedTextField(
        value = date.format(formatter),
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Outlined.CalendarMonth, null) },
        modifier = modifier
            .fillMaxWidth()
            .semantics { role = Role.Button },
        singleLine = true,
        shape = Shapes.iconTile,
        colors = fieldColors(),
        interactionSource = rememberTapToOpen { open = true },
    )
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDateChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state = state) }
    }
}

@Composable
fun <T> SegmentedInput(options: List<T>, selected: T, optionLabel: @Composable (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val colors = WrathfulTheme.colors
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = colors.accent,
                    activeContentColor = colors.onAccent,
                    inactiveContainerColor = colors.surface,
                    inactiveContentColor = colors.textSecondary,
                    activeBorderColor = colors.accent,
                    inactiveBorderColor = colors.hairline,
                ),
                icon = {},
            ) { Text(optionLabel(option), style = WrathfulTheme.type.micro, maxLines = 1) }
        }
    }
}

data class ChipOption<T>(val value: T, val label: String, val icon: ImageVector, val color: Color)

/** Grid pilihan berikon (kategori). Pilihan ditandai bingkai + teks tebal, bukan hanya warna. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipGrid(label: String, options: List<ChipOption<T>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val colors = WrathfulTheme.colors
    Column(modifier) {
        Text(label, style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.padding(bottom = Spacing.sm))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            options.forEach { option ->
                val isSelected = option.value == selected
                Row(
                    Modifier
                        .background(if (isSelected) option.color.copy(alpha = 0.22f) else colors.surface, Shapes.pill)
                        .border(1.dp, if (isSelected) option.color else colors.hairline, Shapes.pill)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option.value) }
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(option.icon, null, tint = option.color, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        option.label,
                        style = if (isSelected) WrathfulTheme.type.micro.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) else WrathfulTheme.type.micro,
                        color = colors.textPrimary,
                    )
                }
            }
        }
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, subtitle: String? = null, enabled: Boolean = true) {
    val colors = WrathfulTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.iconTile)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = WrathfulTheme.type.rowTitle, color = if (enabled) colors.textPrimary else colors.textSecondary)
            if (subtitle != null) Text(subtitle, style = WrathfulTheme.type.caption, color = colors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent))
    }
}

/** Konfirmasi destruktif: menyebut akibatnya, bukan "Apakah Anda yakin?". */
@Composable
fun ConfirmDeleteDialog(title: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete), color = WrathfulTheme.colors.negative) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = WrathfulTheme.colors.surfaceAlt,
    )
}

/** Pesan galat di bawah grup isian (warna negatif, diumumkan pembaca layar sebagai teks biasa). */
@Composable
fun FormError(text: String, modifier: Modifier = Modifier) {
    Text(text, style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.negative, modifier = modifier.padding(horizontal = Spacing.lg))
}

@Composable
fun FormNote(text: String, modifier: Modifier = Modifier) {
    Text(text, style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary, modifier = modifier, textAlign = TextAlign.Start)
}

/**
 * Field read-only yang membuka menu/dialog saat diketuk. Memakai interaksi milik TextField
 * sendiri (bukan lapisan klik di atasnya) supaya tampilan dan fokus aksesibilitas tetap utuh.
 */
@Composable
internal fun rememberTapToOpen(onTap: () -> Unit): MutableInteractionSource {
    val source = remember { MutableInteractionSource() }
    val latest by rememberUpdatedState(onTap)
    LaunchedEffect(source) {
        source.interactions.collect { if (it is PressInteraction.Release) latest() }
    }
    return source
}

/** Padding konten daftar standar untuk layar non-tab. */
val ScreenContentPadding = PaddingValues(horizontal = Spacing.gutter, vertical = Spacing.sm)
