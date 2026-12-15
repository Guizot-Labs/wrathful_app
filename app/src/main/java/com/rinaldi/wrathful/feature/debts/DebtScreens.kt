package com.rinaldi.wrathful.feature.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material.icons.automirrored.outlined.CallReceived
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.AmountDateDialog
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.outlined.NotificationsActive
import com.rinaldi.wrathful.core.designsystem.component.BigAmountField
import com.rinaldi.wrathful.core.designsystem.component.ChipRow
import com.rinaldi.wrathful.core.designsystem.component.DateChip
import com.rinaldi.wrathful.core.designsystem.component.MenuChip
import com.rinaldi.wrathful.core.designsystem.component.OptionalChip
import com.rinaldi.wrathful.core.designsystem.component.PillTextField
import com.rinaldi.wrathful.core.designsystem.component.ConfirmDeleteDialog
import com.rinaldi.wrathful.core.designsystem.component.DateInput
import com.rinaldi.wrathful.core.designsystem.component.DetailScreen
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.FormScreen
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.ListRow
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.component.PageTitle
import com.rinaldi.wrathful.core.designsystem.component.outlinedButtonColors
import com.rinaldi.wrathful.core.designsystem.component.QuickAmount
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.SegmentedInput
import com.rinaldi.wrathful.core.designsystem.component.SelectInput
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.component.SwitchRow
import com.rinaldi.wrathful.core.designsystem.component.TextInput
import com.rinaldi.wrathful.core.designsystem.component.TxnRow
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.DebtKind
import com.rinaldi.wrathful.core.model.keyedOf
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.formatDate
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.data.repository.DebtEvent
import com.rinaldi.wrathful.data.repository.DebtInput
import com.rinaldi.wrathful.data.repository.DebtItem
import com.rinaldi.wrathful.data.repository.DebtRepository
import com.rinaldi.wrathful.data.repository.Debts
import com.rinaldi.wrathful.domain.AmountParser
import com.rinaldi.wrathful.domain.DebtMath
import com.rinaldi.wrathful.ui.DebtDetailKey
import com.rinaldi.wrathful.ui.DebtFormKey
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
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
import java.time.temporal.ChronoUnit
import javax.inject.Inject

fun debtKindOf(key: String): DebtKind = keyedOf(key, DebtKind.Receivable)

private val DebtKind.tint get() = if (this == DebtKind.Receivable) CategoryPalette.green else CategoryPalette.orange
private val DebtKind.rowIcon get() = if (this == DebtKind.Receivable) Icons.AutoMirrored.Outlined.CallMade else Icons.AutoMirrored.Outlined.CallReceived

/** Yang belum lunas dulu (jatuh tempo terdekat di atas), yang lunas di bawah. */
private fun List<DebtItem>.sortedForList() =
    sortedWith(compareBy<DebtItem> { it.balance.settled }.thenBy { it.dueDate ?: LocalDate.MAX }.thenByDescending { it.createdAt })

@HiltViewModel
class DebtsViewModel @Inject constructor(debts: DebtRepository, private val clock: Clock) : ViewModel() {
    val state: StateFlow<Debts?> = debts.debts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun today(): LocalDate = LocalDate.now(clock)
}

/** Status jatuh tempo dalam kata-kata (dan warna di pemanggil). */
@Composable
private fun dueText(item: DebtItem, today: LocalDate): String? {
    if (item.balance.settled) return stringResource(R.string.debt_settled)
    val due = item.dueDate ?: return null
    val days = ChronoUnit.DAYS.between(today, due).toInt()
    return when {
        days < 0 -> pluralStringResource(R.plurals.overdue_days, -days, -days)
        days == 0 -> stringResource(R.string.due_today)
        else -> stringResource(R.string.debt_due_on, formatDate(due))
    }
}

