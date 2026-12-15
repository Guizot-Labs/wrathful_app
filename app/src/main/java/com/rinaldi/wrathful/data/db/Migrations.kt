package com.rinaldi.wrathful.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Riwayat migrasi. Tidak ada destructive fallback: setiap versi baru wajib punya migrasi
 * di sini dan diuji di MigrationTest (memakai skema JSON di app/schemas/).
 */
object Migrations {

    /** v2: budget bisa rollover (sisa/kelebihan dibawa ke periode berikutnya). */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE budgets ADD COLUMN rollover INTEGER NOT NULL DEFAULT 0")
        }
    }

    /** v3 (M4): goal, cicilan, KPR (+ periode bunga & prabayar), piutang & utang. Hanya tabel baru. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val tombstone = "`revision` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER"
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `goals` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `target_amount` INTEGER NOT NULL, " +
                    "`source` TEXT, `target_date` INTEGER, `revision` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
                    "`updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `goal_entries` (`id` TEXT NOT NULL, `goal_id` TEXT NOT NULL, `amount` INTEGER NOT NULL, " +
                    "`entered_on` INTEGER NOT NULL, $tombstone, PRIMARY KEY(`id`))",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_entries_goal_id` ON `goal_entries` (`goal_id`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `installments` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `provider` TEXT, " +
                    "`total_amount` INTEGER NOT NULL, `monthly_installment` INTEGER NOT NULL, `remaining_balance` INTEGER NOT NULL, " +
                    "`remaining_months` INTEGER NOT NULL, `first_payment_month` INTEGER NOT NULL, `due_day` INTEGER, " +
                    "`tenor_months` INTEGER NOT NULL, `paid_months` TEXT NOT NULL, $tombstone, PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `mortgages` (`id` TEXT NOT NULL, `property_name` TEXT NOT NULL, `bank_name` TEXT NOT NULL, " +
                    "`original_loan` INTEGER NOT NULL, `remaining_balance` INTEGER NOT NULL, `interest_rate_bps` INTEGER NOT NULL, " +
                    "`tenor_months` INTEGER NOT NULL, `monthly_installment` INTEGER NOT NULL, `due_day` INTEGER, " +
                    "`payment_frequency` TEXT NOT NULL, `payment_credit_line_id` TEXT, `first_payment_month` INTEGER NOT NULL, " +
                    "`paid_months` TEXT NOT NULL, $tombstone, PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `mortgage_periods` (`id` TEXT NOT NULL, `mortgage_id` TEXT NOT NULL, " +
                    "`start_month` INTEGER NOT NULL, `end_month` INTEGER, `interest_rate_bps` INTEGER NOT NULL, $tombstone, PRIMARY KEY(`id`))",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_mortgage_periods_mortgage_id` ON `mortgage_periods` (`mortgage_id`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `mortgage_prepayments` (`id` TEXT NOT NULL, `mortgage_id` TEXT NOT NULL, " +
                    "`amount` INTEGER NOT NULL, `paid_on` INTEGER NOT NULL, `effect` TEXT NOT NULL, $tombstone, PRIMARY KEY(`id`))",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_mortgage_prepayments_mortgage_id` ON `mortgage_prepayments` (`mortgage_id`)")
            for ((table, nameColumn) in listOf("receivables" to "person", "borrowings" to "lender")) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `$table` (`id` TEXT NOT NULL, `$nameColumn` TEXT NOT NULL, `note` TEXT, " +
                        "`due_date` INTEGER, `remind_days_before` INTEGER, `exclude_from_net_worth` INTEGER NOT NULL, " +
                        "`revision` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, " +
                        "`deleted_at` INTEGER, PRIMARY KEY(`id`))",
                )
            }
            for ((table, parent) in listOf("receivable_events" to "receivable_id", "borrowing_events" to "borrowing_id")) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `$table` (`id` TEXT NOT NULL, `$parent` TEXT NOT NULL, `amount` INTEGER NOT NULL, " +
                        "`occurred_on` INTEGER NOT NULL, `note` TEXT, $tombstone, PRIMARY KEY(`id`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_${table}_$parent` ON `$table` (`$parent`)")
            }
        }
    }

    /** v4 (M5): catat otomatis dari notifikasi — transaksi tertunda, sumber app, kategori per merchant. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `pending_transactions` (`id` TEXT NOT NULL, `amount` INTEGER NOT NULL, `currency` TEXT NOT NULL, " +
                    "`merchant` TEXT, `raw_text` TEXT, `source` TEXT NOT NULL, `occurred_on` INTEGER NOT NULL, `type` TEXT NOT NULL, " +
                    "`card_last4` TEXT, `credit_line_id` TEXT, `category` TEXT, `posted_at` INTEGER NOT NULL, `dedupe_key` TEXT NOT NULL, " +
                    "`needs_check` INTEGER NOT NULL, `possible_duplicate` INTEGER NOT NULL, `revision` INTEGER NOT NULL, " +
                    "`updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, PRIMARY KEY(`id`))",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_transactions_dedupe_key` ON `pending_transactions` (`dedupe_key`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_transactions_posted_at` ON `pending_transactions` (`posted_at`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `automation_sources` (`package` TEXT NOT NULL, `label` TEXT NOT NULL, `enabled` INTEGER NOT NULL, " +
                    "`default_credit_line_id` TEXT, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`package`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `merchant_categories` (`merchant_key` TEXT NOT NULL, `category_key` TEXT NOT NULL, " +
                    "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`merchant_key`))",
            )
        }
    }

    /** v5: kategori buatan pengguna + pengaturan kategori bawaan. Hanya tabel baru. */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `categories` (`key` TEXT NOT NULL, `type` TEXT NOT NULL, `name` TEXT, `icon` TEXT, " +
                    "`color` TEXT, `sort_order` INTEGER NOT NULL, `hidden` INTEGER NOT NULL, `revision` INTEGER NOT NULL, " +
                    "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, PRIMARY KEY(`key`))",
            )
        }
    }

    val ALL = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
}
