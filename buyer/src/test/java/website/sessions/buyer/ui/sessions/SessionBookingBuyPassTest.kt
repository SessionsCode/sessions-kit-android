package website.sessions.buyer.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.modules.SerializersModule
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.ShopValidity
import website.sessions.buyer.data.SpotHolderKeys
import website.sessions.buyer.R
import website.sessions.buyer.ui.checkout.CheckoutCodeKind
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.core.util.UiText
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant
import java.util.Collections
import java.util.concurrent.Executors

/**
 * "Buy a pass" at checkout — the web's `#buyPassEntitlement` and iOS's `buyPass`: the pass is
 * bought as its own order, then the place is booked with the credit it minted. The real
 * repository talks to [FakeServer].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionBookingBuyPassTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    /** A $42 class with three passes on offer; once [passBought], the intro pass is the buyer's. */
    private class FakeServer(
        /** How many `CompleteCheckout`s of the pass order fail before one goes through. */
        var passCompletionsToFail: Int = 0,
        /** How many `PreviewProductCheckout`s answer 503 before one goes through. */
        var passQuotesToFail: Int = 0,
        val acceptsTips: Boolean = true,
        /** Also offers a 30-day unlimited pass, and lets the buyer bring guests. */
        val unlimitedPass: Boolean = false,
        /** One place by card. Above the $99 intro offer, the checkout starts on buying it. */
        val sessionPrice: Int = 4200,
        /** `PreviewSessionCheckout`'s answer for the variables sent; by default none at all. */
        val sessionPreview: (JsonObject) -> String = { """{"data":null}""" },
    ) : Interceptor {
        val calls: MutableList<Pair<String, JsonObject>> = Collections.synchronizedList(mutableListOf())
        /** Each operation's document as sent, by name. */
        val documents: MutableMap<String, String> = Collections.synchronizedMap(mutableMapOf())
        @Volatile var passBought = false

        fun calls(name: String) = synchronized(calls) { calls.filter { it.first == name }.map { it.second } }

        private val options: String
            get() = if (passBought) {
                """[{"__typename":"PassPaymentOption","creditCost":1,"entitlement":{"id":"e-learn","creditsRemaining":5},"pass":{"id":"learn","name":"Intro to Yoga 5 Pack"}}]"""
            } else {
                """[{"__typename":"CardPaymentOption"},
                    {"__typename":"BuyPassPaymentOption",
                     "passes":[
                       {"id":"ten","name":"10 Class Package","price":39500,"effectivePrice":39500,"sessionCount":10,"stripePublishableKey":"pk_pass","purchaseRules":{"introOffer":false}},
                       {"id":"learn","name":"Intro to Yoga 5 Pack","price":12000,"effectivePrice":9900,"sessionCount":5,"stripePublishableKey":"pk_pass","purchaseRules":{"introOffer":true}},
                       {"id":"tiny","name":"Double Pass","price":5000,"effectivePrice":5000,"sessionCount":1,"stripePublishableKey":"pk_pass","purchaseRules":{"introOffer":false}}$unlimited
                     ],
                     "passCreditCosts":[{"passId":"ten","creditCost":1},{"passId":"learn","creditCost":1},{"passId":"tiny","creditCost":2}]}]"""
            }

        private val unlimited: String
            get() = if (!unlimitedPass) "" else
                """,{"id":"month","name":"30 days unlimited","price":12000,"effectivePrice":12000,"sessionCount":null,"stripePublishableKey":"pk_pass","purchaseRules":{"introOffer":false},"expiration":{"after":{"value":30,"unit":"days"},"at":null}}"""

        private val booking: String
            get() = """
                {"data":{"me":{"managedChildren":[]},"services":null,
                 "session":{"id":"s1","name":null,"startAt":"2026-11-27T11:30:00Z","endAt":null,"status":"scheduled",
                  "price":$sessionPrice,"availability":"open","admissionCount":0,"holdsPlaces":false,
                  "calendar":null,"location":null,
                  "activity":{"id":"a1","name":"Sunrise Flow","description":null,"stripePublishableKey":"pk_session","coverImage":null,
                              "business":{"id":"b","name":"Harbour Yoga Downtown","guestCheckoutEnabled":false},"registrationBlocks":[]},
                  "registration":{"status":"open","acceptsTips":$acceptsTips,"acceptsDonations":true,"maxTicketsPerOrder":null,"highDemand":false,
                                  "restrictions":{"individuals":{"allowed":true,"limit":12},"age":null},
                                  "waitlist":{"enabled":false,"automatic":false,"countVisibility":"visible"},
                                  "participants":{"mode":"${if (unlimitedPass) "both" else "self"}","guestDetails":"name"}},
                  "prices":[],
                  "myBooking":null,"myWaitlistBooking":null,"spotMap":null,
                  "paymentResolution":{"covered":false,"price":$sessionPrice,"options":$options}}}}
            """.trimIndent()

        override fun intercept(chain: Interceptor.Chain): Response {
            val body = Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
            val request = Json.parseToJsonElement(body).jsonObject
            val name = request["operationName"]?.jsonPrimitive?.content.orEmpty()
            val variables = request["variables"] as? JsonObject ?: JsonObject(emptyMap())
            calls += name to variables
            request["query"]?.jsonPrimitive?.content?.let { documents[name] = it }
            if (name == "PreviewProductCheckout" && passQuotesToFail > 0) {
                passQuotesToFail--
                return Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("Service Unavailable")
                    .body("".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            val payload = when (name) {
                "SessionBooking" -> booking
                "PreviewProductCheckout" ->
                    """{"data":{"previewCheckout":{"subtotal":9900,"discountTotal":0,"taxTotal":1287,"taxBreakdown":[{"jurisdiction":"HST","amount":1287}],"total":11187,"taxCalculationId":"tax_pass","applied":[],"errors":[]}}}"""
                "PurchaseProduct" ->
                    """{"data":{"checkout":{"purchase":{"id":"p-pass","status":"pending","bookings":[]},"checkoutSession":{"clientSecret":"pi_pass_secret","stripeAccountId":"acct_1"},"errors":[]}}}"""
                "CompleteCheckout" -> {
                    val purchase = variables["purchase"]?.jsonPrimitive?.content
                    if (purchase == "p-pass" && passCompletionsToFail > 0) {
                        passCompletionsToFail--
                        """{"data":{"completePurchase":{"purchase":null,"errors":[{"field":null,"message":"Try again"}]}}}"""
                    } else {
                        if (purchase == "p-pass") passBought = true
                        """{"data":{"completePurchase":{"purchase":{"id":"$purchase","status":"complete","bookings":[]},"errors":[]}}}"""
                    }
                }
                "RegisterForActivity" ->
                    """{"data":{"checkout":{"purchase":{"id":"p-seat","status":"complete","bookings":[{"id":"bk1","status":"confirmed"}]},"checkoutSession":null,"errors":[],"refusal":null,"placesLeft":null}}}"""
                "PreviewSessionCheckout" -> sessionPreview(variables)
                else -> """{"data":null}"""
            }
            return Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("")
                .body(payload.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private val mainThread = Executors.newSingleThreadExecutor()
    private val main = mainThread.asCoroutineDispatcher()
    private val store = ViewModelStore()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
        mainThread.shutdown()
    }

    private fun <T> onMain(block: () -> T): T = runBlocking(main) { block() }

    private fun <T> onMainSuspending(block: suspend () -> T): T = runBlocking(main) { block() }

    private fun eventually(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "never: $what" }
            Thread.sleep(10)
        }
    }

    private fun model(server: FakeServer): SessionBookingViewModel {
        val client = GraphQlClient(
            endpoint = "https://example.test/api/graphql",
            httpClient = OkHttpClient.Builder().addInterceptor(server).build(),
            json = json,
            tokenProvider = { null },
        )
        val keys = mutableMapOf<String, String>()
        val vm = SessionBookingViewModel(SessionBookingRepository(client), SpotHolderKeys({ keys[it] }, { k, v -> keys[k] = v }))
        val provided = ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = vm as T
            },
        )[SessionBookingViewModel::class.java]
        onMain { provided.load("s1") }
        eventually("the session loads") { provided.state.value != null }
        return provided
    }

    private val SessionBookingViewModel.s get() = state.value!!

    /** What Stripe was asked to confirm, by publishable key; every payment succeeds. */
    private val confirmed = Collections.synchronizedList(mutableListOf<Pair<String, String?>>())
    private val pay: suspend (String, String?, String?) -> CheckoutOutcome = { secret, _, key ->
        confirmed += secret to key
        CheckoutOutcome.Completed
    }

    @Test fun passesThatCoverThePartyAreOfferedIntroOffersFirst() {
        val vm = model(FakeServer())
        onMain {
            // The two-credit pass holds one credit: it can't pay for a place.
            assertEquals(listOf("learn", "ten"), vm.s.buyablePasses.map { it.id.raw })
            assertTrue(vm.s.buyablePasses.first().introOffer)
            assertEquals(9900, vm.s.buyablePasses.first().effectivePrice)
        }
    }

    @Test fun anUnlimitedPassIsOfferedToOneAndDroppedOnceTheyBringAGuest() {
        val server = FakeServer(unlimitedPass = true)
        val vm = model(server)
        // Asked for the party the sheet opens with, or the server leaves unlimited passes out.
        assertTrue(server.documents["SessionBooking"].orEmpty().contains("paymentResolution(forGuest: \$forGuest, places: 1)"))
        onMain {
            val month = vm.s.buyablePasses.single { it.id.raw == "month" }
            assertEquals(ShopValidity(30, "days"), month.validity)
            vm.selectBuyPass(month.id)
            assertEquals("month", vm.s.buyingPass?.id?.raw)
            // It covers its holder's own place only: a guest takes it off the table.
            vm.addPartyGuest(signedIn = true)
            assertEquals(2, vm.s.places)
            assertTrue(vm.s.buyablePasses.none { it.id.raw == "month" })
            assertNull(vm.s.buyingPass)
        }
    }

    @Test fun aBuyerWithNothingToSpendStartsOnTheIntroOffer() {
        // A $120 class: the $99 intro offer costs less than the card, so it is picked.
        val server = FakeServer(sessionPrice = 12000)
        val vm = model(server)
        // The first pass, an intro offer, is picked and priced: the web's default too.
        eventually("the intro offer is priced") { onMain { vm.s.buyingPassQuote != null } }
        onMain {
            assertEquals("learn", vm.s.buyingPass?.id?.raw)
            assertFalse(vm.s.paysByCard)
            assertEquals(11187, vm.s.amountDue)
            // A buyer who picks the card keeps it, even when the session reloads.
            vm.selectCredit(null)
            assertTrue(vm.s.paysByCard)
        }
    }

    @Test fun anIntroOfferDearerThanTheClassLeavesTheBuyerOnTheCard() {
        // The $99 intro offer for a $42 class: never bought for the buyer unasked.
        val vm = model(FakeServer())
        onMain {
            assertEquals("learn", vm.s.buyablePasses.first().id.raw)
            assertNull(vm.s.buyingPass)
            assertTrue(vm.s.paysByCard)
        }
    }

    @Test fun aFailedPassQuoteIsAskedForAgain() {
        val server = FakeServer(passQuotesToFail = 1, sessionPrice = 12000)
        val vm = model(server)
        // The first quote answers 503; a second, a second later, prices the pass with its tax
        // rather than leaving the $99 list price on Pay until the buyer picks it again.
        eventually("the intro offer is priced") { onMain { vm.s.buyingPassQuote != null } }
        onMain {
            assertEquals("learn", vm.s.buyingPass?.id?.raw)
            assertEquals(11187, vm.s.amountDue)
        }
        assertEquals(2, server.calls("PreviewProductCheckout").size)
    }

    @Test fun aPassThatCoversTheClassIsTheDefaultAndTheBarSaysFree() {
        // The buyer already holds the 5 pack: the session page says "Included".
        val vm = model(FakeServer().apply { passBought = true })
        onMain {
            assertEquals("e-learn", vm.s.spendingCreditId?.raw)
            assertNull(vm.s.buyingPass)
            assertEquals(4200, vm.s.subtotal)
            // Nothing is due — and the bar says Free, never the $42 list price, and still opens
            // the order summary.
            assertEquals(0, vm.s.amountDue)
            assertTrue(vm.s.opensOrderSummary)
            assertEquals(0, vm.s.barAmount)
            // Paying by card instead, the bar says the price.
            vm.selectCredit(null)
            assertEquals(4200, vm.s.barAmount)
        }
    }

    @Test fun pickingAPassPricesItAndDropsTheCardsAddOns() {
        val server = FakeServer(sessionPreview = codePreview())
        val vm = model(server)
        onMain {
            // On the card first, where the tip and codes ride.
            vm.selectCredit(null)
            vm.selectTip(18)
        }
        assertNull(onMainSuspending { vm.tryCode(CheckoutCodeKind.Discount, "WELCOME") })
        onMain {
            assertEquals("WELCOME", vm.s.discountCode)
            vm.selectBuyPass(Id("learn"))
        }
        eventually("the pass is priced") { onMain { vm.s.buyingPassQuote != null } }
        onMain {
            assertFalse(vm.s.paysByCard)
            assertNull(vm.s.tipAmount)
            assertFalse(vm.s.showsDonation)
            assertEquals(11187, vm.s.amountDue)
            // Back to the card: the pass is put back.
            vm.selectCredit(null)
            assertNull(vm.s.buyingPass)
            assertTrue(vm.s.paysByCard)
        }
        assertEquals("learn", server.calls("PreviewProductCheckout").last()["items"]!!.jsonArray.single()
            .jsonObject["product"]!!.jsonObject["id"]!!.jsonPrimitive.content)
        // The card's code never rides the pass's order.
        assertTrue(server.calls("PreviewProductCheckout").none { "WELCOME" in it.toString() })
    }

    // region Codes

    /** A $42 preview, with each code's credit and the errors [errorsFor] names for these variables. */
    private fun codePreview(
        credits: (JsonObject) -> List<Pair<String, Int>> = { vars ->
            listOfNotNull(
                vars.code("discountCode")?.takeIf { it == "WELCOME" || it == "SPRING" }?.let { "discountCode" to 500 },
                vars.code("giftCardCode")?.takeIf { it == "CARD" }?.let { "giftCard" to 1000 },
            )
        },
        errorsFor: (JsonObject) -> List<Pair<String?, String>> = { emptyList() },
    ): (JsonObject) -> String = { vars ->
        val applied = credits(vars)
        val discount = applied.firstOrNull { it.first == "discountCode" }?.second ?: 0
        val appliedJson = applied.joinToString(",") { (kind, amount) -> """{"kind":"$kind","amount":$amount}""" }
        val errorsJson = errorsFor(vars).joinToString(",") { (field, message) ->
            """{"field":${field?.let { "\"$.$it\"" } ?: "null"},"message":"$message"}"""
        }
        """{"data":{"previewCheckout":{"subtotal":4200,"discountTotal":$discount,"taxTotal":0,"taxBreakdown":[],"tipTotal":0,"donationTotal":0,"total":${4200 - discount},"taxCalculationId":null,"applied":[$appliedJson],"errors":[$errorsJson]}}}"""
    }

    private fun JsonObject.code(name: String) = (this[name] as? kotlinx.serialization.json.JsonPrimitive)?.content

    @Test fun aCreditedCodeAppliesAndIsSent() {
        val server = FakeServer(sessionPreview = codePreview())
        val vm = model(server)
        onMain { vm.selectCredit(null) }
        assertNull(onMainSuspending { vm.tryCode(CheckoutCodeKind.Discount, "SPRING") })
        onMain { assertEquals("SPRING", vm.s.discountCode) }
        // The order is re-priced with it, and books with it.
        eventually("re-priced with the code") { onMain { vm.s.quote?.discountTotal == 500 } }
        assertEquals("SPRING", server.calls("PreviewSessionCheckout").last().code("discountCode"))
        onMain { vm.submit(pay) }
        eventually("checked out") { server.calls("RegisterForActivity").isNotEmpty() }
        assertEquals("SPRING", server.calls("RegisterForActivity").single().code("discountCode"))
    }

    @Test fun aRefusedCodeIsNotSentAndSaysOnlyItsOwnFieldsReason() {
        val server = FakeServer(
            sessionPreview = codePreview(
                errorsFor = { vars ->
                    if (vars.code("discountCode") == "OLD") {
                        listOf("giftCardCode" to "That gift card is empty.", "discountCode" to "That code has expired.")
                    } else if (vars.code("discountCode") == "FULL") {
                        listOf(null to "This session is full.")
                    } else {
                        emptyList()
                    }
                },
            ),
        )
        val vm = model(server)
        onMain { vm.selectCredit(null) }
        val refusal = onMainSuspending { vm.tryCode(CheckoutCodeKind.Discount, "OLD") }
        assertEquals(UiText.Raw("That code has expired."), refusal)
        // Another input's refusal isn't the code's: ours instead.
        val other = onMainSuspending { vm.tryCode(CheckoutCodeKind.Discount, "FULL") }
        assertEquals(R.string.checkout_discount_invalid, (other as UiText.Res).id)
        onMain { assertEquals("", vm.s.discountCode) }
        // Neither stuck: a later price check sends no code.
        val before = server.calls("PreviewSessionCheckout").size
        onMain { vm.requote() }
        eventually("re-priced") { server.calls("PreviewSessionCheckout").size > before }
        assertNull(server.calls("PreviewSessionCheckout").last().code("discountCode"))
    }

    @Test fun anotherFieldsErrorNeverRefusesACreditedCode() {
        // The applied discount has since hit its cap; the gift card still covers $10.
        val server = FakeServer(
            sessionPreview = codePreview(
                errorsFor = { vars ->
                    if (vars.code("discountCode") == "WELCOME") listOf("discountCode" to "This code has reached its limit.") else emptyList()
                },
            ),
        )
        val vm = model(server)
        onMain { vm.selectCredit(null) }
        // Credited, though the same preview refuses it: the cap lands with the next code.
        assertNull(onMainSuspending { vm.tryCode(CheckoutCodeKind.Discount, "WELCOME") })
        assertNull(onMainSuspending { vm.tryCode(CheckoutCodeKind.GiftCard, "CARD") })
        onMain {
            assertEquals("WELCOME", vm.s.discountCode)
            assertEquals("CARD", vm.s.giftCardCode)
        }
    }

    @Test fun removingACodeClearsItAndRePrices() {
        val server = FakeServer(sessionPreview = codePreview())
        val vm = model(server)
        onMain { vm.selectCredit(null) }
        assertNull(onMainSuspending { vm.tryCode(CheckoutCodeKind.GiftCard, "CARD") })
        eventually("re-priced with the card") { onMain { vm.s.quote?.giftCardTotal == 1000 } }
        val before = server.calls("PreviewSessionCheckout").size
        onMain { vm.removeCode(CheckoutCodeKind.GiftCard) }
        onMain { assertEquals("", vm.s.giftCardCode) }
        eventually("re-priced without it") { onMain { vm.s.quote?.giftCardTotal == 0 } }
        assertTrue(server.calls("PreviewSessionCheckout").size > before)
        assertNull(server.calls("PreviewSessionCheckout").last().code("giftCardCode"))
    }

    // endregion

    @Test fun bookingBuysThePassThenBooksThePlaceWithIt() {
        val server = FakeServer()
        val vm = model(server)
        onMain { vm.selectBuyPass(Id("learn")) }
        eventually("the pass is priced") { onMain { vm.s.buyingPassQuote != null } }
        onMain { vm.submit(pay) }
        eventually("booked") { onMain { vm.s.booked } }

        // The pass is charged on its own key, then the place is booked with the credit it minted.
        assertEquals(listOf("pi_pass_secret" to "pk_pass"), confirmed.toList())
        val mint = server.calls("PurchaseProduct").single()
        assertEquals("tax_pass", mint["taxCalculationId"]!!.jsonPrimitive.content)
        val seat = server.calls("RegisterForActivity").single()["items"]!!.jsonArray.single().jsonObject["session"]!!.jsonObject
        assertEquals("e-learn", seat["useEntitlement"]!!.jsonPrimitive.content)
    }

    @Test fun aPassPaidForButNotFulfilledIsNeverChargedAgain() {
        val server = FakeServer(passCompletionsToFail = 1)
        val vm = model(server)
        onMain { vm.selectBuyPass(Id("learn")) }
        onMain { vm.submit(pay) }
        eventually("the first try fails") { onMain { !vm.s.submitting && vm.s.error != null } }
        assertFalse(vm.s.booked)

        onMain { vm.submit(pay) }
        eventually("booked") { onMain { vm.s.booked } }
        // One mint, one charge; the retry only completed the paid order.
        assertEquals(1, server.calls("PurchaseProduct").size)
        assertEquals(1, confirmed.size)
        assertEquals(2, server.calls("CompleteCheckout").count { it["purchase"]!!.jsonPrimitive.content == "p-pass" })
    }
}