/** Daftar piutang atau utang; jenisnya dipilih lewat sub-halaman Tagihan (dropdown judul). */
@Composable
fun DebtsScreen(
    innerPadding: PaddingValues,
    actions: ShellActions,
    kind: DebtKind,
    header: @Composable () -> Unit = { PageTitle(stringResource(R.string.debts_title)) },
    viewModel: DebtsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = remember { viewModel.today() }
    val colors = WrathfulTheme.colors
    TabContent(innerPadding) {
        item { header() }
        val s = state ?: return@TabContent
        val list = s.of(kind).sortedForList()
        if (list.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Handshake,
                    title = stringResource(if (kind == DebtKind.Receivable) R.string.receivables_empty_title else R.string.borrowings_empty_title),
                    body = stringResource(if (kind == DebtKind.Receivable) R.string.receivables_empty_body else R.string.borrowings_empty_body),
                    actionLabel = stringResource(if (kind == DebtKind.Receivable) R.string.add_receivable else R.string.add_borrowing),
                    onAction = { actions.navigate(DebtFormKey(kind.key)) },
                )
            }
            return@TabContent
        }
        item {
            val open = list.count { !it.balance.settled }
            val excluded = list.filter { it.excludeFromNetWorth }.sumOf { it.balance.outstanding }
            HeroStatCard(
                label = stringResource(if (kind == DebtKind.Receivable) R.string.receivables_total else R.string.borrowings_total),
                amountMinor = s.outstanding(kind),
                badge = { StatusPill(pluralStringResource(R.plurals.debts_open, open, open)) },
                rows = buildList {
                    add(StatRow(stringResource(R.string.debt_total_principal), list.sumOf { it.balance.principal }))
                    add(StatRow(stringResource(if (kind == DebtKind.Receivable) R.string.debt_returned else R.string.debt_paid_back), list.sumOf { it.balance.repaid }))
                    if (excluded > 0) add(StatRow(stringResource(R.string.debt_not_counted), excluded))
                },
                onToggleHidden = actions.onToggleHideAmounts,
            )
        }
        item {
            OutlinedButton(onClick = { actions.navigate(DebtFormKey(kind.key)) }, modifier = Modifier.fillMaxWidth(), colors = outlinedButtonColors()) {
                Icon(Icons.Outlined.Add, null)
                Spacer(Modifier.width(Spacing.sm))
                Text(stringResource(if (kind == DebtKind.Receivable) R.string.add_receivable else R.string.add_borrowing))
            }
        }
        items(list, key = { it.id }) { item ->
            val b = item.balance
            ListRow(
                icon = if (b.settled) Icons.Outlined.CheckCircle else kind.rowIcon,
                tint = if (b.settled) colors.positive else kind.tint,
                title = item.name,
                subtitle = listOfNotNull(dueText(item, today), item.note).joinToString(" · ").ifEmpty { null },
                amountMinor = b.outstanding,
                amountColor = if (b.settled) colors.textSecondary else androidx.compose.ui.graphics.Color.Unspecified,
                caption = if (b.repaid > 0 && !b.settled) stringResource(R.string.debt_of_principal, money(b.principal)) else null,
                progress = if (b.repaid > 0) b.fraction else null,
                progressColor = colors.positive,
                onClick = { actions.navigate(DebtDetailKey(kind.key, item.id)) },
            )
        }
    }
}

// ---------------------------------------------------------------- Detail

