package com.reguerta.user.presentation.orders

import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.presentation.root.buildDeliveryCalendarOverride
import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyOrderOpeningWindowTest {
    @Test
    fun `the standard Wednesday schedule opens Friday at Madrid midnight`() {
        val justBeforeOpening = Instant.parse("2026-12-03T22:59:59Z")
        val opening = Instant.parse("2026-12-03T23:00:00Z")

        val blocked = resolveMyOrderConsultaWindow(DeliveryWeekday.WEDNESDAY, emptyList(), justBeforeOpening)
        assertFalse(blocked.isConsultaPhase)
        assertFalse(blocked.isOrderWindowOpen)
        assertTrue(resolveMyOrderConsultaWindow(DeliveryWeekday.WEDNESDAY, emptyList(), opening).isOrderWindowOpen)
    }

    @Test
    fun `a Thursday delivery override holds ordering closed until Saturday in Madrid`() {
        val override = checkNotNull(buildDeliveryCalendarOverride("2026-W49", DeliveryWeekday.THURSDAY, "admin", 0))
        val justBeforeOpening = Instant.parse("2026-12-04T22:59:59Z")
        val opening = Instant.parse("2026-12-04T23:00:00Z")

        val blocked = resolveMyOrderConsultaWindow(DeliveryWeekday.WEDNESDAY, listOf(override), justBeforeOpening)
        assertFalse(blocked.isConsultaPhase)
        assertFalse(blocked.isOrderWindowOpen)
        assertTrue(resolveMyOrderConsultaWindow(DeliveryWeekday.WEDNESDAY, listOf(override), opening).isOrderWindowOpen)
    }
}
