package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contoh SINTETIS yang meniru format umum notifikasi bank/e-wallet Indonesia — bukan teks asli bank.
 * Kalau contoh asli tersedia, tambahkan di sini sebagai kasus uji.
 */
class NotificationParserTest {

    private fun parsed(title: String?, text: String): ParseResult.Parsed {
        val r = NotificationParser.parse(title, text)
        assertTrue("diharapkan terbaca, ternyata $r", r is ParseResult.Parsed)
        return r as ParseResult.Parsed
    }

    private fun ignored(text: String): IgnoreReason {
        val r = NotificationParser.parse(null, text)
        assertTrue("diharapkan diabaikan, ternyata $r", r is ParseResult.Ignored)
        return (r as ParseResult.Ignored).reason
    }

    // ---- Nominal ----

    @Test fun `format nominal rupiah`() {
        assertEquals(1_250_000L, NotificationParser.parseAmount("1.250.000", Currency.IDR))
        assertEquals(1_250_000L, NotificationParser.parseAmount("1,250,000.00", Currency.IDR))
        assertEquals(50_000L, NotificationParser.parseAmount("50.000,00", Currency.IDR))
        assertEquals(12_500L, NotificationParser.parseAmount("12.500", Currency.IDR))
        assertEquals(1_250L, NotificationParser.parseAmount("1,250", Currency.IDR))
        assertEquals(15L, NotificationParser.parseAmount("15", Currency.IDR))
        // Desimal dibulatkan ke rupiah penuh; mata uang bersen menyimpan sen.
        assertEquals(12_501L, NotificationParser.parseAmount("12.500,50", Currency.IDR))
        assertEquals(1_250_050L, NotificationParser.parseAmount("12,500.50", Currency.USD))
    }

    @Test fun `kartu kredit dengan merchant dan 4 digit`() {
        val p = parsed("Transaksi Kartu Kredit", "Transaksi kartu kredit ****1234 sebesar Rp 125.000 di KOPI KENANGAN pada 12/01 berhasil.")
        assertEquals(125_000L, p.amount)
        assertEquals(EntryType.Expense, p.type)
        assertEquals("KOPI KENANGAN", p.merchant)
        assertEquals("1234", p.cardLast4)
        assertFalse(p.needsCheck)
    }

    @Test fun `variasi penanda kartu`() {
        assertEquals("9876", parsed(null, "Pembayaran Rp50.000 di Indomaret dengan kartu xx9876").cardLast4)
        assertEquals("4455", parsed(null, "Purchase IDR 75,000.00 at GRAB FOOD card ending in 4455").cardLast4)
        assertEquals("1122", parsed(null, "Transaksi debit Rp 20.000 di ALFAMART kartu akhiran 1122").cardLast4)
    }

    @Test fun `dana masuk dibaca sebagai pemasukan dan saldo diabaikan`() {
        val p = parsed("Dana Masuk", "Dana masuk Rp2.500.000,00 dari BUDI SANTOSO ke rekening Anda. Saldo Rp10.250.000")
        assertEquals(2_500_000L, p.amount)
        assertEquals(EntryType.Income, p.type)
        assertEquals("BUDI SANTOSO", p.merchant)
    }

    @Test fun `nominal berlabel dipilih daripada angka lain`() {
        val p = parsed(null, "Biaya admin Rp 2.500. Pembayaran sebesar Rp 300.000 ke PLN PREPAID berhasil")
        assertEquals(300_000L, p.amount)
        assertEquals("PLN PREPAID", p.merchant)
    }

    @Test fun `transfer keluar`() {
        val p = parsed("Transfer Berhasil", "Transfer ke ANI LESTARI sebesar Rp 1.000.000 berhasil.")
        assertEquals(EntryType.Expense, p.type)
        assertEquals("ANI LESTARI", p.merchant)
        assertEquals(1_000_000L, p.amount)
    }

    @Test fun `pembayaran QRIS e-wallet`() {
        val p = parsed("Pembayaran berhasil", "Kamu bayar Rp35.000 ke Warung Sate Pak Kumis pakai QRIS")
        assertEquals(EntryType.Expense, p.type)
        assertEquals(35_000L, p.amount)
        assertEquals("Warung Sate Pak Kumis", p.merchant)
    }

    @Test fun `isi saldo bukan info saldo`() {
        val p = parsed(null, "Isi saldo Rp 100.000 ke DANA berhasil")
        assertEquals(100_000L, p.amount)
        assertTrue(p.needsCheck)
    }

    @Test fun `refund dan cashback adalah pemasukan`() {
        assertEquals(EntryType.Income, parsed(null, "Refund Rp 89.000 dari TOKOPAKAIAN telah diterima").type)
        assertEquals(EntryType.Income, parsed(null, "Cashback Rp5.000 diterima dari transaksi kemarin").type)
    }

    @Test fun `top up selalu perlu dicek`() {
        assertTrue(parsed(null, "Top up Rp100.000 berhasil ke saldo kamu").needsCheck)
    }

    @Test fun `tanpa merchant perlu dicek`() {
        val p = parsed(null, "Transaksi debit Rp 45.000 berhasil")
        assertNull(p.merchant)
        assertTrue(p.needsCheck)
    }

    @Test fun `kata rekening dan kartu bukan merchant`() {
        val p = parsed(null, "Transfer Rp 200.000 ke rekening Anda berhasil")
        assertNull(p.merchant)
    }

    // ---- Diabaikan ----

    @Test fun `OTP diabaikan walau ada nominal`() {
        assertEquals(IgnoreReason.Otp, ignored("Kode OTP 123456 untuk transaksi Rp 500.000. JANGAN BERIKAN kepada siapa pun."))
        assertEquals(IgnoreReason.Otp, ignored("Your verification code is 998877"))
    }

    @Test fun `transaksi gagal diabaikan`() {
        assertEquals(IgnoreReason.Failed, ignored("Transaksi Rp 75.000 di SHOPEE gagal karena saldo tidak cukup"))
        assertEquals(IgnoreReason.Failed, ignored("Transaksi kartu ****1234 Rp 1.000.000 ditolak"))
    }

    @Test fun `promo diabaikan`() {
        assertEquals(IgnoreReason.Promo, ignored("Promo spesial! Dapatkan diskon hingga Rp50.000 untuk pengguna baru"))
    }

    @Test fun `tanpa nominal atau hanya saldo diabaikan`() {
        assertEquals(IgnoreReason.NoAmount, ignored("Login baru terdeteksi di perangkat Anda"))
        assertEquals(IgnoreReason.BalanceOnly, ignored("Saldo rekening Anda per hari ini Rp 4.250.000"))
    }

    @Test fun `kunci merchant dinormalisasi`() {
        assertEquals("kopi kenangan", NotificationParser.merchantKey("KOPI  KENANGAN."))
        assertEquals("grab food", NotificationParser.merchantKey("GRAB*FOOD"))
    }

    @Test fun `profil bank dikenali dari nama paket`() {
        assertEquals("bca", BankProfiles.forPackage("com.bca")?.id)
        assertEquals("ovo", BankProfiles.forPackage("ovo.id")?.id)
        assertNull(BankProfiles.forPackage("com.example.game"))
    }
}
