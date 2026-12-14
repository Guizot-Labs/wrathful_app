package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.core.designsystem.theme.Shapes
import com.rinaldi.wrathful.core.designsystem.theme.Spacing
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

/** Judul halaman besar di luar kartu — jangkar visual, bukan app bar kecil. */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = Spacing.lg, bottom = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = WrathfulTheme.type.pageTitle,
            color = WrathfulTheme.colors.textPrimary,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        trailing?.invoke()
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = WrathfulTheme.type.sectionHeader,
        color = WrathfulTheme.colors.textPrimary,
        modifier = modifier
            .padding(top = Spacing.sectionGap, bottom = Spacing.md)
            .semantics { heading() },
    )
}

/** Status kosong selalu memberi satu jalan keluar yang jelas. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WrathfulTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface, Shapes.card)
            .padding(horizontal = Spacing.xl, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Box(
            Modifier
                .size(56.dp)
                .background(colors.surfaceHigh, Shapes.iconTile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(title, style = WrathfulTheme.type.sectionHeader, color = colors.textPrimary, textAlign = TextAlign.Center)
        Text(body, style = WrathfulTheme.type.body, color = colors.textSecondary, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Spacer(Modifier.height(Spacing.sm))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            ) { Text(actionLabel, style = WrathfulTheme.type.rowTitle) }
        }
    }
}

/** Sheet modal: sudut atas 28dp + grabber, latar sedikit terangkat dari halaman. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetModal(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Tanpa posisi setengah terbuka: sheet langsung penuh lalu bisa ditarik turun untuk ditutup.
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = Shapes.sheetTop,
        containerColor = if (WrathfulTheme.colors.isDark) androidx.compose.ui.graphics.Color(0xFF151515) else WrathfulTheme.colors.page,
        contentColor = WrathfulTheme.colors.textPrimary,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // Daftar Tambah/pemilih bagian bisa lebih tinggi dari layar kecil atau teks besar.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter)
                .navigationBarsPadding()
                .padding(bottom = Spacing.lg),
            content = content,
        )
    }
}
