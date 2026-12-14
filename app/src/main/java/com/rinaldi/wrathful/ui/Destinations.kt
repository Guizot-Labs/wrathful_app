package com.rinaldi.wrathful.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.RealEstateAgent
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.RealEstateAgent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import com.rinaldi.wrathful.R
import kotlinx.serialization.Serializable

@Serializable data object WalletKey : NavKey
@Serializable data object SpendingKey : NavKey
@Serializable data object AssetsKey : NavKey
@Serializable data object BillsKey : NavKey
@Serializable data object AccountKey : NavKey

@Serializable data class CardDetailKey(val cardId: String) : NavKey
@Serializable data class CardFormKey(val cardId: String? = null) : NavKey
/** [pendingId]: form diisi dari transaksi tertunda (catat otomatis); tertunda selesai saat form disimpan. */
@Serializable data class EntryFormKey(val entryId: String? = null, val income: Boolean = false, val cardId: String? = null, val pendingId: String? = null) : NavKey
@Serializable data class BillFormKey(val billId: String? = null) : NavKey
@Serializable data class AssetFormKey(val assetId: String? = null) : NavKey
@Serializable data object BudgetKey : NavKey
@Serializable data object GoalsKey : NavKey
@Serializable data object LoansKey : NavKey
@Serializable data object DebtsKey : NavKey

@Serializable data class GoalDetailKey(val goalId: String) : NavKey
@Serializable data class GoalFormKey(val goalId: String? = null) : NavKey
@Serializable data class InstallmentFormKey(val installmentId: String? = null) : NavKey
@Serializable data class MortgageFormKey(val mortgageId: String? = null) : NavKey
@Serializable data class MortgageDetailKey(val mortgageId: String) : NavKey
/** [kind] = DebtKind.key ("receivable" / "borrowing"). */
@Serializable data class DebtDetailKey(val kind: String, val debtId: String) : NavKey
@Serializable data class DebtFormKey(val kind: String, val debtId: String? = null) : NavKey
@Serializable data object InboxKey : NavKey
@Serializable data object AutomationKey : NavKey
@Serializable data object ParserTestKey : NavKey

enum class TopLevelDestination(
    /** Disimpan di preferensi "tab pembuka" — jangan diubah. */
    val id: String,
    val key: NavKey,
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    // Urutan = urutan ubin di pemilih bagian (3 per baris).
    Wallet("wallet", WalletKey, R.string.tab_wallet, Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet),
    Spending("spending", SpendingKey, R.string.tab_spending, Icons.Outlined.ShoppingCart, Icons.Filled.ShoppingCart),
    Budget("budget", BudgetKey, R.string.budget_title, Icons.Outlined.DonutLarge, Icons.Filled.DonutLarge),
    Bills("bills", BillsKey, R.string.tab_bills, Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    Loans("loans", LoansKey, R.string.loans_title, Icons.Outlined.RealEstateAgent, Icons.Filled.RealEstateAgent),
    Debts("debts", DebtsKey, R.string.debts_title, Icons.Outlined.Handshake, Icons.Filled.Handshake),
    Assets("assets", AssetsKey, R.string.tab_assets, Icons.Outlined.Savings, Icons.Filled.Savings),
    Goals("goals", GoalsKey, R.string.goals_title, Icons.Outlined.Flag, Icons.Filled.Flag),
    Account("account", AccountKey, R.string.tab_account, Icons.Outlined.AccountCircle, Icons.Filled.AccountCircle);

    companion object {
        fun of(key: NavKey?): TopLevelDestination? = entries.firstOrNull { it.key == key }
        fun fromId(id: String?): TopLevelDestination = entries.firstOrNull { it.id == id } ?: Wallet
    }
}
