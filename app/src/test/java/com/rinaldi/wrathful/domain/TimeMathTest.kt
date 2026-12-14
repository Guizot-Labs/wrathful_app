package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.BillFrequency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class TimeMathTest {

    private fun d(s: String) = LocalDate.parse(s)

    @Test fun `siklus gajian 25 menghasilkan 25 Jan sampai 24 Feb`() {
        val p = BudgetCycle.periodStartingIn(YearMonth.of(2027, 1), 25)
        assertEquals(Period(d("2027-01-25"), d("2027-02-24")), p)
        assertEquals(p, BudgetCycle.periodContaining(d("2027-02-10"), 25))
        assertEquals(BudgetCycle.periodStartingIn(YearMonth.of(2027, 2), 25), BudgetCycle.periodContaining(d("2027-02-25"), 25))
    }

    @Test fun `siklus tanggal 1 sama dengan bulan kalender`() {
        assertEquals(Period(d("2027-02-01"), d("2027-02-28")), BudgetCycle.periodContaining(d("2027-02-14"), 1))
    }

    @Test fun `tanggal 31 jatuh ke hari terakhir bulan pendek`() {
        assertEquals(Period(d("2027-01-31"), d("2027-02-27")), BudgetCycle.periodStartingIn(YearMonth.of(2027, 1), 31))
        assertEquals(Period(d("2027-02-28"), d("2027-03-30")), BudgetCycle.periodStartingIn(YearMonth.of(2027, 2), 31))
        assertEquals(d("2028-02-29"), BudgetCycle.startIn(YearMonth.of(2028, 2), 31)) // kabisat
    }

    @Test fun `transaksi 23_59 tanggal 31 masuk periode yang benar`() {
        val zone = ZoneId.of("Asia/Jakarta")
        val instant = LocalDateTime.parse("2027-01-31T23:59:30").atZone(zone).toInstant()
        val date = LocalDates.of(instant, zone)
        assertEquals(d("2027-01-31"), date)
        assertTrue(date in BudgetCycle.periodContaining(d("2027-01-15"), 1))
        // Dengan gajian 25, 31 Jan ada di periode 25 Jan–24 Feb.
        assertTrue(date in BudgetCycle.periodStartingIn(YearMonth.of(2027, 1), 25))
    }

    @Test fun `zona waktu lain tidak menggeser tanggal yang sudah disimpan`() {
        val jakarta = ZoneId.of("Asia/Jakarta")
        val instant = LocalDateTime.parse("2027-01-31T23:59:00").atZone(jakarta).toInstant()
        // Tanggal disimpan sebagai LocalDate saat dicatat; membacanya di zona lain tidak mengubahnya.
        val stored = LocalDates.of(instant, jakarta)
        assertEquals(d("2027-02-01"), LocalDates.of(instant, ZoneId.of("Asia/Tokyo")))
        assertEquals(d("2027-01-31"), stored)
    }

    @Test fun `hari tersisa dan progres hari ini`() {
        val p = Period(d("2027-01-01"), d("2027-01-31"))
        assertEquals(31, BudgetCycle.daysLeft(p, d("2027-01-01")))
        assertEquals(1, BudgetCycle.daysLeft(p, d("2027-01-31")))
        assertEquals(0, BudgetCycle.daysLeft(p, d("2027-02-01")))
        assertEquals(1f, BudgetCycle.elapsedFraction(p, d("2027-01-31")))
    }

    @Test fun `safe to spend tidak negatif saat budget habis di tengah siklus`() {
        assertEquals(0L, SafeToSpend.perDay(budget = 1_000_000, spent = 1_200_000, upcomingBills = 0, daysLeft = 10))
        assertEquals(0L, SafeToSpend.perDay(budget = 1_000_000, spent = 500_000, upcomingBills = 600_000, daysLeft = 10))
        assertEquals(50_000L, SafeToSpend.perDay(budget = 1_000_000, spent = 300_000, upcomingBills = 200_000, daysLeft = 10))
        assertEquals(0L, SafeToSpend.perDay(budget = 1_000_000, spent = 0, upcomingBills = 0, daysLeft = 0))
    }

    @Test fun `jadwal tagihan bulanan tahunan mingguan`() {
        val monthly = BillSchedule(BillFrequency.Monthly, 31)
        assertEquals(d("2027-02-28"), monthly.nextDue(d("2027-02-01")))
        assertEquals(d("2027-03-31"), monthly.nextDue(d("2027-03-01")))
        assertEquals(d("2027-04-30"), monthly.nextDue(d("2027-04-01")))
        assertEquals("2027-02", monthly.periodKey(d("2027-02-28")))

        val yearly = BillSchedule(BillFrequency.Yearly, 15, dueMonth = 3)
        assertEquals(d("2027-03-15"), yearly.nextDue(d("2027-01-10")))
        assertEquals(d("2028-03-15"), yearly.nextDue(d("2027-03-16")))
        assertEquals(emptyList<LocalDate>(), yearly.occurrencesIn(YearMonth.of(2027, 4)))

        val weekly = BillSchedule(BillFrequency.Weekly, 1) // Senin
        assertEquals(d("2027-01-04"), weekly.nextDue(d("2027-01-01")))
        assertEquals(4, weekly.occurrencesIn(YearMonth.of(2027, 2)).size)
    }

    @Test fun `status lunas per periode - bulan lalu yang terlambat tidak hilang`() {
        val monthly = BillSchedule(BillFrequency.Monthly, 5)
        val jan = YearMonth.of(2027, 1)
        val feb = YearMonth.of(2027, 2)
        // Januari belum dibayar, sekarang 10 Jan → fokus 5 Jan, terlambat.
        val late = monthly.statusIn(jan, emptyList(), d("2027-01-10"))
        assertEquals(d("2027-01-05"), late.focus)
        assertEquals(false, late.focusPaid)
        // Bulan berganti: status Januari tetap "belum lunas" karena dicatat per periode.
        assertEquals(1, monthly.statusIn(jan, listOf("2026-12"), d("2027-02-01")).unpaidThisMonth)
        val paidFeb = monthly.statusIn(feb, listOf("2027-02"), d("2027-02-10"))
        assertEquals(true, paidFeb.focusPaid)
        assertEquals(0, paidFeb.unpaidThisMonth)

        val weekly = BillSchedule(BillFrequency.Weekly, 1)
        val partly = weekly.statusIn(feb, listOf("2027-02-01"), d("2027-02-03"))
        assertEquals(d("2027-02-08"), partly.focus)
        assertEquals(3, partly.unpaidThisMonth)

        val yearly = BillSchedule(BillFrequency.Yearly, 15, dueMonth = 3)
        val notThisMonth = yearly.statusIn(feb, emptyList(), d("2027-02-10"))
        assertEquals(d("2027-03-15"), notThisMonth.focus)
        assertEquals(0, notThisMonth.dueThisMonth)
    }
}
