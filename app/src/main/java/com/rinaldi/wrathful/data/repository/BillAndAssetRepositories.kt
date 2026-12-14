package com.rinaldi.wrathful.data.repository

import com.rinaldi.wrathful.core.model.AssetCategory
import com.rinaldi.wrathful.core.model.BillFrequency
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.AssetEntity
import com.rinaldi.wrathful.data.db.entity.BillEntity
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

data class BillInput(
    val id: String?,
    val name: String,
    val amount: Long,
    val category: String,
    val frequency: BillFrequency,
    val dueDay: Int,
    val dueMonth: Int?,
    val autoDebit: Boolean,
    val paymentCardId: String?,
)

@Singleton
class BillRepository @Inject constructor(db: WrathfulDatabase, private val clock: Clock) {
    private val dao = db.billDao()

    val bills: Flow<List<BillEntity>> = dao.observeAll()

    suspend fun get(id: String): BillEntity? = dao.get(id)

    suspend fun save(input: BillInput): String {
        val existing = input.id?.let { dao.get(it) }
        val id = existing?.id ?: newId()
        dao.upsert(
            BillEntity(
                id = id,
                name = input.name.trim(),
                amount = input.amount,
                category = input.category,
                platform = existing?.platform,
                frequency = input.frequency,
                dueDay = input.dueDay,
                dueMonth = if (input.frequency == BillFrequency.Yearly) input.dueMonth else null,
                autoDebit = input.autoDebit && input.paymentCardId != null,
                paymentCreditLineId = input.paymentCardId,
                // Riwayat lunas dipertahankan saat diedit.
                paidPeriods = existing?.paidPeriods ?: emptyList(),
                revision = (existing?.revision ?: -1) + 1,
                updatedAt = clock.instant(),
            ),
        )
        return id
    }

    suspend fun delete(id: String) = dao.softDelete(id, clock.instant())

    /**
     * Tandai/batalkan lunas untuk satu periode (aturan bisnis #3). Periode lain tidak tersentuh,
     * jadi keterlambatan bulan lalu tetap tercatat saat bulan baru dimulai.
     */
    suspend fun setPaid(billId: String, periodKey: String, paid: Boolean) {
        val bill = dao.get(billId) ?: return
        val periods = if (paid) (bill.paidPeriods + periodKey).distinct().sorted() else bill.paidPeriods - periodKey
        if (periods == bill.paidPeriods) return
        dao.upsert(bill.copy(paidPeriods = periods, revision = bill.revision + 1, updatedAt = clock.instant()))
    }
}

data class AssetInput(
    val id: String?,
    val name: String,
    val category: AssetCategory,
    val value: Long,
    val notes: String?,
)

@Singleton
class AssetRepository @Inject constructor(db: WrathfulDatabase, private val clock: Clock) {
    private val dao = db.assetDao()

    val assets: Flow<List<AssetEntity>> = dao.observeAll()

    suspend fun get(id: String): AssetEntity? = dao.get(id)

    suspend fun save(input: AssetInput): String {
        val existing = input.id?.let { dao.get(it) }
        val id = existing?.id ?: newId()
        dao.upsert(
            AssetEntity(
                id = id,
                name = input.name.trim(),
                category = input.category,
                value = input.value,
                notes = input.notes?.trim()?.ifEmpty { null },
                revision = (existing?.revision ?: -1) + 1,
                updatedAt = clock.instant(),
            ),
        )
        return id
    }

    suspend fun delete(id: String) = dao.softDelete(id, clock.instant())
}
