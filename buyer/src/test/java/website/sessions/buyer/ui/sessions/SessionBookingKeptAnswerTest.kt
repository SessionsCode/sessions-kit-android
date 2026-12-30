package website.sessions.buyer.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.SpotHolderKeys
import website.sessions.buyer.data.TestMainDispatcher
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.GraphQlResponseCache
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import website.sessions.core.util.LoadStatus
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * "Your booking" opened after the session page read it ahead ([SessionBookingRepository.prefetch]):
 * its first frame is the kept session — the room's seats, still, and the first credit — rather than a
 * skeleton that grows and a total that flips; the fresh read then takes over. The iOS
 * `SessionBookingModel.prefetch` / `keptSeats` / `creditFromKeptAnswer`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionBookingKeptAnswerTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    /** A class with one section of two spots, paid with a pass's credit or by card. */
    private class FakeServer : Interceptor {
        /** While set, reads don't answer until it opens. */
        @Volatile var hold: CountDownLatch? = null

        /** The section's seats fail. */
        @Volatile var seatsFail = false

        /** The session's own read fails. */
        @Volatile var bookingFails = false

        private val booking = """
            {"data":{"me":{"managedChildren":[]},"services":null,
             "session":{"id":"s1","name":null,"startAt":"2030-10-25T23:30:00Z","endAt":null,"status":"scheduled",
              "price":4200,"availability":"open","admissionCount":0,"holdsPlaces":false,
              "calendar":null,"location":null,
              "activity":{"id":"a1","name":"Full Body","description":null,"stripePublishableKey":"pk_test","coverImage":null,
                          "business":{"id":"b","name":"Tremble","guestCheckoutEnabled":false},"registrationBlocks":[]},
              "registration":{"status":"open","acceptsTips":false,"maxTicketsPerOrder":null,"highDemand":false,
                              "restrictions":{"individuals":{"allowed":true,"limit":20},"age":null},
                              "waitlist":{"enabled":false,"automatic":false,"countVisibility":"visible"},
                              "participants":{"mode":"self","guestDetails":"name"}},
              "prices":[],
              "myBooking":null,"myWaitlistBooking":null,
              "spotMap":{"map":{"id":"m1","name":"Studio","holdSeconds":600,"stage":null,
                  "sections":[{"id":"sec1","name":"Floor","assignment":"assigned","capacity":null,"priceCents":null,"priceLabel":null,"sortOrder":0}]},
                 "sections":[{"section":{"id":"sec1"},"available":2,"total":2,"priceCents":null}],
                 "viewerHeldSpotIds":[],"viewerSpotIds":[],"viewerHoldExpiresAt":null,"availableSpotCount":2},
              "paymentResolution":{"covered":false,"price":4200,"options":[
                {"__typename":"PassPaymentOption","creditCost":1,"entitlement":{"id":"e-ten","creditsRemaining":5},"pass":{"id":"ten","name":"10 Class Package"}},
                {"__typename":"CardPaymentOption"}]}}}}
        """.trimIndent()

        private val sectionSeats = """
            {"data":{"session":{"id":"s1","spotMap":{
              "map":{"id":"m1","blocks":[],"spots":[
                {"id":"A1","label":"A1","rowLabel":"A","spotLabel":"1","rowIndex":0,"x":0,"y":0},
                {"id":"A2","label":"A2","rowLabel":"A","spotLabel":"2","rowIndex":0,"x":1,"y":0}]},
              "unavailable":[],"viewerHeldSpotIds":[],"viewerSpotIds":[],"pairedCompanionSpots":[]}}}}
        """.trimIndent()

        override fun intercept(chain: Interceptor.Chain): Response {
            val body = Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
            val name = (Json.parseToJsonElement(body).jsonObject["operationName"])?.jsonPrimitive?.content.orEmpty()
            if (name == "SessionBooking" || name == "SessionSectionSpots") hold?.await(5, TimeUnit.SECONDS)
            val (code, payload) = when (name) {
                "SessionBooking" -> if (bookingFails) 503 to """{"errors":[{"message":"unavailable"}]}""" else 200 to booking
                "SessionSectionSpots" -> if (seatsFail) 503 to """{"errors":[{"message":"unavailable"}]}""" else 200 to sectionSeats
                else -> 200 to """{"data":null}"""
            }
            return Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("")
                .body(payload.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private val mainThread = Executors.newSingleThreadExecutor()
    private val main = mainThread.asCoroutineDispatcher()
    private val store = ViewModelStore()
    private val server = FakeServer()
    private val keyStore = mutableMapOf<String, String>()
    private val keys = SpotHolderKeys({ keyStore[it] }, { k, v -> keyStore[k] = v })
    private val repository = SessionBookingRepository(
        GraphQlClient(
            endpoint = "https://example.test/api/graphql",
            httpClient = OkHttpClient.Builder().addInterceptor(server).build(),
            json = json,
            tokenProvider = { null },
            responseCache = GraphQlResponseCache(null),
        ),
    )

    @Before fun setUp() = TestMainDispatcher.use(main)

    @After fun tearDown() {
        server.hold?.countDown()
        store.clear()
        TestMainDispatcher.release()
        mainThread.shutdown()
    }

    private fun <T> onMain(block: () -> T): T = runBlocking(main) { block() }

    private fun eventually(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "never: $what" }
            Thread.sleep(10)
        }
    }

    /** The session page's read ahead, before Book is tapped. */
    private fun prefetch() = runBlocking { repository.prefetch(Id("s1"), keys.key(Id("s1"))) }

    private fun model(multiPick: Boolean = false): SessionBookingViewModel {
        val vm = SessionBookingViewModel(repository, keys, opensOnKeptAnswer = true).also { if (multiPick) it.useMultiPick() }
        return ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = vm as T
            },
        )[SessionBookingViewModel::class.java]
    }

    private val SessionBookingViewModel.s get() = state.value!!

    @Test fun opensOnTheKeptSeatsAndCreditThenTheFreshReadTakesOver() {
        prefetch()
        server.hold = CountDownLatch(1)
        val vm = model()
        // The first frame: no skeleton, the room at its size, the pass's credit already picked.
        onMain {
            vm.load("s1")
            assertTrue(vm.status.value is LoadStatus.Loaded)
            assertTrue(vm.s.fromKeptAnswer)
            assertTrue(vm.s.seatsFromKeptAnswer)
            assertEquals(listOf("A1", "A2"), vm.s.seats.map { it.label })
            assertNotNull(vm.s.creditId)
            assertEquals(vm.s.creditOptions.first().id, vm.s.creditId)
            // The kept seats are the map's size, not seats to pick.
            vm.toggleSeat(vm.s.seats.first())
            assertTrue(vm.s.heldSeatIds.isEmpty())
            // Nor is the kept answer something to pay from: its pass may be spent by now. With a seat
            // held, the kept answer is the one thing Pay waits on.
            val seated = vm.s.copy(heldSeatIds = listOf(vm.s.seats.first().bareId))
            assertFalse(seated.canSubmit)
            assertTrue(seated.copy(fromKeptAnswer = false).canSubmit)
        }
        val keptCredit = onMain { vm.s.creditId }
        server.hold?.countDown()
        eventually("the fresh seats land") { onMain { !vm.s.seatsFromKeptAnswer } }
        onMain {
            assertFalse(vm.s.fromKeptAnswer)
            assertFalse(vm.s.seatsFailed)
            assertEquals(listOf("A1", "A2"), vm.s.seats.map { it.label })
            // The fresh read picks the same first credit: nothing flips.
            assertEquals(keptCredit, vm.s.creditId)
            assertFalse(vm.s.creditFromKeptAnswer)
        }
    }

    @Test fun theBuyersOwnPickBeforeTheFreshReadStands() {
        prefetch()
        server.hold = CountDownLatch(1)
        val vm = model()
        onMain {
            vm.load("s1")
            // The card, picked while the fresh read is on its way.
            vm.selectCredit(null)
        }
        server.hold?.countDown()
        eventually("the fresh read lands") { onMain { !vm.s.fromKeptAnswer } }
        onMain { assertNull(vm.s.creditId) }
    }

    @Test fun freshSeatsThatFailSayFailedRatherThanLeaveTheKeptOnes() {
        prefetch()
        server.seatsFail = true
        server.hold = CountDownLatch(1)
        val vm = model()
        onMain { vm.load("s1") }
        server.hold?.countDown()
        eventually("the seats fail") { onMain { vm.s.seatsFailed } }
        onMain {
            assertFalse(vm.s.seatsFromKeptAnswer)
            assertTrue(vm.s.seats.isEmpty())
        }
    }

    @Test fun aFreshReadThatFailsDropsTheKeptAnswerForTheError() {
        prefetch()
        server.bookingFails = true
        server.hold = CountDownLatch(1)
        val vm = model()
        onMain {
            vm.load("s1")
            assertTrue(vm.s.fromKeptAnswer)
        }
        server.hold?.countDown()
        // The kept answer was never this sheet's to book from: the error and Try again take its place.
        eventually("the read fails") { onMain { vm.status.value is LoadStatus.Failed } }
        onMain { assertNull(vm.state.value) }
    }

    /**
     * Update booking's map (a multi-seat pick) opens on the kept room too, and takes taps once its
     * own seats land: the kept room must give way, or + and every seat tap do nothing.
     */
    @Test fun anAdditionsMapOpensOnTheKeptRoomThenTakesPicks() {
        prefetch()
        server.hold = CountDownLatch(1)
        val vm = model(multiPick = true)
        onMain {
            vm.load("s1")
            assertTrue(vm.s.seatsFromKeptAnswer)
            assertEquals(listOf("A1", "A2"), vm.s.seats.map { it.label })
        }
        server.hold?.countDown()
        eventually("the fresh seats land") { onMain { !vm.s.seatsFromKeptAnswer } }
        onMain {
            assertFalse(vm.s.seatsFailed)
            assertNotNull(vm.seatBeside())
        }
    }

    @Test fun withNothingKeptItLoadsAsBefore() {
        server.hold = CountDownLatch(1)
        val vm = model()
        onMain {
            vm.load("s1")
            assertTrue(vm.status.value is LoadStatus.Loading)
            assertNull(vm.state.value)
        }
        server.hold?.countDown()
        eventually("the session loads") { onMain { vm.state.value?.seats?.isNotEmpty() == true } }
        onMain { assertFalse(vm.s.fromKeptAnswer) }
    }
}
