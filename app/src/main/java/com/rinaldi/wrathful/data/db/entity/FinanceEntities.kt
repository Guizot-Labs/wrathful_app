package com.rinaldi.wrathful.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rinaldi.wrathful.core.model.PrepaymentEffect
import java.time.Instant
import java.time.LocalDate

/*
 * Entitas M4 (v3): goal, cicilan, KPR, utang-piutang. Aturan sama dengan Entities.kt
 * (id String, uang Long unit terkecil, tombstone, revision). Perbedaan dari schema.sql:
 *  - suku bunga disimpan sebagai basis poin Long (7,25% = 725), bukan numeric — tanpa floating point.
 *  - kolom bertanda "tambahan Wrathful" belum ada di schema.sql.
 */

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "target_amount") val targetAmount: Long,
    val source: String? = null,
    /** Tambahan Wrathful: tanggal target (opsional) untuk "perlu disisihkan per bulan". */
    @ColumnInfo(name = "target_date") val targetDate: LocalDate? = null,
    val revision: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "goal_entries", indices = [Index("goal_id")])
data class GoalEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "goal_id") val goalId: String,
    /** Positif = setoran, negatif = penarikan. */
    val amount: Long,
    @ColumnInfo(name = "entered_on") val enteredOn: LocalDate,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "installments")
data class InstallmentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val provider: String? = null,
    @ColumnInfo(name = "total_amount") val totalAmount: Long,
    @ColumnInfo(name = "monthly_installment") val monthlyInstallment: Long,
    /** Turunan dari [paidMonths]; disimpan agar sama dengan schema.sql. */
    @ColumnInfo(name = "remaining_balance") val remainingBalance: Long,
    @ColumnInfo(name = "remaining_months") val remainingMonths: Int,
    /** Hari pertama bulan pembayaran pertama. */
    @ColumnInfo(name = "first_payment_month") val firstPaymentMonth: LocalDate,
    @ColumnInfo(name = "due_day") val dueDay: Int? = null,
    /** Tambahan Wrathful: tenor total (bulan). */
    @ColumnInfo(name = "tenor_months") val tenorMonths: Int,
    /** Tambahan Wrathful: bulan yang sudah dibayar ("2027-01"), seperti paid_periods tagihan. */
    @ColumnInfo(name = "paid_months") val paidMonths: List<String> = emptyList(),
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "mortgages")
data class MortgageEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "property_name") val propertyName: String,
    @ColumnInfo(name = "bank_name") val bankName: String,
    @ColumnInfo(name = "original_loan") val originalLoan: Long,
    @ColumnInfo(name = "remaining_balance") val remainingBalance: Long,
    /** Bunga awal per tahun dalam basis poin. Perubahan bunga ada di mortgage_periods. */
    @ColumnInfo(name = "interest_rate_bps") val interestRateBps: Long,
    @ColumnInfo(name = "tenor_months") val tenorMonths: Int,
    /** Cicilan bulan berjalan (turunan dari jadwal). */
    @ColumnInfo(name = "monthly_installment") val monthlyInstallment: Long,
    @ColumnInfo(name = "due_day") val dueDay: Int? = null,
    @ColumnInfo(name = "payment_frequency") val paymentFrequency: String = "monthly",
    @ColumnInfo(name = "payment_credit_line_id") val paymentCreditLineId: String? = null,
    /** Tambahan Wrathful: hari pertama bulan angsuran pertama. */
    @ColumnInfo(name = "first_payment_month") val firstPaymentMonth: LocalDate,
    /** Tambahan Wrathful: bulan yang sudah dibayar ("2027-01"). */
    @ColumnInfo(name = "paid_months") val paidMonths: List<String> = emptyList(),
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "mortgage_periods", indices = [Index("mortgage_id")])
data class MortgagePeriodEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "mortgage_id") val mortgageId: String,
    /** Hari pertama bulan bunga baru mulai berlaku. */
    @ColumnInfo(name = "start_month") val startMonth: LocalDate,
    @ColumnInfo(name = "end_month") val endMonth: LocalDate? = null,
    @ColumnInfo(name = "interest_rate_bps") val interestRateBps: Long,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "mortgage_prepayments", indices = [Index("mortgage_id")])
data class MortgagePrepaymentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "mortgage_id") val mortgageId: String,
    val amount: Long,
    @ColumnInfo(name = "paid_on") val paidOn: LocalDate,
    /** Tambahan Wrathful: pilihan bank setelah prabayar. */
    val effect: PrepaymentEffect = PrepaymentEffect.ShortenTenor,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "receivables")
data class ReceivableEntity(
    @PrimaryKey val id: String,
    val person: String,
    val note: String? = null,
    @ColumnInfo(name = "due_date") val dueDate: LocalDate? = null,
    @ColumnInfo(name = "remind_days_before") val remindDaysBefore: Int? = null,
    @ColumnInfo(name = "exclude_from_net_worth") val excludeFromNetWorth: Boolean = false,
    val revision: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "receivable_events", indices = [Index("receivable_id")])
data class ReceivableEventEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "receivable_id") val receivableId: String,
    /** Positif = dipinjamkan (piutang bertambah), negatif = dibayar kembali. */
    val amount: Long,
    @ColumnInfo(name = "occurred_on") val occurredOn: LocalDate,
    val note: String? = null,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "borrowings")
data class BorrowingEntity(
    @PrimaryKey val id: String,
    val lender: String,
    val note: String? = null,
    @ColumnInfo(name = "due_date") val dueDate: LocalDate? = null,
    @ColumnInfo(name = "remind_days_before") val remindDaysBefore: Int? = null,
    @ColumnInfo(name = "exclude_from_net_worth") val excludeFromNetWorth: Boolean = false,
    val revision: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "borrowing_events", indices = [Index("borrowing_id")])
data class BorrowingEventEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "borrowing_id") val borrowingId: String,
    /** Positif = meminjam (utang bertambah), negatif = membayar. */
    val amount: Long,
    @ColumnInfo(name = "occurred_on") val occurredOn: LocalDate,
    val note: String? = null,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)
