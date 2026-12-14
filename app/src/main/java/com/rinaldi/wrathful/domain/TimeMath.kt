package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.BillFrequency
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class Period(val start: LocalDate, val endInclusive: LocalDate) {
    operator fun contains(date: LocalDate): Boolean = date >= start && date <= endInclusive
    val lengthDays: Int get() = (ChronoUnit.DAYS.between(start, endInclusive) + 1).toInt()
}

/**
 * Siklus budget (aturan bisnis #1). [startDay] = 1 → bulan kalender; selain itu periode
 * dimulai di tanggal gajian. Tanggal yang tidak ada di bulan pendek (mis. 31 di Februari)
 * jatuh ke hari terakhir bulan itu.
 */
object BudgetCycle {

    fun startIn(month: YearMonth, startDay: Int): LocalDate =
        month.atDay(startDay.coerceIn(1, 31).coerceAtMost(month.lengthOfMonth()))

    fun periodStartingIn(month: YearMonth, startDay: Int): Period {
        val start = startIn(month, startDay)
        val nextStart = startIn(month.plusMonths(1), startDay)
        return Period(start, nextStart.minusDays(1))
    }

    fun periodContaining(date: LocalDate, startDay: Int): Period {
        val month = YearMonth.from(date)
        val startThisMonth = startIn(month, startDay)
        return if (date >= startThisMonth) periodStartingIn(month, startDay)
        else periodStartingIn(month.minusMonths(1), startDay)
    }

    /** Termasuk hari ini. 0 kalau periode sudah lewat. */
    fun daysLeft(period: Period, today: LocalDate): Int = when {
        today > period.endInclusive -> 0
        today < period.start -> period.lengthDays
        else -> (ChronoUnit.DAYS.between(today, period.endInclusive) + 1).toInt()
    }

    /** Porsi periode yang sudah dilalui (hari ini dihitung selesai) — penanda "hari ini" di progress bar. */
    fun elapsedFraction(period: Period, today: LocalDate): Float {
        val left = daysLeft(period, today)
        return ((period.lengthDays - left + 1).coerceIn(0, period.lengthDays)).toFloat() / period.lengthDays
    }
}

object SafeToSpend {
    /**
     * Aturan bisnis #6: (sisa budget − tagihan mendatang) ÷ hari tersisa. Tidak pernah negatif:
     * kalau budget sudah habis, jawabannya 0, bukan angka minus yang membingungkan.
     */
    fun perDay(budget: Long, spent: Long, upcomingBills: Long, daysLeft: Int): Long {
        if (daysLeft <= 0) return 0
        val free = budget - spent - upcomingBills
        return if (free <= 0) 0 else free / daysLeft
    }
}

object LocalDates {
    /** Tanggal lokal pengguna untuk sebuah instant — transaksi 23:59 tetap di hari yang sama. */
    fun of(instant: Instant, zone: ZoneId): LocalDate = instant.atZone(zone).toLocalDate()
}

/** Jadwal tagihan berulang. [dueDay]: tanggal 1–31 (bulanan/tahunan) atau 1–7 = Senin–Minggu (mingguan). */
data class BillSchedule(val frequency: BillFrequency, val dueDay: Int, val dueMonth: Int? = null) {

    /** Tanggal jatuh tempo berikutnya, mulai dari [from] (inklusif). */
    fun nextDue(from: LocalDate): LocalDate = when (frequency) {
        BillFrequency.Weekly -> from.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(dueDay.coerceIn(1, 7))))
        BillFrequency.Monthly -> {
            val thisMonth = BudgetCycle.startIn(YearMonth.from(from), dueDay)
            if (thisMonth >= from) thisMonth else BudgetCycle.startIn(YearMonth.from(from).plusMonths(1), dueDay)
        }
        BillFrequency.Yearly -> {
            val month = (dueMonth ?: 1).coerceIn(1, 12)
            val thisYear = BudgetCycle.startIn(YearMonth.of(from.year, month), dueDay)
            if (thisYear >= from) thisYear else BudgetCycle.startIn(YearMonth.of(from.year + 1, month), dueDay)
        }
    }

    /** Semua tanggal jatuh tempo di dalam [month]. */
    fun occurrencesIn(month: YearMonth): List<LocalDate> = when (frequency) {
        BillFrequency.Monthly -> listOf(BudgetCycle.startIn(month, dueDay))
        BillFrequency.Yearly -> if (month.monthValue == (dueMonth ?: 1)) listOf(BudgetCycle.startIn(month, dueDay)) else emptyList()
        BillFrequency.Weekly -> {
            val dow = DayOfWeek.of(dueDay.coerceIn(1, 7))
            generateSequence(month.atDay(1).with(TemporalAdjusters.nextOrSame(dow))) { it.plusWeeks(1) }
                .takeWhile { YearMonth.from(it) == month }
                .toList()
        }
    }

    /** Kunci periode untuk paidPeriods (aturan bisnis #3): lunas dicatat per periode, bukan boolean. */
    fun periodKey(due: LocalDate): String = when (frequency) {
        BillFrequency.Monthly -> YearMonth.from(due).toString()
        BillFrequency.Yearly -> due.year.toString()
        BillFrequency.Weekly -> due.toString()
    }

    /**
     * Status tagihan untuk [month]. Fokus = kemunculan pertama yang belum lunas (bisa sudah lewat
     * = terlambat); kalau semua kemunculan bulan ini lunas, fokus = yang terakhir (bisa dibatalkan);
     * kalau bulan ini tidak ada jadwal (tahunan), fokus = jatuh tempo berikutnya.
     */
    fun statusIn(month: YearMonth, paid: Collection<String>, today: LocalDate): BillMonthStatus {
        val occ = occurrencesIn(month)
        val paidDates = occ.filter { periodKey(it) in paid }
        val unpaidDates = occ - paidDates.toSet()
        val focus = unpaidDates.firstOrNull() ?: occ.lastOrNull() ?: nextDue(today)
        return BillMonthStatus(
            focus = focus,
            focusKey = periodKey(focus),
            focusPaid = periodKey(focus) in paid,
            dueThisMonth = occ.size,
            unpaidThisMonth = unpaidDates.size,
        )
    }
}

data class BillMonthStatus(
    val focus: LocalDate,
    val focusKey: String,
    val focusPaid: Boolean,
    val dueThisMonth: Int,
    val unpaidThisMonth: Int,
)
