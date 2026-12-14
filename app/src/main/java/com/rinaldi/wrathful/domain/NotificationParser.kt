package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Profil app bank/e-wallet yang dikenali. Nama paket adalah tebakan terbaik (belum diverifikasi di
 * perangkat nyata) — pengguna tetap bisa memilih app terpasang apa pun sebagai sumber.
 */
data class BankProfile(val id: String, val label: String, val packages: Set<String>, val wallet: Boolean = false)

object BankProfiles {
    val all = listOf(
        BankProfile("bca", "BCA", setOf("com.bca", "com.bca.mybca.omni.android")),
        BankProfile("mandiri", "Livin' by Mandiri", setOf("id.bmri.livin")),
        BankProfile("bri", "BRImo", setOf("id.co.bri.brimo")),
        BankProfile("bni", "BNI / wondr", setOf("id.bni.wondr", "src.com.bni")),
        BankProfile("gopay", "GoPay", setOf("com.gojek.gopay", "com.gojek.app"), wallet = true),
        BankProfile("ovo", "OVO", setOf("ovo.id"), wallet = true),
        BankProfile("dana", "DANA", setOf("id.dana"), wallet = true),
        BankProfile("shopeepay", "ShopeePay", setOf("com.shopee.id"), wallet = true),
    )

    fun forPackage(packageName: String): BankProfile? = all.firstOrNull { packageName in it.packages }
}

enum class IgnoreReason { Otp, Failed, Promo, NoAmount, BalanceOnly }

sealed interface ParseResult {
    data class Ignored(val reason: IgnoreReason) : ParseResult

    data class Parsed(
        /** Unit terkecil [currency]. */
        val amount: Long,
        val currency: Currency,
        val type: EntryType,
        val merchant: String?,
        val cardLast4: String?,
        /** Bacaan kurang yakin: perlu dicek manual sebelum disimpan. */
        val needsCheck: Boolean,
    ) : ParseResult
}

/**
 * Membaca notifikasi transaksi bank/e-wallet Indonesia dengan pola umum. Murni (tanpa Android) supaya
 * bisa diuji dengan contoh teks. Hasilnya tidak pernah disimpan langsung sebagai transaksi —
 * selalu lewat kotak konfirmasi.
 */
object NotificationParser {

    private val AMOUNT = Regex("""(?i)(?:rp\.?|idr)\s?(\d[\d.,]*\d|\d)""")
    private val CARD = Regex("""(?i)(?:[*x•]{2,}\s?|ending(?:\s+in)?\s+|akhiran\s+|no\.?\s*kartu\s+\S*?)(\d{4})\b""")

    private val OTP = listOf("otp", "kode verifikasi", "verification code", "kode rahasia", "one time password", "jangan berikan", "kode aktivasi")
    private val FAILED = listOf("gagal", "ditolak", "dibatalkan", "tidak berhasil", "failed", "declined", "saldo tidak cukup", "insufficient")
    private val PROMO = listOf("promo", "voucher", "diskon", "dapatkan", "hemat hingga", "cashback hingga", "s.d.", "s/d", "berlaku hingga", "khusus untuk kamu", "jangan lewatkan")
    private val TRANSACTION = listOf("berhasil", "transaksi", "pembayaran", "transfer", "debit", "didebet", "masuk", "diterima", "pembelian", "purchase", "payment")
    private val BALANCE_LABELS = listOf("saldo", "balance", "sisa limit", "limit tersedia", "available")
    private val AMOUNT_LABELS = listOf("sebesar", "senilai", "sejumlah", "nominal", "jumlah", "total", "amount", "transaksi", "pembayaran", "transfer")

    // Bobot: kata kuat = 2, kata lemah = 1. Seri → pengeluaran + perlu dicek.
    private val INCOME_STRONG = listOf("dana masuk", "uang masuk", "transfer masuk", "diterima", "menerima", "received", "credited", "refund", "pengembalian dana", "cashback", "kredit ke rekening")
    private val INCOME_WEAK = listOf("masuk", "dari ")
    private val EXPENSE_STRONG = listOf("pembayaran", "pembelian", "belanja", "didebet", "debit", "transfer ke", "tarik tunai", "purchase", "payment", "qris", "bayar", "membayar", "spent")
    private val EXPENSE_WEAK = listOf("transaksi", " ke ", "kirim")
    /** Isi ulang saldo e-wallet: bisa uang masuk (dompet) atau keluar (bank) — selalu dicek. */
    private val AMBIGUOUS = listOf("top up", "topup", "isi saldo")

    private const val STOP = """pada|tgl|tanggal|sebesar|senilai|sejumlah|on|dengan|via|menggunakan|pakai|using|with|card|kartu|telah|berhasil|rp\.?|idr|sukses|jam|pukul"""
    private val MERCHANT_EXPENSE = Regex("""(?i)(?:\bdi|\bat|merchant\s*:?|\bke|\bkepada|\bto)\s+([A-Za-z0-9][A-Za-z0-9&'.\-* ]{1,40}?)(?=\s+(?:$STOP)\b|\s*[.,;:\n(]|\s*$)""")
    private val MERCHANT_INCOME = Regex("""(?i)(?:\bdari|\bfrom)\s+([A-Za-z0-9][A-Za-z0-9&'.\-* ]{1,40}?)(?=\s+(?:$STOP|ke)\b|\s*[.,;:\n(]|\s*$)""")
    /** Kata yang tertangkap sebagai "merchant" padahal bukan. */
    private val NOT_MERCHANT = setOf("anda", "kamu", "rekening", "rekening anda", "kartu", "kartu anda", "kartu kredit", "akun", "saldo", "you", "your account", "your card")

