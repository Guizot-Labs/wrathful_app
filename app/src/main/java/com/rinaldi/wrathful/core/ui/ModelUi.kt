package com.rinaldi.wrathful.core.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalGroceryStore
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.LocalAmountsHidden
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.component.currentNumberStyle
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.model.AssetCategory
import com.rinaldi.wrathful.core.model.BillFrequency
import com.rinaldi.wrathful.core.model.CardTheme
import com.rinaldi.wrathful.core.model.CardTxnType
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.money.MoneyFormatter
import com.rinaldi.wrathful.core.money.SignDisplay
import com.rinaldi.wrathful.domain.Period
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

data class Visual(@StringRes val label: Int, val icon: ImageVector, val color: Color)

val Category.visual: Visual
    get() = when (this) {
        Category.Food -> Visual(R.string.cat_food, Icons.Outlined.Restaurant, CategoryPalette.orange)
        Category.Groceries -> Visual(R.string.cat_groceries, Icons.Outlined.LocalGroceryStore, CategoryPalette.green)
        Category.Transport -> Visual(R.string.cat_transport, Icons.Outlined.Train, CategoryPalette.blue)
        Category.Shopping -> Visual(R.string.cat_shopping, Icons.Outlined.ShoppingBag, CategoryPalette.rose)
        Category.Utilities -> Visual(R.string.cat_utilities, Icons.Outlined.Bolt, CategoryPalette.amber)
        Category.Subscriptions -> Visual(R.string.cat_subscriptions, Icons.Outlined.Subscriptions, CategoryPalette.purple)
        Category.Entertainment -> Visual(R.string.cat_entertainment, Icons.Outlined.Movie, CategoryPalette.rose)
        Category.Health -> Visual(R.string.cat_health, Icons.Outlined.LocalHospital, CategoryPalette.teal)
        Category.Education -> Visual(R.string.cat_education, Icons.Outlined.School, CategoryPalette.blue)
        Category.Travel -> Visual(R.string.cat_travel, Icons.Outlined.Flight, CategoryPalette.teal)
        Category.Family -> Visual(R.string.cat_family, Icons.Outlined.FamilyRestroom, CategoryPalette.amber)
        Category.Housing -> Visual(R.string.cat_housing, Icons.Outlined.Home, CategoryPalette.slate)
        Category.OtherExpense -> Visual(R.string.cat_other_expense, Icons.Outlined.MoreHoriz, CategoryPalette.slate)
        Category.Salary -> Visual(R.string.cat_salary, Icons.Outlined.WorkOutline, CategoryPalette.green)
        Category.Bonus -> Visual(R.string.cat_bonus, Icons.Outlined.Star, CategoryPalette.green)
        Category.Investment -> Visual(R.string.cat_investment_income, Icons.AutoMirrored.Outlined.TrendingUp, CategoryPalette.teal)
        Category.Gift -> Visual(R.string.cat_gift, Icons.Outlined.CardGiftcard, CategoryPalette.rose)
        Category.OtherIncome -> Visual(R.string.cat_other_income, Icons.Outlined.Payments, CategoryPalette.green)
    }

val AssetCategory.visual: Visual
    get() = when (this) {
        AssetCategory.Cash -> Visual(R.string.asset_cash, Icons.Outlined.Wallet, CategoryPalette.green)
        AssetCategory.Savings -> Visual(R.string.asset_savings, Icons.Outlined.Savings, CategoryPalette.blue)
        AssetCategory.Deposit -> Visual(R.string.asset_deposit, Icons.Outlined.Lock, CategoryPalette.purple)
        AssetCategory.Stocks -> Visual(R.string.asset_stocks, Icons.AutoMirrored.Outlined.TrendingUp, CategoryPalette.teal)
        AssetCategory.MutualFunds -> Visual(R.string.asset_mutual_funds, Icons.Outlined.PieChart, CategoryPalette.teal)
        AssetCategory.Bonds -> Visual(R.string.asset_bonds, Icons.Outlined.AccountBalance, CategoryPalette.slate)
        AssetCategory.Crypto -> Visual(R.string.asset_crypto, Icons.Outlined.CurrencyBitcoin, CategoryPalette.orange)
        AssetCategory.Gold -> Visual(R.string.asset_gold, Icons.Outlined.Diamond, CategoryPalette.amber)
        AssetCategory.Property -> Visual(R.string.asset_property, Icons.Outlined.Home, CategoryPalette.rose)
        AssetCategory.Vehicle -> Visual(R.string.asset_vehicle, Icons.Outlined.DirectionsCar, CategoryPalette.blue)
        AssetCategory.Other -> Visual(R.string.asset_other, Icons.Outlined.MoreHoriz, CategoryPalette.slate)
    }

