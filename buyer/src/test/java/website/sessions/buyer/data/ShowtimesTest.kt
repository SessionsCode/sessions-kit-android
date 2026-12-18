package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.ui.session.CoverArt
import website.sessions.buyer.ui.session.CoverArtImage
import website.sessions.buyer.ui.session.coverArt
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant

/** The same cases as the iOS `ShowtimeTests.swift`. */
class ShowtimesTest {
    private val adult = TicketType(Id("adult"), "Adult", null, 1500, maxPerOrder = 6, available = null)
    private val child = TicketType(Id("child"), "Child", null, 900, maxPerOrder = null, available = 3)

    /** The app's own `Json` settings, from `AppContainer`. */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    /** The same cases as the web's `resolvePerformanceListTerm` tests. */
    @Test fun aStagesNightsArePerformancesAndAScreensShowtimes() {
        assertEquals(PerformanceListTerm.PERFORMANCE, PerformanceListTerm.resolve(listOf("performance.theater")))
        assertEquals(PerformanceListTerm.PERFORMANCE, PerformanceListTerm.resolve(listOf("performance.musical", "other.performance")))
        assertEquals(PerformanceListTerm.SHOWTIME, PerformanceListTerm.resolve(listOf("film.screening")))
        assertEquals(PerformanceListTerm.SHOWTIME, PerformanceListTerm.resolve(listOf("performance.theater", "film.screening")))
        assertEquals(PerformanceListTerm.SHOWTIME, PerformanceListTerm.resolve(emptyList()))
        assertEquals(PerformanceListTerm.SHOWTIME, PerformanceListTerm.resolve(listOf(null)))
        assertEquals(PerformanceListTerm.SHOWTIME, PerformanceListTerm.resolve(listOf("yoga")))
        assertEquals(PerformanceListTerm.PERFORMANCE, PerformanceListTerm.resolve(listOf(null, "performance.opera")))
        val block = ShowtimesBlock(Id("b"), null, listOf(production("performance.theater")), emptyList())
        assertEquals("Performances", block.listTerm.heading)
    }

    private fun production(type: String?) = Production(Id("p"), "Show", type, null, null, null, null, null, emptyList(), emptyList())

    @Test fun ticketCeilingsShareTheSessionsRemainingPlaces() {
        var tickets = TicketSelection(listOf(adult, child), remainingCapacity = 5)
        assertEquals(5, tickets.ceiling(adult))
        assertEquals(3, tickets.ceiling(child))

        tickets = tickets.withQuantity(adult, 4)
        assertEquals(1, tickets.ceiling(child))
        tickets = tickets.increment(child).increment(child)
        assertEquals(1, tickets.quantity(child))
        assertEquals(5, tickets.partySize)
        assertEquals(4 * 1500 + 900, tickets.subtotal(sessionPrice = 0))
        assertEquals(listOf(Id("adult") to 4, Id("child") to 1), tickets.priceInputs)
        assertEquals(TicketSelection.Note.Left(3), tickets.note(child))
        assertEquals(TicketSelection.Note.Max(6), tickets.note(adult))
    }

    @Test fun theOrderWideLimitCapsEveryTypeTogether() {
        // "Six tickets, no more than two adults": both ceilings at once.
        val capped = TicketType(Id("adult"), "Adult", null, 1500, maxPerOrder = 2, available = null)
        val open = TicketType(Id("child"), "Child", null, 900, maxPerOrder = null, available = null)
        var tickets = TicketSelection(listOf(capped, open), remainingCapacity = null, maxTicketsPerOrder = 6)
        tickets = tickets.withQuantity(capped, 5).withQuantity(open, 9)
        assertEquals(2, tickets.quantity(capped))
        assertEquals(4, tickets.quantity(open))
        assertEquals(6, tickets.partySize)
        assertEquals(4, tickets.increment(open).quantity(open))

        // Freeing a ticket on one type makes room on the other.
        tickets = tickets.decrement(capped).increment(open)
        assertEquals(5, tickets.quantity(open))
    }

