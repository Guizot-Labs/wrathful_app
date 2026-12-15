package com.rinaldi.wrathful.feature.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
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
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.padding
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.AmountDateDialog
import com.rinaldi.wrathful.core.designsystem.component.BigAmountField
import com.rinaldi.wrathful.core.designsystem.component.ChipRow
import com.rinaldi.wrathful.core.designsystem.component.ConfirmDeleteDialog
import com.rinaldi.wrathful.core.designsystem.component.DateChip
import com.rinaldi.wrathful.core.designsystem.component.InsetAmountRow
import com.rinaldi.wrathful.core.designsystem.component.InsetGroup
import com.rinaldi.wrathful.core.designsystem.component.OptionalChip
import com.rinaldi.wrathful.core.designsystem.component.PillTextField
import com.rinaldi.wrathful.core.designsystem.component.DetailScreen
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.FormScreen
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.outlinedButtonColors
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.component.SwitchRow
import com.rinaldi.wrathful.core.designsystem.component.TextInput
import com.rinaldi.wrathful.core.designsystem.component.TxnRow
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.formatDate
import com.rinaldi.wrathful.core.ui.formatMonth
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.data.db.entity.GoalEntryEntity
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.GoalInput
import com.rinaldi.wrathful.data.repository.GoalItem
import com.rinaldi.wrathful.data.repository.GoalRepository
import com.rinaldi.wrathful.domain.AmountParser
import com.rinaldi.wrathful.domain.BudgetMath
import com.rinaldi.wrathful.ui.GoalDetailKey
import com.rinaldi.wrathful.ui.GoalFormKey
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
import java.time.LocalDate

/** null di dalam Loaded = goal sudah dihapus. */
data class GoalDetailState(val item: GoalItem?)

@HiltViewModel(assistedFactory = GoalDetailViewModel.Factory::class)
class GoalDetailViewModel @AssistedInject constructor(
    @Assisted private val goalId: String,
    private val goals: GoalRepository,
) : ViewModel() {
    @AssistedFactory interface Factory { fun create(goalId: String): GoalDetailViewModel }

    val state: StateFlow<GoalDetailState?> = goals.goals.map { list -> GoalDetailState(list.firstOrNull { it.goal.id == goalId }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun addEntry(amount: Long, date: LocalDate) = viewModelScope.launch { goals.addEntry(goalId, amount, date) }
    fun deleteEntry(id: String) = viewModelScope.launch { goals.deleteEntry(id) }
    fun delete() = viewModelScope.launch { goals.delete(goalId) }
}

@Composable
fun GoalDetailScreen(key: GoalDetailKey, actions: ShellActions) {
    val vm = hiltViewModel<GoalDetailViewModel, GoalDetailViewModel.Factory>(creationCallback = { it.create(key.goalId) })
    val state by vm.state.collectAsStateWithLifecycle()
    var dialog by rememberSaveable { mutableStateOf<Int?>(null) } // +1 setor, −1 tarik
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var entryToDelete by remember { mutableStateOf<GoalEntryEntity?>(null) }
    val colors = WrathfulTheme.colors

    LaunchedEffect(state) { if (state != null && state?.item == null) actions.back() }
    val item = state?.item

    DetailScreen(
        title = item?.goal?.name.orEmpty(),
        onBack = actions.back,
        onEdit = { actions.navigate(GoalFormKey(key.goalId)) },
        onDelete = { confirmDelete = true },
    ) {
        if (item == null) return@DetailScreen
        val p = item.progress
        item {
            HeroStatCard(
                label = stringResource(R.string.goal_saved),
                amountMinor = p.saved,
                badge = { StatusPill(if (p.reached) stringResource(R.string.goal_reached) else "${BudgetMath.percent(p.saved, p.target)}%") },
                progress = p.fraction,
                progressColor = if (p.reached) colors.positive else CategoryPalette.teal,
                rows = buildList {
                    add(StatRow(stringResource(R.string.goal_target), p.target))
                    add(StatRow(stringResource(R.string.goal_remaining), p.remaining))
                    if (p.monthlyAverage > 0) add(StatRow(stringResource(R.string.goal_monthly_avg), p.monthlyAverage, stringResource(R.string.per_month_suffix)))
                },
                onToggleHidden = actions.onToggleHideAmounts,
            )
        }
        item {
            val targetDate = item.goal.targetDate
            val lines = listOfNotNull(
                p.eta?.let { stringResource(R.string.goal_eta_long, formatMonth(it)) },
                if (targetDate != null && p.perMonthNeeded != null) stringResource(R.string.goal_needed, money(p.perMonthNeeded), formatDate(targetDate)) else null,
                if (!p.reached && p.eta == null && p.perMonthNeeded == null) stringResource(R.string.goal_no_estimate) else null,
            )
            if (lines.isNotEmpty()) FormNote(lines.joinToString("\n"))
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilledTonalButton(onClick = { dialog = 1 }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Add, null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(stringResource(R.string.goal_deposit))
                }
                OutlinedButton(onClick = { dialog = -1 }, modifier = Modifier.weight(1f), enabled = p.saved > 0, colors = outlinedButtonColors()) {
                    Icon(Icons.Outlined.Remove, null)
                    Spacer(Modifier.width(Spacing.sm))
                    Text(stringResource(R.string.goal_withdraw))
                }
            }
        }
        item { SectionHeader(stringResource(R.string.goal_history)) }
        if (item.entries.isEmpty()) item { FormNote(stringResource(R.string.goal_history_empty)) }
        items(item.entries, key = { it.id }) { e ->
            TxnRow(
                icon = if (e.amount > 0) Icons.Outlined.Add else Icons.Outlined.Remove,
                tint = if (e.amount > 0) colors.positive else colors.textSecondary,
                title = stringResource(if (e.amount > 0) R.string.goal_deposit else R.string.goal_withdraw),
                subtitle = formatDate(e.enteredOn),
                amountMinor = e.amount,
                isIncome = e.amount > 0,
                onClick = { entryToDelete = e },
            )
        }
    }

    val saved = item?.progress?.saved ?: 0
    dialog?.let { sign ->
        val overError = stringResource(R.string.goal_withdraw_over, money(saved))
        AmountDateDialog(
            title = stringResource(if (sign > 0) R.string.goal_deposit else R.string.goal_withdraw),
            showNote = false,
            validate = { if (sign < 0 && it > saved) overError else null },
            onDismiss = { dialog = null },
            onConfirm = { amount, date, _ -> vm.addEntry(amount * sign, date); dialog = null },
        )
    }
    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.goal_delete_title),
            body = stringResource(R.string.goal_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
    entryToDelete?.let { e ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.record_delete_title),
            body = stringResource(R.string.goal_entry_delete_body),
            onConfirm = { vm.deleteEntry(e.id); entryToDelete = null },
            onDismiss = { entryToDelete = null },
        )
    }
}

