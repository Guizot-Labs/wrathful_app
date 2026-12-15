package com.rinaldi.wrathful.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.rinaldi.wrathful.core.model.EntryType
import java.time.Instant

/**
 * v5: kategori transaksi. Baris dengan key kategori bawaan = pengaturan pengguna untuk kategori
 * itu (nama/ikon/warna/urutan/sembunyi); key lain = kategori buatan pengguna. Kategori bawaan
 * tanpa baris memakai nilai awalnya.
 */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val key: String,
    val type: EntryType,
    /** null = nama bawaan. */
    val name: String? = null,
    val icon: String? = null,
    val color: String? = null,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    val hidden: Boolean = false,
    val revision: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
)
