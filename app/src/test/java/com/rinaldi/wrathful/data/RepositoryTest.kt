package com.rinaldi.wrathful.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.rinaldi.wrathful.core.model.AssetCategory
import com.rinaldi.wrathful.core.model.BillFrequency
import com.rinaldi.wrathful.core.model.CardTheme
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.AssetInput
import com.rinaldi.wrathful.data.repository.AssetRepository
import com.rinaldi.wrathful.data.repository.BillInput
import com.rinaldi.wrathful.data.repository.BillRepository
import com.rinaldi.wrathful.data.repository.CardInput
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.data.repository.EntryInput
import com.rinaldi.wrathful.data.repository.SpendingRepository
import com.rinaldi.wrathful.data.repository.BudgetRepository
import com.rinaldi.wrathful.data.repository.AppDataRepository
import com.rinaldi.wrathful.data.repository.TransferRepository
import com.rinaldi.wrathful.data.demo.DemoSeeder
import com.rinaldi.wrathful.core.model.DebtKind
import com.rinaldi.wrathful.core.model.LoanKind
import com.rinaldi.wrathful.core.model.PrepaymentEffect
import com.rinaldi.wrathful.data.repository.DebtInput
import com.rinaldi.wrathful.data.repository.DebtRepository
import com.rinaldi.wrathful.data.repository.GoalInput
import com.rinaldi.wrathful.data.repository.GoalRepository
import com.rinaldi.wrathful.data.repository.InstallmentInput
import com.rinaldi.wrathful.data.repository.LoanRepository
import com.rinaldi.wrathful.data.repository.MortgageInput
import com.rinaldi.wrathful.data.repository.AutomationRepository
import com.rinaldi.wrathful.data.repository.isReady
import org.junit.Assert.assertFalse
import com.rinaldi.wrathful.data.repository.NetWorthRepository
import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.data.repository.CategoryInput
import com.rinaldi.wrathful.data.repository.CategoryRepository
import com.rinaldi.wrathful.data.repository.monthKey
import java.time.YearMonth
import com.rinaldi.wrathful.domain.Period
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepositoryTest {

    @get:Rule val tmp = TemporaryFolder()

    private lateinit var db: WrathfulDatabase
    private lateinit var cards: CardRepository
    private lateinit var spending: SpendingRepository
    private lateinit var bills: BillRepository
    private lateinit var assets: AssetRepository
    private lateinit var budgets: BudgetRepository
    private lateinit var netWorth: NetWorthRepository
    private lateinit var prefs: UserPreferencesRepository
    private lateinit var loans: LoanRepository
    private lateinit var debts: DebtRepository
    private lateinit var goals: GoalRepository
    private lateinit var automation: AutomationRepository
    private lateinit var categories: CategoryRepository

    private val clock = Clock.fixed(Instant.parse("2027-01-15T03:00:00Z"), ZoneId.of("Asia/Jakarta"))
    private val today = LocalDate.of(2027, 1, 15)
    private val january = Period(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31))

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, WrathfulDatabase::class.java).allowMainThreadQueries().build()
        prefs = UserPreferencesRepository(PreferenceDataStoreFactory.create { tmp.newFile("prefs.preferences_pb") })
        cards = CardRepository(db, clock)
        spending = SpendingRepository(db, prefs, clock)
        bills = BillRepository(db, clock)
        assets = AssetRepository(db, clock)
        loans = LoanRepository(db, clock)
        debts = DebtRepository(db, clock)
        goals = GoalRepository(db, clock)
        budgets = BudgetRepository(db, prefs, loans, clock)
        netWorth = NetWorthRepository(db, assets, cards, loans, debts, clock)
        categories = CategoryRepository(db, clock)
        automation = AutomationRepository(db, spending, prefs, categories, clock)
    }

    // ---------------------------------------------------------------- Kategori

    @Test fun `kategori buatan pengguna tampil di jenisnya dan bisa dihapus dengan memindah data`() = runBlocking {
        val coffee = categories.save(CategoryInput(null, EntryType.Expense, "Kopi", "cafe", "amber"))
        val c = categories.current()
        assertEquals("Kopi", c[coffee].name)
        assertTrue(c.visible(EntryType.Expense).any { it.key == coffee })
        assertTrue(c.visible(EntryType.Income).none { it.key == coffee })

        val dec = YearMonth.of(2026, 12)
        spending.save(EntryInput(null, EntryType.Expense, 30_000, coffee, "Latte", today, null))
        val billId = bills.save(BillInput(null, "Langganan kopi", 100_000, coffee, BillFrequency.Monthly, 5, null, false, null))
        budgets.setBudget(dec, coffee, 200_000, rollover = false)
        budgets.setBudget(dec, Category.Food.key, 1_000_000, rollover = false)
        assertEquals(3, categories.usageCount(coffee))

        categories.delete(coffee, Category.Food.key)

        assertTrue(coffee !in categories.current())
        assertEquals(Category.Food.key, db.spendingDao().getAll().single().category)
        assertEquals(Category.Food.key, db.billDao().get(billId)!!.category)
        // Budget kopi digabung ke budget makan di bulan yang sama.
        val decBudgets = db.budgetDao().getForMonth(monthKey(dec))
        assertEquals(listOf(Category.Food.key to 1_200_000L), decBudgets.map { it.categoryKey to it.amount })
    }

    @Test fun `kategori bawaan bisa diganti nama, disembunyikan, dan diurutkan tapi tidak dihapus`() = runBlocking {
        categories.save(CategoryInput(Category.Food.key, EntryType.Expense, "Jajan", "cafe", "rose"))
        categories.setHidden(Category.Transport.key, true)
        var c = categories.current()
        assertEquals("Jajan", c[Category.Food.key].name)
        assertEquals("cafe", c[Category.Food.key].icon)
        assertTrue(c.visible(EntryType.Expense).none { it.key == Category.Transport.key })
        // Pilihan saat ini tetap ada walau disembunyikan.
        assertTrue(c.visible(EntryType.Expense, keep = Category.Transport.key).any { it.key == Category.Transport.key })

        val reversed = c.ofType(EntryType.Expense).map { it.key }.reversed()
        categories.reorder(EntryType.Expense, reversed)
        c = categories.current()
        assertEquals(reversed, c.ofType(EntryType.Expense).map { it.key })
        assertEquals(Category.OtherExpense.key, c.first(EntryType.Expense).key)

        categories.resetBuiltin(Category.Food.key)
        assertNull(categories.current()[Category.Food.key].name)
        assertEquals("restaurant", categories.current()[Category.Food.key].icon)

        val failed = runCatching { categories.delete(Category.Food.key, Category.Groceries.key) }
        assertTrue(failed.isFailure)
    }

    @After fun tearDown() = db.close()

    private suspend fun newCard(limit: Long, groupId: String? = null, opening: Long = 0, type: CardType = CardType.Credit) =
        cards.save(CardInput(null, type, "Bank Uji", null, "1234", CardTheme.Ocean, limit, 20, 5, groupId), opening)

    private suspend fun usedOf(cardId: String) = cards.wallet.first().cards.first { it.card.id == cardId }.balance!!.used

    @Test fun `saldo awal tercatat sebagai pemakaian`() = runBlocking {
        val id = newCard(10_000_000, opening = 2_500_000)
        assertEquals(2_500_000L, usedOf(id))
        assertEquals(7_500_000L, cards.wallet.first().totalAvailable)
    }

    @Test fun `belanja dengan kartu kredit mengikuti edit, ganti metode, dan hapus`() = runBlocking {
        val card = newCard(10_000_000)
        val entryId = spending.save(EntryInput(null, EntryType.Expense, 300_000, "food", "Makan", today, card))
        assertEquals(300_000L, usedOf(card))

        spending.save(EntryInput(entryId, EntryType.Expense, 450_000, "food", "Makan", today, card))
        assertEquals(450_000L, usedOf(card))
        assertEquals(1, cards.detail(card).first()!!.transactions.size) // diperbarui, bukan diduplikasi

        spending.save(EntryInput(entryId, EntryType.Expense, 450_000, "food", "Makan", today, null))
        assertEquals(0L, usedOf(card))

        spending.save(EntryInput(entryId, EntryType.Expense, 450_000, "food", "Makan", today, card))
        assertEquals(450_000L, usedOf(card))
        spending.delete(entryId)
        assertEquals(0L, usedOf(card))
        assertTrue(spending.observe(january).first().isEmpty())
    }

    @Test fun `belanja dengan kartu debit tidak membuat transaksi kartu`() = runBlocking {
        val debit = newCard(0, type = CardType.Debit)
        spending.save(EntryInput(null, EntryType.Expense, 50_000, "food", null, today, debit))
        assertTrue(cards.detail(debit).first()!!.transactions.isEmpty())
        assertEquals(debit, spending.observe(january).first().single().creditLineId)
    }

    @Test fun `pembayaran mengurangi pemakaian dan tidak muncul di belanja`() = runBlocking {
        val card = newCard(5_000_000, opening = 1_000_000)
        cards.addPayment(card, 400_000, today, null)
        assertEquals(600_000L, usedOf(card))
        assertTrue(spending.observe(january).first().isEmpty())
    }

    @Test fun `hapus transaksi kartu yang berasal dari belanja ikut menghapus entri belanja`() = runBlocking {
        val card = newCard(5_000_000)
        spending.save(EntryInput(null, EntryType.Expense, 120_000, "transport", null, today, card))
        val txn = cards.detail(card).first()!!.transactions.single()
        assertNotNull(cards.linkedSpendingId(txn.id))
        cards.deleteTransaction(txn.id)
        assertEquals(0L, usedOf(card))
        assertTrue(spending.observe(january).first().isEmpty())
    }

    @Test fun `hapus kartu - transaksi kartu hilang, belanja tetap tapi lepas tautan, tagihan jadi manual`() = runBlocking {
        val card = newCard(5_000_000, opening = 100_000)
        spending.save(EntryInput(null, EntryType.Expense, 200_000, "shopping", "Sepatu", today, card))
        val billId = bills.save(BillInput(null, "Streaming", 55_000, "subscriptions", BillFrequency.Monthly, 3, null, true, card))

        cards.delete(card)

        assertTrue(cards.wallet.first().cards.isEmpty())
        assertNull(cards.detail(card).first())
        val entry = spending.observe(january).first().single()
        assertEquals("Sepatu", entry.description)
        assertNull(entry.creditLineId)
        assertNull(entry.cardTransactionId)
        val bill = bills.get(billId)!!
        assertNull(bill.paymentCreditLineId)
        assertEquals(false, bill.autoDebit)
        // Tombstone: baris tetap ada di DB untuk sync, hanya tidak terbaca.
        val tombstones = db.query("SELECT COUNT(*) FROM card_transactions WHERE deleted_at IS NOT NULL", null).use { it.moveToFirst(); it.getInt(0) }
        assertEquals(2, tombstones) // saldo awal + pembelian sepatu
    }

    @Test fun `limit bersama dihitung sekali di total`() = runBlocking {
        val group = cards.createGroup("Grup Uji", 30_000_000)
        val a = newCard(30_000_000, group)
        val b = newCard(20_000_000, group)
        spending.save(EntryInput(null, EntryType.Expense, 25_000_000, "travel", null, today, a))
        val wallet = cards.wallet.first()
        assertEquals(30_000_000L, wallet.totalLimit)
        assertEquals(5_000_000L, wallet.totalAvailable)
        assertEquals(5_000_000L, wallet.cards.first { it.card.id == b }.balance!!.available)
    }

    @Test fun `budget rollover berantai dan belanja mengikuti siklus gajian`() = runBlocking {
        prefs.setBudgetStartDay(25)
        val nov = YearMonth.of(2026, 11)
        val dec = YearMonth.of(2026, 12)
        budgets.setBudget(nov, Category.Food.key, 1_000_000, rollover = true)
        budgets.setBudget(dec, Category.Food.key, 1_000_000, rollover = true)
        // 20 Des masuk periode 25 Nov–24 Des (bulan-awal November), 26 Des masuk periode Desember.
        spending.save(EntryInput(null, EntryType.Expense, 700_000, "food", null, LocalDate.of(2026, 12, 20), null))
        spending.save(EntryInput(null, EntryType.Expense, 150_000, "food", null, LocalDate.of(2026, 12, 26), null))
        spending.save(EntryInput(null, EntryType.Expense, 90_000, "transport", null, LocalDate.of(2026, 12, 27), null))

        val o = budgets.overview(dec).first()
        assertEquals(Period(LocalDate.of(2026, 12, 25), LocalDate.of(2027, 1, 24)), o.period)
        val food = o.categories.single()
        assertEquals(300_000L, food.carry) // sisa November terbawa
        assertEquals(150_000L, food.spent)
        assertEquals(1_150_000L, food.remaining)
        assertEquals(240_000L, o.totalSpent) // semua belanja periode, termasuk yang belum ber-budget
        assertEquals(listOf(Category.Transport.key to 90_000L), o.unbudgeted)
    }

    @Test fun `salin bulan lalu tidak menimpa budget yang sudah ada`() = runBlocking {
        val dec = YearMonth.of(2026, 12)
        val jan = YearMonth.of(2027, 1)
        budgets.setBudget(dec, Category.Food.key, 1_000_000, rollover = false)
        budgets.setBudget(dec, Category.Transport.key, 400_000, rollover = true)
        assertTrue(budgets.overview(jan).first().canCopyPrevious)
        assertEquals(2, budgets.copyPrevious(jan))
        assertEquals(0, budgets.copyPrevious(jan))
        assertEquals(setOf(Category.Food.key, Category.Transport.key), budgets.overview(jan).first().categories.map { it.category }.toSet())
    }

    @Test fun `tagihan lunas per periode dan masuk hitungan tagihan mendatang`() = runBlocking {
        val id = bills.save(BillInput(null, "Internet", 350_000, "utilities", BillFrequency.Monthly, 20, null, false, null))
        // Hari ini 15 Jan: tagihan 20 Jan belum lunas → dihitung di budget Januari.
        assertEquals(350_000L, budgets.overview(YearMonth.of(2027, 1)).first().upcomingBills)
        bills.setPaid(id, "2027-01", paid = true)
        assertEquals(listOf("2027-01"), bills.get(id)!!.paidPeriods)
        assertEquals(0L, budgets.overview(YearMonth.of(2027, 1)).first().upcomingBills)
        bills.setPaid(id, "2027-01", paid = false)
        assertTrue(bills.get(id)!!.paidPeriods.isEmpty())
    }

    @Test fun `snapshot kekayaan bersih satu per hari`() = runBlocking {
        assets.save(AssetInput(null, "Tabungan", AssetCategory.Savings, 10_000_000, null))
        newCard(5_000_000, opening = 1_000_000)
        assertEquals(9_000_000L, netWorth.takeSnapshot())
        assets.save(AssetInput(null, "Emas", AssetCategory.Gold, 2_000_000, null))
        assertEquals(11_000_000L, netWorth.takeSnapshot())
        val snaps = netWorth.snapshots.first()
        assertEquals(1, snaps.size)
        assertEquals(11_000_000L, snaps.single().value)
    }

    @Test fun `data demo konsisten lalu bisa dihapus total`() = runBlocking {
        val appData = AppDataRepository(db, prefs)
        assertFalse(appData.hasAnyData())
        DemoSeeder(db, cards, spending, bills, budgets, assets, netWorth, goals, loans, debts, automation, prefs, clock).seed()

        assertTrue(appData.hasAnyData())
        val p = prefs.preferences.first()
        assertTrue(p.demoMode && p.onboardingDone)
        val wallet = cards.wallet.first()
        assertEquals(4, wallet.cards.size)
        // Dua kartu Samudra berbagi grup 40 jt: total limit dihitung sekali, bukan 30+25.
        assertTrue(wallet.totalLimit <= 40_000_000L + 5_000_000L)
        assertTrue(wallet.totalAvailable in 0..wallet.totalLimit)
        assertEquals(5, budgets.overview(YearMonth.of(2027, 1)).first().categories.size)
        // 90 hari riwayat + hari ini; titik terakhir = kekayaan bersih saat ini.
        val snaps = netWorth.snapshots.first()
        assertEquals(91, snaps.size)
        assertEquals(netWorth.current.first(), snaps.last().value)
        // M4: goal, cicilan, KPR, piutang, utang ikut terisi dan masuk kekayaan bersih.
        assertEquals(2, goals.goals.first().size)
        val l = loans.loans.first()
        assertEquals(1, l.installments.size)
        assertEquals(1, l.mortgages.size)
        val d = debts.debts.first()
        assertEquals(2, d.receivables.size)
        assertEquals(1, d.borrowings.size)
        val b = netWorth.breakdown.first()
        assertEquals(800_000L + 350_000L, b.receivables)
        assertEquals(2_000_000L, b.borrowings)
        assertTrue(b.loans > 0)
        // M5: 5 transaksi tertunda, satu di antaranya siap (kategori dipelajari + kartu cocok).
        val pending = automation.pending.first()
        assertEquals(5, pending.size)
        assertEquals(1, pending.count { it.isReady })
        assertEquals(1, pending.count { it.possibleDuplicate })

        appData.wipeAll()
        assertFalse(appData.hasAnyData())
        val after = prefs.preferences.first()
        assertFalse(after.demoMode)
        assertFalse(after.onboardingDone)
        assertTrue(netWorth.snapshots.first().isEmpty())
    }

    @Test fun `impor CSV mencocokkan kartu dan menambah limit terpakai`() = runBlocking {
        val card = newCard(10_000_000)
        val transfer = TransferRepository(db, spending, prefs, categories)
        val csv = "date,type,category,amount,currency,description,paid_with\n" +
            "2027-01-10,expense,food,125000,IDR,Makan,bank uji\n" +
            "2027-01-11,income,salary,5000000,IDR,Gaji,\n" +
            "2027-01-12,expense,food,abc,IDR,,\n"
        val preview = transfer.preview(csv)
        assertEquals(2, preview.entries.size)
        assertEquals(1, preview.errors.size)
        assertEquals(2, transfer.commit(preview.entries))
        assertEquals(125_000L, usedOf(card)) // "bank uji" cocok dengan "Bank Uji"
        val exported = transfer.exportCsv()
        assertEquals(2, exported.count)
        assertTrue(exported.csv.contains("2027-01-10,expense,food,125000,IDR,Makan,Bank Uji"))
    }

    @Test fun `kekayaan bersih menghitung piutang, utang, dan sisa cicilan`() = runBlocking {
        assets.save(AssetInput(null, "Tabungan", AssetCategory.Savings, 50_000_000, null))
        // Cicilan 1 jt x 12, 4 bulan sudah dibayar → sisa 8 jt.
        loans.saveInstallment(InstallmentInput(null, "HP", null, 1_000_000, 12, YearMonth.of(2026, 9), 10, paidCount = 4))
        val lent = debts.save(DebtKind.Receivable, DebtInput(null, "Andi", null, null, null, false), 3_000_000, today)
        debts.addEvent(DebtKind.Receivable, lent, -1_000_000, today, null)
        // Piutang yang dikecualikan tidak dihitung.
        debts.save(DebtKind.Receivable, DebtInput(null, "Budi", null, null, null, true), 5_000_000, today)
        debts.save(DebtKind.Borrowing, DebtInput(null, "Kakak", null, null, null, false), 1_500_000, today)

        val b = netWorth.breakdown.first()
        assertEquals(2_000_000L, b.receivables)
        assertEquals(1_500_000L, b.borrowings)
        assertEquals(8_000_000L, b.loans)
        assertEquals(50_000_000L + 2_000_000L - 1_500_000L - 8_000_000L, netWorth.current.first())
    }

    @Test fun `angsuran belum lunas masuk tagihan mendatang di budget`() = runBlocking {
        // Jatuh tempo tgl 20 (setelah hari ini, 15 Jan) → masuk; setelah ditandai lunas → keluar.
        val id = loans.saveInstallment(InstallmentInput(null, "Motor", null, 900_000, 24, YearMonth.of(2026, 6), 20, paidCount = 7))
        assertEquals(900_000L, budgets.overview(YearMonth.of(2027, 1)).first().upcomingBills)
        loans.setPaid(LoanKind.Installment, id, YearMonth.of(2027, 1), paid = true)
        assertEquals(0L, budgets.overview(YearMonth.of(2027, 1)).first().upcomingBills)
        val item = loans.loans.first().installments.single()
        assertEquals(8, item.status.paidCount)
        assertEquals(900_000L * 16, item.installment.remainingBalance)
    }

    @Test fun `KPR prabayar mengurangi sisa pokok dan hapus KPR ikut menghapus anaknya`() = runBlocking {
        val id = loans.saveMortgage(MortgageInput(null, "Rumah", "Bank", 300_000_000, 800, 120, YearMonth.of(2026, 1), 5, paidCount = 12))
        val before = loans.loans.first().mortgages.single()
        loans.addPrepayment(id, 20_000_000, LocalDate.of(2026, 12, 20), PrepaymentEffect.ShortenTenor)
        val after = loans.loans.first().mortgages.single()
        assertEquals(before.status.remainingBalance - 20_000_000, after.status.remainingBalance)
        assertTrue(after.schedule.months < before.schedule.months)
        assertEquals(after.status.remainingBalance, loans.getMortgage(id)!!.remainingBalance)

        loans.deleteMortgage(id)
        assertTrue(loans.loans.first().isEmpty)
        assertEquals(0, db.loanDao().prepaymentsOf(id).size)
    }

    @Test fun `goal menghitung setoran dan hapus goal menghapus setorannya`() = runBlocking {
        val id = goals.save(GoalInput(null, "Dana darurat", 10_000_000, null, 2_000_000))
        goals.addEntry(id, 1_000_000, today.minusDays(10))
        goals.addEntry(id, -500_000, today)
        val item = goals.goals.first().single()
        assertEquals(2_500_000L, item.progress.saved)
        assertEquals(3, item.entries.size)
        goals.delete(id)
        assertTrue(goals.goals.first().isEmpty())
        assertFalse(appDataHasRows())
    }

    private suspend fun appDataHasRows() = AppDataRepository(db, prefs).hasAnyData()

    private val posted = Instant.parse("2027-01-15T03:00:00Z")

    @Test fun `notifikasi masuk kotak konfirmasi dan kartu dicocokkan dari 4 digit`() = runBlocking {
        val card = newCard(10_000_000) // last4 = 1234
        automation.setSource("com.bca", "BCA", enabled = true)
        // Cache paket aktif diperbarui lewat Flow; tunggu sebentar alih-alih berlomba.
        withTimeout(3_000) { while (!automation.isEnabled("com.bca")) delay(10) }
        assertFalse(automation.isEnabled("com.example.game"))

        val p = automation.ingest("com.bca", "Transaksi", "Transaksi kartu ****1234 sebesar Rp 125.000 di KOPI KENANGAN pada 15/01", posted)!!
        assertEquals(card, p.creditLineId)
        assertEquals(125_000L, p.amount)
        assertEquals(today, p.occurredOn)
        assertNull(p.category) // belum pernah dikonfirmasi → belum ada kategori
        assertFalse(p.isReady)
        // Belum disimpan sebagai transaksi: limit kartu belum terpotong.
        assertEquals(0L, usedOf(card))
        // OTP tidak masuk kotak.
        assertNull(automation.ingest("com.bca", null, "Kode OTP 123456 jangan berikan", posted))
        assertEquals(1, automation.pending.first().size)
    }

    @Test fun `konfirmasi menulis belanja, memotong limit, menghapus teks, dan mengingat kategori`() = runBlocking {
        val card = newCard(10_000_000)
        val text = "Transaksi kartu ****1234 sebesar Rp 125.000 di KOPI KENANGAN pada 15/01"
        val first = automation.ingest("com.bca", null, text, posted)!!
        automation.confirm(first.id, Category.Food.key)

        assertEquals(125_000L, usedOf(card))
        val entry = spending.observe(january).first().single()
        assertEquals("KOPI KENANGAN", entry.description)
        assertEquals(Category.Food.key, entry.category)
        assertTrue(automation.pending.first().isEmpty())
        // Teks asli tidak tertinggal setelah dikonfirmasi.
        assertNull(db.query("SELECT raw_text FROM pending_transactions WHERE id = ?", arrayOf(first.id)).use { it.moveToFirst(); it.getString(0) })

        // Merchant yang sama sehari kemudian: kategori sudah diingat → siap disimpan.
        val again = automation.ingest("com.bca", null, text, posted.plusSeconds(86_400))!!
        assertEquals(Category.Food.key, again.category)
        assertTrue(again.isReady)
        assertEquals(1, automation.confirmAllReady())
        assertEquals(250_000L, usedOf(card))
    }

    @Test fun `notifikasi ganda ditandai duplikat dan abaikan bisa dibatalkan`() = runBlocking {
        val text = "Pembayaran sebesar Rp 50.000 di INDOMARET berhasil"
        val a = automation.ingest("id.dana", null, text, posted)!!
        val b = automation.ingest("id.dana", null, text, posted.plusSeconds(60))!!
        assertFalse(a.possibleDuplicate)
        assertTrue(b.possibleDuplicate)

        automation.dismiss(b.id)
        assertEquals(1, automation.pending.first().size)
        automation.undoDismiss(b.id)
        assertEquals(2, automation.pending.first().size)
    }

    @Test fun `aset terhapus tidak ikut dan revision naik saat diedit`() = runBlocking {
        val keep = assets.save(AssetInput(null, "Tabungan", AssetCategory.Savings, 10_000_000, null))
        val gone = assets.save(AssetInput(null, "Motor", AssetCategory.Vehicle, 1_200_000, null))
        assets.save(AssetInput(keep, "Tabungan", AssetCategory.Savings, 11_000_000, "naik"))
        assets.delete(gone)
        val list = assets.assets.first()
        assertEquals(listOf(keep), list.map { it.id })
        assertEquals(11_000_000L, list.single().value)
        assertEquals(1L, list.single().revision)
    }
}
