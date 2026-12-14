package com.rinaldi.wrathful.domain

import kotlin.math.roundToInt

enum class PaceStatus { OnPace, Ahead, Over }

/** Tingkat ring progres kategori: warna berubah hijau → amber → merah. */
enum class RingLevel { Healthy, Warning, Over }

object BudgetMath {

    /** Toleransi sebelum dianggap "lebih cepat dari rencana" (10 poin persentase). */
    private const val PACE_TOLERANCE = 0.10f

    /**
     * Status dibandingkan dengan posisi hari ini dalam siklus, bukan ambang tetap:
     * terpakai 60% di hari ke-20 dari 30 itu sesuai jalur; 60% di hari ke-5 tidak.
     */
    fun pace(budget: Long, spent: Long, elapsedFraction: Float): PaceStatus = when {
        budget <= 0 -> if (spent > 0) PaceStatus.Over else PaceStatus.OnPace
        spent > budget -> PaceStatus.Over
        spent.toFloat() / budget > elapsedFraction + PACE_TOLERANCE -> PaceStatus.Ahead
        else -> PaceStatus.OnPace
    }

    fun ring(budget: Long, spent: Long): RingLevel = when {
        budget <= 0 -> if (spent > 0) RingLevel.Over else RingLevel.Healthy
        spent > budget -> RingLevel.Over
        spent * 100 >= budget * 85 -> RingLevel.Warning
        else -> RingLevel.Healthy
    }

    fun percent(part: Long, whole: Long): Int = if (whole <= 0) 0 else (part * 100.0 / whole).roundToInt()

    /**
     * Rollover: sisa (atau kelebihan) periode sebelumnya dibawa ke periode berikutnya, berantai.
     * [history] urut dari periode TERLAMA ke periode TEPAT SEBELUM periode ini; setiap elemen
     * berisi budget dan belanja kategori itu. Rantai putus di periode yang tidak punya budget
     * rollover (null) — sisa sebelum itu tidak ikut terbawa.
     *
     * Kelebihan belanja ikut terbawa sebagai pengurang (carry negatif), supaya total
     * beberapa bulan tetap jujur.
     */
    fun carry(history: List<PeriodBudget?>): Long {
        var carry = 0L
        for (p in history) {
            carry = if (p == null || !p.rollover) 0L else p.amount + carry - p.spent
        }
        return carry
    }
}

data class PeriodBudget(val amount: Long, val spent: Long, val rollover: Boolean)

object SpendingStats {
    /** Rata-rata harian dari hari yang sudah dilalui dalam periode (minimal 1 hari). */
    fun dailyAverage(total: Long, elapsedDays: Int): Long = if (elapsedDays <= 0) total else total / elapsedDays

    /**
     * Perubahan dibanding periode lalu pada jumlah hari yang sama (adil di tengah bulan).
     * null kalau periode lalu 0 (persentase tidak bermakna).
     */
    fun changePercent(current: Long, previousSameDays: Long): Int? =
        if (previousSameDays <= 0) null else ((current - previousSameDays) * 100.0 / previousSameDays).roundToInt()
}
