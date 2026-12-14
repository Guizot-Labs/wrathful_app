package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.domain.AmountParser
import java.time.LocalDate

/** Kerangka layar detail: app bar (kembali, ubah, hapus) + daftar bergulir. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    title: String,
    onBack: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    content: LazyListScope.() -> Unit,
) {
    val colors = WrathfulTheme.colors
    Scaffold(
        containerColor = colors.page,
        topBar = {
            TopAppBar(
                title = { Text(title, style = WrathfulTheme.type.sectionHeader, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    if (onEdit != null) IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit)) }
                    if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete), tint = colors.negative) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.page, titleContentColor = colors.textPrimary,
                    navigationIconContentColor = colors.textPrimary, actionIconContentColor = colors.textPrimary,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.rowGap),
            content = content,
        )
    }
}

/** Warna tombol garis: teks utama (bukan primary Material yang redup di tema gelap). */
@Composable
fun outlinedButtonColors() = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = WrathfulTheme.colors.textPrimary)

/** Bar progres tipis (4dp) untuk baris daftar; warna ditentukan pemanggil. */
@Composable
fun ThinProgress(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val track = WrathfulTheme.colors.surfaceHigh
    val clamped = fraction.coerceIn(0f, 1f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f) },
    ) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, size = size, cornerRadius = r)
        if (clamped > 0f) drawRoundRect(color, size = Size(size.width * clamped, size.height), cornerRadius = r)
    }
}

/**
 * Baris daftar umum: ikon, judul, keterangan, nominal di kanan, dan (opsional) bar progres di bawah.
 * [trailing] menggantikan nominal kalau perlu kontrol lain.
 */
@Composable
fun ListRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String?,
    amountMinor: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    progressColor: Color = WrathfulTheme.colors.accent,
    amountColor: Color = Color.Unspecified,
    caption: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = WrathfulTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.rowHeight)
            .background(colors.surface, Shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tint)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(title, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, style = WrathfulTheme.type.caption, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(Spacing.sm))
            Column(horizontalAlignment = Alignment.End) {
                if (amountMinor != null) MoneyText(amountMinor, color = amountColor)
                if (caption != null) Text(caption, style = WrathfulTheme.type.caption, color = colors.textSecondary, maxLines = 1)
            }
            trailing?.invoke()
        }
        if (progress != null) {
            Spacer(Modifier.height(Spacing.md))
            ThinProgress(progress, progressColor)
        }
    }
}

/** Chip cepat (mis. "Separuh", "Penuh") yang mengisi field nominal. */
data class QuickAmount(val label: String, val amount: Long)

/**
 * Dialog nominal + tanggal (+ catatan): dipakai setoran goal, pembayaran utang-piutang, dan prabayar KPR.
 * [validate] mengembalikan pesan galat untuk nominal yang sudah terbaca (mis. melebihi sisa).
 * [extra] untuk kontrol tambahan; [preview] dirender di bawah field dengan nilai terkini.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmountDateDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (amount: Long, date: LocalDate, note: String) -> Unit,
    help: String? = null,
    quickAmounts: List<QuickAmount> = emptyList(),
    showNote: Boolean = true,
    validate: (Long) -> String? = { null },
    extra: @Composable ColumnScope.() -> Unit = {},
    preview: (@Composable (amount: Long?, date: LocalDate) -> Unit)? = null,
) {
    val currency = LocalMainCurrency.current
    var amountText by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var note by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }
    val amount = AmountParser.parse(amountText, currency)?.takeIf { it > 0 }
    val error = when {
        amount == null -> if (showError) stringResource(R.string.field_amount_invalid) else null
        else -> validate(amount)
    }
    val colors = WrathfulTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (help != null) FormNote(help)
                AmountInput(amountText, { amountText = it; showError = false }, stringResource(R.string.field_amount), currency, error = error)
                if (quickAmounts.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        quickAmounts.forEach { q ->
                            Text(
                                "${q.label} · ${money(q.amount)}",
                                style = WrathfulTheme.type.micro,
                                color = colors.textPrimary,
                                modifier = Modifier
                                    .background(colors.surface, Shapes.pill)
                                    .border(1.dp, colors.hairline, Shapes.pill)
                                    .clickable(role = Role.Button) { amountText = AmountParser.toInput(q.amount, currency); showError = false }
                                    .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                            )
                        }
                    }
                }
                DateInput(date, { date = it }, stringResource(R.string.field_date))
                extra()
                if (showNote) TextInput(note, { note = it }, stringResource(R.string.field_notes), maxLength = 80)
                preview?.invoke(amount, date)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (amount == null) showError = true
                else if (validate(amount) == null) onConfirm(amount, date, note)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = colors.surfaceAlt,
    )
}
