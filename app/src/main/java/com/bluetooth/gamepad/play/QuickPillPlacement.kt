package com.bluetooth.gamepad.play

import androidx.compose.ui.geometry.Offset

// Saved as the share of the free space (container minus pill) on each axis, so the pill stays on screen
// whatever its current width. No saved position means centred under the top inset.
internal fun quickPillPosition(saved: Offset?, freeX: Float, freeY: Float, topInset: Float): Offset =
    if (saved == null) Offset(freeX / 2f, topInset.coerceIn(0f, freeY))
    else Offset(saved.x.coerceIn(0f, 1f) * freeX, saved.y.coerceIn(0f, 1f) * freeY)

internal fun quickPillFraction(position: Offset, freeX: Float, freeY: Float): Offset = Offset(
    if (freeX > 0f) (position.x / freeX).coerceIn(0f, 1f) else 0f,
    if (freeY > 0f) (position.y / freeY).coerceIn(0f, 1f) else 0f
)
