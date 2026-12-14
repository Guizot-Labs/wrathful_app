package com.rinaldi.wrathful.data.repository

import androidx.room.withTransaction
import com.rinaldi.wrathful.core.model.CardTheme
import com.rinaldi.wrathful.core.model.CardTxnType
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.CardTransactionEntity
import com.rinaldi.wrathful.data.db.entity.CreditLineEntity
import com.rinaldi.wrathful.data.db.entity.SharedLimitGroupEntity
import com.rinaldi.wrathful.domain.CardBalance
import com.rinaldi.wrathful.domain.CardLine
import com.rinaldi.wrathful.domain.CardMath
import com.rinaldi.wrathful.domain.CardTxn
import com.rinaldi.wrathful.domain.LimitGroup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

internal fun newId(): String = UUID.randomUUID().toString()

data class CardWithBalance(
    val card: CreditLineEntity,
    /** null untuk kartu debit (tanpa limit). */
    val balance: CardBalance?,
    val group: SharedLimitGroupEntity?,
)

data class WalletState(
    val cards: List<CardWithBalance>,
    val totalAvailable: Long,
    val totalLimit: Long,
    val totalUsed: Long,
) {
    val hasLimitCards: Boolean get() = cards.any { it.balance != null }
}

data class CardDetail(
    val card: CardWithBalance,
    val transactions: List<CardTransactionEntity>,
)

data class CardInput(
    val id: String?,
    val type: CardType,
    val bankName: String,
    val productName: String?,
    val last4: String?,
    val theme: CardTheme,
    val totalLimit: Long,
    val statementDay: Int?,
    val dueDay: Int?,
    val groupId: String?,
)

