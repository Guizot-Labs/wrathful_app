package com.rinaldi.wrathful.feature.bills

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.IconTile
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.PageTitle
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.component.SwitchRow
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.categoryOf
import com.rinaldi.wrathful.core.ui.iconVector
import com.rinaldi.wrathful.core.ui.tint
import com.rinaldi.wrathful.data.db.entity.BillEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.BillRepository
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.domain.BillMonthStatus
import com.rinaldi.wrathful.domain.BillSchedule
import com.rinaldi.wrathful.domain.BudgetMath
import com.rinaldi.wrathful.ui.AddAction
import com.rinaldi.wrathful.ui.BillsKey
import com.rinaldi.wrathful.ui.BillsSub
import com.rinaldi.wrathful.core.designsystem.component.ListRow
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.model.LoanKind
import com.rinaldi.wrathful.data.repository.LoanDue
import com.rinaldi.wrathful.data.repository.LoanRepository
import com.rinaldi.wrathful.feature.loans.PaidToggle
import com.rinaldi.wrathful.feature.loans.icon
import com.rinaldi.wrathful.ui.BillFormKey
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject

fun BillEntity.schedule() = BillSchedule(frequency, dueDay, dueMonth)

data class BillRow(val bill: BillEntity, val status: BillMonthStatus, val daysUntil: Long, val cardName: String?)

data class BillsState(
    val totalThisMonth: Long,
    val paidThisMonth: Long,
    val rows: List<BillRow>,
    val remindersOn: Boolean,
    /** Angsuran cicilan & KPR bulan ini (ikut dihitung di total). */
    val loanDues: List<LoanDue> = emptyList(),
    val today: LocalDate = LocalDate.now(),
) {
    val unpaidThisMonth: Long get() = totalThisMonth - paidThisMonth
}

@HiltViewModel
class BillsViewModel @Inject constructor(
    private val bills: BillRepository,
    cards: CardRepository,
    private val preferences: UserPreferencesRepository,
    private val loans: LoanRepository,
    clock: Clock,
) : ViewModel() {
    val state: StateFlow<BillsState?> = combine(bills.bills, cards.wallet, preferences.preferences, loans.loans) { list, wallet, prefs, loanList ->
        val today = LocalDate.now(clock)
        val month = YearMonth.from(today)
        val names = wallet.cards.associate { it.card.id to it.card.bankName }
        val rows = list.map { b ->
            val status = b.schedule().statusIn(month, b.paidPeriods, today)
            BillRow(b, status, ChronoUnit.DAYS.between(today, status.focus), b.paymentCreditLineId?.let(names::get))
        }
        val dues = loanList.duesIn(month).sortedWith(compareBy<LoanDue> { it.paid }.thenBy { it.date })
        BillsState(
            totalThisMonth = rows.sumOf { it.bill.amount * it.status.dueThisMonth } + dues.sumOf { it.amount },
            paidThisMonth = rows.sumOf { it.bill.amount * (it.status.dueThisMonth - it.status.unpaidThisMonth) } + dues.filter { it.paid }.sumOf { it.amount },
            loanDues = dues,
            today = today,
            // Yang belum lunas dulu (terdekat/terlambat di atas), yang sudah lunas di bawah.
            rows = rows.sortedWith(compareBy<BillRow> { it.status.focusPaid }.thenBy { it.status.focus }.thenBy { it.bill.name }),
            remindersOn = prefs.billReminders,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun togglePaid(row: BillRow) = viewModelScope.launch {
        bills.setPaid(row.bill.id, row.status.focusKey, paid = !row.status.focusPaid)
    }

    fun setReminders(enabled: Boolean) = viewModelScope.launch { preferences.setBillReminders(enabled) }

    fun toggleLoanPaid(due: LoanDue) = viewModelScope.launch { loans.setPaid(due.kind, due.id, due.month, !due.paid) }
}

@Composable
fun BillsScreen(
    innerPadding: PaddingValues,
    actions: ShellActions,
    header: @Composable () -> Unit = { PageTitle(stringResource(R.string.bills_title)) },
    viewModel: BillsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val s = state
    val toggleReminders = rememberReminderToggle { viewModel.setReminders(it) }
    TabContent(innerPadding) {
        item { header() }
        if (s == null) return@TabContent
        if (s.rows.isEmpty() && s.loanDues.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    title = stringResource(R.string.bills_empty_title),
                    body = stringResource(R.string.bills_empty_body),
                    actionLabel = stringResource(R.string.bills_empty_action),
                    onAction = { actions.onAdd(AddAction.Bill) },
                )
            }
            return@TabContent
        }
        item {
            HeroStatCard(
                label = stringResource(R.string.bills_left_to_pay),
                amountMinor = s.unpaidThisMonth,
                badge = { StatusPill(stringResource(R.string.bills_paid_pct, BudgetMath.percent(s.paidThisMonth, s.totalThisMonth))) },
                progress = if (s.totalThisMonth > 0) s.paidThisMonth.toFloat() / s.totalThisMonth else 0f,
                progressColor = WrathfulTheme.colors.positive,
                rows = listOf(
                    StatRow(stringResource(R.string.bills_this_month), s.totalThisMonth),
                    StatRow(stringResource(R.string.bills_paid), s.paidThisMonth),
                ),
                onToggleHidden = actions.onToggleHideAmounts,
            )
        }
        if (!s.remindersOn) {
            item {
                SwitchRow(
                    title = stringResource(R.string.reminders_title),
                    subtitle = stringResource(R.string.reminders_desc),
                    checked = false,
                    onCheckedChange = toggleReminders,
                )
            }
        }
        items(s.rows, key = { it.bill.id }) { row ->
            BillRowItem(row, onClick = { actions.navigate(BillFormKey(row.bill.id)) }, onTogglePaid = { viewModel.togglePaid(row) })
        }
        if (s.loanDues.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.bills_loans_section)) }
            items(s.loanDues, key = { "loan-${it.kind.key}-${it.id}" }) { due ->
                val days = ChronoUnit.DAYS.between(s.today, due.date).toInt()
                ListRow(
                    icon = due.kind.icon,
                    tint = if (due.kind == LoanKind.Mortgage) CategoryPalette.slate else CategoryPalette.amber,
                    title = due.name,
                    subtitle = when {
                        due.paid -> stringResource(R.string.bill_paid)
                        days < 0 -> pluralStringResource(R.plurals.overdue_days, -days, -days)
                        days == 0 -> stringResource(R.string.due_today)
                        days == 1 -> stringResource(R.string.due_tomorrow)
                        else -> pluralStringResource(R.plurals.due_in_days, days, days)
                    },
                    amountMinor = due.amount,
                    amountColor = if (due.paid) WrathfulTheme.colors.textSecondary else androidx.compose.ui.graphics.Color.Unspecified,
                    onClick = { actions.openRoot(BillsKey(if (due.kind == LoanKind.Mortgage) BillsSub.Mortgage.id else BillsSub.Installment.id)) },
                    trailing = { PaidToggle(due) { viewModel.toggleLoanPaid(due) } },
                )
            }
        }
    }
}

