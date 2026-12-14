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
import com.rinaldi.wrathful.core.designsystem.component.AmountInput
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

/** Field bilangan bulat kecil (tenor, bulan terbayar). */
@Composable
private fun CountInput(value: String, onChange: (String) -> Unit, label: String, error: String?, supporting: String? = null) {
    TextInput(
        value, { if (it.all(Char::isDigit)) onChange(it) }, label,
        error = error, supporting = supporting, keyboardType = KeyboardType.Number, maxLength = 3,
    )
}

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
        TextInput(
            vm.name, { vm.name = it }, stringResource(R.string.installment_name),
            error = if (vm.showErrors && vm.name.isBlank()) stringResource(R.string.field_required) else null,
            capitalization = KeyboardCapitalization.Sentences, maxLength = 50,
        )
        TextInput(vm.provider, { vm.provider = it }, stringResource(R.string.installment_provider), capitalization = KeyboardCapitalization.Words, maxLength = 40)
        AmountInput(
            vm.monthlyText, { vm.monthlyText = it }, stringResource(R.string.loan_monthly), currency,
            error = if (vm.showErrors && vm.monthly(currency) == null) stringResource(R.string.field_amount_invalid) else null,
        )
        CountInput(
            vm.tenorText, { vm.tenorText = it }, stringResource(R.string.loan_tenor_months),
            error = if (vm.showErrors && vm.tenor == null) stringResource(R.string.loan_tenor_invalid) else null,
        )
        MonthInput(YearMonth.from(vm.firstDate), { vm.firstDate = it.atDay(1) }, stringResource(R.string.loan_first_month))
        SelectInput(stringResource(R.string.bill_due_day), (1..31).toList(), vm.dueDay, { stringResource(R.string.day_n, it) }, { vm.dueDay = it })
        CountInput(
            vm.paidText, { vm.paidText = it }, stringResource(R.string.loan_paid_count),
            error = if (vm.showErrors && vm.paid == null) stringResource(R.string.loan_paid_invalid) else null,
            supporting = stringResource(R.string.loan_paid_count_hint),
        )
        val monthly = vm.monthly(currency)
        val tenor = vm.tenor
        if (monthly != null && tenor != null) {
            val last = YearMonth.from(vm.firstDate).plusMonths(tenor - 1L)
            FormNote(stringResource(R.string.installment_summary, money(monthly * tenor), formatMonth(last)))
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
        TextInput(
            vm.property, { vm.property = it }, stringResource(R.string.mortgage_property),
            error = if (vm.showErrors && vm.property.isBlank()) required else null,
            capitalization = KeyboardCapitalization.Words, maxLength = 50,
        )
        TextInput(
            vm.bank, { vm.bank = it }, stringResource(R.string.mortgage_bank),
            error = if (vm.showErrors && vm.bank.isBlank()) required else null,
            capitalization = KeyboardCapitalization.Words, maxLength = 40,
        )
        AmountInput(
            vm.loanText, { vm.loanText = it }, stringResource(R.string.mortgage_loan), currency,
            error = if (vm.showErrors && vm.loan(currency) == null) stringResource(R.string.field_amount_invalid) else null,
        )
        TextInput(
            vm.rateText, { t -> if (t.all { it.isDigit() || it == '.' || it == ',' }) vm.rateText = t }, stringResource(R.string.mortgage_rate),
            error = if (vm.showErrors && vm.rate == null) stringResource(R.string.mortgage_rate_invalid) else null,
            supporting = stringResource(R.string.mortgage_rate_hint),
            keyboardType = KeyboardType.Decimal, maxLength = 6,
        )
        CountInput(
            vm.tenorText, { vm.tenorText = it }, stringResource(R.string.loan_tenor_months),
            error = if (vm.showErrors && vm.tenor == null) stringResource(R.string.loan_tenor_invalid) else null,
            supporting = vm.tenor?.let { stringResource(R.string.loan_tenor_years, it / 12, it % 12) },
        )
        MonthInput(YearMonth.from(vm.firstDate), { vm.firstDate = it.atDay(1) }, stringResource(R.string.loan_first_month))
        SelectInput(stringResource(R.string.bill_due_day), (1..31).toList(), vm.dueDay, { stringResource(R.string.day_n, it) }, { vm.dueDay = it })
        CountInput(
            vm.paidText, { vm.paidText = it }, stringResource(R.string.loan_paid_count),
            error = if (vm.showErrors && vm.paid == null) stringResource(R.string.loan_paid_invalid) else null,
            supporting = stringResource(R.string.loan_paid_count_hint),
        )
        val loan = vm.loan(currency)
        val rate = vm.rate
        val tenor = vm.tenor
        if (loan != null && rate != null && tenor != null) {
            FormNote(stringResource(R.string.mortgage_payment_preview, money(Amortization.payment(loan, rate, tenor))))
            if (vm.isEdit) FormNote(stringResource(R.string.mortgage_edit_note))
        }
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
