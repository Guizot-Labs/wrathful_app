package com.rinaldi.wrathful.feature.overview

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.component.SectionHeader
import com.rinaldi.wrathful.core.designsystem.component.SheetModal
import com.rinaldi.wrathful.core.designsystem.component.IconTile
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

/**
 * Atur tile Ringkasan: saklar tampil/sembunyi dan urutan di dalam grupnya (seret pegangan, atau
 * aksi "pindah ke atas/bawah" untuk pembaca layar). Setiap perubahan langsung disimpan.
 */
@Composable
fun CustomizeOverviewSheet(
    tiles: List<Pair<OverviewTile, Boolean>>,
    onChange: (List<Pair<OverviewTile, Boolean>>) -> Unit,
    onDismiss: () -> Unit,
) {
    var list by remember { mutableStateOf(tiles) }
    val update: (List<Pair<OverviewTile, Boolean>>) -> Unit = { list = it; onChange(it) }
    val colors = WrathfulTheme.colors

    SheetModal(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ov_customize), style = WrathfulTheme.type.sectionHeader, color = colors.textPrimary, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ov_done), color = colors.accent) }
        }
        Text(stringResource(R.string.ov_customize_hint), style = WrathfulTheme.type.caption, color = colors.textSecondary)
        // SheetModal sudah menggulir isinya; jangan bungkus dengan verticalScroll lagi.
        Column {
            TileGroup.entries.forEach { group ->
                SectionHeader(stringResource(group.label))
                val inGroup = list.filter { it.first.group == group }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.surface, Shapes.card),
                ) {
                    inGroup.forEachIndexed { index, (tile, visible) ->
                        // key: baris ikut berpindah saat ditukar, jadi gestur seret tidak terputus.
                        key(tile) { ReorderRow(
                            tile = tile,
                            visible = visible,
                            canMoveUp = index > 0,
                            canMoveDown = index < inGroup.lastIndex,
                            onToggle = { on -> update(list.map { if (it.first == tile) tile to on else it }) },
                            onMove = { delta -> update(move(list, tile, delta)) },
                        ) }
                    }
                }
            }
            Spacer(Modifier.padding(bottom = Spacing.xl))
        }
    }
}

/** Pindahkan [tile] satu langkah ([delta] = −1 / +1) di antara tile segrupnya. */
internal fun move(list: List<Pair<OverviewTile, Boolean>>, tile: OverviewTile, delta: Int): List<Pair<OverviewTile, Boolean>> {
    val groupIdx = list.indices.filter { list[it].first.group == tile.group }
    val pos = groupIdx.indexOfFirst { list[it].first == tile }
    val targetPos = pos + delta
    if (pos < 0 || targetPos !in groupIdx.indices) return list
    val result = list.toMutableList()
    val a = groupIdx[pos]
    val b = groupIdx[targetPos]
    result[a] = list[b]
    result[b] = list[a]
    return result
}

@Composable
private fun ReorderRow(
    tile: OverviewTile,
    visible: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: (Boolean) -> Unit,
    onMove: (Int) -> Unit,
) {
    val colors = WrathfulTheme.colors
    val title = stringResource(tile.title)
    var offset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var rowHeight by remember { mutableFloatStateOf(1f) }
    val up by rememberUpdatedState(canMoveUp)
    val down by rememberUpdatedState(canMoveDown)
    val move by rememberUpdatedState(onMove)
    val moveUp = stringResource(R.string.ov_move_up)
    val moveDown = stringResource(R.string.ov_move_down)

    // Seret dari pegangan: setiap melewati setengah tinggi baris, tukar dengan tetangganya.
    val dragModifier = Modifier.pointerInput(tile) {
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
            .heightIn(min = 56.dp)
            .onSizeChanged { rowHeight = it.height.toFloat().coerceAtLeast(1f) }
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { translationY = offset; shadowElevation = if (dragging) 12f else 0f }
            .background(if (dragging) colors.surfaceHigh else colors.surface, Shapes.card)
            // Seluruh baris = saklar, jadi pembaca layar membaca nama tile + status sekaligus.
            .toggleable(value = visible, role = Role.Switch, onValueChange = onToggle)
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
        IconTile(tile.icon, tile.tint, Modifier.size(36.dp))
        Spacer(Modifier.width(Spacing.md))
        Text(title, style = WrathfulTheme.type.rowTitle, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = visible,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent),
        )
    }
}
