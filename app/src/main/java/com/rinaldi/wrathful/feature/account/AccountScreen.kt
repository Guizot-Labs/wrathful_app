package com.rinaldi.wrathful.feature.account

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.NotificationsActive
import com.rinaldi.wrathful.ui.AutomationKey
import com.rinaldi.wrathful.ui.CategoriesKey
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.AccentPicker
import com.rinaldi.wrathful.core.designsystem.component.ConfirmDeleteDialog
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.BackPageTitle
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.SelectInput
import com.rinaldi.wrathful.core.designsystem.component.SwitchRow
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.ThemeMode
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.security.AuthResult
import com.rinaldi.wrathful.core.security.canUseAppLock
import com.rinaldi.wrathful.core.security.rememberAuthenticator
import com.rinaldi.wrathful.domain.ImportError
import com.rinaldi.wrathful.domain.ImportResult
import com.rinaldi.wrathful.feature.bills.rememberReminderToggle
import com.rinaldi.wrathful.ui.LocalSnackbarHostState
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent
import com.rinaldi.wrathful.ui.TopLevelDestination
import java.time.LocalDate

@Composable
fun AccountScreen(innerPadding: PaddingValues, actions: ShellActions, viewModel: AccountViewModel = hiltViewModel()) {
    val prefs by viewModel.state.collectAsStateWithLifecycle()
    val hasData by viewModel.hasData.collectAsStateWithLifecycle()
    val preview by viewModel.importPreview.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val toggleReminders = rememberReminderToggle { viewModel.setBillReminders(it) }
    val authenticate = rememberAuthenticator()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = LocalSnackbarHostState.current
    val colors = WrathfulTheme.colors
    val type = WrathfulTheme.type
    var confirmExitDemo by rememberSaveable { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.export(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.previewImport(uri)
    }

    LaunchedEffect(message) {
        val m = message ?: return@LaunchedEffect
        val text = when (m) {
            is AccountMessage.Exported -> resources.getQuantityString(R.plurals.export_done, m.count, m.count)
            is AccountMessage.Imported -> resources.getQuantityString(R.plurals.import_done, m.count, m.count)
            AccountMessage.FileTooLarge -> resources.getString(R.string.import_too_large)
            AccountMessage.FileUnreadable -> resources.getString(R.string.file_unreadable)
            AccountMessage.TooManyRows -> resources.getString(R.string.import_too_many)
            AccountMessage.NothingToImport -> resources.getString(R.string.import_empty)
        }
        viewModel.consumeMessage()
        snackbar.showSnackbar(text)
    }

    TabContent(innerPadding) {
        item { BackPageTitle(stringResource(R.string.settings_title), onBack = actions.back) }

        if (prefs.demoMode) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.accent.copy(alpha = 0.16f), Shapes.card)
                        .padding(Spacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Science, null, tint = colors.accent)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(stringResource(R.string.demo_active_title), style = type.rowTitle, color = colors.textPrimary)
                    }
                    Text(stringResource(R.string.demo_active_body), style = type.caption, color = colors.textSecondary)
                    OutlinedButton(onClick = { confirmExitDemo = true }, colors = com.rinaldi.wrathful.core.designsystem.component.outlinedButtonColors()) { Text(stringResource(R.string.demo_exit)) }
                }
            }
        }

        item { SectionHeader(stringResource(R.string.account_appearance), Modifier.padding(top = 0.dp)) }
        item {
            SettingsCard {
                Text(stringResource(R.string.account_theme), style = type.rowTitle, color = colors.textPrimary)
                val modes = listOf(
                    ThemeMode.Dark to R.string.account_theme_dark,
                    ThemeMode.Light to R.string.account_theme_light,
                    ThemeMode.System to R.string.account_theme_system,
                )
                SingleChoiceSegmentedButtonRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.md),
                ) {
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = colors.surfaceHigh,
                                activeContentColor = colors.textPrimary,
                                inactiveContainerColor = colors.surface,
                                inactiveContentColor = colors.textSecondary,
                                activeBorderColor = colors.hairline,
                                inactiveBorderColor = colors.hairline,
                            ),
                        ) { Text(stringResource(label), style = type.micro) }
                    }
                }
            }
        }
        item {
            SettingsCard {
                Text(stringResource(R.string.account_accent), style = type.rowTitle, color = colors.textPrimary)
                AccentPicker(selected = prefs.accent, onSelect = viewModel::setAccent)
            }
        }

        item { SectionHeader(stringResource(R.string.account_general)) }
        item {
            CurrencySelect(
                selected = prefs.mainCurrency,
                onSelect = viewModel::setMainCurrency,
                enabled = !hasData,
                supporting = stringResource(if (hasData) R.string.currency_locked else R.string.currency_help),
            )
        }
        item {
            SelectInput(
                label = stringResource(R.string.account_start_tab),
                options = TopLevelDestination.entries,
                selected = TopLevelDestination.fromId(prefs.startTab),
                optionLabel = { stringResource(it.label) },
                onSelect = { viewModel.setStartTab(it.id) },
            )
        }

        item { SectionHeader(stringResource(R.string.account_budgeting)) }
        item {
            SelectInput(
                label = stringResource(R.string.account_cycle_start),
                options = (1..31).toList(),
                selected = prefs.budgetStartDay,
                optionLabel = { if (it == 1) stringResource(R.string.account_cycle_calendar) else stringResource(R.string.account_cycle_payday, it) },
                onSelect = viewModel::setBudgetStartDay,
                supporting = stringResource(R.string.account_cycle_help),
            )
        }
        item {
            ActionRow(Icons.Outlined.Category, stringResource(R.string.cat_manage_title), stringResource(R.string.cat_manage_desc)) {
                actions.navigate(CategoriesKey)
            }
        }
        item {
            SwitchRow(
                title = stringResource(R.string.reminders_title),
                subtitle = stringResource(R.string.reminders_desc),
                checked = prefs.billReminders,
                onCheckedChange = toggleReminders,
            )
        }

        item { SectionHeader(stringResource(R.string.account_privacy)) }
        item {
            val available = canUseAppLock(context)
            val title = stringResource(R.string.lock_confirm_title)
            SwitchRow(
                title = stringResource(R.string.app_lock),
                subtitle = stringResource(if (available || prefs.appLock) R.string.app_lock_desc else R.string.app_lock_unavailable),
                checked = prefs.appLock,
                enabled = available || prefs.appLock,
                onCheckedChange = { enable ->
                    // Menyalakan & mematikan sama-sama butuh autentikasi: orang yang memegang HP
                    // yang tidak terkunci tidak bisa begitu saja mematikan kunci app.
                    authenticate(title, null) { result -> if (result == AuthResult.Success) viewModel.setAppLock(enable) }
                },
            )
        }
        item {
            SwitchRow(
                title = stringResource(R.string.hide_amounts),
                subtitle = stringResource(R.string.account_hide_amounts_desc),
                checked = prefs.hideAmounts,
                onCheckedChange = viewModel::setHideAmounts,
            )
        }

        item { SectionHeader(stringResource(R.string.automation_title)) }
        item {
            ActionRow(Icons.Outlined.NotificationsActive, stringResource(R.string.automation_title), stringResource(R.string.automation_account_desc)) {
                actions.navigate(AutomationKey)
            }
        }

        item { SectionHeader(stringResource(R.string.account_data)) }
        item {
            ActionRow(Icons.Outlined.FileDownload, stringResource(R.string.export_csv), stringResource(R.string.export_csv_desc)) {
                exportLauncher.launch("wrathful-transaksi-${LocalDate.now()}.csv")
            }
        }
        item {
            ActionRow(Icons.Outlined.FileUpload, stringResource(R.string.import_csv), stringResource(R.string.import_csv_desc)) {
                importLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/vnd.ms-excel"))
            }
        }
        item {
            Column(Modifier.padding(top = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(stringResource(R.string.account_local_note), style = type.caption, color = colors.textSecondary)
                Text(stringResource(R.string.account_encrypted_note), style = type.caption, color = colors.textSecondary)
                Text(stringResource(R.string.account_licenses), style = type.caption, color = colors.textSecondary)
            }
        }
    }

    preview?.let { ImportPreviewDialog(it, onConfirm = viewModel::confirmImport, onDismiss = viewModel::cancelImport) }
    if (confirmExitDemo) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.demo_exit_title),
            body = stringResource(R.string.demo_exit_body),
            onConfirm = { confirmExitDemo = false; actions.onExitDemo() },
            onDismiss = { confirmExitDemo = false },
        )
    }
}

