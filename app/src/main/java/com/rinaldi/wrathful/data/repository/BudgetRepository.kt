package com.rinaldi.wrathful.data.repository

import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.BillEntity
import com.rinaldi.wrathful.data.db.entity.BudgetEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.domain.BillSchedule
import com.rinaldi.wrathful.domain.BudgetCycle
import com.rinaldi.wrathful.domain.BudgetMath
import com.rinaldi.wrathful.domain.Period
import com.rinaldi.wrathful.domain.PeriodBudget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

data class CategoryBudget(
    val category: Category,
    val budgetId: String,
    val amount: Long,
    /** Sisa/kelebihan yang terbawa dari periode sebelumnya (0 kalau tidak rollover). */
    val carry: Long,
    val spent: Long,
    val rollover: Boolean,
) {
    val available: Long get() = amount + carry
    val remaining: Long get() = available - spent
}

data class BudgetOverview(
    val month: YearMonth,
    val period: Period,
    val startDay: Int,
    val categories: List<CategoryBudget>,
    /** Kategori yang ada belanjanya tapi belum diberi budget. */
    val unbudgeted: List<Pair<Category, Long>>,
    val totalBudget: Long,
    val totalSpent: Long,
    /** Tagihan, cicilan, dan angsuran KPR yang belum lunas dan jatuh tempo dari hari ini sampai akhir periode. */
    val upcomingBills: Long,
    val canCopyPrevious: Boolean,
) {
    val remaining: Long get() = totalBudget - totalSpent
    val hasBudgets: Boolean get() = categories.isNotEmpty()
}

/** Berapa periode ke belakang yang dibaca untuk rantai rollover. */
private const val ROLLOVER_LOOKBACK = 12L

fun monthKey(month: YearMonth): LocalDate = month.atDay(1)

/** Tagihan belum lunas yang jatuh tempo di [from]..[to] (inklusif). */
fun unpaidBillsBetween(bills: List<BillEntity>, from: LocalDate, to: LocalDate): Long {
    if (from > to) return 0
    val months = generateSequence(YearMonth.from(from)) { it.plusMonths(1) }.takeWhile { it <= YearMonth.from(to) }.toList()
    return bills.sumOf { bill ->
        val schedule = BillSchedule(bill.frequency, bill.dueDay, bill.dueMonth)
        months.flatMap { schedule.occurrencesIn(it) }
            .filter { it in from..to && schedule.periodKey(it) !in bill.paidPeriods }
            .sumOf { bill.amount }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class BudgetRepository @Inject constructor(
    private val db: WrathfulDatabase,
    private val preferences: UserPreferencesRepository,
    private val loans: LoanRepository,
    private val clock: Clock,
) {
    private val dao = db.budgetDao()

    fun overview(month: YearMonth): Flow<BudgetOverview> = preferences.preferences.flatMapLatest { prefs ->
        val startDay = prefs.budgetStartDay
        val main = prefs.mainCurrency
        val oldest = month.minusMonths(ROLLOVER_LOOKBACK)
        val period = BudgetCycle.periodStartingIn(month, startDay)
        val oldestPeriod = BudgetCycle.periodStartingIn(oldest, startDay)

        combine(
            dao.observeFrom(monthKey(oldest)),
            db.spendingDao().observeBetween(oldestPeriod.start, period.endInclusive),
            db.billDao().observeAll(),
            loans.loans,
        ) { budgets, entries, bills, loanList ->
            // Belanja per (bulan-awal-periode, kategori), dalam mata uang utama.
            val spentBy = HashMap<Pair<YearMonth, String>, Long>()
            for (e in entries) {
                if (e.type != EntryType.Expense) continue
                val m = YearMonth.from(BudgetCycle.periodContaining(e.occurredOn, startDay).start)
                val k = m to e.category
                spentBy[k] = (spentBy[k] ?: 0L) + e.amountIn(main)
            }
            val budgetBy = budgets.associateBy { YearMonth.from(it.month) to it.categoryKey }

            val current = budgets.filter { YearMonth.from(it.month) == month }
            val categories = current.map { b ->
                val history = (ROLLOVER_LOOKBACK downTo 1).map { back ->
                    val m = month.minusMonths(back)
                    budgetBy[m to b.categoryKey]?.let { PeriodBudget(it.amount, spentBy[m to b.categoryKey] ?: 0L, it.rollover) }
                }
                CategoryBudget(
                    category = Category.of(b.categoryKey),
                    budgetId = b.id,
                    amount = b.amount,
                    carry = BudgetMath.carry(history),
                    spent = spentBy[month to b.categoryKey] ?: 0L,
                    rollover = b.rollover,
                )
            }.sortedByDescending { it.spent }

            val budgetedKeys = current.map { it.categoryKey }.toSet()
            val monthSpending = spentBy.filterKeys { it.first == month }
            val today = LocalDate.now(clock)
            BudgetOverview(
                month = month,
                period = period,
                startDay = startDay,
                categories = categories,
                unbudgeted = monthSpending.filterKeys { it.second !in budgetedKeys }
                    .map { (k, v) -> Category.of(k.second) to v }
                    .sortedByDescending { it.second },
                totalBudget = categories.sumOf { it.available },
                totalSpent = monthSpending.values.sum(),
                upcomingBills = maxOf(today, period.start).let { from ->
                    unpaidBillsBetween(bills, from, period.endInclusive) + loanList.unpaidBetween(from, period.endInclusive)
                },
                canCopyPrevious = current.isEmpty() && budgets.any { YearMonth.from(it.month) == month.minusMonths(1) },
            )
        }
    }

    suspend fun setBudget(month: YearMonth, category: Category, amount: Long, rollover: Boolean) {
        require(amount >= 0)
        val existing = dao.find(monthKey(month), category.key)
        dao.upsert(
            BudgetEntity(
                id = existing?.id ?: newId(),
                categoryKey = category.key,
                amount = amount,
                month = monthKey(month),
                rollover = rollover,
                revision = (existing?.revision ?: -1) + 1,
                updatedAt = clock.instant(),
            ),
        )
    }

    suspend fun delete(budgetId: String) = dao.softDelete(budgetId, clock.instant())

    /** "Salin bulan lalu": hanya mengisi kalau periode ini masih kosong (tidak menimpa). */
    suspend fun copyPrevious(month: YearMonth): Int {
        if (dao.getForMonth(monthKey(month)).isNotEmpty()) return 0
        val previous = dao.getForMonth(monthKey(month.minusMonths(1)))
        previous.forEach { setBudget(month, Category.of(it.categoryKey), it.amount, it.rollover) }
        return previous.size
    }
}
