package com.rinaldi.wrathful.core.money

/**
 * Mata uang yang didukung. Nominal selalu disimpan sebagai `Long` dalam unit terkecil
 * ([fractionDigits]): IDR dalam rupiah penuh, USD dalam sen. Tidak ada Double di kolom uang.
 */
enum class Currency(val code: String, val symbol: String, val fractionDigits: Int) {
    IDR("IDR", "Rp", 0),
    USD("USD", "$", 2),
    SGD("SGD", "S$", 2),
    MYR("MYR", "RM", 2),
    EUR("EUR", "€", 2),
    GBP("GBP", "£", 2),
    JPY("JPY", "¥", 0),
    AUD("AUD", "A$", 2),
    CNY("CNY", "CN¥", 2),
    HKD("HKD", "HK$", 2);

    /** 10^fractionDigits — faktor dari unit utama ke unit terkecil. */
    val minorFactor: Long
        get() {
            var f = 1L
            repeat(fractionDigits) { f *= 10 }
            return f
        }

    companion object {
        val Default = IDR
        fun fromCode(code: String?): Currency = entries.firstOrNull { it.code == code } ?: Default
    }
}
