package website.sessions.buyer.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.BookingParty
import website.sessions.buyer.data.Seat
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.SpotHolderKeys
import website.sessions.buyer.data.TestMainDispatcher
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Undo after a guest is taken off a party puts them back as a new row with their details, in the
 * spot they let go of — the web's `#restorePartyGuest`, and the iOS `SessionBookingPartyUndoTests`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionBookingPartyUndoTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    /** A class that lets the buyer bring guests, with or without one row of six spots (C1–C6). */
    private class FakeServer(val seated: Boolean) : Interceptor {
        /** Bare spot ids (`hall-2-<n>`) someone else has since taken. */
        @Volatile var taken: Set<String> = emptySet()
        val calls: MutableList<Pair<String, JsonObject>> = Collections.synchronizedList(mutableListOf())
        /** What was asked so far, copied under the list's lock: OkHttp's thread may be adding to it. */
        fun asked(): List<Pair<String, JsonObject>> = synchronized(calls) { calls.toList() }
        /** When set, a ReleaseSpots answers only once it opens: a release still in flight. */
        @Volatile var releaseGate: CountDownLatch? = null
        /** When set, a HoldSpots answers only once it opens: a hold still in flight. */
        @Volatile var holdGate: CountDownLatch? = null
        /** Bare spot ids a HoldSpots refuses, as taken by somebody faster. */
        @Volatile var refused: Set<String> = emptySet()

        private fun spot(index: Int) =
            """{"id":"gid://Sessions/Spot/hall-2-$index","label":"C${index + 1}","rowLabel":"C","spotLabel":"${index + 1}","rowIndex":2,"x":${index * 1.4},"y":5.7,"rotation":0,"kind":"spot","accessible":false,"obstructedView":false,"holdReason":null}"""

        private val booking: String
            get() {
                val spotMap = if (seated) {
                    """{"map":{"id":"m1","name":"Wheels Room","holdSeconds":600,"stage":null,
                        "sections":[{"id":"sec1","name":"Floor","assignment":"assigned","capacity":null,"priceCents":null,"priceLabel":null,"sortOrder":0}]},
                       "sections":[{"section":{"id":"sec1"},"available":6,"total":6,"priceCents":null}],
                       "viewerHeldSpotIds":[],"viewerSpotIds":[],"viewerHoldExpiresAt":null,"availableSpotCount":6}"""
                } else {
                    "null"
                }
                return """
                    {"data":{"me":{"managedChildren":[]},"services":null,
                     "session":{"id":"s1","name":null,"startAt":"2026-10-25T23:30:00Z","endAt":null,"status":"scheduled",
                      "price":2000,"availability":"open","admissionCount":0,"holdsPlaces":false,
                      "calendar":null,"location":null,
                      "activity":{"id":"a1","name":"Ride","description":null,"stripePublishableKey":"pk_test","coverImage":null,
                                  "business":{"id":"b","name":"Wheels","guestCheckoutEnabled":false},"registrationBlocks":[]},
                      "registration":{"status":"open","acceptsTips":false,"maxTicketsPerOrder":null,"highDemand":false,
                                      "restrictions":{"individuals":{"allowed":true,"limit":24},"age":null},
                                      "waitlist":{"enabled":false,"automatic":false,"countVisibility":"visible"},
                                      "participants":{"mode":"both","guestDetails":"nameAndEmail"}},
                      "prices":[],
                      "myBooking":null,"myWaitlistBooking":null,"spotMap":$spotMap,
                      "paymentResolution":{"covered":false,"price":2000,"options":[]}}}}
                """.trimIndent()
            }

        private val section: String
            get() {
                // As runs on row C of block "hall": [first index, length] per taken spot.
                val unavailable = taken.sorted().joinToString(",") { """{"blockId":"hall","rowIndex":2,"runs":[${it.substringAfterLast('-')},1]}""" }
                return """
                {"data":{"session":{"id":"s1","spotMap":{"map":{"id":"m1","spots":[${(0 until 6).joinToString(",") { spot(it) }}],"blocks":[]},
                 "unavailable":[$unavailable],"viewerHeldSpotIds":[],"viewerSpotIds":[],"viewerHoldExpiresAt":null,"pairedCompanionSpots":[]}}}}
                """.trimIndent()
            }

        override fun intercept(chain: Interceptor.Chain): Response {
            val body = Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
            val request = Json.parseToJsonElement(body).jsonObject
            val name = request["operationName"]?.jsonPrimitive?.content.orEmpty()
            val variables = request["variables"] as? JsonObject ?: JsonObject(emptyMap())
            calls += name to variables
            val payload = when (name) {
                "SessionBooking" -> booking
                "SessionSectionSpots" -> section
                "HoldSpots" -> {
                    holdGate?.await(5, TimeUnit.SECONDS)
                    val asked = variables["spots"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
                    val (lost, kept) = asked.partition { it.substringAfterLast('/') in refused }
                    val held = kept.joinToString(",") { """{"id":"$it","label":"C"}""" }
                    val gone = lost.joinToString(",") { """{"id":"$it","label":"C"}""" }
                    """{"data":{"holdSpots":{"heldSpots":[$held],"unavailableSpots":[$gone],"expiresAt":null,"errors":[]}}}"""
                }
                "ReleaseSpots" -> releaseGate?.await(5, TimeUnit.SECONDS).let { """{"data":{"releaseSpots":{"releasedCount":1,"errors":[]}}}""" }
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

    @Before fun setUp() = TestMainDispatcher.use(main)

    @After fun tearDown() {
        store.clear()
        TestMainDispatcher.release()
        mainThread.shutdown()
    }

    private fun <T> onMain(block: () -> T): T = runBlocking(main) { block() }

    private fun eventually(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!onMain(condition)) {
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

    private fun SessionBookingViewModel.settled() = !s.holding

    @Test fun undoPutsAGuestBackWithTheirDetails() {
        val vm = model(FakeServer(seated = false))
        onMain {
            vm.addPartyGuest(signedIn = true)
            vm.addPartyGuest(signedIn = true)
            val sam = vm.s.partyGuests.first()
            vm.setPartyGuestName(sam.key, "Sam")
            vm.setPartyGuestEmail(sam.key, "sam@example.com")
            val removed = vm.removePartyGuest(sam.key)
            assertNotNull(removed)
            assertEquals(null, removed!!.spot)
            vm.restorePartyGuest(removed, signedIn = true)
            assertEquals(3, vm.s.places)
            val back = vm.s.partyGuests.last()
            assertTrue(back.key != sam.key)
            assertEquals("Sam", back.name)
            assertEquals("sam@example.com", back.email)
            // The guest who stayed keeps their own (empty) details.
            assertEquals("", vm.s.partyGuests.first().name)
        }
    }

    @Test fun undoWithNoRoomLeftChangesNobody() {
        val vm = model(FakeServer(seated = false))
        onMain {
            repeat(BookingParty.MAX_SIZE - 1) { vm.addPartyGuest(signedIn = true) }
            val sam = vm.s.partyGuests.first()
            vm.setPartyGuestName(sam.key, "Sam")
            val removed = vm.removePartyGuest(sam.key)!!
            // The freed place is taken again before Undo.
            vm.addPartyGuest(signedIn = true)
            assertFalse(vm.s.canAddPartyGuest(signedIn = true))
            val before = vm.s.partyGuests
            vm.restorePartyGuest(removed, signedIn = true)
            assertEquals(before, vm.s.partyGuests)
        }
    }

    /** The buyer in C1, Sam moved from the spot beside to C5, then taken off. */
    private fun samInC5(vm: SessionBookingViewModel, beforeRemove: () -> Unit = {}): website.sessions.buyer.data.RemovedPartyGuest {
        eventually("the spots load") { vm.s.seatsParty && vm.s.seats.size == 6 }
        onMain { vm.toggleSeat(vm.s.seats.first { it.bareId == "hall-2-0" }) }
        eventually("the buyer's spot holds") { vm.settled() && vm.s.heldSeatIds == listOf("hall-2-0") }
        onMain { vm.addPartyGuest(signedIn = true) }
        eventually("the guest gets the spot beside") { vm.settled() && vm.s.partySpots.getOrNull(1) != null }
        val sam = onMain { vm.s.partyGuests.single() }
        onMain {
            vm.setPartyGuestName(sam.key, "Sam")
            vm.releasePartySpot(vm.s.partySpots[1]!!)
        }
        eventually("the spot beside is let go") { vm.settled() && vm.s.partySpots == listOf("hall-2-0", null) }
        onMain { vm.toggleSeat(vm.s.seats.first { it.bareId == "hall-2-4" }) }
        eventually("Sam moves to C5") { vm.settled() && vm.s.partySpots == listOf("hall-2-0", "hall-2-4") }

        beforeRemove()
        val removed = onMain { vm.removePartyGuest(sam.key) }!!
        assertEquals("hall-2-4", removed.spot)
        eventually("C5 is let go") { vm.s.partySpots == listOf("hall-2-0") }
        return removed
    }

    @Test fun aTappedSpotShowsPickedBeforeItsHoldAnswers() {
        val server = FakeServer(seated = true)
        val vm = model(server)
        eventually("the spots load") { vm.s.seatsParty && vm.s.seats.size == 6 }
        val gate = CountDownLatch(1)
        server.holdGate = gate
        onMain { vm.toggleSeat(vm.s.seats.first { it.bareId == "hall-2-0" }) }
        onMain {
            // Picked on the map at once; Continue waits on the hold.
            assertEquals(listOf("hall-2-0"), vm.s.heldSeatIds)
            assertEquals(Seat.State.Selected, vm.s.seats.first { it.bareId == "hall-2-0" }.state)
            assertTrue(vm.s.holding)
        }
        gate.countDown()
        eventually("the hold answers") { vm.settled() }
        onMain { assertEquals(listOf("hall-2-0"), vm.s.heldSeatIds) }
    }

    @Test fun tapsShowAtOnceAndHoldOneAfterAnother() {
        val server = FakeServer(seated = true)
        val vm = model(server)
        eventually("the spots load") { vm.s.seatsParty && vm.s.seats.size == 6 }
        onMain { vm.addPartyGuest(signedIn = true) }
        eventually("the party is two") { vm.settled() && vm.s.maxSeats == 2 }
        // Let go of any spot the party was given, so both taps are the buyer's.
        onMain { vm.s.heldSeatIds.toList().forEach { id -> vm.toggleSeat(vm.s.seats.first { it.bareId == id }) } }
        eventually("the party's spots are let go") { vm.settled() && vm.s.heldSeatIds.isEmpty() }
        val gate = CountDownLatch(1)
        server.holdGate = gate
        val holdsBefore = server.asked().count { it.first == "HoldSpots" }
        onMain {
            vm.toggleSeat(vm.s.seats.first { it.bareId == "hall-2-0" })
            vm.toggleSeat(vm.s.seats.first { it.bareId == "hall-2-3" })
            assertEquals(listOf("hall-2-0", "hall-2-3"), vm.s.heldSeatIds)
        }
        // The second hold waits for the first to answer.
        eventually("the first hold goes out") { server.asked().count { it.first == "HoldSpots" } == holdsBefore + 1 }
        Thread.sleep(100)
        assertEquals(holdsBefore + 1, server.asked().count { it.first == "HoldSpots" })
        gate.countDown()
        eventually("both holds answer") { vm.settled() }
        val holds = server.asked().filter { it.first == "HoldSpots" }.drop(holdsBefore)
            .map { call -> call.second["spots"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content.substringAfterLast('/') } }
        assertEquals(listOf(listOf("hall-2-0"), listOf("hall-2-3")), holds)
        onMain { assertEquals(listOf("hall-2-0", "hall-2-3"), vm.s.heldSeatIds) }
    }

    @Test fun aSpotTheHoldRefusesLeavesThePickWhenItAnswers() {
        val server = FakeServer(seated = true)
        val vm = model(server)
        eventually("the spots load") { vm.s.seatsParty && vm.s.seats.size == 6 }
        val gate = CountDownLatch(1)
        server.holdGate = gate
        server.refused = setOf("hall-2-2")
        onMain { vm.toggleSeat(vm.s.seats.first { it.bareId == "hall-2-2" }) }
        onMain { assertEquals(listOf("hall-2-2"), vm.s.heldSeatIds) }
        gate.countDown()
        eventually("the refusal takes it back") { vm.settled() && vm.s.heldSeatIds.isEmpty() }
        onMain {
            assertNotNull(vm.s.seatMessage)
            assertEquals(Seat.State.Available, vm.s.seats.first { it.bareId == "hall-2-2" }.state)
        }
    }

    @Test fun undoPutsAGuestBackInTheSpotTheyLetGo() {
        val vm = model(FakeServer(seated = true))
        val removed = samInC5(vm)
        onMain { vm.restorePartyGuest(removed, signedIn = true) }
        eventually("Sam is back in C5") { vm.settled() && vm.s.partySpots == listOf("hall-2-0", "hall-2-4") }
        onMain {
            assertEquals(listOf("Sam"), vm.s.partyGuests.map { it.name })
            assertEquals(setOf("hall-2-0", "hall-2-4"), vm.s.heldSeatIds.toSet())
        }
    }

    @Test fun undoFallsBackBesideThePartyWhenTheSpotIsTaken() {
        val server = FakeServer(seated = true)
        val vm = model(server)
        val removed = samInC5(vm)
        // Someone else takes C5 before Undo, and the map shows it.
        server.taken = setOf("hall-2-4")
        onMain { vm.selectSection(vm.s.detail.sections.first().id) }
        eventually("C5 shows taken") { vm.s.seats.firstOrNull { it.bareId == "hall-2-4" }?.free == false }

        onMain { vm.restorePartyGuest(removed, signedIn = true) }
        eventually("Sam gets a spot") { vm.settled() && vm.s.partySpots.size == 2 && vm.s.partySpots[1] != null }
        onMain {
            assertEquals(listOf("Sam"), vm.s.partyGuests.map { it.name })
            assertTrue(vm.s.partySpots[1] != "hall-2-4")
            assertTrue(vm.s.partySpots[1] in vm.s.heldSeatIds)
        }
    }

    @Test fun undoHoldsTheSpotAgainOnlyAfterItsReleaseLands() {
        val server = FakeServer(seated = true)
        val vm = model(server)
        val gate = CountDownLatch(1)
        val removed = samInC5(vm) { server.releaseGate = gate }
        onMain { vm.restorePartyGuest(removed, signedIn = true) }
        // The release of C5 is still in flight, so Undo must not hold C5 yet: a hold the server
        // took first would be undone by the release behind it.
        Thread.sleep(200)
        val releaseAt = server.asked().indexOfLast { it.first == "ReleaseSpots" }
        assertTrue(server.asked().drop(releaseAt + 1).none { it.first == "HoldSpots" })
        gate.countDown()
        eventually("Sam is back in C5") { vm.settled() && vm.s.partySpots == listOf("hall-2-0", "hall-2-4") }
        val calls = server.asked()
        assertTrue(calls.indexOfLast { it.first == "HoldSpots" } > calls.indexOfLast { it.first == "ReleaseSpots" })
    }
}
