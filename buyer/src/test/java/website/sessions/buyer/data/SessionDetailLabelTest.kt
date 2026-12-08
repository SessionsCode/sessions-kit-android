package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant

/** The session sheet's pinned action reads "Get tickets" only for a session that sells ticket types. */
class SessionDetailLabelTest {
    /** The app's own `Json` settings, from `AppContainer`. */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    private fun detail(prices: String) = json.decodeFromString(
        SessionDetailDto.serializer(),
        """{"id":"s1","name":"Opening night","startAt":"2026-11-20T00:00:00Z","cost":2500,"prices":$prices,
           "activity":{"id":"a1","name":"Show","price":2500}}""",
    ).toDetail()

    /**
     * VELVET. // MIDNIGHT: Last Call $45 + $2.50 on sale, a group ticket at $36 + $1 each in fives, and a
     * sold-out tier the server marks off sale. The quote is Last Call's, never the group's $37.
     */
    @Test fun aGroupRateNeverLeadsWhileASingleTicketIsOnSale() {
        val d = detail(
            """[{"selection":"chosen","onSale":false,"effectiveAmount":3100},
               {"selection":"chosen","onSale":true,"effectiveAmount":4750},
               {"selection":"chosen","onSale":true,"effectiveAmount":3700,"quantityStep":5}]""",
        )
        assertEquals(TicketPriceQuote(4750, 4750, setSize = null), d.price.ticketQuote)
    }

    @Test fun onlySetsOnSaleQuotesEachPersonWithTheSetSize() {
        val d = detail("""[{"selection":"chosen","onSale":true,"effectiveAmount":3700,"quantityStep":5},{"selection":"chosen","onSale":true,"effectiveAmount":4200,"quantityStep":2}]""")
        assertEquals(TicketPriceQuote(3700, 4200, setSize = 5), d.price.ticketQuote)
        assertNull(TicketPriceQuote.of(emptyList()))
    }

    @Test fun aBuyerPickedTicketTypeSellsTickets() {
        val d = detail("""[{"selection":"chosen","onSale":true,"effectiveAmount":3500},{"selection":"automatic","onSale":true,"effectiveAmount":2500}]""")
        assertTrue(d.price.sellsTickets)
    }

    private fun activity(body: String) = json.decodeFromString(
        SessionDetailDto.serializer(),
        """{"id":"s1","startAt":"2026-11-20T00:00:00Z","activity":{"id":"a1","name":"Wheels",$body}}""",
    ).toDetail()

    @Test fun aShowLinksToItsWholeRun() {
        assertEquals(
            SessionOtherDates.Performances(Id("a1"), "Wheels"),
            activity(""""type":"performance.theater"""").otherDates,
        )
    }

    @Test fun aRepeatingClassLinksToItsPage() {
        assertEquals(
            SessionOtherDates.Dates("Wheels", "https://go.example/wheels"),
            activity(""""type":"fitness.spin","isRecurring":true,"url":{"go":"https://go.example/wheels"}""").otherDates,
        )
    }

    @Test fun aOneOffClassLinksNowhere() {
        assertNull(activity(""""type":"fitness.spin","isRecurring":false,"url":{"go":"https://go.example/wheels"}""").otherDates)
        // Repeating, but with nowhere to send the buyer.
        assertNull(activity(""""type":"fitness.spin","isRecurring":true""").otherDates)
        // An activity that doesn't say what it is isn't called a show.
        assertNull(activity(""""isRecurring":false""").otherDates)
    }

    @Test fun aSessionWithNoPricesBooks() {
        assertFalse(detail("[]").price.sellsTickets)
    }

    @Test fun onlyAutomaticPricesBook() {
        assertFalse(detail("""[{"selection":"automatic","onSale":true,"effectiveAmount":2000}]""").price.sellsTickets)
    }

    @Test fun aTicketTypeOffSaleDoesNotSellTickets() {
        assertFalse(detail("""[{"selection":"chosen","onSale":false,"effectiveAmount":3500}]""").price.sellsTickets)
    }

    /** The instructor chip's role line reads the assignment's role, as the web's staff row does. */
    @Test fun anInstructorCarriesTheirRoleOnTheSession() {
        val d = json.decodeFromString(
            SessionDetailDto.serializer(),
            """{"id":"s1","startAt":"2026-11-20T00:00:00Z","staff":[{"id":"as1","role":"instructor.lead",
               "staffMember":{"id":"m1","name":{"full":"Lucy Hua"},"pronouns":"she/her"}}]}""",
        ).toDetail()
        assertEquals("instructor.lead", d.instructors.single().role)
        assertEquals("she/her", d.instructors.single().pronouns)
    }
}
