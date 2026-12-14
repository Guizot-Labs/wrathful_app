package com.rinaldi.wrathful.feature.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.AmountInput
import com.rinaldi.wrathful.core.designsystem.component.CardVisual
import com.rinaldi.wrathful.core.designsystem.component.ConfirmDeleteDialog
import com.rinaldi.wrathful.core.designsystem.component.DateInput
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.StatRow
import com.rinaldi.wrathful.core.designsystem.component.TextInput
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.money.SignDisplay
import com.rinaldi.wrathful.core.ui.currentLocale
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.data.db.entity.CardTransactionEntity
import com.rinaldi.wrathful.data.repository.CardDetail
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.domain.AmountParser
import com.rinaldi.wrathful.ui.CardDetailKey
import com.rinaldi.wrathful.ui.CardFormKey
import com.rinaldi.wrathful.ui.EntryFormKey
import com.rinaldi.wrathful.ui.ShellActions
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

sealed interface CardDetailState {
    data object Loading : CardDetailState
    data object Gone : CardDetailState
    data class Ready(val detail: CardDetail) : CardDetailState
}

@HiltViewModel(assistedFactory = CardDetailViewModel.Factory::class)
class CardDetailViewModel @AssistedInject constructor(
    @Assisted val cardId: String,
    private val repository: CardRepository,
) : ViewModel() {

    @AssistedFactory interface Factory { fun create(cardId: String): CardDetailViewModel }

    val state: StateFlow<CardDetailState> = repository.detail(cardId)
        .map { if (it == null) CardDetailState.Gone else CardDetailState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CardDetailState.Loading)

    fun addPayment(amount: Long, date: LocalDate, note: String?) = viewModelScope.launch {
        repository.addPayment(cardId, amount, date, note)
    }

    fun deleteCard() = viewModelScope.launch { repository.delete(cardId) }

    fun deleteTransaction(id: String) = viewModelScope.launch { repository.deleteTransaction(id) }

    suspend fun linkedEntry(txnId: String): String? = repository.linkedSpendingId(txnId)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailScreen(key: CardDetailKey, actions: ShellActions) {
    val viewModel = hiltViewModel<CardDetailViewModel, CardDetailViewModel.Factory>(creationCallback = { it.create(key.cardId) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showPayment by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteCard by rememberSaveable { mutableStateOf(false) }
    var txnToDelete by remember { mutableStateOf<CardTransactionEntity?>(null) }
    val colors = WrathfulTheme.colors
    val scope = rememberCoroutineScope()

    // Kartu dihapus (di sini atau dari tempat lain) → kembali ke Dompet.
    LaunchedEffect(state) { if (state is CardDetailState.Gone) actions.back() }

    Scaffold(
        containerColor = colors.page,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = actions.back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    IconButton(onClick = { actions.navigate(CardFormKey(key.cardId)) }) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit)) }
                    IconButton(onClick = { confirmDeleteCard = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete), tint = colors.negative) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.page, navigationIconContentColor = colors.textPrimary, actionIconContentColor = colors.textPrimary),
            )
        },
    ) { padding ->
        val ready = state as? CardDetailState.Ready ?: return@Scaffold
        val item = ready.detail.card
        val card = item.card
        val balance = item.balance
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.rowGap),
        ) {
            item { CardVisual(card.bankName, card.productName, card.last4, card.type, card.theme) }
            if (balance != null) {
                item {
                    val rows = buildList {
                        add(StatRow(stringResource(R.string.card_used), balance.used))
                        add(StatRow(stringResource(R.string.card_limit), balance.totalLimit))
                    }
                    HeroStatCard(
                        label = stringResource(R.string.card_available),
                        amountMinor = balance.available,
                        progress = balance.usedFraction,
                        progressColor = if (balance.usedFraction >= 1f) colors.negative else colors.accent,
                        captionStart = stringResource(R.string.card_used_pct, (balance.usedFraction * 100).toInt()),
                        captionEnd = stringResource(R.string.card_of_limit, money(balance.totalLimit)),
                        rows = rows,
                        onToggleHidden = actions.onToggleHideAmounts,
                    )
                }
                val group = item.group
                if (group != null && balance.groupRemaining != null) {
                    item { FormNote(stringResource(R.string.card_group_remaining, group.name, money(balance.groupRemaining))) }
                }
                val statement = card.statementDay
                val due = card.dueDay
                if (due != null) {
                    item {
                        FormNote(
                            if (statement != null) stringResource(R.string.card_statement_due, statement, due)
                            else stringResource(R.string.card_due_only, due),
                        )
                    }
                }
                item {
                    FilledTonalButton(onClick = { showPayment = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Payments, null)
                        Spacer(Modifier.padding(start = Spacing.sm))
                        Text(stringResource(R.string.card_record_payment))
                    }
                }
            } else {
                item { FormNote(stringResource(R.string.card_debit_note)) }
            }

            item { SectionHeader(stringResource(R.string.card_transactions)) }
            val txns = ready.detail.transactions
            if (txns.isEmpty()) {
                item { FormNote(stringResource(R.string.card_no_transactions)) }
            }
            items(txns, key = { it.id }) { txn ->
                CardTxnRow(txn, onClick = {
                    scope.launch {
                        val entryId = viewModel.linkedEntry(txn.id)
                        // Transaksi dari Belanja diedit di form Belanja agar kedua catatan tetap sama.
                        if (entryId != null) actions.navigate(EntryFormKey(entryId = entryId))
                        else txnToDelete = txn
                    }
                })
            }
        }
    }

    if (showPayment) {
        PaymentDialog(
            onDismiss = { showPayment = false },
            onConfirm = { amount, date, note -> viewModel.addPayment(amount, date, note); showPayment = false },
        )
    }
    if (confirmDeleteCard) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.card_delete_title),
            body = stringResource(R.string.card_delete_body),
            onConfirm = { confirmDeleteCard = false; viewModel.deleteCard() },
            onDismiss = { confirmDeleteCard = false },
        )
    }
    txnToDelete?.let { txn ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.txn_delete_title),
            body = stringResource(R.string.txn_delete_body),
            onConfirm = { viewModel.deleteTransaction(txn.id); txnToDelete = null },
            onDismiss = { txnToDelete = null },
        )
    }
}

