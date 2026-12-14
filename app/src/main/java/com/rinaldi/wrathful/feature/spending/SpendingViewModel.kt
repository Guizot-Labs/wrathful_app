package com.rinaldi.wrathful.feature.spending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.data.db.entity.CreditLineEntity
import com.rinaldi.wrathful.data.db.entity.SpendingEntryEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.core.model.DebtKind
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.data.repository.DebtRepository
import com.rinaldi.wrathful.data.repository.AutomationRepository
import kotlinx.coroutines.flow.map
import com.rinaldi.wrathful.data.repository.SpendingRepository
import com.rinaldi.wrathful.data.repository.amountIn
import com.rinaldi.wrathful.domain.BudgetCycle
import com.rinaldi.wrathful.domain.Period
import com.rinaldi.wrathful.domain.SpendingStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/** Filter metode: null = semua, [CASH] = tanpa kartu, selain itu id kartu. */
const val CASH = "__cash__"

data class EntryRow(
    val entry: SpendingEntryEntity,
    val category: Category,
    /** Nominal dalam mata uang utama (kurs tersimpan). */
    val amountMain: Long,
    val cardName: String?,
)

data class DayGroup(val date: LocalDate, val net: Long, val rows: List<EntryRow>)

data class SpendingStatsUi(
    val todayTotal: Long,
    val todayCount: Int,
    val dailyAverage: Long,
    val elapsedDays: Int,
    /** null = periode lalu kosong, persentase tidak bermakna. */
    val changePercent: Int?,
)

data class SpendingState(
    val period: Period,
    val startDay: Int,
    val canGoNext: Boolean,
    val isCurrent: Boolean,
    val totalExpense: Long,
    val totalIncome: Long,
    val byCategory: List<Pair<Category, Long>>,
    val stats: SpendingStatsUi,
    val days: List<DayGroup>,
    val categoryFilter: String?,
    val methodFilter: String?,
    val cards: List<CreditLineEntity>,
    val hasAnyInPeriod: Boolean,
)

private data class Window(val current: Period, val previous: Period, val startDay: Int, val canGoNext: Boolean)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SpendingViewModel @Inject constructor(
    spending: SpendingRepository,
    cards: CardRepository,
    preferences: UserPreferencesRepository,
    debts: DebtRepository,
    automation: AutomationRepository,
    private val clock: Clock,
) : ViewModel() {

    /** Transaksi dari notifikasi bank yang menunggu konfirmasi. */
    val pendingCount: StateFlow<Int> = automation.pendingCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Piutang yang belum kembali (strip "akan dibayar kembali" di atas Belanja). */
    val toBePaidBack: StateFlow<Long> = debts.debts.map { it.outstanding(DebtKind.Receivable) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val offset = MutableStateFlow(0L)
    private val categoryFilter = MutableStateFlow<String?>(null)
    private val methodFilter = MutableStateFlow<String?>(null)

    /** Periode mengikuti siklus budget (aturan bisnis #1): semua agregat memakai tanggal gajian yang sama. */
    private val window = combine(preferences.preferences, offset) { prefs, off ->
        val day = prefs.budgetStartDay
        val currentMonth = YearMonth.from(BudgetCycle.periodContaining(LocalDate.now(clock), day).start)
        val month = currentMonth.plusMonths(off)
        Window(BudgetCycle.periodStartingIn(month, day), BudgetCycle.periodStartingIn(month.minusMonths(1), day), day, off < 0)
    }.distinctUntilChanged()

    private val entries = window.flatMapLatest { w -> spending.observe(Period(w.previous.start, w.current.endInclusive)) }
    private val filters = combine(categoryFilter, methodFilter) { c, m -> c to m }

    val state: StateFlow<SpendingState?> = combine(
        window, entries, cards.wallet, preferences.preferences, filters,
    ) { w, all, wallet, prefs, (catFilter, methodFilter) ->
        val main = prefs.mainCurrency
        val today = LocalDate.now(clock)
        val cardList = wallet.cards.map { it.card }
        val cardNames = cardList.associate { it.id to it.bankName }
        fun matches(e: SpendingEntryEntity) = (catFilter == null || e.category == catFilter) &&
            when (methodFilter) {
                null -> true
                CASH -> e.creditLineId == null
                else -> e.creditLineId == methodFilter
            }

        val inPeriod = all.filter { it.occurredOn in w.current }
        val rows = inPeriod.filter(::matches).map { EntryRow(it, Category.of(it.category), it.amountIn(main), it.creditLineId?.let(cardNames::get)) }
        val expenses = rows.filter { it.entry.type == EntryType.Expense }
        // Total = jumlah baris yang ditampilkan (masing-masing sudah dikonversi), bukan konversi ulang.
        val expense = expenses.sumOf { it.amountMain }
        val income = rows.filter { it.entry.type == EntryType.Income }.sumOf { it.amountMain }

        val isCurrent = today in w.current
        val elapsedDays = if (isCurrent) (ChronoUnit.DAYS.between(w.current.start, today) + 1).toInt() else w.current.lengthDays
        // Pembanding adil: periode lalu pada jumlah hari yang sama.
        val prevCutoff = w.previous.start.plusDays(elapsedDays - 1L)
        val prevSameDays = all.filter { it.type == EntryType.Expense && it.occurredOn in w.previous && it.occurredOn <= prevCutoff && matches(it) }
            .sumOf { it.amountIn(main) }
        val todays = expenses.filter { it.entry.occurredOn == today }

        SpendingState(
            period = w.current,
            startDay = w.startDay,
            canGoNext = w.canGoNext,
            isCurrent = isCurrent,
            totalExpense = expense,
            totalIncome = income,
            byCategory = expenses.groupBy { it.category }.map { (c, r) -> c to r.sumOf { it.amountMain } }.sortedByDescending { it.second },
            stats = SpendingStatsUi(
                todayTotal = todays.sumOf { it.amountMain },
                todayCount = todays.size,
                dailyAverage = SpendingStats.dailyAverage(expense, elapsedDays),
                elapsedDays = elapsedDays,
                changePercent = SpendingStats.changePercent(expense, prevSameDays),
            ),
            days = rows.groupBy { it.entry.occurredOn }
                .toSortedMap(compareByDescending { it })
                .map { (date, dayRows) ->
                    DayGroup(date, dayRows.sumOf { if (it.entry.type == EntryType.Income) it.amountMain else -it.amountMain }, dayRows)
                },
            categoryFilter = catFilter,
            methodFilter = methodFilter,
            cards = cardList,
            hasAnyInPeriod = inPeriod.isNotEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun previousMonth() { offset.value -= 1 }
    fun nextMonth() { if (offset.value < 0) offset.value += 1 }
    fun setCategoryFilter(key: String?) { categoryFilter.value = key }
    fun setMethodFilter(key: String?) { methodFilter.value = key }
}
