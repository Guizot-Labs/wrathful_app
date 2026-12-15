package com.rinaldi.wrathful.feature.assets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.rinaldi.wrathful.core.designsystem.component.BigAmountField
import com.rinaldi.wrathful.core.designsystem.component.OptionalChip
import com.rinaldi.wrathful.core.designsystem.component.PillTextField
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.component.ChipGrid
import com.rinaldi.wrathful.core.designsystem.component.ChipOption
import com.rinaldi.wrathful.core.designsystem.component.ConfirmDeleteDialog
import com.rinaldi.wrathful.core.designsystem.component.FormScreen
import com.rinaldi.wrathful.core.designsystem.component.LocalMainCurrency
import com.rinaldi.wrathful.core.designsystem.component.TextInput
import com.rinaldi.wrathful.core.model.AssetCategory
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.ui.visual
import com.rinaldi.wrathful.data.preferences.UserPreferencesRepository
import com.rinaldi.wrathful.data.repository.AssetInput
import com.rinaldi.wrathful.data.repository.AssetRepository
import com.rinaldi.wrathful.domain.AmountParser
import com.rinaldi.wrathful.ui.AssetFormKey
import com.rinaldi.wrathful.ui.ShellActions
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = AssetFormViewModel.Factory::class)
class AssetFormViewModel @AssistedInject constructor(
    @Assisted private val assetId: String?,
    private val assets: AssetRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    @AssistedFactory interface Factory { fun create(assetId: String?): AssetFormViewModel }

    val isEdit = assetId != null
    var name by mutableStateOf("")
    var category by mutableStateOf(AssetCategory.Savings)
    var valueText by mutableStateOf("")
    var notes by mutableStateOf("")
    var showErrors by mutableStateOf(false)
    var done by mutableStateOf(false)
        private set

    init {
        if (assetId != null) viewModelScope.launch {
            val currency = preferences.preferences.first().mainCurrency
            assets.get(assetId)?.let { a ->
                name = a.name
                category = a.category
                valueText = AmountParser.toInput(a.value, currency)
                notes = a.notes.orEmpty()
            }
        }
    }

    /** Nilai aset boleh 0 (mis. rekening kosong) tapi harus terisi angka. */
    fun value(currency: Currency) = AmountParser.parse(valueText, currency)

    fun save(currency: Currency) {
        showErrors = true
        val value = value(currency) ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            assets.save(AssetInput(assetId, name, category, value, notes))
            done = true
        }
    }

    fun delete() = viewModelScope.launch {
        assetId?.let { assets.delete(it) }
        done = true
    }
}

@Composable
fun AssetFormScreen(key: AssetFormKey, actions: ShellActions) {
    val vm = hiltViewModel<AssetFormViewModel, AssetFormViewModel.Factory>(creationCallback = { it.create(key.assetId) })
    val currency = LocalMainCurrency.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(vm.done) { if (vm.done) actions.back() }

    FormScreen(
        title = stringResource(if (vm.isEdit) R.string.asset_form_edit else R.string.asset_form_new),
        onBack = actions.back,
        onSave = { vm.save(currency) },
        onDelete = if (vm.isEdit) ({ confirmDelete = true }) else null,
    ) {
        var showNotes by rememberSaveable { mutableStateOf(false) }
        BigAmountField(
            vm.valueText, { vm.valueText = it }, currency, stringResource(R.string.asset_value),
            error = if (vm.showErrors && vm.value(currency) == null) stringResource(R.string.field_required) else null,
            caption = stringResource(R.string.asset_value),
            modifier = Modifier.padding(vertical = Spacing.md),
        )
        PillTextField(
            vm.name, { vm.name = it }, stringResource(R.string.field_name),
            error = if (vm.showErrors && vm.name.isBlank()) stringResource(R.string.field_required) else null,
            capitalization = KeyboardCapitalization.Words, maxLength = 50,
        )
        ChipGrid(
            label = stringResource(R.string.field_category),
            options = AssetCategory.entries.map { ChipOption(it, stringResource(it.visual.label), it.visual.icon, it.visual.color) },
            selected = vm.category,
            onSelect = { vm.category = it },
        )
        // Catatan opsional: chip "+ Catatan" dulu, field muncul saat diketuk atau sudah berisi.
        if (showNotes || vm.notes.isNotEmpty()) {
            PillTextField(vm.notes, { vm.notes = it }, stringResource(R.string.field_notes), singleLine = false, maxLength = 200)
        } else {
            OptionalChip(stringResource(R.string.field_notes), { showNotes = true })
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.asset_delete_title),
            body = stringResource(R.string.asset_delete_body),
            onConfirm = { confirmDelete = false; vm.delete() },
            onDismiss = { confirmDelete = false },
        )
    }
}
