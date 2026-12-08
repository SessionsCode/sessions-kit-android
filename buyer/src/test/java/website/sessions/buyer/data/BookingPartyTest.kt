package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant

/** The same cases as the web's `BookingParty.test.ts`, plus the add-a-guest rules and the checkout items. */
class BookingPartyTest {
    /** The app's own `Json` settings, from `AppContainer`. */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    private fun guest(name: String = "", email: String = "") = PartyGuest("guest-1", name, email)

    @Test fun readsTheBusinessSettingDefaultingToAName() {
        assertEquals(GuestDetailsRequirement.None, GuestDetailsRequirement.from("none"))
        assertEquals(GuestDetailsRequirement.NameAndEmail, GuestDetailsRequirement.from("nameAndEmail"))
        assertEquals(GuestDetailsRequirement.Name, GuestDetailsRequirement.from("name"))
        assertEquals(GuestDetailsRequirement.Name, GuestDetailsRequirement.from(null))
    }

    @Test fun asksForANameByDefaultWithEmailOptional() {
        assertEquals(GuestProblem.Name, BookingParty.problem(guest(), GuestDetailsRequirement.Name))
        assertNull(BookingParty.problem(guest(name = "Robin Ash"), GuestDetailsRequirement.Name))
        assertFalse(BookingParty.complete(listOf(guest()), GuestDetailsRequirement.Name))
        assertTrue(BookingParty.complete(listOf(guest(name = "Robin Ash")), GuestDetailsRequirement.Name))
    }

    @Test fun asksForBothWhenTheBusinessRequiresAnEmail() {
        assertEquals(GuestProblem.Email, BookingParty.problem(guest(name = "Robin Ash"), GuestDetailsRequirement.NameAndEmail))
        assertNull(BookingParty.problem(guest("Robin Ash", "robin@example.com"), GuestDetailsRequirement.NameAndEmail))
    }

    @Test fun booksAnUnnamedGuestWhenTheBusinessAsksForNothing() {
        assertTrue(BookingParty.complete(listOf(guest()), GuestDetailsRequirement.None))
        assertEquals(GuestParticipant(null, null), BookingParty.participant(guest("  ", " ")))
    }

    @Test fun refusesAMistypedAddressWhateverTheSetting() {
        for (requirement in GuestDetailsRequirement.entries) {
            assertEquals(GuestProblem.Email, BookingParty.problem(guest("Robin", "robin@"), requirement))
        }
    }

    @Test fun sendsTrimmedDetails() {
        assertEquals(GuestParticipant("Sam", "sam@example.com"), BookingParty.participant(guest("  Sam ", " sam@example.com ")))
    }

    @Test fun addsAGuestOnlyWhereTheSessionTakesThem() {
        fun can(
            mode: ParticipantsMode = ParticipantsMode.Both,
            tickets: Boolean = false,
            waitlist: Boolean = false,
            signedIn: Boolean = true,
            family: Boolean = false,
            size: Int = 1,
        ) = BookingParty.canAddGuest(mode, tickets, waitlist, signedIn, family, size)

        assertTrue(can())
        assertTrue(can(mode = ParticipantsMode.GuestOnly))
        assertFalse(can(mode = ParticipantsMode.SelfOnly))
        // A ticket order counts its people on the steppers.
        assertFalse(can(tickets = true))
        assertFalse(can(waitlist = true))
        assertFalse(can(signedIn = false))
        assertFalse(can(family = true))
        assertTrue(can(size = BookingParty.MAX_SIZE - 1))
        assertFalse(can(size = BookingParty.MAX_SIZE))
    }

    @Test fun fillsRowsInTheOrderSpotsArePicked() {
        assertEquals(listOf("b12", "b14", null), BookingParty.assignSpots(emptyList(), listOf("b12", "b14"), 3))
    }

    @Test fun keepsEachRowOnItsSpotWhenAReReadReordersTheHolds() {
        assertEquals(listOf("b12", "b14"), BookingParty.assignSpots(listOf("b12", "b14"), listOf("b14", "b12"), 2))
    }

    @Test fun givesANewlyPickedSpotToTheRowWhoseSpotWasLetGo() {
        assertEquals(listOf("b20", "b14"), BookingParty.assignSpots(listOf("b12", "b14"), listOf("b14", "b20"), 2))
    }

    @Test fun dropsRowsPastThePartySize() {
        assertEquals(listOf("b12"), BookingParty.assignSpots(listOf("b12", "b14"), listOf("b12"), 1))
        assertEquals(emptyList<String?>(), BookingParty.assignSpots(listOf("b12"), listOf("b12"), 0))
    }

    @Test fun freesARowWhoseSpotWasLetGo() {
        assertEquals(listOf("b12", null), BookingParty.assignSpots(listOf("b12", "b14"), listOf("b12"), 2))
    }

