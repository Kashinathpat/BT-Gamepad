package com.bluetooth.gamepad.play

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickPillPlacementTest {

    @Test
    fun withNothingSavedItIsCentredBelowTheTopInset() {
        assertEquals(Offset(1000f, 102f), quickPillPosition(null, 2000f, 900f, 102f))
    }

    @Test
    fun aSavedShareMapsToTheFreeSpace() {
        assertEquals(Offset(500f, 675f), quickPillPosition(Offset(0.25f, 0.75f), 2000f, 900f, 102f))
    }

    @Test
    fun theSameShareStaysOnScreenWhenThePillGetsWider() {
        val narrow = quickPillPosition(Offset(1f, 0f), 2000f, 900f, 102f)
        val wide = quickPillPosition(Offset(1f, 0f), 1200f, 900f, 102f)
        assertEquals(2000f, narrow.x, 0f)
        assertEquals(1200f, wide.x, 0f)
    }

    @Test
    fun outOfRangeSavedValuesAreClamped() {
        assertEquals(Offset(2000f, 0f), quickPillPosition(Offset(5f, -3f), 2000f, 900f, 102f))
    }

    @Test
    fun theTopInsetNeverPushesThePillOffScreen() {
        assertEquals(40f, quickPillPosition(null, 2000f, 40f, 102f).y, 0f)
    }

    @Test
    fun aDraggedPositionRoundTripsThroughItsShare() {
        val share = quickPillFraction(Offset(500f, 675f), 2000f, 900f)
        assertEquals(Offset(500f, 675f), quickPillPosition(share, 2000f, 900f, 102f))
    }

    @Test
    fun noFreeSpaceGivesAZeroShareInsteadOfDividingByZero() {
        assertEquals(Offset.Zero, quickPillFraction(Offset(10f, 10f), 0f, 0f))
    }
}
