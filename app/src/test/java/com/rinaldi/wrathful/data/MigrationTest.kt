package com.rinaldi.wrathful.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.rinaldi.wrathful.data.db.Migrations
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Data pengguna v1 (M1) harus selamat setelah naik ke v2 — tanpa destructive fallback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), WrathfulDatabase::class.java)

    @Test fun `migrasi 1 ke 2 mempertahankan budget dan menambah rollover false`() {
        helper.createDatabase(DB, 1).use { db ->
            db.execSQL("INSERT INTO budgets (id, category_key, amount, month, revision, updated_at, deleted_at) VALUES ('b1', 'food', 1500000, 20819, 0, 0, NULL)")
            db.execSQL("INSERT INTO assets (id, name, category, value, notes, revision, updated_at, deleted_at) VALUES ('a1', 'Tabungan', 'savings', 10000000, NULL, 0, 0, NULL)")
        }
        helper.runMigrationsAndValidate(DB, 2, true, *Migrations.ALL).use { db ->
            db.query("SELECT amount, rollover FROM budgets WHERE id = 'b1'").use {
                it.moveToFirst()
                assertEquals(1_500_000L, it.getLong(0))
                assertEquals(0, it.getInt(1))
            }
            db.query("SELECT COUNT(*) FROM assets").use {
                it.moveToFirst()
                assertEquals(1, it.getInt(0))
            }
        }
    }

    @Test fun `migrasi 2 ke 3 menambah tabel M4 tanpa menyentuh data lama`() {
        helper.createDatabase(DB, 2).use { db ->
            db.execSQL("INSERT INTO budgets (id, category_key, amount, month, rollover, revision, updated_at, deleted_at) VALUES ('b1', 'food', 1500000, 20819, 1, 0, 0, NULL)")
            db.execSQL("INSERT INTO bills (id, name, amount, category, platform, frequency, due_day, due_month, auto_debit, payment_credit_line_id, paid_periods, revision, updated_at, deleted_at) VALUES ('x', 'Internet', 385000, 'utilities', NULL, 'monthly', 20, NULL, 0, NULL, '[\"2027-01\"]', 0, 0, NULL)")
        }
        // validateDroppedTables + skema v3 dicocokkan dengan 3.json (kolom, tipe, NOT NULL, index).
        helper.runMigrationsAndValidate(DB, 3, true, *Migrations.ALL).use { db ->
            db.query("SELECT rollover FROM budgets WHERE id = 'b1'").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
            db.query("SELECT paid_periods FROM bills WHERE id = 'x'").use { it.moveToFirst(); assertEquals("[\"2027-01\"]", it.getString(0)) }
            db.execSQL("INSERT INTO goals (id, name, target_amount, source, target_date, revision, created_at, updated_at, deleted_at) VALUES ('g', 'Dana', 100, NULL, NULL, 0, 0, 0, NULL)")
            db.query("SELECT COUNT(*) FROM goals").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        }
    }

    @Test fun `migrasi 3 ke 4 menambah tabel catat otomatis tanpa menyentuh data M4`() {
        helper.createDatabase(DB, 3).use { db ->
            db.execSQL("INSERT INTO goals (id, name, target_amount, source, target_date, revision, created_at, updated_at, deleted_at) VALUES ('g', 'Dana', 100, NULL, NULL, 0, 0, 0, NULL)")
        }
        helper.runMigrationsAndValidate(DB, 4, true, *Migrations.ALL).use { db ->
            db.query("SELECT COUNT(*) FROM goals").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
            db.execSQL("INSERT INTO automation_sources (`package`, label, enabled, default_credit_line_id, updated_at) VALUES ('com.bca', 'BCA', 1, NULL, 0)")
            db.query("SELECT COUNT(*) FROM pending_transactions").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        }
    }

    @Test fun `migrasi 4 ke 5 menambah tabel kategori tanpa menyentuh transaksi`() {
        helper.createDatabase(DB, 4).use { db ->
            db.execSQL("INSERT INTO merchant_categories (merchant_key, category_key, updated_at) VALUES ('kopi', 'food', 0)")
        }
        helper.runMigrationsAndValidate(DB, 5, true, *Migrations.ALL).use { db ->
            db.query("SELECT category_key FROM merchant_categories").use { it.moveToFirst(); assertEquals("food", it.getString(0)) }
            db.execSQL("INSERT INTO categories (`key`, type, name, icon, color, sort_order, hidden, revision, created_at, updated_at, deleted_at) VALUES ('u_1', 'expense', 'Kopi', 'cafe', 'amber', 20, 0, 0, 0, 0, NULL)")
            db.query("SELECT COUNT(*) FROM categories").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        }
    }

    private companion object { const val DB = "migration-test" }
}
