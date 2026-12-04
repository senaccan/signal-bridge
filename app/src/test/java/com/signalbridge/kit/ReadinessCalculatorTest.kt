package com.signalbridge.kit

import com.signalbridge.core.contracts.KitCategory
import com.signalbridge.core.contracts.KitItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReadinessCalculatorTest {

    private val today = LocalDate.of(2026, 12, 10)

    private fun item(
        category: KitCategory,
        quantity: Int,
        expiry: LocalDate? = null,
        name: String = category.name
    ) = KitItem(name = name, category = category, quantity = quantity, unit = "adet", expiryDate = expiry)

    /** 1 kişilik hane için tam dolu çanta: su 9, gıda 6, ilaç 2, pil 4, hijyen 2. */
    private fun fullKitForOnePerson() = listOf(
        item(KitCategory.WATER, 9),
        item(KitCategory.FOOD, 6),
        item(KitCategory.MEDICINE, 2),
        item(KitCategory.BATTERY, 4),
        item(KitCategory.HYGIENE, 2)
    )

    @Test
    fun emptyKit_scoresZero_andEverythingIsMissing() {
        val result = ReadinessCalculator.calculate(emptyList(), householdSize = 2, today = today)
        assertEquals(0, result.score)
        assertEquals(ReadinessCalculator.requirements.size, result.missing.size)
    }

    @Test
    fun fullKit_scoresHundred_andNothingIsMissing() {
        val result = ReadinessCalculator.calculate(fullKitForOnePerson(), householdSize = 1, today = today)
        assertEquals(100, result.score)
        assertTrue(result.missing.isEmpty())
    }

    @Test
    fun sameKit_scoresLowerWhenHouseholdGrows() {
        val kit = fullKitForOnePerson()
        val one = ReadinessCalculator.calculate(kit, householdSize = 1, today = today).score
        val four = ReadinessCalculator.calculate(kit, householdSize = 4, today = today).score
        assertEquals(100, one)
        assertTrue(four < one)
    }

    @Test
    fun waterShortfall_isReportedWithCorrectNumbers() {
        // 3 kişi için 27 litre gerekir; 12 litre var.
        val kit = fullKitForOnePerson().filterNot { it.category == KitCategory.WATER } +
            item(KitCategory.WATER, 12)
        val result = ReadinessCalculator.calculate(kit, householdSize = 3, today = today)
        val water = result.missing.first { it.category == KitCategory.WATER }
        assertEquals(27, water.needed)
        assertEquals(12, water.have)
        assertEquals(15, water.shortfall)
    }

    @Test
    fun expiredItems_doNotCount() {
        val kit = listOf(item(KitCategory.WATER, 9, expiry = today.minusDays(1)))
        val result = ReadinessCalculator.calculate(kit, householdSize = 1, today = today)
        assertEquals(0, result.score)
        assertEquals(1, result.expiredCount)
    }

    @Test
    fun itemExpiringToday_isStillUsable() {
        val kit = fullKitForOnePerson().map { it.copy(expiryDate = today) }
        val result = ReadinessCalculator.calculate(kit, householdSize = 1, today = today)
        assertEquals(100, result.score)
    }

    @Test
    fun zeroQuantityItems_doNotCount() {
        val kit = listOf(item(KitCategory.BATTERY, 0))
        val result = ReadinessCalculator.calculate(kit, householdSize = 1, today = today)
        assertEquals(0, result.score)
    }

    @Test
    fun otherCategory_doesNotAffectScore() {
        val result = ReadinessCalculator.calculate(
            listOf(item(KitCategory.OTHER, 50)), householdSize = 1, today = today
        )
        assertEquals(0, result.score)
    }

    @Test
    fun scoreIsCappedAtHundred_whenOverStocked() {
        val kit = listOf(item(KitCategory.WATER, 500))
        val result = ReadinessCalculator.calculate(kit, householdSize = 1, today = today)
        assertTrue(result.score <= 100)
    }

    @Test
    fun householdSize_isClampedToValidRange() {
        val kit = fullKitForOnePerson()
        val zero = ReadinessCalculator.calculate(kit, householdSize = 0, today = today).score
        val one = ReadinessCalculator.calculate(kit, householdSize = 1, today = today).score
        assertEquals(one, zero)
    }

    @Test
    fun daysUntilExpiry_handlesNullPastAndFuture() {
        assertNull(ReadinessCalculator.daysUntilExpiry(item(KitCategory.FOOD, 1), today))
        assertEquals(7L, ReadinessCalculator.daysUntilExpiry(item(KitCategory.FOOD, 1, today.plusDays(7)), today))
        assertEquals(-2L, ReadinessCalculator.daysUntilExpiry(item(KitCategory.FOOD, 1, today.minusDays(2)), today))
        assertFalse(ReadinessCalculator.isExpired(item(KitCategory.FOOD, 1, today), today))
    }
}
