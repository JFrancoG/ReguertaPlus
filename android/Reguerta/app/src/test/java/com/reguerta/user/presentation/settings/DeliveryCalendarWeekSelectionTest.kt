package com.reguerta.user.presentation.settings

import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.presentation.root.buildDeliveryCalendarOverride
import java.time.Instant
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class DeliveryCalendarWeekSelectionTest {
    @Test
    fun `opens the first offered week strictly after the current week`() {
        val offered = listOf("2027-W36", "2027-W37", "2027-W38")

        val now = Instant.parse("2027-09-06T11:30:00Z").toEpochMilli()

        assertEquals("2027-W37", defaultDeliveryCalendarWeekKey(offered, now))
    }

    @Test
    fun `keeps the offered current week when there is no later one`() {
        val offered = listOf("2027-W36")

        val now = Instant.parse("2027-09-06T11:30:00Z").toEpochMilli()

        assertEquals("2027-W36", defaultDeliveryCalendarWeekKey(offered, now))
    }

    @Test
    fun `uses Madrid week when UTC is still Sunday`() = withUtcDefault {
        val offered = listOf("2027-W36", "2027-W37", "2027-W38")
        val now = Instant.parse("2027-09-05T22:30:00Z").toEpochMilli()

        assertEquals("2027-W37", defaultDeliveryCalendarWeekKey(offered, now))
    }

    @Test
    fun `compares the ISO week year before the week number`() {
        val offered = listOf("2027-W52", "2028-W01", "2028-W04")

        val now = Instant.parse("2027-12-29T12:00:00Z").toEpochMilli()

        assertEquals("2028-W01", defaultDeliveryCalendarWeekKey(offered, now))
    }

    @Test
    fun `saves the chosen weekday at midnight in Madrid`() = withUtcDefault {
        val now = Instant.parse("2027-09-06T11:30:00Z").toEpochMilli()
        val override = buildDeliveryCalendarOverride("2027-W37", DeliveryWeekday.THURSDAY, "ana", now)

        assertEquals(Instant.parse("2027-09-15T22:00:00Z").toEpochMilli(), override?.deliveryDateMillis)
    }

    private fun withUtcDefault(test: () -> Unit) {
        val deviceZone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            test()
        } finally {
            TimeZone.setDefault(deviceZone)
        }
    }
}
