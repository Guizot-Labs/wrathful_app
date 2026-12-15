package com.rinaldi.wrathful.feature.spending

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.ui.Modifier
import com.rinaldi.wrathful.core.designsystem.component.BigAmountField
import com.rinaldi.wrathful.core.designsystem.component.ChipRow
import com.rinaldi.wrathful.core.designsystem.component.ConfirmDeleteDialog
import com.rinaldi.wrathful.core.designsystem.component.DateChip
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.FormScreen
import com.rinaldi.wrathful.core.designsystem.component.MenuChip
import com.rinaldi.wrathful.core.designsystem.component.PillTextField
import com.rinaldi.wrathful.core.designsystem.component.SegmentedInput
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.model.Categories
import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.LocalCategories
import com.rinaldi.wrathful.data.repository.CategoryRepository
import com.rinaldi.wrathful.feature.categories.CategoryMenuChip
import com.rinaldi.wrathful.data.db.entity.CreditLineEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.AutomationRepository
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.data.repository.EntryInput
import com.rinaldi.wrathful.data.repository.SpendingRepository
import com.rinaldi.wrathful.domain.AmountParser
import com.rinaldi.wrathful.ui.EntryFormKey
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
import java.time.Clock
import java.time.LocalDate

@HiltViewModel(assistedFactory = EntryFormViewModel.Factory::class)
class EntryFormViewModel @AssistedInject constructor(
    @Assisted private val key: EntryFormKey,
    private val spending: SpendingRepository,
    cards: CardRepository,
    private val preferences: UserPreferencesRepository,
    private val automation: AutomationRepository,
    private val categories: CategoryRepository,
    clock: Clock,
) : ViewModel() {

    @AssistedFactory interface Factory { fun create(key: EntryFormKey): EntryFormViewModel }

    val isEdit = key.entryId != null
    var type by mutableStateOf(if (key.income) EntryType.Income else EntryType.Expense)
        private set
    var amountText by mutableStateOf("")
    /** Key kategori. */
    var category by mutableStateOf(if (key.income) Category.Salary.key else Category.Food.key)
    var description by mutableStateOf("")
    var date by mutableStateOf(LocalDate.now(clock))
    var cardId by mutableStateOf(key.cardId)
    /** Mata uang entri: utama untuk entri baru, asli untuk entri lama. */
    var currency by mutableStateOf<Currency?>(null)
        private set
    var isForeign by mutableStateOf(false)
        private set
    var showErrors by mutableStateOf(false)
    var done by mutableStateOf(false)
        private set

    val cards: StateFlow<List<CreditLineEntity>> = cards.wallet.map { w -> w.cards.map { it.card } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val main = preferences.preferences.first().mainCurrency
            val known = categories.current()
            // Kategori awal = kategori pertama yang terlihat (bawaan bisa disembunyikan/diurutkan).
            if (key.entryId == null) category = known.first(type).key
            val entry = key.entryId?.let { spending.get(it) }
            val pending = if (entry == null) key.pendingId?.let { automation.getPending(it) } else null
            if (pending != null) {
                // Dari catat otomatis: isi dengan hasil bacaan notifikasi, pengguna tinggal mengoreksi.
                currency = main
                type = pending.type
                amountText = AmountParser.toInput(pending.amount, main)
                category = pending.category?.takeIf { known.typeOf(it) == pending.type } ?: Categories.fallback(pending.type)
                description = pending.merchant.orEmpty()
                date = pending.occurredOn
                cardId = pending.creditLineId.takeIf { pending.type == EntryType.Expense }
            } else if (entry == null) {
                currency = main
            } else {
                val c = Currency.fromCode(entry.currency)
                currency = c
                isForeign = c != main
                type = entry.type
                amountText = AmountParser.toInput(entry.amount, c)
                category = entry.category
                description = entry.description.orEmpty()
                date = entry.occurredOn
                cardId = entry.creditLineId
            }
        }
    }

    fun changeType(t: EntryType, known: Categories) {
        if (t == type) return
        type = t
        // Kategori harus cocok dengan jenis; pemasukan tidak dibayar dengan kartu.
        if (known.typeOf(category) != t) category = known.first(t).key
        if (t == EntryType.Income) cardId = null
    }

    fun amount(): Long? = currency?.let { c -> AmountParser.parse(amountText, c)?.takeIf { it > 0 } }

    fun save() {
        showErrors = true
        val amount = amount() ?: return
        viewModelScope.launch {
            spending.save(EntryInput(key.entryId, type, amount, category, description, date, if (type == EntryType.Expense) cardId else null))
            key.pendingId?.let { automation.completeFromForm(it, description, category) }
            done = true
        }
    }

    fun delete() = viewModelScope.launch {
        key.entryId?.let { spending.delete(it) }
        done = true
    }
}

@Composable
fun EntryFormScreen(key: EntryFormKey, actions: ShellActions) {
    val vm = hiltViewModel<EntryFormViewModel, EntryFormViewModel.Factory>(creationCallback = { it.create(key) })
    val cards by vm.cards.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val currency = vm.currency ?: return

    LaunchedEffect(vm.done) { if (vm.done) actions.back() }

    val selectedCard = cards.firstOrNull { it.id == vm.cardId }

    FormScreen(
        title = stringResource(if (vm.isEdit) R.string.entry_form_edit else R.string.entry_form_new),
        onBack = actions.back,
        onSave = vm::save,
        onDelete = if (vm.isEdit) ({ confirmDelete = true }) else null,
        headerCenter = {
            val known = LocalCategories.current
            SegmentedInput(EntryType.entries, vm.type, { stringResource(it.label) }, { vm.changeType(it, known) })
        },
    ) {
        BigAmountField(
            vm.amountText, { vm.amountText = it }, currency, stringResource(R.string.field_amount),
            error = if (vm.showErrors && vm.amount() == null) stringResource(R.string.field_amount_invalid) else null,
            caption = if (vm.isForeign) stringResource(R.string.entry_foreign_note, currency.code) else null,
            modifier = Modifier.padding(vertical = Spacing.md),
        )
        PillTextField(vm.description, { vm.description = it }, stringResource(R.string.field_description))
        ChipRow {
            DateChip(vm.date, { vm.date = it })
            CategoryMenuChip(vm.type, vm.category, { vm.category = it })
            if (vm.type == EntryType.Expense && cards.isNotEmpty()) {
                MenuChip(
                    options = listOf<String?>(null) + cards.map { it.id },
                    selected = vm.cardId,
                    optionLabel = { id ->
                        val c = cards.firstOrNull { it.id == id }
                        if (c == null) stringResource(R.string.entry_paid_cash)
                        else listOfNotNull(c.bankName, c.last4?.let { "••$it" }).joinToString(" ")
                    },
                    onSelect = { vm.cardId = it },
                    icon = Icons.Outlined.CreditCard,
                )
            }
        }
        if (vm.type == EntryType.Expense && selectedCard?.type?.hasLimit == true) {
            FormNote(stringResource(R.string.entry_card_limit_note), Modifier.fillMaxWidth())
        }
    }

    if (confirmDelete) {
        val cardName = selectedCard?.takeIf { it.type.hasLimit }?.bankName
        ConfirmDeleteDialog(
            title = stringResource(R.string.entry_delete_title),
            body = if (cardName != null) stringResource(R.string.entry_delete_body_card, cardName) else stringResource(R.string.entry_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
}
