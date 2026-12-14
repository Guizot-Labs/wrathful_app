package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** CSV RFC 4180: koma sebagai pemisah, field dikutip bila berisi koma/kutip/baris baru. */
object CsvCodec {
    /** Byte-order mark UTF-8 yang sering ditambahkan Excel di awal file. */
    private const val BOM = 0xFEFF
    internal const val FORMULA_START = "=+@"

    /** Kebalikan pengaman formula saat impor: "'=x" → "=x". */
    fun unescapeFormula(value: String): String =
        if (value.length > 1 && value[0] == '\'' && value[1] in FORMULA_START) value.substring(1) else value

    fun write(rows: List<List<String>>): String = buildString {
        rows.forEach { row ->
            append(row.joinToString(",") { escape(it) })
            append("\r\n")
        }
    }

    private fun escape(value: String): String {
        // Cegah injeksi formula saat dibuka di spreadsheet (=, +, -, @ di awal teks bebas).
        val safe = if (value.isNotEmpty() && value[0] in FORMULA_START) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    /** Parser toleran: BOM, CRLF/LF, field berkutip dengan baris baru di dalamnya. */
    fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = if (text.isNotEmpty() && text[0].code == BOM) 1 else 0
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { field.append('"'); i++ } else inQuotes = false
                } else field.append(c)
            } else when (c) {
                '"' -> inQuotes = true
                ',' -> { row.add(field.toString()); field.clear() }
                '\r' -> {}
                '\n' -> { row.add(field.toString()); field.clear(); rows.add(row); row = mutableListOf() }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString()); rows.add(row) }
        return rows.filterNot { r -> r.all { it.isBlank() } }
    }
}

/** Satu baris transaksi untuk ekspor. Nominal dalam unit terkecil [currency]. */
data class CsvEntry(
    val date: LocalDate,
    val type: EntryType,
    val category: String,
    val amountMinor: Long,
    val currency: Currency,
    val description: String?,
    val paidWith: String?,
)

/** Hasil baris impor yang valid (siap disimpan); kartu dicocokkan lewat nama. */
data class ImportedEntry(
    val date: LocalDate,
    val type: EntryType,
    val category: Category,
    val amountMinor: Long,
    val description: String?,
    val cardName: String?,
)

enum class ImportError { BadDate, BadType, BadAmount, WrongCurrency, ColumnCount }

data class ImportLineError(val line: Int, val error: ImportError)

data class ImportResult(val entries: List<ImportedEntry>, val errors: List<ImportLineError>, val tooMany: Boolean)

/**
 * Format CSV transaksi Wrathful. Kolom tetap dan mesin-ramah: tanggal ISO, nominal dengan titik
 * desimal tanpa pemisah ribuan. Tidak ada data kartu sensitif (memang tidak disimpan app).
 */
object TransactionCsv {
    val HEADER = listOf("date", "type", "category", "amount", "currency", "description", "paid_with")
    const val MAX_ROWS = 5_000

    fun export(entries: List<CsvEntry>): String = CsvCodec.write(
        listOf(HEADER) + entries.map { e ->
            listOf(
                e.date.toString(),
                e.type.key,
                e.category,
                BigDecimal.valueOf(e.amountMinor, e.currency.fractionDigits).toPlainString(),
                e.currency.code,
                e.description.orEmpty(),
                e.paidWith.orEmpty(),
            )
        },
    )

    /**
     * Impor dengan validasi per baris: baris rusak dilewati dan dilaporkan (nomor baris dihitung
     * dari 1, termasuk header), baris lain tetap masuk. Mata uang harus sama dengan [main]
     * karena kurs historis tidak tersedia di file.
     */
    fun import(text: String, main: Currency): ImportResult {
        val rows = CsvCodec.parse(text)
        if (rows.isEmpty()) return ImportResult(emptyList(), emptyList(), tooMany = false)
        val hasHeader = rows.first().firstOrNull()?.trim()?.equals("date", ignoreCase = true) == true
        val data = if (hasHeader) rows.drop(1) else rows
        if (data.size > MAX_ROWS) return ImportResult(emptyList(), emptyList(), tooMany = true)

        val entries = mutableListOf<ImportedEntry>()
        val errors = mutableListOf<ImportLineError>()
        data.forEachIndexed { index, cols ->
            val line = index + 1 + (if (hasHeader) 1 else 0)
            if (cols.size < 4) { errors += ImportLineError(line, ImportError.ColumnCount); return@forEachIndexed }
            val date = try { LocalDate.parse(cols[0].trim()) } catch (_: DateTimeParseException) { null }
            if (date == null) { errors += ImportLineError(line, ImportError.BadDate); return@forEachIndexed }
            val type = EntryType.entries.firstOrNull { it.key.equals(cols[1].trim(), ignoreCase = true) }
            if (type == null) { errors += ImportLineError(line, ImportError.BadType); return@forEachIndexed }
            val currencyCode = cols.getOrNull(4)?.trim().orEmpty()
            if (currencyCode.isNotEmpty() && !currencyCode.equals(main.code, ignoreCase = true)) {
                errors += ImportLineError(line, ImportError.WrongCurrency); return@forEachIndexed
            }
            val amount = parseAmount(cols[3], main)
            if (amount == null || amount <= 0) { errors += ImportLineError(line, ImportError.BadAmount); return@forEachIndexed }
            val catKey = cols[2].trim()
            // Kategori tak dikenal / tidak cocok jenisnya → "lainnya" sesuai jenis (tidak menolak baris).
            val category = Category.entries.firstOrNull { it.key == catKey && it.type == type }
                ?: if (type == EntryType.Income) Category.OtherIncome else Category.OtherExpense
            entries += ImportedEntry(
                date = date,
                type = type,
                category = category,
                amountMinor = amount,
                description = cols.getOrNull(5)?.trim()?.ifEmpty { null }?.let(CsvCodec::unescapeFormula),
                cardName = cols.getOrNull(6)?.trim()?.ifEmpty { null }?.let(CsvCodec::unescapeFormula),
            )
        }
        return ImportResult(entries, errors, tooMany = false)
    }

    /** Nominal mesin: titik desimal, tanpa pemisah ribuan. Desimal lebih dari mata uang → ditolak. */
    private fun parseAmount(raw: String, currency: Currency): Long? = try {
        val value = BigDecimal(raw.trim())
        if (value.scale() > currency.fractionDigits && value.stripTrailingZeros().scale() > currency.fractionDigits) null
        else value.movePointRight(currency.fractionDigits).longValueExact()
    } catch (_: NumberFormatException) {
        null
    } catch (_: ArithmeticException) {
        null
    }
}
