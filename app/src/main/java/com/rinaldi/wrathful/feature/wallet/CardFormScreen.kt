package com.rinaldi.wrathful.feature.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.AmountInput
import com.rinaldi.wrathful.core.designsystem.component.CardVisual
import com.rinaldi.wrathful.core.designsystem.component.FormError
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.InsetAmountRow
import com.rinaldi.wrathful.core.designsystem.component.InsetDivider
import com.rinaldi.wrathful.core.designsystem.component.InsetGroup
import com.rinaldi.wrathful.core.designsystem.component.InsetSelectRow
import com.rinaldi.wrathful.core.designsystem.component.InsetTextRow
import com.rinaldi.wrathful.core.designsystem.component.FormScreen
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.component.SegmentedInput
import com.rinaldi.wrathful.core.designsystem.component.SelectInput
import com.rinaldi.wrathful.core.designsystem.component.TextInput
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.CardTheme
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.gradient
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.data.db.entity.SharedLimitGroupEntity
import com.rinaldi.wrathful.data.repository.CardInput
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.domain.AmountParser
import com.rinaldi.wrathful.ui.CardFormKey
import com.rinaldi.wrathful.ui.ShellActions
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = CardFormViewModel.Factory::class)
class CardFormViewModel @AssistedInject constructor(
    @Assisted private val cardId: String?,
    private val repository: CardRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    @AssistedFactory interface Factory { fun create(cardId: String?): CardFormViewModel }

    val isEdit = cardId != null
    var type by mutableStateOf(CardType.Credit)
    var bankName by mutableStateOf("")
    var productName by mutableStateOf("")
    var last4 by mutableStateOf("")
    var theme by mutableStateOf(CardTheme.Ocean)
    var limitText by mutableStateOf("")
    var openingUsedText by mutableStateOf("")
    var statementDay by mutableStateOf<Int?>(null)
    var dueDay by mutableStateOf<Int?>(null)
    var groupId by mutableStateOf<String?>(null)
    var showErrors by mutableStateOf(false)
    var saved by mutableStateOf(false)
        private set

    val groups: StateFlow<List<SharedLimitGroupEntity>> = repository.groups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (cardId != null) viewModelScope.launch {
            val currency = preferences.preferences.first().mainCurrency
            repository.getCard(cardId)?.let { c ->
                type = c.type
                bankName = c.bankName
                productName = c.productName.orEmpty()
                last4 = c.last4.orEmpty()
                theme = c.theme
                limitText = if (c.totalLimit > 0) AmountParser.toInput(c.totalLimit, currency) else ""
                statementDay = c.statementDay
                dueDay = c.dueDay
                groupId = c.sharedLimitGroupId
            }
        }
    }

    fun bankError() = bankName.isBlank()
    fun last4Error() = last4.isNotEmpty() && (last4.length != 4 || !last4.all(Char::isDigit))
    fun limitError(currency: Currency) = type.hasLimit && (AmountParser.parse(limitText, currency) ?: 0) <= 0
    fun openingError(currency: Currency) = openingUsedText.isNotBlank() && AmountParser.parse(openingUsedText, currency) == null

    fun save(currency: Currency) {
        showErrors = true
        if (bankError() || last4Error() || limitError(currency) || openingError(currency)) return
        viewModelScope.launch {
            repository.save(
                CardInput(
                    id = cardId,
                    type = type,
                    bankName = bankName,
                    productName = productName,
                    last4 = last4,
                    theme = theme,
                    totalLimit = AmountParser.parse(limitText, currency) ?: 0,
                    statementDay = statementDay,
                    dueDay = dueDay,
                    groupId = groupId,
                ),
                openingUsed = if (isEdit) 0 else AmountParser.parse(openingUsedText, currency) ?: 0,
            )
            saved = true
        }
    }

    fun createGroup(name: String, limit: Long) = viewModelScope.launch {
        groupId = repository.createGroup(name, limit)
    }
}

private const val NEW_GROUP = "__new__"

