package com.rinaldi.wrathful.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.rinaldi.wrathful.data.db.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE deleted_at IS NULL")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE deleted_at IS NULL")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE `key` = :key")
    suspend fun get(key: String): CategoryEntity?

    @Upsert suspend fun upsert(item: CategoryEntity)

    @Upsert suspend fun upsertAll(items: List<CategoryEntity>)

    @Query("UPDATE categories SET deleted_at = :now, updated_at = :now, revision = revision + 1 WHERE `key` = :key AND deleted_at IS NULL")
    suspend fun softDelete(key: String, now: Instant)

    /** Jumlah data yang masih memakai kategori ini (transaksi, tagihan, budget). */
    @Query(
        """SELECT (SELECT COUNT(*) FROM spending_entries WHERE category = :key AND deleted_at IS NULL)
             + (SELECT COUNT(*) FROM bills WHERE category = :key AND deleted_at IS NULL)
             + (SELECT COUNT(*) FROM budgets WHERE category_key = :key AND deleted_at IS NULL)""",
    )
    suspend fun usageCount(key: String): Int

    // ---- Pindahkan data saat kategori dihapus ----

    @Query("UPDATE spending_entries SET category = :to, updated_at = :now, revision = revision + 1 WHERE category = :from AND deleted_at IS NULL")
    suspend fun moveEntries(from: String, to: String, now: Instant)

    @Query("UPDATE bills SET category = :to, updated_at = :now, revision = revision + 1 WHERE category = :from AND deleted_at IS NULL")
    suspend fun moveBills(from: String, to: String, now: Instant)

    @Query("UPDATE pending_transactions SET category = :to, updated_at = :now, revision = revision + 1 WHERE category = :from AND deleted_at IS NULL")
    suspend fun movePending(from: String, to: String, now: Instant)

    @Query("UPDATE merchant_categories SET category_key = :to, updated_at = :now WHERE category_key = :from")
    suspend fun moveMerchants(from: String, to: String, now: Instant)
}
