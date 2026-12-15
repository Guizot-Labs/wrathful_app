package com.rinaldi.wrathful.feature.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.FormNote
import com.rinaldi.wrathful.core.designsystem.component.MenuChip
import com.rinaldi.wrathful.core.designsystem.component.PillTextField
import com.rinaldi.wrathful.core.designsystem.component.RoundIconButton
import com.rinaldi.wrathful.core.designsystem.component.SegmentedInput
import com.rinaldi.wrathful.core.designsystem.component.SelectInput
import com.rinaldi.wrathful.core.designsystem.component.ClosableSheetModal
import com.rinaldi.wrathful.core.designsystem.component.SwitchRow
import com.rinaldi.wrathful.core.designsystem.component.IconTile
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.Categories
import com.rinaldi.wrathful.core.model.CategoryInfo
import com.rinaldi.wrathful.core.model.defaultColor
import com.rinaldi.wrathful.core.model.defaultIcon
import androidx.compose.runtime.LaunchedEffect
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.ui.CategoryColors
import com.rinaldi.wrathful.core.ui.CategoryIcons
import com.rinaldi.wrathful.core.ui.LocalCategories
import com.rinaldi.wrathful.core.ui.categoryOf
import com.rinaldi.wrathful.core.ui.iconVector
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.tint
import com.rinaldi.wrathful.data.repository.CategoryInput
import com.rinaldi.wrathful.data.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoryEditorViewModel @Inject constructor(private val repository: CategoryRepository) : ViewModel() {
    fun save(input: CategoryInput, onDone: (String) -> Unit) = viewModelScope.launch { onDone(repository.save(input)) }
    fun setHidden(key: String, hidden: Boolean) = viewModelScope.launch { repository.setHidden(key, hidden) }
    fun reset(key: String) = viewModelScope.launch { repository.resetBuiltin(key) }
    fun reorder(type: EntryType, keys: List<String>) = viewModelScope.launch { repository.reorder(type, keys) }
    fun usageCount(key: String, onResult: (Int) -> Unit) = viewModelScope.launch { onResult(repository.usageCount(key)) }
    fun delete(key: String, replacement: String, onDone: () -> Unit) = viewModelScope.launch {
        repository.delete(key, replacement)
        onDone()
    }
}

/** Kategori terkini untuk [LocalCategories] (disediakan shell untuk semua layar). */
@HiltViewModel
class CategoriesViewModel @Inject constructor(repository: CategoryRepository) : ViewModel() {
    val categories: StateFlow<Categories> = repository.categories
        .stateIn(viewModelScope, SharingStarted.Eagerly, Categories.Default)
}

/** Sentinel di menu kategori untuk "Kategori baru…". */
private const val NEW_CATEGORY = "__new__"

/**
 * Chip kategori untuk form: kategori yang terlihat untuk [type] (pilihan saat ini tetap ada walau
 * disembunyikan) + "Kategori baru…" yang membuka editor lalu langsung memilih hasilnya.
 */
@Composable
fun CategoryMenuChip(type: EntryType, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val categories = LocalCategories.current
    var creating by rememberSaveable { mutableStateOf(false) }
    val accent = WrathfulTheme.colors.accent
    MenuChip(
        options = categories.visible(type, keep = selected).map { it.key } + NEW_CATEGORY,
        selected = selected,
        optionLabel = { key -> if (key == NEW_CATEGORY) stringResource(R.string.cat_new_menu) else categoryOf(key).label() },
        onSelect = { key -> if (key == NEW_CATEGORY) creating = true else onSelect(key) },
        optionIcon = { key ->
            if (key == NEW_CATEGORY) Icons.Filled.Add to accent
            else categories[key].let { it.iconVector to it.tint }
        },
        modifier = modifier,
    )
    if (creating) {
        CategoryEditorSheet(existing = null, type = type, typeLocked = true, onDismiss = { creating = false }, onSaved = { creating = false; onSelect(it) })
    }
}

