package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.model.CardTheme
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.ui.gradient
import com.rinaldi.wrathful.core.ui.label

/** Rasio ISO/IEC 7810 ID-1 (kartu fisik). */
const val CARD_ASPECT = 1.586f

/**
 * Kartu generatif: gradien dari tema + nama penerbit + 4 digit terakhir. Sengaja tidak memakai
 * card art bank (hak cipta pemiliknya). Teks putih di atas gradien gelap tetap kontras.
 */
@Composable
fun CardVisual(
    bankName: String,
    productName: String?,
    last4: String?,
    type: CardType,
    theme: CardTheme,
    modifier: Modifier = Modifier,
) {
    val g = theme.gradient
    val typeLabel = stringResource(type.label)
    val description = listOfNotNull(bankName, productName, typeLabel, last4?.let { "•••• $it" }).joinToString(", ")
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(CARD_ASPECT)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(g.start, g.end)))
            .drawBehind {
                // Lingkaran samar sebagai tekstur, digambar sendiri (bukan aset).
                drawCircle(Color.White.copy(alpha = 0.06f), radius = size.width * 0.55f, center = Offset(size.width * 0.95f, size.height * 0.05f))
                drawCircle(Color.White.copy(alpha = 0.04f), radius = size.width * 0.35f, center = Offset(size.width * 0.1f, size.height * 1.05f))
            }
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(bankName, color = Color.White, style = WrathfulTheme.type.rowTitle.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (productName != null) {
                        Text(productName, color = Color.White.copy(alpha = 0.75f), style = WrathfulTheme.type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(
                    typeLabel,
                    color = Color.White,
                    style = WrathfulTheme.type.micro,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            // Chip kartu (sederhana).
            Box(
                Modifier
                    .size(width = 36.dp, height = 26.dp)
                    .background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(5.dp)),
            )
            Spacer(Modifier.size(10.dp))
            Text(
                "••••  ${last4 ?: "····"}",
                color = Color.White,
                style = WrathfulTheme.type.rowValue.copy(fontSize = 18.sp, letterSpacing = 2.sp),
            )
        }
    }
}

@Preview(widthDp = 340)
@Composable
private fun CardVisualPreview() {
    WrathfulTheme {
        CardVisual("Bank Nusantara", "Platinum Rewards", "4821", CardType.Credit, CardTheme.Ocean)
    }
}
