package com.rinaldi.wrathful.data.repository

import com.rinaldi.wrathful.core.model.LoanKind
import com.rinaldi.wrathful.core.model.PrepaymentEffect
import com.rinaldi.wrathful.data.db.WrathfulDatabase
import com.rinaldi.wrathful.data.db.entity.InstallmentEntity
import com.rinaldi.wrathful.data.db.entity.MortgageEntity
import com.rinaldi.wrathful.data.db.entity.MortgagePeriodEntity
import com.rinaldi.wrathful.data.db.entity.MortgagePrepaymentEntity
import com.rinaldi.wrathful.domain.Amortization
import com.rinaldi.wrathful.domain.InstallmentMath
import com.rinaldi.wrathful.domain.LoanStatus
import com.rinaldi.wrathful.domain.Prepayment
import com.rinaldi.wrathful.domain.PrepaymentImpact
import com.rinaldi.wrathful.domain.RatePeriod
import com.rinaldi.wrathful.domain.Schedule
import com.rinaldi.wrathful.domain.key
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

data class InstallmentItem(val installment: InstallmentEntity, val status: LoanStatus) {
    val first: YearMonth get() = YearMonth.from(installment.firstPaymentMonth)
}

data class MortgageItem(
    val mortgage: MortgageEntity,
    val periods: List<MortgagePeriodEntity>,
    val prepayments: List<MortgagePrepaymentEntity>,
    /** Jadwal sebenarnya (dengan perubahan bunga dan prabayar). */
    val schedule: Schedule,
    /** Jadwal yang sama tanpa prabayar — pembanding "efek prabayar". */
    val baseline: Schedule,
    val status: LoanStatus,
) {
    val first: YearMonth get() = YearMonth.from(mortgage.firstPaymentMonth)

    fun currentRateBps(month: YearMonth): Long =
        periods.lastOrNull { YearMonth.from(it.startMonth) <= month }?.interestRateBps ?: mortgage.interestRateBps

    /** Pratinjau sebelum menyimpan prabayar baru. */
    fun preview(amount: Long, date: LocalDate, effect: PrepaymentEffect): PrepaymentImpact {
        val month = YearMonth.from(date)
        val after = Amortization.schedule(
            mortgage.originalLoan, mortgage.tenorMonths, first, mortgage.interestRateBps,
            periods.map { it.toRatePeriod() }, prepayments.map { it.toPrepayment() } + Prepayment(month, amount, effect),
        )
        return Amortization.impact(schedule, after, month).copy(prepaid = amount)
    }
}

/** Satu angsuran (cicilan atau KPR) di bulan tertentu — dipakai Tagihan, Budget, dan pengingat. */
data class LoanDue(
    val kind: LoanKind,
    val id: String,
    val name: String,
    val month: YearMonth,
    val date: LocalDate,
    val amount: Long,
    val paid: Boolean,
)

data class Loans(val installments: List<InstallmentItem>, val mortgages: List<MortgageItem>) {
    val totalRemaining: Long get() = installments.sumOf { it.status.remainingBalance } + mortgages.sumOf { it.status.remainingBalance }
    val isEmpty: Boolean get() = installments.isEmpty() && mortgages.isEmpty()

    fun duesIn(month: YearMonth): List<LoanDue> = buildList {
        installments.forEach { item ->
            val i = item.installment
            if (month >= item.first && month < item.first.plusMonths(i.tenorMonths.toLong())) {
                add(LoanDue(LoanKind.Installment, i.id, i.name, month, InstallmentMath.dueDate(month, i.dueDay), i.monthlyInstallment, month.key() in i.paidMonths))
            }
        }
        mortgages.forEach { item ->
            val m = item.mortgage
            item.schedule.rowFor(month)?.let { row ->
                add(LoanDue(LoanKind.Mortgage, m.id, m.propertyName, month, InstallmentMath.dueDate(month, m.dueDay), row.payment, month.key() in m.paidMonths))
            }
        }
    }

    /** Angsuran belum lunas yang jatuh tempo di [from]..[to] (inklusif). */
    fun unpaidBetween(from: LocalDate, to: LocalDate): Long {
        if (from > to) return 0
        return generateSequence(YearMonth.from(from)) { it.plusMonths(1) }
            .takeWhile { it <= YearMonth.from(to) }
            .flatMap { duesIn(it) }
            .filter { !it.paid && it.date in from..to }
            .sumOf { it.amount }
    }
}

