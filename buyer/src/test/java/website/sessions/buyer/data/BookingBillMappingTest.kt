package website.sessions.buyer.data

import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.BookingBill
import website.sessions.core.model.InstantIso8601Serializer
import website.sessions.core.model.SeatAdditionBill

/**
 * The session page's bill as it is read off the wire: the viewer's own booking carries its orders'
 * lines and the session they were booked on, a guest's place carries none (the web bills only the
 * viewer's booking), and an order read without its lines adds nothing.
 */
class BookingBillMappingTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    private val purchase = """{"id":"o1","status":"completed","total":5462,"taxTotal":712,
        "taxBreakdown":[{"jurisdiction":"GST","amount":238,"ratePartsPerMillion":50000}],
        "items":[{"id":"i1","name":"Table of 4","quantity":4,"unitAmount":1250,"feeAmount":250,
                  "feeName":"Booking fee","entitlementCreditAmount":0,
                  "price":{"id":"p1","quantityStep":4},"session":{"id":"s1"}}]}"""

    private fun detail() = json.decodeFromString(
        SessionDetailDto.serializer(),
        """{"id":"s1","name":"Night","startAt":"2026-12-25T03:00:00Z","cost":4500,
           "activity":{"id":"a1","name":"Night","price":4500},
           "myBooking":{"id":"b1","status":"confirmed","purchase":$purchase,
                        "laterPurchases":[{"id":"o2","status":"completed","total":0}]},
           "myGuestBookings":[{"id":"g1","status":"confirmed","participant":{"id":"u2","name":"Sam"},
                               "purchase":$purchase}]}""",
    ).toDetail()

    @Test fun theViewersOwnBookingCarriesItsLinesAndSession() {
        val payment = detail().myBooking!!.payment!!
        assertEquals("s1", payment.sessionId)
        // The later order was read without its lines, so only the first is billed.
        val order = payment.billOrders.single()
        assertEquals(5462, order.total)
        assertEquals(712, order.taxTotal)
        assertEquals(listOf(SeatAdditionBill.TaxLine("GST", 238, 50_000)), order.taxBreakdown)
        assertEquals(
            BookingBill.Order.Item(
                id = "i1",
                name = "Table of 4",
                quantity = 4,
                unitAmount = 1250,
                feeAmount = 250,
                feeName = "Booking fee",
                quantityStep = 4,
                sessionId = "s1",
            ),
            order.items.single(),
        )
    }

    @Test fun aGuestsPlaceHasNoBill() {
        val guest = detail().guests.single().payment!!
        assertTrue(guest.billOrders.isEmpty())
        assertEquals(null, guest.sessionId)
    }
}
