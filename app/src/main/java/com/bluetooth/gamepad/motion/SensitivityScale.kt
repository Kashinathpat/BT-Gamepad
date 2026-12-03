package com.bluetooth.gamepad.motion

// Sensitivity is degrees per second for full deflection (lower is faster); sliders run the other way so right is faster.
fun sensitivityToSlider(dps: Float): Float {
    val min = MotionSensorManager.SENS_MIN_DPS
    val max = MotionSensorManager.SENS_MAX_DPS
    return 1f - (dps.coerceIn(min, max) - min) / (max - min)
}

fun sliderToSensitivity(value: Float): Float {
    val min = MotionSensorManager.SENS_MIN_DPS
    val max = MotionSensorManager.SENS_MAX_DPS
    return max - value.coerceIn(0f, 1f) * (max - min)
}

fun sensitivityText(mode: MotionMode, dps: Float): String = when (mode) {
    MotionMode.STEERING -> "Full lock at ${(MotionSensorManager.STEERING_RANGE_DEG * dps / 90.0).toInt()} deg tilt"
    MotionMode.AIM -> "Full deflection at ${dps.toInt()} deg/s"
}
