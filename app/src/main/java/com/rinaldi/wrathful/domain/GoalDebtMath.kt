package com.rinaldi.wrathful.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class GoalProgress(
    val saved: Long,
    val target: Long,
    /** Rata-rata setoran bersih per bulan dalam 3 bulan terakhir. */
    val monthlyAverage: Long,
    /** Perkiraan bulan tercapai dari [monthlyAverage]; null kalau belum ada setoran atau sudah tercapai. */
    val eta: YearMonth?,
    /** Yang perlu disisihkan per bulan untuk mencapai target tepat waktu; null tanpa tanggal target. */
    val perMonthNeeded: Long?,
) {
    val remaining: Long get() = (target - saved).coerceAtLeast(0)
    val reached: Boolean get() = target in 1..saved
    val fraction: Float get() = if (target <= 0) 0f else (saved.toFloat() / target).coerceIn(0f, 1f)
}

object GoalMath {
    const val AVERAGE_MONTHS = 3L

    fun progress(target: Long, entries: List<Pair<LocalDate, Long>>, today: LocalDate, targetDate: LocalDate? = null): GoalProgress {
        val saved = entries.sumOf { it.second }
        val since = today.minusMonths(AVERAGE_MONTHS)
        val average = entries.filter { it.first > since && it.first <= today }.sumOf { it.second } / AVERAGE_MONTHS
        val remaining = (target - saved).coerceAtLeast(0)
        val eta = if (remaining > 0 && average > 0) YearMonth.from(today).plusMonths(ceilDiv(remaining, average)) else null
        val needed = targetDate?.takeIf { remaining > 0 }?.let { date ->
            val months = ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(date)).coerceAtLeast(1)
            ceilDiv(remaining, months)
        }
        return GoalProgress(saved, target, average.coerceAtLeast(0), eta, needed)
    }

    private fun ceilDiv(a: Long, b: Long): Long = (a + b - 1) / b
}

/** Ringkasan satu piutang/utang dari daftar event bertanda (+ bertambah, − dibayar). */
data class DebtBalance(val principal: Long, val repaid: Long) {
    /** Sisa yang belum kembali/dibayar. Tidak pernah negatif (bayar lebih dianggap lunas). */
    val outstanding: Long get() = (principal - repaid).coerceAtLeast(0)
    val settled: Boolean get() = principal > 0 && outstanding == 0L
    val fraction: Float get() = if (principal <= 0) 0f else (repaid.toFloat() / principal).coerceIn(0f, 1f)
}

object DebtMath {
    fun balance(amounts: List<Long>): DebtBalance =
        DebtBalance(principal = amounts.filter { it > 0 }.sum(), repaid = -amounts.filter { it < 0 }.sum())

    /** Chip "Separuh": dibulatkan ke atas supaya dua kali separuh pasti melunasi. */
    fun half(outstanding: Long): Long = (outstanding + 1) / 2

    /**
     * Pengingat jatuh tempo: pada hari H−[remindDaysBefore] dan pada hari H. Tanpa pengaturan → hanya hari H.
     * Yang sudah lunas atau tanpa tanggal tidak pernah diingatkan.
     */
    fun shouldRemind(dueDate: LocalDate?, remindDaysBefore: Int?, settled: Boolean, today: LocalDate): Boolean {
        if (settled || dueDate == null) return false
        val daysUntil = ChronoUnit.DAYS.between(today, dueDate)
        return daysUntil == 0L || (remindDaysBefore != null && remindDaysBefore > 0 && daysUntil == remindDaysBefore.toLong())
    }
}
