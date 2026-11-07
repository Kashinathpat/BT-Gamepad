package com.bluetooth.gamepad.bluetooth

internal sealed class DispatchAction {
    object Send : DispatchAction()
    data class Wait(val waitNs: Long) : DispatchAction()
    object Idle : DispatchAction()
    object DropStale : DispatchAction()
}

internal sealed class RetryDecision {
    data class After(val delayMs: Long) : RetryDecision()
    data class GiveUp(val wasButtonChange: Boolean) : RetryDecision()
}

internal object StickPacer {

    const val KEEP_ALIVE_INTERVAL_NS = 500_000_000L

    // A button change is retried long enough to ride out a stack that is briefly not ready; a stale stick report is cheap to drop.
    const val BUTTON_RETRY_TIMEOUT_NS = 250_000_000L
    const val BUTTON_RETRY_DELAY_MS = 5L
    const val STICK_RETRY_TIMEOUT_NS = 10_000_000L
    const val STICK_RETRY_DELAY_MS = 1L

    fun sameButtons(a: ByteArray, b: ByteArray): Boolean = a[0] == b[0] && a[1] == b[1]

    fun isButtonChange(report: ByteArray, delivered: ByteArray?): Boolean =
        delivered == null || !sameButtons(report, delivered)

    fun nextDispatch(
        head: ByteArray?,
        delivered: ByteArray?,
        pendingCount: Int,
        lastSendStartNs: Long,
        nowNs: Long,
        minGapNs: Long,
        connected: Boolean,
        hasLastSent: Boolean,
        suppressed: Boolean
    ): DispatchAction {
        if (suppressed) return DispatchAction.Idle
        if (head == null) {
            if (!connected || !hasLastSent) return DispatchAction.Idle
            val waitNs = KEEP_ALIVE_INTERVAL_NS - (nowNs - lastSendStartNs)
            return if (waitNs <= 0L) DispatchAction.Send else DispatchAction.Wait(waitNs)
        }
        if (!isButtonChange(head, delivered)) {
            if (pendingCount > 1) return DispatchAction.DropStale
            val waitNs = lastSendStartNs + minGapNs - nowNs
            if (waitNs > 0L) return DispatchAction.Wait(waitNs)
        }
        return DispatchAction.Send
    }

    fun isStale(report: ByteArray, delivered: ByteArray?, pendingCount: Int): Boolean =
        !isButtonChange(report, delivered) && pendingCount > 0

    fun afterFailedSend(report: ByteArray, delivered: ByteArray?, pendingCount: Int, elapsedNs: Long): RetryDecision =
        if (isButtonChange(report, delivered)) {
            if (elapsedNs >= BUTTON_RETRY_TIMEOUT_NS) RetryDecision.GiveUp(wasButtonChange = true)
            else RetryDecision.After(BUTTON_RETRY_DELAY_MS)
        } else {
            if (isStale(report, delivered, pendingCount) || elapsedNs >= STICK_RETRY_TIMEOUT_NS) RetryDecision.GiveUp(wasButtonChange = false)
            else RetryDecision.After(STICK_RETRY_DELAY_MS)
        }

    fun retryWaitNs(report: ByteArray, delivered: ByteArray?, pendingCount: Int, deadlineNs: Long, nowNs: Long): Long =
        if (isStale(report, delivered, pendingCount)) 0L else deadlineNs - nowNs
}
