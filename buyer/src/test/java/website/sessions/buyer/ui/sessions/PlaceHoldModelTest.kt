package website.sessions.buyer.ui.sessions

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.data.PlaceHoldAnswer
import java.time.Instant
import kotlin.coroutines.coroutineContext

/** The same cases as the iOS `PlaceHoldModelTests.swift` and the web's `PlaceHoldModel.test.ts`. */
class PlaceHoldModelTest {
    private var now = Instant.parse("2026-10-23T19:00:00Z")
    private val answers = ArrayDeque<PlaceHoldAnswer?>()
    private val asked = mutableListOf<Int>()
    private var releases = 0

    /** Holds the next answer until completed. */
    private var gate: CompletableDeferred<Unit>? = null

    private fun held(places: Int, minutes: Long, scarce: Boolean = true) =
        PlaceHoldAnswer(PlaceHoldAnswer.Hold(places, now.plusSeconds(minutes * 60), scarce), null, null, now)

    private fun full(left: Int) = PlaceHoldAnswer(null, "FULL", left, now)

    /** Runs [block] against a model on its own scope, cancelled at the end so idle timers don't hang the test. */
    private fun withModel(
        sleep: suspend (Long) -> Unit = { awaitCancellation() },
        block: suspend CoroutineScope.(PlaceHoldModel) -> Unit,
    ) = runBlocking {
        val job = SupervisorJob()
        val scope = CoroutineScope(coroutineContext + job)
        val model = PlaceHoldModel(
            scope = scope,
            request = { places ->
                asked += places
                gate?.await()
                // As OkHttp does: a cancelled request has no answer.
                coroutineContext.ensureActive()
                answers.removeFirstOrNull()
            },
            sendRelease = { releases += 1 },
            clock = { now },
            sleep = sleep,
        )
        try {
            block(model)
        } finally {
            job.cancel()
        }
    }

    private suspend fun settle() = repeat(50) { yield() }

    @Test fun refusalSaysHowManyAreLeft() = withModel { model ->
        answers += full(3)
        assertEquals(PlaceHoldModel.TakeResult.Refused, model.take(4))
        assertEquals(3, model.state.value.refusedPlacesLeft)
        assertNull(model.state.value.countdown)
        model.clearRefusal()
        assertNull(model.state.value.refusedPlacesLeft)
    }

    @Test fun scarceHoldCountsDownBesidePay() = withModel { model ->
        answers += held(4, minutes = 10)
        assertEquals(PlaceHoldModel.TakeResult.Held, model.take(4))
        val countdown = model.state.value.countdown!!
        assertEquals(4, countdown.count)
        assertFalse(countdown.urgent)
        assertEquals(10, PlaceHoldModel.minutesLeft(countdown.remainingMillis))
    }

    @Test fun anOrdinaryClassShowsNoTimer() = withModel { model ->
        answers += held(1, minutes = 10, scarce = false)
        assertEquals(PlaceHoldModel.TakeResult.Held, model.take(1))
        assertNull(model.state.value.countdown)
    }

    @Test fun theLastMinuteIsSecondsAndUrgent() = withModel { model ->
        answers += held(2, minutes = 10)
        model.take(2)
        now = now.plusSeconds(9 * 60 + 15)
        model.tick()
        assertTrue(model.state.value.countdown!!.urgent)
        assertEquals("0:45", PlaceHoldModel.secondsLeft(45_000))
        assertEquals("1:00", PlaceHoldModel.secondsLeft(60_000))
        assertEquals("0:01", PlaceHoldModel.secondsLeft(1))
    }

    @Test fun expiryRenewsOnceThenEnds() = withModel { model ->
        answers += held(2, minutes = 10)
        model.take(2)

        answers += held(2, minutes = 10)
        now = now.plusSeconds(10 * 60 + 1)
        model.tick()
        settle()
        assertEquals(PlaceHoldEnding.Renewed, model.state.value.ending)
        assertEquals(listOf(2, 2), asked)
        assertNotNull(model.state.value.countdown)

        now = now.plusSeconds(10 * 60 + 1)
        model.tick()
        settle()
        assertEquals(PlaceHoldEnding.Spent, model.state.value.ending)
        assertEquals(listOf(2, 2), asked)
        assertNull(model.state.value.countdown)
        assertFalse(model.state.value.lost)
    }

