package com.rinaldi.wrathful.feature.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.CompareLines
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.InsightTile
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.PageTitle
import com.rinaldi.wrathful.core.designsystem.component.PairBars
import com.rinaldi.wrathful.core.designsystem.component.PillControl
import com.rinaldi.wrathful.core.designsystem.component.PillDivider
import com.rinaldi.wrathful.core.designsystem.component.PillSegment
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.Sparkline
import com.rinaldi.wrathful.core.designsystem.component.ThinProgress
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.money.SignDisplay
import com.rinaldi.wrathful.core.ui.formatDate
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.core.ui.periodLabel
import com.rinaldi.wrathful.core.ui.categoryOf
import com.rinaldi.wrathful.core.ui.iconVector
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.tint
import com.rinaldi.wrathful.domain.OverviewMath
import com.rinaldi.wrathful.ui.AccountKey
import com.rinaldi.wrathful.ui.AssetsKey
import com.rinaldi.wrathful.ui.AssetsSub
import com.rinaldi.wrathful.ui.BillsKey
import com.rinaldi.wrathful.ui.BillsSub
import com.rinaldi.wrathful.ui.BudgetKey
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.SpendingKey
import com.rinaldi.wrathful.ui.TabContent
import com.rinaldi.wrathful.ui.WalletKey
import com.rinaldi.wrathful.ui.WalletSub
import java.time.temporal.ChronoUnit

