package com.rinaldi.wrathful.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.rinaldi.wrathful.data.db.entity.BorrowingEntity
import com.rinaldi.wrathful.data.db.entity.BorrowingEventEntity
import com.rinaldi.wrathful.data.db.entity.GoalEntity
import com.rinaldi.wrathful.data.db.entity.GoalEntryEntity
import com.rinaldi.wrathful.data.db.entity.InstallmentEntity
import com.rinaldi.wrathful.data.db.entity.MortgageEntity
import com.rinaldi.wrathful.data.db.entity.MortgagePeriodEntity
import com.rinaldi.wrathful.data.db.entity.MortgagePrepaymentEntity
import com.rinaldi.wrathful.data.db.entity.ReceivableEntity
import com.rinaldi.wrathful.data.db.entity.ReceivableEventEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE deleted_at IS NULL ORDER BY created_at")
    fun observeGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal_entries WHERE deleted_at IS NULL ORDER BY entered_on DESC, updated_at DESC")
    fun observeEntries(): Flow<List<GoalEntryEntity>>

    @Query("SELECT * FROM goals WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: String): GoalEntity?

    @Upsert suspend fun upsert(goal: GoalEntity)
    @Upsert suspend fun upsertEntry(entry: GoalEntryEntity)

    @Query("UPDATE goals SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDelete(id: String, now: Instant)

    @Query("UPDATE goal_entries SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE goal_id = :goalId AND deleted_at IS NULL")
    suspend fun softDeleteEntriesOf(goalId: String, now: Instant)

    @Query("UPDATE goal_entries SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeleteEntry(id: String, now: Instant)
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM installments WHERE deleted_at IS NULL ORDER BY name")
    fun observeInstallments(): Flow<List<InstallmentEntity>>

    @Query("SELECT * FROM installments WHERE id = :id AND deleted_at IS NULL")
    suspend fun getInstallment(id: String): InstallmentEntity?

    @Upsert suspend fun upsertInstallment(item: InstallmentEntity)

    @Query("UPDATE installments SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeleteInstallment(id: String, now: Instant)

    @Query("SELECT * FROM mortgages WHERE deleted_at IS NULL ORDER BY property_name")
    fun observeMortgages(): Flow<List<MortgageEntity>>

    @Query("SELECT * FROM mortgages WHERE id = :id AND deleted_at IS NULL")
    suspend fun getMortgage(id: String): MortgageEntity?

    @Upsert suspend fun upsertMortgage(item: MortgageEntity)

    @Query("UPDATE mortgages SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeleteMortgage(id: String, now: Instant)

    @Query("SELECT * FROM mortgage_periods WHERE deleted_at IS NULL ORDER BY start_month")
    fun observePeriods(): Flow<List<MortgagePeriodEntity>>

    @Query("SELECT * FROM mortgage_periods WHERE mortgage_id = :mortgageId AND deleted_at IS NULL ORDER BY start_month")
    suspend fun periodsOf(mortgageId: String): List<MortgagePeriodEntity>

    @Upsert suspend fun upsertPeriod(item: MortgagePeriodEntity)

    @Query("UPDATE mortgage_periods SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeletePeriod(id: String, now: Instant)

    @Query("UPDATE mortgage_periods SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE mortgage_id = :mortgageId AND deleted_at IS NULL")
    suspend fun softDeletePeriodsOf(mortgageId: String, now: Instant)

    @Query("SELECT * FROM mortgage_prepayments WHERE deleted_at IS NULL ORDER BY paid_on")
    fun observePrepayments(): Flow<List<MortgagePrepaymentEntity>>

    @Query("SELECT * FROM mortgage_prepayments WHERE mortgage_id = :mortgageId AND deleted_at IS NULL ORDER BY paid_on")
    suspend fun prepaymentsOf(mortgageId: String): List<MortgagePrepaymentEntity>

    @Upsert suspend fun upsertPrepayment(item: MortgagePrepaymentEntity)

    @Query("UPDATE mortgage_prepayments SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeletePrepayment(id: String, now: Instant)

    @Query("UPDATE mortgage_prepayments SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE mortgage_id = :mortgageId AND deleted_at IS NULL")
    suspend fun softDeletePrepaymentsOf(mortgageId: String, now: Instant)
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM receivables WHERE deleted_at IS NULL ORDER BY created_at")
    fun observeReceivables(): Flow<List<ReceivableEntity>>

    @Query("SELECT * FROM receivable_events WHERE deleted_at IS NULL ORDER BY occurred_on DESC, updated_at DESC")
    fun observeReceivableEvents(): Flow<List<ReceivableEventEntity>>

    @Query("SELECT * FROM receivables WHERE id = :id AND deleted_at IS NULL")
    suspend fun getReceivable(id: String): ReceivableEntity?

    @Upsert suspend fun upsertReceivable(item: ReceivableEntity)
    @Upsert suspend fun upsertReceivableEvent(item: ReceivableEventEntity)

    @Query("UPDATE receivables SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeleteReceivable(id: String, now: Instant)

    @Query("UPDATE receivable_events SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE receivable_id = :parentId AND deleted_at IS NULL")
    suspend fun softDeleteReceivableEventsOf(parentId: String, now: Instant)

    @Query("UPDATE receivable_events SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeleteReceivableEvent(id: String, now: Instant)

    @Query("SELECT * FROM borrowings WHERE deleted_at IS NULL ORDER BY created_at")
    fun observeBorrowings(): Flow<List<BorrowingEntity>>

    @Query("SELECT * FROM borrowing_events WHERE deleted_at IS NULL ORDER BY occurred_on DESC, updated_at DESC")
    fun observeBorrowingEvents(): Flow<List<BorrowingEventEntity>>

    @Query("SELECT * FROM borrowings WHERE id = :id AND deleted_at IS NULL")
    suspend fun getBorrowing(id: String): BorrowingEntity?

    @Upsert suspend fun upsertBorrowing(item: BorrowingEntity)
    @Upsert suspend fun upsertBorrowingEvent(item: BorrowingEventEntity)

    @Query("UPDATE borrowings SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeleteBorrowing(id: String, now: Instant)

    @Query("UPDATE borrowing_events SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE borrowing_id = :parentId AND deleted_at IS NULL")
    suspend fun softDeleteBorrowingEventsOf(parentId: String, now: Instant)

    @Query("UPDATE borrowing_events SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun softDeleteBorrowingEvent(id: String, now: Instant)
}
