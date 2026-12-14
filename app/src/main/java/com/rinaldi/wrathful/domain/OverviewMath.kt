package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.BillFrequency
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Hitungan tile Ringkasan. Fungsi murni supaya bisa dites tanpa database. */
object OverviewMath {

    /**
     * Total kumulatif per hari periode: indeks 0 = hari pertama. [upTo] membatasi panjang deret
     * (mis. sampai hari ini untuk periode berjalan); hari tanpa transaksi tetap muncul (datar).
     */
    fun cumulative(amounts: List<Pair<LocalDate, Long>>, start: LocalDate, days: Int, upTo: Int = days): List<Long> {
        val count = upTo.coerceIn(0, days)
        val perDay = LongArray(days)
        for ((date, amount) in amounts) {
            val i = ChronoUnit.DAYS.between(start, date).toInt()
            if (i in 0 until days) perDay[i] += amount
        }
        var running = 0L
        return List(count) { i -> running += perDay[i]; running }
    }

    /** Persentase pemasukan yang tidak terpakai; null tanpa pemasukan. Bisa negatif. */
    fun savingsRate(income: Long, expense: Long): Int? {
        if (income <= 0) return null
        return ((income - expense) * 100 / income).toInt()
    }

    /**
     * Perkiraan belanja akhir periode dengan laju harian rata-rata sejauh ini.
     * Periode yang sudah lewat ([elapsedDays] ≥ [totalDays]) = nilai aktual.
     */
    fun forecast(spent: Long, elapsedDays: Int, totalDays: Int): Long {
        if (elapsedDays <= 0 || totalDays <= 0) return spent
        if (elapsedDays >= totalDays) return spent
        return spent * totalDays / elapsedDays
    }

    /** Biaya per bulan dari tagihan berulang (tahunan dibagi 12, mingguan × 52 / 12). */
    fun monthlyEquivalent(frequency: BillFrequency, amount: Long): Long = when (frequency) {
        BillFrequency.Monthly -> amount
        BillFrequency.Yearly -> amount / 12
        BillFrequency.Weekly -> amount * 52 / 12
    }

    // ---------------------------------------------------------------- Urutan tile

    /**
     * Pengaturan tile tersimpan sebagai daftar key berurutan; yang disembunyikan diawali "-".
     * Key yang tidak dikenal dibuang; tile baru (belum ada di simpanan) ditambahkan di akhir, tampil.
     */
    fun decodeTiles(stored: List<String>, defaults: List<String>): List<Pair<String, Boolean>> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<Pair<String, Boolean>>()
        for (raw in stored) {
            val hidden = raw.startsWith("-")
            val key = raw.removePrefix("-")
            if (key in defaults && seen.add(key)) result += key to !hidden
        }
        defaults.filter { it !in seen }.forEach { result += it to true }
        return result
    }

    fun encodeTiles(tiles: List<Pair<String, Boolean>>): List<String> =
        tiles.map { (key, visible) -> if (visible) key else "-$key" }

    /**
     * Susun tile ke baris: tile penuh satu baris sendiri, dua tile setengah berdampingan. Tile
     * setengah yang tidak punya pasangan (diikuti tile penuh atau di akhir) melebar jadi penuh.
     */
    fun <T> rows(tiles: List<T>, isHalf: (T) -> Boolean): List<List<T>> {
        val rows = mutableListOf<List<T>>()
        var pending: T? = null
        for (t in tiles) {
            if (isHalf(t)) {
                val p = pending
                if (p == null) pending = t else { rows += listOf(p, t); pending = null }
            } else {
                pending?.let { rows += listOf(it) }
                pending = null
                rows += listOf(t)
            }
        }
        pending?.let { rows += listOf(it) }
        return rows
    }
}
