package website.sessions.buyer.ui.leagues

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import website.sessions.buyer.data.DivisionAvailability
import website.sessions.buyer.data.HeldGiftCardTestServer
import website.sessions.buyer.data.LeagueDetail
import website.sessions.buyer.data.LeagueDivision
import website.sessions.buyer.data.LeagueRegistrationState
import website.sessions.buyer.data.LeagueTeamRef
import website.sessions.buyer.data.LeaguesRepository
import website.sessions.buyer.data.TeamIcon
import website.sessions.buyer.data.TestMain
import website.sessions.buyer.ui.checkout.CheckoutOutcome
import website.sessions.core.model.Id

/**
 * A division that fills (or closes) while the captain completes the sheet: checkout refuses it, and
 * when another division can still take them the server links the way out — the web sheet's "Pick
 * a different one". The refused division stays in the picker, unavailable for the kind of entry
 * refused, tagged on the league as read again.
 */
class LeagueSignUpDivisionRefusalTest {
    private val main = TestMain()
    private val stores = mutableListOf<ViewModelStore>()

    @Before fun setUp() = main.start()

    @After fun tearDown() {
        stores.forEach { it.clear() }
        main.stop()
    }

    /** A division as a `LeagueDetails` read returns it. */
    private data class Read(
        val id: String,
        val status: String = "open",
        val teams: Boolean = true,
        val individuals: Boolean = false,
        val isFull: Boolean = false,
        val isFullIndividuals: Boolean = false,
        val teamIds: List<String> = emptyList(),
    ) {
        val json get() = """{"id":"$id","name":"$id","isFull":$isFull,"isFullIndividuals":$isFullIndividuals,"registration":{"status":"$status","restrictions":{"teams":{"allowed":$teams},"individuals":{"allowed":$individuals}}},"teams":[${teamIds.joinToString(",") { """{"id":"$it","name":"$it"}""" }}]}"""
        val division get() = LeagueDivision(
            Id(id), id, DivisionAvailability.of(status, teams, individuals, isFull, isFullIndividuals), emptySet(), emptyList(),
        )
    }

    private fun detail(divisions: List<LeagueDivision>) = LeagueDetail(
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
        teamPriceSubunits = 0,
        individualPriceSubunits = 0,
        divisions = divisions,
        viewerTeams = listOf(LeagueTeamRef(Id("t1"), "Spikers", 6, emptySet())),
        blocks = emptyList(),
    )

    private val wayOut = "This division is now full. [Pick a different one](sessions://activity/1?view=divisions)."

    /** Checkout refuses with [formattedMessage]; the league reads again as [readAgain] (no league while null). */
    private fun server(formattedMessage: String?, readAgain: List<Read>?) = HeldGiftCardTestServer { name, _ ->
        when (name) {
            "HeldGiftCards" -> HeldGiftCardTestServer.heldGiftCards(0)
            "LeagueEntryCheckout" -> {
                val formatted = formattedMessage?.let { "\"$it\"" } ?: "null"
                """{"checkout":{"purchase":null,"checkoutSession":null,"errors":[{"field":"items.0","message":"This division is now full.","formattedMessage":$formatted}]}}"""
            }
            "LeagueDetails" -> readAgain?.let { divisions ->
                """{"me":null,"activity":{"id":"l1","name":"Monday Volleyball","registration":{"status":"open"},"divisions":[${divisions.joinToString(",") { it.json }}]}}"""
            } ?: """{"me":null,"activity":null}"""
            else -> null
        }
    }

