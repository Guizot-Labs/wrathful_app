package com.rinaldi.wrathful.feature.loans

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.AmountDateDialog
import com.rinaldi.wrathful.core.designsystem.component.ConfirmDeleteDialog
import com.rinaldi.wrathful.core.designsystem.component.MonthInput
import com.rinaldi.wrathful.core.designsystem.component.DetailScreen
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.outlinedButtonColors
import com.rinaldi.wrathful.domain.Amortization
import com.rinaldi.wrathful.core.designsystem.component.SegmentedInput
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.component.TextInput
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.LoanKind
import com.rinaldi.wrathful.core.model.PrepaymentEffect
import com.rinaldi.wrathful.core.ui.formatDate
import com.rinaldi.wrathful.core.ui.formatMonth
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.data.repository.LoanRepository
import com.rinaldi.wrathful.data.repository.MortgageItem
import com.rinaldi.wrathful.domain.PrepaymentImpact
import com.rinaldi.wrathful.domain.RateParser
import com.rinaldi.wrathful.domain.ScheduleRow
import com.rinaldi.wrathful.domain.key
import com.rinaldi.wrathful.ui.MortgageDetailKey
import com.rinaldi.wrathful.ui.MortgageFormKey
import com.rinaldi.wrathful.ui.ShellActions
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

data class MortgageDetailState(val item: MortgageItem?, val month: YearMonth)