@Composable
fun CurrencySelect(selected: Currency, onSelect: (Currency) -> Unit, enabled: Boolean = true, supporting: String? = null) {
    if (enabled) {
        SelectInput(
            label = stringResource(R.string.main_currency),
            options = Currency.entries,
            selected = selected,
            optionLabel = { "${it.code} · ${it.symbol}" },
            onSelect = onSelect,
            supporting = supporting,
        )
    } else {
        // Terkunci: tampil sebagai info, bukan field yang tampak bisa ditekan tapi tidak bereaksi.
        SettingsCard {
            Text(stringResource(R.string.main_currency), style = WrathfulTheme.type.caption, color = WrathfulTheme.colors.textSecondary)
            Text("${selected.code} · ${selected.symbol}", style = WrathfulTheme.type.rowTitle, color = WrathfulTheme.colors.textPrimary)
            if (supporting != null) FormNote(supporting, Modifier.padding(top = Spacing.xs))
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = WrathfulTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.iconTile)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = colors.accent)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary)
            Text(subtitle, style = WrathfulTheme.type.caption, color = colors.textSecondary)
        }
    }
}

@Composable
private fun ImportPreviewDialog(result: ImportResult, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val count = result.entries.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_preview_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(pluralStringResource(R.plurals.import_ready, count, count))
                if (result.errors.isNotEmpty()) {
                    Text(pluralStringResource(R.plurals.import_skipped, result.errors.size, result.errors.size), color = WrathfulTheme.colors.warning)
                    // Beberapa contoh saja, cukup untuk memperbaiki berkas.
                    result.errors.take(5).forEach { e ->
                        FormNote(stringResource(R.string.import_line_error, e.line, stringResource(e.error.label)))
                    }
                }
                FormNote(stringResource(R.string.import_note))
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = count > 0) { Text(stringResource(R.string.import_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = WrathfulTheme.colors.surfaceAlt,
    )
}

private val ImportError.label: Int
    get() = when (this) {
        ImportError.BadDate -> R.string.import_err_date
        ImportError.BadType -> R.string.import_err_type
        ImportError.BadAmount -> R.string.import_err_amount
        ImportError.WrongCurrency -> R.string.import_err_currency
        ImportError.ColumnCount -> R.string.import_err_columns
    }

@Composable
private fun SettingsCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(WrathfulTheme.colors.surface, Shapes.card)
            .then(modifier)
            .padding(Spacing.cardPadding),
    ) { content() }
}
