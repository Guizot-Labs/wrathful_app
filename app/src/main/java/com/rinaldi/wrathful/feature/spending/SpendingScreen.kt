package com.rinaldi.wrathful.feature.spending

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material.icons.outlined.NotificationsActive
import com.rinaldi.wrathful.ui.InboxKey
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.MonthSwitcher
import com.rinaldi.wrathful.core.designsystem.component.PageTitle
import com.rinaldi.wrathful.core.designsystem.component.PillControl
import com.rinaldi.wrathful.core.designsystem.component.PillDivider
import com.rinaldi.wrathful.core.designsystem.component.PillSegment
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.TxnRow
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.SignDisplay
import com.rinaldi.wrathful.core.ui.currentLocale
import com.rinaldi.wrathful.core.ui.LocalCategories
import com.rinaldi.wrathful.core.ui.categoryOf
import com.rinaldi.wrathful.core.ui.iconVector
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.tint
import com.rinaldi.wrathful.ui.AddAction
import com.rinaldi.wrathful.ui.EntryFormKey
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
import com.rinaldi.wrathful.ui.BillsKey
import com.rinaldi.wrathful.ui.BillsSub
import com.rinaldi.wrathful.ui.BudgetKey
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.core.ui.periodLabel
import com.rinaldi.wrathful.core.designsystem.component.ChartSlice
import com.rinaldi.wrathful.core.designsystem.component.DonutWithLegend
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.ui.res.pluralStringResource
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SpendingScreen(innerPadding: PaddingValues, actions: ShellActions, viewModel: SpendingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toBePaidBack by viewModel.toBePaidBack.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingCount.collectAsStateWithLifecycle()
    val s = state
    val locale = currentLocale()
    val dayFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, d MMM", locale) }
    val today = remember { LocalDate.now() }
    val colors = WrathfulTheme.colors

    TabContent(innerPadding) {
        item {
            PageTitle(stringResource(R.string.spending_title)) {
                if (s != null) SpendingHeaderPill(s, viewModel, onBudget = { actions.navigate(BudgetKey) })
            }
        }
        if (s == null) return@TabContent

        if (pendingCount > 0) {
            item(key = "pending-inbox") {
                PendingStrip(pendingCount) { actions.navigate(InboxKey) }
            }
        }
        if (toBePaidBack > 0) {
            item(key = "to-be-paid-back") {
                ToBePaidBackStrip(toBePaidBack) { actions.openRoot(BillsKey(BillsSub.Receivable.id)) }
            }
        }
        item {
            val income = s.flow == EntryType.Income
            HeroStatCard(
                label = stringResource(if (income) R.string.spending_income_total else R.string.spending_total),
                amountMinor = if (income) s.totalIncome else s.totalExpense,
                rows = listOf(
                    if (income) StatRow(stringResource(R.string.spending_expense), s.totalExpense)
                    else StatRow(stringResource(R.string.spending_income), s.totalIncome),
                    StatRow(stringResource(R.string.spending_net), s.totalIncome - s.totalExpense),
                ),
                onToggleHidden = actions.onToggleHideAmounts,
            )
        }

        if (!s.hasAnyInPeriod) {
            item {
                EmptyState(
                    icon = Icons.Outlined.ShoppingBag,
                    title = stringResource(R.string.spending_empty_title),
                    body = stringResource(R.string.spending_empty_body),
                    actionLabel = stringResource(R.string.spending_empty_action),
                    onAction = { actions.onAdd(AddAction.Transaction) },
                )
            }
            return@TabContent
        }

        item { FilterPill(s, viewModel) }

        if (s.groups.isEmpty()) {
            item { FormNote(stringResource(R.string.spending_filtered_empty), Modifier.padding(top = Spacing.md)) }
        }
        s.groups.forEach { group ->
            item(key = "h-${group.date ?: group.category}") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val label = when {
                        group.category != null -> categoryOf(group.category).label()
                        group.date == today -> stringResource(R.string.today)
                        group.date == today.minusDays(1) -> stringResource(R.string.yesterday)
                        else -> group.date!!.format(dayFormatter)
                    }
                    Text(label, style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.weight(1f))
                    MoneyText(group.total, style = WrathfulTheme.type.caption, color = colors.textSecondary)
                }
            }
            items(group.rows, key = { it.entry.id }) { row ->
                val category = categoryOf(row.category)
                val categoryLabel = category.label()
                TxnRow(
                    icon = category.iconVector,
                    tint = category.tint,
                    title = row.entry.description ?: categoryLabel,
                    subtitle = listOfNotNull(categoryLabel.takeIf { row.entry.description != null }, row.cardName).joinToString(" · ").ifEmpty { null },
                    amountMinor = row.amountMain,
                    isIncome = row.entry.type == EntryType.Income,
                    onClick = { actions.navigate(EntryFormKey(entryId = row.entry.id)) },
                )
            }
        }
    }
}

