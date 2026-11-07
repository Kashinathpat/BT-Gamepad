package com.bluetooth.gamepad.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PollingRateTest {

    @Test
    fun savedNamesAreUnchanged() {
        assertEquals(listOf("POWER_SAVE", "BALANCED", "HIGH", "MAX"), PollingRate.entries.map { it.name })
    }

    @Test
    fun theGapsAndLabelsAreWhatTheScreenShows() {
        assertEquals(listOf(16L, 8L, 5L, 4L), PollingRate.entries.map { it.gapMs })
        assertEquals(listOf("16 ms", "8 ms", "5 ms", "4 ms"), PollingRate.entries.map { it.label })
    }

    @Test
    fun theDescriptionsCarryTheGapAndTheApproximateRate() {
        assertEquals("16 ms min gap (~62/s) · Battery saver", PollingRate.POWER_SAVE.sub)
        assertEquals("8 ms min gap (~125/s) · Balanced (recommended)", PollingRate.BALANCED.sub)
        assertEquals("5 ms min gap (~200/s) · High update rate", PollingRate.HIGH.sub)
        assertEquals("4 ms min gap (~250/s) · Fastest", PollingRate.MAX.sub)
    }

    @Test
    fun optionsGoFromSlowestToFastest() {
        val gaps = PollingRate.entries.map { it.gapMs }
        assertEquals(gaps.sortedDescending(), gaps)
    }

    @Test
    fun theDefaultIsTheBalancedEightMillisecondOption() {
        assertEquals(PollingRate.BALANCED, PollingRate.DEFAULT)
        assertEquals(8L, PollingRate.DEFAULT.gapMs)
        assertTrue(PollingRate.DEFAULT.sub.contains("recommended"))
    }
}
