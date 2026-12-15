package com.rinaldi.wrathful.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

/** Sudut atas sheet form: sangat bulat, sesuai pola editor. */
private val SheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

/**
 * Menampilkan [entry] di atas layar sebelumnya sebagai bottom sheet modal. Layar di bawahnya
 * tetap terlihat (overlay), jadi form terasa "melayang" di atas konteksnya.
 */
@OptIn(ExperimentalMaterial3Api::class)
internal data class BottomSheetScene<T : Any>(
    override val key: T,
    override val previousEntries: List<NavEntry<T>>,
    override val overlaidEntries: List<NavEntry<T>>,
    private val entry: NavEntry<T>,
    private val properties: ModalBottomSheetProperties,
    private val onBack: () -> Unit,
) : OverlayScene<T> {

    override val entries: List<NavEntry<T>> = listOf(entry)

    private var sheetState: SheetState? = null

    override val content: @Composable () -> Unit = {
        // Form tidak punya posisi setengah: langsung penuh sesuai isi (maks. tinggi layar).
        val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
        sheetState = state
        val colors = WrathfulTheme.colors
        ModalBottomSheet(
            onDismissRequest = onBack,
            sheetState = state,
            shape = SheetShape,
            containerColor = if (colors.isDark) Color(0xFF151515) else colors.page,
            contentColor = colors.textPrimary,
            scrimColor = Color.Black.copy(alpha = 0.6f),
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.textSecondary.copy(alpha = 0.5f)) },
            // Jaga jarak dari status bar; inset bawah/keyboard ditangani isi sheet (FormScreen).
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            properties = properties,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            entry.Content()
        }
    }

    /** Jalankan animasi turun saat entri dikeluarkan dari tumpukan (simpan/batal). */
    override suspend fun onRemove() {
        sheetState?.hide()
    }
}

/**
 * Strategi scene: entri yang metadata-nya berisi [bottomSheet] tampil sebagai sheet.
 * Harus dipasang sebelum strategi non-overlay.
 */
@OptIn(ExperimentalMaterial3Api::class)
class BottomSheetSceneStrategy<T : Any> : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val last = entries.lastOrNull() ?: return null
        val properties = last.metadata[BottomSheetKey] ?: return null
        @Suppress("UNCHECKED_CAST")
        return BottomSheetScene(
            key = last.contentKey as T,
            previousEntries = entries.dropLast(1),
            overlaidEntries = entries.dropLast(1),
            entry = last,
            properties = properties,
            onBack = onBack,
        )
    }

    companion object {
        fun bottomSheet(properties: ModalBottomSheetProperties = ModalBottomSheetProperties()) =
            metadata { put(BottomSheetKey, properties) }

        object BottomSheetKey : NavMetadataKey<ModalBottomSheetProperties>
    }
}
