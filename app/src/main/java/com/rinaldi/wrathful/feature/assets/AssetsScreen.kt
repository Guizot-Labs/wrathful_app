package com.rinaldi.wrathful.feature.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.IconTile
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.PageTitle
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.AssetCategory
import com.rinaldi.wrathful.core.ui.visual
import com.rinaldi.wrathful.data.db.entity.AssetEntity
import com.rinaldi.wrathful.data.repository.AssetRepository
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.data.repository.NetWorthRepository
import com.rinaldi.wrathful.core.designsystem.component.AllocationBar
import com.rinaldi.wrathful.core.designsystem.component.ChartSlice
import com.rinaldi.wrathful.core.designsystem.component.TrendLine
import com.rinaldi.wrathful.core.money.SignDisplay
import java.time.Clock
import java.time.LocalDate
import com.rinaldi.wrathful.ui.AddAction
import com.rinaldi.wrathful.ui.AssetFormKey
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class AssetGroup(val category: AssetCategory, val total: Long, val assets: List<AssetEntity>)

data class AssetsState(
    val netWorth: Long,
    val totalAssets: Long,
    val cardUsed: Long,
    val receivables: Long,
    val borrowings: Long,
    val loans: Long,
    val groups: List<AssetGroup>,
    val hasCards: Boolean,
    /** Riwayat 90 hari terakhir + nilai hari ini sebagai titik terakhir. */
    val trend: List<Long>,
    /** Perubahan dibanding titik pertama di [trend]. */
    val trendChange: Long,
)

private const val TREND_DAYS = 90L

@HiltViewModel
class AssetsViewModel @Inject constructor(
    assets: AssetRepository,
    cards: CardRepository,
    netWorth: NetWorthRepository,
    clock: Clock,
) : ViewModel() {
    val state: StateFlow<AssetsState?> = combine(assets.assets, cards.wallet, netWorth.breakdown, netWorth.snapshots) { list, wallet, breakdown, snapshots ->
        val total = list.sumOf { it.value }
        val now = breakdown.total
        val today = LocalDate.now(clock)
        val history = snapshots.filter { it.takenOn >= today.minusDays(TREND_DAYS) && it.takenOn < today }.map { it.value }
        val trend = history + now
        AssetsState(
            netWorth = now,
            trend = trend,
            trendChange = now - trend.first(),
            totalAssets = total,
            cardUsed = wallet.totalUsed,
            receivables = breakdown.receivables,
            borrowings = breakdown.borrowings,
            loans = breakdown.loans,
            groups = list.groupBy { it.category }
                .map { (cat, items) -> AssetGroup(cat, items.sumOf { it.value }, items) }
                .sortedByDescending { it.total },
            hasCards = wallet.hasLimitCards,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * Sub-halaman Aset: [netWorth] = false → daftar aset per kategori; true → kekayaan bersih
 * (aset + piutang − kewajiban) beserta tren bulanannya.
 */
@Composable
fun AssetsScreen(
    innerPadding: PaddingValues,
    actions: ShellActions,
    netWorth: Boolean = false,
    header: @Composable () -> Unit = { PageTitle(stringResource(R.string.assets_title)) },
    viewModel: AssetsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val s = state
    val colors = WrathfulTheme.colors

    TabContent(innerPadding) {
        item { header() }
        if (s == null) return@TabContent

        if (netWorth) {
            item {
                HeroStatCard(
                    label = stringResource(R.string.assets_net_worth),
                    amountMinor = s.netWorth,
                    rows = buildList {
                        add(StatRow(stringResource(R.string.assets_total), s.totalAssets))
                        if (s.receivables != 0L) add(StatRow(stringResource(R.string.nw_receivables), s.receivables))
                        if (s.hasCards) add(StatRow(stringResource(R.string.assets_card_used), -s.cardUsed))
                        if (s.loans != 0L) add(StatRow(stringResource(R.string.nw_loans), -s.loans))
                        if (s.borrowings != 0L) add(StatRow(stringResource(R.string.nw_borrowings), -s.borrowings))
                    },
                    onToggleHidden = actions.onToggleHideAmounts,
                )
            }
            if (s.trend.size >= 2) {
                item { TrendCard(s) }
            } else {
                item {
                    Text(stringResource(R.string.nw_trend_soon), style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.padding(horizontal = Spacing.xs))
                }
            }
            return@TabContent
        }

        if (s.groups.isNotEmpty()) item {
            HeroStatCard(
                label = stringResource(R.string.assets_total),
                amountMinor = s.totalAssets,
                badge = s.groups.sumOf { it.assets.size }.let { n -> { StatusPill(pluralStringResource(R.plurals.assets_count, n, n)) } },
                onToggleHidden = actions.onToggleHideAmounts,
            )
        }
        if (s.groups.isNotEmpty()) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.surface, Shapes.card)
                        .padding(Spacing.cardPadding),
                ) {
                    Text(stringResource(R.string.assets_allocation), style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.padding(bottom = Spacing.sm))
                    AllocationBar(s.groups.map { ChartSlice(stringResource(it.category.visual.label), it.total, it.category.visual.color) })
                }
            }
        }
        if (s.groups.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Savings,
                    title = stringResource(R.string.assets_empty_title),
                    body = stringResource(R.string.assets_empty_body),
                    actionLabel = stringResource(R.string.assets_empty_action),
                    onAction = { actions.onAdd(AddAction.Asset) },
                )
            }
            return@TabContent
        }
        s.groups.forEach { group ->
            item(key = "g-${group.category.key}") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    SectionHeader(stringResource(group.category.visual.label), Modifier.weight(1f))
                    MoneyText(group.total, style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.padding(bottom = Spacing.md))
                }
            }
            items(group.assets, key = { it.id }) { asset -> AssetRow(asset) { actions.navigate(AssetFormKey(asset.id)) } }
        }
    }
}

@Composable
private fun TrendCard(s: AssetsState) {
    val colors = WrathfulTheme.colors
    val description = stringResource(R.string.assets_trend_desc, s.trend.size)
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .padding(Spacing.cardPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.assets_trend), style = WrathfulTheme.type.caption, color = colors.textSecondary, modifier = Modifier.weight(1f))
            MoneyText(
                s.trendChange,
                style = WrathfulTheme.type.caption,
                sign = SignDisplay.Always,
                color = when {
                    s.trendChange > 0 -> colors.positive
                    s.trendChange < 0 -> colors.negative
                    else -> colors.textSecondary
                },
            )
        }
        Spacer(Modifier.width(Spacing.sm))
        TrendLine(s.trend, Modifier.padding(top = Spacing.sm), description)
    }
}

@Composable
private fun AssetRow(asset: AssetEntity, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    val visual = asset.category.visual
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.rowHeight)
            .background(colors.surface, Shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(visual.icon, visual.color)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(asset.name, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (asset.notes != null) {
                Text(asset.notes, style = WrathfulTheme.type.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        MoneyText(asset.value, color = if (asset.value < 0) colors.negative else colors.textPrimary)
    }
}