    fun parse(title: String?, text: String?, currency: Currency = Currency.IDR): ParseResult {
        val full = listOfNotNull(title, text).joinToString("\n").trim()
        val lower = full.lowercase()
        if (OTP.any { it in lower }) return ParseResult.Ignored(IgnoreReason.Otp)
        if (FAILED.any { it in lower }) return ParseResult.Ignored(IgnoreReason.Failed)
        if (PROMO.any { it in lower } && TRANSACTION.none { it in lower }) return ParseResult.Ignored(IgnoreReason.Promo)

        val candidates = AMOUNT.findAll(full).toList()
        if (candidates.isEmpty()) return ParseResult.Ignored(IgnoreReason.NoAmount)
        val nonBalance = candidates.filter { m -> !isBalance(lower, m.range.first) }
        if (nonBalance.isEmpty()) return ParseResult.Ignored(IgnoreReason.BalanceOnly)
        val labelled = nonBalance.filter { m -> hasAmountLabel(lower, m.range.first) }
        val chosen = (labelled.firstOrNull() ?: nonBalance.first())
        val amount = parseAmount(chosen.groupValues[1], currency) ?: return ParseResult.Ignored(IgnoreReason.NoAmount)
        if (amount <= 0) return ParseResult.Ignored(IgnoreReason.NoAmount)
        val distinctAmounts = nonBalance.mapNotNull { parseAmount(it.groupValues[1], currency) }.distinct()
        val ambiguousAmount = labelled.isEmpty() && distinctAmounts.size > 1

        val income = score(lower, INCOME_STRONG, INCOME_WEAK)
        val expense = score(lower, EXPENSE_STRONG, EXPENSE_WEAK)
        val type = if (income > expense) EntryType.Income else EntryType.Expense
        val typeUncertain = income == expense || AMBIGUOUS.any { it in lower }

        val merchant = merchantOf(full, type)
        val card = CARD.find(full)?.groupValues?.get(1)
        return ParseResult.Parsed(
            amount = amount,
            currency = currency,
            type = type,
            merchant = merchant,
            cardLast4 = card,
            needsCheck = typeUncertain || merchant == null || ambiguousAmount,
        )
    }

    /**
     * "1.250.000", "1,250,000.00", "50.000,00", "12.500,5": pemisah terakhir yang diikuti tepat 1–2 digit
     * dianggap desimal, sisanya pemisah ribuan. Dibulatkan ke unit terkecil [currency].
     */
    fun parseAmount(raw: String, currency: Currency): Long? {
        val s = raw.trim().trimEnd('.', ',')
        if (s.isEmpty()) return null
        val last = s.indexOfLast { it == '.' || it == ',' }
        val tail = if (last >= 0) s.substring(last + 1) else ""
        val (major, fraction) = if (last >= 0 && tail.length in 1..2 && s.count { it == s[last] } == 1) {
            s.substring(0, last).filter(Char::isDigit) to tail
        } else {
            s.filter(Char::isDigit) to ""
        }
        if (major.isEmpty() || major.length > 15) return null
        val value = BigDecimal(if (fraction.isEmpty()) major else "$major.$fraction")
        return value.movePointRight(currency.fractionDigits).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }

    /** Kunci merchant untuk mengingat kategori: huruf kecil, hanya huruf/angka, spasi tunggal. */
    fun merchantKey(merchant: String): String =
        merchant.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    /** Kata yang menandai nominal transaksi (bukan saldo) bila muncul lebih dekat ke angka daripada "saldo". */
    private val NOT_BALANCE_HINTS = AMOUNT_LABELS + listOf("masuk", "bayar", "top up", "isi saldo", "diterima")

    /**
     * Angka ini saldo kalau label saldo adalah label TERDEKAT sebelum angka (jendela 40 karakter).
     * "Saldo rekening Anda per hari ini Rp …" = saldo; "Isi saldo Rp …" = transaksi.
     */
    private fun isBalance(lower: String, index: Int): Boolean {
        val window = lower.substring((index - 40).coerceAtLeast(0), index)
        // Dibandingkan posisi AKHIR label, supaya "saldo" di dalam "isi saldo" kalah dari "isi saldo".
        fun end(labels: List<String>) = labels.maxOf { l -> window.lastIndexOf(l).let { if (it < 0) -1 else it + l.length } }
        val balanceEnd = end(BALANCE_LABELS)
        return balanceEnd >= 0 && balanceEnd > end(NOT_BALANCE_HINTS)
    }

    private fun hasAmountLabel(lower: String, index: Int): Boolean {
        val window = lower.substring((index - 24).coerceAtLeast(0), index)
        return AMOUNT_LABELS.any { it in window }
    }

    private fun score(lower: String, strong: List<String>, weak: List<String>): Int =
        strong.count { it in lower } * 2 + weak.count { it in lower }

    private fun merchantOf(full: String, type: EntryType): String? {
        val pattern = if (type == EntryType.Income) MERCHANT_INCOME else MERCHANT_EXPENSE
        return pattern.findAll(full)
            .map { it.groupValues[1].trim().trimEnd('.', '-', '*').replace(Regex("\\s+"), " ") }
            .firstOrNull { m ->
                m.length >= 2 && m.lowercase() !in NOT_MERCHANT && m.any(Char::isLetter) &&
                    !m.lowercase().startsWith("rekening") && !m.lowercase().startsWith("kartu")
            }
    }
}
