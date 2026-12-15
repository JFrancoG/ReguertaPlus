package com.reguerta.user.presentation.orders

import com.reguerta.user.domain.products.EcoBasketPriceSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MyOrderSavedPricingTest {
    private val currentSchedule = EcoBasketPriceSchedule(1_300, emptyMap())
    private val weekKey = "2027-W03"

    @Test
    fun `existing ecocesta keeps the historical price after a new amount is published`() {
        val historical = mapOf("subtotal" to "20,00", "quantity" to 2).savedOrderUnitPrice()

        assertEquals(10.0, historical)
        assertTrue(ecoBasketQuoteMatches(10.0, listOf(historical), currentSchedule, weekKey))
        assertFalse(ecoBasketQuoteMatches(13.0, listOf(historical), currentSchedule, weekKey))
        assertTrue(ecoBasketQuoteMatches(13.0, emptyList(), currentSchedule, weekKey))
    }

    @Test
    fun `existing zero prices are preserved explicitly and from the subtotal`() {
        val explicitZero = mapOf("priceAtOrder" to 0).savedOrderUnitPrice()
        val inferredZero = mapOf("subtotal" to 0, "quantity" to 1).savedOrderUnitPrice()

        assertEquals(0.0, explicitZero)
        assertEquals(0.0, inferredZero)
        assertTrue(ecoBasketQuoteMatches(0.0, listOf(explicitZero, inferredZero), currentSchedule, weekKey))
    }

    @Test
    fun `the amount actually paid wins over the projected catalogue price in a migrated line`() {
        val paidPrice = mapOf("priceAtOrder" to 14.0, "subtotal" to 13.0, "quantity" to 1).savedOrderUnitPrice()

        assertEquals(13.0, paidPrice)
        assertTrue(ecoBasketQuoteMatches(13.0, listOf(paidPrice), currentSchedule, weekKey))
        assertFalse(ecoBasketQuoteMatches(14.0, listOf(paidPrice), currentSchedule, weekKey))
        assertNull(mapOf("priceAtOrder" to 14.0, "subtotal" to 13.0, "quantity" to 3).savedOrderUnitPrice())
    }

    @Test
    fun `an effective rate carries through the turn of the year until the next price change`() {
        val schedule = EcoBasketPriceSchedule(1_200, mapOf("2026-W53" to 1_300, "2027-W03" to 1_450))

        assertEquals(12.0, schedule.priceFor("2026-W52"))
        assertEquals(13.0, schedule.priceFor("2027-W01"))
        assertEquals(14.5, schedule.priceFor("2027-W04"))
    }

    @Test
    fun `a legacy checkout needs the same positive catalogue price in exact cents`() {
        assertTrue(ecoBasketQuoteMatches(13.25, emptyList(), null, weekKey, legacyListingPrice = 13.25))
        assertFalse(ecoBasketQuoteMatches(13.25, emptyList(), null, weekKey, legacyListingPrice = 14.0))
        assertFalse(ecoBasketQuoteMatches(13.25, emptyList(), null, weekKey))
        assertFalse(ecoBasketQuoteMatches(0.0, emptyList(), null, weekKey, legacyListingPrice = 0.0))
        assertFalse(ecoBasketQuoteMatches(13.251, emptyList(), null, weekKey, legacyListingPrice = 13.251))
    }

    @Test
    fun `unknown or conflicting historical lines do not fall back to the catalogue price`() {
        val unknown = mapOf("subtotal" to 13, "quantity" to 0).savedOrderUnitPrice()
        val invalid = mapOf("priceAtOrder" to -2).savedOrderUnitPrice()

        assertNull(unknown)
        assertNull(invalid)
        assertFalse(ecoBasketQuoteMatches(13.0, listOf(unknown), currentSchedule, weekKey))
        assertFalse(ecoBasketQuoteMatches(13.0, listOf(13.0, invalid), currentSchedule, weekKey))
        assertFalse(ecoBasketQuoteMatches(13.0, listOf(13.0, 10.0), currentSchedule, weekKey))
    }
}