@HiltViewModel(assistedFactory = MortgageDetailViewModel.Factory::class)
class MortgageDetailViewModel @AssistedInject constructor(
    @Assisted private val mortgageId: String,
    private val loans: LoanRepository,
    clock: Clock,
) : ViewModel() {
    @AssistedFactory interface Factory { fun create(mortgageId: String): MortgageDetailViewModel }

    val state: StateFlow<MortgageDetailState?> = loans.loans
        .map { l -> MortgageDetailState(l.mortgages.firstOrNull { it.mortgage.id == mortgageId }, YearMonth.now(clock)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun togglePaid(month: YearMonth, paid: Boolean) = viewModelScope.launch { loans.setPaid(LoanKind.Mortgage, mortgageId, month, paid) }
    fun addPrepayment(amount: Long, date: LocalDate, effect: PrepaymentEffect) = viewModelScope.launch { loans.addPrepayment(mortgageId, amount, date, effect) }
    fun deletePrepayment(id: String) = viewModelScope.launch { loans.deletePrepayment(mortgageId, id) }
    fun addRateChange(from: YearMonth, bps: Long) = viewModelScope.launch { loans.addRateChange(mortgageId, from, bps) }
    fun deleteRateChange(id: String) = viewModelScope.launch { loans.deleteRateChange(mortgageId, id) }
    fun delete() = viewModelScope.launch { loans.deleteMortgage(mortgageId) }
}

/** "7,25%" (id) / "7.25%" (en) dari basis poin — pemisah desimal mengikuti bahasa. */
@Composable
fun rateLabel(bps: Long): String {
    val separator = java.text.DecimalFormatSymbols.getInstance(com.rinaldi.wrathful.core.ui.currentLocale()).decimalSeparator
    return stringResource(R.string.rate_percent, RateParser.toInput(bps).replace('.', separator))
}

private const val SCHEDULE_PREVIEW = 12

@Composable
fun MortgageDetailScreen(key: MortgageDetailKey, actions: ShellActions) {
    val vm = hiltViewModel<MortgageDetailViewModel, MortgageDetailViewModel.Factory>(creationCallback = { it.create(key.mortgageId) })
    val state by vm.state.collectAsStateWithLifecycle()
    var showPrepay by rememberSaveable { mutableStateOf(false) }
    var showRate by rememberSaveable { mutableStateOf(false) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // (isPrepayment, id)
    val colors = WrathfulTheme.colors

    LaunchedEffect(state) { if (state != null && state?.item == null) actions.back() }
    val s = state
    val item = s?.item

    DetailScreen(
        title = item?.mortgage?.propertyName.orEmpty(),
        onBack = actions.back,
        onEdit = { actions.navigate(MortgageFormKey(key.mortgageId)) },
        onDelete = { confirmDelete = true },
    ) {
        if (s == null || item == null) return@DetailScreen
        val m = item.mortgage
        val status = item.status
        item {
            HeroStatCard(
                label = stringResource(R.string.mortgage_remaining),
                amountMinor = status.remainingBalance,
                badge = { StatusPill(stringResource(R.string.loan_months_progress, status.paidCount, status.totalCount)) },
                progress = if (m.originalLoan > 0) 1f - status.remainingBalance.toFloat() / m.originalLoan else 0f,
                progressColor = colors.positive,
                captionStart = m.bankName,
                captionEnd = rateLabel(item.currentRateBps(s.month)),
                rows = listOf(
                    StatRow(stringResource(R.string.mortgage_loan), m.originalLoan),
                    StatRow(stringResource(R.string.loan_monthly), status.nextAmount),
                    StatRow(stringResource(R.string.mortgage_total_interest), item.schedule.totalInterest),
                ),
                onToggleHidden = actions.onToggleHideAmounts,
            )
        }
        item {
            val next = status.nextMonth
            FormNote(
                if (next == null) stringResource(R.string.loan_done)
                else stringResource(R.string.mortgage_next_long, formatDate(status.nextDue!!), money(status.nextAmount), formatMonth(item.schedule.endMonth ?: next)),
            )
        }
        status.nextMonth?.let { next ->
            item {
                FilledTonalButton(onClick = { vm.togglePaid(next, true) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.mortgage_mark_paid, formatMonth(next)))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(onClick = { showPrepay = true }, modifier = Modifier.weight(1f), enabled = status.remainingBalance > 0, colors = outlinedButtonColors()) {
                    Icon(Icons.Outlined.Savings, null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(stringResource(R.string.mortgage_prepay))
                }
                OutlinedButton(onClick = { showRate = true }, modifier = Modifier.weight(1f), colors = outlinedButtonColors()) {
                    Icon(Icons.Outlined.Percent, null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(stringResource(R.string.mortgage_rate_change))
                }
            }
        }

        if (item.prepayments.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.mortgage_prepayments)) }
            item {
                val lastMonth = YearMonth.from(item.prepayments.maxOf { it.paidOn })
                ImpactCard(Amortization.impact(item.baseline, item.schedule, lastMonth))
            }
            items(item.prepayments, key = { "p-${it.id}" }) { p ->
                SimpleRow(
                    title = formatDate(p.paidOn),
                    subtitle = stringResource(if (p.effect == PrepaymentEffect.ShortenTenor) R.string.prepay_effect_tenor else R.string.prepay_effect_installment),
                    amount = p.amount,
                    onClick = { deleteTarget = true to p.id },
                )
            }
        }

        item { SectionHeader(stringResource(R.string.mortgage_rates)) }
        item { SimpleRow(formatMonth(item.first), stringResource(R.string.mortgage_rate_initial), null, rateLabel(m.interestRateBps), onClick = null) }
        items(item.periods, key = { "r-${it.id}" }) { p ->
            SimpleRow(formatMonth(YearMonth.from(p.startMonth)), stringResource(R.string.mortgage_rate_from), null, rateLabel(p.interestRateBps), onClick = { deleteTarget = false to p.id })
        }

        item { SectionHeader(stringResource(R.string.mortgage_schedule)) }
        item { FormNote(stringResource(R.string.mortgage_schedule_hint)) }
        // Default: 12 baris mulai dari angsuran berikutnya; "Tampilkan semua" membuka seluruh tenor.
        val startIndex = status.nextMonth?.let { n -> item.schedule.rows.indexOfFirst { it.month == n } }?.coerceAtLeast(0) ?: 0
        val rows = if (showAll) item.schedule.rows else item.schedule.rows.drop(startIndex).take(SCHEDULE_PREVIEW)
        items(rows, key = { "s-${it.index}" }) { row ->
            ScheduleRowItem(row, paid = row.month.key() in m.paidMonths, onToggle = { vm.togglePaid(row.month, row.month.key() !in m.paidMonths) })
        }
        if (item.schedule.rows.size > SCHEDULE_PREVIEW) {
            item {
                TextButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (showAll) R.string.show_less else R.string.mortgage_show_all, item.schedule.rows.size))
                }
            }
        }
    }

    if (item != null && showPrepay) {
        var effect by rememberSaveable { mutableStateOf(PrepaymentEffect.ShortenTenor) }
        val overError = stringResource(R.string.prepay_over, money(item.status.remainingBalance))
        AmountDateDialog(
            title = stringResource(R.string.mortgage_prepay),
            help = stringResource(R.string.prepay_help),
            showNote = false,
            validate = { if (it > item.status.remainingBalance) overError else null },
            onDismiss = { showPrepay = false },
            onConfirm = { amount, date, _ -> vm.addPrepayment(amount, date, effect); showPrepay = false },
            extra = {
                SegmentedInput(
                    PrepaymentEffect.entries, effect,
                    { stringResource(if (it == PrepaymentEffect.ShortenTenor) R.string.prepay_effect_tenor else R.string.prepay_effect_installment) },
                    { effect = it },
                )
            },
            preview = { amount, date ->
                if (amount != null && amount <= item.status.remainingBalance) ImpactCard(item.preview(amount, date, effect))
            },
        )
    }
    if (showRate) {
        RateDialog(onDismiss = { showRate = false }, onConfirm = { from, bps -> vm.addRateChange(from, bps); showRate = false })
    }
    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.mortgage_delete_title),
            body = stringResource(R.string.loan_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
    deleteTarget?.let { (isPrepay, id) ->
        ConfirmDeleteDialog(
            title = stringResource(if (isPrepay) R.string.prepay_delete_title else R.string.rate_delete_title),
            body = stringResource(R.string.schedule_recalc_body),
            onConfirm = { if (isPrepay) vm.deletePrepayment(id) else vm.deleteRateChange(id); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
}

/** "Efek ke bank vs efek ke kamu" dari prabayar. */
@Composable
private fun ImpactCard(impact: PrepaymentImpact) {
    val colors = WrathfulTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .padding(Spacing.cardPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(stringResource(R.string.prepay_bank_side), style = WrathfulTheme.type.caption, color = colors.textSecondary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.prepay_principal_down), style = WrathfulTheme.type.body, color = colors.textPrimary, modifier = Modifier.weight(1f))
            MoneyText(impact.prepaid)
        }
        Text(stringResource(R.string.prepay_you_side), style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.padding(top = Spacing.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.prepay_interest_saved), style = WrathfulTheme.type.body, color = colors.textPrimary, modifier = Modifier.weight(1f))
            MoneyText(impact.interestSaved, color = colors.positive)
        }
        if (impact.monthsCut > 0) {
            Text(pluralStringResource(R.plurals.prepay_months_cut, impact.monthsCut, impact.monthsCut), style = WrathfulTheme.type.body, color = colors.textPrimary)
        }
        if (impact.paymentAfter in 1 until impact.paymentBefore) {
            Text(stringResource(R.string.prepay_payment_change, money(impact.paymentBefore), money(impact.paymentAfter)), style = WrathfulTheme.type.body, color = colors.textPrimary)
        }
    }
}