@Composable
fun OverviewScreen(innerPadding: PaddingValues, actions: ShellActions, viewModel: OverviewViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var customizing by rememberSaveable { mutableStateOf(false) }
    val s = state
    val colors = WrathfulTheme.colors

    TabContent(innerPadding) {
        item {
            PageTitle(stringResource(R.string.overview_title)) {
                PillControl {
                    if (s != null) {
                        Text(
                            periodLabel(s.data.period, s.data.startDay),
                            style = WrathfulTheme.type.micro,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = Spacing.sm),
                        )
                        PillDivider()
                    }
                    PillSegment(onClick = { customizing = true }, contentDescription = stringResource(R.string.ov_customize)) {
                        Icon(Icons.Outlined.Tune, stringResource(R.string.ov_customize), tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                    }
                    PillDivider()
                    PillSegment(onClick = { actions.navigate(AccountKey) }, contentDescription = stringResource(R.string.settings_title)) {
                        Icon(Icons.Outlined.Settings, stringResource(R.string.settings_title), tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        if (s == null) return@TabContent
        val d = s.data

        item(key = "hero") { OverviewHero(d, onClick = { actions.openRoot(SpendingKey) }) }

        val visible = s.tiles.filter { it.second }.map { it.first }
        if (visible.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Dashboard,
                    title = stringResource(R.string.ov_all_hidden_title),
                    body = stringResource(R.string.ov_all_hidden_body),
                    actionLabel = stringResource(R.string.ov_customize),
                    onAction = { customizing = true },
                )
            }
        }
        TileGroup.entries.forEach { group ->
            val tiles = visible.filter { it.group == group }
            if (tiles.isEmpty()) return@forEach
            item(key = "group-${group.name}") { SectionHeader(stringResource(group.label)) }
            OverviewMath.rows(tiles) { it.half }.forEach { row ->
                item(key = row.joinToString("+") { it.key }) {
                    // Tinggi sebaris disamakan (tile setengah berpasangan tampil rata).
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.rowGap),
                    ) {
                        row.forEach { tile ->
                            TileContent(tile, d, actions, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }
    }

    if (customizing && s != null) {
        CustomizeOverviewSheet(
            tiles = s.tiles,
            onChange = viewModel::saveTiles,
            onDismiss = { customizing = false },
        )
    }
}

@Composable
private fun OverviewHero(d: OverviewData, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    InsightTile(
        title = stringResource(R.string.ov_spent),
        icon = Icons.Outlined.Dashboard,
        tint = colors.accent,
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        minHeight = 0.dp,
    ) {
        MoneyText(d.expense, style = WrathfulTheme.type.hero, color = colors.textPrimary)
        Text(
            stringResource(R.string.ov_in_out, money(d.income), money(d.expense)),
            style = WrathfulTheme.type.caption,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun TileContent(tile: OverviewTile, d: OverviewData, actions: ShellActions, modifier: Modifier) {
    val colors = WrathfulTheme.colors
    val type = WrathfulTheme.type
    val target: NavKey? = when (tile) {
        OverviewTile.Trend, OverviewTile.TopCategory, OverviewTile.MoneyFlow, OverviewTile.SavingsRate -> SpendingKey
        OverviewTile.Budget, OverviewTile.Forecast -> BudgetKey
        OverviewTile.Upcoming, OverviewTile.Subscriptions -> BillsKey()
        OverviewTile.CardBills -> WalletKey(WalletSub.Credit.id)
        OverviewTile.NetWorth -> AssetsKey(AssetsSub.NetWorth.id)
        OverviewTile.Goals -> AssetsKey(AssetsSub.Goals.id)
        OverviewTile.Receivables -> BillsKey(BillsSub.Receivable.id)
        OverviewTile.DebtPayoff -> BillsKey(if (d.borrowings > 0) BillsSub.Borrowing.id else BillsSub.Installment.id)
    }
    // Budget adalah layar detail (di atas Belanja); sisanya bagian utama.
    val onClick: () -> Unit = { target?.let { if (it == BudgetKey) actions.navigate(it) else actions.openRoot(it) } }

    InsightTile(stringResource(tile.title), tile.icon, tile.tint, modifier, onClick = onClick) {
        when (tile) {
            OverviewTile.Trend -> {
                val diff = d.expense - d.previousSameDay
                MoneyText(d.expense, style = type.sectionHeader, color = colors.textPrimary)
                Text(
                    if (d.previousSameDay == 0L) stringResource(R.string.ov_trend_no_previous)
                    else stringResource(if (diff > 0) R.string.ov_trend_more else R.string.ov_trend_less, money(kotlin.math.abs(diff))),
                    style = type.caption,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(Spacing.xs))
                CompareLines(
                    d.trendCurrent,
                    d.trendPrevious,
                    days = maxOf(d.period.lengthDays, d.trendPrevious.size),
                    color = tile.tint,
                    description = stringResource(R.string.ov_trend_desc),
                )
            }
            OverviewTile.TopCategory -> {
                val top = d.topCategory
                if (top == null) {
                    Muted(stringResource(R.string.ov_no_spending))
                } else {
                    val category = categoryOf(top.first)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(category.iconVector, null, tint = category.tint, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(category.label(), style = type.rowTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    MoneyText(top.second, style = type.rowValue, color = colors.textPrimary)
                    val pct = if (d.expense > 0) (top.second * 100 / d.expense).toInt() else 0
                    Muted(stringResource(R.string.ov_share_of_spending, pct))
                }
            }
            OverviewTile.Budget -> {
                val b = d.budget
                if (!b.hasBudgets) {
                    Muted(stringResource(R.string.ov_budget_none))
                } else {
                    val left = b.remaining
                    MoneyText(left, style = type.rowValue, color = if (left < 0) colors.negative else colors.textPrimary)
                    Muted(stringResource(if (left < 0) R.string.ov_budget_over else R.string.ov_budget_left))
                    Spacer(Modifier.height(Spacing.xs))
                    ThinProgress(
                        if (b.totalBudget > 0) b.totalSpent.toFloat() / b.totalBudget else 0f,
                        if (left < 0) colors.negative else tile.tint,
                    )
                    Muted(stringResource(R.string.ov_of_amount, money(b.totalBudget)))
                }
            }
            OverviewTile.MoneyFlow -> {
                MoneyText(d.income - d.expense, style = type.rowValue, sign = SignDisplay.Always, color = if (d.income >= d.expense) colors.positive else colors.negative)
                Muted(stringResource(R.string.ov_net_flow))
                Spacer(Modifier.height(Spacing.xs))
                PairBars(d.income, d.expense, colors.positive, colors.negative)
                Muted(stringResource(R.string.ov_in_out_short, money(d.income), money(d.expense)))
            }
            OverviewTile.SavingsRate -> {
                val rate = d.savingsRate
                if (rate == null) {
                    Muted(stringResource(R.string.ov_savings_none))
                } else {
                    Text("$rate%", style = type.sectionHeader, color = if (rate >= 0) colors.positive else colors.negative)
                    Muted(stringResource(R.string.ov_savings_desc))
                    Spacer(Modifier.height(Spacing.xs))
                    ThinProgress(rate.coerceIn(0, 100) / 100f, tile.tint)
                }
            }
            OverviewTile.Forecast -> {
                MoneyText(d.forecast, style = type.sectionHeader, color = colors.textPrimary)
                Muted(stringResource(R.string.ov_forecast_desc, formatDate(d.period.endInclusive)))
                if (d.budget.hasBudgets) {
                    val delta = d.forecast - d.budget.totalBudget
                    Text(
                        stringResource(if (delta > 0) R.string.ov_forecast_over else R.string.ov_forecast_under, money(kotlin.math.abs(delta))),
                        style = type.caption,
                        color = if (delta > 0) colors.negative else colors.positive,
                    )
                }
                Spacer(Modifier.height(Spacing.xs))
                ThinProgress(d.elapsedDays.toFloat() / d.period.lengthDays.coerceAtLeast(1), tile.tint)
                Muted(pluralStringResource(R.plurals.ov_days_elapsed, d.elapsedDays, d.elapsedDays, d.period.lengthDays))
            }
            OverviewTile.Upcoming -> {
                if (d.upcoming.isEmpty()) {
                    Muted(stringResource(R.string.ov_upcoming_none))
                } else {
                    MoneyText(d.upcomingTotal, style = type.rowValue, color = colors.textPrimary)
                    Muted(pluralStringResource(R.plurals.ov_upcoming_count, d.upcoming.size, d.upcoming.size))
                    Spacer(Modifier.height(Spacing.xs))
                    d.upcoming.take(3).forEach { item -> UpcomingLine(item, d) }
                    if (d.upcoming.size > 3) Muted(stringResource(R.string.ov_more, d.upcoming.size - 3))
                }
            }
            OverviewTile.CardBills -> {
                if (d.creditCards == 0) {
                    Muted(stringResource(R.string.ov_card_none))
                } else {
                    MoneyText(d.creditUsed, style = type.rowValue, color = colors.textPrimary)
                    Muted(stringResource(R.string.ov_card_used_of, money(d.creditLimit)))
                    Spacer(Modifier.height(Spacing.xs))
                    ThinProgress(if (d.creditLimit > 0) d.creditUsed.toFloat() / d.creditLimit else 0f, tile.tint)
                }
            }
            OverviewTile.Subscriptions -> {
                if (d.subscriptionsCount == 0) {
                    Muted(stringResource(R.string.ov_subs_none))
                } else {
                    MoneyText(d.subscriptionsMonthly, style = type.rowValue, color = colors.textPrimary)
                    Muted(pluralStringResource(R.plurals.ov_subs_count, d.subscriptionsCount, d.subscriptionsCount))
                }
            }
            OverviewTile.NetWorth -> {
                MoneyText(d.netWorth, style = type.sectionHeader, color = if (d.netWorth < 0) colors.negative else colors.textPrimary)
                if (d.netWorthSeries.size >= 2) {
                    val change = d.netWorthSeries.last() - d.netWorthSeries.first()
                    MoneyText(change, style = type.caption, sign = SignDisplay.Always, color = if (change >= 0) colors.positive else colors.negative)
                    Spacer(Modifier.height(Spacing.xs))
                    Sparkline(d.netWorthSeries, tile.tint, stringResource(R.string.assets_trend_desc, d.netWorthSeries.size))
                } else {
                    Muted(stringResource(R.string.nw_trend_soon))
                }
            }
            OverviewTile.Goals -> {
                if (d.goalsCount == 0) {
                    Muted(stringResource(R.string.ov_goals_none))
                } else {
                    MoneyText(d.goalsSaved, style = type.rowValue, color = colors.textPrimary)
                    Muted(stringResource(R.string.ov_of_amount, money(d.goalsTarget)))
                    Spacer(Modifier.height(Spacing.xs))
                    ThinProgress(if (d.goalsTarget > 0) d.goalsSaved.toFloat() / d.goalsTarget else 0f, tile.tint)
                    Muted(stringResource(R.string.ov_goals_reached, d.goalsReached, d.goalsCount))
                }
            }
            OverviewTile.Receivables -> {
                if (d.receivables == 0L) {
                    Muted(stringResource(R.string.ov_receivables_none))
                } else {
                    MoneyText(d.receivables, style = type.rowValue, color = colors.positive)
                    Muted(pluralStringResource(R.plurals.debts_open, d.receivablesOpen, d.receivablesOpen))
                }
            }
            OverviewTile.DebtPayoff -> {
                if (d.liabilities == 0L) {
                    Muted(stringResource(R.string.ov_debt_none))
                } else {
                    MoneyText(d.liabilities, style = type.sectionHeader, color = colors.textPrimary)
                    Muted(stringResource(R.string.ov_debt_total))
                    Spacer(Modifier.height(Spacing.xs))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (d.creditUsed > 0) AmountLine(stringResource(R.string.assets_card_used), d.creditUsed)
                        if (d.loansRemaining > 0) AmountLine(stringResource(R.string.nw_loans), d.loansRemaining)
                        if (d.borrowings > 0) AmountLine(stringResource(R.string.nw_borrowings), d.borrowings)
                    }
                }
            }
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary)
}

@Composable
private fun AmountLine(label: String, amount: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary, modifier = Modifier.weight(1f))
        MoneyText(amount, style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textPrimary)
    }
}

@Composable
private fun UpcomingLine(item: UpcomingItem, d: OverviewData) {
    val days = ChronoUnit.DAYS.between(d.today, item.date).toInt()
    val whenText = when (days) {
        0 -> stringResource(R.string.due_today)
        1 -> stringResource(R.string.due_tomorrow)
        else -> pluralStringResource(R.plurals.due_in_days, days, days)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(item.name, style = WrathfulTheme.type.rowTitle, color = WrathfulTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(whenText, style = WrathfulTheme.type.micro, color = if (days <= 1) WrathfulTheme.colors.warning else WrathfulTheme.colors.textSecondary)
        }
        MoneyText(item.amount, style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textPrimary)
    }
}
