package website.sessions.buyer.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id

/** [addPlaces]: a paid addition is minted and charged once, however fulfilment fails. */
class AddPlacesTest {
    private val purchase = Id("gid://Sessions/Purchase/1")
    private val needsPayment = SeatAddition.NeedsPayment("secret", "acct", purchase)

    /** Records what each step was asked to do, so a retry can be checked. */
    private class Calls {
        var adds = 0
        var payments = 0
        var completes = 0
        var remembered: Id? = null
    }

    private suspend fun run(
        calls: Calls,
        complete: suspend (Id) -> String?,
        publishableKey: String? = "pk_test",
        add: SeatAddition = needsPayment,
    ) = addPlaces(
        paidPurchase = calls.remembered,
        publishableKey = publishableKey,
        add = { calls.adds++; add },
        pay = { _, _, _ -> calls.payments++; true },
        complete = { calls.completes++; complete(it) },
        remember = { calls.remembered = it },
    )

    @Test
    fun `a fulfilment that throws keeps the purchase, and the retry only completes it`() = runBlocking {
        val calls = Calls()
        val thrown = runCatching { run(calls, complete = { error("network") }) }
        assertTrue(thrown.isFailure)
        assertEquals(purchase, calls.remembered)

        val retry = run(calls, complete = { null })

        assertEquals(PlacesAdded.Added(), retry)
        assertEquals(1, calls.adds)
        assertEquals(1, calls.payments)
        assertEquals(2, calls.completes)
        assertNull(calls.remembered)
    }

    @Test
    fun `a refused fulfilment keeps the purchase for the retry`() = runBlocking {
        val calls = Calls()
        val first = run(calls, complete = { "Session is full" })
        assertEquals(PlacesAdded.Failed("Session is full"), first)
        assertEquals(purchase, calls.remembered)

        run(calls, complete = { null })
        assertEquals(1, calls.adds)
        assertEquals(1, calls.payments)
    }

    @Test
    fun `an order that owes money with no card key says payments are unavailable`() = runBlocking {
        val calls = Calls()
        val outcome = run(calls, complete = { null }, publishableKey = null)
        assertEquals(PlacesAdded.PaymentsUnavailable, outcome)
        assertEquals(0, calls.payments)
        assertEquals(0, calls.completes)
    }

    @Test
    fun `free places are added without paying or completing`() = runBlocking {
        val calls = Calls()
        val outcome = run(calls, complete = { null }, add = SeatAddition.Added())
        assertEquals(PlacesAdded.Added(), outcome)
        assertEquals(0, calls.payments)
        assertEquals(0, calls.completes)
    }

    @Test
    fun `places the server gave back first are reported, so the sheet doesn't give them back again`() = runBlocking {
        val calls = Calls()
        assertEquals(PlacesAdded.Added(released = 1), run(calls, complete = { null }, add = SeatAddition.Added(released = 1)))
        assertEquals(
            PlacesAdded.Failed("Session is full", released = 1),
            run(calls, complete = { null }, add = SeatAddition.Failed("Session is full", released = 1)),
        )
        assertEquals(0, calls.payments)
    }
}
