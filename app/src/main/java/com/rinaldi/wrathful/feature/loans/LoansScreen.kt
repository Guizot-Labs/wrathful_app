package com.rinaldi.wrathful.feature.loans

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.ListRow
import com.rinaldi.wrathful.core.designsystem.component.PageTitle
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.outlinedButtonColors
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.LoanKind
import com.rinaldi.wrathful.core.ui.formatDate
import com.rinaldi.wrathful.data.repository.LoanDue
import com.rinaldi.wrathful.data.repository.LoanRepository
import com.rinaldi.wrathful.data.repository.Loans
import com.rinaldi.wrathful.domain.LoanStatus
import com.rinaldi.wrathful.ui.AddAction
import com.rinaldi.wrathful.ui.InstallmentFormKey
import com.rinaldi.wrathful.ui.MortgageDetailKey
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class LoansState(val loans: Loans, val month: YearMonth, val dues: List<LoanDue>) {
    val dueThisMonth: Long get() = dues.sumOf { it.amount }
    val paidThisMonth: Long get() = dues.filter { it.paid }.sumOf { it.amount }
    fun dueOf(id: String) = dues.firstOrNull { it.id == id }
}

@HiltViewModel
class LoansViewModel @Inject constructor(private val loans: LoanRepository, clock: Clock) : ViewModel() {
    val state: StateFlow<LoansState?> = loans.loans.map { l ->
        val month = YearMonth.from(LocalDate.now(clock))
        LoansState(l, month, l.duesIn(month))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun togglePaid(due: LoanDue) = viewModelScope.launch { loans.setPaid(due.kind, due.id, due.month, !due.paid) }
}

/** Ringkasan "berikutnya: tgl" atau "Lunas" (nominal sudah tampil di kolom kanan baris). */
@Composable
fun nextLine(status: LoanStatus): String =
    if (status.done) stringResource(R.string.loan_done)
    else stringResource(R.string.loan_next_date, formatDate(status.nextDue!!))

@Composable
fun LoansScreen(innerPadding: PaddingValues, actions: ShellActions, viewModel: LoansViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val s = state
    val colors = WrathfulTheme.colors
    TabContent(innerPadding) {
        item { PageTitle(stringResource(R.string.loans_title)) }
        if (s == null) return@TabContent
        if (s.loans.isEmpty) {
            item {
                EmptyState(
                    icon = Icons.Outlined.EventRepeat,
                    title = stringResource(R.string.loans_empty_title),
                    body = stringResource(R.string.loans_empty_body),
                    actionLabel = stringResource(R.string.add_installment),
                    onAction = { actions.onAdd(AddAction.Installment) },
                )
            }
            item {
                OutlinedButton(onClick = { actions.onAdd(AddAction.Mortgage) }, modifier = Modifier.fillMaxWidth(), colors = outlinedButtonColors()) {
                    Text(stringResource(R.string.add_mortgage))
                }
            }
            return@TabContent
        }
        item {
            HeroStatCard(
                label = stringResource(R.string.loans_remaining),
                amountMinor = s.loans.totalRemaining,
                badge = if (s.dues.isNotEmpty() && s.dues.all { it.paid }) ({ StatusPill(stringResource(R.string.loans_month_done), color = colors.positive.copy(alpha = 0.2f), textColor = colors.positive) }) else null,
                progress = if (s.dueThisMonth > 0) s.paidThisMonth.toFloat() / s.dueThisMonth else null,
                progressColor = colors.positive,
                rows = listOf(
                    StatRow(stringResource(R.string.loans_due_this_month), s.dueThisMonth),
                    StatRow(stringResource(R.string.loans_paid_this_month), s.paidThisMonth),
                ),
                onToggleHidden = actions.onToggleHideAmounts,
            )
        }
        if (s.loans.mortgages.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.mortgage_section)) }
            items(s.loans.mortgages, key = { it.mortgage.id }) { item ->
                val m = item.mortgage
                ListRow(
                    icon = Icons.Outlined.HomeWork,
                    tint = CategoryPalette.slate,
                    title = m.propertyName,
                    subtitle = "${m.bankName} · ${nextLine(item.status)}",
                    amountMinor = item.status.remainingBalance,
                    caption = stringResource(R.string.loan_remaining_short),
                    progress = if (m.originalLoan > 0) 1f - item.status.remainingBalance.toFloat() / m.originalLoan else 0f,
                    progressColor = colors.positive,
                    onClick = { actions.navigate(MortgageDetailKey(m.id)) },
                    trailing = s.dueOf(m.id)?.let { due -> { PaidToggle(due) { viewModel.togglePaid(due) } } },
                )
            }
        }
        if (s.loans.installments.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.installment_section)) }
            items(s.loans.installments, key = { it.installment.id }) { item ->
                val i = item.installment
                ListRow(
                    icon = Icons.Outlined.EventRepeat,
                    tint = CategoryPalette.amber,
                    title = i.name,
                    subtitle = listOfNotNull(i.provider, nextLine(item.status)).joinToString(" · "),
                    amountMinor = item.status.remainingBalance,
                    caption = stringResource(R.string.loan_months_progress, item.status.paidCount, item.status.totalCount),
                    progress = if (item.status.totalCount > 0) item.status.paidCount.toFloat() / item.status.totalCount else 0f,
                    progressColor = colors.positive,
                    onClick = { actions.navigate(InstallmentFormKey(i.id)) },
                    trailing = s.dueOf(i.id)?.let { due -> { PaidToggle(due) { viewModel.togglePaid(due) } } },
                )
            }
        }
    }
}

/** Centang lunas untuk angsuran bulan ini (sama dengan tombol di Tagihan). */
@Composable
fun PaidToggle(due: LoanDue, onToggle: () -> Unit) {
    val colors = WrathfulTheme.colors
    IconButton(onClick = onToggle) {
        Icon(
            if (due.paid) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
            contentDescription = stringResource(if (due.paid) R.string.bill_mark_unpaid else R.string.bill_mark_paid),
            tint = if (due.paid) colors.positive else colors.textSecondary,
        )
    }
}

val LoanKind.icon get() = if (this == LoanKind.Mortgage) Icons.Outlined.HomeWork else Icons.Outlined.EventRepeat
