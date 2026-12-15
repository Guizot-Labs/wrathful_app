package com.rinaldi.wrathful.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.rinaldi.wrathful.data.db.entity.AssetEntity
import com.rinaldi.wrathful.data.db.entity.BillEntity
import com.rinaldi.wrathful.data.db.entity.BudgetEntity
import com.rinaldi.wrathful.data.db.entity.CardTransactionEntity
import com.rinaldi.wrathful.data.db.entity.CreditLineEntity
import com.rinaldi.wrathful.data.db.entity.NetWorthSnapshotEntity
import com.rinaldi.wrathful.data.db.entity.SharedLimitGroupEntity
import com.rinaldi.wrathful.data.db.entity.SpendingEntryEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

@Dao
interface CardDao {
    @Query("SELECT * FROM credit_lines WHERE deleted_at IS NULL ORDER BY created_at")
    fun observeCards(): Flow<List<CreditLineEntity>>

    @Query("SELECT * FROM credit_lines WHERE id = :id AND deleted_at IS NULL")
    fun observeCard(id: String): Flow<CreditLineEntity?>

    @Query("SELECT * FROM credit_lines WHERE id = :id AND deleted_at IS NULL")
    suspend fun getCard(id: String): CreditLineEntity?

    @Upsert suspend fun upsertCard(card: CreditLineEntity)

    @Query("SELECT * FROM shared_limit_groups WHERE deleted_at IS NULL ORDER BY name")
    fun observeGroups(): Flow<List<SharedLimitGroupEntity>>

    @Upsert suspend fun upsertGroup(group: SharedLimitGroupEntity)

    @Query("SELECT * FROM card_transactions WHERE deleted_at IS NULL")
    fun observeAllTransactions(): Flow<List<CardTransactionEntity>>

    @Query("SELECT * FROM card_transactions WHERE credit_line_id = :cardId AND deleted_at IS NULL ORDER BY posted_on DESC, updated_at DESC")
    fun observeTransactions(cardId: String): Flow<List<CardTransactionEntity>>

    @Query("SELECT * FROM card_transactions WHERE id = :id AND deleted_at IS NULL")
    suspend fun getTransaction(id: String): CardTransactionEntity?

    @Upsert suspend fun upsertTransaction(txn: CardTransactionEntity)

    @Query("UPDATE card_transactions SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeleteTransaction(id: String, now: Instant)

    @Query("UPDATE card_transactions SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE credit_line_id = :cardId AND deleted_at IS NULL")
    suspend fun softDeleteTransactionsOf(cardId: String, now: Instant)

    @Query("UPDATE credit_lines SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeleteCard(id: String, now: Instant)
}

@Dao
interface SpendingDao {
    @Query("SELECT * FROM spending_entries WHERE deleted_at IS NULL AND occurred_on BETWEEN :start AND :end ORDER BY occurred_on DESC, created_at DESC")
    fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<SpendingEntryEntity>>

    @Query("SELECT * FROM spending_entries WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: String): SpendingEntryEntity?

    @Query("SELECT * FROM spending_entries WHERE deleted_at IS NULL ORDER BY occurred_on, created_at")
    suspend fun getAll(): List<SpendingEntryEntity>

    @Query("SELECT * FROM spending_entries WHERE deposit_transaction_id = :cardTxnId AND deleted_at IS NULL LIMIT 1")
    suspend fun findByCardTransaction(cardTxnId: String): SpendingEntryEntity?

    @Upsert suspend fun upsert(entry: SpendingEntryEntity)

    @Query("UPDATE spending_entries SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDelete(id: String, now: Instant)

    /** Riwayat belanja tetap ada saat kartunya dihapus; hanya tautannya yang dilepas. */
    @Query("UPDATE spending_entries SET deposit_credit_line_id = NULL, deposit_transaction_id = NULL, updated_at = :now, revision = revision + 1 WHERE deposit_credit_line_id = :cardId AND deleted_at IS NULL")
    suspend fun unlinkCard(cardId: String, now: Instant)
}

private const val LIVE_ROW_COUNT = """SELECT (SELECT COUNT(*) FROM credit_lines WHERE deleted_at IS NULL)
             + (SELECT COUNT(*) FROM spending_entries WHERE deleted_at IS NULL)
             + (SELECT COUNT(*) FROM bills WHERE deleted_at IS NULL)
             + (SELECT COUNT(*) FROM assets WHERE deleted_at IS NULL)
             + (SELECT COUNT(*) FROM budgets WHERE deleted_at IS NULL)
             + (SELECT COUNT(*) FROM goals WHERE deleted_at IS NULL)
             + (SELECT COUNT(*) FROM installments WHERE deleted_at IS NULL)
             + (SELECT COUNT(*) FROM mortgages WHERE deleted_at IS NULL)
             + (SELECT COUNT(*) FROM receivables WHERE deleted_at IS NULL)
             + (SELECT COUNT(*) FROM borrowings WHERE deleted_at IS NULL)"""

@Dao
interface MetaDao {
    /** Jumlah baris hidup di tabel milik pengguna — 0 berarti database masih kosong. */
    @Query(LIVE_ROW_COUNT)
    suspend fun liveRowCount(): Int

    @Query(LIVE_ROW_COUNT)
    fun observeLiveRowCount(): Flow<Int>
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE deleted_at IS NULL ORDER BY name")
    fun observeAll(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: String): BillEntity?

    @Upsert suspend fun upsert(bill: BillEntity)

    @Query("UPDATE bills SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDelete(id: String, now: Instant)

    @Query("UPDATE bills SET payment_credit_line_id = NULL, auto_debit = 0, updated_at = :now, revision = revision + 1 WHERE payment_credit_line_id = :cardId AND deleted_at IS NULL")
    suspend fun unlinkCard(cardId: String, now: Instant)
}

@Dao
interface BudgetDao {
    /** Budget dari [fromMonth] ke depan — dipakai untuk periode ini + riwayat rollover. */
    @Query("SELECT * FROM budgets WHERE deleted_at IS NULL AND month >= :fromMonth")
    fun observeFrom(fromMonth: LocalDate): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE deleted_at IS NULL AND month = :month")
    suspend fun getForMonth(month: LocalDate): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE deleted_at IS NULL AND month = :month AND category_key = :category LIMIT 1")
    suspend fun find(month: LocalDate, category: String): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE deleted_at IS NULL AND category_key = :category")
    suspend fun getByCategory(category: String): List<BudgetEntity>

    @Upsert suspend fun upsert(budget: BudgetEntity)

    @Query("UPDATE budgets SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDelete(id: String, now: Instant)
}

@Dao
interface AssetDao {
    @Query("SELECT * FROM assets WHERE deleted_at IS NULL ORDER BY value DESC")
    fun observeAll(): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: String): AssetEntity?

    @Upsert suspend fun upsert(asset: AssetEntity)

    @Query("UPDATE assets SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDelete(id: String, now: Instant)

    @Query("SELECT * FROM net_worth_snapshots WHERE deleted_at IS NULL ORDER BY taken_on")
    fun observeSnapshots(): Flow<List<NetWorthSnapshotEntity>>

    @Upsert suspend fun upsertSnapshot(snapshot: NetWorthSnapshotEntity)

    @Query("SELECT * FROM net_worth_snapshots WHERE taken_on = :date AND deleted_at IS NULL LIMIT 1")
    suspend fun snapshotOn(date: LocalDate): NetWorthSnapshotEntity?
}
