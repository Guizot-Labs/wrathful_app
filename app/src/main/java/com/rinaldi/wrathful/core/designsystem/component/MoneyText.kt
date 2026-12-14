package com.rinaldi.wrathful.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.rinaldi.wrathful.core.designsystem.theme.WrathfulTheme
import com.rinaldi.wrathful.core.money.Currency
import com.rinaldi.wrathful.core.money.MoneyFormatter
import com.rinaldi.wrathful.core.money.NumberStyle
import com.rinaldi.wrathful.core.money.SignDisplay

/** Mode privasi: true → semua [MoneyText] tampil sebagai ••••. */
val LocalAmountsHidden = compositionLocalOf { false }

/** Mata uang utama pengguna (preferensi). */
val LocalMainCurrency = staticCompositionLocalOf { Currency.Default }

@Composable
fun currentNumberStyle(): NumberStyle {
    val language = LocalConfiguration.current.locales[0]?.language ?: "id"
    return NumberStyle.forLanguage(language)
}

/**
 * Satu komponen untuk semua nominal: format mata uang, pemisah ribuan, angka tabular
 * (dari [style]), dan mode sembunyi. Panjang berlebih dipotong elips, tidak membungkus,
 * supaya kolom nominal tetap satu baris.
 */
@Composable
fun MoneyText(
    amountMinor: Long,
    modifier: Modifier = Modifier,
    currency: Currency = LocalMainCurrency.current,
    style: TextStyle = WrathfulTheme.type.rowValue,
    color: Color = Color.Unspecified,
    sign: SignDisplay = SignDisplay.Auto,
    fontSize: TextUnit = TextUnit.Unspecified,
    hidden: Boolean = LocalAmountsHidden.current,
) {
    val formatted = MoneyFormatter.format(amountMinor, currency, currentNumberStyle(), sign)
    val shown = if (hidden) "${currency.symbol} ${MoneyFormatter.HIDDEN}" else formatted
    Text(
        text = shown,
        modifier = if (hidden) modifier.semantics { contentDescription = MoneyFormatter.HIDDEN } else modifier,
        style = style,
        color = if (color == Color.Unspecified) WrathfulTheme.colors.textPrimary else color,
        fontSize = fontSize,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
    )
}

@Preview
@Composable
private fun MoneyTextPreview() {
    WrathfulTheme {
        Column {
            MoneyText(1_234_567_890, style = WrathfulTheme.type.hero)
            MoneyText(-998, currency = Currency.USD, sign = SignDisplay.Always)
            MoneyText(111_111, fontSize = 20.sp)
            MoneyText(888_888, fontSize = 20.sp)
            MoneyText(42_000, hidden = true)
        }
    }
}
