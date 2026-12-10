package com.signalbridge.kit.work

import com.signalbridge.core.contracts.KitItem
import com.signalbridge.kit.ReadinessCalculator
import java.time.LocalDate

/**
 * "Son kullanma tarihine 7 gün kala uyar" kuralı (Modül B, cihaz özelliği için karar mantığı).
 *
 * Saf Kotlin: Android'e bağlı değil, bu yüzden birim testiyle sınanabilir.
 * Günlük WorkManager görevi bu kuralı kullanır, bildirimi ayrı bir sınıf gösterir.
 */
object ExpiryRules {

    const val WARNING_DAYS = 7L

    /**
     * SKT'si bugünden itibaren [withinDays] gün içinde dolacak kalemleri döndürür.
     * Bugün dolanlar dahildir; süresi zaten geçmiş, tarihi olmayan veya miktarı 0 olan kalemler dahil değildir.
     * Liste, en yakın SKT başta olacak şekilde sıralanır.
     */
    fun expiringSoon(
        items: List<KitItem>,
        today: LocalDate = LocalDate.now(),
        withinDays: Long = WARNING_DAYS
    ): List<KitItem> =
        items
            .filter { it.quantity > 0 }
            .mapNotNull { item ->
                val days = ReadinessCalculator.daysUntilExpiry(item, today)
                if (days != null && days in 0L..withinDays) item to days else null
            }
            .sortedBy { it.second }
            .map { it.first }
}