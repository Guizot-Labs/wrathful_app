package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.currentLocale
import com.rinaldi.wrathful.domain.AmountParser
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

// ---------------------------------------------------------------- Nominal besar

/**
 * Nominal raksasa di tengah sheet. Mata uang tanpa desimal hanya menerima angka dan ditampilkan
 * dengan pemisah ribuan sambil diketik ("1.250.000"); yang berdesimal ditampilkan apa adanya.
 */
@Composable
fun BigAmountField(
    text: String,
    onTextChange: (String) -> Unit,
    currency: Currency,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    caption: String? = null,
) {
    val colors = WrathfulTheme.colors
    val grouping = currentNumberStyle().grouping
    val wholeOnly = currency.fractionDigits == 0
    val transformation = remember(grouping, wholeOnly) { if (wholeOnly) GroupingTransformation(grouping) else VisualTransformation.None }
    val style = TextStyle(
        fontFamily = WrathfulTheme.type.hero.fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = when {
            text.length > 12 -> 34.sp
            text.length > 9 -> 42.sp
            else -> 52.sp
        },
        textAlign = TextAlign.Center,
        color = if (text.isEmpty()) colors.textSecondary else colors.textPrimary,
        fontFeatureSettings = "tnum",
    )
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(currency.symbol, style = WrathfulTheme.type.sectionHeader, color = colors.textSecondary)
            Spacer(Modifier.width(Spacing.sm))
            BasicTextField(
                value = text,
                onValueChange = { input ->
                    val ok = if (wholeOnly) input.all { it.isDigit() } else input.all { it.isDigit() || it == '.' || it == ',' }
                    // Nol di depan dibuang untuk mata uang tanpa desimal ("0500" → "500").
                    if (ok && input.length <= 15) onTextChange(if (wholeOnly) input.trimStart('0').ifEmpty { if (input.isEmpty()) "" else "0" } else input)
                },
                textStyle = style,
                singleLine = true,
                visualTransformation = transformation,
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(keyboardType = if (wholeOnly) KeyboardType.Number else KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier
                    .width(androidx.compose.foundation.layout.IntrinsicSize.Min)
                    .semantics { contentDescription = label; error?.let { stateDescription = it } },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.Center) {
                        if (text.isEmpty()) Text("0", style = style.copy(color = colors.textSecondary))
                        inner()
                    }
                },
            )
        }
        val sub = error ?: caption
        if (sub != null) {
            Text(
                sub,
                style = WrathfulTheme.type.caption,
                color = if (error != null) colors.negative else colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Sisipkan pemisah ribuan pada deret angka, dengan pemetaan posisi kursor yang benar. */
class GroupingTransformation(private val separator: Char) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val out = groupDigits(raw, separator)
        return TransformedText(AnnotatedString(out), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = groupedOffset(raw.length, offset)
            override fun transformedToOriginal(offset: Int): Int {
                // Hitung digit di kiri posisi tampilan.
                var digits = 0
                for (i in 0 until offset.coerceAtMost(out.length)) if (out[i] != separator) digits++
                return digits.coerceAtMost(raw.length)
            }
        })
    }

    companion object {
        fun groupDigits(raw: String, separator: Char): String {
            if (raw.length <= 3) return raw
            val sb = StringBuilder()
            raw.forEachIndexed { i, c ->
                if (i > 0 && (raw.length - i) % 3 == 0) sb.append(separator)
                sb.append(c)
            }
            return sb.toString()
        }

        /**
         * Posisi tampilan untuk posisi [offset] di teks asli sepanjang [length]. Pemisah disisipkan
         * sebelum karakter ke-i (1 ≤ i < length) bila (length − i) habis dibagi 3; kursor di depan
         * karakter ke-o diletakkan sesudah pemisahnya.
         */
        fun groupedOffset(length: Int, offset: Int): Int {
            val o = offset.coerceIn(0, length)
            val seps = (1..minOf(o, length - 1)).count { (length - it) % 3 == 0 }
            return o + seps
        }
    }
}

