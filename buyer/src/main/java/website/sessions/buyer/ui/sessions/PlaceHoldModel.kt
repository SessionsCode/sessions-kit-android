package website.sessions.buyer.ui.sessions

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import website.sessions.buyer.data.PlaceHoldAnswer
import java.time.Duration
import java.time.Instant
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** How a hold that ran out while the buyer was still checking out was settled. */
enum class PlaceHoldEnding {
    /** Held again for another window. */
    Renewed,

    /** The places went to somebody else meanwhile. Pay can't help. */
    SoldOut,

    /** Fewer are left than the hold had — [PlaceHoldModel.State.refusedPlacesLeft] says how many. A smaller order can help. */
    FewerLeft,

    /** No more renewals; Pay re-checks before charging. */
    Spent,

    /** An assigned-seat hold ran out; Pay re-checks before charging. */
    SeatsSpent,
}

/**
 * The general-admission hold a checkout takes as the buyer continues to pay, and the countdown it
 * shows — the web's and iOS's `PlaceHoldModel`.
 *
 * The hold itself is taken on every capped checkout and is cheap; the notice shows only when the
 * server says places are scarce, decided once as the hold is taken, so an ordinary class never shows
 * a sales-tactic timer and a notice never appears halfway through checkout. Assigned seats are always
 * scarce: those particular seats are the buyer's only while they are held.
 *
 * When the hold runs out with the screen still open it is taken again once — the server caps one
 * hold at twenty minutes — and how that went is [State.ending].
 */
