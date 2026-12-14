package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.CardTxnType.Fee
import com.rinaldi.wrathful.core.model.CardTxnType.Interest
import com.rinaldi.wrathful.core.model.CardTxnType.Payment
import com.rinaldi.wrathful.core.model.CardTxnType.Purchase
import com.rinaldi.wrathful.core.model.CardTxnType.Refund
import com.rinaldi.wrathful.core.model.CardType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class CardMathTest {

    @Test fun `pemakaian menghitung pembayaran dan refund sebagai pengurang`() {
        val used = CardMath.usedByCard(
            listOf(
                CardTxn("a", Purchase, 1_000_000),
                CardTxn("a", Fee, 50_000),
                CardTxn("a", Interest, 20_000),
                CardTxn("a", Payment, 600_000),
                CardTxn("a", Refund, 70_000),
            ),
        )
        assertEquals(400_000L, used["a"])
    }

    @Test fun `sisa limit grup = total grup dikurangi pemakaian semua anggota`() {
        val cards = listOf(
            CardLine("a", CardType.Credit, 30_000_000, "g"),
            CardLine("b", CardType.Credit, 20_000_000, "g"),
            CardLine("c", CardType.Credit, 10_000_000, null),
        )
        val groups = listOf(LimitGroup("g", 35_000_000))
        val txns = listOf(
            CardTxn("a", Purchase, 10_000_000),
            CardTxn("b", Purchase, 15_000_000),
            CardTxn("c", Purchase, 1_000_000),
        )
        val b = CardMath.balances(cards, groups, txns)

        assertEquals(10_000_000L, b["a"]!!.groupRemaining)
        assertEquals(10_000_000L, b["b"]!!.groupRemaining)
        // Kartu a sendiri masih punya 20 jt, tapi grup tinggal 10 jt → yang tersedia 10 jt.
        assertEquals(20_000_000L, b["a"]!!.ownRemaining)
        assertEquals(10_000_000L, b["a"]!!.available)
        // Kartu b sisa sendiri 5 jt < sisa grup 10 jt → 5 jt.
        assertEquals(5_000_000L, b["b"]!!.available)
        assertNull(b["c"]!!.groupRemaining)
        assertEquals(9_000_000L, b["c"]!!.available)

        // Grup dihitung sekali: min(10 jt, 20+5 jt) + kartu c 9 jt.
        assertEquals(19_000_000L, CardMath.totalAvailable(cards, b))
    }

    @Test fun `kartu debit tidak ikut perhitungan limit`() {
        val cards = listOf(CardLine("d", CardType.Debit, 0, null))
        val b = CardMath.balances(cards, emptyList(), listOf(CardTxn("d", Purchase, 5_000)))
        assertFalse(b.containsKey("d"))
        assertEquals(0L, CardMath.totalAvailable(cards, b))
    }

    @Test fun `bayar lebih membuat pemakaian negatif dan sisa melebihi limit`() {
        val cards = listOf(CardLine("a", CardType.Credit, 1_000_000, null))
        val b = CardMath.balances(cards, emptyList(), listOf(CardTxn("a", Payment, 200_000)))
        assertEquals(-200_000L, b["a"]!!.used)
        assertEquals(1_200_000L, b["a"]!!.available)
        assertEquals(0f, b["a"]!!.usedFraction)
    }

    @Test fun `net worth konsisten setelah tambah dan hapus`() {
        val base = NetWorth.compute(assets = 10_000_000, cardUsed = 1_500_000, receivables = 500_000, borrowings = 200_000)
        assertEquals(8_800_000L, base) // sama dengan uji v_net_worth di backend/README.md
        val afterAssetDeleted = NetWorth.compute(assets = 10_000_000 - 1_200_000, cardUsed = 1_500_000, receivables = 500_000, borrowings = 200_000)
        assertEquals(base - 1_200_000, afterAssetDeleted)
        val afterPayment = NetWorth.compute(assets = 10_000_000, cardUsed = 1_000_000, receivables = 500_000, borrowings = 200_000)
        assertEquals(base + 500_000, afterPayment)
    }
}
