package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.ui.sessions.SessionBookingViewModel
import website.sessions.buyer.ui.sessions.donationMessageSpans
import website.sessions.buyer.ui.sessions.webUrl
import website.sessions.buyer.R
import website.sessions.core.util.UiText
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant

/** The same cases as the iOS `SessionBookingTests.swift`. */
class SessionBookingTest {
    /** The app's own `Json` settings, from `AppContainer`. */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    private fun session(
        availability: String = "open",
        mode: String = "both",
        waitlist: Boolean = false,
        myBooking: String? = null,
        minimumAge: Int? = null,
        prices: String = "[]",
        spotMap: String = "null",
        donations: String = "",
        activityType: String? = null,
        paymentResolution: String = """{"covered":false,"price":2000,"options":[
                {"__typename":"MembershipGuestPassPaymentOption","creditCost":1,"entitlement":{"id":"e1","creditsRemaining":null,"guestCreditsRemaining":3},"membership":{"id":"m1","name":"Unlimited"}}]}""",
        highDemand: Boolean = false,
    ): BookableSession {
        val booking = myBooking?.let { """{"id":"b1","status":"$it","admissions":1,"waitlistPosition":2,"spot":null}""" } ?: "null"
        val age = minimumAge?.let { """{"minimumAge":$it,"maximumAge":null}""" } ?: "null"
        val text = """
            {"me":{"managedChildren":[
                {"id":"c1","age":9,"user":{"name":{"full":"Maya"}}},
                {"id":"c2","age":null,"user":{"name":{"full":"Leo"}}}]},
             "session":{"id":"s1","name":"Flow","startAt":"2026-09-20T14:00:00Z","endAt":null,"status":"scheduled",
              "price":2000,"availability":"$availability","admissionCount":10,
              "calendar":{"url":"https://example.test/s1.ics","googleUrl":"https://calendar.google.com/x"},
              "location":null,
              "activity":{"id":"a1","name":"Flow","type":${activityType?.let { "\"$it\"" } ?: "null"},"description":null,"stripePublishableKey":"pk_test","coverImage":null,
                          "business":{"id":"b","name":"Studio"},"registrationBlocks":[]},
              "registration":{"status":"open","acceptsTips":false,"highDemand":$highDemand,$donations
                              "restrictions":{"individuals":{"allowed":true,"limit":12},"age":$age},
                              "waitlist":{"enabled":$waitlist,"automatic":false,"countVisibility":"visible"},
                              "participants":{"mode":"$mode"}},
              "prices":$prices,"myBooking":$booking,"spotMap":$spotMap,
              "paymentResolution":$paymentResolution}}
        """.trimIndent()
        val data = json.decodeFromString(SessionBookingData.serializer(), text)
        return requireNotNull(data.session?.toDomain(data.me))
    }

    @Test fun aFreeSessionsTicketsAreBookedFromYourBookingWithNoCheckoutToStack() {
        // #6963's `isFreeSession`: free, and no way to pay to choose between.
        val free = """{"covered":false,"price":0,"options":[]}"""
        val prices = """[{"id":"p1","selection":"chosen","name":"Regular","amount":0,"effectiveAmount":0,"feeAmount":0,"onSale":true}]"""
        val tickets = session(prices = prices, paymentResolution = free)
        assertTrue(tickets.isFree)
        val state = SessionBookingViewModel.State(tickets, "key", TicketSelection(tickets.ticketTypes, tickets.remainingCapacity, tickets.maxTicketsPerOrder), form = RegistrationFormState(tickets.blocks))
        assertTrue(state.hasChoices)
        assertFalse(state.hasCheckoutStep)
        // Its Book says "Get tickets" only for a performance: a free yoga class with prices still says "Book".
        assertTrue(session(prices = prices, paymentResolution = free, activityType = "performance.theater").freeBookingSaysGetTickets)
        assertFalse(session(prices = prices, paymentResolution = free, activityType = "fitness.yoga").freeBookingSaysGetTickets)
        // A free seated class with no ticket types says "Book", whatever its type.
        assertFalse(session(paymentResolution = free, activityType = "performance.theater").freeBookingSaysGetTickets)

        // A paid session always offers the card: its tickets keep Checkout.
        val card = """{"covered":false,"price":2000,"options":[{"__typename":"CardPaymentOption"}]}"""
        val paid = session(prices = prices, paymentResolution = card)
        assertFalse(paid.isFree)
        assertFalse(session(prices = prices, paymentResolution = card, activityType = "performance.theater").freeBookingSaysGetTickets)
        assertTrue(SessionBookingViewModel.State(paid, "key", TicketSelection(paid.ticketTypes, paid.remainingCapacity, paid.maxTicketsPerOrder), form = RegistrationFormState(paid.blocks)).hasCheckoutStep)

        // Free at a price of nothing, but with a pass to spend: still a way to pay to choose.
        assertFalse(session(paymentResolution = """{"covered":false,"price":0,"options":[{"__typename":"PassPaymentOption","creditCost":1,"entitlement":{"id":"e1","creditsRemaining":3}}]}""").isFree)

        // A sellout's waiting room keeps its step: the line comes before the picking.
        val line = session(prices = prices, paymentResolution = free, highDemand = true)
        assertTrue(SessionBookingViewModel.State(line, "key", TicketSelection(line.ticketTypes, line.remainingCapacity, line.maxTicketsPerOrder), form = RegistrationFormState(line.blocks)).hasCheckoutStep)
    }