@Composable
private fun SimpleRow(title: String, subtitle: String?, amount: Long?, value: String? = null, onClick: (() -> Unit)?) {
    val colors = WrathfulTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary)
            if (subtitle != null) Text(subtitle, style = WrathfulTheme.type.caption, color = colors.textSecondary)
        }
        if (amount != null) MoneyText(amount)
        if (value != null) Text(value, style = WrathfulTheme.type.rowValue, color = colors.textPrimary)
    }
}

@Composable
private fun ScheduleRowItem(row: ScheduleRow, paid: Boolean, onToggle: () -> Unit) {
    val colors = WrathfulTheme.colors
    val stateLabel = stringResource(if (paid) R.string.bill_paid else R.string.bill_mark_paid)
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .clickable(role = Role.Checkbox, onClickLabel = stateLabel, onClick = onToggle)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${row.index + 1}. ${formatMonth(row.month)}", style = WrathfulTheme.type.rowTitle.copy(fontWeight = if (paid) FontWeight.Normal else FontWeight.SemiBold), color = colors.textPrimary)
                if (paid) Icon(Icons.Filled.CheckCircle, stringResource(R.string.bill_paid), tint = colors.positive, modifier = Modifier.padding(start = 6.dp).size(16.dp))
            }
            Text(
                stringResource(R.string.schedule_split, money(row.principal), money(row.interest)) +
                    if (row.prepayment > 0) " · " + stringResource(R.string.schedule_prepaid, money(row.prepayment)) else "",
                style = WrathfulTheme.type.caption, color = colors.textSecondary,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            MoneyText(row.payment, color = if (paid) colors.textSecondary else colors.textPrimary)
            Text(stringResource(R.string.schedule_balance, money(row.balance)), style = WrathfulTheme.type.caption, color = colors.textSecondary)
        }
    }
}

@Composable
private fun RateDialog(onDismiss: () -> Unit, onConfirm: (YearMonth, Long) -> Unit) {
    var rateText by rememberSaveable { mutableStateOf("") }
    var month by rememberSaveable { mutableStateOf(YearMonth.now()) }
    var showError by rememberSaveable { mutableStateOf(false) }
    val bps = RateParser.parse(rateText)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mortgage_rate_change)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                FormNote(stringResource(R.string.rate_change_help))
                TextInput(
                    rateText, { t -> if (t.all { it.isDigit() || it == '.' || it == ',' }) { rateText = t; showError = false } },
                    stringResource(R.string.mortgage_rate),
                    error = if (showError && bps == null) stringResource(R.string.mortgage_rate_invalid) else null,
                    keyboardType = KeyboardType.Decimal, maxLength = 6,
                )
                MonthInput(month, { month = it }, stringResource(R.string.rate_change_from))
            }
        },
        confirmButton = {
            TextButton(onClick = { if (bps == null) showError = true else onConfirm(month, bps) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = WrathfulTheme.colors.surfaceAlt,
    )
}