/** Transaksi dari notifikasi bank yang menunggu dicek; ketuk → kotak konfirmasi. */
@Composable
private fun PendingStrip(count: Int, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.accent.copy(alpha = 0.16f), Shapes.pill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.NotificationsActive, null, tint = colors.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.sm))
        Text(pluralStringResource(R.plurals.pending_strip, count, count), style = WrathfulTheme.type.caption, color = colors.textPrimary, modifier = Modifier.weight(1f))
    }
}

/** Piutang yang belum kembali, ditonjolkan di atas Belanja; ketuk → bagian Utang-piutang. */
@Composable
private fun ToBePaidBackStrip(amount: Long, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.positive.copy(alpha = 0.14f), Shapes.pill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.CallMade, null, tint = colors.positive, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.sm))
        Text(stringResource(R.string.to_be_paid_back), style = WrathfulTheme.type.caption, color = colors.textPrimary, modifier = Modifier.weight(1f))
        MoneyText(amount, style = WrathfulTheme.type.caption, color = colors.positive)
    }
}

/**
 * Header Belanja: satu pill berisi periode + jenis (dua baris, ▾ → menu), opsi daftar
 * (kelompokkan & urutkan), dan pintasan ke Budget & statistik.
 */
@Composable
private fun SpendingHeaderPill(s: SpendingState, viewModel: SpendingViewModel, onBudget: () -> Unit) {
    var periodMenu by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    val colors = WrathfulTheme.colors
    val locale = currentLocale()
    val monthFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMMM yyyy", locale) }
    val flowLabel = stringResource(if (s.flow == EntryType.Income) R.string.spending_view_income else R.string.spending_view_expense)
    val periodText = periodLabel(s.period, s.startDay)
    PillControl(Modifier.height(48.dp)) {
        PillSegment(onClick = { periodMenu = true }, contentDescription = stringResource(R.string.spending_period_menu)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(periodText, style = WrathfulTheme.type.micro, color = colors.textSecondary, maxLines = 1)
                    Text(flowLabel, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, maxLines = 1)
                }
                Icon(Icons.Filled.KeyboardArrowDown, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = periodMenu, onDismissRequest = { periodMenu = false }, shape = Shapes.card, containerColor = colors.surfaceAlt) {
                listOf(EntryType.Expense to R.string.spending_view_expense, EntryType.Income to R.string.spending_view_income).forEach { (type, label) ->
                    CheckItem(stringResource(label), s.flow == type) { periodMenu = false; viewModel.setFlow(type) }
                }
                HorizontalDivider(color = colors.hairline)
                (0 until 12).forEach { ago ->
                    CheckItem(s.currentMonth.minusMonths(ago.toLong()).format(monthFormatter), s.monthsAgo == ago) {
                        periodMenu = false; viewModel.goToOffset(ago)
                    }
                }
            }
        }
        PillDivider()
        PillSegment(onClick = { listMenu = true }, contentDescription = stringResource(R.string.spending_list_options)) {
            Icon(Icons.Outlined.Tune, stringResource(R.string.spending_list_options), tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            DropdownMenu(expanded = listMenu, onDismissRequest = { listMenu = false }, shape = Shapes.card, containerColor = colors.surfaceAlt) {
                MenuLabel(stringResource(R.string.spending_group_by))
                listOf(GroupBy.Date to R.string.group_date, GroupBy.Category to R.string.group_category).forEach { (g, label) ->
                    CheckItem(stringResource(label), s.groupBy == g) { listMenu = false; viewModel.setGroupBy(g) }
                }
                HorizontalDivider(color = colors.hairline)
                MenuLabel(stringResource(R.string.sort_title))
                listOf(
                    SortOrder.Newest to R.string.sort_newest,
                    SortOrder.Oldest to R.string.sort_oldest,
                    SortOrder.Largest to R.string.sort_largest,
                    SortOrder.Smallest to R.string.sort_smallest,
                ).forEach { (o, label) ->
                    CheckItem(stringResource(label), s.sort == o) { listMenu = false; viewModel.setSort(o) }
                }
            }
        }
        PillDivider()
        PillSegment(onClick = onBudget, contentDescription = stringResource(R.string.budget_and_stats)) {
            Icon(Icons.Outlined.PieChart, stringResource(R.string.budget_and_stats), tint = colors.accent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CheckItem(text: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = WrathfulTheme.type.rowTitle) },
        trailingIcon = if (checked) ({ Icon(Icons.Filled.Check, null, tint = WrathfulTheme.colors.textPrimary) }) else null,
        onClick = onClick,
    )
}

@Composable
private fun MenuLabel(text: String) {
    Text(
        text,
        style = WrathfulTheme.type.micro,
        color = WrathfulTheme.colors.textSecondary,
        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs),
    )
}