    @Test fun onlyAPerformanceCallsItsPlacesTickets() {
        // The web's `activitySaysTickets`: a spin class with Member and Drop-in prices lists
        // "Prices", counts "2 spots" and asks to "Choose spots"; a show keeps its tickets.
        assertFalse(session(activityType = "fitness.cycling").saysTickets)
        assertFalse(session(activityType = "fitness.yoga").saysTickets)
        assertTrue(session(activityType = "performance.theater").saysTickets)
        assertTrue(session(activityType = "film.screening").saysTickets)
        // No type keeps the ticket words its price list earns.
        assertTrue(session(activityType = null).saysTickets)
    }

    @Test fun aClassWithAPriceNeverTalksAboutTicketsOrSeats() {
        val price = """[{"id":"p1","selection":"chosen","name":"Drop-in","amount":2000,"effectiveAmount":2000,"feeAmount":0,"onSale":true}]"""
        // Wheels with a session price sells ticket types underneath, and still says "Book" and "3 spots".
        val wheels = session(activityType = "fitness.cycling", prices = price)
        assertTrue(wheels.isTicketed)
        assertFalse(wheels.saysTicketsForPlaces)
        // A show keeps its tickets and seats.
        val show = session(activityType = "performance.theater", prices = price)
        assertTrue(show.saysTicketsForPlaces)
        // Nothing sold as tickets has none to talk about, whatever the activity's type says.
        assertFalse(session(activityType = "performance.theater").saysTicketsForPlaces)
    }

    @Test fun aPassLeavesThePerTicketFeeItsPriceChargesToTheCard() {
        // Regular charges its $6 fee on pass seats; Student lets the pass cover it; a policy this
        // client doesn't know reads as charged, as on the web and iOS.
        fun price(id: String, policy: String) =
            """{"id":"$id","selection":"chosen","name":"$id","description":null,"amount":6900,"effectiveAmount":7500,
                 "feeAmount":600,"feeEntitlementPolicy":"$policy","maxPerOrder":null,"available":null,"onSale":true}"""
        val detail = session(prices = "[${price("regular", "charged")},${price("student", "covered")},${price("guest", "guestOnly")}]")
        val fees = detail.ticketTypes.associate { it.id.raw to it.feeOnEntitlement }
        assertEquals(mapOf("regular" to 600, "student" to 0, "guest" to 600), fees)

        val (regular, student) = detail.ticketTypes
        val tickets = TicketSelection(detail.ticketTypes, remainingCapacity = null)
            .withQuantity(regular, 2)
            .withQuantity(student, 1)
        assertEquals(1200, tickets.feeOnEntitlement)
    }

