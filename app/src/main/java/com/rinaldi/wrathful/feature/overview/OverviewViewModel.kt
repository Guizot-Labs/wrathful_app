package com.rinaldi.wrathful.feature.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.DebtKind
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.data.db.entity.BillEntity
import com.rinaldi.wrathful.data.db.entity.SpendingEntryEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.BillRepository
import com.rinaldi.wrathful.data.repository.BudgetOverview
import com.rinaldi.wrathful.data.repository.BudgetRepository
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.data.repository.DebtRepository
import com.rinaldi.wrathful.data.repository.GoalRepository
import com.rinaldi.wrathful.data.repository.LoanRepository
import com.rinaldi.wrathful.data.repository.Loans
import com.rinaldi.wrathful.data.repository.NetWorthRepository
import com.rinaldi.wrathful.data.repository.SpendingRepository
import com.rinaldi.wrathful.data.repository.WalletState
import com.rinaldi.wrathful.data.repository.amountIn
import com.rinaldi.wrathful.domain.BillSchedule
import com.rinaldi.wrathful.domain.BudgetCycle
import com.rinaldi.wrathful.domain.OverviewMath
import com.rinaldi.wrathful.domain.Period
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/** Jarak ke depan untuk tile "Segera jatuh tempo". */
const val UPCOMING_DAYS = 14L

enum class UpcomingKind { Bill, Loan }

data class UpcomingItem(val kind: UpcomingKind, val id: String, val name: String, val date: LocalDate, val amount: Long)

data class OverviewData(
    val period: Period,
    val startDay: Int,
    val today: LocalDate,
    val elapsedDays: Int,
    val expense: Long,
    val income: Long,
    /** Belanja kumulatif per hari: periode ini (sampai hari ini) dan periode lalu (penuh). */
    val trendCurrent: List<Long>,
    val trendPrevious: List<Long>,
    /** Periode lalu pada hari yang sama (pembanding tile Trend). */
    val previousSameDay: Long,
    /** Key kategori + total. */
    val topCategory: Pair<String, Long>?,
    val budget: BudgetOverview,
    val forecast: Long,
    val savingsRate: Int?,
    val upcoming: List<UpcomingItem>,
    val creditUsed: Long,
    val creditLimit: Long,
    val creditCards: Int,
    val subscriptionsMonthly: Long,
    val subscriptionsCount: Int,
    val netWorth: Long,
    val netWorthSeries: List<Long>,
    val goalsSaved: Long,
    val goalsTarget: Long,
    val goalsCount: Int,
    val goalsReached: Int,
    val receivables: Long,
    val receivablesOpen: Int,
    val borrowings: Long,
    val loansRemaining: Long,
) {
    val upcomingTotal: Long get() = upcoming.sumOf { it.amount }
    val liabilities: Long get() = creditUsed + borrowings + loansRemaining
}

data class OverviewState(val data: OverviewData, val tiles: List<Pair<OverviewTile, Boolean>>)

