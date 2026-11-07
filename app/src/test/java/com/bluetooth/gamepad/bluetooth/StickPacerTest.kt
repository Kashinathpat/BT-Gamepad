package com.bluetooth.gamepad.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StickPacerTest {

    private val buttonA = byteArrayOf(0x01, 0x00, 0, 0, 0, 0)
    private val neutral = byteArrayOf(0x00, 0x00, 0, 0, 0, 0)
    private val stick = byteArrayOf(0x00, 0x00, 10, 20, 0, 0)
    private val ms = 1_000_000L

    private fun dispatch(
        head: ByteArray? = stick,
        delivered: ByteArray? = neutral,
        pending: Int = 1,
        lastStartNs: Long = 0L,
        nowNs: Long = 0L,
        gapMs: Long = 8L,
        connected: Boolean = true,
        hasLastSent: Boolean = true,
        suppressed: Boolean = false
    ) = StickPacer.nextDispatch(head, delivered, pending, lastStartNs, nowNs, gapMs * ms, connected, hasLastSent, suppressed)

    @Test
    fun buttonAndHatBytesDecideWhetherAReportIsAButtonChange() {
        assertTrue(StickPacer.isButtonChange(buttonA, neutral))
        assertFalse(StickPacer.isButtonChange(buttonA, buttonA.clone()))
        assertTrue(StickPacer.isButtonChange(byteArrayOf(0x00, 0x10, 0, 0, 0, 0), neutral))
        assertFalse(StickPacer.isButtonChange(stick, neutral))
    }

    @Test
    fun nothingDeliveredYetCountsAsAButtonChange() {
        assertTrue(StickPacer.isButtonChange(stick, null))
    }

    @Test
    fun sameButtonsIgnoresTheStickBytes() {
        assertTrue(StickPacer.sameButtons(stick, neutral))
        assertFalse(StickPacer.sameButtons(buttonA, neutral))
    }

    @Test
    fun aStickReportWaitsForTheRemainderOfTheGapCountedFromTheSendStart() {
        assertEquals(DispatchAction.Wait(5 * ms), dispatch(lastStartNs = 1_000 * ms, nowNs = 1_003 * ms))
        assertEquals(DispatchAction.Send, dispatch(lastStartNs = 1_000 * ms, nowNs = 1_008 * ms))
    }

    @Test
    fun aButtonChangeIsSentAtOnceWithoutPacing() {
        assertEquals(DispatchAction.Send, dispatch(head = buttonA, lastStartNs = 1_000 * ms, nowNs = 1_001 * ms))
    }

    @Test
    fun aStickReportWithANewerOneQueuedIsDropped() {
        assertEquals(DispatchAction.DropStale, dispatch(pending = 2, nowNs = 1 * ms))
    }

    @Test
    fun aButtonChangeIsNotDroppedBecauseStickReportsAreQueuedBehindIt() {
        assertEquals(DispatchAction.Send, dispatch(head = buttonA, pending = 5, nowNs = 1 * ms))
    }

    @Test
    fun nothingQueuedAndNotConnectedOrNothingSentYetStaysIdle() {
        assertEquals(DispatchAction.Idle, dispatch(head = null, pending = 0, connected = false))
        assertEquals(DispatchAction.Idle, dispatch(head = null, pending = 0, hasLastSent = false))
    }

    @Test
    fun keepAliveWaitsOutTheIdleTimeThenResendsTheLastReport() {
        assertEquals(DispatchAction.Wait(400 * ms), dispatch(head = null, pending = 0, lastStartNs = 1_000 * ms, nowNs = 1_100 * ms))
        assertEquals(DispatchAction.Send, dispatch(head = null, pending = 0, lastStartNs = 1_000 * ms, nowNs = 1_500 * ms))
    }

    @Test
    fun suppressedSendsIdleInsteadOfReturningImmediately() {
        assertEquals(DispatchAction.Idle, dispatch(head = buttonA, suppressed = true))
        assertEquals(DispatchAction.Idle, dispatch(head = null, pending = 0, suppressed = true))
    }

    @Test
    fun liftingSuppressionLetsTheQueuedReportGo() {
        assertEquals(DispatchAction.Send, dispatch(head = buttonA, suppressed = false))
    }

    @Test
    fun aButtonChangeKeepsRetryingUntilItsTimeLimitWhateverIsQueued() {
        for (elapsedMs in listOf(0L, 10L, 50L, 100L, 200L, 249L)) {
            for (pending in listOf(0, 1, 5)) {
                assertEquals(
                    "elapsed=$elapsedMs pending=$pending",
                    RetryDecision.After(StickPacer.BUTTON_RETRY_DELAY_MS),
                    StickPacer.afterFailedSend(buttonA, neutral, pending, elapsedMs * ms)
                )
            }
        }
    }

    @Test
    fun reachingTheLimitGivesUpOnAButtonChangeAndSaysSo() {
        assertEquals(
            RetryDecision.GiveUp(wasButtonChange = true),
            StickPacer.afterFailedSend(buttonA, neutral, 0, StickPacer.BUTTON_RETRY_TIMEOUT_NS)
        )
    }

    @Test
    fun aStickReportIsRetriedBrieflyThenGivenUp() {
        assertEquals(RetryDecision.After(StickPacer.STICK_RETRY_DELAY_MS), StickPacer.afterFailedSend(stick, neutral, 0, 2 * ms))
        assertEquals(RetryDecision.GiveUp(wasButtonChange = false), StickPacer.afterFailedSend(stick, neutral, 0, StickPacer.STICK_RETRY_TIMEOUT_NS))
    }

    @Test
    fun aStickReportIsGivenUpAtOnceWhenANewerOneIsQueued() {
        assertEquals(RetryDecision.GiveUp(wasButtonChange = false), StickPacer.afterFailedSend(stick, neutral, 1, 1 * ms))
    }

    @Test
    fun theRetryWaitForAButtonChangeIgnoresQueuedReportsButAStickReportStopsWaiting() {
        assertEquals(4 * ms, StickPacer.retryWaitNs(buttonA, neutral, 3, deadlineNs = 10 * ms, nowNs = 6 * ms))
        assertEquals(0L, StickPacer.retryWaitNs(stick, neutral, 1, deadlineNs = 10 * ms, nowNs = 6 * ms))
        assertEquals(4 * ms, StickPacer.retryWaitNs(stick, neutral, 0, deadlineNs = 10 * ms, nowNs = 6 * ms))
    }

    @Test
    fun aStickReportIsStaleOnlyWhenANewerReportIsQueued() {
        assertTrue(StickPacer.isStale(stick, neutral, 1))
        assertFalse(StickPacer.isStale(stick, neutral, 0))
        assertFalse(StickPacer.isStale(buttonA, neutral, 3))
    }

    @Test
    fun theRetryWaitIsOverOncePastTheDeadline() {
        assertTrue(StickPacer.retryWaitNs(buttonA, neutral, 0, deadlineNs = 10 * ms, nowNs = 12 * ms) <= 0L)
    }

    private fun runButtonSend(stackReadyAtMs: Long): Pair<Boolean, Boolean> {
        var nowNs = 0L
        val startNs = 0L
        while (true) {
            if (nowNs >= stackReadyAtMs * ms) return true to false
            when (val decision = StickPacer.afterFailedSend(buttonA, neutral, 0, nowNs - startNs)) {
                is RetryDecision.After -> nowNs += decision.delayMs * ms
                is RetryDecision.GiveUp -> return false to decision.wasButtonChange
            }
        }
    }

    @Test
    fun aButtonPressSurvivesAStackThatIsNotReadyFor100Ms() {
        assertEquals(true to false, runButtonSend(stackReadyAtMs = 100))
    }

    @Test
    fun aButtonPressIsGivenUpAndReportedWhenTheStackStaysDownPastTheLimit() {
        assertEquals(false to true, runButtonSend(stackReadyAtMs = 400))
    }
}
