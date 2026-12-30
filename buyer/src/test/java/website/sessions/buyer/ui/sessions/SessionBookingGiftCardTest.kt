package website.sessions.buyer.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.HeldGiftCardSplit
import website.sessions.buyer.data.HeldGiftCardTestServer
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.SpotHolderKeys
import website.sessions.buyer.data.TestMain
import website.sessions.buyer.ui.checkout.CheckoutCodeKind
import website.sessions.buyer.ui.checkout.CheckoutOutcome

/**
 * A gift card the buyer holds, on a session's checkout: the server's `GiftCardPaymentOption`,
 * drawn in its order and settled by its code, as the web's session sheet does.
 */
class SessionBookingGiftCardTest {
    private val main = TestMain()
    /** One store per model, so a test's second model is a new one rather than the first again. */
    private val stores = mutableListOf<ViewModelStore>()

    @Before fun setUp() = main.start()

    @After fun tearDown() {
        stores.forEach { it.clear() }
        main.stop()
    }

    private val giftCard = """{"__typename":"GiftCardPaymentOption","entitlement":{"id":"e-gift","balanceRemaining":5000,"giftCardCode":"TL3F-73JH-R4N2-32J4"}}"""
    private val pass = """{"__typename":"PassPaymentOption","creditCost":1,"entitlement":{"id":"e-pass","creditsRemaining":5},"pass":{"id":"p5","name":"5 Pack"}}"""
    private val card = """{"__typename":"CardPaymentOption"}"""

    private fun server(
        options: List<String>,
        paymentCollection: String = "automatic",
        waitlist: Boolean = false,
        soldOut: Boolean = false,
        /** The card pays part: checkout hands back a payment to confirm, then completes. */
        cardPaysPart: Boolean = false,
    ) = HeldGiftCardTestServer { name, variables ->
        when (name) {
            "SessionBooking" -> """
                {"me":{"managedChildren":[]},"services":null,
                 "session":{"id":"s1","name":null,"startAt":"2026-11-27T11:30:00Z","endAt":null,"status":"scheduled",
                  "price":4200,"availability":"${if (soldOut) "soldOut" else "open"}","admissionCount":0,"holdsPlaces":false,
                  "calendar":null,"location":null,
                  "activity":{"id":"a1","name":"Sunrise Flow","description":null,"stripePublishableKey":"pk_session","coverImage":null,
                              "business":{"id":"b","name":"Harbour Yoga","guestCheckoutEnabled":false},"registrationBlocks":[]},
                  "registration":{"status":"open","acceptsTips":true,"acceptsDonations":true,"paymentCollection":"$paymentCollection","maxTicketsPerOrder":null,"highDemand":false,
                                  "restrictions":{"individuals":{"allowed":true,"limit":12},"age":null},
                                  "waitlist":{"enabled":$waitlist,"automatic":false,"countVisibility":"visible"},
                                  "participants":{"mode":"both","guestDetails":"name"}},
                  "prices":[],
                  "myBooking":null,"myWaitlistBooking":null,"spotMap":null,
                  "paymentResolution":{"covered":false,"price":4200,"options":[${options.joinToString(",")}]}}}
            """.trimIndent()
            "PreviewSessionCheckout" -> {
                // One place a session item: priced at $42 each, no tax. WELCOME takes $5 off, the
                // OTHER-CODE gift card covers $10 and WHOLE-CODE up to $50, so all of it. As on the
                // server, `total` never takes a gift card off: `applied` says what it covers.
                val subtotal = 4200 * (variables["items"]?.jsonArray?.size ?: 1)
                val discount = if (variables.code("discountCode") == "WELCOME") 500 else 0
                val applied = listOfNotNull(
                    """{"kind":"discountCode","amount":500}""".takeIf { discount > 0 },
                    """{"kind":"giftCard","amount":1000}""".takeIf { variables.code("giftCardCode") == "OTHER-CODE" },
                    """{"kind":"giftCard","amount":${minOf(5000, subtotal - discount)}}""".takeIf { variables.code("giftCardCode") == "WHOLE-CODE" },
                ).joinToString(",")
                """{"previewCheckout":{"subtotal":$subtotal,"discountTotal":$discount,"taxTotal":0,"taxBreakdown":[],"tipTotal":0,"donationTotal":0,"total":${subtotal - discount},"taxCalculationId":"tax_1","applied":[$applied],"errors":[]}}"""
            }
            "RegisterForActivity" ->
                if (cardPaysPart) {
                    """{"checkout":{"purchase":{"id":"p-seat","status":"pending","bookings":[]},"checkoutSession":{"clientSecret":"pi_rest_secret","stripeAccountId":"acct_1"},"errors":[],"refusal":null,"placesLeft":null}}"""
                } else {
                    """{"checkout":{"purchase":{"id":"p-seat","status":"complete","bookings":[{"id":"bk1","status":"confirmed"}]},"checkoutSession":null,"errors":[],"refusal":null,"placesLeft":null}}"""
                }
            "CompleteCheckout" ->
                """{"completePurchase":{"purchase":{"id":"p-seat","status":"complete","bookings":[{"id":"bk1","status":"confirmed"}]},"errors":[]}}"""
            else -> null
        }
    }

