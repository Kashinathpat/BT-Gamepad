package com.bluetooth.gamepad.play

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize

// Saved as the share of the free space (container minus pill) on each axis, so the pill stays on screen
// whatever its current width. No saved position means centred under the top inset.
internal fun quickPillPosition(saved: Offset?, freeX: Float, freeY: Float, topInset: Float): Offset =
    if (saved == null) Offset(freeX / 2f, topInset.coerceIn(0f, freeY))
    else Offset(saved.x.coerceIn(0f, 1f) * freeX, saved.y.coerceIn(0f, 1f) * freeY)

internal fun quickPillFraction(position: Offset, freeX: Float, freeY: Float): Offset = Offset(
    if (freeX > 0f) (position.x / freeX).coerceIn(0f, 1f) else 0f,
    if (freeY > 0f) (position.y / freeY).coerceIn(0f, 1f) else 0f
)

// Below the anchor when it fits, else above it, and always inside the window.
internal fun tuningPanelPosition(anchor: IntRect, window: IntSize, content: IntSize): IntOffset {
    val x = anchor.left.coerceIn(0, (window.width - content.width).coerceAtLeast(0))
    val y = if (anchor.bottom + content.height <= window.height) anchor.bottom
    else (anchor.top - content.height).coerceAtLeast(0)
    return IntOffset(x, y)
}