    @Test fun renewalThatFindsFewerLeftSaysHowMany() = withModel { model ->
        answers += held(4, minutes = 10)
        model.take(4)
        answers += full(2)
        now = now.plusSeconds(10 * 60 + 1)
        model.tick()
        settle()
        assertEquals(PlaceHoldEnding.FewerLeft, model.state.value.ending)
        assertEquals(2, model.state.value.refusedPlacesLeft)
        assertTrue(model.state.value.lost)
    }

    @Test fun renewalThatFindsNoneIsSoldOut() = withModel { model ->
        answers += held(4, minutes = 10)
        model.take(4)
        answers += full(0)
        now = now.plusSeconds(10 * 60 + 1)
        model.tick()
        settle()
        assertEquals(PlaceHoldEnding.SoldOut, model.state.value.ending)
        assertEquals(0, model.state.value.refusedPlacesLeft)
    }

    @Test fun seatHoldsCountDownAndEndForPayToRecheck() = withModel { model ->
        model.setSeatHold(PlaceHoldModel.SeatHold(now.plusSeconds(300), 2))
        assertEquals(2, model.state.value.countdown?.count)
        assertTrue(model.state.value.countdown!!.seats)
        now = now.plusSeconds(301)
        model.tick()
        settle()
        assertEquals(PlaceHoldEnding.SeatsSpent, model.state.value.ending)
        assertTrue(asked.isEmpty())
    }

    @Test fun settlingStopsTheCountdownWhileThePaymentRuns() = withModel { model ->
        answers += held(2, minutes = 10)
        model.take(2)
        model.settle()
        assertNull(model.state.value.countdown)
    }

    @Test fun noAnswerInTimeLetsTheBuyerThrough() = withModel(sleep = { yield() }) { model ->
        gate = CompletableDeferred()
        answers += held(2, minutes = 10)
        assertEquals(PlaceHoldModel.TakeResult.Unknown, model.take(2))
        // The late hold is the order's to attach, not a countdown.
        gate!!.complete(Unit)
        settle()
        assertNull(model.state.value.hold)
    }

    @Test fun aHoldThatLandsAfterLeavingIsLetGo() = withModel { model ->
        gate = CompletableDeferred()
        answers += held(2, minutes = 10)
        val take = async { model.take(2) }
        settle()
        model.release()
        gate!!.complete(Unit)
        take.await()
        settle()
        // Once for leaving, once for the hold that landed after.
        assertEquals(2, releases)
        assertNull(model.state.value.countdown)
    }

    @Test fun whetherItShowsIsDecidedByTheFirstHold() = withModel { model ->
        answers += held(2, minutes = 10, scarce = false)
        model.take(2)
        answers += held(2, minutes = 10, scarce = true)
        model.take(2)
        assertNull(model.state.value.countdown)
    }

    @Test fun theCountdownFollowsTheServersClock() = withModel { model ->
        // The phone runs two minutes fast: the hold still has ten to go.
        val serverNow = now.minusSeconds(120)
        answers += PlaceHoldAnswer(PlaceHoldAnswer.Hold(1, serverNow.plusSeconds(600), true), null, null, serverNow)
        model.take(1)
        assertEquals(now.plusSeconds(600), model.state.value.hold?.expiresAt)
    }

    @Test fun theCountdownDrivesItselfToARenewalThenTheEnd() = withModel(
        // Each wait moves the clock on by what it waited, as time would.
        sleep = { millis -> now = now.plusMillis(millis); yield() },
    ) { model ->
        answers += held(2, minutes = 3)
        answers += held(2, minutes = 2)
        model.take(2)
        var sawUrgent = false
        repeat(5000) {
            if (model.state.value.countdown?.urgent == true) sawUrgent = true
            if (model.state.value.ending != PlaceHoldEnding.Spent) yield()
        }
        // It went to seconds and caution on its own, without a hand-fed tick.
        assertTrue(sawUrgent)
        assertEquals(PlaceHoldEnding.Spent, model.state.value.ending)
        assertEquals(listOf(2, 2), asked)
    }

    @Test fun aSettledHoldIsNeverRenewedUnderAPayment() = withModel { model ->
        answers += held(2, minutes = 10)
        model.take(2)
        model.settle()
        now = now.plusSeconds(11 * 60)
        model.tick()
        settle()
        assertEquals(listOf(2), asked)
        assertNull(model.state.value.ending)
    }

    @Test fun aLateHoldIsLeftForTheOrderAndNeverRenewed() = withModel(sleep = { yield() }) { model ->
        gate = CompletableDeferred()
        answers += held(2, minutes = 10)
        model.take(2)
        gate!!.complete(Unit)
        settle()
        assertEquals(0, releases)
        now = now.plusSeconds(11 * 60)
        model.tick()
        settle()
        assertEquals(listOf(2), asked)
    }