    @Test fun checkoutSendsAnItemAPersonEachWithTheirSpot() {
        val order = SessionOrder(
            sessionId = Id("s1"),
            prices = null,
            spotIds = listOf(Id("gid://Sessions/Spot/b1-0-0")),
            guests = listOf(
                PartyGuestOrder(PartyGuest("guest-1", " Robin ", ""), Id("gid://Sessions/Spot/b1-0-1")),
                PartyGuestOrder(PartyGuest("guest-2", "", "")),
            ),
            spotHolderKey = "checkout:k",
            creditId = Id("ent1"),
            discountCode = null,
            giftCardCode = null,
            tipAmount = null,
            formData = null,
        )
        val input = order.input(null)
        assertEquals(3, input.items.size)
        val encoded = json.encodeToString(SessionCheckoutInput.serializer(), input)
        assertTrue(
            encoded,
            encoded.contains(
                """{"session":{"id":"s1","participant":{"self":true},"spots":["gid://Sessions/Spot/b1-0-0"],"spotHolderKey":"checkout:k","useEntitlement":"ent1"}}""",
            ),
        )
        assertTrue(
            encoded,
            encoded.contains(
                """{"session":{"id":"s1","participant":{"guest":{"name":"Robin"}},"spots":["gid://Sessions/Spot/b1-0-1"],"spotHolderKey":"checkout:k","useEntitlement":"ent1"}}""",
            ),
        )
        // A guest with no spot and no details: a place in the party, nothing more.
        assertTrue(
            encoded,
            encoded.contains("""{"session":{"id":"s1","participant":{"guest":{}},"spotHolderKey":"checkout:k","useEntitlement":"ent1"}}"""),
        )
    }

    @Test fun anOrderWithoutGuestsSendsOneItem() {
        val order = SessionOrder(
            sessionId = Id("s1"),
            prices = null,
            spotHolderKey = null,
            creditId = null,
            discountCode = null,
            giftCardCode = null,
            tipAmount = null,
            formData = null,
        )
        assertEquals(1, order.input(null).items.size)
    }

    @Test fun aPricePreviewNamesAGuestStillBeingTyped() {
        val guests = listOf(
            PartyGuest("guest-1", name = "Robin Ash", email = "robin@example.com"),
            PartyGuest("guest-2"),
            PartyGuest("guest-3", name = "  ", email = "half@"),
        )
        val quoted = BookingParty.quoted(guests, { "Guest $it" })
        // A named guest goes as named; an unnamed one under their row's placeholder, with no email.
        assertEquals(PartyGuest("guest-1", "Robin Ash", "robin@example.com"), quoted[0])
        assertEquals(PartyGuest("guest-2", "Guest 2", ""), quoted[1])
        assertEquals(PartyGuest("guest-3", "Guest 3", ""), quoted[2])
        // Every quoted guest is one the server prices, whatever the business asks for.
        assertTrue(quoted.drop(1).all { BookingParty.problem(it, GuestDetailsRequirement.Name) == null })
        // Booking only for a guest, the guests added after them count on from 2.
        assertEquals("Guest 3", BookingParty.quoted(listOf(PartyGuest("g")), { "Guest $it" }, firstNumber = 3).single().name)
    }

    @Test fun aQuoteCountsAGuestUnderNameAndEmailToo() {
        val guests = listOf(
            PartyGuest("guest-1", name = "Robin Ash", email = "robin@example.com"),
            PartyGuest("guest-2"),
            PartyGuest("guest-3", name = "Sam", email = "half@"),
        )
        val quoted = BookingParty.quoted(guests, { "Guest $it" }, requirement = GuestDetailsRequirement.NameAndEmail)
        assertEquals(PartyGuest("guest-1", "Robin Ash", "robin@example.com"), quoted[0])
        assertEquals(PartyGuest("guest-2", "Guest 2", BookingParty.QUOTE_GUEST_EMAIL), quoted[1])
        assertEquals(PartyGuest("guest-3", "Sam", BookingParty.QUOTE_GUEST_EMAIL), quoted[2])
        // The stand-in is what the server would ask for, so no guest is refused and the total is whole.
        assertTrue(BookingParty.complete(quoted, GuestDetailsRequirement.NameAndEmail))
        // A half-typed address is dropped where the business doesn't need one.
        assertEquals("", BookingParty.quotedEmail("half@", GuestDetailsRequirement.Name))
        assertEquals("robin@example.com", BookingParty.quotedEmail("robin@example.com", GuestDetailsRequirement.None))
    }

    @Test fun theFirstRowSwitchedToAGuestNeedsANameAndAnEmailOnlyWhenAsked() {
        assertEquals(GuestProblem.Name, BookingParty.primaryGuestProblem("", "", GuestDetailsRequirement.Name))
        // No email: the booker gets the confirmation.
        assertNull(BookingParty.primaryGuestProblem("Robin", "", GuestDetailsRequirement.Name))
        assertNull(BookingParty.primaryGuestProblem("Robin", "", GuestDetailsRequirement.None))
        assertEquals(GuestProblem.Email, BookingParty.primaryGuestProblem("Robin", "", GuestDetailsRequirement.NameAndEmail))
        assertEquals(GuestProblem.Email, BookingParty.primaryGuestProblem("Robin", "robin@", GuestDetailsRequirement.Name))
        assertNull(BookingParty.primaryGuestProblem("Robin", "robin@example.com", GuestDetailsRequirement.NameAndEmail))
    }
}