/** Parse nominal dari teks BigAmountField (memakai aturan AmountParser biasa). */
fun parseBigAmount(text: String, currency: Currency): Long? = AmountParser.parse(text, currency)?.takeIf { it > 0 }

// ---------------------------------------------------------------- Teks berbentuk pill

@Composable
fun PillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    maxLength: Int = 80,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    singleLine: Boolean = true,
) {
    val colors = WrathfulTheme.colors
    Column(modifier.fillMaxWidth()) {
        BasicTextField(
            value = value,
            onValueChange = { if (it.length <= maxLength) onValueChange(it) },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            textStyle = WrathfulTheme.type.rowTitle.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = capitalization, imeAction = if (singleLine) ImeAction.Next else ImeAction.Default),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = placeholder; error?.let { stateDescription = it } },
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .background(colors.surface, if (singleLine) Shapes.pill else RoundedCornerShape(20.dp))
                        .border(1.dp, if (error != null) colors.negative else colors.hairline, if (singleLine) Shapes.pill else RoundedCornerShape(20.dp))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) Text(placeholder, style = WrathfulTheme.type.rowTitle, color = colors.textSecondary)
                    inner()
                }
            },
        )
        if (error != null) {
            Text(error, style = WrathfulTheme.type.caption, color = colors.negative, modifier = Modifier.padding(start = 20.dp, top = 4.dp))
        }
    }
}

// ---------------------------------------------------------------- Chip

/** Chip pill dengan ikon; [tint] mewarnai ikon (mis. warna kategori). */
@Composable
fun ChipButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color? = null,
    trailingArrow: Boolean = false,
    selected: Boolean = false,
) {
    val colors = WrathfulTheme.colors
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(Shapes.pill)
            .background(if (selected) (tint ?: colors.accent).copy(alpha = 0.22f) else colors.surfaceHigh)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = tint ?: colors.textPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = WrathfulTheme.type.micro.copy(fontSize = 14.sp), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailingArrow) {
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

/** Chip tanggal: "Hari ini"/"Kemarin"/tanggal pendek; ketuk → pemilih tanggal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateChip(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    today: LocalDate = LocalDate.now(),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val locale = currentLocale()
    val formatter = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy", locale) }
    val dateText = when (date) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> date.format(formatter)
    }
    val label = if (prefix != null) "$prefix: $dateText" else dateText
    ChipButton(label, { open = true }, modifier, icon = Icons.Outlined.CalendarMonth, trailingArrow = true)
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

/** Chip yang membuka menu pilihan. */
@Composable
fun <T> MenuChip(
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    optionIcon: ((T) -> Pair<ImageVector, Color>?)? = null,
) {
    var open by remember { mutableStateOf(false) }
    val colors = WrathfulTheme.colors
    val selectedIcon = optionIcon?.invoke(selected)
    Box(modifier) {
        ChipButton(optionLabel(selected), { open = true }, icon = selectedIcon?.first ?: icon, tint = selectedIcon?.second, trailingArrow = true)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = Shapes.card, containerColor = colors.surfaceAlt) {
            options.forEach { option ->
                val oi = optionIcon?.invoke(option)
                DropdownMenuItem(
                    text = { Text(optionLabel(option), style = WrathfulTheme.type.rowTitle) },
                    leadingIcon = oi?.let { (ic, c) -> { Icon(ic, null, tint = c) } },
                    trailingIcon = if (option == selected) ({ Icon(Icons.Filled.Check, null, tint = colors.textPrimary) }) else null,
                    onClick = { open = false; onSelect(option) },
                )
            }
        }
    }
}

/** Chip bergaris putus-putus "+ Label" untuk field opsional yang belum diisi. */
@Composable
fun OptionalChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WrathfulTheme.colors
    val dash = colors.textSecondary.copy(alpha = 0.7f)
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(Shapes.pill)
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                drawRoundRect(
                    dash,
                    topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(size.height / 2),
                    style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                )
            }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Add, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = WrathfulTheme.type.micro.copy(fontSize = 14.sp), color = colors.textSecondary)
    }
}

