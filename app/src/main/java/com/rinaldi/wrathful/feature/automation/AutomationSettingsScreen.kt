package com.rinaldi.wrathful.feature.automation

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.automation.TransactionNotificationListener
import com.rinaldi.wrathful.core.designsystem.component.DetailScreen
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.SelectInput
import com.rinaldi.wrathful.core.designsystem.component.SheetModal
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.component.outlinedButtonColors
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.data.db.entity.AutomationSourceEntity
import com.rinaldi.wrathful.data.db.entity.CreditLineEntity
import com.rinaldi.wrathful.data.repository.AutomationRepository
import com.rinaldi.wrathful.data.repository.CardRepository
import com.rinaldi.wrathful.domain.BankProfiles
import com.rinaldi.wrathful.ui.InboxKey
import com.rinaldi.wrathful.ui.ParserTestKey
import com.rinaldi.wrathful.ui.ShellActions
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** App terpasang yang bisa dipilih sebagai sumber. [known] = punya profil pengurai bawaan. */
data class InstalledApp(val packageName: String, val label: String, val known: Boolean)

@HiltViewModel
class AutomationSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val automation: AutomationRepository,
    cards: CardRepository,
) : ViewModel() {
    val sources: StateFlow<List<AutomationSourceEntity>?> = automation.sources
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val cards: StateFlow<List<CreditLineEntity>> = cards.wallet.map { w -> w.cards.map { it.card } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _granted = MutableStateFlow(TransactionNotificationListener.isGranted(context))
    val granted: StateFlow<Boolean> = _granted.asStateFlow()

    private val _installed = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installed: StateFlow<List<InstalledApp>> = _installed.asStateFlow()

    /** Izin bisa berubah di layar Pengaturan; dicek ulang setiap kembali ke layar ini. */
    fun refresh() {
        _granted.value = TransactionNotificationListener.isGranted(context)
        viewModelScope.launch { _installed.value = loadInstalled() }
    }

    private suspend fun loadInstalled(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first != context.packageName }
            .map { (pkg, label) -> InstalledApp(pkg, BankProfiles.forPackage(pkg)?.label ?: label, BankProfiles.forPackage(pkg) != null) }
            .sortedWith(compareByDescending<InstalledApp> { it.known }.thenBy { it.label.lowercase() })
    }

    fun add(app: InstalledApp) = viewModelScope.launch { automation.setSource(app.packageName, app.label, enabled = true) }
    fun setEnabled(source: AutomationSourceEntity, enabled: Boolean) = viewModelScope.launch { automation.setSource(source.packageName, source.label, enabled) }
    fun setDefaultCard(source: AutomationSourceEntity, cardId: String?) = viewModelScope.launch { automation.setDefaultCard(source.packageName, cardId) }
    fun remove(source: AutomationSourceEntity) = viewModelScope.launch { automation.removeSource(source.packageName) }
}

@Composable
fun AutomationSettingsScreen(actions: ShellActions, viewModel: AutomationSettingsViewModel = hiltViewModel()) {
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val granted by viewModel.granted.collectAsStateWithLifecycle()
    val installed by viewModel.installed.collectAsStateWithLifecycle()
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val colors = WrathfulTheme.colors

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    DetailScreen(title = stringResource(R.string.automation_title), onBack = actions.back, onEdit = null, onDelete = null) {
        item { PrivacyCard(granted) { context.startActivity(TransactionNotificationListener.settingsIntent(context)) } }

        item { SectionHeader(stringResource(R.string.automation_sources)) }
        val list = sources ?: return@DetailScreen
        if (list.isEmpty()) item { FormNote(stringResource(R.string.automation_sources_empty)) }
        items(list, key = { it.packageName }) { source ->
            SourceRow(
                source, cards,
                onEnabled = { viewModel.setEnabled(source, it) },
                onCard = { viewModel.setDefaultCard(source, it) },
                onRemove = { viewModel.remove(source) },
            )
        }
        item {
            OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth(), colors = outlinedButtonColors()) {
                Icon(Icons.Outlined.Add, null)
                Spacer(Modifier.width(Spacing.sm))
                Text(stringResource(R.string.automation_add_app))
            }
        }

        item { SectionHeader(stringResource(R.string.automation_tools)) }
        item { LinkRow(Icons.Outlined.Inbox, stringResource(R.string.inbox_title), stringResource(R.string.automation_inbox_desc)) { actions.navigate(InboxKey) } }
        item { LinkRow(Icons.Outlined.Science, stringResource(R.string.parser_test_title), stringResource(R.string.parser_test_desc)) { actions.navigate(ParserTestKey) } }
        item { FormNote(stringResource(R.string.automation_patterns_note), Modifier.padding(top = Spacing.md)) }
    }

    if (showPicker) {
        val added = sources.orEmpty().map { it.packageName }.toSet()
        SheetModal(onDismiss = { showPicker = false }) {
            Text(stringResource(R.string.automation_add_app), style = WrathfulTheme.type.sectionHeader, color = colors.textPrimary, modifier = Modifier.padding(bottom = Spacing.md))
            val choices = installed.filter { it.packageName !in added }
            if (choices.isEmpty()) FormNote(stringResource(R.string.automation_no_apps))
            choices.forEach { app ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { viewModel.add(app); showPicker = false }
                        .padding(vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary)
                        Text(app.packageName, style = WrathfulTheme.type.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (app.known) StatusPill(stringResource(R.string.automation_known))
                }
            }
        }
    }
}

@Composable
private fun PrivacyCard(granted: Boolean, onGrant: () -> Unit) {
    val colors = WrathfulTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .padding(Spacing.cardPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lock, null, tint = colors.accent)
            Spacer(Modifier.width(Spacing.sm))
            Text(stringResource(R.string.automation_privacy_title), style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, modifier = Modifier.weight(1f))
            if (granted) StatusPill(stringResource(R.string.automation_active), color = colors.positive.copy(alpha = 0.2f), textColor = colors.positive)
        }
        Text(stringResource(R.string.automation_privacy_body), style = WrathfulTheme.type.caption, color = colors.textSecondary)
        if (!granted) {
            Button(
                onClick = onGrant,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            ) { Text(stringResource(R.string.automation_grant)) }
            FormNote(stringResource(R.string.automation_grant_hint))
        }
    }
}

@Composable
private fun SourceRow(
    source: AutomationSourceEntity,
    cards: List<CreditLineEntity>,
    onEnabled: (Boolean) -> Unit,
    onCard: (String?) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = WrathfulTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .padding(Spacing.cardPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(BankProfiles.forPackage(source.packageName)?.label ?: source.label, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary)
                Text(source.packageName, style = WrathfulTheme.type.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onRemove) { Icon(Icons.Outlined.Delete, stringResource(R.string.automation_remove_app, source.label), tint = colors.textSecondary) }
            Switch(
                checked = source.enabled,
                onCheckedChange = onEnabled,
                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent),
            )
        }
        if (cards.isNotEmpty()) {
            SelectInput(
                label = stringResource(R.string.automation_default_card),
                options = listOf<String?>(null) + cards.map { it.id },
                selected = source.defaultCreditLineId,
                optionLabel = { id ->
                    cards.firstOrNull { it.id == id }?.let { c -> listOfNotNull(c.bankName, c.last4?.let { "•••• $it" }).joinToString(" ") }
                        ?: stringResource(R.string.automation_no_default_card)
                },
                onSelect = onCard,
                supporting = stringResource(R.string.automation_default_card_hint),
            )
        }
    }
}

@Composable
private fun LinkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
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
