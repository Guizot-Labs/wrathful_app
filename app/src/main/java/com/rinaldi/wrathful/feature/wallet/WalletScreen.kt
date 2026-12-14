package com.rinaldi.wrathful.feature.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.CardVisual
import com.rinaldi.wrathful.core.designsystem.component.EmptyState
import com.rinaldi.wrathful.core.designsystem.component.HeroStatCard
import com.rinaldi.wrathful.core.designsystem.component.MoneyText
import com.rinaldi.wrathful.core.designsystem.component.PageTitle
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.ui.money
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.data.repository.CardWithBalance
import com.rinaldi.wrathful.data.repository.WalletState
import com.rinaldi.wrathful.ui.AddAction
import com.rinaldi.wrathful.ui.CardDetailKey
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class WalletViewModel @Inject constructor(repository: CardRepository) : ViewModel() {
    /** null = masih memuat (supaya empty state tidak berkedip sebelum data datang). */
    val state: StateFlow<WalletState?> = repository.wallet
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * [type] = sub-halaman Kredit/Debit/Paylater (null = semua kartu). Ringkasan limit hanya di
 * "semua", karena limit bersama tidak bisa dibagi per jenis kartu dengan jujur.
 */
@Composable
fun WalletScreen(
    innerPadding: PaddingValues,
    actions: ShellActions,
    type: CardType? = null,
    header: @Composable () -> Unit = { PageTitle(stringResource(R.string.wallet_title)) },
    viewModel: WalletViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val wallet = state

    TabContent(innerPadding) {
        item { header() }
        if (wallet == null) return@TabContent
        val cards = if (type == null) wallet.cards else wallet.cards.filter { it.card.type == type }

        if (type != null && cards.isEmpty() && wallet.cards.isNotEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.CreditCard,
                    title = stringResource(R.string.wallet_type_empty),
                    body = stringResource(R.string.wallet_type_empty_body),
                    actionLabel = stringResource(R.string.wallet_empty_action),
                    onAction = { actions.onAdd(AddAction.Card) },
                )
            }
            return@TabContent
        }
        if (wallet.cards.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.CreditCard,
                    title = stringResource(R.string.wallet_empty_title),
                    body = stringResource(R.string.wallet_empty_body),
                    actionLabel = stringResource(R.string.wallet_empty_action),
                    onAction = { actions.onAdd(AddAction.Card) },
                )
            }
            return@TabContent
        }

        if (type == null) item {
            if (wallet.hasLimitCards) {
                val usedFraction = if (wallet.totalLimit > 0) (wallet.totalUsed.toFloat() / wallet.totalLimit).coerceIn(0f, 1f) else 0f
                HeroStatCard(
                    label = stringResource(R.string.wallet_remaining_limit),
                    amountMinor = wallet.totalAvailable,
                    progress = usedFraction,
                    captionStart = stringResource(R.string.card_used_pct, (usedFraction * 100).toInt()),
                    captionEnd = stringResource(R.string.card_of_limit, money(wallet.totalLimit)),
                    onToggleHidden = actions.onToggleHideAmounts,
                )
            } else {
                Text(stringResource(R.string.wallet_no_limit_cards), style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary)
            }
        }
        items(cards, key = { it.card.id }) { item ->
            WalletCardItem(item, onClick = { actions.navigate(CardDetailKey(item.card.id)) })
        }
    }
}

@Composable
private fun WalletCardItem(item: CardWithBalance, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    val card = item.card
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        CardVisual(card.bankName, card.productName, card.last4, card.type, card.theme)
        val balance = item.balance
        if (balance != null) {
            Row(Modifier.padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.card_available), style = WrathfulTheme.type.caption, color = colors.textSecondary)
                    MoneyText(balance.available, color = if (balance.available < 0) colors.negative else colors.textPrimary)
                }
                if (balance.available < 0) {
                    StatusPill(stringResource(R.string.card_over_limit), color = colors.negative.copy(alpha = 0.2f), textColor = colors.negative)
                } else {
                    StatusPill(stringResource(R.string.card_used_pct, (balance.usedFraction * 100).toInt()))
                }
            }
            LimitBar(balance.usedFraction, Modifier.padding(horizontal = Spacing.xs))
        }
    }
}
