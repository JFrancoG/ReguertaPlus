package com.reguerta.user.presentation.orders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MyOrderCartSnapshotTest {
    private val savedSelection = MyOrderCartSnapshot(
        selectedQuantities = mapOf("basket" to 1),
        selectedEcoBasketOptions = mapOf("basket" to EcoBasketOptionPickup),
    )

    @Test
    fun legacyMissingPickupOptionMatchesExplicitPickupInEitherDirection() {
        val savedWithoutExplicitPickup = savedSelection.copy(selectedEcoBasketOptions = emptyMap())

        assertTrue(savedSelection.hasSameSelectionAs(savedWithoutExplicitPickup))
        assertTrue(savedWithoutExplicitPickup.hasSameSelectionAs(savedSelection))
    }

    @Test
    fun differentQuantityIsAnEdit() {
        val edited = savedSelection.copy(selectedQuantities = mapOf("basket" to 2))

        assertFalse(edited.hasSameSelectionAs(savedSelection))
    }

    @Test
    fun optingOutOfPickupIsAnEditEvenWhenSavedPickupWasImplicit() {
        val savedWithoutExplicitPickup = savedSelection.copy(selectedEcoBasketOptions = emptyMap())
        val edited = savedSelection.copy(selectedEcoBasketOptions = mapOf("basket" to EcoBasketOptionNoPickup))

        assertFalse(edited.hasSameSelectionAs(savedSelection))
        assertFalse(edited.hasSameSelectionAs(savedWithoutExplicitPickup))
    }

    @Test
    fun pickupOptionForAnUnselectedProductDoesNotChangeTheOrder() {
        val savedWithUnusedOption = savedSelection.copy(
            selectedEcoBasketOptions = savedSelection.selectedEcoBasketOptions + ("other" to EcoBasketOptionNoPickup),
        )

        assertTrue(savedWithUnusedOption.hasSameSelectionAs(savedSelection))
    }

    @Test
    fun returningToPickupDiffersFromTheSavedOptOut() {
        val savedOptOut = savedSelection.copy(selectedEcoBasketOptions = mapOf("basket" to EcoBasketOptionNoPickup))

        assertFalse(savedSelection.hasSameSelectionAs(savedOptOut))
    }

    @Test
    fun checkoutSnapshotsOnlySupportedChoicesForEcoBaskets() {
        assertEquals("no_pickup", ecoBasketOptionAtCheckout(true, EcoBasketOptionNoPickup))
        assertEquals("pickup", ecoBasketOptionAtCheckout(true, EcoBasketOptionPickup))
        assertNull(ecoBasketOptionAtCheckout(false, EcoBasketOptionNoPickup))
        assertNull(ecoBasketOptionAtCheckout(false, EcoBasketOptionPickup))
        assertNull(ecoBasketOptionAtCheckout(true, "unsupported"))
        assertNull(ecoBasketOptionAtCheckout(true, null))
    }
}
