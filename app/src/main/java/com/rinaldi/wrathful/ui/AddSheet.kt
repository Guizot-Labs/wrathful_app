package com.rinaldi.wrathful.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.IconTile
import com.rinaldi.wrathful.core.designsystem.component.SheetModal
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

enum class AddAction(
    @StringRes val title: Int,
    @StringRes val description: Int,
    val icon: ImageVector,
    val tint: Color,
) {
    Transaction(R.string.add_transaction, R.string.add_transaction_desc, Icons.Outlined.SwapVert, CategoryPalette.orange),
    Card(R.string.add_card, R.string.add_card_desc, Icons.Outlined.CreditCard, CategoryPalette.blue),
    Bill(R.string.add_bill, R.string.add_bill_desc, Icons.AutoMirrored.Outlined.ReceiptLong, CategoryPalette.rose),
    Asset(R.string.add_asset, R.string.add_asset_desc, Icons.Outlined.Savings, CategoryPalette.green),
    Budget(R.string.add_budget, R.string.add_budget_desc, Icons.Outlined.DonutLarge, CategoryPalette.purple),
    Goal(R.string.add_goal, R.string.add_goal_desc, Icons.Outlined.Flag, CategoryPalette.teal),
    Installment(R.string.add_installment, R.string.add_installment_desc, Icons.Outlined.EventRepeat, CategoryPalette.amber),
    Mortgage(R.string.add_mortgage, R.string.add_mortgage_desc, Icons.Outlined.HomeWork, CategoryPalette.slate),
    Debt(R.string.add_debt, R.string.add_debt_desc, Icons.Outlined.Handshake, CategoryPalette.orange),
}

/** Satu tombol Tambah, banyak konteks (spec §5.2). */
@Composable
fun AddSheet(onDismiss: () -> Unit, onSelect: (AddAction) -> Unit) {
    SheetModal(onDismiss = onDismiss) {
        Text(
            stringResource(R.string.add_sheet_title),
            style = WrathfulTheme.type.sectionHeader,
            color = WrathfulTheme.colors.textPrimary,
            modifier = Modifier.padding(bottom = Spacing.md),
        )
        AddAction.entries.forEach { action ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onSelect(action) }
                    .padding(vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(action.icon, action.tint)
                Spacer(Modifier.width(Spacing.md))
                Column {
                    Text(stringResource(action.title), style = WrathfulTheme.type.rowTitle, color = WrathfulTheme.colors.textPrimary)
                    Text(stringResource(action.description), style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary)
                }
            }
        }
    }
}
