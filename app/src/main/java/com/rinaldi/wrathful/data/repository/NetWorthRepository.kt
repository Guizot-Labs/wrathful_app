package com.rinaldi.wrathful.data.repository

import com.rinaldi.wrathful.core.model.DebtKind
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.NetWorthSnapshotEntity
import com.rinaldi.wrathful.domain.NetWorth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Rincian kekayaan bersih (aturan bisnis #4) — dipakai hero Aset dan snapshot harian. */
data class NetWorthBreakdown(
    val assets: Long,
    val cardUsed: Long,
    /** Piutang yang ikut dihitung (bukan yang ditandai "tidak dihitung"). */
    val receivables: Long,
    val borrowings: Long,
    /** Sisa cicilan + sisa pokok KPR. */
    val loans: Long,
) {
    val total: Long get() = NetWorth.compute(assets, cardUsed, receivables, borrowings, loans)
}

@Singleton
class NetWorthRepository @Inject constructor(
    private val db: WrathfulDatabase,
    assets: AssetRepository,
    cards: CardRepository,
    loans: LoanRepository,
    debts: DebtRepository,
    private val clock: Clock,
) {
    val breakdown: Flow<NetWorthBreakdown> = combine(assets.assets, cards.wallet, loans.loans, debts.debts) { list, wallet, l, d ->
        NetWorthBreakdown(
            assets = list.sumOf { it.value },
            cardUsed = wallet.totalUsed,
            receivables = d.outstanding(DebtKind.Receivable, countedOnly = true),
            borrowings = d.outstanding(DebtKind.Borrowing, countedOnly = true),
            loans = l.totalRemaining,
        )
    }

    /** Kekayaan bersih saat ini, dihitung langsung dari data. */
    val current: Flow<Long> = breakdown.map { it.total }

    val snapshots: Flow<List<NetWorthSnapshotEntity>> = db.assetDao().observeSnapshots()

    /**
     * Simpan nilai hari ini. Satu snapshot per tanggal: dipanggil berkali-kali di hari yang sama
     * hanya memperbarui nilainya, jadi aman dijalankan dari Worker maupun saat app dibuka.
     */
    suspend fun takeSnapshot(): Long {
        val value = current.first()
        val today = LocalDate.now(clock)
        val dao = db.assetDao()
        val existing = dao.snapshotOn(today)
        if (existing?.value == value) return value
        dao.upsertSnapshot(
            NetWorthSnapshotEntity(
                id = existing?.id ?: "nw:$today",
                takenOn = today,
                value = value,
                revision = (existing?.revision ?: -1) + 1,
                updatedAt = clock.instant(),
            ),
        )
        return value
    }
}