    @Test fun aHighDemandBuyerStopsAtWhatTheyMayStillAdd() {
        // A limit of four per buyer, and the viewer already holds three.
        assertEquals(1, ticketLimit(perOrder = 4, viewerRemaining = 1))
        assertEquals(0, ticketLimit(perOrder = 4, viewerRemaining = 0))
        assertEquals(4, ticketLimit(perOrder = 4, viewerRemaining = null))
        assertNull(ticketLimit(perOrder = null, viewerRemaining = null))

        val tickets = TicketSelection(
            listOf(adult, child),
            remainingCapacity = null,
            maxTicketsPerOrder = ticketLimit(perOrder = 4, viewerRemaining = 1),
        ).withQuantity(adult, 3)
        assertEquals(1, tickets.quantity(adult))
        assertEquals(0, tickets.ceiling(child))
        // Their allowance used up isn't the show selling out.
        assertEquals(TicketSelection.Note.Left(3), tickets.note(child))
    }

    @Test fun aFullOrderIsNotSoldOut() {
        val tickets = TicketSelection(listOf(adult, child), remainingCapacity = null, maxTicketsPerOrder = 2).withQuantity(adult, 2)
        assertEquals(0, tickets.ceiling(child))
        assertEquals(TicketSelection.Note.Left(3), tickets.note(child))
        val plain = TicketType(Id("p"), "Senior", null, 1000, maxPerOrder = null, available = null)
        val full = TicketSelection(listOf(adult, plain), remainingCapacity = null, maxTicketsPerOrder = 1).increment(adult)
        assertEquals(0, full.ceiling(plain))
        assertNull(full.note(plain))
    }

    @Test fun aTypeWithNoRoomReadsSoldOut() {
        val gone = TicketType(Id("g"), "Senior", null, 1000, maxPerOrder = null, available = 0)
        val tickets = TicketSelection(listOf(gone), remainingCapacity = null)
        assertEquals(TicketSelection.Note.SoldOut, tickets.note(gone))
        assertEquals(0, tickets.partySize)
        assertNull(tickets.priceInputs)
    }

    @Test fun aSessionWithoutTicketTypesSellsOneAdmission() {
        val tickets = TicketSelection(emptyList(), remainingCapacity = 10)
        assertEquals(1, tickets.partySize)
        assertEquals(1200, tickets.subtotal(sessionPrice = 1200))
        assertNull(tickets.priceInputs)
    }

    @Test fun spotIdsCompareBareAndExpandRuns() {
        assertEquals("spotblock-a-2-7", SpotIds.bare("gid://Sessions/Spot/spotblock-a-2-7"))
        assertEquals("spotblock-a-2-7", SpotIds.bare("spotblock-a-2-7"))
        assertEquals(
            setOf("b1-0-1", "b1-0-2", "b1-0-5"),
            SpotIds.unavailable(listOf(SpotRowRunsDto("b1", 0, listOf(1, 2, 5, 1)))),
        )
    }

    @Test fun seatRadiusMeasuresARowWithinItsBlock() {
        fun spot(block: String, index: Int, x: Double) = SpotDto(
            id = Id("gid://Sessions/Spot/$block-0-$index"), label = "$index", rowLabel = "1", spotLabel = "$index",
            rowIndex = 0, x = x, y = 8.0,
        )
        // Two blocks both call their row "1"; b2's first bike sits a sliver from b1's second, on a
        // line of its own. The neighbours are a whole pitch apart.
        val seats = SeatLayout.seats(
            spots = listOf(spot("b1", 0, 0.0), spot("b1", 1, 1.0), spot("b2", 0, 1.17), spot("b2", 1, 2.17)),
            unavailable = emptyList(),
            viewerHeld = emptyList(),
            viewerOwned = emptyList(),
            selected = null,
        )
        assertEquals(0.36, SeatLayout.seatRadius(seats), 0.0001)
    }