    private fun model(
        server: HeldGiftCardTestServer,
        divisions: List<Read>,
        uploadIcon: (suspend (ByteArray) -> TeamIcon)? = null,
    ): LeagueSignUpViewModel {
        val vm = LeagueSignUpViewModel(
            LeaguesRepository(server.client(), "https://example.test"),
            detail(divisions.map { it.division }),
            uploadIcon,
        )
        return ViewModelProvider(
            ViewModelStore().also { stores += it },
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = vm as T
            },
        )[LeagueSignUpViewModel::class.java]
    }

    private fun refused(
        divisions: List<Read>,
        readAgain: List<Read>?,
        formattedMessage: String? = wayOut,
        uploadIcon: (suspend (ByteArray) -> TeamIcon)? = null,
    ): Pair<LeagueSignUpViewModel, HeldGiftCardTestServer> {
        val server = server(formattedMessage, readAgain)
        val vm = model(server, divisions, uploadIcon)
        main.on { vm.submit { _, _ -> CheckoutOutcome.Completed } }
        main.eventually("refused") { vm.state.value.error != null && !vm.state.value.submitting }
        if (formattedMessage != null) main.eventually("read again") { server.calls("LeagueDetails").isNotEmpty() }
        return vm to server
    }

    private fun LeagueSignUpViewModel.tag(id: String) = unavailability(pickerDivisions().first { it.id == Id(id) })

    @Test fun aFullDivisionStaysTaggedAndTheOneLeftIsPicked() {
        val (vm, _) = refused(
            listOf(Read("A"), Read("B")),
            readAgain = listOf(Read("A", isFull = true), Read("B")),
        )
        main.eventually("tagged on the fresh read") { vm.state.value.freshDivisions.isNotEmpty() }

        main.on {
            assertTrue(vm.offersOtherDivision())
            // Pay can't send the entry back to the division that refused it.
            assertFalse(vm.canSubmit())
            // The refused division stays in the picker, tagged as the web tags it.
            assertEquals(listOf(Id("A"), Id("B")), vm.pickerDivisions().map { it.id })
            assertEquals(LeagueRegistrationState.Full, vm.tag("A"))
            assertNull(vm.tag("B"))

            vm.pickDifferentDivision()
            assertNull(vm.state.value.error)
            assertFalse(vm.offersOtherDivision())
            assertEquals(Id("B"), vm.state.value.divisionId)
            assertTrue(vm.canSubmit())
            assertTrue(vm.showsDivisionPicker())
            assertEquals(LeagueRegistrationState.Full, vm.tag("A"))
        }
    }

    @Test fun theDivisionThatFilledShowsItsTeamsAsReadAgain() {
        val (vm, _) = refused(
            listOf(Read("A"), Read("B")),
            readAgain = listOf(Read("A", isFull = true, teamIds = listOf("t5")), Read("B")),
        )
        main.eventually("tagged on the fresh read") { vm.state.value.freshDivisions.isNotEmpty() }

        // "1 team · Full", not the "0 teams" the sheet opened on.
        main.on { assertEquals(setOf(Id("t5")), vm.pickerDivisions().first { it.id == Id("A") }.teamIds) }
    }

    @Test fun severalSiblingsAreLeftForTheBuyerToPick() {
        val (vm, _) = refused(
            listOf(Read("A"), Read("B"), Read("C")),
            readAgain = listOf(Read("A", isFull = true), Read("B"), Read("C")),
        )
        main.eventually("tagged on the fresh read") { vm.state.value.freshDivisions.isNotEmpty() }

        main.on {
            vm.pickDifferentDivision()
            assertNull(vm.state.value.divisionId)
            assertEquals(3, vm.pickerDivisions().size)
            assertEquals(LeagueRegistrationState.Full, vm.tag("A"))
            assertTrue(vm.showsDivisionPicker())
        }
    }

    @Test fun aDivisionOutOfTeamPlacesStillTakesAFreeAgent() {
        val (vm, _) = refused(
            listOf(Read("A", individuals = true), Read("B", individuals = true)),
            readAgain = listOf(Read("A", individuals = true, isFull = true), Read("B", individuals = true)),
        )
        main.eventually("tagged on the fresh read") { vm.state.value.freshDivisions.isNotEmpty() }

        main.on {
            assertEquals(LeagueRegistrationState.Full, vm.tag("A"))
            // Unavailable for the kind of entry refused only.
            vm.selectMode(LeagueSignUpViewModel.Mode.Individual)
            assertNull(vm.tag("A"))
            vm.selectDivision(Id("A"))
            assertEquals(Id("A"), vm.state.value.divisionId)
            assertEquals(LeagueSignUpViewModel.Mode.Individual, vm.state.value.mode)
            assertTrue(vm.canSubmit())
        }
    }

    @Test fun aDivisionThatClosedIsTaggedClosed() {
        val (vm, _) = refused(
            listOf(Read("A"), Read("B")),
            readAgain = listOf(Read("A", status = "closed"), Read("B")),
        )
        main.eventually("tagged on the fresh read") { vm.state.value.freshDivisions.isNotEmpty() }

        main.on { assertEquals(LeagueRegistrationState.Closed, vm.tag("A")) }
    }

    @Test fun aFailedReadStillTagsTheRefusedDivision() {
        val (vm, _) = refused(listOf(Read("A"), Read("B")), readAgain = null)

        main.on {
            assertTrue(vm.offersOtherDivision())
            assertEquals(LeagueRegistrationState.Full, vm.tag("A"))
            assertFalse(vm.canSubmit())
        }
    }

    @Test fun aDivisionFullWhenTheSheetOpenedIsShownTagged() {
        val vm = model(server(null, null), listOf(Read("A"), Read("B", isFull = true)))

        main.on {
            assertTrue(vm.showsDivisionPicker())
            assertEquals(Id("A"), vm.state.value.divisionId)
            assertEquals(LeagueRegistrationState.Full, vm.tag("B"))
            // A tagged division can't be chosen.
            vm.selectDivision(Id("B"))
            assertEquals(Id("A"), vm.state.value.divisionId)
        }
    }

    @Test fun aSiblingFullWhenTheSheetOpenedIsOfferedOnceTheLeagueReadsItOpen() {
        // B was full when the sheet opened; the server found it open again, and the league read
        // after the refusal says so: it is the division "Pick a different one" hands over.
        val (vm, _) = refused(
            listOf(Read("A"), Read("B", isFull = true)),
            readAgain = listOf(Read("A", isFull = true), Read("B")),
        )
        main.eventually("tagged on the fresh read") { vm.state.value.freshDivisions.isNotEmpty() }

        main.on {
            assertNull(vm.tag("B"))
            assertTrue(vm.offersOtherDivision())
            vm.pickDifferentDivision()
            assertEquals(Id("B"), vm.state.value.divisionId)
            assertTrue(vm.canSubmit())
        }
    }

    @Test fun anIconErrorAfterARefusalDropsTheOffer() {
        val (vm, _) = refused(
            listOf(Read("A"), Read("B")),
            readAgain = listOf(Read("A", isFull = true), Read("B")),
            uploadIcon = { TeamIcon(Id("i1"), null) },
        )
        main.eventually("tagged on the fresh read") { vm.state.value.freshDivisions.isNotEmpty() }

        main.on {
            assertTrue(vm.offersOtherDivision())
            // A picture that couldn't be read: the error is the icon's, not the division's.
            vm.uploadNewTeamIcon(null)
            assertTrue(vm.state.value.error != null)
            assertFalse(vm.offersOtherDivision())
        }
    }

    @Test fun noOfferWhenTheSheetHasNoDivisionLeftToPick() {
        // B was full when the sheet opened and the league couldn't be read again, so there's
        // nothing for "Pick a different one" to hand over.
        val (vm, _) = refused(listOf(Read("A"), Read("B", isFull = true)), readAgain = null)

        main.on {
            assertFalse(vm.offersOtherDivision())
            assertTrue(vm.state.value.error != null)
            assertEquals(2, vm.pickerDivisions().size)
        }
    }

    @Test fun noWayOutKeepsThePlainRefusal() {
        val (vm, server) = refused(listOf(Read("A"), Read("B")), readAgain = null, formattedMessage = null)

        main.on {
            assertFalse(vm.offersOtherDivision())
            assertNull(vm.tag("A"))
            assertEquals(Id("A"), vm.state.value.divisionId)
            assertTrue(server.calls("LeagueDetails").isEmpty())
        }
    }
}
