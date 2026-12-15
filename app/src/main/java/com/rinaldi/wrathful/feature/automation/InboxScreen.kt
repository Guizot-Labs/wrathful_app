package com.rinaldi.wrathful.feature.automation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.automation.AutomationNotifications
import com.rinaldi.wrathful.core.designsystem.component.DetailScreen
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.IconTile
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.SegmentedInput
import com.rinaldi.wrathful.core.designsystem.component.SelectInput
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.CategoryInfo
import com.rinaldi.wrathful.core.ui.LocalCategories
import com.rinaldi.wrathful.core.ui.iconVector
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.tint
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.money.SignDisplay
import com.rinaldi.wrathful.core.ui.currentLocale
import com.rinaldi.wrathful.data.db.entity.AutomationSourceEntity
import com.rinaldi.wrathful.data.db.entity.CreditLineEntity
import com.rinaldi.wrathful.data.db.entity.PendingTransactionEntity
import com.rinaldi.wrathful.data.repository.AutomationRepository
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.data.repository.isReady
import com.rinaldi.wrathful.domain.BankProfiles
import com.rinaldi.wrathful.ui.AutomationKey
import com.rinaldi.wrathful.ui.EntryFormKey
import com.rinaldi.wrathful.ui.LocalSnackbarHostState
import com.rinaldi.wrathful.ui.ShellActions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

enum class InboxFilter { All, Ready, Check }

data class InboxState(
    val items: List<PendingTransactionEntity>,
    val sources: Map<String, AutomationSourceEntity>,
    val cards: Map<String, CreditLineEntity>,
) {
    val readyCount: Int get() = items.count { it.isReady }
}