    @Test fun seatStatesFollowTheViewersHoldsAndOthersRuns() {
        fun spot(index: Int, hold: String? = null) = SpotDto(
            id = Id("gid://Sessions/Spot/b1-0-$index"), label = "A${index + 1}", rowLabel = "A", spotLabel = "${index + 1}",
            rowIndex = 0, x = index * 1.4, y = 8.0, holdReason = hold,
        )
        val seats = SeatLayout.seats(
            spots = listOf(spot(0), spot(1), spot(2), spot(3, hold = "house"), spot(4)),
            // Seat 1 is the viewer's own hold, so it's in the runs too.
            unavailable = listOf(SpotRowRunsDto("b1", 0, listOf(1, 2))),
            viewerHeld = listOf(Id("b1-0-1")),
            viewerOwned = listOf(Id("b1-0-4")),
            selected = null,
        )
        assertEquals(
            listOf(Seat.State.Available, Seat.State.Selected, Seat.State.Unavailable, Seat.State.Withheld, Seat.State.Owned),
            seats.map { it.state },
        )
        assertEquals(1.4 * 0.36, SeatLayout.seatRadius(seats), 0.0001)
        // A house seat is never on sale, so it isn't drawn as one somebody took; the viewer's own hold of one is still theirs.
        assertEquals(listOf(false, false, false, true, false), seats.map { it.withheld })
        val ownHold = SeatLayout.seats(listOf(spot(3, hold = "house")), emptyList(), listOf(Id("b1-0-3")), emptyList(), selected = null)
        assertEquals(Seat.State.Selected, ownHold.single().state)
    }

    @Test fun seatsTakeTheirBlocksDrawingAndRoom() {
        assertEquals("spotblock-a", SpotIds.blockId("gid://Sessions/Spot/spotblock-a-2-7"))
        assertEquals(null, SpotIds.blockId("gid://Sessions/Spot/loose"))
        val seats = SeatLayout.seats(
            spots = listOf(
                SpotDto(id = Id("gid://Sessions/Spot/spotblock-a-2-7"), label = "C8", rowLabel = "C", spotLabel = "8", rowIndex = 2, x = 3.0, y = 4.0, rotation = 12.0),
                SpotDto(id = Id("gid://Sessions/Spot/loose"), label = "X1", rowLabel = "X", spotLabel = "1", rowIndex = 0, x = 9.0, y = 4.0),
            ),
            unavailable = emptyList(),
            viewerHeld = emptyList(),
            viewerOwned = emptyList(),
            selected = null,
            blocks = listOf(SpotBlockDto(Id("spotblock-a"), icon = "bike", spotSpacing = 1.2, rowSpacing = 1.6)),
        )
        // The block a seat was expanded from gives its drawing and room; its number and turn come off the spot.
        assertEquals(listOf("bike", null), seats.map { it.icon })
        assertEquals(1.2, seats[0].cellWidth!!, 0.0001)
        assertEquals("8", seats[0].spotLabel)
        assertEquals(12.0, seats[0].rotation, 0.0001)
        // A seat whose block isn't known draws as a disc at the picker's spacing.
        assertEquals(null, seats[1].cellWidth)
    }

