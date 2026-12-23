package com.reguerta.user.presentation.root

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevelopmentTimeMachineTest {
    @Test
    fun onlyDebugDevelopAllowsTheLocalClock() {
        assertTrue(allowsTestClock(debug = true, developSession = true))
        assertFalse(allowsTestClock(debug = false, developSession = true))
        assertFalse(allowsTestClock(debug = true, developSession = false))
        assertFalse(allowsTestClock(debug = false, developSession = false))
    }
}
