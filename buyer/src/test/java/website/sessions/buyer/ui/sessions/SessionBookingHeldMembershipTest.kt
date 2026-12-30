package website.sessions.buyer.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import java.time.Instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.HeldGiftCardTestServer
import website.sessions.buyer.data.SessionBookingRepository
import website.sessions.buyer.data.SpotHolderKeys
import website.sessions.buyer.data.TestMain
import website.sessions.core.model.MembershipHold

/**
 * A membership on hold on the session's day: `PaymentResolution` leaves it out of `options` and
 * names it in `heldMemberships`, and the booking sheet keeps it in the payment list as a row that
 * says why it can't pay, as the web's session sheet does.
 */
class SessionBookingHeldMembershipTest {
    private val main = TestMain()
    private val stores = mutableListOf<ViewModelStore>()

    @Before fun setUp() = main.start()

    @After fun tearDown() {
        stores.forEach { it.clear() }
        main.stop()
    }

    private fun server(held: String?, price: Int = 2000) = HeldGiftCardTestServer { name, _ ->
        when (name) {
            "SessionBooking" -> """
                {"me":{"managedChildren":[]},"services":null,
                 "session":{"id":"s1","name":null,"startAt":"2026-12-15T14:00:00Z","endAt":null,"status":"scheduled",
                  "price":$price,"availability":"open","admissionCount":0,"holdsPlaces":false,
                  "calendar":null,"location":null,
                  "activity":{"id":"a1","name":"Flow","description":null,"stripePublishableKey":"pk_session","coverImage":null,
                              "business":{"id":"b","name":"Studio","guestCheckoutEnabled":false,"localization":{"timezone":"America/Vancouver"}},"registrationBlocks":[]},
                  "registration":{"status":"open","acceptsTips":false,"acceptsDonations":false,"paymentCollection":"automatic","maxTicketsPerOrder":null,"highDemand":false,
                                  "restrictions":{"individuals":{"allowed":true,"limit":12},"age":null},
                                  "waitlist":{"enabled":false,"automatic":false,"countVisibility":"visible"},
                                  "participants":{"mode":"self","guestDetails":"name"}},
                  "prices":[],
                  "myBooking":null,"myWaitlistBooking":null,"spotMap":null,
                  "paymentResolution":{"covered":false,"price":$price,"options":[{"__typename":"CardPaymentOption"}]${held?.let { ""","heldMemberships":$it""" } ?: ""}}}}
            """.trimIndent()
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

    @Test fun readsTheMembershipsOnHoldAndNeverOffersThemAsAWayToPay() {
        val vm = model(
            server(
                """[{"id":"e1","hold":{"from":"2026-12-10T05:00:00Z","until":"2026-12-20T05:00:00Z"},"product":{"__typename":"Membership","name":"Eight a month"}},
                    {"id":"e2","hold":null,"product":{"__typename":"Membership","name":null}},
                    {"id":"e3","hold":null,"product":{"__typename":"Pass","name":"Ten pack"}}]""",
            ),
        )
        main.on {
            val held = vm.state.value!!.detail.heldMemberships
            assertEquals(listOf("e1", "e2"), held.map { it.id.raw })
            assertEquals("Eight a month", held[0].name)
            assertEquals(MembershipHold(Instant.parse("2026-12-10T05:00:00Z"), Instant.parse("2026-12-20T05:00:00Z")), held[0].hold)
            // Nameless, the row calls it "Membership".
            assertNull(held[1].name)
            assertTrue(vm.state.value!!.detail.creditOptions.isEmpty())
            assertNull(vm.state.value!!.creditId)
            // Card is the only way to pay, and the payment list still leads with them.
            assertEquals(listOf("e1", "e2"), vm.state.value!!.shownHeldMemberships.map { it.id.raw })
            // Their days are told in the session's business's zone, not the device's.
            assertEquals("America/Vancouver", vm.state.value!!.detail.businessTimezone)
        }
    }

    @Test fun aFreeOrderShowsNone() {
        val vm = model(
            server(
                """[{"id":"e1","hold":null,"product":{"__typename":"Membership","name":"Eight a month"}}]""",
                price = 0,
            ),
        )
        main.on {
            assertEquals(1, vm.state.value!!.detail.heldMemberships.size)
            assertTrue(vm.state.value!!.shownHeldMemberships.isEmpty())
        }
    }

    @Test fun anAnswerWithoutTheFieldHoldsNone() {
        val vm = model(server(null))
        main.on { assertTrue(vm.state.value!!.detail.heldMemberships.isEmpty()) }
    }
}