@HiltViewModel(assistedFactory = DebtDetailViewModel.Factory::class)
class DebtDetailViewModel @AssistedInject constructor(
    @Assisted("kind") kindKey: String,
    @Assisted("id") private val debtId: String,
    private val debts: DebtRepository,
) : ViewModel() {
    @AssistedFactory interface Factory { fun create(@Assisted("kind") kind: String, @Assisted("id") id: String): DebtDetailViewModel }

    val kind = debtKindOf(kindKey)

    /** Pair.first = sudah dimuat; second = item (null kalau dihapus). */
    val state: StateFlow<Pair<Boolean, DebtItem?>> = debts.debts.map { d -> true to d.of(kind).firstOrNull { it.id == debtId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false to null)

    fun addEvent(amount: Long, date: LocalDate, note: String) = viewModelScope.launch { debts.addEvent(kind, debtId, amount, date, note) }
    fun deleteEvent(id: String) = viewModelScope.launch { debts.deleteEvent(kind, id) }
    fun delete() = viewModelScope.launch { debts.delete(kind, debtId) }
}

@Composable
fun DebtDetailScreen(key: DebtDetailKey, actions: ShellActions) {
    val vm = hiltViewModel<DebtDetailViewModel, DebtDetailViewModel.Factory>(creationCallback = { it.create(key.kind, key.debtId) })
    val state by vm.state.collectAsStateWithLifecycle()
    val (loaded, item) = state
    val kind = vm.kind
    val receivable = kind == DebtKind.Receivable
    var dialog by rememberSaveable { mutableStateOf<Int?>(null) } // −1 pembayaran, +1 tambah pinjaman
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var eventToDelete by remember { mutableStateOf<DebtEvent?>(null) }
    val colors = WrathfulTheme.colors

    LaunchedEffect(loaded, item) { if (loaded && item == null) actions.back() }

    DetailScreen(
        title = item?.name.orEmpty(),
        onBack = actions.back,
        onEdit = { actions.navigate(DebtFormKey(key.kind, key.debtId)) },
        onDelete = { confirmDelete = true },
    ) {
        if (item == null) return@DetailScreen
        val b = item.balance
        item {
            HeroStatCard(
                label = stringResource(if (receivable) R.string.receivable_outstanding else R.string.borrowing_outstanding),
                amountMinor = b.outstanding,
                badge = if (b.settled) ({ StatusPill(stringResource(R.string.debt_settled), color = colors.positive.copy(alpha = 0.2f), textColor = colors.positive) }) else null,
                progress = b.fraction,
                progressColor = colors.positive,
                rows = listOf(
                    StatRow(stringResource(R.string.debt_total_principal), b.principal),
                    StatRow(stringResource(if (receivable) R.string.debt_returned else R.string.debt_paid_back), b.repaid),
                ),
                onToggleHidden = actions.onToggleHideAmounts,
            )
        }
        if (item.dueDate != null || item.excludeFromNetWorth || item.note != null) {
            item {
                val notes = listOfNotNull(
                    item.dueDate?.let { stringResource(R.string.debt_due_on, formatDate(it)) },
                    item.remindDaysBefore?.let { pluralStringResource(R.plurals.debt_remind_before, it, it) },
                    if (item.excludeFromNetWorth) stringResource(R.string.debt_not_counted_long) else null,
                    item.note,
                )
                FormNote(notes.joinToString("\n"))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilledTonalButton(onClick = { dialog = -1 }, modifier = Modifier.weight(1f), enabled = b.outstanding > 0) {
                    Icon(Icons.Outlined.Payments, null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(stringResource(if (receivable) R.string.receivable_record_return else R.string.borrowing_record_payment))
                }
                OutlinedButton(onClick = { dialog = 1 }, modifier = Modifier.weight(1f), colors = outlinedButtonColors()) {
                    Icon(Icons.Outlined.Add, null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(stringResource(if (receivable) R.string.receivable_lend_more else R.string.borrowing_borrow_more))
                }
            }
        }
        item { SectionHeader(stringResource(R.string.debt_history)) }
        items(item.events, key = { it.id }) { e ->
            val increase = e.amount > 0
            TxnRow(
                icon = if (increase) kind.rowIcon else Icons.Outlined.Payments,
                tint = if (increase) kind.tint else colors.positive,
                title = e.note ?: stringResource(
                    when {
                        increase && receivable -> R.string.receivable_event_lent
                        increase -> R.string.borrowing_event_borrowed
                        receivable -> R.string.receivable_event_returned
                        else -> R.string.borrowing_event_paid
                    },
                ),
                subtitle = formatDate(e.date),
                amountMinor = e.amount,
                isIncome = !increase,
                onClick = { eventToDelete = e },
            )
        }
    }

    if (item != null) dialog?.let { sign ->
        val outstanding = item.balance.outstanding
        val overError = stringResource(R.string.debt_pay_over, money(outstanding))
        AmountDateDialog(
            title = stringResource(
                when {
                    sign < 0 && receivable -> R.string.receivable_record_return
                    sign < 0 -> R.string.borrowing_record_payment
                    receivable -> R.string.receivable_lend_more
                    else -> R.string.borrowing_borrow_more
                },
            ),
            quickAmounts = if (sign < 0 && outstanding > 1) listOf(
                QuickAmount(stringResource(R.string.chip_half), DebtMath.half(outstanding)),
                QuickAmount(stringResource(R.string.chip_full), outstanding),
            ) else if (sign < 0) listOf(QuickAmount(stringResource(R.string.chip_full), outstanding)) else emptyList(),
            validate = { if (sign < 0 && it > outstanding) overError else null },
            onDismiss = { dialog = null },
            onConfirm = { amount, date, note -> vm.addEvent(amount * sign, date, note); dialog = null },
        )
    }
    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(if (receivable) R.string.receivable_delete_title else R.string.borrowing_delete_title),
            body = stringResource(R.string.debt_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
    eventToDelete?.let { e ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.record_delete_title),
            body = stringResource(R.string.debt_event_delete_body),
            onConfirm = { vm.deleteEvent(e.id); eventToDelete = null },
            onDismiss = { eventToDelete = null },
        )
    }
}

// ---------------------------------------------------------------- Form

private val REMIND_OPTIONS = listOf<Int?>(null, 1, 3, 7)

@HiltViewModel(assistedFactory = DebtFormViewModel.Factory::class)
class DebtFormViewModel @AssistedInject constructor(
    @Assisted("kind") kindKey: String,
    @Assisted("id") private val debtId: String?,
    private val debts: DebtRepository,
) : ViewModel() {
    @AssistedFactory interface Factory { fun create(@Assisted("kind") kind: String, @Assisted("id") id: String?): DebtFormViewModel }

    val isEdit = debtId != null
    var kind by mutableStateOf(debtKindOf(kindKey))
    var name by mutableStateOf("")
    var amountText by mutableStateOf("")
    var date by mutableStateOf(LocalDate.now())
    var note by mutableStateOf("")
    var hasDue by mutableStateOf(false)
    var dueDate by mutableStateOf(LocalDate.now().plusMonths(1))
    var remindDays by mutableStateOf<Int?>(null)
    var exclude by mutableStateOf(false)
    var showErrors by mutableStateOf(false)
    var done by mutableStateOf(false)
        private set

    init {
        if (debtId != null) viewModelScope.launch {
            debts.debts.first().of(kind).firstOrNull { it.id == debtId }?.let { d ->
                name = d.name
                note = d.note.orEmpty()
                hasDue = d.dueDate != null
                d.dueDate?.let { dueDate = it }
                remindDays = d.remindDaysBefore
                exclude = d.excludeFromNetWorth
            }
        }
    }

    fun amount(currency: Currency) = AmountParser.parse(amountText, currency)?.takeIf { it > 0 }

    fun save(currency: Currency) {
        showErrors = true
        if (name.isBlank()) return
        val amount = if (isEdit) null else amount(currency) ?: return
        viewModelScope.launch {
            debts.save(kind, DebtInput(debtId, name, note, dueDate.takeIf { hasDue }, remindDays.takeIf { hasDue }, exclude), amount, date)
            done = true
        }
    }

    fun delete() = viewModelScope.launch {
        debtId?.let { debts.delete(kind, it) }
        done = true
    }
}

@Composable
fun DebtFormScreen(key: DebtFormKey, actions: ShellActions) {
    val vm = hiltViewModel<DebtFormViewModel, DebtFormViewModel.Factory>(creationCallback = { it.create(key.kind, key.debtId) })
    val currency = LocalMainCurrency.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vm.done) { if (vm.done) actions.back() }
    val receivable = vm.kind == DebtKind.Receivable

    FormScreen(
        title = stringResource(
            when {
                vm.isEdit -> R.string.debt_form_edit
                receivable -> R.string.add_receivable
                else -> R.string.add_borrowing
            },
        ),
        onBack = actions.back,
        onSave = { vm.save(currency) },
        onDelete = if (vm.isEdit) ({ confirmDelete = true }) else null,
        headerCenter = if (vm.isEdit) null else ({
            SegmentedInput(DebtKind.entries, vm.kind, { stringResource(if (it == DebtKind.Receivable) R.string.debt_kind_receivable else R.string.debt_kind_borrowing) }, { vm.kind = it })
        }),
    ) {
        var showNote by rememberSaveable { mutableStateOf(false) }
        if (!vm.isEdit) {
            BigAmountField(
                vm.amountText, { vm.amountText = it }, currency, stringResource(R.string.field_amount),
                error = if (vm.showErrors && vm.amount(currency) == null) stringResource(R.string.field_amount_invalid) else null,
                modifier = Modifier.padding(vertical = Spacing.md),
            )
        }
        PillTextField(
            vm.name, { vm.name = it }, stringResource(if (receivable) R.string.receivable_person else R.string.borrowing_lender),
            error = if (vm.showErrors && vm.name.isBlank()) stringResource(R.string.field_required) else null,
            capitalization = KeyboardCapitalization.Words, maxLength = 50,
        )
        if (vm.isEdit) FormNote(stringResource(R.string.debt_edit_amount_hint))
        ChipRow {
            if (!vm.isEdit) DateChip(vm.date, { vm.date = it })
            if (vm.hasDue) {
                // Diberi awalan supaya tidak tertukar dengan tanggal pinjam.
                DateChip(vm.dueDate, { vm.dueDate = it }, prefix = stringResource(R.string.debt_due_date))
                MenuChip(
                    REMIND_OPTIONS,
                    vm.remindDays,
                    { d -> if (d == null) stringResource(R.string.debt_remind_on_day) else pluralStringResource(R.plurals.debt_remind_before, d, d) },
                    { vm.remindDays = it },
                    icon = Icons.Outlined.NotificationsActive,
                )
            } else {
                OptionalChip(stringResource(R.string.debt_due_date), { vm.hasDue = true })
            }
            if (!showNote && vm.note.isEmpty()) OptionalChip(stringResource(R.string.field_notes), { showNote = true })
        }
        if (vm.hasDue) {
            SwitchRow(stringResource(R.string.debt_has_due), true, { vm.hasDue = it }, subtitle = stringResource(R.string.debt_remind_hint))
        }
        if (showNote || vm.note.isNotEmpty()) {
            PillTextField(vm.note, { vm.note = it }, stringResource(R.string.field_notes), maxLength = 80)
        }
        SwitchRow(
            stringResource(R.string.debt_exclude),
            vm.exclude,
            { vm.exclude = it },
            subtitle = stringResource(R.string.debt_exclude_desc),
        )
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(if (receivable) R.string.receivable_delete_title else R.string.borrowing_delete_title),
            body = stringResource(R.string.debt_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
}
