package com.rinaldi.wrathful.data.repository

import androidx.room.withTransaction
import com.rinaldi.wrathful.core.model.Categories
import com.rinaldi.wrathful.core.model.CategorySetting
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Isian form kategori. [key] null = kategori baru. */
data class CategoryInput(
    val key: String?,
    val type: EntryType,
    val name: String,
    val icon: String,
    val color: String,
)

private fun CategoryEntity.toSetting() = CategorySetting(key, type, name, icon, color, sortOrder, hidden)

@Singleton
class CategoryRepository @Inject constructor(
    private val db: WrathfulDatabase,
    private val clock: Clock,
) {
    private val dao = db.categoryDao()

    val categories: Flow<Categories> = dao.observeAll().map { rows -> Categories.from(rows.map { it.toSetting() }) }

    suspend fun current(): Categories = categories.first()

    /** Simpan kategori baru atau perubahan nama/ikon/warna; mengembalikan key-nya. */
    suspend fun save(input: CategoryInput): String = db.withTransaction {
        val now = clock.instant()
        val all = current()
        val existingInfo = input.key?.let { k -> all.all.firstOrNull { it.key == k } }
        val key = existingInfo?.key ?: "u_${newId()}"
        val row = dao.get(key)
        // Nama bawaan yang tidak diubah tetap null supaya ikut berganti bahasa.
        val name = input.name.trim().takeIf { it.isNotEmpty() }
        dao.upsert(
            CategoryEntity(
                key = key,
                type = existingInfo?.type ?: input.type,
                name = name,
                icon = input.icon,
                color = input.color,
                sortOrder = existingInfo?.sortOrder ?: ((all.ofType(input.type).maxOfOrNull { it.sortOrder } ?: 0) + 1),
                hidden = existingInfo?.hidden ?: false,
                revision = (row?.revision ?: -1) + 1,
                createdAt = row?.createdAt ?: now,
                updatedAt = now,
                deletedAt = null,
            ),
        )
        key
    }

    /** Kembalikan kategori bawaan ke nama/ikon/warna awalnya (urutan dan status sembunyi tetap). */
    suspend fun resetBuiltin(key: String) {
        val row = dao.get(key) ?: return
        dao.upsert(row.copy(name = null, icon = null, color = null, revision = row.revision + 1, updatedAt = clock.instant()))
    }

    suspend fun setHidden(key: String, hidden: Boolean) = db.withTransaction {
        val info = current().all.firstOrNull { it.key == key } ?: return@withTransaction
        upsertSetting(key, info.type, info.sortOrder) { it.copy(hidden = hidden) }
    }

    /** Simpan urutan baru untuk satu jenis ([keys] = semua key jenis itu, urut). */
    suspend fun reorder(type: EntryType, keys: List<String>) = db.withTransaction {
        keys.forEachIndexed { index, key -> upsertSetting(key, type, index) { it.copy(sortOrder = index) } }
    }

    suspend fun usageCount(key: String): Int = dao.usageCount(key)

    /**
     * Hapus kategori buatan pengguna. Transaksi, tagihan, transaksi tertunda, dan riwayat merchant
     * dipindah ke [replacement]; budget digabung ke budget [replacement] di bulan yang sama.
     */
    suspend fun delete(key: String, replacement: String) = db.withTransaction {
        val all = current()
        val info = all.all.firstOrNull { it.key == key } ?: return@withTransaction
        require(info.isCustom) { "Kategori bawaan tidak bisa dihapus" }
        require(replacement != key && all.typeOf(replacement) == info.type) { "Pengganti harus kategori lain dengan jenis yang sama" }
        val now = clock.instant()
        dao.moveEntries(key, replacement, now)
        dao.moveBills(key, replacement, now)
        dao.movePending(key, replacement, now)
        dao.moveMerchants(key, replacement, now)
        val budgets = db.budgetDao()
        budgets.getByCategory(key).forEach { b ->
            val target = budgets.find(b.month, replacement)
            if (target == null) {
                budgets.upsert(b.copy(categoryKey = replacement, revision = b.revision + 1, updatedAt = now))
            } else {
                budgets.upsert(target.copy(amount = target.amount + b.amount, revision = target.revision + 1, updatedAt = now))
                budgets.softDelete(b.id, now)
            }
        }
        dao.softDelete(key, now)
    }

    private suspend fun upsertSetting(key: String, type: EntryType, sortOrder: Int, change: (CategoryEntity) -> CategoryEntity) {
        val now = clock.instant()
        val row = dao.get(key)?.takeIf { it.deletedAt == null }
            ?: CategoryEntity(key = key, type = type, sortOrder = sortOrder, revision = -1, createdAt = now, updatedAt = now)
        dao.upsert(change(row).copy(revision = row.revision + 1, updatedAt = now))
    }
}
