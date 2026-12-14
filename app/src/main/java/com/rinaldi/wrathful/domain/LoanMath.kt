package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.PrepaymentEffect
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** Kunci bulan untuk paid_months ("2027-01"). */
fun YearMonth.key(): String = toString()

/** Status pembayaran bulanan (cicilan atau KPR) pada satu titik waktu. */
data class LoanStatus(
    val paidCount: Int,
    val totalCount: Int,
    val remainingBalance: Long,
    /** Bulan angsuran pertama yang belum dibayar; null = lunas. */
    val nextMonth: YearMonth?,
    val nextDue: LocalDate?,
    val nextAmount: Long,
) {
    val remainingCount: Int get() = totalCount - paidCount
    val done: Boolean get() = nextMonth == null
}

object InstallmentMath {

    fun months(first: YearMonth, tenor: Int): List<YearMonth> = (0 until tenor.coerceAtLeast(0)).map { first.plusMonths(it.toLong()) }

    /** "Sudah dibayar N bulan" saat membuat/mengubah cicilan → N bulan pertama ditandai lunas. */
    fun firstPaid(first: YearMonth, count: Int): List<String> = months(first, count).map { it.key() }

    /** Jumlah bulan berurutan dari awal yang sudah lunas (untuk mengisi ulang form). */
    fun leadingPaid(first: YearMonth, tenor: Int, paid: Collection<String>): Int =
        months(first, tenor).takeWhile { it.key() in paid }.size

    fun dueDate(month: YearMonth, dueDay: Int?): LocalDate = BudgetCycle.startIn(month, dueDay ?: 1)

    fun status(monthly: Long, tenor: Int, first: YearMonth, dueDay: Int?, paid: Collection<String>): LoanStatus {
        val months = months(first, tenor)
        val paidCount = months.count { it.key() in paid }
        val next = months.firstOrNull { it.key() !in paid }
        return LoanStatus(
            paidCount = paidCount,
            totalCount = months.size,
            remainingBalance = monthly * (months.size - paidCount),
            nextMonth = next,
            nextDue = next?.let { dueDate(it, dueDay) },
            nextAmount = if (next == null) 0 else monthly,
        )
    }
}

/** Bunga baru berlaku mulai bulan [from] (sampai ada periode lain). */
data class RatePeriod(val from: YearMonth, val rateBps: Long)

/** Prabayar dibukukan setelah angsuran reguler bulan [month]. */
data class Prepayment(val month: YearMonth, val amount: Long, val effect: PrepaymentEffect)

data class ScheduleRow(
    val index: Int,
    val month: YearMonth,
    val payment: Long,
    val interest: Long,
    val principal: Long,
    val prepayment: Long,
    /** Sisa pokok setelah angsuran dan prabayar bulan ini. */
    val balance: Long,
    val rateBps: Long,
)

data class Schedule(val rows: List<ScheduleRow>) {
    val totalInterest: Long get() = rows.sumOf { it.interest }
    val months: Int get() = rows.size
    val endMonth: YearMonth? get() = rows.lastOrNull()?.month
    fun rowFor(month: YearMonth): ScheduleRow? = rows.firstOrNull { it.month == month }
}

/** Perbandingan jadwal dengan & tanpa prabayar: "efek ke bank vs efek ke kamu". */
data class PrepaymentImpact(
    /** Pokok yang dilunasi lebih awal (yang diterima bank). */
    val prepaid: Long,
    /** Bunga yang tidak jadi dibayar (yang kamu hemat). */
    val interestSaved: Long,
    val monthsCut: Int,
    /** Cicilan bulanan sebelum dan sesudah (berbeda kalau efeknya menurunkan cicilan). */
    val paymentBefore: Long,
    val paymentAfter: Long,
)

/**
 * Amortisasi anuitas (cicilan tetap) untuk KPR. Semua hitungan di BigDecimal dan dibulatkan ke unit
 * terkecil setiap bulan; selisih pembulatan diserap di angsuran terakhir, jadi total pokok yang
 * dibayar selalu tepat sama dengan pinjaman.
 */
object Amortization {

    private val MC = MathContext.DECIMAL128
    /** bps per tahun → per bulan: ÷ 10.000 ÷ 12. */
    private val MONTHLY_DIVISOR = BigDecimal(120_000)
    private const val MAX_MONTHS = 1_200

    fun monthlyInterest(balance: Long, rateBps: Long): Long =
        BigDecimal.valueOf(balance).multiply(BigDecimal.valueOf(rateBps)).divide(MONTHLY_DIVISOR, 0, RoundingMode.HALF_UP).toLong()

    /** Cicilan tetap untuk melunasi [balance] dalam [months] bulan dengan bunga [rateBps] per tahun. */
    fun payment(balance: Long, rateBps: Long, months: Int): Long {
        if (balance <= 0) return 0
        if (months <= 0) return balance
        if (rateBps <= 0) return ceilDiv(balance, months.toLong())
        val r = BigDecimal.valueOf(rateBps).divide(MONTHLY_DIVISOR, MC)
        val f = BigDecimal.ONE.add(r).pow(months, MC)
        return BigDecimal.valueOf(balance).multiply(r, MC).multiply(f, MC)
            .divide(f.subtract(BigDecimal.ONE), MC)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }

    /** Berapa bulan lagi sampai lunas kalau cicilan tetap [payment] (dihitung dengan simulasi, tanpa log). */
    fun monthsToRepay(balance: Long, rateBps: Long, payment: Long): Int {
        var b = balance
        var n = 0
        while (b > 0 && n < MAX_MONTHS) {
            val principal = payment - monthlyInterest(b, rateBps)
            if (principal <= 0) return MAX_MONTHS
            b -= principal
            n++
        }
        return n
    }

    fun schedule(
        principal: Long,
        tenorMonths: Int,
        firstMonth: YearMonth,
        baseRateBps: Long,
        periods: List<RatePeriod> = emptyList(),
        prepayments: List<Prepayment> = emptyList(),
    ): Schedule {
        if (principal <= 0 || tenorMonths <= 0) return Schedule(emptyList())
        val sortedPeriods = periods.sortedBy { it.from }
        fun rateFor(month: YearMonth): Long = sortedPeriods.lastOrNull { it.from <= month }?.rateBps ?: baseRateBps
        val prepaysBy = prepayments.filter { it.amount > 0 }.groupBy { it.month }

        val rows = ArrayList<ScheduleRow>(tenorMonths)
        var balance = principal
        var remaining = tenorMonths
        var rate = rateFor(firstMonth)
        var payment = payment(balance, rate, remaining)
        var index = 0
        while (balance > 0 && index < MAX_MONTHS) {
            val month = firstMonth.plusMonths(index.toLong())
            val newRate = rateFor(month)
            if (newRate != rate) {
                // Bunga berubah: cicilan dihitung ulang untuk sisa tenor yang sama.
                rate = newRate
                payment = payment(balance, rate, remaining.coerceAtLeast(1))
            }
            val interest = monthlyInterest(balance, rate)
            // Angsuran terakhir (atau yang sudah melebihi sisa) melunasi seluruh sisa pokok + selisih pembulatan.
            val principalPart = if (remaining <= 1) balance else (payment - interest).coerceIn(0, balance)
            balance -= principalPart
            remaining--

            var prepaid = 0L
            prepaysBy[month]?.forEach { p ->
                val amount = minOf(p.amount, balance)
                if (amount <= 0) return@forEach
                prepaid += amount
                balance -= amount
                when (p.effect) {
                    PrepaymentEffect.LowerInstallment -> payment = payment(balance, rate, remaining.coerceAtLeast(1))
                    PrepaymentEffect.ShortenTenor -> remaining = monthsToRepay(balance, rate, payment)
                }
            }
            rows += ScheduleRow(index, month, principalPart + interest, interest, principalPart, prepaid, balance, rate)
            index++
        }
        return Schedule(rows)
    }

    /** Dampak semua prabayar: jadwal tanpa prabayar dibandingkan dengan jadwal sebenarnya. */
    fun impact(withoutPrepayments: Schedule, actual: Schedule, atMonth: YearMonth): PrepaymentImpact {
        val before = withoutPrepayments.rowFor(atMonth)?.payment ?: withoutPrepayments.rows.firstOrNull()?.payment ?: 0
        val nextMonth = atMonth.plusMonths(1)
        val after = actual.rowFor(nextMonth)?.payment ?: actual.rowFor(atMonth)?.payment ?: 0
        return PrepaymentImpact(
            prepaid = actual.rows.sumOf { it.prepayment },
            interestSaved = withoutPrepayments.totalInterest - actual.totalInterest,
            monthsCut = withoutPrepayments.months - actual.months,
            paymentBefore = before,
            paymentAfter = after,
        )
    }

    /**
     * Status KPR: angsuran yang ditandai lunas di [paid] + semua prabayar yang tercatat.
     * Sisa pokok = pinjaman − pokok angsuran lunas − prabayar.
     */
    fun status(schedule: Schedule, principal: Long, dueDay: Int?, paid: Collection<String>): LoanStatus {
        val paidRows = schedule.rows.filter { it.month.key() in paid }
        val next = schedule.rows.firstOrNull { it.month.key() !in paid }
        val remaining = principal - paidRows.sumOf { it.principal } - schedule.rows.sumOf { it.prepayment }
        return LoanStatus(
            paidCount = paidRows.size,
            totalCount = schedule.rows.size,
            remainingBalance = remaining.coerceAtLeast(0),
            nextMonth = next?.month,
            nextDue = next?.month?.let { InstallmentMath.dueDate(it, dueDay) },
            nextAmount = next?.payment ?: 0,
        )
    }

    private fun ceilDiv(a: Long, b: Long): Long = (a + b - 1) / b
}

/** Persen dengan 2 desimal ↔ basis poin, tanpa Double ("7,25" → 725). */
object RateParser {
    fun parse(text: String): Long? {
        val clean = text.trim().replace(',', '.')
        if (clean.isEmpty()) return null
        return try {
            val value = BigDecimal(clean)
            if (value < BigDecimal.ZERO || value > BigDecimal(100)) null
            else value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: NumberFormatException) {
            null
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun toInput(bps: Long): String = BigDecimal.valueOf(bps).movePointLeft(2).stripTrailingZeros().toPlainString()
}