@Singleton
class CardRepository @Inject constructor(
    private val db: WrathfulDatabase,
    private val clock: Clock,
) {
    private val cardDao = db.cardDao()

    val groups: Flow<List<SharedLimitGroupEntity>> = cardDao.observeGroups()

    val wallet: Flow<WalletState> = combine(
        cardDao.observeCards(),
        cardDao.observeGroups(),
        cardDao.observeAllTransactions(),
    ) { cards, groups, txns ->
        val lines = cards.map { it.toLine() }
        val balances = CardMath.balances(lines, groups.map { it.toGroup() }, txns.map { it.toTxn() })
        val groupById = groups.associateBy { it.id }
        WalletState(
            cards = cards.map { CardWithBalance(it, balances[it.id], it.sharedLimitGroupId?.let(groupById::get)) },
            totalAvailable = CardMath.totalAvailable(lines, balances),
            totalLimit = totalLimitWithoutDoubleCounting(lines, groupById),
            totalUsed = CardMath.totalUsed(balances),
        )
    }

    fun detail(cardId: String): Flow<CardDetail?> = combine(
        wallet,
        cardDao.observeTransactions(cardId),
    ) { wallet, txns ->
        wallet.cards.firstOrNull { it.card.id == cardId }?.let { CardDetail(it, txns) }
    }

    suspend fun getCard(id: String): CreditLineEntity? = cardDao.getCard(id)

    /**
     * Simpan kartu. [openingUsed] (hanya saat membuat) dicatat sebagai transaksi "saldo awal"
     * supaya limit terpakai yang sudah ada sebelum memakai app langsung benar.
     */
    suspend fun save(input: CardInput, openingUsed: Long = 0): String = db.withTransaction {
        val now = clock.instant()
        val existing = input.id?.let { cardDao.getCard(it) }
        val id = existing?.id ?: newId()
        val hasLimit = input.type.hasLimit
        cardDao.upsertCard(
            CreditLineEntity(
                id = id,
                type = input.type,
                bankName = input.bankName.trim(),
                productName = input.productName?.trim()?.ifEmpty { null },
                last4 = input.last4?.trim()?.ifEmpty { null },
                theme = input.theme,
                totalLimit = if (hasLimit) input.totalLimit else 0,
                statementDay = if (hasLimit) input.statementDay else null,
                dueDay = if (hasLimit) input.dueDay else null,
                annualFee = existing?.annualFee,
                sharedLimitGroupId = if (hasLimit) input.groupId else null,
                revision = (existing?.revision ?: -1) + 1,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            ),
        )
        if (existing == null && hasLimit && openingUsed > 0) {
            cardDao.upsertTransaction(
                CardTransactionEntity(
                    id = newId(),
                    creditLineId = id,
                    type = CardTxnType.Purchase,
                    amount = openingUsed,
                    description = OPENING_BALANCE,
                    postedOn = LocalDate.now(clock),
                    updatedAt = now,
                ),
            )
        }
        id
    }

    suspend fun createGroup(name: String, totalLimit: Long): String {
        val id = newId()
        cardDao.upsertGroup(SharedLimitGroupEntity(id, name.trim(), totalLimit, updatedAt = clock.instant()))
        return id
    }

    /** Pembayaran tagihan kartu: mengurangi limit terpakai, bukan belanja (aturan bisnis #7). */
    suspend fun addPayment(cardId: String, amount: Long, date: LocalDate, note: String?) {
        require(amount > 0)
        cardDao.upsertTransaction(
            CardTransactionEntity(
                id = newId(),
                creditLineId = cardId,
                type = CardTxnType.Payment,
                amount = amount,
                description = note?.trim()?.ifEmpty { null },
                postedOn = date,
                updatedAt = clock.instant(),
            ),
        )
    }

    /** Id entri belanja yang memiliki transaksi kartu ini (kalau dibuat dari form Belanja). */
    suspend fun linkedSpendingId(cardTxnId: String): String? =
        db.spendingDao().findByCardTransaction(cardTxnId)?.id

    suspend fun deleteTransaction(cardTxnId: String) = db.withTransaction {
        val now = clock.instant()
        db.spendingDao().findByCardTransaction(cardTxnId)?.let { db.spendingDao().softDelete(it.id, now) }
        cardDao.softDeleteTransaction(cardTxnId, now)
    }

    /**
     * Kebijakan hapus kartu: kartu + seluruh transaksi kartunya ditandai terhapus; catatan belanja
     * tetap ada (riwayat pengeluaran tidak hilang) tapi tautannya ke kartu dilepas; tagihan yang
     * auto-debit dari kartu ini kembali menjadi manual.
     */
    suspend fun delete(cardId: String) = db.withTransaction {
        val now = clock.instant()
        cardDao.softDeleteTransactionsOf(cardId, now)
        db.spendingDao().unlinkCard(cardId, now)
        db.billDao().unlinkCard(cardId, now)
        cardDao.softDeleteCard(cardId, now)
    }

    private fun totalLimitWithoutDoubleCounting(lines: List<CardLine>, groups: Map<String, SharedLimitGroupEntity>): Long {
        val limitCards = lines.filter { it.type.hasLimit }
        val standalone = limitCards.filter { it.groupId == null || it.groupId !in groups }.sumOf { it.totalLimit }
        val grouped = limitCards.mapNotNull { it.groupId?.let(groups::get) }.distinctBy { it.id }
            .sumOf { g -> minOf(g.totalLimit, limitCards.filter { it.groupId == g.id }.sumOf { it.totalLimit }) }
        return standalone + grouped
    }

    companion object {
        /** Penanda transaksi saldo awal; UI menampilkannya dengan label terlokalisasi. */
        const val OPENING_BALANCE = "__opening_balance__"
    }
}

internal fun CreditLineEntity.toLine() = CardLine(id, type, totalLimit, sharedLimitGroupId)
internal fun SharedLimitGroupEntity.toGroup() = LimitGroup(id, totalLimit)
internal fun CardTransactionEntity.toTxn() = CardTxn(creditLineId, type, amount)
