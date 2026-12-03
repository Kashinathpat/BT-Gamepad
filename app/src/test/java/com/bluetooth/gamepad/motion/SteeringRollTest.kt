package com.bluetooth.gamepad.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class SteeringRollTest {

    private fun rotX(a: Double) = arrayOf(
        doubleArrayOf(1.0, 0.0, 0.0),
        doubleArrayOf(0.0, cos(a), -sin(a)),
        doubleArrayOf(0.0, sin(a), cos(a))
    )

    private fun rotZ(a: Double) = arrayOf(
        doubleArrayOf(cos(a), -sin(a), 0.0),
        doubleArrayOf(sin(a), cos(a), 0.0),
        doubleArrayOf(0.0, 0.0, 1.0)
    )

    private fun mul(a: Array<DoubleArray>, b: Array<DoubleArray>) =
        Array(3) { i -> DoubleArray(3) { j -> (0 until 3).sumOf { k -> a[i][k] * b[k][j] } } }

    // Rows are world east, north, up; columns are the screen x, y and normal. Upright: screen y points up.
    private val upright = arrayOf(
        doubleArrayOf(1.0, 0.0, 0.0),
        doubleArrayOf(0.0, 0.0, -1.0),
        doubleArrayOf(0.0, 1.0, 0.0)
    )

    private fun rollFor(tiltBackDeg: Double, turnDeg: Double): Double {
        val r = mul(mul(rotX(Math.toRadians(-tiltBackDeg)), upright), rotZ(Math.toRadians(turnDeg)))
        val flat = FloatArray(9) { r[it / 3][it % 3].toFloat() }
        return Math.toDegrees(steeringRoll(flat).toDouble())
    }

    @Test
    fun aWheelHeldNearlyUprightTurnsOneToOne() {
        assertEquals(-5.0, rollFor(3.0, 5.0), 0.5)
        assertEquals(20.0, rollFor(3.0, -20.0), 0.5)
    }

    @Test
    fun theReadingKeepsItsSignWhenTheScreenLeansForwardPastVertical() {
        assertEquals(-5.0, rollFor(-5.0, 5.0), 0.5)
        assertEquals(-5.0, rollFor(-1.0, 5.0), 0.5)
    }

    @Test
    fun theReadingRisesSmoothlyWithTheTurnAtEveryTilt() {
        for (tilt in listOf(-10.0, 0.0, 3.0, 10.0, 30.0, 60.0)) {
            var previous = Double.MAX_VALUE
            for (turn in -40..40 step 5) {
                val roll = rollFor(tilt, turn.toDouble())
                assertTrue("tilt=$tilt turn=$turn", roll < previous)
                previous = roll
            }
        }
    }

    @Test
    fun aPhoneLyingFlatAndTiltedAboutItsYAxisReadsTheTilt() {
        val tilt = Math.toRadians(20.0)
        val flat = floatArrayOf(
            cos(tilt).toFloat(), 0f, sin(tilt).toFloat(),
            0f, 1f, 0f,
            (-sin(tilt)).toFloat(), 0f, cos(tilt).toFloat()
        )
        assertEquals(20.0, Math.toDegrees(steeringRoll(flat).toDouble()), 0.01)
    }
}
