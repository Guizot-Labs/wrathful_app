package com.rinaldi.wrathful.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class GoalDebtMathTest {

    private val today = LocalDate.of(2027, 1, 15)

    @Test fun `goal memperkirakan bulan tercapai dari rata-rata 3 bulan`() {
        val entries = listOf(
            LocalDate.of(2026, 6, 1) to 10_000_000L, // di luar 3 bulan: dihitung di saldo, bukan di rata-rata
            LocalDate.of(2026, 11, 1) to 3_000_000L,
            LocalDate.of(2026, 12, 1) to 3_000_000L,
            LocalDate.of(2027, 1, 1) to 3_000_000L,
        )
        val p = GoalMath.progress(40_000_000, entries, today)
        assertEquals(19_000_000L, p.saved)
        assertEquals(3_000_000L, p.monthlyAverage)
        assertEquals(21_000_000L, p.remaining)
        // 21 jt ÷ 3 jt = 7 bulan dari Januari.
        assertEquals(YearMonth.of(2027, 8), p.eta)
        assertFalse(p.reached)
        assertNull(p.perMonthNeeded)
    }

    @Test fun `goal dengan tanggal target menghitung setoran per bulan`() {
        val p = GoalMath.progress(12_000_000, listOf(today to 2_000_000L), today, LocalDate.of(2027, 6, 30))
        // Sisa 10 jt dalam 5 bulan → 2 jt per bulan.
        assertEquals(2_000_000L, p.perMonthNeeded)
    }

    @Test fun `goal tercapai tidak punya perkiraan dan penarikan mengurangi saldo`() {
        val p = GoalMath.progress(5_000_000, listOf(today to 6_000_000L, today to -500_000L), today, today.plusMonths(3))
        assertEquals(5_500_000L, p.saved)
        assertTrue(p.reached)
        assertEquals(1f, p.fraction)
        assertNull(p.eta)
        assertNull(p.perMonthNeeded)
    }

    @Test fun `saldo utang-piutang dari event dan lunas saat dibayar penuh`() {
        val open = DebtMath.balance(listOf(1_000_000, 500_000, -600_000))
        assertEquals(1_500_000L, open.principal)
        assertEquals(600_000L, open.repaid)
        assertEquals(900_000L, open.outstanding)
        assertFalse(open.settled)
        val settled = DebtMath.balance(listOf(1_000_000, -1_200_000))
        assertEquals(0L, settled.outstanding)
        assertTrue(settled.settled)
        assertFalse(DebtMath.balance(emptyList()).settled)
    }

    @Test fun `separuh dibulatkan ke atas`() {
        assertEquals(450_000L, DebtMath.half(900_000))
        assertEquals(2L, DebtMath.half(3))
    }

    @Test fun `pengingat pada hari H dan H-n saja`() {
        val due = LocalDate.of(2027, 1, 20)
        assertTrue(DebtMath.shouldRemind(due, 3, settled = false, today = LocalDate.of(2027, 1, 17)))
        assertTrue(DebtMath.shouldRemind(due, 3, settled = false, today = due))
        assertFalse(DebtMath.shouldRemind(due, 3, settled = false, today = LocalDate.of(2027, 1, 18)))
        assertTrue(DebtMath.shouldRemind(due, null, settled = false, today = due))
        assertFalse(DebtMath.shouldRemind(due, 3, settled = true, today = due))
        assertFalse(DebtMath.shouldRemind(null, 3, settled = false, today = due))
    }

    @Test fun `kekayaan bersih mengurangi sisa cicilan dan KPR`() {
        assertEquals(100L + 20 - 30 - 10 - 40, NetWorth.compute(assets = 100, cardUsed = 10, receivables = 20, borrowings = 30, loans = 40))
    }
}