    @Test fun pairedCompanionSeatsSellOnlyBesideTheirSpace() {
        fun spot(index: Int, kind: String = "spot") = SpotDto(
            id = Id("gid://Sessions/Spot/b1-0-$index"), label = "A${index + 1}", rowLabel = "A", spotLabel = "${index + 1}",
            rowIndex = 0, x = index * 1.4, y = 8.0, kind = kind,
        )
        val spots = listOf(spot(0, "wheelchair"), spot(1, "companion"), spot(2, "wheelchair"), spot(3, "companion"), spot(4, "companion"))
        val data = json.decodeFromString(
            SectionSpotsData.serializer(),
            """{"session":{"id":"s1","spotMap":{"map":{"id":"m1","spots":[]},"pairedCompanionSpots":[""" +
                """{"spotId":"b1-0-1","wheelchairSpotIds":["b1-0-0"]},{"spotId":"b1-0-3","wheelchairSpotIds":["b1-0-2"]}]}}}""",
        )
        val pairs = data.session!!.spotMap!!.pairedCompanionSpots
        assertTrue(SessionBookingDocuments.SECTION_SPOTS.contains("pairedCompanionSpots { spotId wheelchairSpotIds }"))
        fun layout(
            held: List<Id> = emptyList(),
            owned: List<Id> = emptyList(),
            selected: List<String>? = null,
            unavailable: List<SpotRowRunsDto> = emptyList(),
            maxSeats: Int = 1,
        ) = SeatLayout.seats(spots, unavailable, held, owned, selected, pairedCompanions = pairs, maxSeats = maxSeats)

        // One admission, so a pick is one seat: a paired companion is not for sale on its own, even
        // while its space is the seat being picked, and a companion the session doesn't pair still sells.
        val single = layout(held = listOf(Id("b1-0-0")))
        assertEquals(listOf(Seat.State.Selected, Seat.State.Withheld, Seat.State.Available, Seat.State.Withheld, Seat.State.Available), single.map { it.state })
        assertEquals(listOf(false, true, false, true, false), single.map { it.isPairedCompanion })
        assertTrue(single.all { it.pairedSpaceId == null })

        // A space the buyer already owns lets its companion go, and only that one.
        assertEquals(
            listOf(Seat.State.Available, Seat.State.Withheld, Seat.State.Owned, Seat.State.Available, Seat.State.Available),
            layout(owned = listOf(Id("gid://Sessions/Spot/b1-0-2"))).map { it.state },
        )

        // Room for two: a companion is for sale with its free space, which a tap picks along with it,
        // replacing the pick.
        val fresh = layout(selected = emptyList(), maxSeats = 2)
        assertEquals(listOf(Seat.State.Available, Seat.State.Available, Seat.State.Available, Seat.State.Available, Seat.State.Available), fresh.map { it.state })
        assertEquals("b1-0-0", fresh[1].pairedSpaceId)
        assertEquals("A1", fresh[1].pairedSpaceLabel)
        assertEquals(SeatLayout.Tap.Hold(listOf("b1-0-0", "b1-0-1"), listOf("b1-0-4")), SeatLayout.tap(fresh[1], fresh, listOf("b1-0-4")))
        assertEquals(
            SeatLayout.Tap.Hold(listOf("b1-0-4"), listOf("b1-0-0", "b1-0-1")),
            SeatLayout.tap(fresh[4], fresh, listOf("b1-0-0", "b1-0-1")),
        )

        // Its space taken, a companion is not for sale.
        val taken = layout(selected = emptyList(), unavailable = listOf(SpotRowRunsDto("b1", 0, listOf(0, 1))), maxSeats = 2)
        assertEquals(Seat.State.Withheld, taken[1].state)
        assertEquals(Seat.State.Available, taken[3].state)

        // With its space picked, the companion joins the pick; with the pair picked, the other
        // space's companion still swaps to a pair of its own.
        val space = SeatLayout.resolving(fresh, listOf("b1-0-0"), 2)
        assertEquals(Seat.State.Available, space[1].state)
        assertNull(space[1].pairedSpaceId)
        assertEquals(SeatLayout.Tap.Hold(listOf("b1-0-0", "b1-0-1"), emptyList()), SeatLayout.tap(space[1], space, listOf("b1-0-0")))
        val pair = SeatLayout.resolving(fresh, listOf("b1-0-0", "b1-0-1"), 2)
        assertEquals(listOf(Seat.State.Selected, Seat.State.Selected, Seat.State.Available, Seat.State.Available, Seat.State.Available), pair.map { it.state })
        assertEquals("b1-0-2", pair[3].pairedSpaceId)

        // Letting the space go lets its companion go; letting the companion go keeps the space.
        assertEquals(SeatLayout.Tap.Release(listOf("b1-0-0", "b1-0-1")), SeatLayout.tap(pair[0], pair, listOf("b1-0-0", "b1-0-1")))
        assertEquals(SeatLayout.Tap.Release(listOf("b1-0-1")), SeatLayout.tap(pair[1], pair, listOf("b1-0-0", "b1-0-1")))
        assertEquals(Seat.State.Available, SeatLayout.resolving(pair, listOf("b1-0-0"), 2)[1].state)

        // A party cut to one keeps the wheelchair space, never the companion alone.
        assertEquals(listOf("b1-0-0"), SeatLayout.trimmed(listOf("b1-0-0", "b1-0-1"), pair, 1))
        assertEquals(listOf("b1-0-0"), SeatLayout.trimmed(listOf("b1-0-0", "b1-0-1"), pair, 0))
        assertEquals(listOf("b1-0-0", "b1-0-1"), SeatLayout.trimmed(listOf("b1-0-0", "b1-0-1"), pair, 2))
    }