@HiltViewModel(assistedFactory = GoalFormViewModel.Factory::class)
class GoalFormViewModel @AssistedInject constructor(
    @Assisted private val goalId: String?,
    private val goals: GoalRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    @AssistedFactory interface Factory { fun create(goalId: String?): GoalFormViewModel }

    val isEdit = goalId != null
    var name by mutableStateOf("")
    var targetText by mutableStateOf("")
    var startingText by mutableStateOf("")
    var hasDate by mutableStateOf(false)
    var targetDate by mutableStateOf(LocalDate.now().plusYears(1))
    var showErrors by mutableStateOf(false)
    var done by mutableStateOf(false)
        private set

    init {
        if (goalId != null) viewModelScope.launch {
            val currency = preferences.preferences.first().mainCurrency
            goals.get(goalId)?.let { g ->
                name = g.name
                targetText = AmountParser.toInput(g.targetAmount, currency)
                hasDate = g.targetDate != null
                g.targetDate?.let { targetDate = it }
            }
        }
    }

    fun target(currency: Currency) = AmountParser.parse(targetText, currency)?.takeIf { it > 0 }

    fun save(currency: Currency) {
        showErrors = true
        val target = target(currency) ?: return
        if (name.isBlank()) return
        val starting = AmountParser.parse(startingText, currency)
        viewModelScope.launch {
            goals.save(GoalInput(goalId, name, target, targetDate.takeIf { hasDate }, starting))
            done = true
        }
    }

    fun delete() = viewModelScope.launch {
        goalId?.let { goals.delete(it) }
        done = true
    }
}

@Composable
fun GoalFormScreen(key: GoalFormKey, actions: ShellActions) {
    val vm = hiltViewModel<GoalFormViewModel, GoalFormViewModel.Factory>(creationCallback = { it.create(key.goalId) })
    val currency = LocalMainCurrency.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vm.done) { if (vm.done) actions.back() }

    FormScreen(
        title = stringResource(if (vm.isEdit) R.string.goal_form_edit else R.string.add_goal),
        onBack = actions.back,
        onSave = { vm.save(currency) },
        onDelete = if (vm.isEdit) ({ confirmDelete = true }) else null,
    ) {
        var showStarting by rememberSaveable { mutableStateOf(false) }
        BigAmountField(
            vm.targetText, { vm.targetText = it }, currency, stringResource(R.string.goal_target),
            error = if (vm.showErrors && vm.target(currency) == null) stringResource(R.string.field_amount_invalid) else null,
            caption = stringResource(R.string.goal_target),
            modifier = Modifier.padding(vertical = Spacing.md),
        )
        PillTextField(
            vm.name, { vm.name = it }, stringResource(R.string.goal_name),
            error = if (vm.showErrors && vm.name.isBlank()) stringResource(R.string.field_required) else null,
            maxLength = 50,
        )
        // Saldo awal & tanggal target opsional: tampil sebagai chip "+ …" sampai diketuk.
        ChipRow {
            if (!vm.isEdit && !showStarting && vm.startingText.isEmpty()) {
                OptionalChip(stringResource(R.string.goal_starting), { showStarting = true })
            }
            if (vm.hasDate) {
                DateChip(vm.targetDate, { vm.targetDate = it })
            } else {
                OptionalChip(stringResource(R.string.goal_target_date), { vm.hasDate = true })
            }
        }
        if (!vm.isEdit && (showStarting || vm.startingText.isNotEmpty())) {
            InsetGroup { InsetAmountRow(stringResource(R.string.goal_starting), vm.startingText, { vm.startingText = it }, currency) }
            FormNote(stringResource(R.string.goal_starting_hint))
        }
        if (vm.hasDate) {
            SwitchRow(stringResource(R.string.goal_has_date), true, { vm.hasDate = it }, subtitle = stringResource(R.string.goal_has_date_desc))
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.goal_delete_title),
            body = stringResource(R.string.goal_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
}