    @Test fun theSummaryListsTicketsWithoutTheirFeeAndEachFeeOnceAddingUpToTheSubtotal() {
        fun price(id: String, name: String, amount: Int, fee: Int, feeName: String?) =
            """{"id":"$id","selection":"chosen","name":"$name","amount":$amount,"effectiveAmount":$amount,
                 "feeAmount":$fee,"feeName":${feeName?.let { "\"$it\"" }},"onSale":true}"""
        val detail = session(
            prices = "[${price("adult", "Adult", 3600, 600, "Facility fee")}," +
                "${price("child", "Child", 2600, 600, "Facility fee")}," +
                "${price("vip", "VIP", 5000, 0, null)}]",
        )
        val (adult, child, vip) = detail.ticketTypes
        val tickets = TicketSelection(detail.ticketTypes, remainingCapacity = null)
            .withQuantity(adult, 2)
            .withQuantity(child, 1)
            .withQuantity(vip, 1)
        assertEquals(
            listOf(TicketLine("Adult", 2, 6000), TicketLine("Child", 1, 2000), TicketLine("VIP", 1, 5000)),
            tickets.pickedLines,
        )
        // One charge across the bands that carry the same fee.
        assertEquals(listOf(TicketFeeLine("Facility fee", 600, 3)), tickets.feeLines)
        assertEquals(tickets.subtotal(0), tickets.pickedLines.sumOf { it.amount } + tickets.feeLines.sumOf { it.amount })
    }

    @Test fun aPassSpendsItsCostForEveryPlaceInTheParty() {
        val pack = BookingCreditOption(Id("e1"), "10-class pack", creditsRemaining = 2)
        // Two credits cover two tickets, not three: each place spends one.
        assertTrue(pack.covers(2))
        assertFalse(pack.covers(3))
        assertEquals(3, pack.credits(3))
        // An empty basket still books one place.
        assertEquals(1, pack.credits(0))

        val pricey = BookingCreditOption(Id("e2"), "Pack", creditsRemaining = 5, creditCost = 2)
        assertTrue(pricey.covers(2))
        assertFalse(pricey.covers(3))

        // An unlimited membership covers any party.
        val unlimited = BookingCreditOption(Id("e3"), "Unlimited", creditsRemaining = null, kind = BookingCreditOption.Kind.Membership)
        assertTrue(unlimited.covers(40))
    }

    @Test fun grantsOfOnePassAreOneRow() {
        val drop = Id("p1")
        val soonest = BookingCreditOption(Id("e1"), "Drop-In Class", creditsRemaining = 3, productId = drop)
        val later = BookingCreditOption(Id("e2"), "Drop-In Class", creditsRemaining = 4, productId = drop)
        val other = BookingCreditOption(Id("e3"), "10 Class Package", creditsRemaining = 1, productId = Id("p2"))
        // One row per pass, its balances summed, spending the soonest grant.
        val offered = BookingCreditOption.offered(listOf(soonest, later, other), 1)
        assertEquals(listOf(Id("e1"), Id("e3")), offered.map { it.id })
        assertEquals(7, offered.first().creditsRemaining)
        // A party of four skips the grant that can't cover it.
        val party = BookingCreditOption.offered(listOf(soonest, later, other), 4)
        assertEquals(listOf(Id("e2")), party.map { it.id })
        assertEquals(7, party.first().creditsRemaining)
        // A grant with no product named stays its own row.
        val loose = BookingCreditOption(Id("e4"), "Pass", creditsRemaining = 2)
        val looseToo = BookingCreditOption(Id("e5"), "Pass", creditsRemaining = 2)
        assertEquals(2, BookingCreditOption.offered(listOf(loose, looseToo), 1).size)
    }

