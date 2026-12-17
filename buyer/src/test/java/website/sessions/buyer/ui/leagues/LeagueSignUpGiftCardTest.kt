package website.sessions.buyer.ui.leagues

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
import website.sessions.buyer.data.DivisionAvailability
import website.sessions.buyer.data.HeldGiftCardSplit
import website.sessions.buyer.data.HeldGiftCardTestServer
import website.sessions.buyer.data.LeagueDetail
import website.sessions.buyer.data.LeagueDivision
import website.sessions.buyer.data.LeagueTeamRef
import website.sessions.buyer.data.LeaguesRepository
import website.sessions.buyer.data.TestMain
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.core.model.Id

/** A gift card the buyer holds, on a league entry's checkout: the web's `PublicLeagueSheetModel` rule. */
class LeagueSignUpGiftCardTest {
    private val main = TestMain()
    /** One store per model, so a test's second model is a new one rather than the first again. */
    private val stores = mutableListOf<ViewModelStore>()

    @Before fun setUp() = main.start()

    @After fun tearDown() {
        stores.forEach { it.clear() }
        main.stop()
    }

    private fun detail(teamPrice: Int) = LeagueDetail(
        id = Id("l1"),
        name = "Monday Volleyball",
        sport = null,
        description = null,
        season = null,
        imageUrl = null,
        businessId = Id("b"),
        businessName = "Harbour Rec",
        stripePublishableKey = "pk_test_1",
        locationNames = emptyList(),
        teamPriceSubunits = teamPrice,
        individualPriceSubunits = 5000,
        divisions = listOf(LeagueDivision(Id("d1"), "Open", DivisionAvailability(true, true, false), emptySet(), emptyList())),
        viewerTeams = listOf(LeagueTeamRef(Id("t1"), "Spikers", 6, emptySet())),
        blocks = emptyList(),
    )

    private fun server(balance: Int, owesCard: Boolean) = HeldGiftCardTestServer { name, _ ->
        when (name) {
            "HeldGiftCards" -> HeldGiftCardTestServer.heldGiftCards(balance)
            "LeagueEntryCheckout" -> if (owesCard) {
                """{"checkout":{"purchase":{"id":"p1","status":"pending","bookings":[]},"checkoutSession":{"clientSecret":"pi_secret","stripeAccountId":"acct"},"errors":[]}}"""
            } else {
                """{"checkout":{"purchase":{"id":"p1","status":"complete","bookings":[]},"checkoutSession":null,"errors":[]}}"""
            }
            "CompleteLeagueEntryPurchase" -> """{"completePurchase":{"purchase":{"id":"p1","status":"complete","bookings":[]},"errors":[]}}"""
            else -> null
        }
    }

    private fun model(server: HeldGiftCardTestServer, teamPrice: Int): LeagueSignUpViewModel {
        val vm = LeagueSignUpViewModel(LeaguesRepository(server.client(), "https://example.test"), detail(teamPrice))
        val provided = ViewModelProvider(
            ViewModelStore().also { stores += it },
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = vm as T
            },
        )[LeagueSignUpViewModel::class.java]
        main.on { provided.loadHeldGiftCards() }
        main.eventually("the gift cards load") { provided.state.value.heldGiftCards.isNotEmpty() }
        return provided
    }

    @Test fun aHeldCardShortOfThePriceIsChosenAndTheCardPaysTheRest() {
        val server = server(balance = 20000, owesCard = true)
        val vm = model(server, teamPrice = 50000)
        main.on {
            assertTrue(vm.paysWithGiftCard())
            assertEquals(HeldGiftCardSplit(covered = 20000, remainder = 30000), vm.giftCardSplit())
            assertEquals(30000, vm.amountDue())
        }
        var charged = false
        main.on { vm.submit { _, _ -> charged = true; CheckoutOutcome.Completed } }
        main.eventually("entered") { vm.state.value.completed }
        assertTrue(charged)
        assertEquals("TL3F-73JH-R4N2-32J4", server.calls("LeagueEntryCheckout").single()["giftCardCode"]?.jsonPrimitive?.content)
    }

    @Test fun aCardThatCoversItAllLeavesNothingDueAndPickingTheCardSpendsNone() {
        val covered = model(server(balance = 60000, owesCard = false), teamPrice = 50000)
        main.on { assertEquals(0, covered.amountDue()) }

        val server = server(balance = 60000, owesCard = true)
        val vm = model(server, teamPrice = 50000)
        main.on {
            vm.choosePayment(giftCard = false)
            assertFalse(vm.paysWithGiftCard())
            assertNull(vm.giftCardSplit())
            assertEquals(50000, vm.amountDue())
            vm.submit { _, _ -> CheckoutOutcome.Completed }
        }
        main.eventually("entered") { vm.state.value.completed }
        assertNull(server.calls("LeagueEntryCheckout").single()["giftCardCode"])
    }

    @Test fun aFreeEntryOffersNoGiftCard() {
        val vm = model(server(balance = 60000, owesCard = false), teamPrice = 0)
        main.on {
            assertNull(vm.heldGiftCard())
            assertFalse(vm.paysWithGiftCard())
        }
    }
}