data class InstallmentInput(
    val id: String?,
    val name: String,
    val provider: String?,
    val monthly: Long,
    val tenorMonths: Int,
    val firstMonth: YearMonth,
    val dueDay: Int,
    val paidCount: Int,
)

data class MortgageInput(
    val id: String?,
    val propertyName: String,
    val bankName: String,
    val originalLoan: Long,
    val rateBps: Long,
    val tenorMonths: Int,
    val firstMonth: YearMonth,
    val dueDay: Int,
    val paidCount: Int,
)

private fun MortgagePeriodEntity.toRatePeriod() = RatePeriod(YearMonth.from(startMonth), interestRateBps)
private fun MortgagePrepaymentEntity.toPrepayment() = Prepayment(YearMonth.from(paidOn), amount, effect)

/**
 * "Sudah dibayar N bulan": N bulan pertama ditandai lunas; tanda lunas yang sudah ada setelah
 * bulan ke-N dipertahankan (mis. bulan lalu yang dicentang dari daftar).
 */
internal fun mergePaid(first: YearMonth, count: Int, existing: List<String>): List<String> {
    val prefix = InstallmentMath.firstPaid(first, count)
    val boundary = first.plusMonths(count.toLong()).key()
    return (prefix + existing.filter { it >= boundary }).distinct().sorted()
}

@Singleton
class LoanRepository @Inject constructor(db: WrathfulDatabase, private val clock: Clock) {
    private val dao = db.loanDao()

    val loans: Flow<Loans> = combine(
        dao.observeInstallments(), dao.observeMortgages(), dao.observePeriods(), dao.observePrepayments(),
    ) { installments, mortgages, periods, prepayments ->
        val periodsBy = periods.groupBy { it.mortgageId }
        val prepaysBy = prepayments.groupBy { it.mortgageId }
        Loans(
            installments = installments.map { InstallmentItem(it, it.status()) },
            mortgages = mortgages.map { m -> mortgageItem(m, periodsBy[m.id].orEmpty(), prepaysBy[m.id].orEmpty()) },
        )
    }

    private fun InstallmentEntity.status() =
        InstallmentMath.status(monthlyInstallment, tenorMonths, YearMonth.from(firstPaymentMonth), dueDay, paidMonths)

    private fun mortgageItem(m: MortgageEntity, periods: List<MortgagePeriodEntity>, prepayments: List<MortgagePrepaymentEntity>): MortgageItem {
        val first = YearMonth.from(m.firstPaymentMonth)
        val rates = periods.map { it.toRatePeriod() }
        val schedule = Amortization.schedule(m.originalLoan, m.tenorMonths, first, m.interestRateBps, rates, prepayments.map { it.toPrepayment() })
        val baseline = Amortization.schedule(m.originalLoan, m.tenorMonths, first, m.interestRateBps, rates)
        return MortgageItem(m, periods, prepayments, schedule, baseline, Amortization.status(schedule, m.originalLoan, m.dueDay, m.paidMonths))
    }

    // ---- Cicilan ----

    suspend fun getInstallment(id: String) = dao.getInstallment(id)

    suspend fun saveInstallment(input: InstallmentInput): String {
        require(input.monthly > 0 && input.tenorMonths > 0)
        val existing = input.id?.let { dao.getInstallment(it) }
        val id = existing?.id ?: newId()
        val paid = mergePaid(input.firstMonth, input.paidCount.coerceIn(0, input.tenorMonths), existing?.paidMonths.orEmpty())
        val entity = InstallmentEntity(
            id = id,
            name = input.name.trim(),
            provider = input.provider?.trim()?.ifEmpty { null },
            totalAmount = input.monthly * input.tenorMonths,
            monthlyInstallment = input.monthly,
            remainingBalance = 0,
            remainingMonths = 0,
            firstPaymentMonth = input.firstMonth.atDay(1),
            dueDay = input.dueDay,
            tenorMonths = input.tenorMonths,
            paidMonths = paid,
            revision = (existing?.revision ?: -1) + 1,
            updatedAt = clock.instant(),
        )
        dao.upsertInstallment(entity.withDerived())
        return id
    }

    private fun InstallmentEntity.withDerived(): InstallmentEntity {
        val s = status()
        return copy(remainingBalance = s.remainingBalance, remainingMonths = s.totalCount - s.paidCount)
    }