@Composable
fun CardFormScreen(key: CardFormKey, actions: ShellActions) {
    val vm = hiltViewModel<CardFormViewModel, CardFormViewModel.Factory>(creationCallback = { it.create(key.cardId) })
    val groups by vm.groups.collectAsStateWithLifecycle()
    val currency = LocalMainCurrency.current
    var showGroupDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(vm.saved) { if (vm.saved) actions.back() }

    FormScreen(
        title = stringResource(if (vm.isEdit) R.string.card_form_edit else R.string.card_form_new),
        onBack = actions.back,
        onSave = { vm.save(currency) },
    ) {
        CardVisual(
            bankName = vm.bankName.ifBlank { stringResource(R.string.card_bank) },
            productName = vm.productName.ifBlank { null },
            last4 = vm.last4.takeIf { it.length == 4 },
            type = vm.type,
            theme = vm.theme,
        )
        ThemePicker(vm.theme) { vm.theme = it }
        SegmentedInput(CardType.entries, vm.type, { stringResource(it.label) }, { vm.type = it })

        // Identitas kartu: baris label kiri / isian kanan.
        val bankErr = vm.showErrors && vm.bankError()
        val last4Err = vm.showErrors && vm.last4Error()
        InsetGroup {
            InsetTextRow(stringResource(R.string.card_bank), vm.bankName, { vm.bankName = it }, placeholder = stringResource(R.string.field_required), maxLength = 40, error = bankErr)
            InsetDivider()
            InsetTextRow(stringResource(R.string.card_product), vm.productName, { vm.productName = it }, maxLength = 40)
            InsetDivider()
            InsetTextRow(
                stringResource(R.string.card_last4), vm.last4, { v -> vm.last4 = v.filter(Char::isDigit) },
                placeholder = "1234", keyboardType = KeyboardType.NumberPassword, capitalization = KeyboardCapitalization.None, maxLength = 4, error = last4Err,
            )
        }
        when {
            bankErr -> FormError(stringResource(R.string.card_bank) + ": " + stringResource(R.string.field_required))
            last4Err -> FormError(stringResource(R.string.card_last4_invalid))
            else -> FormNote(stringResource(R.string.card_sensitive_note))
        }

        if (vm.type.hasLimit) {
            val limitErr = vm.showErrors && vm.limitError(currency)
            val days = listOf<Int?>(null) + (1..31).toList()
            val groupOptions = listOf<String?>(null) + groups.map { it.id } + NEW_GROUP
            InsetGroup {
                InsetAmountRow(stringResource(R.string.card_limit), vm.limitText, { vm.limitText = it }, currency, error = limitErr)
                if (!vm.isEdit) {
                    InsetDivider()
                    InsetAmountRow(stringResource(R.string.card_opening_used), vm.openingUsedText, { vm.openingUsedText = it }, currency)
                }
                InsetDivider()
                InsetSelectRow(stringResource(R.string.card_statement_day), days, vm.statementDay, { dayLabel(it) }, { vm.statementDay = it })
                InsetDivider()
                InsetSelectRow(stringResource(R.string.card_due_day), days, vm.dueDay, { dayLabel(it) }, { vm.dueDay = it })
                InsetDivider()
                InsetSelectRow(
                    label = stringResource(R.string.card_group),
                    options = groupOptions,
                    selected = vm.groupId,
                    optionLabel = { id ->
                        when (id) {
                            null -> stringResource(R.string.card_group_none)
                            NEW_GROUP -> stringResource(R.string.card_group_new)
                            else -> groups.firstOrNull { it.id == id }?.name ?: stringResource(R.string.card_group_none)
                        }
                    },
                    onSelect = { if (it == NEW_GROUP) showGroupDialog = true else vm.groupId = it },
                )
            }
            if (limitErr) FormError(stringResource(R.string.card_limit) + ": " + stringResource(R.string.field_amount_invalid))
            if (!vm.isEdit) FormNote(stringResource(R.string.card_opening_used_help))
            FormNote(stringResource(R.string.card_group_help) + " " + stringResource(R.string.day_n_end_hint))
        } else {
            FormNote(stringResource(R.string.card_debit_note))
        }
    }

    if (showGroupDialog) {
        NewGroupDialog(
            currency = currency,
            onDismiss = { showGroupDialog = false },
            onCreate = { name, limit -> vm.createGroup(name, limit); showGroupDialog = false },
        )
    }
}

@Composable
private fun dayLabel(day: Int?): String = if (day == null) stringResource(R.string.day_none) else stringResource(R.string.day_n, day)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemePicker(selected: CardTheme, onSelect: (CardTheme) -> Unit) {
    Column {
        Text(stringResource(R.string.card_theme), style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            CardTheme.entries.forEach { theme ->
                val g = theme.gradient
                val isSelected = theme == selected
                val label = stringResource(g.label)
                Box(
                    Modifier
                        .size(40.dp)
                        .background(Brush.linearGradient(listOf(g.start, g.end)), CircleShape)
                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) WrathfulTheme.colors.textPrimary else WrathfulTheme.colors.hairline, CircleShape)
                        .selectable(isSelected, role = Role.RadioButton) { onSelect(theme) }
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun NewGroupDialog(currency: Currency, onDismiss: () -> Unit, onCreate: (String, Long) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var limitText by rememberSaveable { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    val limit = AmountParser.parse(limitText, currency)?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.group_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                FormNote(stringResource(R.string.card_group_help))
                TextInput(name, { name = it }, stringResource(R.string.group_name), error = if (showErrors && name.isBlank()) stringResource(R.string.field_required) else null, maxLength = 40)
                AmountInput(limitText, { limitText = it }, stringResource(R.string.group_limit), currency, error = if (showErrors && limit == null) stringResource(R.string.field_amount_invalid) else null)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                showErrors = true
                if (name.isNotBlank() && limit != null) onCreate(name, limit)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = WrathfulTheme.colors.surfaceAlt,
    )
}
