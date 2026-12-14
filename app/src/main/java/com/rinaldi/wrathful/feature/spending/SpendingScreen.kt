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
import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.SignDisplay
import com.rinaldi.wrathful.core.ui.currentLocale
import com.rinaldi.wrathful.core.ui.visual
import com.rinaldi.wrathful.ui.AddAction
import com.rinaldi.wrathful.ui.EntryFormKey
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
import com.rinaldi.wrathful.ui.TopLevelDestination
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
                if (s != null) {
                    MonthSwitcher(periodLabel(s.period, s.startDay), viewModel::previousMonth, viewModel::nextMonth, canGoNext = s.canGoNext)
                }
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
                ToBePaidBackStrip(toBePaidBack) { actions.openSection(TopLevelDestination.Debts) }
            }
        }
        item {
            HeroStatCard(
                label = stringResource(R.string.spending_total),
                amountMinor = s.totalExpense,
                rows = listOf(
                    StatRow(stringResource(R.string.spending_income), s.totalIncome),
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

        item { StatsStrip(s) }
        if (s.byCategory.isNotEmpty()) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.surface, Shapes.card)
                        .padding(Spacing.cardPadding),
                ) {
                    DonutWithLegend(
                        slices = s.byCategory.map { (c, v) -> ChartSlice(stringResource(c.visual.label), v, c.visual.color) },
                        centerLabel = stringResource(R.string.spending_total_short),
                        centerValue = money(s.totalExpense),
                        formatValue = { money(it) },
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                FilterPill(s, viewModel)
                PillControl {
                    PillSegment(onClick = { actions.openSection(TopLevelDestination.Budget) }, contentDescription = stringResource(R.string.budget_title)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.DonutLarge, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.budget_title), style = WrathfulTheme.type.micro, color = colors.textPrimary)
                        }
                    }
                }
            }
        }

        if (s.days.isEmpty()) {
            item { FormNote(stringResource(R.string.spending_filtered_empty), Modifier.padding(top = Spacing.md)) }
        }
        s.days.forEach { day ->
            item(key = "h-${day.date}") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val label = when (day.date) {
                        today -> stringResource(R.string.today)
                        today.minusDays(1) -> stringResource(R.string.yesterday)
                        else -> day.date.format(dayFormatter)
                    }
                    Text(label, style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.weight(1f))
                    MoneyText(day.net, style = WrathfulTheme.type.caption, color = colors.textSecondary, sign = SignDisplay.Always)
                }
            }
            items(day.rows, key = { it.entry.id }) { row ->
                val visual = row.category.visual
                val categoryLabel = stringResource(visual.label)
                TxnRow(
                    icon = visual.icon,
                    tint = visual.color,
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
    val categoryLabel = s.categoryFilter?.let { stringResource(Category.of(it).visual.label) } ?: allCategories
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
                Category.entries.forEach { c ->
                    DropdownMenuItem(
                        text = { Text(stringResource(c.visual.label)) },
                        leadingIcon = { Icon(c.visual.icon, null, tint = c.visual.color, modifier = Modifier.padding(0.dp)) },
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
