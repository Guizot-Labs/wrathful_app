package com.rinaldi.wrathful.domain

import com.rinaldi.wrathful.core.model.CardTxnType
import com.rinaldi.wrathful.core.model.CardType

data class CardLine(val id: String, val type: CardType, val totalLimit: Long, val groupId: String?)
data class LimitGroup(val id: String, val totalLimit: Long)
data class CardTxn(val cardId: String, val type: CardTxnType, val amount: Long)

data class CardBalance(
    val cardId: String,
    val totalLimit: Long,
    /** Bisa negatif kalau pembayaran melebihi pemakaian (saldo lebih). */
    val used: Long,
    /** Sisa limit kartu itu sendiri: totalLimit − used. */
    val ownRemaining: Long,
    /** Sisa limit grup bersama, null kalau kartu tidak ikut grup. */
    val groupRemaining: Long?,
) {
    /** Yang benar-benar masih bisa dipakai: dibatasi oleh limit kartu DAN limit grup. */
    val available: Long get() = if (groupRemaining == null) ownRemaining else minOf(ownRemaining, groupRemaining)
    val usedFraction: Float get() = if (totalLimit <= 0) 0f else (used.toFloat() / totalLimit).coerceIn(0f, 1f)
}

/**
 * Aturan bisnis #2 & #7 (spec §8): pemakaian = pembelian + biaya + bunga − pembayaran − refund;
 * sisa limit grup = limit grup − pemakaian SEMUA kartu anggota, bukan per kartu.
 */
object CardMath {

    fun usedByCard(txns: Iterable<CardTxn>): Map<String, Long> {
        val out = HashMap<String, Long>()
        for (t in txns) out[t.cardId] = (out[t.cardId] ?: 0L) + t.type.usageSign * t.amount
        return out
    }

    fun balances(cards: List<CardLine>, groups: List<LimitGroup>, txns: Iterable<CardTxn>): Map<String, CardBalance> {
        val used = usedByCard(txns)
        val limitCards = cards.filter { it.type.hasLimit }
        val groupById = groups.associateBy { it.id }
        val groupUsed = limitCards
            .filter { it.groupId != null && it.groupId in groupById }
            .groupBy { it.groupId!! }
            .mapValues { (_, members) -> members.sumOf { used[it.id] ?: 0L } }

        return limitCards.associate { card ->
            val u = used[card.id] ?: 0L
            val group = card.groupId?.let(groupById::get)
            card.id to CardBalance(
                cardId = card.id,
                totalLimit = card.totalLimit,
                used = u,
                ownRemaining = card.totalLimit - u,
                groupRemaining = group?.let { it.totalLimit - (groupUsed[it.id] ?: 0L) },
            )
        }
    }

    /**
     * Total limit yang masih tersedia di semua kartu, tanpa menghitung ganda grup:
     * kartu mandiri dijumlah biasa; satu grup dihitung sekali, dibatasi jumlah sisa anggotanya.
     */
    fun totalAvailable(cards: List<CardLine>, balances: Map<String, CardBalance>): Long {
        var total = 0L
        val byGroup = HashMap<String, MutableList<CardBalance>>()
        for (card in cards) {
            val b = balances[card.id] ?: continue
            if (b.groupRemaining == null) total += b.ownRemaining
            else byGroup.getOrPut(card.groupId!!) { mutableListOf() }.add(b)
        }
        for (members in byGroup.values) {
            total += minOf(members.first().groupRemaining!!, members.sumOf { it.ownRemaining })
        }
        return total
    }

    fun totalUsed(balances: Map<String, CardBalance>): Long = balances.values.sumOf { it.used }
}
