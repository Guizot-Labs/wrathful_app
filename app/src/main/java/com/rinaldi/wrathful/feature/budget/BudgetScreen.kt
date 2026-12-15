package com.rinaldi.wrathful.feature.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.AmountInput
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.MonthSwitcher
import com.rinaldi.wrathful.core.designsystem.component.ProgressRing
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.SelectInput
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.component.SwitchRow
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.Categories
import com.rinaldi.wrathful.core.ui.LocalCategories
import com.rinaldi.wrathful.core.ui.categoryOf
import com.rinaldi.wrathful.core.ui.iconVector
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.tint
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.periodLabel
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.BudgetOverview
import com.rinaldi.wrathful.data.repository.BudgetRepository
import com.rinaldi.wrathful.data.repository.CategoryBudget
import com.rinaldi.wrathful.domain.AmountParser
import com.rinaldi.wrathful.domain.BudgetCycle
import com.rinaldi.wrathful.domain.BudgetMath
import com.rinaldi.wrathful.domain.PaceStatus
import com.rinaldi.wrathful.domain.RingLevel
import com.rinaldi.wrathful.domain.SafeToSpend
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
import com.rinaldi.wrathful.core.designsystem.component.BackPageTitle
import com.rinaldi.wrathful.core.designsystem.component.SegmentedInput
import com.rinaldi.wrathful.feature.spending.SpendingStatistics
import com.rinaldi.wrathful.feature.spending.SpendingViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

data class BudgetUiState(val overview: BudgetOverview, val today: LocalDate, val isCurrent: Boolean)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetViewModel @javax.inject.Inject constructor(
    private val repository: BudgetRepository,
    preferences: UserPreferencesRepository,
    private val clock: Clock,
) : ViewModel() {

    private val offset = MutableStateFlow(0L)

    /** Bulan periode yang sedang berjalan bergantung tanggal gajian (mis. 10 Jan dengan gajian 25 → periode Des). */
    private val month = combine(preferences.preferences, offset) { prefs, off ->
        val today = LocalDate.now(clock)
        YearMonth.from(BudgetCycle.periodContaining(today, prefs.budgetStartDay).start).plusMonths(off)
    }.distinctUntilChanged()

    val state: StateFlow<BudgetUiState?> = month.flatMapLatest { m ->
        repository.overview(m).map { o ->
            val today = LocalDate.now(clock)
            BudgetUiState(o, today, today in o.period)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun previous() { offset.value -= 1 }
    fun next() { offset.value += 1 }

    fun save(category: String, amount: Long, rollover: Boolean) {
        val m = state.value?.overview?.month ?: return
        viewModelScope.launch { repository.setBudget(m, category, amount, rollover) }
    }

    fun delete(budgetId: String) = viewModelScope.launch { repository.delete(budgetId) }

    fun copyPrevious() {
        val m = state.value?.overview?.month ?: return
        viewModelScope.launch { repository.copyPrevious(m) }
    }
}

/** Target dialog: kategori baru (budgetId null) atau budget yang sudah ada. */
private data class EditTarget(val category: String?, val existing: CategoryBudget?)

private enum class BudgetTab { Budget, Stats }

/**
 * Budget & statistik, dibuka dari ikon pai di header Belanja (layar detail dengan tombol kembali).
 * Tab Statistik memakai [SpendingViewModel] sendiri; pemilih bulan di header mengikuti tab aktif.
 */
@Composable
fun BudgetScreen(
    innerPadding: PaddingValues,
    actions: ShellActions,
    viewModel: BudgetViewModel = hiltViewModel(),
    statsViewModel: SpendingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stats by statsViewModel.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var tab by rememberSaveable { mutableStateOf(BudgetTab.Budget) }
    val s = state

    TabContent(innerPadding) {
        item {
            BackPageTitle(stringResource(R.string.budget_title), onBack = actions.back) {
                val st = stats
                when {
                    tab == BudgetTab.Stats && st != null ->
                        MonthSwitcher(periodLabel(st.period, st.startDay), statsViewModel::previousMonth, statsViewModel::nextMonth, canGoNext = st.canGoNext)
                    tab == BudgetTab.Budget && s != null ->
                        MonthSwitcher(periodLabel(s.overview.period, s.overview.startDay), viewModel::previous, viewModel::next)
                }
            }
        }
        item {
            SegmentedInput(
                BudgetTab.entries,
                tab,
                { stringResource(if (it == BudgetTab.Budget) R.string.budget_tab_budget else R.string.budget_tab_stats) },
                { tab = it },
            )
        }
        if (tab == BudgetTab.Stats) {
            val st = stats ?: return@TabContent
            item { SpendingStatistics(st) }
            return@TabContent
        }
        if (s == null) return@TabContent
        val o = s.overview
        if (!o.hasBudgets) {
            item {
                EmptyState(
                    icon = Icons.Outlined.DonutLarge,
                    title = stringResource(R.string.budget_empty_title),
                    body = stringResource(R.string.budget_empty_body),
                    actionLabel = stringResource(R.string.budget_set),
                    onAction = { editing = EditTarget(null, null) },
                )
            }
            if (o.canCopyPrevious) {
                item {
                    OutlinedButton(onClick = viewModel::copyPrevious, modifier = Modifier.fillMaxWidth(), colors = com.rinaldi.wrathful.core.designsystem.component.outlinedButtonColors()) {
                        Icon(Icons.Outlined.ContentCopy, null)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(stringResource(R.string.budget_copy_previous))
                    }
                }
            }
        } else {
            item { BudgetHero(s, actions.onToggleHideAmounts) }
            // Dulu FAB; sekarang tombol biasa supaya tidak bertabrakan dengan navigasi mengambang.
            item {
                OutlinedButton(onClick = { editing = EditTarget(null, null) }, modifier = Modifier.fillMaxWidth(), colors = com.rinaldi.wrathful.core.designsystem.component.outlinedButtonColors()) {
                    Icon(Icons.Outlined.Edit, null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(stringResource(R.string.budget_set))
                }
            }
            item { SectionHeader(stringResource(R.string.budget_categories)) }
            items(o.categories, key = { it.budgetId }) { cb ->
                CategoryBudgetRow(cb) { editing = EditTarget(cb.category, cb) }
            }
        }
        if (o.unbudgeted.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.budget_unbudgeted)) }
            items(o.unbudgeted, key = { "u-${it.first}" }) { (cat, spent) ->
                UnbudgetedRow(cat, spent) { editing = EditTarget(cat, null) }
            }
        }
    }

    editing?.let { target ->
        val budgeted = s?.overview?.categories?.map { it.category }?.toSet().orEmpty()
        BudgetDialog(
            target = target,
            available = LocalCategories.current.visible(EntryType.Expense).map { it.key }.filter { it !in budgeted || it == target.category },
            onDismiss = { editing = null },
            onSave = { cat, amount, rollover -> viewModel.save(cat, amount, rollover); editing = null },
            onDelete = target.existing?.let { e -> { viewModel.delete(e.budgetId); editing = null } },
        )
    }
}

