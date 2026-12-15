package com.rinaldi.wrathful.feature.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.PaddingValues
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.BackPageTitle
import com.rinaldi.wrathful.core.designsystem.component.IconTile
import com.rinaldi.wrathful.core.designsystem.component.SegmentedInput
import com.rinaldi.wrathful.core.designsystem.component.StatusPill
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.CategoryInfo
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.ui.LocalCategories
import com.rinaldi.wrathful.core.ui.iconVector
import com.rinaldi.wrathful.core.ui.label
import com.rinaldi.wrathful.core.ui.tint
import com.rinaldi.wrathful.ui.ShellActions
import com.rinaldi.wrathful.ui.TabContent

/** Pengaturan → Kategori: daftar per jenis, ketuk untuk mengubah, seret untuk mengurutkan. */
@Composable
fun CategoriesScreen(innerPadding: PaddingValues, actions: ShellActions, viewModel: CategoryEditorViewModel = hiltViewModel()) {
    val categories = LocalCategories.current
    val colors = WrathfulTheme.colors
    var type by rememberSaveable { mutableStateOf(EntryType.Expense) }
    var editingKey by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }

    // Urutan lokal selama diseret; disimpan setiap kali bertukar posisi.
    val fromDb = categories.ofType(type).map { it.key }
    var order by remember(type) { mutableStateOf(fromDb) }
    LaunchedEffect(fromDb) { if (fromDb.toSet() != order.toSet()) order = fromDb }
    val move: (String, Int) -> Unit = { key, delta ->
        val i = order.indexOf(key)
        val j = i + delta
        if (i >= 0 && j in order.indices) {
            order = order.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
            viewModel.reorder(type, order)
        }
    }

    TabContent(innerPadding) {
        item { BackPageTitle(stringResource(R.string.cat_manage_title), onBack = actions.back) }
        item {
            Column {
                SegmentedInput(EntryType.entries, type, { stringResource(it.label) }, { type = it })
                Text(
                    stringResource(R.string.cat_manage_hint),
                    style = WrathfulTheme.type.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
            }
        }
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.surface, Shapes.card),
            ) {
                order.forEachIndexed { index, key ->
                    androidx.compose.runtime.key(key) {
                        CategoryRow(
                            category = categories[key],
                            canMoveUp = index > 0,
                            canMoveDown = index < order.lastIndex,
                            onClick = { editingKey = key },
                            onMove = { move(key, it) },
                        )
                    }
                }
            }
        }
        item {
            TextButton(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null, tint = colors.accent)
                Spacer(Modifier.width(Spacing.sm))
                Text(stringResource(R.string.cat_add), color = colors.accent, style = WrathfulTheme.type.rowTitle)
            }
        }
    }

    // Kategori yang baru dihapus sudah tidak ada di daftar: sheet otomatis tidak tampil.
    editingKey?.takeIf { it in categories }?.let { key ->
        CategoryEditorSheet(
            existing = categories[key],
            type = type,
            onDismiss = { editingKey = null },
            onSaved = { editingKey = null },
            viewModel = viewModel,
        )
    }
    if (creating) {
        CategoryEditorSheet(
            existing = null,
            type = type,
            onDismiss = { creating = false },
            onSaved = { creating = false },
            typeLocked = true,
            viewModel = viewModel,
        )
    }
}

@Composable
private fun CategoryRow(
    category: CategoryInfo,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMove: (Int) -> Unit,
) {
    val colors = WrathfulTheme.colors
    var offset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var rowHeight by remember { mutableFloatStateOf(1f) }
    val up by rememberUpdatedState(canMoveUp)
    val down by rememberUpdatedState(canMoveDown)
    val move by rememberUpdatedState(onMove)
    val moveUp = stringResource(R.string.ov_move_up)
    val moveDown = stringResource(R.string.ov_move_down)

    val dragModifier = Modifier.pointerInput(category.key) {
        detectVerticalDragGestures(
            onDragStart = { dragging = true },
            onDragEnd = { dragging = false; offset = 0f },
            onDragCancel = { dragging = false; offset = 0f },
        ) { change, amount ->
            change.consume()
            offset += amount
            if (offset > rowHeight / 2 && down) { move(1); offset -= rowHeight }
            else if (offset < -rowHeight / 2 && up) { move(-1); offset += rowHeight }
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .onSizeChanged { rowHeight = it.height.toFloat().coerceAtLeast(1f) }
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { translationY = offset; shadowElevation = if (dragging) 12f else 0f }
            .background(if (dragging) colors.surfaceHigh else colors.surface, Shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                customActions = buildList {
                    if (canMoveUp) add(CustomAccessibilityAction(moveUp) { onMove(-1); true })
                    if (canMoveDown) add(CustomAccessibilityAction(moveDown) { onMove(1); true })
                }
            }
            .padding(start = Spacing.xs, end = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.DragIndicator,
            contentDescription = stringResource(R.string.ov_drag),
            tint = colors.textSecondary,
            modifier = Modifier
                .size(44.dp)
                .then(dragModifier)
                .padding(10.dp),
        )
        IconTile(category.iconVector, category.tint, Modifier.size(36.dp))
        Spacer(Modifier.width(Spacing.md))
        Text(
            category.label(),
            style = WrathfulTheme.type.rowTitle,
            color = if (category.hidden) colors.textSecondary else colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        when {
            category.hidden -> StatusPill(stringResource(R.string.cat_hidden_badge))
            category.isCustom -> StatusPill(stringResource(R.string.cat_custom_badge))
        }
    }
}
