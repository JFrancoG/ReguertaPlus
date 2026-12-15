package com.reguerta.user.data.orders

import com.reguerta.user.domain.orders.ReceivedOrderLineRecord
import com.reguerta.user.domain.orders.ReceivedOrderProducerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceivedOrdersBulkWeightTest {
    @Test
    fun `producer snapshots project actual weights in both tabs`() {
        val first = record("first", quantity = 0.75, step = 0.25, subtotal = 2.25)
        val second = record("second", quantity = 0.1, step = 0.25, subtotal = 0.30)
        val statuses = mapOf(first.orderId to ReceivedOrderProducerStatus.PREPARED)
        val snapshot = buildReceivedOrdersSnapshot(listOf(first, second), statuses)

        assertEquals(0.85, snapshot.byProductRows.single().totalQuantity, 0.00001)
        assertEquals("kg", snapshot.byProductRows.single().quantityUnitLabel())
        assertEquals("A granel", snapshot.byProductRows.single().packagingLine)
        val firstOrder = snapshot.byMemberGroups.single { it.orderId == first.orderId }
        val secondOrder = snapshot.byMemberGroups.single { it.orderId == second.orderId }
        assertEquals(0.75, firstOrder.lines.single().quantity, 0.0)
        assertEquals(0.1, secondOrder.lines.single().quantity, 0.0)
        assertEquals("kg", secondOrder.lines.single().quantityUnitLabel())
        assertEquals("A granel", secondOrder.lines.single().packagingLine)
        assertEquals(ReceivedOrderProducerStatus.PREPARED, firstOrder.producerStatus)
        assertEquals(2.55, snapshot.generalTotal, 0.00001)
    }

    @Test
    fun `legacy grams and stored gram step counts both convert to kilograms`() {
        val grams = record("first", quantity = 200.0, step = 100.0, abbreviation = " G aprox. ")
        val stepCount = record("second", quantity = 2.0, step = 100.0, abbreviation = null, unitName = "gramos aprox.")
        val oneGram = record("third", quantity = 1.0, step = 1.0, abbreviation = "gr")
        val snapshot = buildReceivedOrdersSnapshot(listOf(grams, stepCount, oneGram), emptyMap())

        assertEquals(0.401, snapshot.byProductRows.single().totalQuantity, 0.00001)
        assertEquals(
            listOf(0.2, 0.2, 0.001),
            snapshot.byMemberGroups.map { it.lines.single().quantity },
        )
    }

    @Test
    fun `a repackaged product keeps its boxes and kilograms in distinct rows`() {
        val packaged = record("first", quantity = 2.0, step = 1.0, container = "Caja", pricing = "fixed")
        val bulk = record("second", quantity = 0.75, step = 0.25)
        val snapshot = buildReceivedOrdersSnapshot(listOf(bulk, packaged), emptyMap())
        val packagesRow = snapshot.byProductRows.single { !it.isBulkWeight }
        val kilogramsRow = snapshot.byProductRows.single { it.isBulkWeight }

        assertEquals(listOf(packagesRow, kilogramsRow), snapshot.byProductRows)
        assertEquals(packagesRow.productId, kilogramsRow.productId)
        assertEquals(2, snapshot.byProductRows.map { it.id }.distinct().size)
        assertEquals(2.0, packagesRow.totalQuantity, 0.0)
        assertEquals("Cajas", packagesRow.quantityUnitLabel())
        assertEquals(0.75, kilogramsRow.totalQuantity, 0.0)
        assertEquals("kg", kilogramsRow.quantityUnitLabel())
        assertFalse(snapshot.byMemberGroups.first().lines.single().isBulkWeight)
        assertTrue(snapshot.byMemberGroups.last().lines.single().isBulkWeight)
    }

    @Test
    fun `weight pricing alone and unknown units keep the original display`() {
        val packagedWeight = record("first", quantity = 2.0, step = 1.0, container = "Caja")
        val missingContainer = record("second", quantity = 2.0, step = 1.0, container = null)
        val unknownUnit = record("third", quantity = 2.0, step = 1.0, abbreviation = "ml", unitName = "mililitros")
        val fixedBulkLabel = record("fourth", quantity = 2.0, step = 1.0, pricing = "fixed")

        assertEquals(
            listOf(null, null, null, null),
            listOf(packagedWeight, missingContainer, unknownUnit, fixedBulkLabel).map { it.bulkQuantityKg },
        )
    }

    @Test
    fun `the same product keeps separate package compositions and bulk weight`() {
        val smallBox = record("first", quantity = 2.0, step = 1.0, container = "Caja", pricing = "fixed")
        val largeBox = record("second", quantity = 3.0, step = 2.0, container = "Caja", pricing = "fixed")
        val piece = record("third", quantity = 1.0, step = 1.0, container = "Pieza", pricing = "fixed")
        val bulk = record("fourth", quantity = 0.75, step = 0.25)
        val snapshot = buildReceivedOrdersSnapshot(listOf(bulk, largeBox, piece, smallBox), emptyMap())

        assertEquals(4, snapshot.byProductRows.size)
        assertEquals(4, snapshot.byProductRows.map { it.id }.distinct().size)
        assertEquals(listOf(2.0, 3.0, 1.0, 0.75), snapshot.byProductRows.map { it.totalQuantity })
        assertEquals(16.0, snapshot.generalTotal, 0.0)
    }

    @Test
    fun `weight-priced boxes use counts and fall back to the plural of the container`() {
        val line = requireNotNull(receivedOrderLineRecord(
            mapOf(
                "quantity" to 4.0,
                "unitQty" to 2.0,
                "unitName" to "kilo",
                "unitPlural" to "kilos",
                "packContainerName" to "Caja",
                "pricingModeAtOrder" to "weight",
            ),
            "order",
        ))
        val snapshot = buildReceivedOrdersSnapshot(listOf(line), emptyMap())

        assertEquals(2.0, snapshot.byProductRows.single().totalQuantity, 0.0)
        assertEquals("Cajas", snapshot.byProductRows.single().quantityUnitLabel())
        assertEquals("Cajas", snapshot.byMemberGroups.single().lines.single().quantityUnitLabel())
    }

    @Test
    fun `bundle counts and unrounded measures keep the same product in separate rows`() {
        val oneBox = record("first", 1.0, 0.121, container = "Caja", pricing = "fixed", containerQuantity = 1.0)
        val twoBoxes = record("second", 2.0, 0.121, container = "Caja", pricing = "fixed", containerQuantity = 2.0)
        val differentWeight = record("third", 3.0, 0.122, container = "Caja", pricing = "fixed", containerQuantity = 1.0)
        val snapshot = buildReceivedOrdersSnapshot(listOf(oneBox, twoBoxes, differentWeight), emptyMap())

        assertEquals(oneBox.packagingLine, differentWeight.packagingLine)
        assertTrue(twoBoxes.packagingLine.startsWith("2 Cajas "))
        assertEquals(3, snapshot.byProductRows.size)
        assertEquals(3, snapshot.byProductRows.map { it.id }.distinct().size)
    }

    @Test
    fun `legacy decimal fields keep the recorded subtotal and use the recorded price when it is absent`() {
        val rawFields = mapOf(
            "quantity" to "0,75",
            "unitQty" to "0,25",
            "packContainerName" to "A granel",
            "packContainerAbbreviation" to "kg",
            "pricingModeAtOrder" to "weight",
            "priceAtOrder" to "3,20",
        )
        val recalculated = requireNotNull(receivedOrderLineRecord(rawFields, "first"))
        val recorded = requireNotNull(receivedOrderLineRecord(rawFields + ("subtotal" to "2,55"), "second"))
        val snapshot = buildReceivedOrdersSnapshot(listOf(recalculated, recorded), emptyMap())

        assertEquals(0.75, requireNotNull(recalculated.bulkQuantityKg), 0.0)
        assertEquals(2.4, recalculated.subtotal, 0.00001)
        assertEquals(2.55, recorded.subtotal, 0.0)
        assertEquals(4.95, snapshot.generalTotal, 0.00001)
    }

    @Test
    fun `invalid quantity or price does not contaminate producer totals`() {
        assertNull(receivedOrderLineRecord(mapOf("quantity" to Double.NaN), "failed"))
        assertNull(receivedOrderLineRecord(mapOf("quantity" to 1, "priceAtOrder" to -2), "failed"))
        assertNull(receivedOrderLineRecord(mapOf("quantity" to 1, "subtotal" to true), "failed"))
    }

    private fun record(
        consumer: String,
        quantity: Double,
        step: Double,
        container: String? = "A granel",
        abbreviation: String? = "kg",
        unitName: String = "kilo",
        pricing: String = "weight",
        subtotal: Double = 4.0,
        containerQuantity: Double? = null,
    ): ReceivedOrderLineRecord {
        val fields = mutableMapOf<String, Any>(
            "orderId" to "order-$consumer",
            "userId" to consumer,
            "consumerDisplayName" to consumer,
            "productId" to "carrots",
            "productName" to "Zanahorias",
            "quantity" to quantity,
            "subtotal" to subtotal,
            "pricingModeAtOrder" to pricing,
            "unitName" to unitName,
            "unitQty" to step,
        )
        container?.let {
            fields["packContainerName"] = it
            fields["packContainerPlural"] = if (it == "Caja") "Cajas" else it
        }
        abbreviation?.let { fields["unitAbbreviation"] = it }
        containerQuantity?.let { fields["packContainerQty"] = it }
        return requireNotNull(receivedOrderLineRecord(fields, "fallback"))
    }
}
