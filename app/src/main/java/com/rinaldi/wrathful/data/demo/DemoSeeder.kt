package com.rinaldi.wrathful.data.demo

import com.rinaldi.wrathful.core.model.AssetCategory
import com.rinaldi.wrathful.core.model.BillFrequency
import com.rinaldi.wrathful.core.model.CardTheme
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.NetWorthSnapshotEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.AssetInput
import com.rinaldi.wrathful.data.repository.AssetRepository
import com.rinaldi.wrathful.data.repository.BillInput
import com.rinaldi.wrathful.data.repository.BillRepository
import com.rinaldi.wrathful.data.repository.BudgetRepository
import com.rinaldi.wrathful.data.repository.CardInput
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.data.repository.EntryInput
import com.rinaldi.wrathful.data.repository.NetWorthRepository
import com.rinaldi.wrathful.data.repository.DebtInput
import com.rinaldi.wrathful.data.repository.AutomationRepository
import com.rinaldi.wrathful.data.repository.DebtRepository
import com.rinaldi.wrathful.data.repository.GoalInput
import com.rinaldi.wrathful.data.repository.GoalRepository
import com.rinaldi.wrathful.data.repository.InstallmentInput
import com.rinaldi.wrathful.data.repository.LoanRepository
import com.rinaldi.wrathful.data.repository.MortgageInput
import com.rinaldi.wrathful.core.model.DebtKind
import com.rinaldi.wrathful.core.model.PrepaymentEffect
import com.rinaldi.wrathful.data.repository.SpendingRepository
import com.rinaldi.wrathful.domain.BillSchedule
import com.rinaldi.wrathful.domain.BudgetCycle
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Data contoh untuk "coba dulu". Semua nama bank & merchant fiktif. Ditulis lewat repository yang
 * sama dengan input pengguna, jadi limit kartu, budget, dan kekayaan bersih konsisten.
 * Nominal dalam rupiah (mode demo memakai mata uang utama yang dipilih; angka tetap wajar untuk IDR).
 */
