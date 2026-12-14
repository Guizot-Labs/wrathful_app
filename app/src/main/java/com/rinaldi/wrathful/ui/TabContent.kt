package com.rinaldi.wrathful.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.R
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

/**
 * Kerangka isi tab: daftar vertikal dengan gutter 16dp dan ruang bawah untuk FAB.
 * Inset atas dipakai sebagai padding (bukan contentPadding) supaya konten yang digulir
 * tidak lewat di bawah jam/status bar dan bertumpuk dengan teksnya.
 */
@Composable
fun TabContent(
    innerPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val padding = innerPadding.withFabClearance()
    val demo = LocalDemoMode.current
    val listState = rememberLazyListState()
    // Tombol kiri navigasi mengambang = "ke atas" untuk bagian yang sedang tampil.
    val scrollToTop = LocalScrollToTop.current
    LaunchedEffect(scrollToTop, listState) {
        scrollToTop.collect { listState.animateScrollToItem(0) }
    }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = Spacing.gutter,
            end = Spacing.gutter,
            bottom = padding.calculateBottomPadding() + 8.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.rowGap),
    ) {
        if (demo) item(key = "demo-banner") { DemoBanner() }
        content()
    }
}

/** Pengingat bahwa angka di layar bukan milik pengguna; keluar dari mode demo lewat tab Akun. */
@Composable
private fun DemoBanner() {
    val colors = WrathfulTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = Spacing.sm)
            .background(colors.accent.copy(alpha = 0.16f), Shapes.pill)
            .padding(horizontal = Spacing.md, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Science, null, tint = colors.accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(Spacing.sm))
        Text(stringResource(R.string.demo_banner), style = WrathfulTheme.type.micro, color = colors.textPrimary)
    }
}
