package com.rinaldi.wrathful.feature.overview

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.domain.OverviewMath

enum class TileGroup(@StringRes val label: Int) {
    ThisMonth(R.string.ov_group_month),
    ComingUp(R.string.ov_group_upcoming),
    YourMoney(R.string.ov_group_money),
}

/**
 * Tile Ringkasan. [key] disimpan di preferensi (urutan & visibilitas) — jangan diubah.
 * [half] = setengah lebar (dua per baris).
 */
enum class OverviewTile(
    val key: String,
    val half: Boolean,
    val group: TileGroup,
    @StringRes val title: Int,
    val icon: ImageVector,
    val tint: Color,
) {
    Trend("trend", false, TileGroup.ThisMonth, R.string.ov_trend, Icons.AutoMirrored.Outlined.ShowChart, CategoryPalette.blue),
    TopCategory("top_category", true, TileGroup.ThisMonth, R.string.ov_top_category, Icons.Outlined.Category, CategoryPalette.orange),
    Budget("budget", true, TileGroup.ThisMonth, R.string.ov_budget, Icons.Outlined.DonutLarge, CategoryPalette.purple),
    MoneyFlow("money_flow", true, TileGroup.ThisMonth, R.string.ov_money_flow, Icons.Outlined.SwapVert, CategoryPalette.teal),
    SavingsRate("savings_rate", true, TileGroup.ThisMonth, R.string.ov_savings_rate, Icons.Outlined.Savings, CategoryPalette.green),
    Forecast("forecast", false, TileGroup.ThisMonth, R.string.ov_forecast, Icons.Outlined.QueryStats, CategoryPalette.amber),
    Upcoming("upcoming", false, TileGroup.ComingUp, R.string.ov_upcoming, Icons.Outlined.Event, CategoryPalette.rose),
    CardBills("card_bills", true, TileGroup.ComingUp, R.string.ov_card_bills, Icons.Outlined.CreditCard, CategoryPalette.blue),
    Subscriptions("subscriptions", true, TileGroup.ComingUp, R.string.ov_subscriptions, Icons.Outlined.Subscriptions, CategoryPalette.purple),
    NetWorth("net_worth", false, TileGroup.YourMoney, R.string.ov_net_worth, Icons.Outlined.AccountBalance, CategoryPalette.green),
    Goals("goals", true, TileGroup.YourMoney, R.string.ov_goals, Icons.Outlined.Flag, CategoryPalette.teal),
    Receivables("receivables", true, TileGroup.YourMoney, R.string.ov_receivables, Icons.AutoMirrored.Outlined.CallMade, CategoryPalette.green),
    DebtPayoff("debt_payoff", false, TileGroup.YourMoney, R.string.ov_debt_payoff, Icons.AutoMirrored.Outlined.TrendingDown, CategoryPalette.slate);

    companion object {
        /** Urutan & visibilitas dari preferensi; tile baru otomatis tampil di akhir. */
        fun decode(stored: List<String>): List<Pair<OverviewTile, Boolean>> =
            OverviewMath.decodeTiles(stored, entries.map { it.key }).map { (key, visible) -> entries.first { it.key == key } to visible }
    }
}