private data class SpendingPart(val entries: List<SpendingEntryEntity>, val budget: BudgetOverview, val current: Period, val previous: Period)
private data class Commitments(val bills: List<BillEntity>, val loans: Loans, val wallet: WalletState)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OverviewViewModel @Inject constructor(
    spending: SpendingRepository,
    budgets: BudgetRepository,
    bills: BillRepository,
    loans: LoanRepository,
    cards: CardRepository,
    netWorth: NetWorthRepository,
    goals: GoalRepository,
    debts: DebtRepository,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
) : ViewModel() {

    private val spendingPart = preferences.preferences.map { it.budgetStartDay }.distinctUntilChanged().flatMapLatest { day ->
        val current = BudgetCycle.periodContaining(LocalDate.now(clock), day)
        val month = YearMonth.from(current.start)
        val previous = BudgetCycle.periodStartingIn(month.minusMonths(1), day)
        combine(spending.observe(Period(previous.start, current.endInclusive)), budgets.overview(month)) { entries, budget ->
            SpendingPart(entries, budget, current, previous)
        }
    }

    private val commitments = combine(bills.bills, loans.loans, cards.wallet) { b, l, w -> Commitments(b, l, w) }

    private val data = combine(
        combine(spendingPart, commitments, preferences.preferences) { s, c, p -> Triple(s, c, p) },
        netWorth.breakdown,
        netWorth.snapshots,
        goals.goals,
        debts.debts,
    ) { (s, c, prefs), breakdown, snapshots, goalList, debtState ->
        val today = LocalDate.now(clock)
        val main = prefs.mainCurrency
        val cur = s.current
        val prev = s.previous
        val curEntries = s.entries.filter { it.occurredOn in cur }
        val expenses = curEntries.filter { it.type == EntryType.Expense }
        val expense = expenses.sumOf { it.amountIn(main) }
        val income = curEntries.filter { it.type == EntryType.Income }.sumOf { it.amountIn(main) }
        val elapsed = if (today in cur) (ChronoUnit.DAYS.between(cur.start, today) + 1).toInt() else cur.lengthDays
        val prevExpenses = s.entries.filter { it.type == EntryType.Expense && it.occurredOn in prev }.map { it.occurredOn to it.amountIn(main) }
        val trendPrevious = OverviewMath.cumulative(prevExpenses, prev.start, prev.lengthDays)

        val horizon = today.plusDays(UPCOMING_DAYS)
        val upcoming = buildList {
            c.bills.forEach { bill ->
                val schedule = BillSchedule(bill.frequency, bill.dueDay, bill.dueMonth)
                generateSequence(YearMonth.from(today)) { it.plusMonths(1) }.takeWhile { it <= YearMonth.from(horizon) }
                    .flatMap { schedule.occurrencesIn(it) }
                    .filter { it in today..horizon && schedule.periodKey(it) !in bill.paidPeriods }
                    .forEach { add(UpcomingItem(UpcomingKind.Bill, bill.id, bill.name, it, bill.amount)) }
            }
            generateSequence(YearMonth.from(today)) { it.plusMonths(1) }.takeWhile { it <= YearMonth.from(horizon) }
                .flatMap { c.loans.duesIn(it) }
                .filter { !it.paid && it.date in today..horizon }
                .forEach { add(UpcomingItem(UpcomingKind.Loan, it.id, it.name, it.date, it.amount)) }
        }.sortedBy { it.date }

        val creditCards = c.wallet.cards.filter { it.card.type != CardType.Debit }
        val subscriptions = c.bills.filter { it.category == Category.Subscriptions.key }
        val receivables = debtState.of(DebtKind.Receivable)

        OverviewData(
            period = cur,
            startDay = prefs.budgetStartDay,
            today = today,
            elapsedDays = elapsed,
            expense = expense,
            income = income,
            trendCurrent = OverviewMath.cumulative(expenses.map { it.occurredOn to it.amountIn(main) }, cur.start, cur.lengthDays, upTo = elapsed),
            trendPrevious = trendPrevious,
            previousSameDay = trendPrevious.getOrNull(elapsed - 1) ?: trendPrevious.lastOrNull() ?: 0L,
            topCategory = expenses.groupBy { it.category }
                .map { (cat, list) -> cat to list.sumOf { it.amountIn(main) } }
                .maxByOrNull { it.second },
            budget = s.budget,
            forecast = OverviewMath.forecast(expense, elapsed, cur.lengthDays),
            savingsRate = OverviewMath.savingsRate(income, expense),
            upcoming = upcoming,
            creditUsed = c.wallet.totalUsed,
            creditLimit = c.wallet.totalLimit,
            creditCards = creditCards.size,
            subscriptionsMonthly = subscriptions.sumOf { OverviewMath.monthlyEquivalent(it.frequency, it.amount) },
            subscriptionsCount = subscriptions.size,
            netWorth = breakdown.total,
            netWorthSeries = snapshots.sortedBy { it.takenOn }.takeLast(90).map { it.value },
            goalsSaved = goalList.sumOf { it.progress.saved },
            goalsTarget = goalList.sumOf { it.progress.target },
            goalsCount = goalList.size,
            goalsReached = goalList.count { it.progress.reached },
            receivables = debtState.outstanding(DebtKind.Receivable),
            receivablesOpen = receivables.count { !it.balance.settled },
            borrowings = debtState.outstanding(DebtKind.Borrowing),
            loansRemaining = c.loans.totalRemaining,
        )
    }

    val state: StateFlow<OverviewState?> = combine(data, preferences.preferences.map { it.overviewTiles }.distinctUntilChanged()) { d, stored ->
        OverviewState(d, OverviewTile.decode(stored))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun saveTiles(tiles: List<Pair<OverviewTile, Boolean>>) = viewModelScope.launch {
        preferences.setOverviewTiles(OverviewMath.encodeTiles(tiles.map { it.first.key to it.second }))
    }
}