/** Label app sumber: profil bawaan → label yang disimpan → nama paket. */
fun sourceLabel(pkg: String, sources: Map<String, AutomationSourceEntity>): String =
    BankProfiles.forPackage(pkg)?.label ?: sources[pkg]?.label ?: pkg

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val automation: AutomationRepository,
    cards: CardRepository,
) : ViewModel() {
    val state: StateFlow<InboxState?> = combine(automation.pending, automation.sources, cards.wallet) { items, sources, wallet ->
        InboxState(items, sources.associateBy { it.packageName }, wallet.cards.associate { it.card.id to it.card })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun confirm(id: String) = viewModelScope.launch { automation.confirm(id) }
    fun confirmAllReady(onDone: (Int) -> Unit) = viewModelScope.launch { onDone(automation.confirmAllReady()) }
    fun setCategory(id: String, category: String) = viewModelScope.launch { automation.setCategory(id, category) }
    fun dismiss(id: String) = viewModelScope.launch { automation.dismiss(id) }
    fun undoDismiss(id: String) = viewModelScope.launch { automation.undoDismiss(id) }
}

@Composable
fun InboxScreen(actions: ShellActions, viewModel: InboxViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(InboxFilter.All) }
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()

    // Kotak sudah dibuka → notifikasi ringkasan tidak perlu lagi.
    LaunchedEffect(Unit) { AutomationNotifications.clear(context) }

    DetailScreen(
        title = stringResource(R.string.inbox_title),
        onBack = actions.back,
        onEdit = null,
        onDelete = null,
    ) {
        val s = state ?: return@DetailScreen
        if (s.items.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Inbox,
                    title = stringResource(R.string.inbox_empty_title),
                    body = stringResource(R.string.inbox_empty_body),
                    actionLabel = stringResource(R.string.automation_title),
                    onAction = { actions.navigate(AutomationKey) },
                )
            }
            return@DetailScreen
        }
        item {
            SegmentedInput(
                InboxFilter.entries, filter,
                {
                    when (it) {
                        InboxFilter.All -> stringResource(R.string.inbox_filter_all)
                        InboxFilter.Ready -> stringResource(R.string.inbox_filter_ready)
                        InboxFilter.Check -> stringResource(R.string.inbox_filter_check)
                    }
                },
                { filter = it },
            )
        }
        if (s.readyCount > 0) {
            item {
                Button(
                    onClick = {
                        viewModel.confirmAllReady { n ->
                            scope.launch { snackbar.showSnackbar(resources.getQuantityString(R.plurals.inbox_saved, n, n)) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = WrathfulTheme.colors.accent, contentColor = WrathfulTheme.colors.onAccent),
                ) { Text(pluralStringResource(R.plurals.inbox_save_ready, s.readyCount, s.readyCount)) }
            }
        }
        val shown = when (filter) {
            InboxFilter.All -> s.items
            InboxFilter.Ready -> s.items.filter { it.isReady }
            InboxFilter.Check -> s.items.filterNot { it.isReady }
        }
        if (shown.isEmpty()) item { FormNote(stringResource(R.string.inbox_filter_empty)) }
        items(shown, key = { it.id }) { p ->
            PendingCard(
                p, s,
                onCategory = { viewModel.setCategory(p.id, it) },
                onSave = { viewModel.confirm(p.id) },
                onEdit = { actions.navigate(EntryFormKey(pendingId = p.id)) },
                onDismiss = {
                    viewModel.dismiss(p.id)
                    scope.launch {
                        val result = snackbar.showSnackbar(resources.getString(R.string.inbox_dismissed), resources.getString(R.string.undo), duration = androidx.compose.material3.SnackbarDuration.Short)
                        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) viewModel.undoDismiss(p.id)
                    }
                },
            )
        }
        item { FormNote(stringResource(R.string.inbox_privacy_note), Modifier.padding(top = Spacing.md)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingCard(
    p: PendingTransactionEntity,
    s: InboxState,
    onCategory: (String) -> Unit,
    onSave: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = WrathfulTheme.colors
    var showRaw by rememberSaveable(p.id) { mutableStateOf(false) }
    val locale = currentLocale()
    val time = p.postedAt.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale))
    val card = p.creditLineId?.let(s.cards::get)
    val categories = LocalCategories.current
    val category = p.category?.takeIf { it in categories }?.let { categories[it] }
    val income = p.type == EntryType.Income
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .padding(Spacing.cardPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(category?.iconVector ?: Icons.Outlined.NotificationsActive, category?.tint ?: CategoryPalette.slate)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    p.merchant ?: stringResource(R.string.inbox_no_merchant),
                    style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(sourceLabel(p.source, s.sources), time, card?.let { c -> listOfNotNull(c.bankName, c.last4?.let { "•••• $it" }).joinToString(" ") })
                        .joinToString(" · "),
                    style = WrathfulTheme.type.caption, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(Spacing.sm))
            MoneyText(
                if (income) p.amount else -p.amount,
                currency = Currency.fromCode(p.currency),
                sign = SignDisplay.Always,
                color = if (income) colors.positive else colors.textPrimary,
            )
        }
        // Status lewat teks, bukan warna saja.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (p.isReady) StatusPill(stringResource(R.string.inbox_badge_ready), color = colors.positive.copy(alpha = 0.2f), textColor = colors.positive)
            if (p.needsCheck) StatusPill(stringResource(R.string.inbox_badge_check), color = colors.warning.copy(alpha = 0.2f), textColor = colors.textPrimary)
            if (p.possibleDuplicate) StatusPill(stringResource(R.string.inbox_badge_duplicate), color = colors.negative.copy(alpha = 0.2f), textColor = colors.textPrimary)
            if (category == null) StatusPill(stringResource(R.string.inbox_badge_category))
            StatusPill(stringResource(if (income) R.string.entry_type_income else R.string.entry_type_expense))
        }
        SelectInput(
            label = stringResource(R.string.field_category),
            options = listOf<CategoryInfo?>(null) + categories.all.filter { !it.hidden || it.key == category?.key },
            selected = category,
            optionLabel = { c -> if (c == null) stringResource(R.string.inbox_pick_category) else c.label() + " · " + stringResource(if (c.type == EntryType.Income) R.string.entry_type_income else R.string.entry_type_expense) },
            onSelect = { c -> if (c != null) onCategory(c.key) },
        )
        if (p.rawText != null) {
            TextButton(onClick = { showRaw = !showRaw }) {
                Text(stringResource(if (showRaw) R.string.inbox_hide_raw else R.string.inbox_show_raw))
            }
            if (showRaw) FormNote(p.rawText)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.inbox_dismiss), color = colors.textSecondary) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text(stringResource(R.string.edit), color = colors.textPrimary) }
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            ) { Text(stringResource(R.string.save)) }
        }
    }
}