@Composable
private fun CardTxnRow(txn: CardTransactionEntity, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    val locale = currentLocale()
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val title = when (txn.description) {
        CardRepository.OPENING_BALANCE -> stringResource(R.string.card_opening_balance)
        null -> stringResource(txn.type.label)
        else -> txn.description
    }
    val reducesUsage = txn.type.usageSign < 0
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${stringResource(txn.type.label)} · ${txn.postedOn.format(formatter)}", style = WrathfulTheme.type.caption, color = colors.textSecondary)
        }
        MoneyText(
            amountMinor = if (reducesUsage) txn.amount else -txn.amount,
            sign = SignDisplay.Always,
            color = if (reducesUsage) colors.positive else colors.textPrimary,
        )
    }
}

@Composable
private fun PaymentDialog(onDismiss: () -> Unit, onConfirm: (Long, LocalDate, String?) -> Unit) {
    val currency = LocalMainCurrency.current
    var amountText by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var note by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }
    val amount = AmountParser.parse(amountText, currency)?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.card_payment_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                FormNote(stringResource(R.string.card_payment_help))
                AmountInput(
                    amountText, { amountText = it; showError = false }, stringResource(R.string.field_amount), currency,
                    error = if (showError && amount == null) stringResource(R.string.field_amount_invalid) else null,
                )
                DateInput(date, { date = it }, stringResource(R.string.field_date))
                TextInput(note, { note = it }, stringResource(R.string.field_notes), maxLength = 80)
                Spacer(Modifier.height(Spacing.xs))
            }
        },
        confirmButton = {
            TextButton(onClick = { if (amount == null) showError = true else onConfirm(amount, date, note) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = WrathfulTheme.colors.surfaceAlt,
    )
}

