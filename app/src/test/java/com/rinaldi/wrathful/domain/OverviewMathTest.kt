package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.BillFrequency
import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.data.db.entity.SpendingEntryEntity
import com.rinaldi.wrathful.feature.spending.EntryRow
import com.rinaldi.wrathful.feature.spending.GroupBy
import com.rinaldi.wrathful.feature.spending.SortOrder
import com.rinaldi.wrathful.feature.spending.groupEntries
import com.rinaldi.wrathful.ui.BillsKey
import com.rinaldi.wrathful.ui.TopLevelDestination
import com.rinaldi.wrathful.ui.WalletKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class OverviewMathTest {

    private val start = LocalDate.of(2026, 12, 1)

    @Test fun cumulative_fillsQuietDaysAndStopsAtUpTo() {
        val amounts = listOf(start to 100L, start.plusDays(2) to 50L, start.plusDays(2) to 25L, start.plusDays(10) to 999L)
        assertEquals(listOf(100L, 100L, 175L, 175L), OverviewMath.cumulative(amounts, start, days = 31, upTo = 4))
    }

    @Test fun cumulative_ignoresOutsidePeriod() {
        val amounts = listOf(start.minusDays(1) to 70L, start.plusDays(31) to 70L, start to 5L)
        assertEquals(listOf(5L, 5L, 5L), OverviewMath.cumulative(amounts, start, days = 3))
    }

    @Test fun savingsRate() {
        assertNull(OverviewMath.savingsRate(0, 100))
        assertEquals(25, OverviewMath.savingsRate(1_000, 750))
        assertEquals(-50, OverviewMath.savingsRate(1_000, 1_500))
    }

    @Test fun forecast_extrapolatesDailyPace() {
        assertEquals(3_100L, OverviewMath.forecast(1_000, elapsedDays = 10, totalDays = 31))
        // Periode selesai = nilai aktual; belum ada hari berjalan = nilai sekarang.
        assertEquals(1_000L, OverviewMath.forecast(1_000, elapsedDays = 31, totalDays = 31))
        assertEquals(0L, OverviewMath.forecast(0, elapsedDays = 0, totalDays = 31))
    }

    @Test fun monthlyEquivalent() {
        assertEquals(65_000L, OverviewMath.monthlyEquivalent(BillFrequency.Monthly, 65_000))
        assertEquals(200_000L, OverviewMath.monthlyEquivalent(BillFrequency.Yearly, 2_400_000))
        assertEquals(650_000L, OverviewMath.monthlyEquivalent(BillFrequency.Weekly, 150_000))
    }

    @Test fun decodeTiles_keepsOrderHiddenFlagAndAppendsNewTiles() {
        val defaults = listOf("a", "b", "c", "d")
        val decoded = OverviewMath.decodeTiles(listOf("c", "-a", "zzz", "c"), defaults)
        assertEquals(listOf("c" to true, "a" to false, "b" to true, "d" to true), decoded)
        assertEquals(listOf("c", "-a", "b", "d"), OverviewMath.encodeTiles(decoded))
    }

    @Test fun rows_pairsHalvesAndWidensLoneHalf() {
        // F = penuh, h = setengah
        val tiles = listOf("F1", "h1", "h2", "h3", "F2", "h4")
        assertEquals(
            listOf(listOf("F1"), listOf("h1", "h2"), listOf("h3"), listOf("F2"), listOf("h4")),
            OverviewMath.rows(tiles) { it.startsWith("h") },
        )
    }

    // ---------------------------------------------------------------- Belanja: kelompok & urutan

    private fun row(id: String, day: Int, amount: Long, category: Category) = EntryRow(
        SpendingEntryEntity(
            id = id, type = EntryType.Expense, amount = amount, currency = "IDR", fxRateMicros = 1_000_000,
            category = category.key, occurredOn = start.plusDays(day.toLong()),
            createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH,
        ),
        category.key, amount, null,
    )

    private val rows = listOf(
        row("a", 0, 10, Category.Food),
        row("b", 1, 50, Category.Transport),
        row("c", 1, 30, Category.Food),
        row("d", 2, 5, Category.Food),
    )

    @Test fun groupByDate_newestFirst() {
        val groups = groupEntries(rows, GroupBy.Date, SortOrder.Newest)
        assertEquals(listOf(start.plusDays(2), start.plusDays(1), start), groups.map { it.date })
        assertEquals(80L, groups[1].total)
    }

    @Test fun groupByDate_oldestFirst() {
        assertEquals(start, groupEntries(rows, GroupBy.Date, SortOrder.Oldest).first().date)
    }

    @Test fun groupByCategory_largestTotalsFirstAndRowsByAmount() {
        val groups = groupEntries(rows, GroupBy.Category, SortOrder.Largest)
        assertEquals(listOf(Category.Transport.key, Category.Food.key), groups.map { it.category })
        assertEquals(listOf("c", "a", "d"), groups[1].rows.map { it.entry.id })
    }

    @Test fun groupByCategory_smallestFirst() {
        val groups = groupEntries(rows, GroupBy.Category, SortOrder.Smallest)
        assertEquals(listOf(Category.Food.key, Category.Transport.key), groups.map { it.category })
        assertEquals(listOf("d", "a", "c"), groups[0].rows.map { it.entry.id })
    }

    // ---------------------------------------------------------------- Navigasi

    @Test fun legacyStartTabsMapToNewParents() {
        assertEquals(TopLevelDestination.Spending, TopLevelDestination.fromId("budget"))
        assertEquals(TopLevelDestination.Assets, TopLevelDestination.fromId("goals"))
        assertEquals(TopLevelDestination.Bills, TopLevelDestination.fromId("loans"))
        assertEquals(TopLevelDestination.Bills, TopLevelDestination.fromId("debts"))
        assertEquals(TopLevelDestination.Overview, TopLevelDestination.fromId("account"))
        assertEquals(TopLevelDestination.Overview, TopLevelDestination.fromId(null))
        assertEquals(TopLevelDestination.Wallet, TopLevelDestination.fromId("wallet"))
    }

    @Test fun sectionMatchingIgnoresSubPage() {
        assertEquals(TopLevelDestination.Bills, TopLevelDestination.of(BillsKey("receivable")))
        assertEquals(TopLevelDestination.Wallet, TopLevelDestination.of(WalletKey("credit")))
    }
}
