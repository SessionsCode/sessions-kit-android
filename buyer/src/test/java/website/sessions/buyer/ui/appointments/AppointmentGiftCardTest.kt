package website.sessions.buyer.ui.appointments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.AppointmentsRepository
import website.sessions.buyer.data.BookingSlot
import website.sessions.buyer.data.HeldGiftCardSplit
import website.sessions.buyer.data.HeldGiftCardTestServer
import website.sessions.buyer.data.TestMain
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.core.model.Id
import java.time.Instant

/**
 * A gift card the buyer holds, on an appointment's checkout: chosen by default even when it pays
 * only part, sent as `giftCardCode` to the preview and to checkout, and never on a booking billed later.
 */
class AppointmentGiftCardTest {
    private val main = TestMain()
    /** One store per model, so a test's second model is a new one rather than the first again. */
    private val stores = mutableListOf<ViewModelStore>()

    @Before fun setUp() = main.start()

    @After fun tearDown() {
        stores.forEach { it.clear() }
        main.stop()
    }

    private fun server(balance: Int = 4000, paymentCollection: String = "automatic", withPass: Boolean = false) =
        HeldGiftCardTestServer { name, _ ->
            when (name) {
                "BusinessBookableActivities" -> """
                    {"services":null,"business":{"id":"b","name":"Harbour Physio","guestCheckoutEnabled":false,
                     "bookableActivities":[{"id":"a1","name":"Massage","stripePublishableKey":"pk_test_1","bookingMode":"instant",
                       "registration":{"acceptsTips":true,"paymentCollection":"$paymentCollection"},
                       "slotIncrementMinutes":30,"minIncrements":2,"bookingPricePerIncrement":3000,"bookingPricingMode":"duration",
                       "bookingPaymentResolution":{"price":6000,"covered":false,"options":[${
                           if (withPass) """{"__typename":"PassPaymentOption","creditCost":1,"entitlement":{"id":"e-pass","creditsRemaining":5},"pass":{"id":"p","name":"5 Pack"}}""" else ""
                       }]}}]}}
                """.trimIndent()
                "BookingActivitySlots" -> """{"bookingActivitySlots":[],"next":null}"""
                "HeldGiftCards" -> HeldGiftCardTestServer.heldGiftCards(balance)
                "PreviewAppointmentCheckout" ->
                    """{"previewCheckout":{"subtotal":6000,"discountTotal":0,"taxTotal":0,"taxBreakdown":[],"tipTotal":0,"total":6000,"taxCalculationId":"tax_1","errors":[]}}"""
                "AppointmentCheckout" ->
                    """{"checkout":{"purchase":{"id":"p1","status":"pending","bookings":[]},"checkoutSession":{"clientSecret":"pi_secret","stripeAccountId":"acct"},"errors":[]}}"""
                "CompleteAppointmentPurchase" -> """{"completePurchase":{"purchase":{"id":"p1","status":"complete","bookings":[]},"errors":[]}}"""
                else -> null
            }
        }

    private fun model(server: HeldGiftCardTestServer): AppointmentBookingViewModel {
        val vm = AppointmentBookingViewModel(AppointmentsRepository(server.client()))
        val provided = ViewModelProvider(
            ViewModelStore().also { stores += it },
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = vm as T
            },
        )[AppointmentBookingViewModel::class.java]
        main.on { provided.load("harbour", "a1") }
        main.eventually("the activity loads") { provided.state.value != null }
        val start = Instant.now().plusSeconds(86_400)
        main.on {
            provided.selectSlot(BookingSlot(start, start.plusSeconds(3_600), null, null))
            provided.loadHeldGiftCards()
        }
        main.eventually("the gift cards load") { provided.state.value!!.heldGiftCards.isNotEmpty() }
        return provided
    }

    private val AppointmentBookingViewModel.s get() = state.value!!

    @Test fun aHeldCardShortOfTheTotalIsChosenAndTheCardPaysTheRest() {
        val server = server(balance = 4000)
        val vm = model(server)
        main.on {
            assertTrue(vm.s.paysWithGiftCard)
            assertEquals(HeldGiftCardSplit(covered = 4000, remainder = 2000), vm.s.giftCardSplit)
            assertEquals(2000, vm.s.amountDue)
        }
        // The preview is priced with its code.
        main.eventually("priced with the gift card") {
            server.calls("PreviewAppointmentCheckout").any { it["giftCardCode"]?.jsonPrimitive?.content == "TL3F-73JH-R4N2-32J4" }
        }
        var charged = false
        main.on { vm.submit { _, _ -> charged = true; CheckoutOutcome.Completed } }
        main.eventually("booked") { vm.s.booked }
        assertTrue(charged)
        assertEquals("TL3F-73JH-R4N2-32J4", server.calls("AppointmentCheckout").single()["giftCardCode"]?.jsonPrimitive?.content)
    }

    @Test fun pickingTheCardOrAPassSpendsNoGiftCard() {
        val server = server(withPass = true)
        val vm = model(server)
        main.on {
            vm.selectCredit(Id("e-pass"))
            assertFalse(vm.s.paysWithGiftCard)
            vm.selectGiftCard()
            assertTrue(vm.s.paysWithGiftCard)
            assertNull(vm.s.creditId)
            vm.selectCredit(null)
            assertFalse(vm.s.paysWithGiftCard)
            vm.submit { _, _ -> CheckoutOutcome.Completed }
        }
        main.eventually("booked") { vm.s.booked }
        assertNull(server.calls("AppointmentCheckout").single()["giftCardCode"])
    }

    @Test fun neverOnABookingBilledLater() {
        val vm = model(server(paymentCollection = "manual"))
        main.on {
            assertTrue(vm.s.activity.defersPayment)
            assertNull(vm.s.heldGiftCard)
            assertFalse(vm.s.paysWithGiftCard)
            assertEquals(6000, vm.s.amountDue)
        }
    }
}
