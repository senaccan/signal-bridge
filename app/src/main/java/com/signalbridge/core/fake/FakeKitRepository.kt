package com.signalbridge.core.fake

import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import com.signalbridge.core.contracts.KitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * Bellekte tutulan sahte afet çantası.
 * Hazırlık puanı burada basit tutuldu: süresi geçmemiş ve miktarı > 0 olan kalemlerin yüzdesi.
 * Gerçek formülü (hane kişi sayısına göre) B yazacak.
 */
class FakeKitRepository : KitRepository {

    private var nextId = 4L

    private val items = MutableStateFlow(
        listOf(
            KitItem(1, "Su", KitCategory.WATER, 6, "litre", LocalDate.now().plusMonths(8)),
            KitItem(2, "Konserve", KitCategory.FOOD, 4, "kutu", LocalDate.now().plusDays(5)),
            KitItem(3, "Pil (AA)", KitCategory.BATTERY, 0, "adet", null)
        )
    )

    override fun getAll(): Flow<List<KitItem>> = items.asStateFlow()

    override suspend fun upsert(item: KitItem) {
        items.update { current ->
            if (item.id == 0L) {
                current + item.copy(id = nextId++)
            } else {
                current.map { if (it.id == item.id) item else it }
            }
        }
    }

    override suspend fun delete(item: KitItem) {
        items.update { current -> current.filterNot { it.id == item.id } }
    }

    override fun readinessScore(): Flow<Int> = items.map { list ->
        if (list.isEmpty()) return@map 0
        val today = LocalDate.now()
        val usable = list.count { it.quantity > 0 && (it.expiryDate == null || it.expiryDate >= today) }
        usable * 100 / list.size
    }
}
