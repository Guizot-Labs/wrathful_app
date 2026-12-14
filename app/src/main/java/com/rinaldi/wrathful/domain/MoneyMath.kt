package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.money.Currency
import java.math.BigDecimal
import java.math.RoundingMode

/** Kurs disimpan sebagai micro (×1.000.000) supaya tidak ada Double di data. */
const val RATE_ONE: Long = 1_000_000L

object Fx {
    /**
     * Konversi ke mata uang utama memakai kurs yang DISIMPAN saat transaksi dibuat
     * (aturan bisnis #5) — angka historis tidak berubah walau kurs hari ini berubah.
     *
     * [rateMicros] = berapa unit utama [main] untuk 1 unit utama [from], ×1e6.
     */
    fun toMain(amountMinor: Long, from: Currency, rateMicros: Long, main: Currency): Long {
        if (from == main) return amountMinor
        return BigDecimal.valueOf(amountMinor)
            .multiply(BigDecimal.valueOf(rateMicros))
            .multiply(BigDecimal.valueOf(main.minorFactor))
            .divide(BigDecimal.valueOf(from.minorFactor).multiply(BigDecimal.valueOf(RATE_ONE)), 0, RoundingMode.HALF_EVEN)
            .longValueExact()
    }
}

object NetWorth {
    /**
     * Aturan bisnis #4: aset + piutang − utang − limit kartu terpakai − sisa cicilan & KPR.
     * Limit terpakai negatif (bayar lebih) menambah kekayaan, sama seperti v_net_worth.
     * Piutang/utang yang ditandai "tidak dihitung" sudah dikeluarkan pemanggil.
     */
    fun compute(assets: Long, cardUsed: Long, receivables: Long = 0, borrowings: Long = 0, loans: Long = 0): Long =
        assets + receivables - borrowings - cardUsed - loans
}

object AmountParser {
    /**
     * Mengubah input pengguna menjadi unit terkecil. Mata uang tanpa desimal (IDR, JPY):
     * semua non-digit dibuang, jadi "1.250.000" dan "1,250,000" sama-sama 1250000.
     * Mata uang berdesimal: pemisah terakhir yang diikuti 1–2 digit dianggap desimal.
     * Mengembalikan null untuk input kosong/tak valid/meluap.
     */
    fun parse(text: String, currency: Currency): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.any { !it.isDigit() && it != '.' && it != ',' && it != ' ' }) return null
        val clean = trimmed.replace(" ", "")
        if (clean.none { it.isDigit() }) return null

        var majorDigits = clean
        var minorDigits = ""
        if (currency.fractionDigits > 0) {
            val sep = clean.indexOfLast { it == '.' || it == ',' }
            if (sep >= 0) {
                val tail = clean.substring(sep + 1)
                if (tail.length in 1..currency.fractionDigits && tail.all(Char::isDigit)) {
                    majorDigits = clean.substring(0, sep)
                    minorDigits = tail.padEnd(currency.fractionDigits, '0')
                }
            }
        }
        val major = majorDigits.filter(Char::isDigit).ifEmpty { "0" }
        return try {
            val minor = if (minorDigits.isEmpty()) 0L else minorDigits.toLong()
            Math.addExact(Math.multiplyExact(major.toLong(), currency.minorFactor), minor)
        } catch (_: ArithmeticException) {
            null
        } catch (_: NumberFormatException) {
            null
        }
    }

    /** Kebalikan dari [parse] untuk mengisi field saat mengedit (tanpa simbol, tanpa pemisah ribuan). */
    fun toInput(amountMinor: Long, currency: Currency): String {
        if (currency.fractionDigits == 0) return amountMinor.toString()
        val major = amountMinor / currency.minorFactor
        val minor = amountMinor % currency.minorFactor
        return if (minor == 0L) major.toString() else "$major,${minor.toString().padStart(currency.fractionDigits, '0')}"
    }
}