    @Test fun seatsHeldAfreshClearTheLastSeatEnding() = withModel { model ->
        model.setSeatHold(PlaceHoldModel.SeatHold(now.plusSeconds(60), 1))
        now = now.plusSeconds(61)
        model.tick()
        settle()
        assertEquals(PlaceHoldEnding.SeatsSpent, model.state.value.ending)
        model.setSeatHold(PlaceHoldModel.SeatHold(now.plusSeconds(600), 1))
        assertNull(model.state.value.ending)
        assertNotNull(model.state.value.countdown)
    }

    @Test fun theRenewalIsFixedAsItLands() = withModel { model ->
        answers += held(2, minutes = 10)
        model.take(2)
        answers += held(2, minutes = 10)
        now = now.plusSeconds(10 * 60 + 1)
        model.tick()
        settle()
        val renewedFor = model.state.value.renewedForMillis
        assertEquals(600_000L, renewedFor)
        now = now.plusSeconds(120)
        model.tick()
        assertEquals(renewedFor, model.state.value.renewedForMillis)
    }

    @Test fun aBusyServerLetsTheBuyerThrough() = withModel { model ->
        answers += PlaceHoldAnswer(null, "BUSY", null, now)
        assertEquals(PlaceHoldModel.TakeResult.Held, model.take(2))
        assertNull(model.state.value.refusedPlacesLeft)
    }

    @Test fun aRenewalWithNoAnswerEndsForPayToRecheck() = withModel { model ->
        answers += held(2, minutes = 10)
        answers += null
        model.take(2)
        now = now.plusSeconds(10 * 60 + 1)
        model.tick()
        settle()
        assertEquals(PlaceHoldEnding.Spent, model.state.value.ending)
        assertFalse(model.state.value.lost)
    }

    @Test fun minutesRoundUpThenSeconds() {
        assertEquals(10, PlaceHoldModel.minutesLeft(600_000))
        assertEquals(2, PlaceHoldModel.minutesLeft(61_000))
        assertEquals("0:45", PlaceHoldModel.secondsLeft(45_000))
    }

    @Test fun payRefusedForPlacesEndsSoldOutWithNothingCharged() = withModel { model ->
        answers += held(2, minutes = 10)
        model.take(2)
        assertNotNull(model.state.value.countdown)
        model.refusedAtPay(0)
        assertEquals(PlaceHoldEnding.SoldOut, model.state.value.ending)
        assertTrue(model.state.value.lost)
        assertNull(model.state.value.countdown)
        assertNull(model.state.value.refusedPlacesLeft)
    }

    @Test fun payRefusedForFewerSaysHowMany() = withModel { model ->
        model.refusedAtPay(2)
        assertEquals(PlaceHoldEnding.FewerLeft, model.state.value.ending)
        assertEquals(2, model.state.value.refusedPlacesLeft)
    }

    @Test fun aRenewalInFlightIsDroppedWhenPayIsRefused() = withModel(sleep = {}) { model ->
        answers += held(1, minutes = 1)
        model.take(1)
        gate = CompletableDeferred()
        answers += held(1, minutes = 10)
        now = now.plusSeconds(61)
        model.tick()
        settle()
        model.refusedAtPay(0)
        gate!!.complete(Unit)
        settle()
        assertEquals(PlaceHoldEnding.SoldOut, model.state.value.ending)
        assertNull(model.state.value.countdown)
    }

    @Test fun aHoldThatLandsAfterTheScreenIsGoneIsLetGo() = runBlocking {
        // As `onCleared` does: the screen's scope is cancelled before the release, and the hold
        // request runs on the scope that outlives it.
        val screen = SupervisorJob()
        val outliving = SupervisorJob()
        gate = CompletableDeferred()
        answers += held(2, minutes = 10)
        val model = PlaceHoldModel(
            scope = CoroutineScope(coroutineContext + screen),
            requestScope = CoroutineScope(coroutineContext + outliving),
            request = { places -> asked += places; gate?.await(); answers.removeFirstOrNull() },
            sendRelease = { releases += 1 },
            clock = { now },
            sleep = { awaitCancellation() },
        )
        val take = CoroutineScope(coroutineContext + screen).async { model.take(2) }
        settle()
        screen.cancel()
        model.release(CoroutineScope(coroutineContext + outliving))
        gate!!.complete(Unit)
        settle()
        // Once for leaving, once for the hold that landed after.
        assertEquals(2, releases)
        assertTrue(take.isCancelled)
        outliving.cancel()
    }
}