/** Baris chip yang membungkus ke bawah bila tidak muat. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) { content() }
}

// ---------------------------------------------------------------- Kisi tanggal

/** Tanggal 1–31 dalam kisi 7 kolom; tanggal yang tidak ada di bulan pendek jatuh ke hari terakhir. */
@Composable
fun DayGrid(selected: Int, onSelect: (Int) -> Unit, label: String, modifier: Modifier = Modifier) {
    val colors = WrathfulTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(20.dp))
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        (1..31).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                week.forEach { day ->
                    val isSel = day == selected
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(if (isSel) colors.textPrimary else Color.Transparent)
                            .clickable(role = Role.RadioButton, onClick = { onSelect(day) })
                            .semantics { this.selected = isSel },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            day.toString(),
                            style = WrathfulTheme.type.rowTitle,
                            color = if (isSel) colors.page else colors.textPrimary,
                        )
                    }
                }
                // Baris terakhir (29–31) diisi ruang kosong supaya kolom tetap sejajar.
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// ---------------------------------------------------------------- Grup baris inset

/** Kartu berisi baris label-kiri/nilai-kanan dengan garis pemisah tipis (form panjang). */
@Composable
fun InsetGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(WrathfulTheme.colors.surface, RoundedCornerShape(20.dp)),
        content = content,
    )
}

@Composable
fun InsetDivider() {
    HorizontalDivider(Modifier.padding(start = Spacing.lg), color = WrathfulTheme.colors.hairline)
}

/** Baris inset dengan isian teks rata kanan. */
@Composable
fun InsetTextRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Words,
    maxLength: Int = 60,
    suffix: String? = null,
    error: Boolean = false,
) {
    val colors = WrathfulTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Label dan isian berbagi lebar; label panjang membungkus, isian tetap punya ruang.
        Text(
            label,
            style = WrathfulTheme.type.rowTitle,
            color = if (error) colors.negative else colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = Spacing.md, top = 6.dp, bottom = 6.dp),
        )
        BasicTextField(
            value = value,
            onValueChange = { if (it.length <= maxLength) onValueChange(it) },
            singleLine = true,
            textStyle = WrathfulTheme.type.rowTitle.copy(color = colors.textSecondary, textAlign = TextAlign.End),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = capitalization, imeAction = ImeAction.Next),
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterEnd) {
                    if (value.isEmpty()) Text(placeholder, style = WrathfulTheme.type.rowTitle, color = colors.textSecondary.copy(alpha = 0.6f), textAlign = TextAlign.End)
                    inner()
                }
            },
        )
        if (suffix != null) Text(" $suffix", style = WrathfulTheme.type.rowTitle, color = colors.textSecondary)
    }
}

/** Baris inset yang membuka menu pilihan (nilai di kanan + ▾). */
@Composable
fun <T> InsetSelectRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val colors = WrathfulTheme.colors
    val current = optionLabel(selected)
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(role = Role.DropdownList, onClickLabel = label) { open = true }
                .padding(horizontal = Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, modifier = Modifier.weight(1f))
            Text(current, style = WrathfulTheme.type.rowTitle, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = Shapes.card, containerColor = colors.surfaceAlt) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option), style = WrathfulTheme.type.rowTitle) },
                    trailingIcon = if (option == selected) ({ Icon(Icons.Filled.Check, null, tint = colors.textPrimary) }) else null,
                    onClick = { open = false; onSelect(option) },
                )
            }
        }
    }
}

/** Baris inset berisi nominal (keyboard angka, rata kanan). */
@Composable
fun InsetAmountRow(label: String, text: String, onTextChange: (String) -> Unit, currency: Currency, error: Boolean = false) {
    InsetTextRow(
        label = label,
        value = text,
        onValueChange = { input -> if (input.all { it.isDigit() || it == '.' || it == ',' }) onTextChange(input) },
        placeholder = "${currency.symbol} 0",
        keyboardType = if (currency.fractionDigits > 0) KeyboardType.Decimal else KeyboardType.Number,
        capitalization = KeyboardCapitalization.None,
        maxLength = 18,
        error = error,
    )
}
