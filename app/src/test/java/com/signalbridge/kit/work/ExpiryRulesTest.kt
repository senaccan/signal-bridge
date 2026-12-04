package com.signalbridge.kit.work

import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpiryRulesTest {

    private val today = LocalDate.of(2026, 12, 10)

    private fun item(name: String, quantity: Int = 1, expiry: LocalDate?) = KitItem(
        name = name,
        category = KitCategory.FOOD,
        quantity = quantity,
        unit = "adet",
        expiryDate = expiry
    )

    @Test
    fun itemExpiringWithinSevenDays_isIncluded() {
        val result = ExpiryRules.expiringSoon(listOf(item("Konserve", expiry = today.plusDays(7))), today)
        assertEquals(1, result.size)
    }

    @Test
    fun itemExpiringToday_isIncluded() {
        val result = ExpiryRules.expiringSoon(listOf(item("Süt", expiry = today)), today)
        assertEquals(1, result.size)
    }

    @Test
    fun itemExpiringInEightDays_isNotIncluded() {
        val result = ExpiryRules.expiringSoon(listOf(item("Bisküvi", expiry = today.plusDays(8))), today)
        assertTrue(result.isEmpty())
    }

    @Test
    fun alreadyExpiredItem_isNotIncluded() {
        val result = ExpiryRules.expiringSoon(listOf(item("Eski", expiry = today.minusDays(1))), today)
        assertTrue(result.isEmpty())
    }

    @Test
    fun itemWithoutExpiryDate_isNotIncluded() {
        val result = ExpiryRules.expiringSoon(listOf(item("Pil", expiry = null)), today)
        assertTrue(result.isEmpty())
    }

    @Test
    fun itemWithZeroQuantity_isNotIncluded() {
        val result = ExpiryRules.expiringSoon(listOf(item("Boş", quantity = 0, expiry = today.plusDays(2))), today)
        assertTrue(result.isEmpty())
    }

    @Test
    fun result_isSortedByNearestExpiryFirst() {
        val result = ExpiryRules.expiringSoon(
            listOf(
                item("Üç gün", expiry = today.plusDays(3)),
                item("Yarın", expiry = today.plusDays(1)),
                item("Altı gün", expiry = today.plusDays(6))
            ),
            today
        )
        assertEquals(listOf("Yarın", "Üç gün", "Altı gün"), result.map { it.name })
    }
}