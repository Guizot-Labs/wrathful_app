package com.rinaldi.wrathful.feature.loans

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.rinaldi.wrathful.core.designsystem.component.BigAmountField
import com.rinaldi.wrathful.core.designsystem.component.FormError
import com.rinaldi.wrathful.core.designsystem.component.InsetDivider
import com.rinaldi.wrathful.core.designsystem.component.InsetGroup
import com.rinaldi.wrathful.core.designsystem.component.InsetMonthRow
import com.rinaldi.wrathful.core.designsystem.component.InsetSelectRow
import com.rinaldi.wrathful.core.designsystem.component.InsetTextRow
import com.rinaldi.wrathful.core.designsystem.component.PillTextField
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.component.ConfirmDeleteDialog
import com.rinaldi.wrathful.core.designsystem.component.MonthInput
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.FormScreen
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.component.SelectInput
import com.rinaldi.wrathful.core.designsystem.component.TextInput
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.formatMonth
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.InstallmentInput
import com.rinaldi.wrathful.data.repository.LoanRepository
import com.rinaldi.wrathful.data.repository.MortgageInput
import com.rinaldi.wrathful.domain.AmountParser
import com.rinaldi.wrathful.domain.Amortization
import com.rinaldi.wrathful.domain.InstallmentMath
import com.rinaldi.wrathful.domain.RateParser
import com.rinaldi.wrathful.ui.InstallmentFormKey
import com.rinaldi.wrathful.ui.MortgageFormKey
import com.rinaldi.wrathful.ui.ShellActions
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private const val MAX_TENOR = 600

// ---------------------------------------------------------------- Cicilan

@HiltViewModel(assistedFactory = InstallmentFormViewModel.Factory::class)
class InstallmentFormViewModel @AssistedInject constructor(
    @Assisted private val installmentId: String?,
    private val loans: LoanRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    @AssistedFactory interface Factory { fun create(installmentId: String?): InstallmentFormViewModel }

    val isEdit = installmentId != null
    var name by mutableStateOf("")
    var provider by mutableStateOf("")
    var monthlyText by mutableStateOf("")
    var tenorText by mutableStateOf("12")
    var firstDate by mutableStateOf(LocalDate.now().withDayOfMonth(1))
    var dueDay by mutableStateOf(LocalDate.now().dayOfMonth.coerceAtMost(28))
    var paidText by mutableStateOf("0")
    var showErrors by mutableStateOf(false)
    var done by mutableStateOf(false)
        private set

    init {
        if (installmentId != null) viewModelScope.launch {
            val currency = preferences.preferences.first().mainCurrency
            loans.getInstallment(installmentId)?.let { i ->
                name = i.name
                provider = i.provider.orEmpty()
                monthlyText = AmountParser.toInput(i.monthlyInstallment, currency)
                tenorText = i.tenorMonths.toString()
                firstDate = i.firstPaymentMonth
                dueDay = i.dueDay ?: 1
                paidText = InstallmentMath.leadingPaid(YearMonth.from(i.firstPaymentMonth), i.tenorMonths, i.paidMonths).toString()
            }
        }
    }

    fun monthly(currency: Currency) = AmountParser.parse(monthlyText, currency)?.takeIf { it > 0 }
    val tenor: Int? get() = tenorText.toIntOrNull()?.takeIf { it in 1..MAX_TENOR }
    val paid: Int? get() = paidText.ifEmpty { "0" }.toIntOrNull()?.takeIf { p -> p >= 0 && p <= (tenor ?: 0) }

    fun save(currency: Currency) {
        showErrors = true
        val monthly = monthly(currency) ?: return
        val tenor = tenor ?: return
        val paid = paid ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            loans.saveInstallment(InstallmentInput(installmentId, name, provider, monthly, tenor, YearMonth.from(firstDate), dueDay, paid))
            done = true
        }
    }

    fun delete() = viewModelScope.launch {
        installmentId?.let { loans.deleteInstallment(it) }
        done = true
    }
}

