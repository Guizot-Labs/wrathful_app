package com.rinaldi.wrathful.data.repository

import androidx.room.withTransaction
import com.rinaldi.wrathful.core.model.CardTxnType
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.CardTransactionEntity
import com.rinaldi.wrathful.data.db.entity.SpendingEntryEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.domain.Fx
import com.rinaldi.wrathful.domain.Period
import com.rinaldi.wrathful.domain.RATE_ONE
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class EntryInput(
    val id: String?,
    val type: EntryType,
    val amount: Long,
    val category: String,
    val description: String?,
    val date: LocalDate,
    val cardId: String?,
)

/** Nominal entri dalam mata uang utama, memakai kurs yang disimpan saat dicatat. */
fun SpendingEntryEntity.amountIn(main: Currency): Long =
    Fx.toMain(amount, Currency.fromCode(currency), fxRateMicros, main)

@Singleton
class SpendingRepository @Inject constructor(
    private val db: WrathfulDatabase,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
) {
    private val dao = db.spendingDao()
    private val cardDao = db.cardDao()

    fun observe(period: Period): Flow<List<SpendingEntryEntity>> = dao.observeBetween(period.start, period.endInclusive)

    suspend fun get(id: String): SpendingEntryEntity? = dao.get(id)

    /**
     * Simpan entri. Pengeluaran dengan kartu berlimit juga menulis transaksi kartu pasangan
     * dalam satu transaksi DB, jadi limit terpakai dan daftar belanja tidak pernah berbeda.
     */
    suspend fun save(input: EntryInput): String = db.withTransaction {
        require(input.amount > 0)
        val now = clock.instant()
        val existing = input.id?.let { dao.get(it) }
        val id = existing?.id ?: newId()
        val main = preferences.preferences.first().mainCurrency
        // Entri lama mempertahankan mata uang & kurs aslinya; entri baru memakai mata uang utama.
        val currency = existing?.currency ?: main.code
        val rate = existing?.fxRateMicros ?: RATE_ONE

        val card = input.cardId?.let { cardDao.getCard(it) }
        val needsCardTxn = input.type == EntryType.Expense && card != null && card.type.hasLimit
        var cardTxnId: String? = null
        if (needsCardTxn) {
            cardTxnId = existing?.cardTransactionId ?: newId()
            val previous = cardDao.getTransaction(cardTxnId)
            cardDao.upsertTransaction(
                CardTransactionEntity(
                    id = cardTxnId,
                    creditLineId = card.id,
                    type = CardTxnType.Purchase,
                    amount = Fx.toMain(input.amount, Currency.fromCode(currency), rate, main),
                    description = input.description?.trim()?.ifEmpty { null },
                    postedOn = input.date,
                    revision = (previous?.revision ?: -1) + 1,
                    updatedAt = now,
                ),
            )
        }
        existing?.cardTransactionId?.let { old -> if (old != cardTxnId) cardDao.softDeleteTransaction(old, now) }

        dao.upsert(
            SpendingEntryEntity(
                id = id,
                type = input.type,
                amount = input.amount,
                currency = currency,
                fxRateMicros = rate,
                category = input.category,
                description = input.description?.trim()?.ifEmpty { null },
                occurredOn = input.date,
                creditLineId = if (input.type == EntryType.Expense) card?.id else null,
                cardTransactionId = cardTxnId,
                revision = (existing?.revision ?: -1) + 1,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            ),
        )
        id
    }

    suspend fun delete(id: String) = db.withTransaction {
        val now = clock.instant()
        dao.get(id)?.cardTransactionId?.let { cardDao.softDeleteTransaction(it, now) }
        dao.softDelete(id, now)
    }
}
