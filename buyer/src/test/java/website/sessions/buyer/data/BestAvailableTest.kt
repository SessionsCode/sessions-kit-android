package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/** The same cases as the web's `spot-map/bestAvailable.test.ts`, on the same house. */
class BestAvailableTest {
    /**
     * The Lamplight demo house, laid out as the web's `expandSpotBlock` lays it: curved rows A–H
     * facing the screen, and a step-free row J behind them.
     */
    private val house: List<Seat> = block("orchestra", 'A', listOf(14, 16, 16, 18, 18, 18, 20, 20), originY = 4.0, spacing = 1.0, curveRadius = 22.0) +
        block("access", 'J', listOf(8), originY = 13.3, spacing = 1.2, curveRadius = 31.3, accessible = true)

    private val screen = SeatMapStage(isScreen = true, label = null, x = 0.0, y = 0.0, width = 15.0, depth = 0.8)

    private fun block(
        id: String,
        firstRow: Char,
        perRow: List<Int>,
        originY: Double,
        spacing: Double,
        curveRadius: Double,
        accessible: Boolean = false,
    ): List<Seat> = perRow.flatMapIndexed { rowIndex, count ->
        val row = "${firstRow + rowIndex}"
        val width = (count - 1) * spacing
        (0 until count).map { index ->
            // Arc length along a row bent round a focus `curveRadius` in front of row 0.
            val radius = curveRadius + rowIndex * 1.15
            val angle = (index * spacing - width / 2) / radius
            Seat(
                Id("gid://Sessions/Spot/$id-$rowIndex-$index"), "$row${index + 1}", row,
                round(radius * sin(angle)), round(originY + radius * cos(angle) - curveRadius),
                accessible = accessible, obstructedView = false, wheelchair = false, sectionName = null,
                state = Seat.State.Available, rowIndex = rowIndex, sectionId = "house",
            )
        }
    }

    private fun round(value: Double) = (value * 1000).roundToLong() / 1000.0

    private fun labels(ids: List<String>, seats: List<Seat> = house) = ids.map { id -> seats.first { it.bareId == id }.label }

    private fun best(count: Int, taken: List<String> = emptyList(), seats: List<Seat> = house, stage: SeatMapStage? = screen) =
        labels(BestAvailable.spots(seats, count, stage) { it.label !in taken }, seats)

    private fun row(letter: String) = house.filter { it.rowLabel == letter }.map { it.label }

    @Test fun seatsOneOnTheCentreLineAFewRowsBack() {
        // Row D has 18 seats; the middle two are D9 and D10.
        assertTrue(best(1).single() in listOf("D9", "D10"))
    }

    @Test fun seatsAPartySideBySideInSeatOrder() {
        assertEquals(listOf("D8", "D9", "D10", "D11"), best(4))
    }

    @Test fun slidesAlongTheRowALittleBeforeItChangesRows() {
        assertTrue(best(1, taken = listOf("D9", "D10")).single() in listOf("D8", "D11"))
    }

    @Test fun changesRowsBeforeItSendsAPartyOutToTheAisle() {
        val taken = (6..13).map { "D$it" }
        assertEquals(listOf("C8", "C9"), best(2, taken))
    }

    @Test fun neverSplitsAPartyAcrossATakenSeat() {
        // The whole middle of every row from C to F has gone, one seat apart.
        val taken = listOf("C", "D", "E", "F").flatMap { letter -> row(letter).filterIndexed { index, _ -> index % 2 == 0 } }
        val picked = best(3, taken)
        assertEquals(1, picked.map { it[0] }.toSet().size)
        val numbers = picked.map { it.drop(1).toInt() }
        assertEquals(2, numbers[2] - numbers[0])
        assertFalse(picked.any { it in taken })
    }

    @Test fun splitsAPartyOnlyWhenNoRowHasRoomForAllOfIt() {
        // Every row broken into pairs: the only runs left are two long.
        val taken = house.filter { it.label.drop(1).toInt() % 3 == 0 }.map { it.label }
        val picked = best(4, taken)
        assertEquals(4, picked.size)
        assertFalse(picked.any { it in taken })
    }

    @Test fun keepsTheStepFreeRowForLast() {
        val everythingButJ = house.filter { it.rowLabel != "J" }.map { it.label }.filter { it != "H1" }
        assertEquals(listOf("H1"), best(1, everythingButJ))
    }

    @Test fun stillSellsTheStepFreeRowOnceItIsAllThatIsLeft() {
        val everythingButJ = house.filter { it.rowLabel != "J" }.map { it.label }
        assertEquals(listOf("J4", "J5"), best(2, everythingButJ))
    }

    @Test fun givesBackWhatThereIsWhenTheHouseHasFewerSeatsFree() {
        val allButTwo = house.map { it.label }.filter { it != "A1" && it != "H20" }
        assertEquals(listOf("A1", "H20"), best(4, allButTwo).sorted())
    }

    @Test fun returnsNothingForAFullHouseOrAnEmptyParty() {
        assertEquals(emptyList<String>(), best(2, house.map { it.label }))
        assertEquals(emptyList<String>(), best(0))
    }

