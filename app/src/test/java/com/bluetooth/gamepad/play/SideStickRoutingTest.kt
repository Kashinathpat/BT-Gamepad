package com.bluetooth.gamepad.play

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import com.bluetooth.gamepad.layout.ButtonConfig
import com.bluetooth.gamepad.layout.ControllerLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SideStickRoutingTest {

    private val w = 2400f
    private val h = 1080f
    private val maxOffset = FLOATING_STICK_FRAC * h * 0.3f

    private val env = ControlEnv(
        w = w, h = h, dim = h, gamepad = null, isWindowsMode = true,
        mixer = ButtonMixer(null), handler = Handler(Looper.getMainLooper()),
        haptic = {}, onGateHold = {},
        pressedButtons = mutableStateMapOf(), stickOffsets = mutableStateMapOf(),
        stickOrigins = mutableStateMapOf(), dpadDirs = mutableStateMapOf()
    )

    private fun controls(left: Boolean = false, right: Boolean = false) =
        buildControls(env, ControllerLayout.default().copy(leftSideStick = left, rightSideStick = right))

    private fun List<RuntimeControl>.at(x: Float, y: Float) = firstOrNull { it.contains(x, y) }

    private val emptyLeft = Offset(0.30f * w, 0.30f)
    private val emptyRight = Offset(0.70f * w, 0.30f * h)

    @Test
    fun emptySpaceOnASwitchedOnSideBelongsToThatSidesStick() {
        val c = controls(left = true, right = true)
        assertNotNull(c.at(emptyLeft.x, emptyLeft.y))
        assertNotNull(c.at(emptyRight.x, emptyRight.y))
    }

    @Test
    fun emptySpaceBelongsToNothingWhenTheSidesAreOff() {
        val c = controls()
        assertNull(c.at(emptyLeft.x, emptyLeft.y))
        assertNull(c.at(emptyRight.x, emptyRight.y))
    }

    @Test
    fun onlyTheSwitchedOnSideCapturesTouches() {
        val c = controls(left = true)
        assertNotNull(c.at(emptyLeft.x, emptyLeft.y))
        assertNull(c.at(emptyRight.x, emptyRight.y))
    }

    @Test
    fun aButtonOnASideStillWinsOverTheSide() {
        val c = controls(left = true, right = true)
        val onA = c.at(0.82f * w, 0.78f * h)!!
        assertTrue(onA.right - onA.left < w / 2f)
        val onLeftStick = c.at(0.22f * w, 0.72f * h)!!
        assertTrue(onLeftStick.right - onLeftStick.left < w / 2f)
    }

    @Test
    fun theStickCentreIsWhereTheFingerLandsAndDraggingRightPushesRight() {
        val c = controls(left = true)
        val side = c.at(emptyLeft.x, emptyLeft.y)!!
        side.onDown(emptyLeft.x - side.left, emptyLeft.y - side.top)
        assertEquals(Offset(emptyLeft.x, emptyLeft.y), env.stickOrigins[LEFT_SIDE_STICK_ID])
        assertEquals(Offset.Zero, env.stickOffsets[LEFT_SIDE_STICK_ID])
        side.onMove(emptyLeft.x - side.left + 30f, emptyLeft.y - side.top)
        assertEquals(30f, env.stickOffsets[LEFT_SIDE_STICK_ID]!!.x, 1e-3f)
        assertEquals(0f, env.stickOffsets[LEFT_SIDE_STICK_ID]!!.y, 1e-3f)
        side.onUp()
    }

    @Test
    fun aLongDragStopsAtTheRimInTheDragDirection() {
        val c = controls(right = true)
        val side = c.at(emptyRight.x, emptyRight.y)!!
        side.onDown(emptyRight.x - side.left, emptyRight.y - side.top)
        side.onMove(emptyRight.x - side.left, emptyRight.y - side.top - 400f)
        assertEquals(0f, env.stickOffsets[RIGHT_SIDE_STICK_ID]!!.x, 1e-3f)
        assertEquals(-maxOffset, env.stickOffsets[RIGHT_SIDE_STICK_ID]!!.y, 1e-3f)
        side.onUp()
    }

    @Test
    fun bothSidesCanBeHeldAtOnceAndReleaseIndependently() {
        val c = controls(left = true, right = true)
        val left = c.at(emptyLeft.x, emptyLeft.y)!!
        val right = c.at(emptyRight.x, emptyRight.y)!!
        left.onDown(emptyLeft.x - left.left, emptyLeft.y - left.top)
        right.onDown(emptyRight.x - right.left, emptyRight.y - right.top)
        left.onMove(emptyLeft.x - left.left + 40f, emptyLeft.y - left.top)
        right.onMove(emptyRight.x - right.left, emptyRight.y - right.top + 40f)
        assertEquals(40f, env.stickOffsets[LEFT_SIDE_STICK_ID]!!.x, 1e-3f)
        assertEquals(40f, env.stickOffsets[RIGHT_SIDE_STICK_ID]!!.y, 1e-3f)
        left.onUp()
        assertNull(env.stickOrigins[LEFT_SIDE_STICK_ID])
        assertEquals(Offset.Zero, env.stickOffsets[LEFT_SIDE_STICK_ID])
        assertNotNull(env.stickOrigins[RIGHT_SIDE_STICK_ID])
        assertEquals(40f, env.stickOffsets[RIGHT_SIDE_STICK_ID]!!.y, 1e-3f)
        right.onUp()
        assertNull(env.stickOrigins[RIGHT_SIDE_STICK_ID])
    }

    @Test
    fun aSecondTouchStartsFromItsOwnCentre() {
        val c = controls(left = true)
        val side = c.at(emptyLeft.x, emptyLeft.y)!!
        side.onDown(100f, 200f)
        side.onMove(160f, 200f)
        side.onUp()
        side.onDown(500f, 300f)
        assertEquals(Offset(side.left + 500f, side.top + 300f), env.stickOrigins[LEFT_SIDE_STICK_ID])
        assertEquals(Offset.Zero, env.stickOffsets[LEFT_SIDE_STICK_ID])
        side.onUp()
    }

    @Test
    fun aFloatingStickPlacedInTheLayoutStillCentresOnTheFinger() {
        val layout = ControllerLayout("c", "N", listOf(ButtonConfig("RSTICK", "R", 0.7f, 0.5f, 0.4f, floating = true)))
        val stick = buildControls(env, layout).single()
        stick.onDown(50f, 60f)
        assertEquals(Offset(50f, 60f), env.stickOrigins["RSTICK"])
        stick.onMove(50f, 20f)
        assertEquals(-40f, env.stickOffsets["RSTICK"]!!.y, 1e-3f)
        stick.onUp()
        assertNull(env.stickOrigins["RSTICK"])
    }
}