    private fun model(server: HeldGiftCardTestServer): SessionBookingViewModel {
        val keys = mutableMapOf<String, String>()
        val vm = SessionBookingViewModel(SessionBookingRepository(server.client()), SpotHolderKeys({ keys[it] }, { k, v -> keys[k] = v }))
        val provided = ViewModelProvider(
            ViewModelStore().also { stores += it },
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = vm as T
            },
        )[SessionBookingViewModel::class.java]
        main.on { provided.load("s1") }
        main.eventually("the session loads") { provided.state.value != null }
        return provided
    }

    private val SessionBookingViewModel.s get() = state.value!!

    private fun kotlinx.serialization.json.JsonObject.code(name: String) =
        (this[name] as? kotlinx.serialization.json.JsonPrimitive)?.content

    @Test fun theGiftCardIsAGiftCardRowNotACreditAndIsChosenWhenNoPassLeads() {
        val vm = model(server(listOf(giftCard, card)))
        main.on {
            assertTrue(vm.s.detail.creditOptions.isEmpty())
            assertEquals("e-gift", vm.s.heldGiftCard?.id?.raw)
            assertTrue(vm.s.paysWithGiftCard)
            assertFalse(vm.s.paysByCard)
            // It covers the class: nothing is left for the card, and the tip rides only the card.
            assertEquals(HeldGiftCardSplit(covered = 4200, remainder = 0), vm.s.giftCardSplit)
            // The summary's gift card line.
            assertEquals(4200, vm.s.giftCardCovered)
            assertEquals(0, vm.s.amountDue)
            // The checkout reads as a free one: $0.00 on the bar, no card form.
            assertTrue(vm.s.giftCardPaysInFull)
            assertNull(vm.s.tipAmount)
        }
    }

    @Test fun aPassOrMembershipLeadsAndSpendsNoGiftCard() {
        val vm = model(server(listOf(pass, giftCard, card)))
        main.on {
            assertEquals("e-pass", vm.s.spendingCreditId?.raw)
            assertFalse(vm.s.paysWithGiftCard)
            // No gift card line while the pass pays.
            assertEquals(0, vm.s.giftCardCovered)
            // Still offered, second, for the buyer to pick.
            assertEquals("e-gift", vm.s.heldGiftCard?.id?.raw)
            vm.selectGiftCard()
            assertTrue(vm.s.paysWithGiftCard)
            assertNull(vm.s.spendingCreditId)
            vm.selectCredit(null)
            assertFalse(vm.s.paysWithGiftCard)
            assertTrue(vm.s.paysByCard)
        }
    }

    @Test fun bookingSpendsTheGiftCardByItsCodeAndTheCardSpendsNone() {
        val server = server(listOf(giftCard, card))
        val vm = model(server)
        main.on { vm.submit { _, _, _ -> CheckoutOutcome.Completed } }
        main.eventually("booked") { vm.s.booked }
        val checkout = server.calls("RegisterForActivity").single()
        assertEquals("TL3F-73JH-R4N2-32J4", checkout["giftCardCode"]?.jsonPrimitive?.content)
        val item = checkout["items"]!!.jsonArray.single().jsonObject["session"]!!.jsonObject
        assertNull(item["useEntitlement"])

        // Picking the card sends no gift card.
        val other = server(listOf(giftCard, card))
        val byCard = model(other)
        main.on {
            byCard.selectCredit(null)
            byCard.submit { _, _, _ -> CheckoutOutcome.Completed }
        }
        main.eventually("booked by card") { byCard.s.booked }
        assertNull(other.calls("RegisterForActivity").single()["giftCardCode"])
    }

    @Test fun aPartyItDoesNotCoverStillTakesItAndTheCardPaysTheRest() {
        val vm = model(server(listOf(giftCard, card)))
        main.on {
            vm.addPartyGuest(signedIn = true)
            assertEquals(2, vm.s.places)
            assertTrue(vm.s.paysWithGiftCard)
            assertEquals(HeldGiftCardSplit(covered = 5000, remainder = 3400), vm.s.giftCardSplit)
            assertEquals(5000, vm.s.giftCardCovered)
            assertEquals(3400, vm.s.amountDue)
            // Short of the order, the card is still charged the rest.
            assertFalse(vm.s.giftCardPaysInFull)
        }
    }

    @Test fun aGiftCardShortOfOnePlacePaysWhatItCanAndTheCardTheRest() {
        val short = giftCard.replace("\"balanceRemaining\":5000", "\"balanceRemaining\":1000")
        val server = server(listOf(short, card), cardPaysPart = true)
        val vm = model(server)
        main.on {
            assertEquals(1, vm.s.places)
            assertTrue(vm.s.paysWithGiftCard)
            // $42 against a $10 card: it pays $10, the card $32, and the bar says what the card is charged.
            assertEquals(HeldGiftCardSplit(covered = 1000, remainder = 3200), vm.s.giftCardSplit)
            assertEquals(3200, vm.s.amountDue)
            assertEquals(3200, vm.s.barAmount)
        }
        val presented = mutableListOf<String>()
        main.on {
            vm.submit { secret, _, _ ->
                presented += secret
                CheckoutOutcome.Completed
            }
        }
        main.eventually("booked") { vm.s.booked }
        // Spent by its code, and the card is asked for what it leaves.
        assertEquals("TL3F-73JH-R4N2-32J4", server.calls("RegisterForActivity").single()["giftCardCode"]?.jsonPrimitive?.content)
        assertEquals(listOf("pi_rest_secret"), presented)
    }

    @Test fun neverWhenPaymentIsCollectedLaterOrBesideADiscountCode() {
        val deferred = model(server(listOf(giftCard, card), paymentCollection = "manual"))
        main.on {
            assertTrue(deferred.s.detail.defersPayment)
            assertNull(deferred.s.heldGiftCard)
            assertFalse(deferred.s.paysWithGiftCard)
        }

        val vm = model(server(listOf(giftCard, card)))
        main.on { vm.selectCredit(null) }
        assertNull(main.onSuspending { vm.tryCode(CheckoutCodeKind.Discount, "WELCOME") })
        main.on {
            assertNull(vm.s.heldGiftCard)
            vm.removeCode(CheckoutCodeKind.Discount)
            assertEquals("e-gift", vm.s.heldGiftCard?.id?.raw)
        }
    }

    @Test fun aGiftCardCodeFromTheSheetStandsInForTheHeldCardUntilItIsPickedAgain() {
        val vm = model(server(listOf(giftCard, card)))
        main.on { assertTrue(vm.s.paysWithGiftCard) }
        assertNull(main.onSuspending { vm.tryCode(CheckoutCodeKind.GiftCard, "OTHER-CODE") })
        main.on {
            // The typed card replaces the held one; the held row stays, unpicked.
            assertEquals("OTHER-CODE", vm.s.giftCardCode)
            assertFalse(vm.s.paysWithGiftCard)
            assertEquals("e-gift", vm.s.heldGiftCard?.id?.raw)
            // Picking the held card again puts the typed code aside.
            vm.selectGiftCard()
            assertTrue(vm.s.paysWithGiftCard)
            assertEquals("", vm.s.giftCardCode)
        }
    }

    @Test fun aGiftCardCodeShortOfTheOrderLeavesTheRestDueOnTheBarAndTheSummary() {
        val vm = model(server(listOf(card)))
        assertNull(main.onSuspending { vm.tryCode(CheckoutCodeKind.GiftCard, "OTHER-CODE") })
        main.eventually("the code is priced") { vm.s.appliedGiftCardCredit > 0 }
        main.on {
            assertEquals(1000, vm.s.appliedGiftCardCredit)
            // The summary's gift card line: the typed code, with no held card picked.
            assertEquals(1000, vm.s.giftCardCovered)
            // The card is charged the rest, and the bar says so: never the order's $42.00.
            assertEquals(3200, vm.s.amountDue)
            assertFalse(vm.s.giftCardPaysInFull)
        }
    }

    @Test fun aGiftCardCodePayingItAllLeavesNothingDueAndTheBarOnTheTotal() {
        val vm = model(server(listOf(card)))
        assertNull(main.onSuspending { vm.tryCode(CheckoutCodeKind.GiftCard, "WHOLE-CODE") })
        main.eventually("the code is priced") { vm.s.appliedGiftCardCredit > 0 }
        main.on {
            assertEquals(4200, vm.s.appliedGiftCardCredit)
            assertEquals(4200, vm.s.giftCardCovered)
            assertEquals(0, vm.s.amountDue)
            // The checkout reads as a free one, as a held card's does: $0.00 on the bar.
            assertTrue(vm.s.giftCardPaysInFull)
        }
    }

    /**
     * The checkout's button says the amount, the bar never: "Pay | $42.00" by card, credits on a
     * pass ("Book | 1 credit"), and just "Book" when a gift card pays it all (#7001) or on the
     * waitlist. The web's `BookingPrimaryAction`.
     */
    @Test fun theButtonSaysWhatTheOrderComesTo() {
        val byCard = model(server(listOf(card)))
        main.on { assertEquals(PayButtonAmount.Money(4200), byCard.s.payButtonAmount) }

        val byPass = model(server(listOf(pass, card)))
        main.on {
            assertEquals("e-pass", byPass.s.spendingCreditId?.raw)
            assertEquals(PayButtonAmount.Credits(credits = 1, plus = 0), byPass.s.payButtonAmount)
            byPass.addPartyGuest(signedIn = true)
            assertEquals(PayButtonAmount.Credits(credits = 2, plus = 0), byPass.s.payButtonAmount)
        }

        val held = model(server(listOf(giftCard, card)))
        main.on {
            assertTrue(held.s.giftCardPaysInFull)
            assertEquals(PayButtonAmount.None, held.s.payButtonAmount)
            // Short of a party's order, the card pays the rest, and the button says it.
            held.addPartyGuest(signedIn = true)
            assertEquals(PayButtonAmount.Money(3400), held.s.payButtonAmount)
        }

        val typed = model(server(listOf(card)))
        assertNull(main.onSuspending { typed.tryCode(CheckoutCodeKind.GiftCard, "WHOLE-CODE") })
        main.eventually("the code is priced") { typed.s.appliedGiftCardCredit > 0 }
        main.on { assertEquals(PayButtonAmount.None, typed.s.payButtonAmount) }

        val waitlist = model(server(listOf(card), waitlist = true, soldOut = true))
        main.on {
            assertTrue(waitlist.s.joinsWaitlist)
            assertEquals(PayButtonAmount.None, waitlist.s.payButtonAmount)
        }
    }

    @Test fun neverOnAWaitlistJoin() {
        val vm = model(server(listOf(giftCard, card), waitlist = true, soldOut = true))
        main.on {
            assertTrue(vm.s.joinsWaitlist)
            assertNull(vm.s.heldGiftCard)
            assertFalse(vm.s.paysWithGiftCard)
        }
    }
}
