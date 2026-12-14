package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.PrepaymentEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LoanMathTest {

    private val jan = YearMonth.of(2027, 1)

    @Test fun `cicilan anuitas sesuai rumus rujukan`() {
        // 100 jt, 12% per tahun (1% per bulan), 12 bulan → 8.884.878,87 → dibulatkan 8.884.879.
        assertEquals(8_884_879L, Amortization.payment(100_000_000, 1_200, 12))
        // 450 jt, 7,25%, 20 tahun → 3.556.691,93 (dihitung terpisah dengan Decimal presisi 40).
        assertEquals(3_556_692L, Amortization.payment(450_000_000, 725, 240))
    }

    @Test fun `bunga nol membagi rata dan dibulatkan ke atas`() {
        assertEquals(1_000_000L, Amortization.payment(12_000_000, 0, 12))
        assertEquals(334L, Amortization.payment(1_000, 0, 3))
    }

    @Test fun `jadwal melunasi pokok tepat dan baris terakhir menyerap pembulatan`() {
        val s = Amortization.schedule(100_000_000, 12, jan, 1_200)
        assertEquals(12, s.months)
        assertEquals(100_000_000L, s.rows.sumOf { it.principal })
        assertEquals(0L, s.rows.last().balance)
        assertEquals(1_000_000L, s.rows.first().interest) // 1% dari 100 jt
        // Semua angsuran sama kecuali yang terakhir (selisih pembulatan ≤ beberapa rupiah).
        assertTrue(s.rows.dropLast(1).all { it.payment == 8_884_879L })
        assertTrue(kotlin.math.abs(s.rows.last().payment - 8_884_879L) <= 12)
        assertEquals(YearMonth.of(2027, 12), s.endMonth)
    }

    @Test fun `perubahan bunga menghitung ulang cicilan untuk sisa tenor`() {
        val fixed = Amortization.schedule(120_000_000, 24, jan, 600)
        val floating = Amortization.schedule(120_000_000, 24, jan, 600, listOf(RatePeriod(jan.plusMonths(12), 1_200)))
        assertEquals(24, floating.months)
        assertEquals(fixed.rows[11].payment, floating.rows[11].payment)
        assertTrue(floating.rows[12].payment > fixed.rows[12].payment)
        assertEquals(1_200L, floating.rows[12].rateBps)
        assertEquals(0L, floating.rows.last().balance)
        assertTrue(floating.totalInterest > fixed.totalInterest)
    }

    @Test fun `prabayar memangkas tenor dengan cicilan tetap`() {
        val base = Amortization.schedule(200_000_000, 120, jan, 900)
        val pre = Amortization.schedule(200_000_000, 120, jan, 900, prepayments = listOf(Prepayment(jan.plusMonths(11), 30_000_000, PrepaymentEffect.ShortenTenor)))
        assertTrue(pre.months < base.months)
        assertEquals(base.rows[20].payment, pre.rows[20].payment)
        assertEquals(30_000_000L, pre.rows[11].prepayment)
        assertEquals(200_000_000L, pre.rows.sumOf { it.principal + it.prepayment })
        val impact = Amortization.impact(base, pre, jan.plusMonths(11))
        assertTrue(impact.interestSaved > 0)
        assertEquals(base.months - pre.months, impact.monthsCut)
    }

    @Test fun `prabayar menurunkan cicilan dengan tenor tetap`() {
        val base = Amortization.schedule(200_000_000, 120, jan, 900)
        val pre = Amortization.schedule(200_000_000, 120, jan, 900, prepayments = listOf(Prepayment(jan.plusMonths(11), 30_000_000, PrepaymentEffect.LowerInstallment)))
        assertEquals(base.months, pre.months)
        assertTrue(pre.rows[12].payment < base.rows[12].payment)
        assertEquals(0L, pre.rows.last().balance)
        val impact = Amortization.impact(base, pre, jan.plusMonths(11))
        assertEquals(0, impact.monthsCut)
        assertTrue(impact.paymentAfter < impact.paymentBefore)
        assertTrue(impact.interestSaved > 0)
    }

    @Test fun `prabayar melebihi sisa hanya melunasi sisanya`() {
        val s = Amortization.schedule(10_000_000, 12, jan, 1_200, prepayments = listOf(Prepayment(jan.plusMonths(2), 999_000_000, PrepaymentEffect.ShortenTenor)))
        assertEquals(3, s.months)
        assertEquals(0L, s.rows.last().balance)
    }

    @Test fun `status KPR memakai bulan lunas dan prabayar`() {
        val s = Amortization.schedule(100_000_000, 12, jan, 1_200)
        val paid = listOf("2027-01", "2027-02")
        val status = Amortization.status(s, 100_000_000, 5, paid)
        assertEquals(2, status.paidCount)
        assertEquals(100_000_000L - s.rows[0].principal - s.rows[1].principal, status.remainingBalance)
        assertEquals(YearMonth.of(2027, 3), status.nextMonth)
        assertEquals(LocalDate.of(2027, 3, 5), status.nextDue)
    }

    @Test fun `status cicilan menghitung sisa dari bulan yang belum lunas`() {
        val paid = InstallmentMath.firstPaid(YearMonth.of(2026, 10), 3)
        assertEquals(listOf("2026-10", "2026-11", "2026-12"), paid)
        val s = InstallmentMath.status(500_000, 6, YearMonth.of(2026, 10), 31, paid)
        assertEquals(3, s.paidCount)
        assertEquals(1_500_000L, s.remainingBalance)
        assertEquals(YearMonth.of(2027, 1), s.nextMonth)
        assertEquals(LocalDate.of(2027, 1, 31), s.nextDue)
        // Februari: tanggal 31 jatuh ke hari terakhir bulan.
        assertEquals(LocalDate.of(2027, 2, 28), InstallmentMath.dueDate(YearMonth.of(2027, 2), 31))
        val done = InstallmentMath.status(500_000, 6, YearMonth.of(2026, 10), 1, InstallmentMath.firstPaid(YearMonth.of(2026, 10), 6))
        assertTrue(done.done)
        assertNull(done.nextDue)
        assertEquals(3, InstallmentMath.leadingPaid(YearMonth.of(2026, 10), 6, paid + "2027-03"))
    }

    @Test fun `bunga dibaca tanpa floating point`() {
        assertEquals(725L, RateParser.parse("7,25"))
        assertEquals(725L, RateParser.parse("7.25"))
        assertEquals(1_000L, RateParser.parse("10"))
        assertNull(RateParser.parse("abc"))
        assertNull(RateParser.parse("150"))
        assertEquals("7.25", RateParser.toInput(725))
        assertEquals("10", RateParser.toInput(1_000))
    }
}
