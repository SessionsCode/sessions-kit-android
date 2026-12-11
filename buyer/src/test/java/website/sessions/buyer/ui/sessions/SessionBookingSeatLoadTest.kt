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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.SpotHolderKeys
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * A seated session whose section seats fail to load: the map says so, with Try again, never an
 * empty room with Continue disabled and no way out — the same cases as the iOS
 * `SessionBookingSeatLoadTests.swift`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionBookingSeatLoadTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    /** How the section's seats answer. */
    private enum class Seats { Fail, NoMap, Empty, Load }

    /** One seated show with one section, whose seats answer as [seats] says at the time. */
    private class FakeServer(@Volatile var seats: Seats) : Interceptor {
        /** How many times the section's seats have answered. */
        val seatAnswers = AtomicInteger()

        /** While set, the section's seats don't answer until it opens. */
        @Volatile var hold: CountDownLatch? = null
        private val booking = """
            {"data":{"me":{"managedChildren":[]},"services":null,
             "session":{"id":"s1","name":null,"startAt":"2026-10-25T23:30:00Z","endAt":null,"status":"scheduled",
              "price":3400,"availability":"open","admissionCount":0,"holdsPlaces":false,
              "calendar":null,"location":null,
              "activity":{"id":"a1","name":"The Lighthouse Keeper","description":null,"stripePublishableKey":"pk_test","coverImage":null,
                          "business":{"id":"b","name":"Riverside","guestCheckoutEnabled":false},"registrationBlocks":[]},
              "registration":{"status":"open","acceptsTips":false,"maxTicketsPerOrder":null,"highDemand":false,
                              "restrictions":{"individuals":{"allowed":true,"limit":200},"age":null},
                              "waitlist":{"enabled":false,"automatic":false,"countVisibility":"visible"},
                              "participants":{"mode":"self","guestDetails":"name"}},
              "prices":[],
              "myBooking":null,"myWaitlistBooking":null,
              "spotMap":{"map":{"id":"m1","name":"Riverside Hall","holdSeconds":600,"stage":null,
                  "sections":[{"id":"sec1","name":"Floor","assignment":"assigned","capacity":null,"priceCents":null,"priceLabel":null,"sortOrder":0}]},
                 "sections":[{"section":{"id":"sec1"},"available":2,"total":2,"priceCents":null}],
                 "viewerHeldSpotIds":[],"viewerSpotIds":[],"viewerHoldExpiresAt":null,"availableSpotCount":2},
              "paymentResolution":{"covered":false,"price":3400,"options":[]}}}}
        """.trimIndent()

        private val sectionSeats = """
            {"data":{"session":{"id":"s1","spotMap":{
              "map":{"id":"m1","blocks":[],"spots":[
                {"id":"A1","label":"A1","rowLabel":"A","spotLabel":"1","rowIndex":0,"x":0,"y":0},
                {"id":"A2","label":"A2","rowLabel":"A","spotLabel":"2","rowIndex":0,"x":1,"y":0}]},
              "unavailable":[],"viewerHeldSpotIds":[],"viewerSpotIds":[],"pairedCompanionSpots":[]}}}}
        """.trimIndent()

        /** The section's map, answered with no spots on it. */
        private val emptySectionSeats = """
            {"data":{"session":{"id":"s1","spotMap":{
              "map":{"id":"m1","blocks":[],"spots":[]},
              "unavailable":[],"viewerHeldSpotIds":[],"viewerSpotIds":[],"pairedCompanionSpots":[]}}}}
        """.trimIndent()

        override fun intercept(chain: Interceptor.Chain): Response {
            val body = Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
            val name = (Json.parseToJsonElement(body).jsonObject["operationName"])?.jsonPrimitive?.content.orEmpty()
            val (code, payload) = when (name) {
                "SessionBooking" -> 200 to booking
                "SessionSectionSpots" -> {
                    hold?.await(5, TimeUnit.SECONDS)
                    when (seats) {
                        Seats.Fail -> 503 to """{"errors":[{"message":"unavailable"}]}"""
                        Seats.NoMap -> 200 to """{"data":{"session":{"id":"s1","spotMap":null}}}"""
                        Seats.Empty -> 200 to emptySectionSeats
                        Seats.Load -> 200 to sectionSeats
                    }.also { seatAnswers.incrementAndGet() }
                }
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

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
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

    private fun never(what: String, millis: Long, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < deadline) {
            check(!condition()) { what }
            Thread.sleep(10)
        }
    }

    private fun model(server: FakeServer, multiPick: Boolean = false): SessionBookingViewModel {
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
        onMain {
            if (multiPick) provided.useMultiPick()
            provided.load("s1")
        }
        eventually("the session loads") { provided.state.value != null }
        return provided
    }

    private val SessionBookingViewModel.s get() = state.value!!

    @Test fun seatsThatFailToLoadSayFailedAndTryAgainBringsThem() {
        val server = FakeServer(Seats.Fail)
        val vm = model(server)
        eventually("the seats fail") { onMain { vm.s.seatsFailed } }
        onMain {
            assertTrue(vm.s.seats.isEmpty())
            assertFalse(vm.s.loadingSeats)
            assertFalse(vm.s.canSubmit)
        }

        server.seats = Seats.Load
        onMain { vm.retrySeats() }
        eventually("the seats load") { onMain { vm.s.seats.isNotEmpty() } }
        onMain {
            assertFalse(vm.s.seatsFailed)
            assertFalse(vm.s.loadingSeats)
            assertEquals(listOf("A1", "A2"), vm.s.seats.map { it.label })
        }
    }

    /** A section the session seats, answered with no map, is a map that didn't load — not a room with no seats. */
    /**
     * Try again keeps the error and its button on screen, spinning, while the seats are fetched
     * again, rather than swapping them for the skeleton: the swap dropped TalkBack's focus off the
     * button the buyer had just pressed. The map takes its place once the seats land.
     */
    @Test fun tryAgainKeepsTheErrorInPlaceWhileItFetches() {
        val server = FakeServer(Seats.Fail)
        val vm = model(server)
        eventually("the seats fail") { onMain { vm.s.seatsFailed } }
        val answered = server.seatAnswers.get()

        server.seats = Seats.Load
        server.hold = CountDownLatch(1)
        onMain { vm.retrySeats() }
        onMain {
            assertTrue(vm.s.retryingSeats)
            assertTrue(vm.s.seatsFailed)
            assertFalse(vm.s.loadingSeats)
        }
        never("the error gives way to the skeleton mid-try", 200) { onMain { vm.s.loadingSeats || !vm.s.seatsFailed } }

        server.hold?.countDown()
        eventually("the retry answers") { server.seatAnswers.get() > answered }
        eventually("the seats load") { onMain { vm.s.seats.isNotEmpty() } }
        onMain {
            assertFalse(vm.s.retryingSeats)
            assertFalse(vm.s.seatsFailed)
            assertFalse(vm.s.loadingSeats)
        }
    }

    /** A Try again that fails again leaves the error up and stops spinning. */
    @Test fun aTryAgainThatFailsAgainStopsSpinning() {
        val server = FakeServer(Seats.Fail)
        val vm = model(server)
        eventually("the seats fail") { onMain { vm.s.seatsFailed } }
        val answered = server.seatAnswers.get()

        onMain { vm.retrySeats() }
        eventually("the retry answers") { server.seatAnswers.get() > answered }
        eventually("the try ends") { onMain { !vm.s.retryingSeats } }
        onMain {
            assertTrue(vm.s.seatsFailed)
            assertFalse(vm.s.loadingSeats)
        }
    }

    @Test fun aSectionAnsweredWithNoMapIsAFailedLoad() {
        val vm = model(FakeServer(Seats.NoMap))
        eventually("the seats fail") { onMain { vm.s.seatsFailed } }
        onMain { assertTrue(vm.s.seats.isEmpty()) }
    }

    /**
     * A section the session seats, answered with a map but no spots on it, is a map that didn't load
     * too — not a room of no height with Continue held back — and Try again draws it once it comes.
     */
    @Test fun aSectionAnsweredWithNoSpotsIsAFailedLoad() {
        val server = FakeServer(Seats.Empty)
        val vm = model(server)
        eventually("the seats fail") { onMain { vm.s.seatsFailed } }
        onMain { assertTrue(vm.s.seats.isEmpty()) }

        server.seats = Seats.Load
        onMain { vm.retrySeats() }
        eventually("the seats load") { onMain { vm.s.seats.isNotEmpty() } }
        onMain { assertFalse(vm.s.seatsFailed) }
    }

    /** Adding seats to a booking reads an empty section the same way. */
    @Test fun addingSeatsFromASectionWithNoSpotsIsAFailedLoad() {
        val vm = model(FakeServer(Seats.Empty), multiPick = true)
        eventually("the seats fail") { onMain { vm.s.seatsFailed } }
        onMain { assertTrue(vm.s.seats.isEmpty()) }
    }

    /** A retry that fails over seats already drawn keeps them, rather than trading the map for an error. */
    @Test fun aFailedRetryOverDrawnSeatsKeepsThem() {
        val server = FakeServer(Seats.Load)
        val vm = model(server)
        eventually("the seats load") { onMain { vm.s.seats.isNotEmpty() } }

        server.seats = Seats.Fail
        val answered = server.seatAnswers.get()
        onMain { vm.retrySeats() }
        eventually("the retry answers") { server.seatAnswers.get() > answered }
        // The failed answer reaches the model on Main after this; it must never trade the map for an error.
        never("the drawn seats give way to an error", 300) { onMain { vm.s.seatsFailed || vm.s.seats.size != 2 } }
    }

    /** The sheet's first load shows the map's skeleton while the seats are on their way, never an empty room. */
    @Test fun theFirstLoadShowsTheSkeletonUntilTheSeatsCome() {
        val server = FakeServer(Seats.Load).apply { hold = CountDownLatch(1) }
        val vm = model(server)
        eventually("the seats are loading") { onMain { vm.s.loadingSeats } }
        onMain {
            assertTrue(vm.s.seats.isEmpty())
            assertFalse(vm.s.seatsFailed)
        }
        server.hold?.countDown()
        eventually("the seats load") { onMain { vm.s.seats.isNotEmpty() } }
        onMain { assertFalse(vm.s.loadingSeats) }
    }

    /** Adding seats to a booking picks from the same map, so it fails and retries the same way. */
    @Test fun addingSeatsFailsAndTriesAgainLikeAFirstPick() {
        val server = FakeServer(Seats.Fail)
        val vm = model(server, multiPick = true)
        eventually("the seats fail") { onMain { vm.s.seatsFailed } }
        onMain { assertTrue(vm.s.seats.isEmpty()) }

        server.seats = Seats.Load
        onMain { vm.retrySeats() }
        eventually("the seats load") { onMain { vm.s.seats.isNotEmpty() } }
        onMain {
            assertTrue(vm.s.multiPick)
            assertFalse(vm.s.seatsFailed)
            assertEquals(listOf("A1", "A2"), vm.s.seats.map { it.label })
        }
    }
}
