package com.signalbridge.kit

import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Afet çantası hazırlık puanı ve eksik malzeme analizi (Modül B, özgün özellik).
 *
 * Saf Kotlin: Android, Room veya ağ bağımlılığı yok. Bu yüzden JVM birim testiyle doğrudan sınanabilir.
 *
 * Mantık:
 *  1. Her kategori için hane kişi sayısına göre bir "ihtiyaç" miktarı hesaplanır:
 *     ihtiyaç = kişiBaşı * hanekişiSayısı + sabit
 *  2. Çantadaki "kullanılabilir" miktar bulunur: son kullanma tarihi geçmemiş kalemlerin miktar toplamı.
 *  3. Kategori doluluğu = min(1, kullanılabilir / ihtiyaç).
 *  4. Hazırlık puanı = kategori doluluklarının ortalaması (0–100).
 *  5. Doluluğu %100'ün altındaki kategoriler "eksik malzeme listesi"ne girer.
 *
 * Varsayım: Su "litre" cinsinden girilir. Birimler arası dönüşüm yapılmaz, miktar olduğu gibi sayılır.
 */
object ReadinessCalculator {

    /** Bir kategorinin hedef miktarı. needed = perPerson * hane kişi sayısı + fixed */
    data class Requirement(
        val category: KitCategory,
        val label: String,
        val unit: String,
        val perPerson: Int,
        val fixed: Int
    ) {
        fun neededFor(householdSize: Int): Int = perPerson * householdSize + fixed
    }

    /** Eksik kalan bir kategori. */
    data class MissingItem(
        val category: KitCategory,
        val label: String,
        val unit: String,
        val needed: Int,
        val have: Int
    ) {
        val shortfall: Int get() = (needed - have).coerceAtLeast(0)
    }

    data class Result(
        val score: Int,
        val missing: List<MissingItem>,
        val expiredCount: Int
    )

    /** 3 günlük temel hedefler. OTHER kategorisi puana katılmaz. */
    val requirements: List<Requirement> = listOf(
        Requirement(KitCategory.WATER, "Su", "litre", perPerson = 9, fixed = 0),       // kişi başı günde 3 L x 3 gün
        Requirement(KitCategory.FOOD, "Gıda", "adet", perPerson = 6, fixed = 0),       // kişi başı günde 2 öğün x 3 gün
        Requirement(KitCategory.MEDICINE, "İlaç / ilk yardım", "adet", perPerson = 0, fixed = 2),
        Requirement(KitCategory.BATTERY, "Pil", "adet", perPerson = 0, fixed = 4),
        Requirement(KitCategory.HYGIENE, "Hijyen", "adet", perPerson = 1, fixed = 1)
    )

    const val MIN_HOUSEHOLD = 1
    const val MAX_HOUSEHOLD = 20

    /** Son kullanma tarihi bugünden önceyse true. Tarihi olmayan kalem süresiz sayılır. */
    fun isExpired(item: KitItem, today: LocalDate = LocalDate.now()): Boolean =
        item.expiryDate != null && item.expiryDate.isBefore(today)

    /** SKT'ye kalan gün sayısı; tarih yoksa null, geçmişse negatif. */
    fun daysUntilExpiry(item: KitItem, today: LocalDate = LocalDate.now()): Long? =
        item.expiryDate?.let { ChronoUnit.DAYS.between(today, it) }

    fun calculate(
        items: List<KitItem>,
        householdSize: Int,
        today: LocalDate = LocalDate.now()
    ): Result {
        val size = householdSize.coerceIn(MIN_HOUSEHOLD, MAX_HOUSEHOLD)

        val usableByCategory: Map<KitCategory, Int> = items
            .filter { it.quantity > 0 && !isExpired(it, today) }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.quantity } }

        val missing = mutableListOf<MissingItem>()
        var coverageSum = 0.0

        for (req in requirements) {
            val needed = req.neededFor(size)
            val have = usableByCategory[req.category] ?: 0
            val coverage = if (needed <= 0) 1.0 else minOf(1.0, have.toDouble() / needed)
            coverageSum += coverage
            if (coverage < 1.0) {
                missing += MissingItem(req.category, req.label, req.unit, needed, have)
            }
        }

        val score = Math.round(coverageSum / requirements.size * 100).toInt().coerceIn(0, 100)
        val expiredCount = items.count { isExpired(it, today) }
        return Result(score = score, missing = missing, expiredCount = expiredCount)
    }
}