    @Test fun aPairedSeatBringsItsTicket() {
        val tickets = TicketSelection(listOf(adult, child), remainingCapacity = null)
        assertEquals(9, tickets.largestParty)
        val raised = tickets.withQuantity(child, 1).raisingParty(2)
        assertEquals(2, raised.quantity(child))
        assertEquals(0, raised.quantity(adult))
        assertEquals(2, tickets.raisingParty(2).quantity(adult))

        // A type at its limit hands the rest of the party to the next.
        val full = tickets.withQuantity(child, 3).raisingParty(4)
        assertEquals(3, full.quantity(child))
        assertEquals(1, full.quantity(adult))

        // The tickets a pick added go back when it shrinks; the buyer's own stay.
        val (paired, added) = tickets.withQuantity(child, 1).fittingParty(2, emptyMap())
        assertEquals(2, paired.quantity(child))
        assertEquals(mapOf(child.id to 1), added)
        val (single, left) = paired.fittingParty(1, added)
        assertEquals(1, single.quantity(child))
        assertTrue(left.isEmpty())
        assertEquals(1, single.fittingParty(0, left).first.quantity(child))
        // Let go entirely, a pair picked on an empty order leaves it empty.
        val (fromNothing, addedFromNothing) = tickets.fittingParty(2, emptyMap())
        assertEquals(0, fromNothing.fittingParty(0, addedFromNothing).first.partySize)

                // Capped at one ticket, the order has no room for a pair.
        assertEquals(1, TicketSelection(listOf(adult), remainingCapacity = 1).largestParty)
        assertEquals(1, TicketSelection(listOf(adult, child), remainingCapacity = null, maxTicketsPerOrder = 1).largestParty)
        assertEquals(1, TicketSelection(emptyList(), remainingCapacity = null).largestParty)
    }

    @Test fun largeOrMixedMapsOpenSectionFirst() {
        var next = 0
        fun section(total: Int, assigned: Boolean = true) = SeatSection(Id("s${next++}"), "S", assigned, null, null, total, total)
        assertFalse(BookableSession.opensSectionFirst(listOf(section(500))))
        assertFalse(BookableSession.opensSectionFirst(listOf(section(64), section(36))))
        assertTrue(BookableSession.opensSectionFirst(listOf(section(150), section(60))))
        assertTrue(BookableSession.opensSectionFirst(listOf(section(40), section(80, assigned = false))))
    }

    @Test fun performanceFactsReadTheWellKnownKeys() {
        val facts = PerformanceFacts.of(
            listOf(
                MetadataEntryDto("sessions.runtime", listOf("92")),
                MetadataEntryDto("sessions.content.rating", listOf("14A")),
                MetadataEntryDto("sessions.presentation.format", listOf("film-35mm")),
                MetadataEntryDto("sessions.accessibility", listOf("captioned", "unknown")),
            ),
        )
        assertEquals(92, facts.runtimeMinutes)
        assertEquals("14A", facts.contentRating)
        assertEquals("film-35mm", facts.presentationFormat)
        assertEquals(listOf("captioned"), facts.accessibility)
        assertEquals("1h 32m", PerformanceFacts.runtime(92))
        assertEquals("2h", PerformanceFacts.runtime(120))
        assertEquals("45m", PerformanceFacts.runtime(45))
    }

