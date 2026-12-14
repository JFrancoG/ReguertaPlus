package com.reguerta.user.data.orders

import com.google.firebase.Timestamp
import com.reguerta.user.domain.orders.ReceivedOrderProducerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceivedOrdersProducerStatusMappingTest {
    @Test
    fun `delivery belongs to its vendor and the legacy mirror does not prepare another vendor`() {
        val order = mapOf(
            "producerStatus" to "prepared",
            "producerStatusUpdatedBy" to "vendorA",
            "producerStatusesByVendor" to mapOf("vendorA" to "delivered", "vendorB" to "read"),
        )

        assertEquals(ReceivedOrderProducerStatus.DELIVERED, order.readProducerStatusForVendor("vendorA"))
        assertEquals(ReceivedOrderProducerStatus.READ, order.readProducerStatusForVendor("vendorB"))
        assertEquals(ReceivedOrderProducerStatus.UNREAD, order.readProducerStatusForVendor("vendorC"))
        assertNull(order.readUnscopedProducerStatus())
    }

    @Test
    fun `a legacy delivered order keeps its terminal status`() {
        val order = mapOf("producerStatus" to "delivered")

        assertEquals(ReceivedOrderProducerStatus.DELIVERED, order.readProducerStatusForVendor("vendorA"))
        assertEquals("delivered", order.readUnscopedProducerStatus())
    }

    @Test
    fun `an invalid scoped status does not inherit the legacy state`() {
        val order = mapOf(
            "producerStatus" to "prepared",
            "producerStatusesByVendor" to mapOf("vendorA" to " ", "vendorB" to "unknown"),
        )

        assertEquals(ReceivedOrderProducerStatus.UNREAD, order.readProducerStatusForVendor("vendorA"))
        assertEquals(ReceivedOrderProducerStatus.UNREAD, order.readProducerStatusForVendor("vendorB"))
    }

    @Test
    fun `an administrative correction without a scoped status remains the legacy fallback`() {
        val order = mapOf(
            "producerStatus" to "prepared",
            "producerStatusUpdatedBy" to "admin",
            "producerStatusesByVendor" to mapOf("vendorA" to "delivered"),
        )

        assertEquals(ReceivedOrderProducerStatus.DELIVERED, order.readProducerStatusForVendor("vendorA"))
        assertEquals(ReceivedOrderProducerStatus.PREPARED, order.readProducerStatusForVendor("vendorB"))
        assertEquals("prepared", order.readUnscopedProducerStatus())
    }

    @Test
    fun `a delivery from one producer preserves an imported global prepared status for another producer`() {
        val order = mapOf(
            "producerStatus" to "prepared",
            "producerStatusDeliveryUpdatedBy" to "vendorA",
            "producerStatusesByVendor" to mapOf("vendorA" to "delivered"),
        )

        assertEquals(ReceivedOrderProducerStatus.DELIVERED, order.readProducerStatusForVendor("vendorA"))
        assertEquals(ReceivedOrderProducerStatus.PREPARED, order.readProducerStatusForVendor("vendorB"))
        assertEquals("prepared", order.readUnscopedProducerStatus())
    }

    @Test
    fun `a producer who wrote the global prepared state as admin preserves its scope on delivery`() {
        val timestamp = Timestamp(1_000L, 0)
        val before = mapOf("producerStatus" to "prepared", "producerStatusUpdatedBy" to "vendorA")
        val fields = producerStatusUpdateFields("vendorA", ReceivedOrderProducerStatus.DELIVERED, timestamp, before)
        assertEquals(
            mapOf(
                "producerStatusesByVendor.vendorA" to "delivered",
                "producerStatusDeliveryUpdatedBy" to "vendorA",
                "producerStatusLegacyGlobalActor" to "vendorA",
                "updatedAt" to timestamp,
            ),
            fields,
        )

        val after = before + mapOf(
            "producerStatusesByVendor" to mapOf("vendorA" to "delivered"),
            "producerStatusDeliveryUpdatedBy" to "vendorA",
            "producerStatusLegacyGlobalActor" to "vendorA",
        )
        assertEquals(ReceivedOrderProducerStatus.DELIVERED, after.readProducerStatusForVendor("vendorA"))
        assertEquals(ReceivedOrderProducerStatus.PREPARED, after.readProducerStatusForVendor("vendorB"))
        assertEquals("prepared", after.readUnscopedProducerStatus())
    }

    @Test
    fun `delivery writes only the vendor status and audit fields while existing writes maintain the mirror`() {
        val timestamp = Timestamp(1_000L, 0)
        val existingOrder = mapOf(
            "producerStatus" to "prepared",
            "producerStatusUpdatedBy" to "vendorA",
            "producerStatusesByVendor" to mapOf("vendorA" to "prepared"),
        )
        val deliveryFields = producerStatusUpdateFields(
            "vendorA", ReceivedOrderProducerStatus.DELIVERED, timestamp, existingOrder,
        )
        assertEquals(
            mapOf(
                "producerStatusesByVendor.vendorA" to "delivered",
                "producerStatusDeliveryUpdatedBy" to "vendorA",
                "updatedAt" to timestamp,
            ),
            deliveryFields,
        )
        for (status in listOf(ReceivedOrderProducerStatus.READ, ReceivedOrderProducerStatus.PREPARED)) {
            assertEquals(
                mapOf(
                    "producerStatusesByVendor.vendorA" to status.wireValue,
                    "producerStatus" to status.wireValue,
                    "producerStatusUpdatedBy" to "vendorA",
                    "updatedAt" to timestamp,
                ),
                producerStatusUpdateFields("vendorA", status, timestamp),
            )
        }
    }
}
