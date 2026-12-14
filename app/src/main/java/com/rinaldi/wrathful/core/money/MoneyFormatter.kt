package com.rinaldi.wrathful.core.money

import kotlin.math.absoluteValue

/**
 * Satu-satunya tempat format nominal. Semua layar memakai ini (lewat `MoneyText`) supaya
 * tidak ada layar yang menulis `1.234.567` sementara layar lain `1234567`.
 *
 * Aritmetika murni `Long` — tidak lewat Double, jadi tidak ada pembulatan diam-diam.
 */
data class NumberStyle(val grouping: Char, val decimal: Char, val symbolSpace: Boolean) {
    companion object {
        /** Gaya Indonesia: `Rp 1.234.567,89`. */
        val Indonesian = NumberStyle(grouping = '.', decimal = ',', symbolSpace = true)
        /** Gaya Inggris: `Rp1,234,567.89`. */
        val English = NumberStyle(grouping = ',', decimal = '.', symbolSpace = false)

        fun forLanguage(language: String): NumberStyle =
            if (language == "en") English else Indonesian
    }
}

enum class SignDisplay {
    /** Tanda minus hanya untuk nilai negatif. */
    Auto,
    /** Selalu tampilkan + atau − (untuk transaksi: pemasukan/pengeluaran). */
    Always,
    /** Tanpa tanda sama sekali (nilai absolut). */
    Never,
}

object MoneyFormatter {
    const val HIDDEN = "••••"

    fun format(
        amountMinor: Long,
        currency: Currency,
        style: NumberStyle = NumberStyle.Indonesian,
        sign: SignDisplay = SignDisplay.Auto,
        showFraction: Boolean = currency.fractionDigits > 0,
    ): String {
        val negative = amountMinor < 0
        // absoluteValue Long.MIN_VALUE tetap negatif; nominal sebesar itu tidak realistis, jadi dijepit.
        val abs = if (amountMinor == Long.MIN_VALUE) Long.MAX_VALUE else amountMinor.absoluteValue
        val factor = currency.minorFactor
        val major = abs / factor
        val minor = abs % factor

        val number = buildString {
            append(group(major, style.grouping))
            if (showFraction && currency.fractionDigits > 0) {
                append(style.decimal)
                append(minor.toString().padStart(currency.fractionDigits, '0'))
            }
        }
        val signText = when (sign) {
            SignDisplay.Never -> ""
            SignDisplay.Auto -> if (negative) "−" else ""
            SignDisplay.Always -> if (negative) "−" else if (abs == 0L) "" else "+"
        }
        val space = if (style.symbolSpace) " " else ""
        return "$signText${currency.symbol}$space$number"
    }

    /** Pemisah ribuan tanpa Locale/NumberFormat agar hasil deterministik di semua perangkat. */
    internal fun group(value: Long, separator: Char): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val out = StringBuilder(digits.length + digits.length / 3)
        val head = digits.length % 3
        if (head > 0) out.append(digits, 0, head)
        var i = head
        while (i < digits.length) {
            if (out.isNotEmpty()) out.append(separator)
            out.append(digits, i, i + 3)
            i += 3
        }
        return out.toString()
    }
}
