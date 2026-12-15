package com.rinaldi.wrathful.data.repository

import androidx.room.withTransaction
import com.rinaldi.wrathful.core.model.Categories
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.AutomationSourceEntity
import com.rinaldi.wrathful.data.db.entity.MerchantCategoryEntity
import com.rinaldi.wrathful.data.db.entity.PendingTransactionEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.domain.NotificationParser
import com.rinaldi.wrathful.domain.ParseResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Siap disimpan tanpa diubah: bacaan yakin, bukan kemungkinan duplikat, dan kategori sudah diketahui. */
val PendingTransactionEntity.isReady: Boolean get() = !needsCheck && !possibleDuplicate && category != null

@Singleton
class AutomationRepository @Inject constructor(
    private val db: WrathfulDatabase,
    private val spending: SpendingRepository,
    private val preferences: UserPreferencesRepository,
    private val categories: CategoryRepository,
    private val clock: Clock,
) {
    private val dao = db.automationDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val pending: Flow<List<PendingTransactionEntity>> = dao.observePending()
    val pendingCount: Flow<Int> = dao.observePendingCount()
    val sources: Flow<List<AutomationSourceEntity>> = dao.observeSources()

    /**
     * Cache paket aktif: listener menerima notifikasi SEMUA app, jadi pengecekan ini harus murah dan
     * terjadi sebelum isi notifikasi dibaca. null = belum termuat dari database.
     */
    private val enabled: StateFlow<Set<String>?> = dao.observeSources()
        .map { list -> list.filter { it.enabled }.mapTo(HashSet()) { it.packageName } }
        .stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun isEnabled(packageName: String): Boolean =
        packageName in (enabled.value ?: enabled.filterNotNull().first())

    /**
     * Baca satu notifikasi dan simpan sebagai transaksi tertunda. Mengembalikan null kalau diabaikan
     * (OTP, promo, gagal, tanpa nominal). Tidak pernah menyimpan transaksi langsung.
     */
    suspend fun ingest(packageName: String, title: String?, text: String?, postedAt: Instant): PendingTransactionEntity? {
        val parsed = NotificationParser.parse(title, text) as? ParseResult.Parsed ?: return null
        val main = preferences.preferences.first().mainCurrency
        val source = dao.getSource(packageName)
        val cards = db.cardDao().observeCards().first()
        // Kartu dari 4 digit di teks; kalau tidak ada/tidak cocok, kartu default sumber (hanya untuk pengeluaran).
        val card = parsed.cardLast4?.let { last4 -> cards.firstOrNull { it.last4 == last4 } }
            ?: source?.defaultCreditLineId?.takeIf { id -> parsed.type == EntryType.Expense && cards.any { it.id == id } }
                ?.let { id -> cards.first { it.id == id } }
        val known = categories.current()
        val category = parsed.merchant?.let { dao.categoryFor(NotificationParser.merchantKey(it)) }
            ?.takeIf { known.typeOf(it) == parsed.type }
        val dedupeKey = listOf(packageName, parsed.amount.toString(), parsed.merchant?.let(NotificationParser::merchantKey).orEmpty()).joinToString("|")
        val duplicate = dao.countSimilarSince(dedupeKey, postedAt.minus(DUPLICATE_WINDOW)) > 0
        val zone: ZoneId = clock.zone
        val item = PendingTransactionEntity(
            id = newId(),
            amount = parsed.amount,
            currency = parsed.currency.code,
            merchant = parsed.merchant,
            rawText = listOfNotNull(title, text).joinToString("\n"),
            source = packageName,
            occurredOn = postedAt.atZone(zone).toLocalDate(),
            type = parsed.type,
            cardLast4 = parsed.cardLast4,
            creditLineId = card?.id,
            category = category,
            postedAt = postedAt,
            dedupeKey = dedupeKey,
            // Notifikasi rupiah sementara mata uang utama bukan IDR: nominal perlu dicek.
            needsCheck = parsed.needsCheck || parsed.currency != main,
            possibleDuplicate = duplicate,
            updatedAt = clock.instant(),
        )
        dao.upsertPending(item)
        return item
    }

    /**
     * Konfirmasi: tulis entri Belanja (kartu berlimit ikut terpotong lewat [SpendingRepository.save]),
     * ingat kategori merchant, lalu tutup transaksi tertunda dan hapus teks aslinya.
     */
    suspend fun confirm(id: String, category: String? = null): String? = db.withTransaction {
        val p = dao.getPending(id) ?: return@withTransaction null
        val known = categories.current()
        val chosen = (category ?: p.category)?.takeIf { known.typeOf(it) == p.type } ?: Categories.fallback(p.type)
        val entryId = spending.save(
            EntryInput(null, p.type, p.amount, chosen, p.merchant, p.occurredOn, p.creditLineId.takeIf { p.type == EntryType.Expense }),
        )
        p.merchant?.let { learnCategory(it, chosen) }
        dao.resolve(id, clock.instant())
        entryId
    }

    /** Simpan semua yang [isReady]; mengembalikan jumlah yang tersimpan. */
    suspend fun confirmAllReady(): Int {
        val ready = pending.first().filter { it.isReady }
        ready.forEach { confirm(it.id) }
        return ready.size
    }

    /** Dipanggil form Belanja setelah transaksi tertunda diubah lalu disimpan pengguna. */
    suspend fun completeFromForm(id: String, merchant: String?, category: String) {
        val p = dao.getPending(id) ?: return
        (merchant?.takeIf { it.isNotBlank() } ?: p.merchant)?.let { learnCategory(it, category) }
        dao.resolve(id, clock.instant())
    }

    /** Kategori dipilih di kotak konfirmasi (belum disimpan sebagai transaksi). */
    suspend fun setCategory(id: String, category: String) {
        val p = dao.getPending(id) ?: return
        val type = categories.current().typeOf(category) ?: return
        dao.upsertPending(p.copy(category = category, type = type, revision = p.revision + 1, updatedAt = clock.instant()))
    }

    suspend fun dismiss(id: String) = dao.resolve(id, clock.instant())

    suspend fun undoDismiss(id: String) = dao.restore(id, clock.instant())

    suspend fun getPending(id: String) = dao.getPending(id)

    private suspend fun learnCategory(merchant: String, category: String) {
        val key = NotificationParser.merchantKey(merchant)
        if (key.isNotEmpty()) dao.upsertMerchantCategory(MerchantCategoryEntity(key, category, clock.instant()))
    }

    // ---- Sumber ----

    suspend fun setSource(packageName: String, label: String, enabled: Boolean) {
        val existing = dao.getSource(packageName)
        dao.upsertSource(
            existing?.copy(label = label, enabled = enabled, updatedAt = clock.instant())
                ?: AutomationSourceEntity(packageName, label, enabled, updatedAt = clock.instant()),
        )
    }

    suspend fun setDefaultCard(packageName: String, cardId: String?) {
        val existing = dao.getSource(packageName) ?: return
        dao.upsertSource(existing.copy(defaultCreditLineId = cardId, updatedAt = clock.instant()))
    }

    suspend fun removeSource(packageName: String) = dao.deleteSource(packageName)

    companion object {
        /** Notifikasi sama dalam rentang ini ditandai "mungkin duplikat" (bank sering mengirim dua kali). */
        val DUPLICATE_WINDOW: Duration = Duration.ofMinutes(10)

        /** Notifikasi uji via `adb shell cmd notification post` datang dari paket ini (build debug saja). */
        const val SHELL_PACKAGE = "com.android.shell"
    }
}
