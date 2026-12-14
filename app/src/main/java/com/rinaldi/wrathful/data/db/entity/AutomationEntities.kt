package com.rinaldi.wrathful.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rinaldi.wrathful.core.model.EntryType
import java.time.Instant
import java.time.LocalDate

/*
 * Entitas M5 (v4): catat otomatis dari notifikasi bank. Hanya ada di perangkat; teks notifikasi
 * (raw_text) dihapus begitu transaksi dikonfirmasi atau diabaikan.
 */

/** Transaksi hasil bacaan notifikasi yang menunggu konfirmasi (schema.sql: pending_transactions). */
@Entity(tableName = "pending_transactions", indices = [Index("dedupe_key"), Index("posted_at")])
data class PendingTransactionEntity(
    @PrimaryKey val id: String,
    /** Unit terkecil mata uang [currency]. */
    val amount: Long,
    val currency: String,
    val merchant: String? = null,
    /** Teks notifikasi; NULL setelah dikonfirmasi/diabaikan. */
    @ColumnInfo(name = "raw_text") val rawText: String? = null,
    /** Nama paket app sumber. */
    val source: String,
    @ColumnInfo(name = "occurred_on") val occurredOn: LocalDate,
    /** Tambahan Wrathful mulai dari sini. */
    val type: EntryType = EntryType.Expense,
    @ColumnInfo(name = "card_last4") val cardLast4: String? = null,
    @ColumnInfo(name = "credit_line_id") val creditLineId: String? = null,
    /** Tebakan kategori (dari riwayat merchant); null = belum ada. */
    val category: String? = null,
    @ColumnInfo(name = "posted_at") val postedAt: Instant,
    /** sumber|nominal|merchant — untuk menandai kemungkinan duplikat. */
    @ColumnInfo(name = "dedupe_key") val dedupeKey: String,
    /** Bacaan kurang yakin (jenis/merchant tidak jelas). */
    @ColumnInfo(name = "needs_check") val needsCheck: Boolean = false,
    /** Ada transaksi serupa dalam 10 menit terakhir. */
    @ColumnInfo(name = "possible_duplicate") val possibleDuplicate: Boolean = false,
    val revision: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)

/** App yang notifikasinya boleh dibaca. Paket lain tidak pernah dibaca isinya. */
@Entity(tableName = "automation_sources")
data class AutomationSourceEntity(
    @PrimaryKey @ColumnInfo(name = "package") val packageName: String,
    val label: String,
    val enabled: Boolean = true,
    @ColumnInfo(name = "default_credit_line_id") val defaultCreditLineId: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
)

/** Kategori yang terakhir dipilih untuk merchant ini (dipelajari dari konfirmasi). */
@Entity(tableName = "merchant_categories")
data class MerchantCategoryEntity(
    @PrimaryKey @ColumnInfo(name = "merchant_key") val merchantKey: String,
    @ColumnInfo(name = "category_key") val categoryKey: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
)
