package com.reguerta.user.data.orders

import com.reguerta.user.domain.orders.ReceivedOrderLineRecord
import com.reguerta.user.domain.orders.ReceivedOrderProducerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderLinePickupOptionTest {
    @Test
    fun storedOptOutAppliesToCurrentAndMigratedOrders() {
        assertTrue(mapOf("ecoBasketOptionAtOrder" to "no_pickup").skipsEcoBasketPickupAtOrder())
        assertTrue(mapOf("ecoBasketOption" to "no_pickup").skipsEcoBasketPickupAtOrder())
    }

    @Test
    fun currentChoiceTakesPrecedenceOverMigratedChoiceEvenWhenNull() {
        val migratedOptOut = mapOf("ecoBasketOption" to "no_pickup")

        assertFalse((migratedOptOut + ("ecoBasketOptionAtOrder" to "pickup")).skipsEcoBasketPickupAtOrder())
        assertFalse((migratedOptOut + ("ecoBasketOptionAtOrder" to null)).skipsEcoBasketPickupAtOrder())
        assertFalse((migratedOptOut + ("ecoBasketOptionAtOrder" to "unsupported")).skipsEcoBasketPickupAtOrder())
        assertTrue(
            mapOf("ecoBasketOption" to "pickup", "ecoBasketOptionAtOrder" to "no_pickup").skipsEcoBasketPickupAtOrder(),
        )
    }

    @Test
    fun noChoiceOrOrdinaryPickupDoesNotProduceAnOptOut() {
        assertFalse(emptyMap<String, Any?>().skipsEcoBasketPickupAtOrder())
        assertFalse(mapOf("ecoBasketOptionAtOrder" to "pickup").skipsEcoBasketPickupAtOrder())
        assertFalse(mapOf("ecoBasketOption" to "pickup").skipsEcoBasketPickupAtOrder())
    }

    @Test
    fun receivedOrdersCountOnlyCollectionsForPreparationAndKeepBothPaidLines() {
        val luis = receivedEcoBasket("Luis", mapOf("ecoBasketOptionAtOrder" to "pickup"))
        val marta = receivedEcoBasket("Marta", mapOf("ecoBasketOptionAtOrder" to "no_pickup"))
        val snapshot = buildReceivedOrdersSnapshot(
            lines = listOf(luis, marta),
            statusesByOrderId = mapOf(
                luis.orderId to ReceivedOrderProducerStatus.READ,
                marta.orderId to ReceivedOrderProducerStatus.PREPARED,
            ),
        )

        assertEquals(2.0, snapshot.byProductRows.single().totalQuantity, 0.0)
        val preparationRow = snapshot.preparationProductRows.single()
        assertEquals(1.0, preparationRow.totalQuantity, 0.0)
        assertEquals("Ecocesta", preparationRow.quantityUnitLabel())
        assertEquals(26.0, snapshot.generalTotal, 0.0)
        val (luisGroup, martaGroup) = snapshot.byMemberGroups
        assertFalse(luisGroup.lines.single().skipsEcoBasketPickup)
        assertTrue(martaGroup.lines.single().skipsEcoBasketPickup)
        assertEquals(1.0, martaGroup.lines.single().quantity, 0.0)
        assertEquals(13.0, martaGroup.lines.single().subtotal, 0.0)
        assertEquals(13.0, luisGroup.total, 0.0)
        assertEquals(13.0, martaGroup.total, 0.0)
        assertEquals(ReceivedOrderProducerStatus.PREPARED, martaGroup.producerStatus)
    }

    @Test
    fun receivedOrdersKeepPaidLegacyOptOutEvenWhenNothingNeedsPreparation() {
        val marta = receivedEcoBasket("Marta", mapOf("ecoBasketOption" to "no_pickup"))
        val snapshot = buildReceivedOrdersSnapshot(listOf(marta), emptyMap())

        assertTrue(snapshot.preparationProductRows.isEmpty())
        assertEquals(1.0, snapshot.byProductRows.single().totalQuantity, 0.0)
        assertTrue(snapshot.byMemberGroups.single().lines.single().skipsEcoBasketPickup)
        assertEquals(13.0, snapshot.generalTotal, 0.0)
    }

    @Test
    fun receivedOrdersRespectCurrentChoicePrecedenceAndKeepOrdinaryProducts() {
        val migratedOptOut = mapOf("ecoBasketOption" to "no_pickup")
        val luis = receivedEcoBasket("Luis", migratedOptOut + ("ecoBasketOptionAtOrder" to "pickup"))
        val marta = receivedEcoBasket("Marta", migratedOptOut + ("ecoBasketOptionAtOrder" to null))
        val otherProduct = requireNotNull(
            receivedOrderLineRecord(
                mapOf("productId" to "tomates", "productName" to "Tomates", "quantity" to 3),
                fallbackDocumentId = "tomate-line",
            ),
        )
        val snapshot = buildReceivedOrdersSnapshot(listOf(luis, marta, otherProduct), emptyMap())

        assertFalse(luis.skipsEcoBasketPickup)
        assertFalse(marta.skipsEcoBasketPickup)
        assertFalse(otherProduct.skipsEcoBasketPickup)
        assertEquals(listOf("ecocesta", "tomates"), snapshot.preparationProductRows.map { it.productId })
        assertEquals(2.0, snapshot.preparationProductRows.first().totalQuantity, 0.0)
        assertEquals(3.0, snapshot.preparationProductRows.last().totalQuantity, 0.0)
    }

    private fun receivedEcoBasket(
        name: String,
        pickupFields: Map<String, Any?>,
    ): ReceivedOrderLineRecord = requireNotNull(
        receivedOrderLineRecord(
            payload = mapOf(
                "userId" to name,
                "consumerDisplayName" to name,
                "productId" to "ecocesta",
                "productName" to "Ecocesta de Huerta Norte",
                "packContainerName" to "Ecocesta",
                "packContainerPlural" to "Ecocestas",
                "quantity" to 1,
                "subtotal" to 13.0,
            ) + pickupFields,
            fallbackDocumentId = "order-$name",
        ),
    )
}
