package com.rinaldi.wrathful.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.rinaldi.wrathful.data.db.entity.AutomationSourceEntity
import com.rinaldi.wrathful.data.db.entity.MerchantCategoryEntity
import com.rinaldi.wrathful.data.db.entity.PendingTransactionEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface AutomationDao {
    @Query("SELECT * FROM pending_transactions WHERE deleted_at IS NULL ORDER BY posted_at DESC")
    fun observePending(): Flow<List<PendingTransactionEntity>>

    @Query("SELECT COUNT(*) FROM pending_transactions WHERE deleted_at IS NULL")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM pending_transactions WHERE id = :id AND deleted_at IS NULL")
    suspend fun getPending(id: String): PendingTransactionEntity?

    /** Termasuk yang sudah dikonfirmasi: transaksi yang sama tidak boleh muncul dua kali. */
    @Query("SELECT COUNT(*) FROM pending_transactions WHERE dedupe_key = :key AND posted_at >= :since")
    suspend fun countSimilarSince(key: String, since: Instant): Int

    @Upsert suspend fun upsertPending(item: PendingTransactionEntity)

    /** Selesai (dikonfirmasi/diabaikan): tombstone + teks asli dihapus. */
    @Query("UPDATE pending_transactions SET deleted_at = :now, updated_at = :now, raw_text = NULL, revision = revision + 1 WHERE id = :id AND deleted_at IS NULL")
    suspend fun resolve(id: String, now: Instant)

    /** Batalkan "abaikan" (snackbar). Teks asli sudah terhapus dan tidak kembali. */
    @Query("UPDATE pending_transactions SET deleted_at = NULL, updated_at = :now, revision = revision + 1 WHERE id = :id")
    suspend fun restore(id: String, now: Instant)

    @Query("SELECT * FROM automation_sources ORDER BY label")
    fun observeSources(): Flow<List<AutomationSourceEntity>>

    @Query("SELECT * FROM automation_sources WHERE `package` = :packageName")
    suspend fun getSource(packageName: String): AutomationSourceEntity?

    @Upsert suspend fun upsertSource(item: AutomationSourceEntity)

    @Query("DELETE FROM automation_sources WHERE `package` = :packageName")
    suspend fun deleteSource(packageName: String)

    @Query("SELECT category_key FROM merchant_categories WHERE merchant_key = :key")
    suspend fun categoryFor(key: String): String?

    @Upsert suspend fun upsertMerchantCategory(item: MerchantCategoryEntity)
}
