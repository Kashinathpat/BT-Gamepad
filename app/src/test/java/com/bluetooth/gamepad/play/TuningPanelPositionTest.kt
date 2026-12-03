package com.bluetooth.gamepad.play

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class TuningPanelPositionTest {

    private val window = IntSize(2400, 1080)
    private val panel = IntSize(800, 600)

    @Test
    fun thePanelOpensBelowTheButtonWhenItFits() {
        val anchor = IntRect(1000, 30, 1100, 130)
        assertEquals(IntOffset(1000, 130), tuningPanelPosition(anchor, window, panel))
    }

    @Test
    fun thePanelOpensAboveTheButtonWhenThereIsNoRoomBelow() {
        val anchor = IntRect(1000, 800, 1100, 900)
        assertEquals(IntOffset(1000, 200), tuningPanelPosition(anchor, window, panel))
    }

    @Test
    fun thePanelIsPulledBackInsideTheWindowAtTheSides() {
        assertEquals(1600, tuningPanelPosition(IntRect(2300, 30, 2400, 130), window, panel).x)
        assertEquals(0, tuningPanelPosition(IntRect(-50, 30, 50, 130), window, panel).x)
    }

    @Test
    fun aPanelTallerThanTheWindowStaysAtTheTop() {
        assertEquals(0, tuningPanelPosition(IntRect(0, 600, 100, 700), IntSize(2400, 500), panel).y)
    }
}