/** Statistik periode (ringkasan harian + donut kategori); tampil di tab Statistik layar Budget. */
@Composable
fun SpendingStatistics(s: SpendingState) {
    val colors = WrathfulTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
        StatsStrip(s)
        if (s.byCategory.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.surface, Shapes.card)
                    .padding(Spacing.cardPadding),
            ) {
                DonutWithLegend(
                    slices = s.byCategory.map { (key, v) -> categoryOf(key).let { c -> ChartSlice(c.label(), v, c.tint) } },
                    centerLabel = stringResource(R.string.spending_total_short),
                    centerValue = money(s.totalExpense),
                    formatValue = { money(it) },
                )
            }
        }
    }
}

/** Ritme sama di tiap kolom: label → angka → konteks (UI spec §4.2). */
@Composable
private fun StatsStrip(s: SpendingState) {
    val colors = WrathfulTheme.colors
    val st = s.stats
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .padding(vertical = Spacing.lg),
    ) {
        StatCell(
            label = stringResource(if (s.isCurrent) R.string.today else R.string.spending_total_short),
            value = { MoneyText(if (s.isCurrent) st.todayTotal else s.totalExpense, style = WrathfulTheme.type.rowValue) },
            context = pluralStringResource(R.plurals.txn_count, st.todayCount, st.todayCount).takeIf { s.isCurrent } ?: "",
            modifier = Modifier.weight(1f),
        )
        StatCell(
            label = stringResource(R.string.spending_daily_avg),
            value = { MoneyText(st.dailyAverage, style = WrathfulTheme.type.rowValue) },
            context = pluralStringResource(R.plurals.over_days, st.elapsedDays, st.elapsedDays),
            modifier = Modifier.weight(1f),
        )
        StatCell(
            label = stringResource(R.string.spending_vs_previous),
            value = {
                val pct = st.changePercent
                Text(
                    when {
                        pct == null -> "—"
                        pct > 0 -> "↑$pct%"
                        pct < 0 -> "↓${-pct}%"
                        else -> "0%"
                    },
                    style = WrathfulTheme.type.rowValue,
                    // Belanja naik = kurang baik; warna disertai panah, bukan satu-satunya penanda.
                    color = when {
                        pct == null || pct == 0 -> colors.textPrimary
                        pct > 0 -> colors.negative
                        else -> colors.positive
                    },
                )
            },
            context = pluralStringResource(R.plurals.same_days, st.elapsedDays, st.elapsedDays),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatCell(label: String, value: @Composable () -> Unit, context: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary, maxLines = 1)
        value()
        Text(context, style = WrathfulTheme.type.micro, color = WrathfulTheme.colors.textSecondary, maxLines = 1)
    }
}

/** Filter dikumpulkan dalam satu pill: kategori │ metode pembayaran. */
@Composable
private fun FilterPill(s: SpendingState, viewModel: SpendingViewModel) {
    var categoryMenu by remember { mutableStateOf(false) }
    var methodMenu by remember { mutableStateOf(false) }
    val colors = WrathfulTheme.colors
    val allCategories = stringResource(R.string.filter_all_categories)
    val allMethods = stringResource(R.string.filter_all_cards)
    val cash = stringResource(R.string.filter_cash)
    val categories = LocalCategories.current
    val categoryLabel = s.categoryFilter?.let { categoryOf(it).label() } ?: allCategories
    val methodLabel = when (val m = s.methodFilter) {
        null -> allMethods
        CASH -> cash
        else -> s.cards.firstOrNull { it.id == m }?.bankName ?: allMethods
    }

    PillControl {
        Icon(Icons.Outlined.FilterList, null, tint = colors.textSecondary, modifier = Modifier.padding(start = Spacing.sm))
        PillSegment(onClick = { categoryMenu = true }, contentDescription = categoryLabel) {
            Text(categoryLabel, style = WrathfulTheme.type.micro, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                DropdownMenuItem(text = { Text(allCategories) }, onClick = { categoryMenu = false; viewModel.setCategoryFilter(null) })
                categories.all.filter { !it.hidden || it.key == s.categoryFilter }.forEach { c ->
                    DropdownMenuItem(
                        text = { Text(c.label()) },
                        leadingIcon = { Icon(c.iconVector, null, tint = c.tint, modifier = Modifier.padding(0.dp)) },
                        onClick = { categoryMenu = false; viewModel.setCategoryFilter(c.key) },
                    )
                }
            }
        }
        PillDivider()
        PillSegment(onClick = { methodMenu = true }, contentDescription = methodLabel) {
            Text(methodLabel, style = WrathfulTheme.type.micro, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            DropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
                DropdownMenuItem(text = { Text(allMethods) }, onClick = { methodMenu = false; viewModel.setMethodFilter(null) })
                DropdownMenuItem(text = { Text(cash) }, onClick = { methodMenu = false; viewModel.setMethodFilter(CASH) })
                s.cards.forEach { card ->
                    DropdownMenuItem(
                        text = { Text(listOfNotNull(card.bankName, card.last4?.let { "•••• $it" }).joinToString(" ")) },
                        onClick = { methodMenu = false; viewModel.setMethodFilter(card.id) },
                    )
                }
            }
        }
    }
}
