package com.rinaldi.wrathful.feature.automation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.DetailScreen
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.TextInput
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.domain.IgnoreReason
import com.rinaldi.wrathful.domain.NotificationParser
import com.rinaldi.wrathful.domain.ParseResult
import com.rinaldi.wrathful.ui.ShellActions

/** Contoh sintetis (bukan teks asli bank) untuk mencoba pengurai. */
private val SAMPLES = listOf(
    "Transaksi" to "Transaksi kartu kredit ****1234 sebesar Rp 125.000 di KOPI KENANGAN pada 12/01 berhasil.",
    "Dana masuk" to "Dana masuk Rp2.500.000,00 dari BUDI SANTOSO ke rekening Anda. Saldo Rp10.250.000",
    "OTP" to "JANGAN BERIKAN kode OTP 123456 kepada siapa pun.",
)

/**
 * Tempel teks notifikasi asli untuk melihat apa yang terbaca. Tidak ada yang disimpan dari layar ini —
 * gunanya memeriksa pola bank Anda sebelum mengandalkan catat otomatis.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParserTestScreen(actions: ShellActions) {
    var title by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    val result = remember(title, text) { if (title.isBlank() && text.isBlank()) null else NotificationParser.parse(title, text) }

    DetailScreen(title = stringResource(R.string.parser_test_title), onBack = actions.back, onEdit = null, onDelete = null) {
        item { FormNote(stringResource(R.string.parser_test_intro)) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SAMPLES.forEach { (label, sample) ->
                    AssistChip(onClick = { title = ""; text = sample }, label = { Text(label) })
                }
            }
        }
        item { TextInput(title, { title = it }, stringResource(R.string.parser_test_field_title), maxLength = 120) }
        item { TextInput(text, { text = it }, stringResource(R.string.parser_test_field_text), singleLine = false, maxLength = 1_000) }
        if (result != null) item { ResultCard(result) }
    }
}

@Composable
private fun ResultCard(result: ParseResult) {
    val colors = WrathfulTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .padding(Spacing.cardPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        when (result) {
            is ParseResult.Ignored -> {
                Text(stringResource(R.string.parser_ignored), style = WrathfulTheme.type.rowTitle, color = colors.textPrimary)
                Text(
                    stringResource(
                        when (result.reason) {
                            IgnoreReason.Otp -> R.string.parser_reason_otp
                            IgnoreReason.Failed -> R.string.parser_reason_failed
                            IgnoreReason.Promo -> R.string.parser_reason_promo
                            IgnoreReason.NoAmount -> R.string.parser_reason_no_amount
                            IgnoreReason.BalanceOnly -> R.string.parser_reason_balance
                        },
                    ),
                    style = WrathfulTheme.type.caption, color = colors.textSecondary,
                )
            }
            is ParseResult.Parsed -> {
                Text(
                    stringResource(if (result.needsCheck) R.string.parser_read_check else R.string.parser_read_ok),
                    style = WrathfulTheme.type.rowTitle, color = colors.textPrimary,
                )
                Field(stringResource(R.string.field_amount)) { MoneyText(result.amount, currency = result.currency) }
                Field(stringResource(R.string.parser_type)) {
                    Text(stringResource(if (result.type == EntryType.Income) R.string.entry_type_income else R.string.entry_type_expense), color = colors.textPrimary)
                }
                Field(stringResource(R.string.parser_merchant)) { Text(result.merchant ?: "—", color = colors.textPrimary) }
                Field(stringResource(R.string.parser_card)) { Text(result.cardLast4?.let { "•••• $it" } ?: "—", color = colors.textPrimary) }
            }
        }
    }
}

@Composable
private fun Field(label: String, value: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = WrathfulTheme.type.body, color = WrathfulTheme.colors.textSecondary, modifier = Modifier.weight(1f))
        value()
    }
}