@Singleton
class DemoSeeder @Inject constructor(
    private val db: WrathfulDatabase,
    private val cards: CardRepository,
    private val spending: SpendingRepository,
    private val bills: BillRepository,
    private val budgets: BudgetRepository,
    private val assets: AssetRepository,
    private val netWorth: NetWorthRepository,
    private val goals: GoalRepository,
    private val loans: LoanRepository,
    private val debts: DebtRepository,
    private val automation: AutomationRepository,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
) {
    suspend fun seed() {
        val today = LocalDate.now(clock)

        val group = cards.createGroup("Samudra Bersama", 40_000_000)
        val platinum = cards.save(CardInput(null, CardType.Credit, "Bank Samudra", "Platinum", "4821", CardTheme.Ocean, 30_000_000, 20, 5, group), openingUsed = 2_150_000)
        val travel = cards.save(CardInput(null, CardType.Credit, "Bank Samudra", "Travel", "1907", CardTheme.Midnight, 25_000_000, 20, 5, group))
        val debit = cards.save(CardInput(null, CardType.Debit, "Bank Rimba", null, "5530", CardTheme.Forest, 0, null, null, null))
        cards.save(CardInput(null, CardType.PayLater, "Kilat Pay", null, null, CardTheme.Plum, 5_000_000, 1, 10, null))

        // (hari lalu, jenis, kategori, nominal, keterangan, kartu)
        val entries = listOf(
            E(0, Category.Food, 58_000, "Warung Bu Sri", debit),
            E(1, Category.Groceries, 412_500, "Pasar Segar", platinum),
            E(1, Category.Transport, 36_000, "Ojek ke kantor", null),
            E(2, Category.Food, 124_000, "Makan malam keluarga", platinum),
            E(3, Category.Subscriptions, 65_000, "Layanan streaming", travel),
            E(4, Category.Transport, 250_000, "Bensin", debit),
            E(5, Category.Shopping, 389_000, "Sepatu lari", platinum),
            E(6, Category.Food, 47_000, "Kopi & roti", null),
            E(8, Category.Health, 185_000, "Apotek", debit),
            E(9, Category.Entertainment, 150_000, "Bioskop", platinum),
            E(11, Category.Groceries, 538_200, "Belanja mingguan", platinum),
            E(13, Category.Food, 92_000, "Makan siang tim", null),
            E(15, Category.Utilities, 385_000, "Internet rumah", platinum),
            E(17, Category.Education, 450_000, "Kursus daring", travel),
            E(19, Category.Transport, 42_000, "Parkir & tol", null),
            E(22, Category.Groceries, 466_000, "Belanja mingguan", platinum),
            E(24, Category.Family, 300_000, "Hadiah ulang tahun", debit),
            E(27, Category.Food, 210_000, "Makan bersama teman", platinum),
            E(30, Category.Travel, 1_850_000, "Tiket pesawat", travel),
            E(33, Category.Groceries, 501_000, "Belanja mingguan", platinum),
            E(36, Category.Shopping, 720_000, "Jaket", travel),
            E(40, Category.Food, 77_000, "Sarapan", null),
            E(44, Category.Utilities, 612_000, "Listrik", debit),
            E(47, Category.Entertainment, 99_000, "Game", platinum),
            E(52, Category.Groceries, 455_000, "Belanja mingguan", platinum),
            E(57, Category.Transport, 260_000, "Bensin", debit),
        )
        entries.forEach { e ->
            spending.save(EntryInput(null, EntryType.Expense, e.amount, e.category.key, e.description, today.minusDays(e.daysAgo), e.card))
        }
        // Gaji tanggal 25 dua bulan terakhir (yang sudah lewat).
        generateSequence(today.withDayOfMonth(minOf(25, today.lengthOfMonth()))) { it.minusMonths(1) }
            .filter { it <= today }
            .take(2)
            .forEach { spending.save(EntryInput(null, EntryType.Income, 14_500_000, Category.Salary.key, "Gaji", it, null)) }

        // Bayar sebagian tagihan kartu bulan lalu.
        cards.addPayment(platinum, 1_500_000, today.minusDays(9), "Bayar tagihan")

        val internet = bills.save(BillInput(null, "Internet rumah", 385_000, Category.Utilities.key, BillFrequency.Monthly, 20, null, true, platinum))
        val listrik = bills.save(BillInput(null, "Listrik", 650_000, Category.Utilities.key, BillFrequency.Monthly, 8, null, false, null))
        val streaming = bills.save(BillInput(null, "Layanan streaming", 65_000, Category.Subscriptions.key, BillFrequency.Monthly, 15, null, true, travel))
        bills.save(BillInput(null, "Asuransi kendaraan", 2_400_000, Category.Family.key, BillFrequency.Yearly, 12, (today.monthValue % 12) + 1, false, null))
        bills.save(BillInput(null, "Les renang anak", 150_000, Category.Education.key, BillFrequency.Weekly, 6, null, false, debit))
        // Tagihan yang tanggalnya sudah lewat bulan ini ditandai lunas, sisanya menunggu.
        listOf(internet to 20, listrik to 8, streaming to 15).forEach { (id, day) ->
            val schedule = BillSchedule(BillFrequency.Monthly, day)
            val due = BudgetCycle.startIn(YearMonth.from(today), day)
            if (due <= today) bills.setPaid(id, schedule.periodKey(due), paid = true)
            bills.setPaid(id, schedule.periodKey(due.minusMonths(1)), paid = true)
        }

        val startDay = preferences.preferences.first().budgetStartDay
        val current = YearMonth.from(BudgetCycle.periodContaining(today, startDay).start)
        listOf(current.minusMonths(1), current).forEach { m ->
            budgets.setBudget(m, Category.Food.key, 1_500_000, rollover = true)
            budgets.setBudget(m, Category.Groceries.key, 2_200_000, rollover = false)
            budgets.setBudget(m, Category.Transport.key, 800_000, rollover = false)
            budgets.setBudget(m, Category.Shopping.key, 1_000_000, rollover = false)
            budgets.setBudget(m, Category.Entertainment.key, 400_000, rollover = true)
        }

        assets.save(AssetInput(null, "Tabungan utama", AssetCategory.Savings, 45_250_000, "Bank Rimba"))
        assets.save(AssetInput(null, "Deposito 6 bulan", AssetCategory.Deposit, 50_000_000, "Jatuh tempo Juni"))
        assets.save(AssetInput(null, "Reksa dana campuran", AssetCategory.MutualFunds, 32_480_000, null))
        assets.save(AssetInput(null, "Emas 15 gram", AssetCategory.Gold, 21_600_000, null))
        assets.save(AssetInput(null, "Motor", AssetCategory.Vehicle, 14_000_000, null))
        assets.save(AssetInput(null, "Dompet", AssetCategory.Cash, 750_000, null))

        seedFinance(today)
        seedAutomation()

        // Riwayat 90 hari: tren naik pelan dengan naik-turun kecil, berakhir di nilai hari ini.
        val now = netWorth.current.first()
        val dao = db.assetDao()
        for (d in 90 downTo 1) {
            val wobble = ((d * 7_919) % 13 - 6) * 140_000L
            val date = today.minusDays(d.toLong())
            dao.upsertSnapshot(NetWorthSnapshotEntity("nw:$date", date, now - d * 95_000L + wobble, updatedAt = clock.instant()))
        }
        netWorth.takeSnapshot()

        preferences.setDemoMode(true)
        preferences.setOnboardingDone(true)
    }

    /** M4: goal, cicilan, KPR (dengan perubahan bunga & prabayar), piutang, utang. */
    private suspend fun seedFinance(today: LocalDate) {
        val thisMonth = YearMonth.from(today)

        val emergency = goals.save(GoalInput(null, "Dana darurat", 60_000_000, null, null))
        listOf(5L to 6_000_000L, 4L to 3_000_000L, 3L to 3_000_000L, 2L to 3_500_000L, 1L to 3_000_000L, 0L to 2_500_000L).forEach { (back, amount) ->
            goals.addEntry(emergency, amount, today.minusMonths(back).withDayOfMonth(1).coerceAtMost(today))
        }
        val trip = goals.save(GoalInput(null, "Liburan ke Labuan Bajo", 12_000_000, today.plusMonths(8), null))
        goals.addEntry(trip, 1_500_000, today.minusMonths(1))
        goals.addEntry(trip, 1_000_000, today.minusDays(3))

        // Cicilan HP 12 bulan, berjalan 5 bulan.
        loans.saveInstallment(InstallmentInput(null, "Ponsel baru", "Kilat Pay", 1_250_000, 12, thisMonth.minusMonths(5), 10, paidCount = 5))

        // KPR 15 tahun, berjalan 2 tahun, bunga fix 5,75% lalu floating 9,5%, satu kali prabayar.
        val first = thisMonth.minusMonths(24)
        val mortgage = loans.saveMortgage(MortgageInput(null, "Rumah Cluster Kenanga", "Bank Samudra", 450_000_000, 575, 180, first, 5, paidCount = 24))
        loans.addRateChange(mortgage, first.plusMonths(12), 950)
        loans.addPrepayment(mortgage, 25_000_000, today.minusMonths(6), PrepaymentEffect.ShortenTenor)

        val andi = debts.save(DebtKind.Receivable, DebtInput(null, "Andi", "Patungan tiket konser", today.plusDays(10), 3, false), 1_200_000, today.minusDays(20))
        debts.addEvent(DebtKind.Receivable, andi, -400_000, today.minusDays(6), null)
        debts.save(DebtKind.Receivable, DebtInput(null, "Sinta", null, null, null, false), 350_000, today.minusDays(4))
        debts.save(DebtKind.Borrowing, DebtInput(null, "Kakak", "Pinjam untuk servis motor", today.plusDays(25), 3, false), 2_000_000, today.minusDays(15))
    }

    /**
     * M5: dua sumber app + isi kotak "Perlu dicek" yang mewakili semua status: siap (kategori sudah
     * dipelajari & kartu cocok), perlu pilih kategori, bacaan perlu dicek, dan kemungkinan duplikat.
     * Teks notifikasinya sintetis (bukan teks asli bank).
     */
    private suspend fun seedAutomation() {
        automation.setSource("com.bca", "BCA", enabled = true)
        automation.setSource("com.gojek.gopay", "GoPay", enabled = true)
        val now = clock.instant()
        fun hoursAgo(h: Long) = now.minusSeconds(h * 3_600)

        // Dikonfirmasi lebih dulu → kategori KOPI KENANGAN dipelajari (Makanan).
        automation.ingest("com.bca", "Transaksi Kartu Kredit", "Transaksi kartu kredit ****4821 sebesar Rp 68.000 di KOPI KENANGAN berhasil.", hoursAgo(50))
            ?.let { automation.confirm(it.id, Category.Food.key) }
        // Siap: merchant dikenal + kartu Platinum (4821) cocok.
        automation.ingest("com.bca", "Transaksi Kartu Kredit", "Transaksi kartu kredit ****4821 sebesar Rp 54.000 di KOPI KENANGAN berhasil.", hoursAgo(2))
        // Perlu pilih kategori, lalu notifikasi yang sama terkirim dua kali → mungkin duplikat.
        val qris = "Kamu bayar Rp35.000 ke Warung Sate Pak Kumis pakai QRIS"
        automation.ingest("com.gojek.gopay", "Pembayaran berhasil", qris, hoursAgo(5))
        automation.ingest("com.gojek.gopay", "Pembayaran berhasil", qris, hoursAgo(5).plusSeconds(40))
        // Bacaan perlu dicek: merchant tidak tertulis / top up bisa masuk atau keluar.
        automation.ingest("com.bca", "Transaksi Debit", "Transaksi debit Rp 150.000 berhasil", hoursAgo(8))
        automation.ingest("com.gojek.gopay", null, "Top up Rp200.000 berhasil ke saldo kamu", hoursAgo(26))
    }

    private data class E(val daysAgo: Long, val category: Category, val amount: Long, val description: String, val card: String?)
}