    suspend fun deleteInstallment(id: String) = dao.softDeleteInstallment(id, clock.instant())

    // ---- KPR ----

    suspend fun getMortgage(id: String) = dao.getMortgage(id)

    suspend fun saveMortgage(input: MortgageInput): String {
        require(input.originalLoan > 0 && input.tenorMonths > 0)
        val existing = input.id?.let { dao.getMortgage(it) }
        val id = existing?.id ?: newId()
        dao.upsertMortgage(
            MortgageEntity(
                id = id,
                propertyName = input.propertyName.trim(),
                bankName = input.bankName.trim(),
                originalLoan = input.originalLoan,
                remainingBalance = input.originalLoan,
                interestRateBps = input.rateBps,
                tenorMonths = input.tenorMonths,
                monthlyInstallment = 0,
                dueDay = input.dueDay,
                paymentCreditLineId = existing?.paymentCreditLineId,
                firstPaymentMonth = input.firstMonth.atDay(1),
                paidMonths = mergePaid(input.firstMonth, input.paidCount.coerceIn(0, input.tenorMonths), existing?.paidMonths.orEmpty()),
                revision = (existing?.revision ?: -1) + 1,
                updatedAt = clock.instant(),
            ),
        )
        refreshMortgage(id)
        return id
    }

    /** Kolom turunan (sisa pokok, cicilan berikutnya) disegarkan setiap kali KPR atau anaknya berubah. */
    private suspend fun refreshMortgage(id: String) {
        val m = dao.getMortgage(id) ?: return
        val item = mortgageItem(m, dao.periodsOf(id), dao.prepaymentsOf(id))
        val updated = m.copy(remainingBalance = item.status.remainingBalance, monthlyInstallment = item.status.nextAmount)
        if (updated != m) dao.upsertMortgage(updated)
    }

    suspend fun deleteMortgage(id: String) {
        val now = clock.instant()
        dao.softDeletePeriodsOf(id, now)
        dao.softDeletePrepaymentsOf(id, now)
        dao.softDeleteMortgage(id, now)
    }

    /** Bunga baru mulai [from]. Periode lain di bulan yang sama diganti, bukan ditumpuk. */
    suspend fun addRateChange(mortgageId: String, from: YearMonth, rateBps: Long) {
        val now = clock.instant()
        dao.periodsOf(mortgageId).filter { YearMonth.from(it.startMonth) == from }.forEach { dao.softDeletePeriod(it.id, now) }
        dao.upsertPeriod(MortgagePeriodEntity(newId(), mortgageId, from.atDay(1), null, rateBps, updatedAt = now))
        refreshMortgage(mortgageId)
    }

    suspend fun deleteRateChange(mortgageId: String, periodId: String) {
        dao.softDeletePeriod(periodId, clock.instant())
        refreshMortgage(mortgageId)
    }

    suspend fun addPrepayment(mortgageId: String, amount: Long, date: LocalDate, effect: PrepaymentEffect) {
        require(amount > 0)
        dao.upsertPrepayment(MortgagePrepaymentEntity(newId(), mortgageId, amount, date, effect, updatedAt = clock.instant()))
        refreshMortgage(mortgageId)
    }

    suspend fun deletePrepayment(mortgageId: String, prepaymentId: String) {
        dao.softDeletePrepayment(prepaymentId, clock.instant())
        refreshMortgage(mortgageId)
    }

    // ---- Bersama ----

    suspend fun setPaid(kind: LoanKind, id: String, month: YearMonth, paid: Boolean) {
        val key = month.key()
        fun List<String>.toggled() = if (paid) (this + key).distinct().sorted() else this - key
        when (kind) {
            LoanKind.Installment -> {
                val i = dao.getInstallment(id) ?: return
                val months = i.paidMonths.toggled()
                if (months == i.paidMonths) return
                dao.upsertInstallment(i.copy(paidMonths = months, revision = i.revision + 1, updatedAt = clock.instant()).withDerived())
            }
            LoanKind.Mortgage -> {
                val m = dao.getMortgage(id) ?: return
                val months = m.paidMonths.toggled()
                if (months == m.paidMonths) return
                dao.upsertMortgage(m.copy(paidMonths = months, revision = m.revision + 1, updatedAt = clock.instant()))
                refreshMortgage(id)
            }
        }
    }
}
