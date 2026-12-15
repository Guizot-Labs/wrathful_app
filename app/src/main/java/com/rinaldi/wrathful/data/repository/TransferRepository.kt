package com.rinaldi.wrathful.data.repository

import androidx.room.withTransaction
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.domain.CsvEntry
import com.rinaldi.wrathful.domain.ImportResult
import com.rinaldi.wrathful.domain.ImportedEntry
import com.rinaldi.wrathful.domain.TransactionCsv
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** Ekspor/impor CSV transaksi. Berkas dibaca/ditulis di lapisan UI (SAF); di sini hanya teks. */
@Singleton
class TransferRepository @Inject constructor(
    private val db: WrathfulDatabase,
    private val spending: SpendingRepository,
    private val preferences: UserPreferencesRepository,
    private val categories: CategoryRepository,
) {
    data class Export(val csv: String, val count: Int)

    suspend fun exportCsv(): Export {
        val cardNames = db.cardDao().observeCards().first().associate { it.id to it.bankName }
        val entries = db.spendingDao().getAll().map { e ->
            CsvEntry(
                date = e.occurredOn,
                type = e.type,
                category = e.category,
                amountMinor = e.amount,
                currency = Currency.fromCode(e.currency),
                description = e.description,
                paidWith = e.creditLineId?.let(cardNames::get),
            )
        }
        return Export(TransactionCsv.export(entries), entries.size)
    }

    suspend fun preview(text: String): ImportResult =
        TransactionCsv.import(text, preferences.preferences.first().mainCurrency, categories.current())

    /**
     * Simpan hasil impor dalam satu transaksi DB: semua masuk atau tidak sama sekali.
     * Kolom paid_with dicocokkan ke nama bank kartu (tanpa beda huruf besar/kecil); kalau tidak
     * ada yang cocok, transaksi dicatat sebagai tunai/transfer.
     */
    suspend fun commit(entries: List<ImportedEntry>): Int {
        val cards = db.cardDao().observeCards().first()
        db.withTransaction {
            entries.forEach { e ->
                val cardId = e.cardName?.let { name -> cards.firstOrNull { it.bankName.equals(name, ignoreCase = true) }?.id }
                spending.save(EntryInput(null, e.type, e.amountMinor, e.category, e.description, e.date, cardId))
            }
        }
        return entries.size
    }
}