@Composable
private fun BillRowItem(row: BillRow, onClick: () -> Unit, onTogglePaid: () -> Unit) {
    val colors = WrathfulTheme.colors
    val category = categoryOf(row.bill.category)
    val paid = row.status.focusPaid
    val (dueLabel, pillBg, pillFg) = when {
        paid -> Triple(stringResource(R.string.bill_paid), colors.positive.copy(alpha = 0.2f), colors.positive)
        row.daysUntil < 0 -> Triple(pluralStringResource(R.plurals.overdue_days, (-row.daysUntil).toInt(), (-row.daysUntil).toInt()), colors.negative.copy(alpha = 0.2f), colors.negative)
        row.daysUntil == 0L -> Triple(stringResource(R.string.due_today), colors.warning.copy(alpha = 0.2f), colors.textPrimary)
        row.daysUntil == 1L -> Triple(stringResource(R.string.due_tomorrow), colors.warning.copy(alpha = 0.2f), colors.textPrimary)
        else -> Triple(pluralStringResource(R.plurals.due_in_days, row.daysUntil.toInt(), row.daysUntil.toInt()), colors.surfaceHigh, colors.textPrimary)
    }
    val markLabel = stringResource(if (paid) R.string.bill_mark_unpaid else R.string.bill_mark_paid)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.rowHeight)
            .background(colors.surface, Shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.md, bottom = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(category.iconVector, category.tint)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(row.bill.name, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (row.bill.autoDebit) {
                    // Ikon petir = auto-debit; maknanya juga dibacakan screen reader.
                    Icon(Icons.Outlined.Bolt, stringResource(R.string.bill_auto_debit), tint = colors.warning, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                }
            }
            Text(
                listOfNotNull(stringResource(row.bill.frequency.label), row.cardName).joinToString(" · "),
                style = WrathfulTheme.type.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(Spacing.sm))
        Column(horizontalAlignment = Alignment.End) {
            MoneyText(row.bill.amount, color = if (paid) colors.textSecondary else colors.textPrimary)
            // Status lewat teks + warna, bukan warna saja.
            StatusPill(dueLabel, color = pillBg, textColor = pillFg, modifier = Modifier.padding(top = 4.dp))
        }
        IconButton(
            onClick = onTogglePaid,
            modifier = Modifier.semantics { stateDescription = dueLabel },
        ) {
            Icon(
                if (paid) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                contentDescription = markLabel,
                tint = if (paid) colors.positive else colors.textSecondary,
            )
        }
    }
}
