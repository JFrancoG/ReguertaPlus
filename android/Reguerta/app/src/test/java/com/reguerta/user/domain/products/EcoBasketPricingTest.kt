package com.reguerta.user.domain.products

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EcoBasketPricingTest {
    @Test
    fun `a price applies from its effective week until the next scheduled change`() {
        val schedule = EcoBasketPriceSchedule(
            baselinePriceCents = 1_200,
            changes = mapOf("2027-W20" to 1_450L, "2027-W02" to 1_325L),
        )

        assertEquals(12.00, schedule.priceFor("2026-W53"))
        assertEquals(12.00, schedule.priceFor("2027-W01"))
        assertEquals(13.25, schedule.priceFor("2027-W02"))
        assertEquals(13.25, schedule.priceFor("2027-W19"))
        assertEquals(14.50, schedule.priceFor("2027-W20"))
    }

    @Test
    fun `the first future rate is unavailable for earlier weeks without a legacy amount`() {
        val schedule = EcoBasketPriceSchedule(null, mapOf("2027-W02" to 1_325L))

        assertNull(schedule.priceFor("2027-W01"))
        assertEquals(13.25, schedule.priceFor("2027-W02"))
    }

    @Test
    fun `admin input is parsed as exact positive cents`() {
        assertEquals(1_325L, "13,25".toEcoBasketPriceCents())
        assertEquals(1_320L, "13.2".toEcoBasketPriceCents())
        assertNull("13,255".toEcoBasketPriceCents())
        assertNull("0".toEcoBasketPriceCents())
        assertNull("1000000".toEcoBasketPriceCents())
    }
}