@Composable
private fun BudgetHero(s: BudgetUiState, onToggleHidden: () -> Unit) {
    val o = s.overview
    val colors = WrathfulTheme.colors
    val elapsed = when {
        s.isCurrent -> BudgetCycle.elapsedFraction(o.period, s.today)
        s.today > o.period.endInclusive -> 1f
        else -> 0f
    }
    val daysLeft = if (s.isCurrent) BudgetCycle.daysLeft(o.period, s.today) else 0
    val pace = BudgetMath.pace(o.totalBudget, o.totalSpent, elapsed)
    val perDay = SafeToSpend.perDay(o.totalBudget, o.totalSpent, o.upcomingBills, daysLeft)
    val (paceText, paceBg, paceFg) = when (pace) {
        PaceStatus.OnPace -> Triple(stringResource(R.string.pace_on), colors.positive.copy(alpha = 0.2f), colors.positive)
        PaceStatus.Ahead -> Triple(stringResource(R.string.pace_ahead), colors.warning.copy(alpha = 0.2f), colors.warning)
        PaceStatus.Over -> Triple(stringResource(R.string.pace_over), colors.negative.copy(alpha = 0.2f), colors.negative)
    }
    HeroStatCard(
        label = stringResource(R.string.budget_remaining),
        amountMinor = o.remaining,
        badge = { StatusPill(paceText, color = paceBg, textColor = paceFg) },
        progress = if (o.totalBudget > 0) o.totalSpent.toFloat() / o.totalBudget else 1f,
        expectedProgress = if (s.isCurrent) elapsed else null,
        progressColor = when (pace) {
            PaceStatus.OnPace -> colors.accent
            PaceStatus.Ahead -> colors.warning
            PaceStatus.Over -> colors.negative
        },
        captionStart = stringResource(R.string.budget_spent_pct, BudgetMath.percent(o.totalSpent, o.totalBudget)),
        captionEnd = if (s.isCurrent) pluralStringResource(R.plurals.days_left, daysLeft, daysLeft) else null,
        rows = buildList {
            add(StatRow(stringResource(R.string.budget_total), o.totalBudget))
            add(StatRow(stringResource(R.string.card_used), o.totalSpent))
            if (o.upcomingBills > 0) add(StatRow(stringResource(R.string.budget_upcoming_bills), o.upcomingBills))
            if (s.isCurrent) add(StatRow(stringResource(R.string.budget_safe_to_spend), perDay, stringResource(R.string.per_day)))
        },
        onToggleHidden = onToggleHidden,
    )
}

