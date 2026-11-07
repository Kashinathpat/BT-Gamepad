package com.bluetooth.gamepad.bluetooth

enum class PollingRate(val gapMs: Long, private val title: String) {
    POWER_SAVE(16L, "Battery saver"),
    BALANCED(8L, "Balanced (recommended)"),
    HIGH(5L, "High update rate"),
    MAX(4L, "Fastest");

    val label: String get() = "$gapMs ms"
    val sub: String get() = "$gapMs ms min gap (~${1000 / gapMs}/s) · $title"

    companion object {
        val DEFAULT = BALANCED
    }
}