    @Test fun neverHandsOutAWheelchairSpace() {
        val seats = house.map { if (it.label == "D9" || it.label == "D10") it.copy(kind = "wheelchair") else it }
        val picked = best(2, seats = seats)
        assertFalse("D9" in picked || "D10" in picked)
    }

    @Test fun stepsRoundAnObstructedView() {
        val seats = house.map { if (it.rowLabel == "D") it.copy(obstructedView = true) else it }
        assertFalse(best(1, seats = seats).single().startsWith("D"))
    }

    @Test fun treatsTheTopOfAMapWithNoStageAsTheFront() {
        assertEquals(listOf("D9", "D10"), best(2, stage = null))
    }

    @Test fun turnsWithTheStage() {
        // The same house with the stage behind it, facing up: row J is now nearest, and the ideal
        // row is further down the alphabet.
        val flipped = screen.copy(y = 18.0, rotation = 180.0)
        assertTrue(best(1, stage = flipped).single()[0] in listOf('F', 'G'))
    }

    private fun beside(party: List<String>, taken: List<String> = emptyList()): String? {
        val id = { label: String -> house.first { it.label == label }.bareId }
        return BestAvailable.beside(house, party.map(id), screen) { it.label !in taken }?.let { labels(listOf(it)).single() }
    }

    @Test fun extendsThePartyAlongItsRowTowardTheCentre() {
        // F has 18 seats: off-centre, the end nearer the middle wins.
        assertEquals("F6", beside(listOf("F4", "F5")))
        assertEquals("F13", beside(listOf("F14", "F15")))
    }

    @Test fun takesTheOtherEndWhenOneIsTaken() {
        assertEquals("F3", beside(listOf("F4", "F5"), listOf("F6")))
    }

    @Test fun goesToTheNearestFreeSeatWhenTheRowIsClosedOff() {
        assertTrue(Regex("^[EG][3-6]$").matches(beside(listOf("F4", "F5"), listOf("F3", "F6"))!!))
    }

    @Test fun isTheBestSeatAnywhereForAPartyOfNone() {
        assertTrue(beside(emptyList()) in listOf("D9", "D10"))
    }

    @Test fun isNullWhenNothingIsFree() {
        assertNull(beside(listOf("F4"), house.map { it.label }))
    }

    // The stepper's − and the ticket count beside it.

    @Test fun aMinusLetsGoOfTheSeatAtThePartysEdge() {
        val held = listOf("D7", "D8", "D9", "D10").map { label -> house.first { it.label == label }.bareId }
        assertEquals(listOf("D8", "D9", "D10"), labels(SeatLayout.withoutEdge(held, house, screen)))
        assertEquals(emptyList<String>(), SeatLayout.withoutEdge(held.take(1), house, screen))
    }

    @Test fun aMinusKeepsAWheelchairSpaceAndTheCompanionBesideIt() {
        val seats = house.map {
            when (it.label) {
                "D9" -> it.copy(kind = "wheelchair", wheelchair = true)
                "D10" -> it.copy(kind = "companion", pairedSpaceIds = listOf(house.first { s -> s.label == "D9" }.bareId))
                else -> it
            }
        }
        val held = listOf("D9", "D10", "D11").map { label -> seats.first { it.label == label }.bareId }
        assertEquals(listOf("D9", "D10"), labels(SeatLayout.withoutEdge(held, seats, screen), seats))
    }

    @Test fun aTapAddsASeatToThePartyWhereEverySeatIsATicket() {
        val seats = SeatLayout.resolving(house, listOf(house[0].bareId), maxSeats = 10)
        assertEquals(SeatLayout.Tap.Hold(listOf(house[1].bareId), emptyList()), SeatLayout.tap(seats[1], seats, listOf(house[0].bareId), adding = true))
        assertEquals(SeatLayout.Tap.Hold(listOf(house[1].bareId), listOf(house[0].bareId)), SeatLayout.tap(seats[1], seats, listOf(house[0].bareId)))
    }

    @Test fun thePartyFollowsTheSeats() {
        val adult = TicketType(Id("adult"), "Adult", null, 1500, maxPerOrder = null, available = null)
        val child = TicketType(Id("child"), "Child", null, 900, maxPerOrder = null, available = null)
        val none = TicketSelection(listOf(adult, child), remainingCapacity = null)
        // A + of Child seats a child; a tap adds to the type already picked.
        val one = none.seatedParty(1, child)
        assertEquals(1, one.quantity(child))
        val two = one.seatedParty(2)
        assertEquals(2, two.quantity(child))
        val three = two.seatedParty(3, adult)
        assertEquals(listOf(1, 2), listOf(three.quantity(adult), three.quantity(child)))
        // A − of Adult takes the adult's ticket; a seat let go takes the last-listed type's first.
        assertEquals(listOf(0, 2), three.seatedParty(2, adult).let { listOf(it.quantity(adult), it.quantity(child)) })
        assertEquals(listOf(1, 1), three.seatedParty(2).let { listOf(it.quantity(adult), it.quantity(child)) })
        assertEquals(0, three.seatedParty(0).partySize)
    }
}
