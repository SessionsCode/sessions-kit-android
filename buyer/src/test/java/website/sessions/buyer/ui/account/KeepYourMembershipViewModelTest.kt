package website.sessions.buyer.ui.account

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
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.KeepYourMembershipRepository
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import java.util.Collections
import java.util.concurrent.Executors

/**
 * The Keep your membership step's card hand-off — iPhone's `KeepYourMembershipModelTests`: a card
 * Stripe confirmed is put on file by its SetupIntent's id, a sheet backed out of puts nothing on
 * file, and a refused complete reports why and leaves the review up. The real repository talks to
 * [FakeServer]; Main is one real thread.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class KeepYourMembershipViewModelTest {
    private class FakeServer(val completeRefuses: Boolean = false) : Interceptor {
        val calls: MutableList<Pair<String, JsonObject>> = Collections.synchronizedList(mutableListOf())

        fun calls(name: String) = synchronized(calls) { calls.filter { it.first == name }.map { it.second } }

        private val move = """
            {"businessName":"Studio","sourcePlatform":"mindbody",
             "card":{"brand":"visa","last4":"4242","expMonth":4,"expYear":2028,"verified":true,"refused":false},
             "memberships":[{"id":"m1","name":"Unlimited","firstChargeAt":"2026-12-30T04:30:00.000Z","amount":8900,"currency":"CAD","onSessions":false}]}
        """

        override fun intercept(chain: Interceptor.Chain): Response {
            val body = Buffer().also { chain.request().body?.writeTo(it) }.readUtf8()
            val request = Json.parseToJsonElement(body).jsonObject
            val name = request["operationName"]?.jsonPrimitive?.content.orEmpty()
            calls += name to (request["variables"] as? JsonObject ?: JsonObject(emptyMap()))
            val payload = when (name) {
                "KeepYourMembership" -> """{"data":{"keepYourMembership":$move}}"""
                "PrepareKeepYourMembershipCard" ->
                    """{"data":{"prepareKeepYourMembershipCard":{"clientSecret":"seti_123_secret_abc","stripeAccountId":"acct_1","publishableKey":"pk_test_x","errors":[]}}}"""
                "CompleteKeepYourMembershipCard" -> if (completeRefuses) {
                    """{"data":{"completeKeepYourMembershipCard":{"keepYourMembership":null,"errors":[{"field":["setupIntent"],"message":"We couldn't find that card"}]}}}"""
                } else {
                    """{"data":{"completeKeepYourMembershipCard":{"keepYourMembership":$move,"errors":[]}}}"""
                }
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

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() {
        Dispatchers.resetMain()
        mainThread.shutdownNow()
    }

    private fun <T> onMain(block: suspend () -> T): T = runBlocking(main) { block() }

    private fun eventually(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "never: $what" }
            Thread.sleep(10)
        }
    }

    private fun model(server: FakeServer): KeepYourMembershipViewModel {
        val client = GraphQlClient(
            endpoint = "https://example.test/api/graphql",
            httpClient = OkHttpClient.Builder().addInterceptor(server).build(),
            json = Json { ignoreUnknownKeys = true; explicitNulls = false },
            tokenProvider = { null },
        )
        val vm = KeepYourMembershipViewModel(KeepYourMembershipRepository(client)) { Id("gid://Sessions/Business/b1") }
        onMain { vm.load("studio", known = null) }
        eventually("the move loads") { vm.status.value is LoadStatus.Loaded }
        return vm
    }

    @Test fun aConfirmedCardIsPutOnFileByItsSetupIntentId() {
        val server = FakeServer()
        val vm = model(server)
        onMain { assertTrue(vm.prepareCard().isSuccess) }
        onMain { vm.onCheckoutCompleted() }
        eventually("the card is saved") { vm.notice.value != null }

        assertEquals(KeepYourMembershipViewModel.Notice.Saved, vm.notice.value)
        assertEquals(KeepYourMembershipViewModel.Step.Saved, vm.step.value)
        assertEquals("seti_123", server.calls("CompleteKeepYourMembershipCard").single()["setupIntent"]!!.jsonPrimitive.content)
    }

    @Test fun backingOutOfTheSheetPutsNothingOnFile() {
        val server = FakeServer()
        val vm = model(server)
        onMain { assertTrue(vm.prepareCard().isSuccess) }
        onMain { vm.onCheckoutEnded() }
        // A late completion with no SetupIntent pending is ignored.
        onMain { vm.onCheckoutCompleted() }
        Thread.sleep(100)

        assertTrue(server.calls("CompleteKeepYourMembershipCard").isEmpty())
        assertEquals(KeepYourMembershipViewModel.Step.Review, vm.step.value)
        assertNull(vm.notice.value)
    }

    @Test fun aRefusedCompleteSaysWhyAndLeavesTheReview() {
        val vm = model(FakeServer(completeRefuses = true))
        onMain { assertTrue(vm.prepareCard().isSuccess) }
        onMain { vm.onCheckoutCompleted() }
        eventually("the complete settles") { vm.notice.value != null }

        assertEquals(KeepYourMembershipViewModel.Notice.SaveFailed("We couldn't find that card"), vm.notice.value)
        assertEquals(KeepYourMembershipViewModel.Step.Review, vm.step.value)
    }
}
