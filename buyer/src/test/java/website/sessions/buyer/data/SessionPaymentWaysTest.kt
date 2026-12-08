package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant

/**
 * The price row's "Use your 10-class pass (4 left)" and "Passes available" read the session's own
 * `paymentResolution`: the viewer's first pass or membership, and whether a pass is for sale.
 */
class SessionPaymentWaysTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    private fun detail(resolution: String) = json.decodeFromString(
        SessionDetailDto.serializer(),
        """{"id":"s1","name":"Flow","startAt":"2026-11-20T00:00:00Z","cost":2500,
           "activity":{"id":"a1","name":"Flow","price":2500},"paymentResolution":$resolution}""",
    ).toDetail()

    @Test fun namesTheViewersOwnPassAndWhatItHasLeft() {
        val d = detail(
            """{"covered":true,"cost":2500,"passesForSale":true,"options":[
                 {"__typename":"PassPaymentOption","purchase":{"id":"e1","sessionsRemaining":4},
                  "pass":{"id":"p1","name":"10-class pass","sessionCount":10}},
                 {"__typename":"CardPaymentOption"}]}""",
        )
        assertEquals(PaymentCredit("10-class pass", 4, isMembership = false), d.credit)
        assertTrue(d.passesForSale)
    }

    @Test fun aSignedOutViewerLearnsPassesAreForSaleFromTheServer() {
        val d = detail("""{"covered":false,"cost":2500,"passesForSale":true,"options":[{"__typename":"CardPaymentOption"}]}""")
        assertNull(d.credit)
        assertTrue(d.passesForSale)
    }

    @Test fun nothingButMoneyLeavesThePlainPrice() {
        val d = detail("""{"covered":false,"cost":2500,"options":[{"__typename":"CardPaymentOption"}]}""")
        assertNull(d.credit)
        assertFalse(d.passesForSale)
    }

    @Test fun aMembershipIsToldApartForItsTile() {
        val d = detail(
            """{"covered":true,"cost":2500,"options":[
                 {"__typename":"MembershipPaymentOption","purchase":{"id":"e2"},
                  "membership":{"id":"m1","name":"Unlimited"}}]}""",
        )
        assertEquals(PaymentCredit("Unlimited", null, isMembership = true), d.credit)
    }

    /** The price row's "Per person" / "Per player" / "Per ticket": the web vocabulary's admission. */
    @Test fun thePriceIsPerWhatOneAdmissionIsCalled() {
        assertEquals(PriceUnit.Person, priceUnit(type = "yoga", structure = "class"))
        assertEquals(PriceUnit.Ticket, priceUnit(type = "performance.concert", structure = "session"))
        assertEquals(PriceUnit.Player, priceUnit(type = "soccer", structure = "league"))
    }

    /** The booked step's payment card: a refund comes off what was paid, and is said under it. */
    @Test fun thePaymentCardTakesARefundOffWhatWasPaid() {
        val payment = BookingPayment.of(
            orders = listOf(
                BookingPayment.Order(total = 5000, balanceDue = 0, fundings = listOf("payment" to 5000), refunded = 2000),
                BookingPayment.Order(total = 2500, balanceDue = 1000, fundings = listOf("payment" to 1500)),
            ),
            credit = BookingPayment.Credit(BookingPayment.Credit.Kind.Pass, "10-class pass"),
            hasItems = true,
        )
        val lines = payment.chipLines { "$" + "%.2f".format(it / 100.0) }
        assertEquals(listOf("credit", "paid"), lines.map { it.id })
        assertEquals(BookedPaymentChipLine.Method.Pass, lines[0].method)
        assertEquals("$45.00", lines[1].amount)
        assertEquals(2, lines[1].detail.size)
    }

    @Test fun aWriteOffIsNeverPaidAndAnUnpaidBalanceIsPayLater() {
        val waived = BookingPayment.of(
            orders = listOf(BookingPayment.Order(total = 2500, balanceDue = 0, fundings = listOf("waived" to 2500))),
            credit = null,
            hasItems = true,
        )
        assertTrue(waived.chipLines { "$it" }.isEmpty())
        val later = BookingPayment.of(
            orders = listOf(BookingPayment.Order(total = 2500, balanceDue = 2500, fundings = emptyList())),
            credit = null,
            hasItems = true,
        )
        assertEquals(listOf("later"), later.chipLines { "$it" }.map { it.id })
    }
}
