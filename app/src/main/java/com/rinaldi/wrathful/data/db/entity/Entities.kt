package com.rinaldi.wrathful.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rinaldi.wrathful.core.model.AssetCategory
import com.rinaldi.wrathful.core.model.BillFrequency
import com.rinaldi.wrathful.core.model.CardTheme
import com.rinaldi.wrathful.core.model.CardTxnType
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.model.EntryType
import java.time.Instant
import java.time.LocalDate

/*
 * Nama tabel & kolom mengikuti worthful-bundle/backend/schema.sql supaya sync nanti tinggal
 * memetakan baris. Aturan bersama semua entitas:
 *  - id `String` dibuat di perangkat (UUID), tidak pernah diganti.
 *  - uang = Long unit terkecil.
 *  - hapus = isi `deleted_at` (tombstone), bukan DELETE; semua query membaca `deleted_at IS NULL`.
 *  - `revision` naik setiap perubahan lokal; server yang akan memberi nilai final saat sync.
 *
 * Tidak memakai foreign key Room: dengan soft-delete, cascade dikerjakan repository
 * (dan dites) supaya kebijakannya eksplisit.
 */

@Entity(tableName = "shared_limit_groups")
data class SharedLimitGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "total_limit") val totalLimit: Long,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "credit_lines", indices = [Index("shared_limit_group_id")])
data class CreditLineEntity(
    @PrimaryKey val id: String,
    val type: CardType,
    @ColumnInfo(name = "bank_name") val bankName: String,
    @ColumnInfo(name = "product_name") val productName: String? = null,
    val last4: String? = null,
    val theme: CardTheme = CardTheme.Graphite,
    @ColumnInfo(name = "total_limit") val totalLimit: Long = 0,
    @ColumnInfo(name = "statement_day") val statementDay: Int? = null,
    @ColumnInfo(name = "due_day") val dueDay: Int? = null,
    @ColumnInfo(name = "annual_fee") val annualFee: Long? = null,
    @ColumnInfo(name = "shared_limit_group_id") val sharedLimitGroupId: String? = null,
    val revision: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "card_transactions", indices = [Index("credit_line_id")])
data class CardTransactionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "credit_line_id") val creditLineId: String,
    val type: CardTxnType,
    /** Selalu positif; arah ditentukan [type]. */
    val amount: Long,
    val description: String? = null,
    @ColumnInfo(name = "posted_on") val postedOn: LocalDate,
    @ColumnInfo(name = "is_pending") val isPending: Boolean = false,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(
    tableName = "spending_entries",
    indices = [Index("occurred_on"), Index("deposit_transaction_id"), Index("deposit_credit_line_id")],
)
data class SpendingEntryEntity(
    @PrimaryKey val id: String,
    val type: EntryType,
    /** Positif, dalam unit terkecil [currency]. */
    val amount: Long,
    val currency: String,
    /** Kurs ke mata uang utama SAAT dicatat, ×1e6 (aturan bisnis #5). */
    @ColumnInfo(name = "fx_rate_micros") val fxRateMicros: Long,
    val category: String,
    val description: String? = null,
    @ColumnInfo(name = "occurred_on") val occurredOn: LocalDate,
    /** Dibayar dengan kartu ini (kalau ada). */
    @ColumnInfo(name = "deposit_credit_line_id") val creditLineId: String? = null,
    /** Transaksi kartu pasangan, agar limit terpakai ikut berubah. */
    @ColumnInfo(name = "deposit_transaction_id") val cardTransactionId: String? = null,
    val revision: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Long,
    val category: String,
    val platform: String? = null,
    val frequency: BillFrequency,
    /** 1–31 untuk bulanan/tahunan, 1–7 (Senin–Minggu) untuk mingguan. */
    @ColumnInfo(name = "due_day") val dueDay: Int,
    /** Hanya untuk tahunan. Tidak ada di schema.sql — tambahan Wrathful. */
    @ColumnInfo(name = "due_month") val dueMonth: Int? = null,
    @ColumnInfo(name = "auto_debit") val autoDebit: Boolean = false,
    @ColumnInfo(name = "payment_credit_line_id") val paymentCreditLineId: String? = null,
    /** Kunci periode yang sudah lunas (mis. "2026-12"), bukan boolean (aturan bisnis #3). */
    @ColumnInfo(name = "paid_periods") val paidPeriods: List<String> = emptyList(),
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "budgets", indices = [Index(value = ["month", "category_key"])])
data class BudgetEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "category_key") val categoryKey: String,
    val amount: Long,
    /**
     * Hari pertama BULAN KALENDER tempat periode dimulai (mis. siklus 25 Jan–24 Feb → 2027-01-01).
     * Bukan tanggal mulai periode, supaya budget tidak "hilang" saat tanggal gajian diubah.
     */
    val month: LocalDate,
    /** Sisa/kelebihan dibawa ke periode berikutnya (v2). Setara budget_rollovers di schema.sql. */
    @ColumnInfo(defaultValue = "0") val rollover: Boolean = false,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "assets")
data class AssetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: AssetCategory,
    val value: Long,
    val notes: String? = null,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

@Entity(tableName = "net_worth_snapshots", indices = [Index(value = ["taken_on"], unique = true)])
data class NetWorthSnapshotEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "taken_on") val takenOn: LocalDate,
    val value: Long,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)
