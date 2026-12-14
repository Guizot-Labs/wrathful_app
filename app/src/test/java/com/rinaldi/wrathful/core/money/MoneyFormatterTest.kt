package com.rinaldi.wrathful.core.money

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatterTest {

    @Test fun `rupiah memakai titik ribuan tanpa desimal`() {
        assertEquals("Rp 1.234.567.890", MoneyFormatter.format(1_234_567_890, Currency.IDR))
    }

    @Test fun `nol dan angka kecil tidak diberi pemisah`() {
        assertEquals("Rp 0", MoneyFormatter.format(0, Currency.IDR))
        assertEquals("Rp 999", MoneyFormatter.format(999, Currency.IDR))
        assertEquals("Rp 1.000", MoneyFormatter.format(1_000, Currency.IDR))
    }

    @Test fun `negatif memakai tanda minus tipografis`() {
        assertEquals("−Rp 9.980", MoneyFormatter.format(-9_980, Currency.IDR))
    }

    @Test fun `USD disimpan dalam sen`() {
        assertEquals("$1,910.16", MoneyFormatter.format(191_016, Currency.USD, NumberStyle.English))
        assertEquals("$ 0,05", MoneyFormatter.format(5, Currency.USD, NumberStyle.Indonesian))
    }

    @Test fun `tanda selalu untuk transaksi`() {
        assertEquals("+Rp 50.000", MoneyFormatter.format(50_000, Currency.IDR, sign = SignDisplay.Always))
        assertEquals("−Rp 50.000", MoneyFormatter.format(-50_000, Currency.IDR, sign = SignDisplay.Always))
        assertEquals("Rp 0", MoneyFormatter.format(0, Currency.IDR, sign = SignDisplay.Always))
        assertEquals("Rp 50.000", MoneyFormatter.format(-50_000, Currency.IDR, sign = SignDisplay.Never))
    }

    @Test fun `long minimum tidak crash`() {
        MoneyFormatter.format(Long.MIN_VALUE, Currency.IDR)
    }

    @Test fun `pengelompokan tiga digit`() {
        assertEquals("1.000.000", MoneyFormatter.group(1_000_000, '.'))
        assertEquals("12.345", MoneyFormatter.group(12_345, '.'))
        assertEquals("123", MoneyFormatter.group(123, '.'))
    }
}
