package com.rinaldi.wrathful.core.model

/**
 * Kategori transaksi yang tampil di app: kategori bawaan ([builtin] ≠ null, key = key enum
 * [Category]) atau buatan pengguna. Bawaan boleh diganti nama/ikon/warna dan disembunyikan, tapi
 * tidak dihapus; buatan pengguna boleh dihapus setelah datanya dipindah ke kategori lain.
 */
data class CategoryInfo(
    val key: String,
    val type: EntryType,
    /** Nama dari pengguna; null = nama bawaan (diterjemahkan sesuai bahasa). */
    val name: String?,
    /** Key ikon di `CategoryIcons`. */
    val icon: String,
    /** Key warna di `CategoryColors`. */
    val color: String,
    val builtin: Category?,
    val hidden: Boolean,
    val sortOrder: Int,
) {
    val isCustom: Boolean get() = builtin == null
}

/** Ikon dan warna awal kategori bawaan (key, bukan objek Compose, supaya bisa dites tanpa UI). */
val Category.defaultIcon: String
    get() = when (this) {
        Category.Food -> "restaurant"
        Category.Groceries -> "grocery"
        Category.Transport -> "train"
        Category.Shopping -> "shopping_bag"
        Category.Utilities -> "bolt"
        Category.Subscriptions -> "subscriptions"
        Category.Entertainment -> "movie"
        Category.Health -> "hospital"
        Category.Education -> "school"
        Category.Travel -> "flight"
        Category.Family -> "family"
        Category.Housing -> "home"
        Category.OtherExpense -> "more"
        Category.Salary -> "work"
        Category.Bonus -> "star"
        Category.Investment -> "trending_up"
        Category.Gift -> "gift"
        Category.OtherIncome -> "payments"
    }

val Category.defaultColor: String
    get() = when (this) {
        Category.Food -> "orange"
        Category.Groceries, Category.Salary, Category.Bonus, Category.OtherIncome -> "green"
        Category.Transport, Category.Education -> "blue"
        Category.Shopping, Category.Entertainment, Category.Gift -> "rose"
        Category.Utilities, Category.Family -> "amber"
        Category.Subscriptions -> "purple"
        Category.Health, Category.Travel, Category.Investment -> "teal"
        Category.Housing, Category.OtherExpense -> "slate"
    }

/** Pengaturan tersimpan untuk satu kategori (baris tabel `categories`). */
data class CategorySetting(
    val key: String,
    val type: EntryType,
    val name: String?,
    val icon: String?,
    val color: String?,
    val sortOrder: Int,
    val hidden: Boolean,
)

/** Daftar kategori lengkap (bawaan + buatan pengguna) dan pencarian per key. */
class Categories(val all: List<CategoryInfo>) {
    private val byKey = all.associateBy { it.key }

    /** Key tak dikenal (mis. dari impor lama) tampil sebagai "Lainnya" sesuai jenisnya. */
    operator fun get(key: String?): CategoryInfo = key?.let(byKey::get) ?: byKey.getValue(Category.OtherExpense.key)

    operator fun contains(key: String?): Boolean = key != null && key in byKey

    fun typeOf(key: String?): EntryType? = key?.let(byKey::get)?.type

    /** Pilihan untuk form: yang tidak disembunyikan, ditambah [keep] (pilihan saat ini) walau tersembunyi. */
    fun visible(type: EntryType, keep: String? = null): List<CategoryInfo> =
        all.filter { it.type == type && (!it.hidden || it.key == keep) }

    fun ofType(type: EntryType): List<CategoryInfo> = all.filter { it.type == type }

    /** Kategori pertama yang terlihat untuk [type] (default form). */
    fun first(type: EntryType): CategoryInfo = visible(type).firstOrNull() ?: get(fallback(type))

    companion object {
        fun fallback(type: EntryType): String = if (type == EntryType.Income) Category.OtherIncome.key else Category.OtherExpense.key

        /** Gabungkan kategori bawaan dengan pengaturan tersimpan; urut per jenis lalu [CategoryInfo.sortOrder]. */
        fun from(settings: List<CategorySetting>): Categories {
            val byKey = settings.associateBy { it.key }
            val builtins = Category.entries.map { c ->
                val s = byKey[c.key]
                CategoryInfo(
                    key = c.key,
                    type = c.type,
                    name = s?.name?.takeIf { it.isNotBlank() },
                    icon = s?.icon ?: c.defaultIcon,
                    color = s?.color ?: c.defaultColor,
                    builtin = c,
                    hidden = s?.hidden ?: false,
                    sortOrder = s?.sortOrder ?: c.ordinal,
                )
            }
            val builtinKeys = Category.entries.mapTo(HashSet()) { it.key }
            val custom = settings.filter { it.key !in builtinKeys }.map { s ->
                CategoryInfo(
                    key = s.key,
                    type = s.type,
                    name = s.name,
                    icon = s.icon ?: "label",
                    color = s.color ?: "slate",
                    builtin = null,
                    hidden = s.hidden,
                    sortOrder = s.sortOrder,
                )
            }
            return Categories((builtins + custom).sortedWith(compareBy({ it.type.ordinal }, { it.sortOrder })))
        }

        val Default: Categories = from(emptyList())
    }
}
