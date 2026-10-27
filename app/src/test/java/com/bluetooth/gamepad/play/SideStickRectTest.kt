package com.bluetooth.gamepad.play

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SideStickRectTest {

    @Test
    fun theLeftStickOwnsTheLeftHalfTopToBottom() {
        assertArrayEquals(floatArrayOf(0f, 0f, 1200f, 1080f), sideStickRect(false, 2400f, 1080f), 0f)
    }

    @Test
    fun theRightStickOwnsTheRightHalfTopToBottom() {
        assertArrayEquals(floatArrayOf(1200f, 0f, 2400f, 1080f), sideStickRect(true, 2400f, 1080f), 0f)
    }

    @Test
    fun aSideIsLargerThanAnyControlThatCanBePlacedOnIt() {
        val w = 2400f
        val h = 1080f
        val side = sideStickRect(false, w, h).let { (it[2] - it[0]) * (it[3] - it[1]) }
        val biggestControl = (0.6f * minOf(w, h)).let { it * it }
        assertTrue(side > biggestControl)
    }
}
