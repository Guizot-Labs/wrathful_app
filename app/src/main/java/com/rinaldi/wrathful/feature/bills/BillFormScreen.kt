package com.rinaldi.wrathful.feature.bills

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.core.designsystem.component.BigAmountField
import com.rinaldi.wrathful.core.designsystem.component.ChipRow
import com.rinaldi.wrathful.core.designsystem.component.ConfirmDeleteDialog
import com.rinaldi.wrathful.core.designsystem.component.DayGrid
import com.rinaldi.wrathful.core.designsystem.component.FormScreen
import com.rinaldi.wrathful.core.designsystem.component.IconTile
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.component.MenuChip
import com.rinaldi.wrathful.core.designsystem.component.PillTextField
import com.rinaldi.wrathful.core.designsystem.component.SwitchRow
import com.rinaldi.wrathful.core.model.BillFrequency
import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.monthName
import com.rinaldi.wrathful.core.ui.visual
import com.rinaldi.wrathful.core.ui.weekdayName
import com.rinaldi.wrathful.data.db.entity.CreditLineEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.BillInput
import com.rinaldi.wrathful.data.repository.BillRepository
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.domain.AmountParser
import com.rinaldi.wrathful.ui.BillFormKey
import com.rinaldi.wrathful.ui.ShellActions
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = BillFormViewModel.Factory::class)
class BillFormViewModel @AssistedInject constructor(
    @Assisted private val billId: String?,
    private val bills: BillRepository,
    cards: CardRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    @AssistedFactory interface Factory { fun create(billId: String?): BillFormViewModel }

    val isEdit = billId != null
    var name by mutableStateOf("")
    var amountText by mutableStateOf("")
    var category by mutableStateOf(Category.Subscriptions)
    var frequency by mutableStateOf(BillFrequency.Monthly)
        private set
    var dueDay by mutableStateOf(1)
    var dueMonth by mutableStateOf(1)
    var cardId by mutableStateOf<String?>(null)
    var autoDebit by mutableStateOf(false)
    var showErrors by mutableStateOf(false)
    var done by mutableStateOf(false)
        private set

    val cards: StateFlow<List<CreditLineEntity>> = cards.wallet.map { w -> w.cards.map { it.card } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (billId != null) viewModelScope.launch {
            val currency = preferences.preferences.first().mainCurrency
            bills.get(billId)?.let { b ->
                name = b.name
                amountText = AmountParser.toInput(b.amount, currency)
                category = Category.of(b.category)
                frequency = b.frequency
                dueDay = b.dueDay
                dueMonth = b.dueMonth ?: 1
                cardId = b.paymentCreditLineId
                autoDebit = b.autoDebit
            }
        }
    }

    fun changeFrequency(f: BillFrequency) {
        frequency = f
        // Rentang hari berbeda: mingguan 1–7 (hari), lainnya 1–31 (tanggal).
        if (f == BillFrequency.Weekly && dueDay > 7) dueDay = 1
    }

    fun amount(currency: Currency) = AmountParser.parse(amountText, currency)?.takeIf { it > 0 }

    fun save(currency: Currency) {
        showErrors = true
        val amount = amount(currency) ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            bills.save(BillInput(billId, name, amount, category.key, frequency, dueDay, dueMonth, autoDebit, cardId))
            done = true
        }
    }

    fun delete() = viewModelScope.launch {
        billId?.let { bills.delete(it) }
        done = true
    }
}

@Composable
fun BillFormScreen(key: BillFormKey, actions: ShellActions) {
    val vm = hiltViewModel<BillFormViewModel, BillFormViewModel.Factory>(creationCallback = { it.create(key.billId) })
    val cards by vm.cards.collectAsStateWithLifecycle()
    val currency = LocalMainCurrency.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(vm.done) { if (vm.done) actions.back() }

    FormScreen(
        title = stringResource(if (vm.isEdit) R.string.bill_form_edit else R.string.bill_form_new),
        onBack = actions.back,
        onSave = { vm.save(currency) },
        onDelete = if (vm.isEdit) ({ confirmDelete = true }) else null,
    ) {
        val visual = vm.category.visual
        // Ikon kategori besar di atas nominal: penanda visual tagihan ini.
        IconTile(visual.icon, visual.color, Modifier.align(Alignment.CenterHorizontally).size(64.dp))
        BigAmountField(
            vm.amountText, { vm.amountText = it }, currency, stringResource(R.string.field_amount),
            error = if (vm.showErrors && vm.amount(currency) == null) stringResource(R.string.field_amount_invalid) else null,
            caption = "${currency.code} · ${stringResource(vm.frequency.label)}",
        )
        PillTextField(
            vm.name, { vm.name = it }, stringResource(R.string.field_name),
            error = if (vm.showErrors && vm.name.isBlank()) stringResource(R.string.field_required) else null,
            capitalization = KeyboardCapitalization.Words, maxLength = 50,
        )
        ChipRow {
            MenuChip(BillFrequency.entries, vm.frequency, { stringResource(it.label) }, vm::changeFrequency, icon = Icons.Outlined.EventRepeat)
            when (vm.frequency) {
                BillFrequency.Weekly -> MenuChip((1..7).toList(), vm.dueDay, { weekdayName(it) }, { vm.dueDay = it }, icon = Icons.Outlined.CalendarMonth)
                BillFrequency.Yearly -> MenuChip((1..12).toList(), vm.dueMonth, { monthName(it) }, { vm.dueMonth = it }, icon = Icons.Outlined.CalendarMonth)
                BillFrequency.Monthly -> Unit
            }
            MenuChip(
                options = Category.forType(EntryType.Expense),
                selected = vm.category,
                optionLabel = { stringResource(it.visual.label) },
                onSelect = { vm.category = it },
                optionIcon = { it.visual.icon to it.visual.color },
            )
            if (cards.isNotEmpty()) {
                MenuChip(
                    options = listOf<String?>(null) + cards.map { it.id },
                    selected = vm.cardId,
                    optionLabel = { id ->
                        cards.firstOrNull { it.id == id }?.let { c -> listOfNotNull(c.bankName, c.last4?.let { "••$it" }).joinToString(" ") }
                            ?: stringResource(R.string.bill_pay_manual)
                    },
                    onSelect = { vm.cardId = it; if (it == null) vm.autoDebit = false },
                    icon = Icons.Outlined.CreditCard,
                )
            }
        }
        if (vm.frequency != BillFrequency.Weekly) {
            DayGrid(
                selected = vm.dueDay,
                onSelect = { vm.dueDay = it },
                label = stringResource(R.string.bill_due_day) + " · " + stringResource(R.string.day_n_end_hint),
            )
        }
        if (cards.isNotEmpty() && vm.cardId != null) {
            SwitchRow(
                title = stringResource(R.string.bill_auto_debit),
                subtitle = stringResource(R.string.bill_auto_debit_desc),
                checked = vm.autoDebit,
                onCheckedChange = { vm.autoDebit = it },
                enabled = vm.cardId != null,
            )
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.bill_delete_title),
            body = stringResource(R.string.bill_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
}
