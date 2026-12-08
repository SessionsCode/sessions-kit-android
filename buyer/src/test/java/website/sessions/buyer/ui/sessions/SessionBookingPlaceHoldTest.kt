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
import kotlinx.serialization.json.int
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
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.model.AdmissionAge
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.SpotHolderKeys
import java.time.Instant
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The booking screen's half of a capped session's place hold — the same cases as the iOS
 * `SessionBookingPlaceHoldTests.swift`. The real repository talks to [FakeServer]; the view model's
 * Main is one real thread, so the hold's timeout and the quote's debounce run as they do on a phone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionBookingPlaceHoldTest {
    /** The app's own `Json` settings, from `AppContainer`. */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    /**
     * A general-admission show — capped ([holdsPlaces]) or not, seated or sold out onto its
     * waitlist — and the way it answers `HoldSessionPlaces`. A [gate] holds that answer until
     * opened. Records what the view model sent.
     */
    private class FakeServer(
        val holdsPlaces: Boolean = true,
        val seated: Boolean = false,
        val soldOutToWaitlist: Boolean = false,
        val prices: List<String> = listOf("adult"),
        /** `placesLeft` on a `FULL` refusal, or null to hold whatever is asked. */
        val refusedPlacesLeft: Int? = null,
        val gate: CountDownLatch? = null,
        /** `registration.participants.mode`: `both` lets a signed-in buyer bring guests. */
        val participantsMode: String = "self",
    ) : Interceptor {
        val calls: MutableList<Pair<String, JsonObject>> = Collections.synchronizedList(mutableListOf())

        fun calls(name: String) = synchronized(calls) { calls.filter { it.first == name }.map { it.second } }

        private val booking: String
            get() {
                val types = prices.joinToString(",") { id ->
                    """{"id":"$id","selection":"chosen","name":"${id.replaceFirstChar(Char::uppercase)}","description":null,"amount":3400,"effectiveAmount":null,"feeAmount":null,"feeEntitlementPolicy":null,"maxPerOrder":null,"available":null,"onSale":true}"""
                }
                val spotMap = if (seated) {
                    """{"map":{"id":"m1","name":"Riverside Hall","holdSeconds":600,"stage":null,
                        "sections":[{"id":"sec1","name":"Floor","assignment":"assigned","capacity":null,"priceCents":null,"priceLabel":null,"sortOrder":0}]},
                       "sections":[{"section":{"id":"sec1"},"available":4,"total":4,"priceCents":null}],
                       "viewerHeldSpotIds":[],"viewerSpotIds":[],"viewerHoldExpiresAt":null,"availableSpotCount":4}"""
                } else {
                    "null"
                }
                return """
                    {"data":{"me":{"managedChildren":[]},"services":null,
                     "session":{"id":"s1","name":null,"startAt":"2026-10-25T23:30:00Z","endAt":null,"status":"scheduled",
                      "price":3400,"availability":"${if (soldOutToWaitlist) "soldOut" else "open"}","admissionCount":0,"holdsPlaces":$holdsPlaces,
                      "calendar":null,"location":null,
                      "activity":{"id":"a1","name":"The Lighthouse Keeper","description":null,"stripePublishableKey":"pk_test","coverImage":null,
                                  "business":{"id":"b","name":"Riverside","guestCheckoutEnabled":false},"registrationBlocks":[]},
                      "registration":{"status":"open","acceptsTips":false,"maxTicketsPerOrder":null,"highDemand":false,
                                      "restrictions":{"individuals":{"allowed":true,"limit":200},"age":null},
                                      "waitlist":{"enabled":$soldOutToWaitlist,"automatic":false,"countVisibility":"visible"},
                                      "participants":{"mode":"$participantsMode","guestDetails":"name"}},
                      "prices":[$types],
                      "myBooking":null,"myWaitlistBooking":null,"spotMap":$spotMap,
                      "paymentResolution":{"covered":false,"price":3400,"options":[]}}}}
                """.trimIndent()
            }

        private fun hold(places: Int) = refusedPlacesLeft?.let {
            """{"data":{"holdSessionPlaces":{"hold":null,"refusal":"FULL","placesLeft":$it,"serverTime":"2026-10-25T20:00:00Z","errors":[]}}}"""
        } ?: """{"data":{"holdSessionPlaces":{"hold":{"places":$places,"expiresAt":"2099-01-01T00:00:00Z","scarce":false},"refusal":null,"placesLeft":null,"serverTime":"2026-10-25T20:00:00Z","errors":[]}}}"""

        override fun intercept(chain: Interceptor.Chain): Response {
            val body = Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
            val request = Json.parseToJsonElement(body).jsonObject
            val name = request["operationName"]?.jsonPrimitive?.content.orEmpty()
            val variables = request["variables"] as? JsonObject ?: JsonObject(emptyMap())
            calls += name to variables
            val payload = when (name) {
                "SessionBooking" -> booking
                "HoldSessionPlaces" -> {
                    gate?.await(5, TimeUnit.SECONDS)
                    hold(variables["places"]!!.jsonPrimitive.int)
                }
                "ReleaseSessionPlaces" -> """{"data":{"releaseSessionPlaces":{"errors":[]}}}"""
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

    /** Runs [block] on the view model's Main thread, as a tap would. */
    private fun <T> onMain(block: () -> T): T = runBlocking(main) { block() }

    /** Waits, in real time, for what the view model does on its own. */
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
        // Through a store, so clearing it runs `onCleared` as leaving the screen does.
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

    private fun SessionBookingViewModel.quantity(id: String) = s.tickets.types.first { it.id == Id(id) }.let(s.tickets::quantity)

    private fun SessionBookingViewModel.order(vararg quantities: Pair<String, Int>) = onMain {
        for ((id, count) in quantities) {
            val type = s.tickets.types.first { it.id == Id(id) }
            while (s.tickets.quantity(type) < count) increment(type)
            while (s.tickets.quantity(type) > count) decrement(type)
        }
    }

    /** Continue, and whether it opened the checkout once the hold settled. */
    private fun SessionBookingViewModel.continueAndWait(): Boolean {
        var opened = false
        onMain { continueToCheckout { opened = true } }
        // The hold runs on Main after this: settled once it opened the checkout or was refused.
        eventually("Continue settles") { onMain { opened || placeHold.state.value.refusedPlacesLeft != null } }
        return onMain { opened }
    }

    private fun FakeServer.holdsAsked() = calls("HoldSessionPlaces").map { it["places"]!!.jsonPrimitive.int }

    @Test fun aPartyHoldsAPlaceAPersonOnceEveryGuestIsNamed() {
        val server = FakeServer(prices = emptyList(), participantsMode = "both")
        val vm = model(server)
        onMain {
            // Booking for someone else needs an account to manage it from.
            assertFalse(vm.s.canAddPartyGuest(signedIn = false))
            assertTrue(vm.s.canAddPartyGuest(signedIn = true))
            vm.addPartyGuest(signedIn = true)
            assertEquals(2, vm.s.places)
            assertEquals(6800, vm.s.subtotal)
            // The business asks for a name.
            assertFalse(vm.s.partyComplete)
            assertFalse(vm.s.canSubmit)
            vm.setPartyGuestName(vm.s.partyGuests.single().key, "Robin Ash")
            assertTrue(vm.s.partyComplete)
        }

        assertTrue(vm.continueAndWait())
        assertEquals(listOf(2), server.holdsAsked())

        onMain {
            vm.removePartyGuest(vm.s.partyGuests.single().key)
            assertEquals(1, vm.s.places)
        }
    }

    @Test fun aSelfOnlySessionTakesNoGuests() {
        val vm = model(FakeServer(prices = emptyList()))
        onMain {
            assertFalse(vm.s.canAddPartyGuest(signedIn = true))
            vm.addPartyGuest(signedIn = true)
            assertTrue(vm.s.partyGuests.isEmpty())
        }
    }

    /** A door age rule: Pay looks and is disabled until its box is ticked, as on iPhone. */
    @Test fun payWaitsForTheAgeRuleToBeTicked() {
        val vm = model(FakeServer(prices = emptyList()))
        onMain {
            assertTrue(vm.s.canSubmit)
            val ruled = vm.s.copy(detail = vm.s.detail.copy(admissionAge = AdmissionAge.Minimum(20)))
            assertFalse(ruled.ageRuleReady)
            assertFalse(ruled.canSubmit)
            assertTrue(ruled.copy(ageRuleAccepted = true).canSubmit)
        }
    }

    @Test fun aRefusalLowersAOneTypeOrderToWhatIsLeft() {
        val server = FakeServer(refusedPlacesLeft = 2)
        val vm = model(server)
        vm.order("adult" to 4)

        assertFalse(vm.continueAndWait())

        assertEquals(listOf(4), server.holdsAsked())
        onMain {
            assertEquals(2, vm.quantity("adult"))
            assertTrue(vm.s.placesAdjusted)
        }
        assertEquals(2, vm.placeHold.state.value.refusedPlacesLeft)
    }

    @Test fun aRefusalLeavesATwoTypeOrderToTheBuyer() {
        val server = FakeServer(prices = listOf("adult", "student"), refusedPlacesLeft = 2)
        val vm = model(server)
        vm.order("adult" to 2, "student" to 2)

        assertFalse(vm.continueAndWait())

        assertEquals(listOf(4), server.holdsAsked())
        onMain {
            assertEquals(2, vm.quantity("adult"))
            assertEquals(2, vm.quantity("student"))
            assertFalse(vm.s.placesAdjusted)
        }
        assertEquals(2, vm.placeHold.state.value.refusedPlacesLeft)
    }

    @Test fun moreLeftThanChosenNeverRaisesTheOrder() {
        val vm = model(FakeServer(refusedPlacesLeft = 5))
        vm.order("adult" to 3)

        assertFalse(vm.continueAndWait())

        onMain {
            assertEquals(3, vm.quantity("adult"))
            assertFalse(vm.s.placesAdjusted)
        }
    }

    @Test fun aRefusalThatLandsAfterTheOrderChangedIsDropped() {
        val gate = CountDownLatch(1)
        val server = FakeServer(refusedPlacesLeft = 2, gate = gate)
        val vm = model(server)
        vm.order("adult" to 4)

        var opened = false
        onMain { vm.continueToCheckout { opened = true } }
        eventually("the hold is sent") { server.calls("HoldSessionPlaces").isNotEmpty() }
        assertTrue(vm.placeHold.state.value.holding)
        vm.order("adult" to 3)
        gate.countDown()
        eventually("Continue settles") { onMain { !vm.placeHold.state.value.holding } }

        onMain {
            assertFalse(opened)
            assertNull(vm.placeHold.state.value.refusedPlacesLeft)
            assertEquals(3, vm.quantity("adult"))
            assertFalse(vm.s.placesAdjusted)
        }
    }

    @Test fun aSeatedSessionHoldsNoPlacesAtContinue() {
        val server = FakeServer(seated = true)
        val vm = model(server)
        assertTrue(vm.s.detail.requiresSeat)
        vm.order("adult" to 1)

        assertTrue(vm.continueAndWait())
        assertEquals(emptyList<Int>(), server.holdsAsked())
    }

    @Test fun aWaitlistJoinHoldsNoPlacesAtContinue() {
        val server = FakeServer(soldOutToWaitlist = true)
        val vm = model(server)
        assertTrue(vm.s.joinsWaitlist)
        vm.order("adult" to 1)

        assertTrue(vm.continueAndWait())
        assertEquals(emptyList<Int>(), server.holdsAsked())
    }

    @Test fun leavingACappedSessionLetsItsPlacesGo() {
        val server = FakeServer()
        val vm = model(server)
        vm.order("adult" to 2)
        assertTrue(vm.continueAndWait())
        val key = vm.s.holderKey

        onMain { store.clear() }

        eventually("the places are let go") { server.calls("ReleaseSessionPlaces").isNotEmpty() }
        assertEquals(listOf(key), server.calls("ReleaseSessionPlaces").map { it["holderKey"]!!.jsonPrimitive.content })
    }

    @Test fun aHoldThatLandsAfterLeavingIsStillLetGo() {
        val gate = CountDownLatch(1)
        val server = FakeServer(gate = gate)
        val vm = model(server)
        vm.order("adult" to 2)

        onMain { vm.continueToCheckout {} }
        eventually("the hold is sent") { server.calls("HoldSessionPlaces").isNotEmpty() }
        // Leaving cancels the screen's scope while the hold is on its way; the release goes first.
        onMain { store.clear() }
        eventually("leaving lets the places go") { server.calls("ReleaseSessionPlaces").size == 1 }
        gate.countDown()

        // The hold the server took after that release is let go as it lands.
        eventually("the late hold is let go") { server.calls("ReleaseSessionPlaces").size == 2 }
    }

    @Test fun leavingAnUncappedSessionReleasesNoPlaces() {
        val server = FakeServer(holdsPlaces = false)
        val vm = model(server)
        vm.order("adult" to 2)
        assertTrue(vm.continueAndWait())
        assertEquals(emptyList<Int>(), server.holdsAsked())

        onMain { store.clear() }
        Thread.sleep(200)

        assertEquals(emptyList<JsonObject>(), server.calls("ReleaseSessionPlaces"))
    }

    @Test fun aGeneralAdmissionCheckoutCarriesTheHolderKey() {
        val server = FakeServer()
        val vm = model(server)
        vm.order("adult" to 2)
        assertTrue(vm.continueAndWait())
        val key = vm.s.holderKey

        // The order the screen prices is the one it checks out.
        eventually("the order is priced") { server.calls("PreviewSessionCheckout").isNotEmpty() }
        val session = server.calls("PreviewSessionCheckout").last()["items"]!!.jsonArray.first().jsonObject["session"]!!.jsonObject
        assertNull(session["spots"])
        assertEquals(key, session["spotHolderKey"]!!.jsonPrimitive.content)
        assertEquals(listOf(key), server.calls("HoldSessionPlaces").map { it["holderKey"]!!.jsonPrimitive.content })
    }
}
