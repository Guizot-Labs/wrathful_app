package com.rinaldi.wrathful.data.repository

import com.rinaldi.wrathful.core.model.DebtKind
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.BorrowingEntity
import com.rinaldi.wrathful.data.db.entity.BorrowingEventEntity
import com.rinaldi.wrathful.data.db.entity.ReceivableEntity
import com.rinaldi.wrathful.data.db.entity.ReceivableEventEntity
import com.rinaldi.wrathful.domain.DebtBalance
import com.rinaldi.wrathful.domain.DebtMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class DebtEvent(val id: String, val amount: Long, val date: LocalDate, val note: String?)

/** Piutang atau utang dalam bentuk yang sama, supaya UI dan hitungan tidak ditulis dua kali. */
data class DebtItem(
    val kind: DebtKind,
    val id: String,
    /** Orang yang meminjam (piutang) atau yang meminjami (utang). */
    val name: String,
    val note: String?,
    val dueDate: LocalDate?,
    val remindDaysBefore: Int?,
    val excludeFromNetWorth: Boolean,
    val createdAt: Instant,
    val events: List<DebtEvent>,
) {
    val balance: DebtBalance = DebtMath.balance(events.map { it.amount })
}

data class Debts(val receivables: List<DebtItem>, val borrowings: List<DebtItem>) {
    fun of(kind: DebtKind) = if (kind == DebtKind.Receivable) receivables else borrowings

    /** Total yang belum kembali/dibayar; [countedOnly] = hanya yang ikut kekayaan bersih. */
    fun outstanding(kind: DebtKind, countedOnly: Boolean = false): Long =
        of(kind).filter { !countedOnly || !it.excludeFromNetWorth }.sumOf { it.balance.outstanding }
}

data class DebtInput(
    val id: String?,
    val name: String,
    val note: String?,
    val dueDate: LocalDate?,
    val remindDaysBefore: Int?,
    val excludeFromNetWorth: Boolean,
)

@Singleton
class DebtRepository @Inject constructor(db: WrathfulDatabase, private val clock: Clock) {
    private val dao = db.debtDao()

    val debts: Flow<Debts> = combine(
        dao.observeReceivables(), dao.observeReceivableEvents(), dao.observeBorrowings(), dao.observeBorrowingEvents(),
    ) { receivables, rEvents, borrowings, bEvents ->
        val rBy = rEvents.groupBy { it.receivableId }
        val bBy = bEvents.groupBy { it.borrowingId }
        Debts(
            receivables = receivables.map { r ->
                DebtItem(DebtKind.Receivable, r.id, r.person, r.note, r.dueDate, r.remindDaysBefore, r.excludeFromNetWorth, r.createdAt,
                    rBy[r.id].orEmpty().map { DebtEvent(it.id, it.amount, it.occurredOn, it.note) })
            },
            borrowings = borrowings.map { b ->
                DebtItem(DebtKind.Borrowing, b.id, b.lender, b.note, b.dueDate, b.remindDaysBefore, b.excludeFromNetWorth, b.createdAt,
                    bBy[b.id].orEmpty().map { DebtEvent(it.id, it.amount, it.occurredOn, it.note) })
            },
        )
    }

    /** [initialAmount] hanya untuk entri baru: dicatat sebagai event pinjaman pertama. */
    suspend fun save(kind: DebtKind, input: DebtInput, initialAmount: Long?, date: LocalDate): String {
        val now = clock.instant()
        val note = input.note?.trim()?.ifEmpty { null }
        val remind = input.remindDaysBefore?.takeIf { it > 0 }
        val id: String
        val isNew: Boolean
        when (kind) {
            DebtKind.Receivable -> {
                val existing = input.id?.let { dao.getReceivable(it) }
                id = existing?.id ?: newId()
                isNew = existing == null
                dao.upsertReceivable(
                    ReceivableEntity(id, input.name.trim(), note, input.dueDate, remind, input.excludeFromNetWorth,
                        (existing?.revision ?: -1) + 1, existing?.createdAt ?: now, now),
                )
            }
            DebtKind.Borrowing -> {
                val existing = input.id?.let { dao.getBorrowing(it) }
                id = existing?.id ?: newId()
                isNew = existing == null
                dao.upsertBorrowing(
                    BorrowingEntity(id, input.name.trim(), note, input.dueDate, remind, input.excludeFromNetWorth,
                        (existing?.revision ?: -1) + 1, existing?.createdAt ?: now, now),
                )
            }
        }
        if (isNew && initialAmount != null && initialAmount > 0) addEvent(kind, id, initialAmount, date, null)
        return id
    }

    /** [amount] bertanda: + pinjaman bertambah, − pembayaran. */
    suspend fun addEvent(kind: DebtKind, debtId: String, amount: Long, date: LocalDate, note: String?) {
        require(amount != 0L)
        val clean = note?.trim()?.ifEmpty { null }
        val now = clock.instant()
        when (kind) {
            DebtKind.Receivable -> dao.upsertReceivableEvent(ReceivableEventEntity(newId(), debtId, amount, date, clean, updatedAt = now))
            DebtKind.Borrowing -> dao.upsertBorrowingEvent(BorrowingEventEntity(newId(), debtId, amount, date, clean, updatedAt = now))
        }
    }

    suspend fun deleteEvent(kind: DebtKind, eventId: String) {
        val now = clock.instant()
        when (kind) {
            DebtKind.Receivable -> dao.softDeleteReceivableEvent(eventId, now)
            DebtKind.Borrowing -> dao.softDeleteBorrowingEvent(eventId, now)
        }
    }

    suspend fun delete(kind: DebtKind, id: String) {
        val now = clock.instant()
        when (kind) {
            DebtKind.Receivable -> { dao.softDeleteReceivableEventsOf(id, now); dao.softDeleteReceivable(id, now) }
            DebtKind.Borrowing -> { dao.softDeleteBorrowingEventsOf(id, now); dao.softDeleteBorrowing(id, now) }
        }
    }
}