@Composable
fun InstallmentFormScreen(key: InstallmentFormKey, actions: ShellActions) {
    val vm = hiltViewModel<InstallmentFormViewModel, InstallmentFormViewModel.Factory>(creationCallback = { it.create(key.installmentId) })
    val currency = LocalMainCurrency.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vm.done) { if (vm.done) actions.back() }

    FormScreen(
        title = stringResource(if (vm.isEdit) R.string.installment_form_edit else R.string.add_installment),
        onBack = actions.back,
        onSave = { vm.save(currency) },
        onDelete = if (vm.isEdit) ({ confirmDelete = true }) else null,
    ) {
        val monthly = vm.monthly(currency)
        val tenor = vm.tenor
        BigAmountField(
            vm.monthlyText, { vm.monthlyText = it }, currency, stringResource(R.string.loan_monthly),
            error = if (vm.showErrors && monthly == null) stringResource(R.string.field_amount_invalid) else null,
            caption = stringResource(R.string.loan_monthly),
            modifier = Modifier.padding(vertical = Spacing.md),
        )
        PillTextField(
            vm.name, { vm.name = it }, stringResource(R.string.installment_name),
            error = if (vm.showErrors && vm.name.isBlank()) stringResource(R.string.field_required) else null,
            maxLength = 50,
        )
        val tenorErr = vm.showErrors && tenor == null
        val paidErr = vm.showErrors && vm.paid == null
        InsetGroup {
            InsetTextRow(stringResource(R.string.installment_provider), vm.provider, { vm.provider = it }, maxLength = 40)
            InsetDivider()
            InsetTextRow(
                stringResource(R.string.loan_tenor_months), vm.tenorText, { if (it.all(Char::isDigit)) vm.tenorText = it },
                placeholder = "12", keyboardType = KeyboardType.Number, capitalization = KeyboardCapitalization.None,
                maxLength = 3, error = tenorErr,
            )
            InsetDivider()
            InsetMonthRow(stringResource(R.string.loan_first_month), YearMonth.from(vm.firstDate)) { vm.firstDate = it.atDay(1) }
            InsetDivider()
            InsetSelectRow(stringResource(R.string.bill_due_day), (1..31).toList(), vm.dueDay, { stringResource(R.string.day_n, it) }, { vm.dueDay = it })
            InsetDivider()
            InsetTextRow(
                stringResource(R.string.loan_paid_count), vm.paidText, { if (it.all(Char::isDigit)) vm.paidText = it },
                placeholder = "0", keyboardType = KeyboardType.Number, capitalization = KeyboardCapitalization.None,
                maxLength = 3, error = paidErr,
            )
        }
        when {
            tenorErr -> FormError(stringResource(R.string.loan_tenor_invalid))
            paidErr -> FormError(stringResource(R.string.loan_paid_invalid))
            monthly != null && tenor != null -> {
                val last = YearMonth.from(vm.firstDate).plusMonths(tenor - 1L)
                FormNote(stringResource(R.string.installment_summary, money(monthly * tenor), formatMonth(last)))
            }
            else -> FormNote(stringResource(R.string.loan_paid_count_hint))
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.installment_delete_title),
            body = stringResource(R.string.loan_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
}

// ---------------------------------------------------------------- KPR

@HiltViewModel(assistedFactory = MortgageFormViewModel.Factory::class)
class MortgageFormViewModel @AssistedInject constructor(
    @Assisted private val mortgageId: String?,
    private val loans: LoanRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    @AssistedFactory interface Factory { fun create(mortgageId: String?): MortgageFormViewModel }

    val isEdit = mortgageId != null
    var property by mutableStateOf("")
    var bank by mutableStateOf("")
    var loanText by mutableStateOf("")
    var rateText by mutableStateOf("")
    var tenorText by mutableStateOf("240")
    var firstDate by mutableStateOf(LocalDate.now().withDayOfMonth(1))
    var dueDay by mutableStateOf(LocalDate.now().dayOfMonth.coerceAtMost(28))
    var paidText by mutableStateOf("0")
    var showErrors by mutableStateOf(false)
    var done by mutableStateOf(false)
        private set

    init {
        if (mortgageId != null) viewModelScope.launch {
            val currency = preferences.preferences.first().mainCurrency
            loans.getMortgage(mortgageId)?.let { m ->
                property = m.propertyName
                bank = m.bankName
                loanText = AmountParser.toInput(m.originalLoan, currency)
                rateText = RateParser.toInput(m.interestRateBps)
                tenorText = m.tenorMonths.toString()
                firstDate = m.firstPaymentMonth
                dueDay = m.dueDay ?: 1
                paidText = InstallmentMath.leadingPaid(YearMonth.from(m.firstPaymentMonth), m.tenorMonths, m.paidMonths).toString()
            }
        }
    }

    fun loan(currency: Currency) = AmountParser.parse(loanText, currency)?.takeIf { it > 0 }
    val rate: Long? get() = RateParser.parse(rateText)
    val tenor: Int? get() = tenorText.toIntOrNull()?.takeIf { it in 1..MAX_TENOR }
    val paid: Int? get() = paidText.ifEmpty { "0" }.toIntOrNull()?.takeIf { p -> p >= 0 && p <= (tenor ?: 0) }

    fun save(currency: Currency) {
        showErrors = true
        val loan = loan(currency) ?: return
        val rate = rate ?: return
        val tenor = tenor ?: return
        val paid = paid ?: return
        if (property.isBlank() || bank.isBlank()) return
        viewModelScope.launch {
            loans.saveMortgage(MortgageInput(mortgageId, property, bank, loan, rate, tenor, YearMonth.from(firstDate), dueDay, paid))
            done = true
        }
    }

    fun delete() = viewModelScope.launch {
        mortgageId?.let { loans.deleteMortgage(it) }
        done = true
    }
}

@Composable
fun MortgageFormScreen(key: MortgageFormKey, actions: ShellActions) {
    val vm = hiltViewModel<MortgageFormViewModel, MortgageFormViewModel.Factory>(creationCallback = { it.create(key.mortgageId) })
    val currency = LocalMainCurrency.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vm.done) { if (vm.done) actions.back() }
    val required = stringResource(R.string.field_required)

    FormScreen(
        title = stringResource(if (vm.isEdit) R.string.mortgage_form_edit else R.string.add_mortgage),
        onBack = actions.back,
        onSave = { vm.save(currency) },
        onDelete = if (vm.isEdit) ({ confirmDelete = true }) else null,
    ) {
        val loan = vm.loan(currency)
        val rate = vm.rate
        val tenor = vm.tenor
        val payment = if (loan != null && rate != null && tenor != null) Amortization.payment(loan, rate, tenor) else null
        // Pokok pinjaman sebagai nominal utama; angsuran per bulan langsung terlihat di bawahnya.
        BigAmountField(
            vm.loanText, { vm.loanText = it }, currency, stringResource(R.string.mortgage_loan),
            error = if (vm.showErrors && loan == null) stringResource(R.string.field_amount_invalid) else null,
            caption = payment?.let { stringResource(R.string.mortgage_payment_preview, money(it)) } ?: stringResource(R.string.mortgage_loan),
            modifier = Modifier.padding(vertical = Spacing.md),
        )
        val propErr = vm.showErrors && vm.property.isBlank()
        val bankErr = vm.showErrors && vm.bank.isBlank()
        InsetGroup {
            InsetTextRow(stringResource(R.string.mortgage_property), vm.property, { vm.property = it }, placeholder = required, maxLength = 50, error = propErr)
            InsetDivider()
            InsetTextRow(stringResource(R.string.mortgage_bank), vm.bank, { vm.bank = it }, placeholder = required, maxLength = 40, error = bankErr)
        }
        val rateErr = vm.showErrors && rate == null
        val tenorErr = vm.showErrors && tenor == null
        val paidErr = vm.showErrors && vm.paid == null
        InsetGroup {
            InsetTextRow(
                stringResource(R.string.mortgage_rate), vm.rateText,
                { t -> if (t.all { it.isDigit() || it == '.' || it == ',' }) vm.rateText = t },
                placeholder = "0", keyboardType = KeyboardType.Decimal, capitalization = KeyboardCapitalization.None,
                maxLength = 6, suffix = "%", error = rateErr,
            )
            InsetDivider()
            InsetTextRow(
                stringResource(R.string.loan_tenor_months), vm.tenorText, { if (it.all(Char::isDigit)) vm.tenorText = it },
                placeholder = "240", keyboardType = KeyboardType.Number, capitalization = KeyboardCapitalization.None,
                maxLength = 3, error = tenorErr,
            )
            InsetDivider()
            InsetMonthRow(stringResource(R.string.loan_first_month), YearMonth.from(vm.firstDate)) { vm.firstDate = it.atDay(1) }
            InsetDivider()
            InsetSelectRow(stringResource(R.string.bill_due_day), (1..31).toList(), vm.dueDay, { stringResource(R.string.day_n, it) }, { vm.dueDay = it })
            InsetDivider()
            InsetTextRow(
                stringResource(R.string.loan_paid_count), vm.paidText, { if (it.all(Char::isDigit)) vm.paidText = it },
                placeholder = "0", keyboardType = KeyboardType.Number, capitalization = KeyboardCapitalization.None,
                maxLength = 3, error = paidErr,
            )
        }
        when {
            propErr || bankErr -> FormError(required)
            rateErr -> FormError(stringResource(R.string.mortgage_rate_invalid))
            tenorErr -> FormError(stringResource(R.string.loan_tenor_invalid))
            paidErr -> FormError(stringResource(R.string.loan_paid_invalid))
            else -> {
                tenor?.let { FormNote(stringResource(R.string.loan_tenor_years, it / 12, it % 12)) }
                FormNote(stringResource(R.string.mortgage_rate_hint) + " " + stringResource(R.string.loan_paid_count_hint))
            }
        }
        if (payment != null && vm.isEdit) FormNote(stringResource(R.string.mortgage_edit_note))
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.mortgage_delete_title),
            body = stringResource(R.string.loan_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
}