/**
 * Editor kategori (sheet): nama, ikon, warna. Untuk kategori yang sudah ada juga saklar
 * sembunyikan, kembalikan ke bawaan (bawaan), atau hapus + pindahkan data (buatan pengguna).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorSheet(
    existing: CategoryInfo?,
    type: EntryType,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
    typeLocked: Boolean = false,
    viewModel: CategoryEditorViewModel = hiltViewModel(),
) {
    val colors = WrathfulTheme.colors
    val builtinName = existing?.builtin?.let { stringResource(it.label) }
    var name by rememberSaveable { mutableStateOf(existing?.name ?: builtinName.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(existing?.icon ?: "label") }
    var color by rememberSaveable { mutableStateOf(existing?.color ?: "blue") }
    var newType by rememberSaveable { mutableStateOf(type) }
    var showError by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    // close dari ClosableSheetModal: sheet turun dengan animasi dulu, baru dikeluarkan dari komposisi.
    ClosableSheetModal(onDismiss = onDismiss) { close ->
    val save: () -> Unit = {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            showError = true
        } else {
            // Nama bawaan yang tidak diubah disimpan kosong supaya tetap ikut bahasa app.
            val stored = if (existing?.builtin != null && trimmed == builtinName) "" else trimmed
            viewModel.save(CategoryInput(existing?.key, newType, stored, icon, color)) { key -> close { onSaved(key) } }
        }
    }

        Row(Modifier.fillMaxWidth().padding(bottom = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.Filled.Close, stringResource(R.string.cancel), onClick = { close(onDismiss) })
            Text(
                stringResource(if (existing == null) R.string.cat_new else R.string.cat_edit),
                style = WrathfulTheme.type.rowTitle,
                color = colors.textPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = Spacing.sm)
                    .semantics { heading() },
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            RoundIconButton(Icons.Filled.Check, stringResource(R.string.save), onClick = save, filled = true)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                IconTile(CategoryIcons[icon], CategoryColors[color], Modifier.size(64.dp))
            }
            if (existing == null && !typeLocked) {
                SegmentedInput(EntryType.entries, newType, { stringResource(it.label) }, { newType = it })
            }
            PillTextField(
                name, { name = it; showError = false }, stringResource(R.string.cat_name),
                maxLength = 30,
                capitalization = KeyboardCapitalization.Words,
                error = if (showError) stringResource(R.string.cat_name_required) else null,
            )

            Text(stringResource(R.string.cat_color), style = WrathfulTheme.type.caption, color = colors.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                CategoryColors.all.forEach { (key, c) ->
                    val isSelected = key == color
                    val description = stringResource(R.string.cat_color_option, key)
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(if (isSelected) 3.dp else 0.dp, if (isSelected) colors.textPrimary else c, CircleShape)
                            .padding(if (isSelected) 6.dp else 0.dp)
                            .clip(CircleShape)
                            .background(c)
                            .clickable(role = Role.RadioButton) { color = key }
                            .semantics { contentDescription = description; selected = isSelected },
                    )
                }
            }

            Text(stringResource(R.string.cat_icon), style = WrathfulTheme.type.caption, color = colors.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                CategoryIcons.all.forEach { (key, vector) ->
                    val isSelected = key == icon
                    val description = stringResource(R.string.cat_icon_option, key.replace('_', ' '))
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) CategoryColors[color].copy(alpha = 0.25f) else colors.surfaceHigh)
                            .border(if (isSelected) 2.dp else 0.dp, if (isSelected) CategoryColors[color] else colors.surfaceHigh, CircleShape)
                            .clickable(role = Role.RadioButton) { icon = key }
                            .semantics { contentDescription = description; selected = isSelected },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(vector, null, tint = if (isSelected) CategoryColors[color] else colors.textSecondary, modifier = Modifier.size(22.dp))
                    }
                }
            }

            if (existing != null) {
                SwitchRow(
                    title = stringResource(R.string.cat_hide),
                    subtitle = stringResource(R.string.cat_hide_desc),
                    checked = existing.hidden,
                    onCheckedChange = { viewModel.setHidden(existing.key, it) },
                )
                if (existing.builtin != null) {
                    FormNote(stringResource(R.string.cat_builtin_note))
                    val customized = existing.name != null || existing.icon != existing.builtin.defaultIcon || existing.color != existing.builtin.defaultColor
                    if (customized) {
                        TextButton(onClick = { viewModel.reset(existing.key); close(onDismiss) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Restore, null, tint = colors.textPrimary)
                            Spacer(Modifier.width(Spacing.sm))
                            Text(stringResource(R.string.cat_reset), color = colors.textPrimary, style = WrathfulTheme.type.rowTitle)
                        }
                    }
                } else {
                    TextButton(onClick = { deleting = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Delete, null, tint = colors.negative)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(stringResource(R.string.delete), color = colors.negative, style = WrathfulTheme.type.rowTitle)
                    }
                }
            }
            Spacer(Modifier.height(Spacing.lg))
        }

        if (deleting && existing != null) {
            DeleteCategoryDialog(existing, viewModel, onDismiss = { deleting = false }, onDeleted = { deleting = false; close(onDismiss) })
        }
    }
}

/** Hapus kategori buatan pengguna: tampilkan jumlah data yang dipakai dan pilih kategori pengganti. */
@Composable
private fun DeleteCategoryDialog(category: CategoryInfo, viewModel: CategoryEditorViewModel, onDismiss: () -> Unit, onDeleted: () -> Unit) {
    val categories = LocalCategories.current
    val options = categories.visible(category.type).filter { it.key != category.key }.map { it.key }
        .ifEmpty { listOf(Categories.fallback(category.type)) }
    var replacement by rememberSaveable { mutableStateOf(options.first()) }
    var usage by remember { mutableIntStateOf(-1) }
    LaunchedEffect(category.key) { viewModel.usageCount(category.key) { usage = it } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cat_delete_title, category.label())) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                when {
                    usage < 0 -> {}
                    usage == 0 -> Text(stringResource(R.string.cat_delete_unused))
                    else -> Text(pluralStringResource(R.plurals.cat_delete_used, usage, usage))
                }
                if (usage != 0) {
                    SelectInput(
                        label = stringResource(R.string.cat_move_to),
                        options = options,
                        selected = replacement,
                        optionLabel = { categoryOf(it).label() },
                        onSelect = { replacement = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = usage >= 0, onClick = { viewModel.delete(category.key, replacement, onDeleted) }) {
                Text(stringResource(R.string.delete), color = WrathfulTheme.colors.negative)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = WrathfulTheme.colors.surfaceAlt,
    )
}
