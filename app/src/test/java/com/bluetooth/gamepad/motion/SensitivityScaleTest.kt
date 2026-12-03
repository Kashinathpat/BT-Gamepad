package com.bluetooth.gamepad.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitivityScaleTest {

    @Test
    fun theSliderEndsMapToTheSensitivityLimitsWithRightBeingFaster() {
        assertEquals(MotionSensorManager.SENS_MAX_DPS, sliderToSensitivity(0f), 1e-4f)
        assertEquals(MotionSensorManager.SENS_MIN_DPS, sliderToSensitivity(1f), 1e-4f)
        assertTrue(sliderToSensitivity(0.8f) < sliderToSensitivity(0.2f))
    }

    @Test
    fun sliderAndSensitivityConvertBackAndForth() {
        for (dps in listOf(30f, 55f, 90f, 135f, 180f)) {
            assertEquals(dps, sliderToSensitivity(sensitivityToSlider(dps)), 1e-3f)
        }
    }

    @Test
    fun valuesOutsideTheRangeAreClamped() {
        assertEquals(0f, sensitivityToSlider(500f), 1e-6f)
        assertEquals(1f, sensitivityToSlider(1f), 1e-6f)
        assertEquals(MotionSensorManager.SENS_MAX_DPS, sliderToSensitivity(-3f), 1e-4f)
        assertEquals(MotionSensorManager.SENS_MIN_DPS, sliderToSensitivity(9f), 1e-4f)
    }

    @Test
    fun theTextNamesWhatTheNumberMeansInEachMode() {
        assertEquals("Full deflection at 90 deg/s", sensitivityText(MotionMode.AIM, 90f))
        assertEquals("Full lock at 32 deg tilt", sensitivityText(MotionMode.STEERING, 90f))
        assertEquals("Full lock at 16 deg tilt", sensitivityText(MotionMode.STEERING, 45f))
    }
}