class PlaceHoldModel(
    private val scope: CoroutineScope,
    /**
     * Where the hold requests and a late hold's release run: it outlives [scope] (the screen's), so a
     * buyer who backs out while a hold is on its way still has it let go when it lands.
     */
    private val requestScope: CoroutineScope = scope,
    private val request: suspend (places: Int) -> PlaceHoldAnswer?,
    private val sendRelease: suspend () -> Unit,
    private val clock: () -> Instant = Instant::now,
    private val sleep: suspend (millis: Long) -> Unit = { delay(it) },
) {
    /** [windowMillis]: how long the server held it for, start to lapse. */
    data class Hold(val places: Int, val expiresAt: Instant, val scarce: Boolean, val windowMillis: Long = 600_000)

    /** [windowMillis]: the map's hold length. */
    data class SeatHold(val expiresAt: Instant, val count: Int, val windowMillis: Long = 600_000)

    /** What the countdown beside Pay follows: places this model took, or seats. */
    data class Countdown(val seats: Boolean, val count: Int, val expiresAt: Instant, val remainingMillis: Long, val windowMillis: Long) {
        /** Caution, and seconds, in the last minute. */
        val urgent: Boolean get() = remainingMillis <= LAST_MINUTE_MS

        /** The share of the hold left at [at], 0–1, for the ring. */
        fun left(at: Instant): Float =
            (Duration.between(at, expiresAt).toMillis().toFloat() / max(1L, windowMillis)).coerceIn(0f, 1f)
    }

    data class State(
        /** Continue is waiting on the hold. */
        val holding: Boolean = false,
        /** The most the buyer could have, when Continue was refused — 0 when none. */
        val refusedPlacesLeft: Int? = null,
        val ending: PlaceHoldEnding? = null,
        val hold: Hold? = null,
        val seatHold: SeatHold? = null,
        val settled: Boolean = false,
        val now: Instant = Instant.EPOCH,
        /** How long the renewal gave, fixed as it landed, so what is said about it never ticks. */
        val renewedForMillis: Long = 0,
    ) {
        /** The hold the countdown follows — places this model took (when scarce), or seats — however long is left. */
        internal val target: Countdown?
            get() {
                if (settled) return null
                return when {
                    hold != null -> if (hold.scarce) {
                        Countdown(false, hold.places, hold.expiresAt, Duration.between(now, hold.expiresAt).toMillis(), hold.windowMillis)
                    } else {
                        null
                    }
                    seatHold != null && seatHold.count > 0 ->
                        Countdown(true, seatHold.count, seatHold.expiresAt, Duration.between(now, seatHold.expiresAt).toMillis(), seatHold.windowMillis)
                    else -> null
                }
            }

        /** The countdown beside Pay, or null when there is nothing worth saying. */
        val countdown: Countdown? get() = target?.takeIf { it.remainingMillis > 0 }

        /** The hold was lost to the choices under it: nothing on the checkout can be completed. */
        val lost: Boolean get() = ending == PlaceHoldEnding.SoldOut || ending == PlaceHoldEnding.FewerLeft
    }

    enum class TakeResult { Held, Refused, Unknown }

    private val _state = MutableStateFlow(State(now = clock()))
    val state: StateFlow<State> = _state.asStateFlow()

    private var timer: Job? = null
    private var renewed = false

    /**
     * Bumped whenever an answer still in flight stops mattering: Continue gave up waiting on it, or
     * the screen let go of the places. An answer from an older generation is dropped rather than
     * starting a countdown mid-payment or holding places for a buyer who has left.
     */
    private var generation = 0

    /** The generation [release] last ended, to let go of a late hold. */
    private var releasedGeneration = -1

    /**
     * Whether the notice shows, decided by the first hold and kept: a notice that appears halfway
     * through checkout — or vanishes on a renewal — reads as alarm rather than information.
     */
    private var scarce: Boolean? = null

    /** Hold [places] before the buyer moves on to pay. */
    suspend fun take(places: Int, timeoutMillis: Long = HOLD_TIMEOUT_MS): TakeResult {
        if (places < 1) return TakeResult.Unknown
        // A fresh hold supersedes how the last one ended.
        _state.update { it.copy(holding = true, refusedPlacesLeft = null, ending = null, settled = false) }
        try {
            val answer = CompletableDeferred<Outcome>()
            requestScope.launch { answer.complete(hold(places)) }
            val timeout = scope.launch { sleep(timeoutMillis) }
            val outcome = select {
                answer.onAwait { it }
                timeout.onJoin { null }
            }
            timeout.cancel()
            if (outcome == null) {
                // Too late to matter: a hold that lands now is the order's to attach at checkout, not
                // a countdown to start under the form. The request keeps going; its answer is judged
                // by `generation` when it lands.
                generation += 1
                return TakeResult.Unknown
            }
            val result = (outcome as? Outcome.Answered)?.answer ?: return TakeResult.Unknown
            if (result.refusal == "FULL") {
                _state.update { it.copy(refusedPlacesLeft = result.placesLeft ?: 0) }
                return TakeResult.Refused
            }
            return TakeResult.Held
        } finally {
            _state.update { it.copy(holding = false) }
        }
    }

    /** Forget a refusal the buyer has moved on from. */
    fun clearRefusal() = _state.update { it.copy(refusedPlacesLeft = null) }

    /** Let go of the places — the buyer left. Best-effort, and on [releaseScope] since the screen's own is going. */
    fun release(releaseScope: CoroutineScope = scope) {
        reset()
        generation += 1
        releasedGeneration = generation
        releaseScope.launch { runCatching { sendRelease() } }
    }

    /**
     * Pay was refused because the places went to somebody else — the hold lapsed first, or a rival's
     * order outran it. Nothing was charged: the order was turned away before any card was asked for.
     * It ends the way a refused renewal does, so the checkout says so and Pay stands down.
     * [placesLeft] is the most the buyer could have instead.
     */
    fun refusedAtPay(placesLeft: Int) {
        timer?.cancel()
        // A hold or renewal still on its way answers a question this one closed.
        generation++
        val left = maxOf(0, placesLeft)
        // No countdown under a lost order, seats' included.
        _state.update {
            it.copy(
                hold = null,
                settled = true,
                refusedPlacesLeft = left.takeIf { l -> l > 0 },
                ending = if (left > 0) PlaceHoldEnding.FewerLeft else PlaceHoldEnding.SoldOut,
            )
        }
    }

    /**
     * The order has been minted and the buyer is paying: the server gave its hold a full payment
     * window as it took the order, so the countdown stops rather than running out (and renewing)
     * under a payment in progress.
     */
    fun settle() {
        timer?.cancel()
        _state.update { it.copy(settled = true) }
    }

    /** When the assigned seats this checkout holds lapse, and how many; null when it holds none. */
    fun setSeatHold(seatHold: SeatHold?) {
        if (_state.value.seatHold == seatHold) return
        _state.update { current ->
            // Seats held afresh: the last seat hold's ending no longer applies.
            val fresh = seatHold != null && seatHold.expiresAt.isAfter(clock())
            current.copy(seatHold = seatHold, ending = current.ending.takeUnless { fresh && it == PlaceHoldEnding.SeatsSpent })
        }
        tick()
    }

    /**
     * Keep the countdown honest: tick once a minute, every second in the last minute. Call again when
     * the app comes back to the foreground.
     */
    fun tick() {
        timer?.cancel()
        _state.update { it.copy(now = clock()) }
        val target = _state.value.target ?: return
        schedule(target.remainingMillis, target.seats)
    }

    private fun schedule(remaining: Long, seats: Boolean) {
        if (remaining <= 0) {
            // Not `timer`: the renewal's own hold ticks, and must not cancel the request it waits on.
            timer = null
            scope.launch { expired(seats) }
            return
        }
        val wait = if (remaining > LAST_MINUTE_MS) {
            // The next time the minute count changes, or the last-minute line.
            min(remaining - LAST_MINUTE_MS, ((remaining - 1) % 60_000) + 1)
        } else {
            ((remaining - 1) % 1000) + 1
        }
        timer = scope.launch {
            sleep(wait)
            tick()
        }
    }

    private suspend fun expired(seats: Boolean) {
        if (seats) {
            _state.update { it.copy(ending = PlaceHoldEnding.SeatsSpent) }
            return
        }
        val previous = _state.value.hold ?: return
        _state.update { it.copy(hold = null) }
        if (renewed) {
            _state.update { it.copy(ending = PlaceHoldEnding.Spent) }
            return
        }
        // Once, while the buyer is still here.
        renewed = true
        val outcome = hold(previous.places)
        if (outcome !is Outcome.Answered) return
        val answer = outcome.answer
        val renewed = _state.value.hold
        val ending = when {
            answer?.hold != null && renewed != null -> {
                _state.update { it.copy(renewedForMillis = Duration.between(clock(), renewed.expiresAt).toMillis()) }
                PlaceHoldEnding.Renewed
            }
            answer?.refusal == "FULL" -> {
                // Some may still be left, just fewer than the hold had: say how many, and the way back
                // lowers the order to them.
                val left = answer.placesLeft ?: 0
                // None left is said too, so the tickets screen still says it sold out after "Change your order".
                _state.update { it.copy(refusedPlacesLeft = left) }
                if (left > 0) PlaceHoldEnding.FewerLeft else PlaceHoldEnding.SoldOut
            }
            else -> PlaceHoldEnding.Spent
        }
        _state.update { it.copy(ending = ending) }
    }

    private sealed interface Outcome {
        /** The screen let go (or Continue gave up) while it was on its way. */
        data object Stale : Outcome

        /** Null when the server didn't answer or answered with errors. */
        data class Answered(val answer: PlaceHoldAnswer?) : Outcome
    }

    private suspend fun hold(places: Int): Outcome {
        val generation = this.generation
        val sentAt = clock()
        val answer = runCatching { request(places) }.getOrNull()
        if (generation != this.generation) {
            // The screen let go while this hold was on its way, and nothing has held since: the
            // release may have reached the server first, so let go of what this answer took.
            if (answer?.hold != null && releasedGeneration == this.generation) {
                requestScope.launch { runCatching { sendRelease() } }
            }
            return Outcome.Stale
        }
        if (answer == null || answer.failed) return Outcome.Answered(null)
        answer.hold?.let { held ->
            // Count down on this device's clock, corrected by how far it is from the server's — a
            // phone's clock drifts, the server's is the hold's.
            val receivedAt = clock()
            val midpoint = sentAt.plusMillis(Duration.between(sentAt, receivedAt).toMillis() / 2)
            val offset = Duration.between(midpoint, answer.serverTime)
            val scarce = this.scarce ?: held.scarce
            this.scarce = scarce
            val window = Duration.between(answer.serverTime, held.expiresAt).toMillis()
            _state.update { it.copy(hold = Hold(held.places, held.expiresAt.minus(offset), scarce, window), ending = null) }
            tick()
        }
        return Outcome.Answered(answer)
    }

    private fun reset() {
        timer?.cancel()
        renewed = false
        scarce = null
        _state.update { it.copy(hold = null, ending = null, refusedPlacesLeft = null, settled = false) }
    }

    companion object {
        /**
         * How long Continue waits on the hold before letting the buyer through anyway. A hold that
         * doesn't answer is not a refusal — `checkout` holds again before it charges. The web's
         * figure: a cold Worker took 4.3 s.
         */
        const val HOLD_TIMEOUT_MS = 6_000L

        /** From here the countdown says seconds, and the notice turns caution. */
        const val LAST_MINUTE_MS = 60_000L

        /** Whole minutes left, rounded up: "9 minutes" until the last one. */
        fun minutesLeft(remainingMillis: Long): Int = ceil(remainingMillis / 60_000.0).toInt()

        /** "0:45" in the last minute — never "0:60". */
        fun secondsLeft(remainingMillis: Long): String {
            val seconds = max(0, ceil(remainingMillis / 1000.0).toInt())
            return "%d:%02d".format(seconds / 60, seconds % 60)
        }
    }
}
