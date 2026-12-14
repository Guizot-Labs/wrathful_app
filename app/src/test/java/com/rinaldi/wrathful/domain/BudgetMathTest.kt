package com.rinaldi.wrathful.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BudgetMathTest {

    @Test fun `status dinilai terhadap posisi hari ini`() {
        assertEquals(PaceStatus.OnPace, BudgetMath.pace(budget = 1_000, spent = 600, elapsedFraction = 0.66f))
        assertEquals(PaceStatus.Ahead, BudgetMath.pace(budget = 1_000, spent = 600, elapsedFraction = 0.16f))
        assertEquals(PaceStatus.Over, BudgetMath.pace(budget = 1_000, spent = 1_001, elapsedFraction = 0.99f))
        // Tepat 100% di akhir siklus masih sesuai, bukan melewati.
        assertEquals(PaceStatus.OnPace, BudgetMath.pace(budget = 1_000, spent = 1_000, elapsedFraction = 1f))
        assertEquals(PaceStatus.Over, BudgetMath.pace(budget = 0, spent = 1, elapsedFraction = 0.5f))
    }

    @Test fun `warna ring hijau amber merah`() {
        assertEquals(RingLevel.Healthy, BudgetMath.ring(350_000, 200_000))
        assertEquals(RingLevel.Warning, BudgetMath.ring(350_000, 319_500)) // 91%
        assertEquals(RingLevel.Over, BudgetMath.ring(350_000, 350_001))
    }

    @Test fun `rollover berantai dan putus saat periode tanpa rollover`() {
        val chain = listOf(
            PeriodBudget(1_000_000, 800_000, rollover = true),  // sisa 200 rb
            PeriodBudget(1_000_000, 1_100_000, rollover = true), // 1 jt + 200 rb − 1,1 jt = 100 rb
        )
        assertEquals(100_000L, BudgetMath.carry(chain))
        assertEquals(0L, BudgetMath.carry(listOf(PeriodBudget(1_000_000, 0, true), null)))
        assertEquals(0L, BudgetMath.carry(listOf(PeriodBudget(1_000_000, 0, true), PeriodBudget(500_000, 0, rollover = false))))
        // Kelebihan belanja terbawa sebagai pengurang.
        assertEquals(-50_000L, BudgetMath.carry(listOf(PeriodBudget(100_000, 150_000, true))))
        assertEquals(0L, BudgetMath.carry(emptyList()))
    }

    @Test fun `statistik belanja`() {
        assertEquals(154_450L, SpendingStats.dailyAverage(4_015_700, 26))
        assertEquals(-80, SpendingStats.changePercent(current = 200, previousSameDays = 1_000))
        assertNull(SpendingStats.changePercent(current = 200, previousSameDays = 0))
        assertEquals(16, BudgetMath.percent(4_015_670, 24_500_000))
    }
}
