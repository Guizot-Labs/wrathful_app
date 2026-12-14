package com.rinaldi.wrathful.core.model

/**
 * Enum domain. Setiap [key] disimpan di database dan nanti dikirim saat sync —
 * jangan pernah mengganti nilai key yang sudah ada; tambahkan entri baru saja.
 */
interface Keyed { val key: String }

inline fun <reified T> keyedOf(key: String?, default: T): T where T : Enum<T>, T : Keyed =
    enumValues<T>().firstOrNull { it.key == key } ?: default

enum class CardType(override val key: String) : Keyed {
    Credit("credit"),
    Debit("debit"),
    PayLater("paylater");

    /** Kartu yang punya limit dan tagihan; debit memotong rekening langsung. */
    val hasLimit: Boolean get() = this != Debit
}

/** Tema visual kartu generatif (bukan card art bank). */
enum class CardTheme(override val key: String) : Keyed {
    Midnight("midnight"),
    Ocean("ocean"),
    Forest("forest"),
    Sunset("sunset"),
    Rose("rose"),
    Plum("plum"),
    Graphite("graphite"),
    Gold("gold"),
}

enum class CardTxnType(override val key: String) : Keyed {
    Purchase("purchase"),
    Payment("payment"),
    Refund("refund"),
    Fee("fee"),
    Interest("interest");

    /** +1 menambah limit terpakai, −1 menguranginya (sama dengan view v_card_usage). */
    val usageSign: Int get() = if (this == Payment || this == Refund) -1 else 1
}

enum class EntryType(override val key: String) : Keyed {
    Expense("expense"),
    Income("income"),
}

enum class Category(override val key: String, val type: EntryType) : Keyed {
    Food("food", EntryType.Expense),
    Groceries("groceries", EntryType.Expense),
    Transport("transport", EntryType.Expense),
    Shopping("shopping", EntryType.Expense),
    Utilities("utilities", EntryType.Expense),
    Subscriptions("subscriptions", EntryType.Expense),
    Entertainment("entertainment", EntryType.Expense),
    Health("health", EntryType.Expense),
    Education("education", EntryType.Expense),
    Travel("travel", EntryType.Expense),
    Family("family", EntryType.Expense),
    Housing("housing", EntryType.Expense),
    OtherExpense("other_expense", EntryType.Expense),

    Salary("salary", EntryType.Income),
    Bonus("bonus", EntryType.Income),
    Investment("investment_income", EntryType.Income),
    Gift("gift", EntryType.Income),
    OtherIncome("other_income", EntryType.Income);

    companion object {
        fun of(key: String?): Category = entries.firstOrNull { it.key == key } ?: OtherExpense
        fun forType(type: EntryType): List<Category> = entries.filter { it.type == type }
    }
}

enum class AssetCategory(override val key: String) : Keyed {
    Cash("cash"),
    Savings("savings"),
    Deposit("deposit"),
    Stocks("stocks"),
    MutualFunds("mutual_funds"),
    Bonds("bonds"),
    Crypto("crypto"),
    Gold("gold"),
    Property("property"),
    Vehicle("vehicle"),
    Other("other");
}

enum class BillFrequency(override val key: String) : Keyed {
    Monthly("monthly"),
    Weekly("weekly"),
    Yearly("yearly"),
}

/** Akibat prabayar KPR: cicilan tetap & tenor dipangkas, atau tenor tetap & cicilan turun. */
enum class PrepaymentEffect(override val key: String) : Keyed {
    ShortenTenor("tenor"),
    LowerInstallment("installment"),
}

enum class LoanKind(override val key: String) : Keyed {
    Installment("installment"),
    Mortgage("mortgage"),
}

/** Piutang = orang lain berutang ke kamu; utang = kamu berutang. Dua tabel cermin di schema.sql. */
enum class DebtKind(override val key: String) : Keyed {
    Receivable("receivable"),
    Borrowing("borrowing"),
}
