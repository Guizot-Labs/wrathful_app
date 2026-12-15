package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.Category
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.money.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CsvTest {

    @Test fun `codec bolak-balik dengan koma, kutip, dan baris baru`() {
        val rows = listOf(listOf("a,b", "say \"hi\"", "line1\nline2", ""), listOf("x", "y", "z", "w"))
        assertEquals(rows, CsvCodec.parse(CsvCodec.write(rows)))
    }

    @Test fun `parser menerima BOM dan LF saja`() {
        assertEquals(listOf(listOf("date", "type"), listOf("2027-01-02", "expense")), CsvCodec.parse(0xFEFF.toChar() + "date,type\n2027-01-02,expense\n"))
    }

    @Test fun `teks berawalan formula dinetralkan saat ekspor`() {
        val out = CsvCodec.write(listOf(listOf("=HYPERLINK(\"x\")")))
        assertTrue(out.startsWith("\"'="))
        // Impor mengembalikan teks aslinya.
        val csv = TransactionCsv.export(listOf(CsvEntry(LocalDate.of(2027, 1, 2), EntryType.Expense, "food", 1, Currency.IDR, "=1+1", null)))
        assertEquals("=1+1", TransactionCsv.import(csv, Currency.IDR).entries.single().description)
    }

    @Test fun `ekspor lalu impor menghasilkan transaksi yang sama`() {
        val entries = listOf(
            CsvEntry(LocalDate.of(2027, 1, 2), EntryType.Expense, "food", 350_000, Currency.IDR, "Makan, siang", "Bank Nusantara"),
            CsvEntry(LocalDate.of(2027, 1, 25), EntryType.Income, "salary", 15_000_000, Currency.IDR, null, null),
        )
        val csv = TransactionCsv.export(entries)
        assertTrue(csv.startsWith("date,type,category,amount,currency,description,paid_with\r\n2027-01-02,expense,food,350000,IDR,\"Makan, siang\",Bank Nusantara"))
        val result = TransactionCsv.import(csv, Currency.IDR)
        assertEquals(emptyList<ImportLineError>(), result.errors)
        assertEquals(
            listOf(
                ImportedEntry(LocalDate.of(2027, 1, 2), EntryType.Expense, Category.Food.key, 350_000, "Makan, siang", "Bank Nusantara"),
                ImportedEntry(LocalDate.of(2027, 1, 25), EntryType.Income, Category.Salary.key, 15_000_000, null, null),
            ),
            result.entries,
        )
    }

    @Test fun `nominal berdesimal sesuai mata uang`() {
        val csv = "date,type,category,amount,currency\n2027-01-02,expense,food,12.50,USD\n2027-01-02,expense,food,1.005,USD\n"
        val r = TransactionCsv.import(csv, Currency.USD)
        assertEquals(listOf(1_250L), r.entries.map { it.amountMinor })
        assertEquals(listOf(ImportLineError(3, ImportError.BadAmount)), r.errors)
    }

    @Test fun `baris rusak dilaporkan dengan nomor baris, baris lain tetap masuk`() {
        val csv = """
            date,type,category,amount,currency,description,paid_with
            2027-01-02,expense,food,1000,IDR,,
            2027-13-40,expense,food,1000,IDR,,
            2027-01-03,gift,food,1000,IDR,,
            2027-01-04,expense,food,-5,IDR,,
            2027-01-05,expense,food,1000,USD,,
            2027-01-06,expense
            2027-01-07,expense,unknown_cat,2000,,,
        """.trimIndent()
        val r = TransactionCsv.import(csv, Currency.IDR)
        assertEquals(
            listOf(
                ImportLineError(3, ImportError.BadDate),
                ImportLineError(4, ImportError.BadType),
                ImportLineError(5, ImportError.BadAmount),
                ImportLineError(6, ImportError.WrongCurrency),
                ImportLineError(7, ImportError.ColumnCount),
            ),
            r.errors,
        )
        assertEquals(listOf(1_000L, 2_000L), r.entries.map { it.amountMinor })
        assertEquals(Category.OtherExpense.key, r.entries.last().category)
    }

    @Test fun `batas jumlah baris`() {
        val csv = buildString {
            append("date,type,category,amount\n")
            repeat(TransactionCsv.MAX_ROWS + 1) { append("2027-01-02,expense,food,1\n") }
        }
        assertTrue(TransactionCsv.import(csv, Currency.IDR).tooMany)
    }
}