    @Test fun sessionItemsEncodeTicketsTheBuyerAndTheHeldSeat() {
        val order = SessionOrder(
            sessionId = Id("s1"),
            prices = listOf(Id("adult") to 2),
            spotIds = listOf(Id("gid://Sessions/Spot/b1-0-0"), Id("gid://Sessions/Spot/b1-0-1")),
            spotHolderKey = "checkout:k",
            creditId = null,
            discountCode = " ",
            giftCardCode = null,
            tipAmount = null,
            formData = null,
        )
        val encoded = json.encodeToString(SessionCheckoutInput.serializer(), order.input(null))
        assertTrue(encoded, encoded.contains(""""prices":[{"price":"adult","quantity":2}]"""))
        assertTrue(encoded, encoded.contains(""""participant":{"self":true}"""))
        assertTrue(encoded, encoded.contains(""""spots":["gid://Sessions/Spot/b1-0-0","gid://Sessions/Spot/b1-0-1"],"spotHolderKey":"checkout:k""""))
        assertFalse(encoded, encoded.contains("useEntitlement"))
        assertFalse(encoded, encoded.contains("discountCode"))
    }

    /** The same cases as `aShowtimeSaysFewLeftUntilItsCountIsSmallEnoughToSay` in `ShowtimeTests.swift`. */
    @Test fun aShowtimeSaysFewLeftUntilItsCountIsSmallEnoughToSay() {
        fun note(soldOut: Boolean, remaining: Int?, availability: String?) =
            ShowtimeSummary(Id("s"), Instant.EPOCH, null, remaining, soldOut, emptyList(), availability = availability).availabilityNote
        val few = ShowtimeSummary.AvailabilityNote.FewLeft
        val soldOut = ShowtimeSummary.AvailabilityNote.SoldOut
        // 15 of 120 left is the server's "few left" but too many to count out loud.
        assertEquals(few, note(false, 15, "fewLeft"))
        assertEquals(ShowtimeSummary.AvailabilityNote.SeatsLeft(4), note(false, 4, "fewLeft"))
        assertEquals(ShowtimeSummary.AvailabilityNote.SeatsLeft(1), note(false, 1, "lastSpot"))
        // Plenty left, even a countable number in a small room the server calls open.
        assertNull(note(false, 8, "open"))
        assertEquals(soldOut, note(false, 0, "soldOut"))
        assertEquals(soldOut, note(true, null, null))
        // A selection without `availability` falls back to the count alone.
        assertEquals(ShowtimeSummary.AvailabilityNote.SeatsLeft(4), note(false, 4, null))
        assertNull(note(false, 15, null))
        assertNull(note(false, null, null))
    }

    @Test fun aShowtimeDecodesItsAvailability() {
        val dto = json.decodeFromString<ShowtimeDto>("""{"id":"s","startAt":"2026-12-01T00:00:00Z","spotsRemaining":15,"availability":"fewLeft","soldOut":false}""")
        assertEquals("fewLeft", dto.availability)
    }

    /** The same cases as the web's `productionCoverArt`. */
    @Test fun aProductionsBandStandsItsKeyArtInFrontOfItsPhoto() {
        val dto = json.decodeFromString<ProductionDto>(
            """{"id":"p","name":"Show","poster":{"url":"/key.jpg","thumbhash":"k"},"coverImage":{"url":"/photo.jpg","thumbhash":"c"}}""",
        )
        val show = dto.toDomain()
        assertEquals(
            CoverArt.Poster(CoverArtImage("/key.jpg", "k"), CoverArtImage("/photo.jpg", "c")),
            show.coverArt(),
        )
        // No key art: the server's poster is the photo itself, which fills the band as a class's.
        val photoOnly = show.copy(posterUrl = "/photo.jpg", posterThumbHash = "c")
        assertEquals(CoverArt.Photo(CoverArtImage("/photo.jpg", "c")), photoOnly.coverArt())
        // A card that doesn't say which its poster is keeps it whole, blurred behind itself.
        val unsaid = show.copy(coverImageUrl = null, coverThumbHash = null)
        assertEquals(CoverArt.Poster(CoverArtImage("/key.jpg", "k"), null), unsaid.coverArt())
        assertNull(show.copy(posterUrl = null, coverImageUrl = null).coverArt())
    }
}