@Composable
private fun CategoryBudgetRow(cb: CategoryBudget, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    val category = categoryOf(cb.category)
    val level = BudgetMath.ring(cb.available, cb.spent)
    val ringColor = when (level) {
        RingLevel.Healthy -> colors.positive
        RingLevel.Warning -> colors.warning
        RingLevel.Over -> colors.negative
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.rowHeight)
            .background(colors.surface, Shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProgressRing(if (cb.available > 0) cb.spent.toFloat() / cb.available else 1f, ringColor, category.iconVector, category.tint)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(category.label(), style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.budget_spent_of, money(cb.spent), money(cb.available)), style = WrathfulTheme.type.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (cb.carry != 0L) {
                Text(
                    stringResource(if (cb.carry > 0) R.string.budget_carry_in else R.string.budget_carry_out, money(kotlin.math.abs(cb.carry))),
                    style = WrathfulTheme.type.micro, color = if (cb.carry > 0) colors.positive else colors.negative,
                )
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        Column(horizontalAlignment = Alignment.End) {
            // Sisa yang ditonjolkan: pertanyaan pemakai budget selalu "masih boleh berapa?".
            MoneyText(cb.remaining, color = if (cb.remaining < 0) colors.negative else colors.textPrimary)
            Text(stringResource(if (cb.remaining < 0) R.string.budget_over_label else R.string.budget_left_label), style = WrathfulTheme.type.micro, color = colors.textSecondary)
        }
    }
}

@Composable
private fun UnbudgetedRow(categoryKey: String, spent: Long, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    val category = categoryOf(categoryKey)
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.budget_set), onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(category.iconVector, null, tint = category.tint)
        Spacer(Modifier.width(Spacing.md))
        Text(category.label(), style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, modifier = Modifier.weight(1f))
        MoneyText(spent)
    }
}

@Composable
private fun BudgetDialog(
    target: EditTarget,
    available: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, Long, Boolean) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val currency: Currency = LocalMainCurrency.current
    var category by rememberSaveable { mutableStateOf(target.category ?: available.firstOrNull() ?: Categories.fallback(EntryType.Expense)) }
    var amountText by rememberSaveable { mutableStateOf(target.existing?.let { AmountParser.toInput(it.amount, currency) } ?: "") }
    var rollover by rememberSaveable { mutableStateOf(target.existing?.rollover ?: false) }
    var showError by rememberSaveable { mutableStateOf(false) }
    val amount = AmountParser.parse(amountText, currency)?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (target.existing != null) R.string.budget_edit else R.string.budget_set)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (target.existing == null && target.category == null) {
                    SelectInput(stringResource(R.string.field_category), available, category, { categoryOf(it).label() }, { category = it })
                } else {
                    Text(categoryOf(category).label(), style = WrathfulTheme.type.rowTitle, color = WrathfulTheme.colors.textPrimary)
                }
                AmountInput(amountText, { amountText = it; showError = false }, stringResource(R.string.budget_amount), currency, error = if (showError && amount == null) stringResource(R.string.field_amount_invalid) else null)
                SwitchRow(stringResource(R.string.budget_rollover), rollover, { rollover = it }, subtitle = stringResource(R.string.budget_rollover_desc))
                FormNote(stringResource(R.string.budget_note_cycle))
            }
        },
        confirmButton = {
            TextButton(onClick = { if (amount == null) showError = true else onSave(category, amount, rollover) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = WrathfulTheme.colors.negative) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
        containerColor = WrathfulTheme.colors.surfaceAlt,
    )
}