    @Test fun anUnlimitedPassCoversItsHoldersOwnPlaceAndCountsNothingDown() {
        // A pass with no balance is unlimited: never "not enough credits" for its holder's own place.
        val unlimited = BookingCreditOption(Id("e1"), "30 days unlimited", creditsRemaining = null, kind = BookingCreditOption.Kind.Pass, productId = Id("p1"))
        assertTrue(unlimited.isUnlimited)
        assertTrue(unlimited.covers(1))
        // ...but it never pays for a guest: a party of two or more isn't covered by it.
        assertFalse(unlimited.covers(2))
        // An appointment's increments are still one person's place.
        assertTrue(unlimited.covers(3, places = 1))
        // An unlimited membership still covers any party.
        assertTrue(unlimited.copy(kind = BookingCreditOption.Kind.Membership).covers(12))
        // No "N left" beside its name.
        assertEquals("30 days unlimited", unlimited.label(1))
        // Offered to a party of one, not to a party of two (a capped pack still is).
        val pack = BookingCreditOption(Id("e2"), "2-class pack", creditsRemaining = 2, productId = Id("p2"))
        assertEquals(listOf(Id("e1"), Id("e2")), BookingCreditOption.offered(listOf(unlimited, pack), 1).map { it.id })
        assertEquals(listOf(Id("e2")), BookingCreditOption.offered(listOf(unlimited, pack), 2).map { it.id })
        assertEquals(listOf(Id("e1")), BookingCreditOption.offered(listOf(unlimited), 3, places = 1).map { it.id })
        // A second grant of it keeps the row unlimited.
        val again = unlimited.copy(id = Id("e3"))
        assertEquals(null, BookingCreditOption.offered(listOf(unlimited, again), 1).single().creditsRemaining)
        // What is left after the booking: nothing to count.
        assertEquals(BookedPayment.Credit("30 days unlimited", null, entitlementId = Id("e1")), BookedPayment.of(unlimited, 1, 0))
    }

    @Test fun anUnlimitedPassGoneByTheClassIsNotOffered() {
        // Expires Dec 5: a Dec 3 class is inside it, a Dec 7 class is not. Checkout refuses that
        // one, so it isn't offered, nor preselected.
        val expires = Instant.parse("2026-12-05T00:00:00Z")
        val unlimited = BookingCreditOption(
            Id("e1"), "Unlimited week", creditsRemaining = null, kind = BookingCreditOption.Kind.Pass,
            productId = Id("p1"), expiresAt = expires,
        )
        assertEquals(listOf(Id("e1")), BookingCreditOption.offered(listOf(unlimited), 1, startsAt = Instant.parse("2026-12-03T18:00:00Z")).map { it.id })
        assertTrue(BookingCreditOption.offered(listOf(unlimited), 1, startsAt = Instant.parse("2026-12-07T18:00:00Z")).isEmpty())
        // A class that starts the moment it expires is after it too.
        assertTrue(BookingCreditOption.offered(listOf(unlimited), 1, startsAt = expires).isEmpty())
        // No expiry yet (its clock starts at its first class): offered.
        val firstClass = unlimited.copy(id = Id("e2"), productId = Id("p2"), expiresAt = null)
        assertEquals(listOf(Id("e2")), BookingCreditOption.offered(listOf(firstClass), 1, startsAt = Instant.parse("2026-12-07T18:00:00Z")).map { it.id })
        // A counted pass is spent when it's booked, as checkout does: still offered.
        val pack = BookingCreditOption(Id("e3"), "5 Pack", creditsRemaining = 5, productId = Id("p3"), expiresAt = expires)
        assertEquals(listOf(Id("e3")), BookingCreditOption.offered(listOf(pack), 1, startsAt = Instant.parse("2026-12-07T18:00:00Z")).map { it.id })
    }

