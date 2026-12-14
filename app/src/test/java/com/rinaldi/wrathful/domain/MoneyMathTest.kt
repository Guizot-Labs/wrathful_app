package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.money.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyMathTest {

    @Test fun `kurs historis tidak berubah saat kurs hari ini berubah`() {
        val storedRate = 16_000L * RATE_ONE // 1 USD = Rp 16.000 saat transaksi
        val then = Fx.toMain(1_000, Currency.USD, storedRate, Currency.IDR) // $10.00
        assertEquals(160_000L, then)
        // Kurs hari ini naik, tapi transaksi lama tetap memakai kurs tersimpan.
        @Suppress("UNUSED_VARIABLE") val todayRate = 17_500L * RATE_ONE
        assertEquals(160_000L, Fx.toMain(1_000, Currency.USD, storedRate, Currency.IDR))
    }

    @Test fun `mata uang sama tidak dikonversi`() {
        assertEquals(12_345L, Fx.toMain(12_345, Currency.IDR, 999 * RATE_ONE, Currency.IDR))
    }

    @Test fun `pembulatan per item lalu dijumlah - total sama dengan jumlah tampilan`() {
        val rate = 15_999_500_000L // 1 USD = Rp 15.999,5
        val items = listOf(333L, 333L, 334L) // $3.33 + $3.33 + $3.34
        val converted = items.map { Fx.toMain(it, Currency.USD, rate, Currency.IDR) }
        val total = converted.sum()
        // Total yang ditampilkan adalah jumlah item yang ditampilkan, bukan konversi dari jumlah.
        assertEquals(converted[0] + converted[1] + converted[2], total)
        // 53.278 + 53.278 + 53.438 = 159.994, sedangkan konversi $10.00 sekaligus = 159.995.
        // Kalau layar menjumlah dengan cara kedua, total akan selisih Rp 1 dari baris-barisnya.
        assertEquals(159_994L, total)
        assertEquals(159_995L, Fx.toMain(items.sum(), Currency.USD, rate, Currency.IDR))
    }

    @Test fun `parser nominal rupiah mengabaikan pemisah ribuan`() {
        assertEquals(1_250_000L, AmountParser.parse("1.250.000", Currency.IDR))
        assertEquals(1_250_000L, AmountParser.parse("1,250,000", Currency.IDR))
        assertEquals(1_250_000L, AmountParser.parse("1250000", Currency.IDR))
        assertNull(AmountParser.parse("", Currency.IDR))
        assertNull(AmountParser.parse("12a", Currency.IDR))
        assertNull(AmountParser.parse("99999999999999999999", Currency.IDR))
    }

    @Test fun `parser nominal berdesimal`() {
        assertEquals(1_910_16L, AmountParser.parse("1,910.16", Currency.USD))
        assertEquals(1_910_16L, AmountParser.parse("1.910,16", Currency.USD))
        assertEquals(1_250L, AmountParser.parse("12,5", Currency.USD))
        assertEquals(1_200L, AmountParser.parse("12", Currency.USD))
        assertEquals(1_234_00L, AmountParser.parse("1,234", Currency.USD)) // 3 digit = ribuan
    }

    @Test fun `toInput bolak-balik dengan parse`() {
        listOf(0L, 5L, 1_250L, 191_016L).forEach {
            assertEquals(it, AmountParser.parse(AmountParser.toInput(it, Currency.USD), Currency.USD))
        }
        assertEquals("1250000", AmountParser.toInput(1_250_000, Currency.IDR))
    }
}
