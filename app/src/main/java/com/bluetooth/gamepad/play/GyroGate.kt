package com.bluetooth.gamepad.play

import com.bluetooth.gamepad.bluetooth.BluetoothHidGamepad
import com.bluetooth.gamepad.motion.MotionSensorManager
import com.bluetooth.gamepad.motion.MotionStick

// Sensor thread emits through here; the lock orders the final zero after any in-flight sample.
internal class GyroGate {
    private var allowed = true
    var userOn = true
    var gated = false
    var holds = 0
    @Volatile var stick = MotionStick.RIGHT

    fun update(motion: MotionSensorManager, gamepad: BluetoothHidGamepad?) {
        val next = userOn && (!gated || holds > 0)
        synchronized(this) {
            if (next == allowed) return
            allowed = next
            motion.recenter()
            if (!next) gamepad?.setMotionStick(stick, 0f, 0f)
        }
    }

    fun close(gamepad: BluetoothHidGamepad?) {
        synchronized(this) {
            allowed = false
            gamepad?.setMotionStick(stick, 0f, 0f)
        }
    }

    fun emit(gamepad: BluetoothHidGamepad?, x: Float, y: Float) {
        synchronized(this) {
            if (allowed) gamepad?.setMotionStick(stick, x, y)
        }
    }
}