@get:StringRes val CardType.label: Int
    get() = when (this) {
        CardType.Credit -> R.string.card_type_credit
        CardType.Debit -> R.string.card_type_debit
        CardType.PayLater -> R.string.card_type_paylater
    }

@get:StringRes val CardTxnType.label: Int
    get() = when (this) {
        CardTxnType.Purchase -> R.string.card_txn_purchase
        CardTxnType.Payment -> R.string.card_txn_payment
        CardTxnType.Refund -> R.string.card_txn_refund
        CardTxnType.Fee -> R.string.card_txn_fee
        CardTxnType.Interest -> R.string.card_txn_interest
    }

@get:StringRes val EntryType.label: Int
    get() = if (this == EntryType.Expense) R.string.entry_type_expense else R.string.entry_type_income

@get:StringRes val BillFrequency.label: Int
    get() = when (this) {
        BillFrequency.Monthly -> R.string.freq_monthly
        BillFrequency.Weekly -> R.string.freq_weekly
        BillFrequency.Yearly -> R.string.freq_yearly
    }

/** Gradien kartu generatif: [start] di kiri atas, [end] di kanan bawah. */
data class CardGradient(val start: Color, val end: Color, @StringRes val label: Int)

val CardTheme.gradient: CardGradient
    get() = when (this) {
        CardTheme.Midnight -> CardGradient(Color(0xFF26324D), Color(0xFF0B1020), R.string.theme_midnight)
        CardTheme.Ocean -> CardGradient(Color(0xFF2C6FB5), Color(0xFF0E2D52), R.string.theme_ocean)
        CardTheme.Forest -> CardGradient(Color(0xFF2F7A5C), Color(0xFF0F2C22), R.string.theme_forest)
        CardTheme.Sunset -> CardGradient(Color(0xFFD0703C), Color(0xFF5A1E1A), R.string.theme_sunset)
        CardTheme.Rose -> CardGradient(Color(0xFFC75A7F), Color(0xFF4A1830), R.string.theme_rose)
        CardTheme.Plum -> CardGradient(Color(0xFF7A5BC4), Color(0xFF241542), R.string.theme_plum)
        CardTheme.Graphite -> CardGradient(Color(0xFF5A5A60), Color(0xFF161618), R.string.theme_graphite)
        CardTheme.Gold -> CardGradient(Color(0xFFB8913F), Color(0xFF3D2C0E), R.string.theme_gold)
    }

@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()

@Composable
fun weekdayName(day: Int): String = DayOfWeek.of(day.coerceIn(1, 7)).getDisplayName(TextStyle.FULL, currentLocale())

@Composable
fun monthName(month: Int): String = Month.of(month.coerceIn(1, 12)).getDisplayName(TextStyle.FULL_STANDALONE, currentLocale())

/** Label periode: "Des 2026" untuk siklus kalender, "25 Nov – 24 Des" untuk siklus gajian. */
@Composable
fun periodLabel(period: Period, startDay: Int): String {
    val locale = currentLocale()
    return if (startDay == 1) {
        period.start.format(DateTimeFormatter.ofPattern("MMM yyyy", locale))
    } else {
        val f = DateTimeFormatter.ofPattern("d MMM", locale)
        "${period.start.format(f)} – ${period.endInclusive.format(f)}"
    }
}

/** Tanggal pendek sesuai bahasa ("15 Jan 2027"). */
@Composable
fun formatDate(date: java.time.LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(currentLocale()))

/** Bulan + tahun ("Jan 2027"). */
@Composable
fun formatMonth(month: java.time.YearMonth): String = month.format(DateTimeFormatter.ofPattern("MMM yyyy", currentLocale()))

/** Nominal sebagai String (untuk disisipkan ke kalimat), mengikuti mode sembunyi. */
@Composable
fun money(amountMinor: Long, currency: Currency = LocalMainCurrency.current, sign: SignDisplay = SignDisplay.Auto): String =
    if (LocalAmountsHidden.current) "${currency.symbol} ${MoneyFormatter.HIDDEN}"
    else MoneyFormatter.format(amountMinor, currency, currentNumberStyle(), sign)
