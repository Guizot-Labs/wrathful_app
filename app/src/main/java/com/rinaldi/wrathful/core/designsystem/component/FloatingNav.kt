package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme

/**
 * Navigasi mengambang 3 tombol bulat berefek kaca (tanpa label teks): kiri = bagian aktif,
 * tengah = tambah (lebih besar, warna aksen), kanan = pindah bagian. Label tetap ada untuk
 * screen reader lewat [contentDescription]. Konten di belakangnya terlihat samar karena isian
 * tembus pandang; blur sungguhan sengaja tidak dipakai (mahal dan tidak tersedia di semua API).
 */
@Composable
fun FloatingNav(
    leftIcon: ImageVector,
    leftDescription: String,
    onLeft: () -> Unit,
    addIcon: ImageVector,
    addDescription: String,
    onAdd: () -> Unit,
    gridIcon: ImageVector,
    gridDescription: String,
    onGrid: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassButton(leftIcon, leftDescription, onLeft, size = 56.dp)
        GlassButton(addIcon, addDescription, onAdd, size = 64.dp, accent = true)
        GlassButton(gridIcon, gridDescription, onGrid, size = 56.dp)
    }
}

@Composable
private fun GlassButton(icon: ImageVector, description: String, onClick: () -> Unit, size: Dp, accent: Boolean = false) {
    val colors = WrathfulTheme.colors
    val base = if (accent) colors.accent else colors.surfaceHigh
    // Kaca: isian tembus pandang + kilau tipis di bagian atas + tepi terang 1px.
    val fill = Brush.verticalGradient(
        listOf(
            // Cukup tembus untuk kesan kaca, cukup pekat agar ikon tetap terbaca di atas teks.
            lerpWhite(base, 0.14f).copy(alpha = if (accent) 0.96f else 0.90f),
            base.copy(alpha = if (accent) 0.94f else 0.84f),
        ),
    )
    val edge = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.06f)))
    Box(
        Modifier
            .size(size)
            .shadow(elevation = 12.dp, shape = CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, edge, CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (accent) colors.onAccent else colors.textPrimary, modifier = Modifier.size(if (accent) 28.dp else 24.dp))
    }
}

private fun lerpWhite(c: Color, t: Float) = Color(
    red = c.red + (1f - c.red) * t,
    green = c.green + (1f - c.green) * t,
    blue = c.blue + (1f - c.blue) * t,
    alpha = c.alpha,
)

@Preview(backgroundColor = 0xFF000000, showBackground = true)
@Composable
private fun FloatingNavPreview() {
    WrathfulTheme {
        FloatingNav(
            Icons.Filled.ShoppingCart, "Belanja", {},
            Icons.Filled.Add, "Tambah", {},
            Icons.Filled.GridView, "Pindah bagian", {},
        )
    }
}