    @Test fun anUnlimitedPassToBuyHasNoPerClassPriceOrBestValue() {
        val options = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(CreditOptionDto.serializer()),
            """[{"__typename":"BuyPassPaymentOption","passes":[
                 {"id":"month","name":"30 days unlimited","price":12000,"effectivePrice":12000,"sessionCount":null},
                 {"id":"ten","name":"10 Class Package","price":20000,"effectivePrice":20000,"sessionCount":10},
                 {"id":"five","name":"5 Class Package","price":12500,"effectivePrice":12500,"sessionCount":5}
               ]}]""",
        )
        val passes = BuyablePass.offered(options)
        val month = passes.first { it.id == Id("month") }
        assertTrue(month.isUnlimited)
        assertEquals(null, month.sessionCount)
        assertEquals(null, month.perSessionPrice)
        // It covers its holder's own place, never a guest's.
        assertTrue(month.covers(1))
        assertFalse(month.covers(2))
        // "Best value" compares the counted packs only: $20/class beats $25/class.
        assertEquals(Id("ten"), BuyablePass.bestValueId(passes))
        assertEquals(null, BuyablePass.bestValueId(listOf(month, passes.first { it.id == Id("ten") })))
    }

    @Test fun introOffersLeadCheapestFirstAndADearPassIsNeverPicked() {
        // TREMBLE's catalog order: the packs first, the intro offers last.
        val options = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(CreditOptionDto.serializer()),
            """[{"__typename":"BuyPassPaymentOption","passes":[
                 {"id":"ten","name":"10 Class Package","price":39500,"effectivePrice":39500,"sessionCount":10},
                 {"id":"drop","name":"Drop-In Class","price":4200,"effectivePrice":4200,"sessionCount":1},
                 {"id":"learn","name":"Learn to TREMBLE 5 Pack","price":9900,"effectivePrice":9900,"sessionCount":5,"purchaseRules":{"introOffer":true}},
                 {"id":"first","name":"First Timer Class","price":3000,"effectivePrice":3000,"sessionCount":1,"purchaseRules":{"introOffer":true}}
               ]}]""",
        )
        val passes = BuyablePass.offered(options)
        assertEquals(listOf("first", "learn", "ten", "drop"), passes.map { it.id.raw })
        // A $42 class: the $30 intro offer is picked for the buyer.
        assertEquals(Id("first"), BuyablePass.preselected(passes, cardSubtotal = 4200)?.id)
        // No intro offer left: a $395 pack, or a drop-in at the class's own price, leaves the card.
        val returning = passes.filterNot { it.introOffer }
        assertEquals(null, BuyablePass.preselected(returning, cardSubtotal = 4200))
        assertEquals(null, BuyablePass.preselected(returning.filter { it.id == Id("drop") }, cardSubtotal = 4200))
    }

    @Test fun theCreditLabelSaysWhatAPartySpends() {
        val pack = BookingCreditOption(Id("e1"), "10-class pack", creditsRemaining = 10)
        assertEquals("10-class pack · 10 left", pack.label())
        assertEquals("10-class pack · uses 3 of 10 left", pack.label(3))
        assertEquals("Unlimited", BookingCreditOption(Id("e3"), "Unlimited", creditsRemaining = null).label(3))
    }

    @Test fun readsTheDonationMessageWhenTheServerSendsOne() {
        val older = session()
        assertFalse(older.acceptsDonations)
        assertEquals(null, older.donationMessage)

        val none = session(donations = """"acceptsDonations":true,"donationMessage":null,""")
        assertTrue(none.acceptsDonations)
        assertEquals(null, none.donationMessage)

        val message = session(donations = """"acceptsDonations":true,"donationMessage":"Help us **rebuild** the [court](https://example.test/court).",""")
        assertEquals("Help us **rebuild** the [court](https://example.test/court).", message.donationMessage)
    }

    @Test fun theDonationMessageKeepsItsLineBreaksAndOpensOnlyWebLinks() {
        val spans = donationMessageSpans("Help us **rebuild**\n_thank you_ — [court](https://example.test/c) [call](tel:555)")
        assertEquals("Help us rebuild\nthank you — court call", spans.joinToString("") { it.text })
        assertTrue(spans.single { it.text == "rebuild" }.bold)
        assertTrue(spans.single { it.text == "thank you" }.italic)
        assertEquals("https://example.test/c", spans.single { it.text == "court" }.webUrl())
        assertEquals(null, spans.single { it.text == "call" }.webUrl())
    }

    @Test fun readsTheRulesTheSheetNeeds() {
        val detail = session(availability = "fewLeft", waitlist = true)
        assertEquals("fewLeft", detail.availability)
        assertEquals(ParticipantsMode.Both, detail.participantsMode)
        assertTrue(detail.waitlistEnabled)
        assertEquals(2000, detail.price)
        assertEquals("https://example.test/s1.ics", detail.calendarUrl)
        assertEquals(3, detail.creditOptions.first().creditsRemaining)
        assertEquals(BookingCreditOption.Kind.Membership, detail.creditOptions.first().kind)
        assertEquals(listOf("Maya", "Leo"), detail.familyMembers.map { it.name })
        assertFalse(detail.isTicketed)
    }

    @Test fun familyMembersOutsideTheAgeRuleAreShownButIneligible() {
        assertEquals(listOf(false, true), session(minimumAge = 12).familyMembers.map { it.eligible })
        assertFalse(FamilyMember.eligible(age = 70, minimumAge = null, maximumAge = 65))
    }

    @Test fun attendeeOptionsFollowTheParticipantMode() {
        val family = listOf(Attendee.Family(Id("c1")), Attendee.Family(Id("c2")))
        assertEquals(listOf(Attendee.Myself) + family + Attendee.Guest, session(mode = "both").attendeeOptions)
        assertEquals(listOf(Attendee.Myself) + family, session(mode = "selfOnly").attendeeOptions)
        assertEquals(listOf(Attendee.Guest), session(mode = "guestOnly").attendeeOptions)
        // Once the viewer has a place, a second booking is for someone else.
        assertEquals(listOf(Attendee.Guest) + family, session(mode = "both", myBooking = "confirmed").attendeeOptions)
        // A full session without a waitlist takes no guests.
        assertEquals(emptyList<Attendee>(), session(availability = "soldOut", mode = "guestOnly").attendeeOptions)
    }

    @Test fun aTicketOrderHasNoMyselfOrAGuest() {
        // The web's `participantMode` is `self` for a ticket order: it buys admissions, not one
        // attendee's place, so there is no "Who's attending" to ask, held tickets or not.
        val price = """[{"id":"p1","selection":"chosen","name":"Last Call","amount":4500,"effectiveAmount":4500,"feeAmount":250,"onSale":true}]"""
        val family = listOf(Attendee.Family(Id("c1")), Attendee.Family(Id("c2")))
        assertEquals(listOf(Attendee.Myself) + family, session(prices = price).attendeeOptions)
        assertEquals(listOf(Attendee.Myself) + family, session(prices = price, myBooking = "confirmed").attendeeOptions)
        assertEquals(listOf(Attendee.Guest), session(prices = price, mode = "guestOnly").attendeeOptions)
    }

    @Test fun aFullSessionWithAWaitlistTakesWaitlistJoins() {
        assertTrue(session(availability = "soldOut", waitlist = true).joinsWaitlist(Attendee.Myself))
        assertFalse(session(availability = "soldOut", waitlist = false).joinsWaitlist(Attendee.Myself))
        assertFalse(session(availability = "fewLeft", waitlist = true).joinsWaitlist(Attendee.Myself))
        assertFalse(session(availability = "soldOut", waitlist = true, myBooking = "offered").joinsWaitlist(Attendee.Guest))
        assertFalse(session(availability = "soldOut", waitlist = true, myBooking = "waitlisted").joinsWaitlist(Attendee.Myself))
        assertTrue(session(availability = "soldOut", waitlist = true, myBooking = "waitlisted").joinsWaitlist(Attendee.Guest))
    }

    @Test fun participantsEncodeOneBranch() {
        fun encode(attendee: Attendee, name: String? = null, email: String? = null) =
            json.encodeToString(SessionParticipant.serializer(), participantFor(attendee, name, email))
        assertEquals("""{"self":true}""", encode(Attendee.Myself))
        assertEquals("""{"familyMember":"c1"}""", encode(Attendee.Family(Id("c1"))))
        assertEquals("""{"guest":{"email":"sam@example.com"}}""", encode(Attendee.Guest, " ", "sam@example.com"))
    }

    /** Each sentence as its string resource and arguments, so the rules are checked without a Context. */
    private fun List<UiText>.keys(): List<Pair<Int, List<Any>>> =
        map { (it as UiText.Res).id to it.args.toList() }

    @Test fun cancellationCopyFollowsThePreview() {
        val money: (Int) -> String = { "$" + it / 100 }
        val partial = CancellationPreview(1500, 500, 0, 0, withinWindow = false, restoredCredits = 0, restoresGiftCard = false)
        assertEquals(
            listOf(R.string.session_cancel_released to listOf<Any>("Flow"), R.string.session_cancel_refund_fee to listOf<Any>("$5", "$15")),
            CancellationNotice.message("Flow", onWaitlist = false, preview = partial, purchaseTotal = 2000, fundedByMembership = false, money = money).keys(),
        )
        val credit = CancellationPreview(0, 0, 0, 0, withinWindow = true, restoredCredits = 1, restoresGiftCard = false)
        assertEquals(
            listOf(R.string.session_cancel_released to listOf<Any>("Flow"), R.string.session_cancel_membership_restored to emptyList<Any>()),
            CancellationNotice.message("Flow", onWaitlist = false, preview = credit, purchaseTotal = 0, fundedByMembership = true, money = money).keys(),
        )
        val late = CancellationPreview(0, 0, 700, 0, withinWindow = false, restoredCredits = 0, restoresGiftCard = false)
        assertEquals(
            listOf(
                R.string.session_cancel_released to listOf<Any>("Flow"),
                R.string.session_cancel_no_refund to emptyList<Any>(),
                R.string.session_cancel_fee_billed to listOf<Any>("$7"),
            ),
            CancellationNotice.message("Flow", onWaitlist = false, preview = late, purchaseTotal = 2000, fundedByMembership = false, money = money).keys(),
        )
        assertEquals(
            listOf(R.string.session_cancel_waitlist to listOf<Any>("Flow")),
            CancellationNotice.message("Flow", onWaitlist = true, preview = null, purchaseTotal = null, fundedByMembership = false, money = money).keys(),
        )
    }

    /** The heading says what will happen: leaving the waitlist, not cancelling the session. */
    @Test fun aWaitlistCancelIsHeadedLeaveWaitlist() {
        assertEquals(
            listOf(R.string.session_cancel_title to listOf<Any>("Flow")),
            listOf(CancellationNotice.title("Flow")).keys(),
        )
        assertEquals(
            listOf(R.string.session_cancel_leave_waitlist to emptyList<Any>()),
            listOf(CancellationNotice.title("Flow", onWaitlist = true)).keys(),
        )
    }
    /** A `chosen` price as the session query returns it; [extra] adds the new fields an older server leaves out. */
    private fun tier(
        id: String,
        amount: Int = 2000,
        onSale: Boolean = true,
        available: Int? = null,
        maxPerOrder: Int? = null,
        extra: String = "",
    ) = """{"id":"$id","selection":"chosen","name":"$id","description":"About $id","amount":$amount,"effectiveAmount":$amount,
         "feeAmount":0,"feeEntitlementPolicy":null,"maxPerOrder":${maxPerOrder ?: "null"},"available":${available ?: "null"},"onSale":$onSale$extra}"""

    @Test fun anOlderServersPricesReadAsOneAtATimeAndNeverListedClosed() {
        val detail = session(prices = "[${tier("adult")},${tier("early", onSale = false)}]")
        assertEquals(listOf("adult"), detail.ticketTypes.map { it.id.raw })
        assertEquals(detail.ticketTypes, detail.listedTicketTypes)
        assertEquals(1, detail.ticketTypes.single().quantityStep)
        assertEquals(null, detail.ticketTypes.single().closed)
    }

    @Test fun closedTiersKeptOnShowAreListedInPlaceButNeverPicked() {
        val detail = session(
            prices = "[" + listOf(
                tier("early", onSale = false, extra = ""","saleStatus":"soldOut","showWhenClosed":true"""),
                tier("advance", onSale = false, extra = ""","saleStatus":"ended","showWhenClosed":true"""),
                tier("hidden", onSale = false, extra = ""","saleStatus":"soldOut","showWhenClosed":false"""),
                tier("later", onSale = false, extra = ""","saleStatus":"notYetOnSale","showWhenClosed":true"""),
                tier("paused", onSale = false, extra = ""","saleStatus":"paused","showWhenClosed":true"""),
                tier("future", onSale = false, extra = ""","saleStatus":"someNewStatus","showWhenClosed":true"""),
                tier("door", extra = ""","saleStatus":"onSale","showWhenClosed":true"""),
            ).joinToString(",") + "]",
        )
        // Listed in the business's order; not-yet-open, paused and unknown statuses stay hidden.
        assertEquals(listOf("early", "advance", "door"), detail.listedTicketTypes.map { it.id.raw })
        assertEquals(listOf(TicketType.Closed.SoldOut, TicketType.Closed.Ended, null), detail.listedTicketTypes.map { it.closed })
        // Only the live tier is pickable, and a closed row keeps its price but not its description.
        assertEquals(listOf("door"), detail.ticketTypes.map { it.id.raw })
        assertEquals(null, detail.listedTicketTypes.first().description)
        assertEquals(2000, detail.listedTicketTypes.first().unitPrice)

        val tickets = TicketSelection(detail.ticketTypes, remainingCapacity = 20, listed = detail.listedTicketTypes)
        val (early, advance, door) = tickets.listed
        assertEquals(TicketSelection.Note.SoldOut, tickets.note(early))
        assertEquals(TicketSelection.Note.SalesEnded, tickets.note(advance))
        assertEquals(0, tickets.ceiling(early))
        // A closed row is never picked, and the party, limits and checkout only count the live ones.
        assertEquals(0, tickets.increment(early).partySize)
        assertEquals(20, tickets.largestParty)
        val picked = tickets.withQuantity(door, 2)
        assertEquals(listOf(door.id to 2), picked.priceInputs)
    }

    @Test fun aGroupRateStepsAWholeSetAtATime() {
        val detail = session(
            prices = "[" + tier("single", amount = 4000) + "," +
                tier("group", amount = 3681, available = 10, maxPerOrder = 20, extra = ""","quantityStep":4""") + "]",
        )
        val (single, group) = detail.ticketTypes
        assertEquals(4, group.quantityStep)
        assertTrue(group.soldInSets)
        // "$147.24 for 4 · $36.81 each".
        assertEquals(14724, group.setPrice)

        val tickets = TicketSelection(detail.ticketTypes, remainingCapacity = 12, maxTicketsPerOrder = 9)
        // Ten left at the price is two whole sets — eight tickets.
        assertEquals(8, tickets.ceiling(group))
        assertEquals(TicketSelection.Note.Left(10), tickets.note(group))

        val one = tickets.increment(group).withQuantity(single, 2)
        assertEquals(4, one.quantity(group))
        assertEquals(6, one.partySize)
        assertEquals(4 * 3681 + 8000, one.subtotal(0))
        assertEquals(listOf(single.id to 2, group.id to 4), one.priceInputs)
        // Nine per order less the two singles leaves seven: one set of four.
        assertEquals(4, one.ceiling(group))
        assertEquals(4, one.increment(group).quantity(group))
        assertEquals(0, one.decrement(group).quantity(group))
        assertEquals(5, one.ceiling(single))

        // The session's places cap sets the same way: twelve left, less eight in singles, is one set.
        val roomy = TicketSelection(detail.ticketTypes, remainingCapacity = 12).withQuantity(single, 8)
        assertEquals(4, roomy.ceiling(group))
        assertEquals(0, roomy.withQuantity(single, 9).ceiling(group))
        // Three places can't take a set of four: for this order, it is sold out.
        assertEquals(TicketSelection.Note.SoldOut, roomy.withQuantity(single, 9).note(group))

        // The largest party: two sets (eight) and the singles, within the twelve places.
        assertEquals(12, roomy.largestParty)
        // Growing a party a person at a time never reaches for a set.
        assertEquals(0, TicketSelection(listOf(group), remainingCapacity = null).raisingParty(3).quantity(group))
    }

    @Test fun aSeatedShowAndAnAdditionLeaveGroupRatesOut() {
        val prices = "[" + tier("single") + "," + tier("group", extra = ""","quantityStep":4""") + "]"
        val general = session(prices = prices)
        assertEquals(listOf("single", "group"), general.ticketTypes.map { it.id.raw })
        // Adding places to a booking is one person at a time.
        assertEquals(listOf("single"), general.addableTicketTypes.map { it.id.raw })

        val seatMap = """{"map":{"id":"m1","name":"House","holdSeconds":600,"stage":null,
            "sections":[{"id":"sec1","name":"Orchestra","assignment":"assigned","capacity":100,"priceCents":null,"priceLabel":null,"sortOrder":0}]},
            "sections":[{"section":{"id":"sec1"},"available":80,"total":100,"priceCents":null}],
            "viewerHeldSpotIds":[],"viewerSpotIds":[],"viewerHoldExpiresAt":null}"""
        val seated = session(prices = prices, spotMap = seatMap)
        assertTrue(seated.requiresSeat)
        assertEquals(listOf("single"), seated.ticketTypes.map { it.id.raw })
        assertEquals(listOf("single"), seated.listedTicketTypes.map { it.id.raw })
    }
}
