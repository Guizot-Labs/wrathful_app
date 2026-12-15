package com.rinaldi.wrathful.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material.icons.automirrored.outlined.CallReceived
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import com.rinaldi.wrathful.R
import kotlinx.serialization.Serializable

// ---- Bagian utama. Sub-halaman (dipilih lewat dropdown judul) ada di parameter [sub]. ----
@Serializable data object OverviewKey : NavKey
@Serializable data class WalletKey(val sub: String = WalletSub.All.id) : NavKey
@Serializable data object SpendingKey : NavKey
@Serializable data class BillsKey(val sub: String = BillsSub.Bills.id) : NavKey
@Serializable data class AssetsKey(val sub: String = AssetsSub.Assets.id) : NavKey

// ---- Layar detail ----
/** Pengaturan (dulu bagian "Akun"), dibuka dari header Ringkasan. */
@Serializable data object AccountKey : NavKey
/** Budget & statistik, dibuka dari ikon di header Belanja. */
@Serializable data object BudgetKey : NavKey
@Serializable data class CardDetailKey(val cardId: String) : NavKey
@Serializable data class CardFormKey(val cardId: String? = null) : NavKey
/** [pendingId]: form diisi dari transaksi tertunda (catat otomatis); tertunda selesai saat form disimpan. */
@Serializable data class EntryFormKey(val entryId: String? = null, val income: Boolean = false, val cardId: String? = null, val pendingId: String? = null) : NavKey
@Serializable data class BillFormKey(val billId: String? = null) : NavKey
@Serializable data class AssetFormKey(val assetId: String? = null) : NavKey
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
/** Pengaturan → Kategori. */
@Serializable data object CategoriesKey : NavKey

/** Sub-halaman: id disimpan di NavKey, jangan diubah. */
interface SubPage {
    val id: String
    @get:StringRes val label: Int
    val icon: ImageVector
}

enum class WalletSub(override val id: String, override val label: Int, override val icon: ImageVector) : SubPage {
    All("all", R.string.sub_wallet_all, Icons.Outlined.ViewAgenda),
    Credit("credit", R.string.card_type_credit, Icons.Outlined.CreditCard),
    Debit("debit", R.string.card_type_debit, Icons.Outlined.Payments),
    PayLater("paylater", R.string.card_type_paylater, Icons.Outlined.Timelapse);

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } ?: All }
}

enum class BillsSub(override val id: String, override val label: Int, override val icon: ImageVector) : SubPage {
    Bills("bills", R.string.bills_title, Icons.AutoMirrored.Outlined.ReceiptLong),
    Mortgage("mortgage", R.string.mortgage_section, Icons.Outlined.HomeWork),
    Installment("installment", R.string.installment_section, Icons.Outlined.EventRepeat),
    Receivable("receivable", R.string.debt_receivables, Icons.AutoMirrored.Outlined.CallMade),
    Borrowing("borrowing", R.string.debt_borrowings, Icons.AutoMirrored.Outlined.CallReceived);

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } ?: Bills }
}

enum class AssetsSub(override val id: String, override val label: Int, override val icon: ImageVector) : SubPage {
    Assets("assets", R.string.assets_title, Icons.Outlined.Savings),
    NetWorth("networth", R.string.assets_net_worth, Icons.AutoMirrored.Outlined.ShowChart),
    Goals("goals", R.string.goals_title, Icons.Outlined.Flag);

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } ?: Assets }
}

enum class TopLevelDestination(
    /** Disimpan di preferensi "tab pembuka" — jangan diubah. */
    val id: String,
    val key: NavKey,
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Overview("overview", OverviewKey, R.string.overview_title, Icons.Outlined.Dashboard, Icons.Filled.Dashboard),
    Wallet("wallet", WalletKey(), R.string.tab_wallet, Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet),
    Spending("spending", SpendingKey, R.string.tab_spending, Icons.Outlined.ShoppingCart, Icons.Filled.ShoppingCart),
    Bills("bills", BillsKey(), R.string.tab_bills, Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    Assets("assets", AssetsKey(), R.string.tab_assets, Icons.Outlined.Savings, Icons.Filled.Savings);

    companion object {
        /** Bagian di speed-dial tombol kiri (Ringkasan punya tombol sendiri). */
        val speedDial = listOf(Wallet, Spending, Bills, Assets)

        /** Cocok berdasarkan jenis key, karena key bagian membawa sub-halaman. */
        fun of(key: NavKey?): TopLevelDestination? = key?.let { k -> entries.firstOrNull { it.key::class == k::class } }

        /**
         * Tab pembuka. Id lama (sebelum M6: bagian Budget/Goal/Cicilan/Utang-piutang/Akun berdiri sendiri)
         * dipetakan ke bagian induknya yang baru.
         */
        fun fromId(id: String?): TopLevelDestination = when (id) {
            "budget" -> Spending
            "goals" -> Assets
            "loans", "debts" -> Bills
            "account", null -> Overview
            else -> entries.firstOrNull { it.id == id } ?: Overview
        }
    }
}
