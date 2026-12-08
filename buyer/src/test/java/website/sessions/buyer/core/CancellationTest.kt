package website.sessions.buyer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.util.suspendRunCatching
import kotlin.coroutines.cancellation.CancellationException

/** A cancelled load must keep propagating, never become an error state. */
class CancellationTest {
    @Test(expected = CancellationException::class)
    fun rethrowsCancellation() {
        CancellationException("left the screen").rethrowIfCancellation()
    }

    @Test fun letsAnyOtherErrorThrough() {
        IllegalStateException("boom").rethrowIfCancellation()
    }

    @Test(expected = CancellationException::class)
    fun suspendRunCatchingRethrowsCancellation() {
        suspendRunCatching<Unit> { throw CancellationException("left the screen") }
    }

    @Test fun suspendRunCatchingCapturesFailures() {
        val result = suspendRunCatching<Int> { error("boom") }
        assertTrue(result.isFailure)
        assertEquals(2, suspendRunCatching { 1 + 1 }.getOrThrow())
    }
}
