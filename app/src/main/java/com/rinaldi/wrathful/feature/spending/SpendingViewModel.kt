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

/** Kelompok daftar: per tanggal ([date]) atau per kategori ([category]); [total] = jumlah baris. */
data class ListGroup(val date: LocalDate?, val category: Category?, val total: Long, val rows: List<EntryRow>)

enum class GroupBy { Date, Category }

enum class SortOrder { Newest, Oldest, Largest, Smallest }

/** Urutan baris dan kelompok sesuai pilihan di menu filter Belanja (fungsi murni, dites). */
fun groupEntries(rows: List<EntryRow>, groupBy: GroupBy, sort: SortOrder): List<ListGroup> {
    val rowOrder: Comparator<EntryRow> = when (sort) {
        SortOrder.Newest -> compareByDescending<EntryRow> { it.entry.occurredOn }.thenByDescending { it.entry.createdAt }
        SortOrder.Oldest -> compareBy<EntryRow> { it.entry.occurredOn }.thenBy { it.entry.createdAt }
        SortOrder.Largest -> compareByDescending { it.amountMain }
        SortOrder.Smallest -> compareBy { it.amountMain }
    }
    return when (groupBy) {
        GroupBy.Date -> {
            val groups = rows.groupBy { it.entry.occurredOn }
                .map { (date, r) -> ListGroup(date, null, r.sumOf { it.amountMain }, r.sortedWith(rowOrder)) }
            if (sort == SortOrder.Oldest) groups.sortedBy { it.date } else groups.sortedByDescending { it.date }
        }
        GroupBy.Category -> {
            val groups = rows.groupBy { it.category }
                .map { (cat, r) -> ListGroup(null, cat, r.sumOf { it.amountMain }, r.sortedWith(rowOrder)) }
            if (sort == SortOrder.Smallest) groups.sortedBy { it.total } else groups.sortedByDescending { it.total }
        }
    }
}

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
    /** 0 = periode berjalan; dipakai menu periode untuk menandai pilihan. */
    val monthsAgo: Int,
    /** Bulan periode berjalan (titik acuan daftar bulan di menu periode). */
    val currentMonth: YearMonth,
    val totalExpense: Long,
    val totalIncome: Long,
    val byCategory: List<Pair<Category, Long>>,
    val stats: SpendingStatsUi,
    /** Jenis yang ditampilkan di daftar & hero (pengeluaran atau pemasukan). */
    val flow: EntryType,
    val groupBy: GroupBy,
    val sort: SortOrder,
    val groups: List<ListGroup>,
    val categoryFilter: String?,
    val methodFilter: String?,
    val cards: List<CreditLineEntity>,
    val hasAnyInPeriod: Boolean,
)

private data class Window(val current: Period, val previous: Period, val startDay: Int, val canGoNext: Boolean, val monthsAgo: Int, val currentMonth: YearMonth)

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
    private val flow = MutableStateFlow(EntryType.Expense)
    private val groupBy = MutableStateFlow(GroupBy.Date)
    private val sort = MutableStateFlow(SortOrder.Newest)
    private val listView = combine(flow, groupBy, sort) { f, g, s -> Triple(f, g, s) }

    /** Periode mengikuti siklus budget (aturan bisnis #1): semua agregat memakai tanggal gajian yang sama. */
    private val window = combine(preferences.preferences, offset) { prefs, off ->
        val day = prefs.budgetStartDay
        val currentMonth = YearMonth.from(BudgetCycle.periodContaining(LocalDate.now(clock), day).start)
        val month = currentMonth.plusMonths(off)
        Window(BudgetCycle.periodStartingIn(month, day), BudgetCycle.periodStartingIn(month.minusMonths(1), day), day, off < 0, (-off).toInt(), currentMonth)
    }.distinctUntilChanged()

    private val entries = window.flatMapLatest { w -> spending.observe(Period(w.previous.start, w.current.endInclusive)) }
    private val filters = combine(categoryFilter, methodFilter, listView) { c, m, v -> Filters(c, m, v.first, v.second, v.third) }

    private data class Filters(val category: String?, val method: String?, val flow: EntryType, val groupBy: GroupBy, val sort: SortOrder)

    val state: StateFlow<SpendingState?> = combine(
        window, entries, cards.wallet, preferences.preferences, filters,
    ) { w, all, wallet, prefs, f ->
        val catFilter = f.category
        val methodFilter = f.method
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
            monthsAgo = w.monthsAgo,
            currentMonth = w.currentMonth,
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
            flow = f.flow,
            groupBy = f.groupBy,
            sort = f.sort,
            groups = groupEntries(rows.filter { it.entry.type == f.flow }, f.groupBy, f.sort),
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
    fun setFlow(type: EntryType) { flow.value = type }
    fun setGroupBy(value: GroupBy) { groupBy.value = value }
    fun setSort(value: SortOrder) { sort.value = value }
    /** Lompat ke periode [monthsAgo] bulan sebelum periode berjalan (0 = sekarang). */
    fun goToOffset(monthsAgo: Int) { offset.value = -monthsAgo.toLong().coerceAtLeast(0) }
}
