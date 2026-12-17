package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The party picture's geometry and words: the web's `SpotMapPartyPicture`, `orientation.ts` and `bookedPlaces`. */
class SpotMapPartyPreviewTest {
    private fun spot(id: String, x: Float, y: Float) = SpotMapSpot(
        id = id, label = id, number = id, x = x, y = y, rotation = 0f, icon = null,
        cellWidth = 1f, cellDepth = 1f, wheelchair = false, state = SpotMapSpot.State.Available,
    )

    private val view = MapFrame(0f, 0f, 10f, 4f)

    @Test fun aBookedPictureLightsThePartyAndDrawsNoAccessBadges() {
        val room = listOf(
            spot("1", 0f, 0f).copy(companion = true),
            spot("2", 1f, 0f).copy(accessible = true),
            spot("3", 2f, 0f).copy(wheelchair = true, accessible = true),
        )
        val shown = bookedPictureSpots(room, setOf("2"))
        assertEquals(listOf(SpotMapSpot.State.Unavailable, SpotMapSpot.State.Selected, SpotMapSpot.State.Unavailable), shown.map { it.state })
        assertTrue(shown.none { it.accessible || it.companion })
        // A wheelchair space is a different kind of place, not a badge: it stays.
        assertTrue(shown[2].wheelchair)
    }

    @Test fun aSmallSeatWearsTheWebsBadgeStraddlingItsCorner() {
        val (radius, inset) = accessBadge(16f, 21f)
        assertEquals(16f * 0.27f / 0.86f, radius, 0.0001f)
        assertEquals(radius * 0.4f, inset, 0.0001f)
    }

    @Test fun aPinchedMapsCapGrowsWithItsZoom() {
        // drawMapSpot hands accessBadge the fitted cap times the zoom.
        val fitted = accessBadge(240f, 21f).first
        assertEquals(fitted * 2, accessBadge(480f, 21f * 2).first, 0.0001f)
    }

    @Test fun aBigSeatsBadgeStopsAtItsCapAndTucksOntoTheSeat() {
        val (radius, inset) = accessBadge(240f, 21f)
        assertEquals(21f, radius, 0.0001f)
        // Wholly inside the seat's corner: nothing reaches past its edge.
        assertEquals(radius, inset, 0.0001f)
    }

    @Test fun aNarrowRoomsCloseUpGivesTheCapsuleFloorOfItsOwn() {
        // Four seats a row, twelve rows deep, on a phone-wide card: as the web's `clearCapsule`.
        val narrow = MapFrame(0f, 0f, 4f, 12f)
        val across = 140f / 360f
        val down = 44f / 168f
        val view = SpotMapPartyLayout.closeUp(narrow, MapFrame(2f, 4f, 1f, 1f), 1f, 360f, 168f)
        // Centred, the capsule's share of the right reaches into the room.
        assertTrue(view.x + view.width * (1 - across) < 4f)

        val right = SpotMapPartyLayout.clearCapsule(view, narrow, 1f, PartyCorner.TopRight, across, down)
        assertTrue(right.x + right.width * (1 - across) >= 4f - 0.001f)
        assertEquals(-0.5f, right.x, 0.001f)
        assertEquals(view.width / view.height, right.width / right.height, 0.001f)
        assertTrue(right.width / view.width <= SpotMapPartyLayout.CAPSULE_ROOM_MAX_GROWTH)
        assertEquals(view.y + view.height / 2, right.y + right.height / 2, 0.001f)

        val left = SpotMapPartyLayout.clearCapsule(view, narrow, 1f, PartyCorner.TopLeft, across, down)
        assertTrue(left.x + left.width * across <= 0.001f)
        assertEquals(4.5f, left.x + left.width, 0.001f)

        // A seat wider: too short of floor to widen, so it only moves.
        val wider = MapFrame(0f, 0f, 5f, 12f)
        val close = SpotMapPartyLayout.closeUp(wider, MapFrame(2f, 4f, 1f, 1f), 1f, 360f, 168f)
        val moved = SpotMapPartyLayout.clearCapsule(close, wider, 1f, PartyCorner.TopRight, across, down)
        assertEquals(close.width, moved.width, 0.0001f)
        assertEquals(-0.5f, moved.x, 0.001f)
    }

    @Test fun aFrontRowPartysGrownCloseUpStaysInsideTheRing() {
        // As the web's `clearCapsule`: widened, the close-up is held at the ring above the front row.
        val narrow = MapFrame(0f, 0f, 4f, 12f)
        val front = SpotMapPartyLayout.closeUp(narrow, MapFrame(2f, 0f, 1f, 1f), 1f, 360f, 168f)
        val cleared = SpotMapPartyLayout.clearCapsule(front, narrow, 1f, PartyCorner.TopRight, 140f / 360f, 44f / 168f)
        assertTrue(cleared.width > front.width)
        assertEquals(-0.5f, cleared.y, 0.001f)
    }

    @Test fun aShallowRoomMovesDownTheCardOffTheCapsule() {
        // A close-up taller than its two-row room and no wider than it: the room moves off a capsule
        // a third of the card tall, above or below, as the web's `clearCapsule`.
        val shallow = MapFrame(0f, 0f, 3f, 2f)
        val tall = MapFrame(-0.5f, -0.8f, 4f, 3.6f)
        val top = SpotMapPartyLayout.clearCapsule(tall, shallow, 1f, PartyCorner.TopRight, 0.5f, 0.3f)
        assertEquals(0f, top.y + top.height * 0.3f, 0.001f)
        assertEquals(tall.x, top.x, 0.0001f)
        assertEquals(tall.height, top.height, 0.0001f)
        val bottom = SpotMapPartyLayout.clearCapsule(tall, shallow, 1f, PartyCorner.BottomLeft, 0.5f, 0.3f)
        assertEquals(2f, bottom.y + bottom.height * 0.7f, 0.001f)
    }

    @Test fun aCloseUpCutFromABiggerRoomStaysWhereItIs() {
        val studio = MapFrame(0f, 0f, 16f, 6f)
        val view = SpotMapPartyLayout.closeUp(studio, MapFrame(7.5f, 3.5f, 1f, 1f), 1f, 300f, 100f)
        assertEquals(view, SpotMapPartyLayout.clearCapsule(view, studio, 1f, PartyCorner.TopRight, 0.4f, 0.3f))
    }

    @Test fun theCapsuleSitsTopRightUnlessItWouldCoverTheParty() {
        // Nobody seated, or the party clear of it: top right, on every client.
        assertEquals(PartyCorner.TopRight, SpotMapPartyLayout.capsuleCorner(emptyList(), view))
        assertEquals(PartyCorner.TopRight, SpotMapPartyLayout.capsuleCorner(listOf(2f to 3.5f), view))
        // Party top right: top left.
        assertEquals(PartyCorner.TopLeft, SpotMapPartyLayout.capsuleCorner(listOf(9f to 0.5f), view))
        // Party along the whole top: bottom right.
        assertEquals(PartyCorner.BottomRight, SpotMapPartyLayout.capsuleCorner(listOf(1f to 0.5f, 9f to 0.5f), view))
        // Party in every corner: top right anyway.
        val everywhere = listOf(1f to 0.5f, 9f to 0.5f, 1f to 3.5f, 9f to 3.5f)
        assertEquals(PartyCorner.TopRight, SpotMapPartyLayout.capsuleCorner(everywhere, view))
    }

    @Test fun aSmallCapsuleOnAWideCardKeepsItsCorner() {
        // At half the picture the capsule would reach a seat at 80% across; at its real share it doesn't.
        assertEquals(PartyCorner.TopLeft, SpotMapPartyLayout.capsuleCorner(listOf(8f to 0.5f), view))
        assertEquals(PartyCorner.TopRight, SpotMapPartyLayout.capsuleCorner(listOf(8f to 0.5f), view, across = 0.15f, down = 0.2f))
    }

    @Test fun framesTightlyRoundTheRoomWithAir() {
        val frame = SpotMapPartyLayout.frame(listOf(spot("1", 0f, 0f), spot("2", 4f, 2f)), null, emptyList())!!
        val half = SPOT_ICON_FILL / 2
        assertEquals(-half - 0.4f, frame.x, 0.001f)
        assertEquals(4f + half * 2 + 0.8f, frame.width, 0.001f)
        assertNull(SpotMapPartyLayout.frame(emptyList(), null, emptyList()))
    }

    @Test fun turnsOnlyWhenTurnedDrawsMarkedlyLarger() {
        // A tall, thin studio in a wide strip: turned it fills the strip.
        assertTrue(SpotMapPartyLayout.shouldTurn(MapFrame(0f, 0f, 3f, 12f), 320f, 128f))
        // A wide room is left the way the venue draws it.
        assertFalse(SpotMapPartyLayout.shouldTurn(MapFrame(0f, 0f, 12f, 4f), 320f, 128f))
        // Only a little larger turned: not worth turning.
        assertFalse(SpotMapPartyLayout.shouldTurn(MapFrame(0f, 0f, 10f, 10.5f), 100f, 100f))
    }

    @Test fun turningPutsTheFrontOnTheLeft() {
        val (x, y) = SpotMapPartyLayout.turnPoint(3f, 1f)
        assertEquals(1f, x)
        assertEquals(-3f, y)
        val turned = MapFrame(2f, 1f, 6f, 3f).turned()
        assertEquals(MapFrame(1f, -8f, 3f, 6f), turned)
    }

    private val words = PartyPlacesWords(
        one = { label, seat -> if (seat) "Seat $label" else "Spot $label" },
        two = { a, b, seat -> if (seat) "Seats $a and $b" else "Spots $a and $b" },
        count = { n, seat -> "$n ${if (seat) "seat" else "spot"}${if (n == 1) "" else "s"}" },
    )

    @Test fun placesWording() {
        assertNull(PartyPlaces.label(emptyList(), seat = false, words))
        assertEquals("Spot 5", PartyPlaces.label(listOf("5"), seat = false, words))
        assertEquals("Spots 3 and 4", PartyPlaces.label(listOf("4", "3"), seat = false, words))
        assertEquals("5 spots", PartyPlaces.label(listOf("1", "2", "3", "4", "5"), seat = false, words))
        assertEquals("Seats C5 and C7", PartyPlaces.label(listOf("C7", "C5"), seat = true, words))
        assertEquals("3 seats", PartyPlaces.label(listOf("A1", "A2", "A3"), seat = true, words))
    }

    @Test fun theCapsuleNamesUpToThreePlacesInMapOrder() {
        assertEquals("F15", PartyPlaces.compact(listOf("F15"), "Seat F15"))
        assertEquals("F15 + F14", PartyPlaces.compact(listOf("F15", "F14"), "Seats F14 and F15"))
        assertEquals("F16 + F15 + F14", PartyPlaces.compact(listOf("F16", "F15", "F14"), "3 seats"))
        assertEquals("4 seats", PartyPlaces.compact(listOf("F1", "F2", "F3", "F4"), "4 seats"))
        assertEquals("Seat 5", PartyPlaces.compact(emptyList(), "Seat 5"))
        assertNull(PartyPlaces.compact(emptyList(), null))
        // A place with no label known: the caller's words.
        assertEquals("Spots 3 and 4", PartyPlaces.compact(listOf("3", ""), "Spots 3 and 4"))
    }

    @Test fun facesFollowTheirSeatsLeftToRight() {
        // Seat numbers running right to left: the attendee's seat 15 is drawn right of 14.
        val spots = listOf(spot("f15", 5f, 2f), spot("f14", 4f, 2f), spot("g1", 4f, 1f), spot("x", 1f, 1f))
        val maya = SpotOccupant("viewer", "Maya")
        val sam = SpotOccupant("sam", "Sam Rivera")
        val top = SpotOccupant("top", "Ana")
        val unseated = SpotOccupant("place-0", "")
        val ordered = facesInMapOrder(
            listOf(maya, unseated, sam, top),
            mapOf("f15" to maya, "f14" to sam, "g1" to top),
            spots,
        )
        // Sam (x 4, lower) after Ana (x 4, top); Maya (x 5) next; the unseated last.
        assertEquals(listOf("top", "sam", "viewer", "place-0"), ordered.map { it.key })
        assertEquals(listOf("x", "g1", "f14", "f15"), partySpotsInMapOrder(spots, setOf("x", "g1", "f14", "f15")).map { it.id })
    }

    @Test fun placesCompareNumbersAsNumbers() {
        assertEquals(listOf("A2", "A9", "A10", "B1"), PartyPlaces.sorted(listOf("A10", "B1", "A9", "A2")))
        assertEquals("Spots 9 and 10", PartyPlaces.label(listOf("10", "9"), seat = false, words))
    }

    @Test fun theSamePlaceTwiceIsOnePlace() {
        assertEquals("Spot 4", PartyPlaces.label(listOf("4", "4"), seat = false, words))
    }

    // The close-up, as the web's `partyCloseUp` tests it: a studio two rows of eight deep, in a
    // card three times wider than tall.
    private val room = MapFrame(0f, 0f, 16f, 6f)

    @Test fun aCloseUpFramesThePartyInTheBoxsShape() {
        val party = MapFrame(7.5f, 3.5f, 1f, 1f)
        val view = SpotMapPartyLayout.closeUp(room, party, 1f, 300f, 100f)
        assertEquals(3f, view.width / view.height, 0.001f)
        assertTrue(view.width < room.width)
        assertTrue(view.x < party.x - 1f && view.x + view.width > party.x + party.width + 1f)
        assertTrue(view.y < party.y && view.y + view.height > party.y + party.height)
    }

    @Test fun aCloseUpSlidesAlongAWall() {
        val view = SpotMapPartyLayout.closeUp(room, MapFrame(0f, 0f, 1f, 1f), 1f, 300f, 100f)
        // Half a pitch past the wall, so a party by it is never cut by the card's edge.
        assertEquals(-0.5f, view.x, 0.001f)
        assertEquals(-0.5f, view.y, 0.001f)
    }

    @Test fun aWideCardTakesInMoreOfTheRoom() {
        val wide = MapFrame(0f, 0f, 60f, 20f)
        // 1000px at 2x is 500dp: no pitch draws over 72dp.
        val view = SpotMapPartyLayout.closeUp(wide, MapFrame(29.5f, 9.5f, 1f, 1f), 1f, 1000f, 400f, density = 2f)
        assertTrue(1000f / view.width <= 144.001f)
        assertEquals(2.5f, view.width / view.height, 0.001f)
    }

    @Test fun theCapsuleSkipsACornerOverASplitPartysSeat() {
        val view = MapFrame(0f, 0f, 100f, 50f)
        // One seat upper middle-right, one lower middle-left. The first seat's centre sits below
        // the top-right capsule, but its top half reaches up under it: top left instead.
        val party = listOf(56f to 18f, 40f to 38f)
        assertEquals(PartyCorner.TopLeft, SpotMapPartyLayout.capsuleCorner(party, view, pitch = 10f))
        // Its centre alone would have let the capsule sit on it.
        assertEquals(PartyCorner.TopRight, SpotMapPartyLayout.capsuleCorner(party, view))
    }

    @Test fun aSmallRoomIsDrawnWhole() {
        val small = MapFrame(0f, 0f, 5f, 2f)
        assertEquals(small, SpotMapPartyLayout.closeUp(small, MapFrame(2f, 0.5f, 1f, 1f), 1f, 300f, 100f))
        assertEquals(room, SpotMapPartyLayout.closeUp(room, null, 1f, 300f, 100f))
    }

    @Test fun pitchIsTheNearestNeighbour() {
        val spots = listOf(spot("a", 0f, 0f), spot("b", 1f, 0f), spot("c", 5f, 0f))
        assertEquals(1f, SpotMapPartyLayout.pitch(spots, setOf("c", "a")), 0.001f)
    }

    // The close-up's fade and row letters, as the web's `closeUpFade` and `closeUpRowLabels` test them.

    @Test fun fadesOnlyTheEdgesTheCloseUpCutsThroughTheRoom() {
        // Cut from the middle across, against the room's back wall.
        val fade = SpotMapPartyLayout.closeUpFade(MapFrame(4f, 0f, 6f, 3f), room, 1f)!!
        assertTrue(fade.left > 0f)
        assertTrue(fade.right > 0f)
        assertEquals(0f, fade.top, 0f)
        assertTrue(fade.bottom > 0f)
    }

    @Test fun keepsANarrowPicturesMiddleCrisp() {
        val fade = SpotMapPartyLayout.closeUpFade(MapFrame(4f, 1f, 2f, 2f), room, 1f)!!
        assertTrue(fade.left <= 2 * 0.32f + 0.0001f)
        assertTrue(fade.top <= 2 * 0.32f + 0.0001f)
    }

    @Test fun neverFadesThePartysOwnSeatsOnAnySide() {
        val view = MapFrame(4f, 1f, 6f, 3f)
        // A party right against the picture's left edge and its bottom.
        val party = MapFrame(4.2f, 3.4f, 2f, 0.5f)
        val fade = SpotMapPartyLayout.closeUpFade(view, room, 1f, party)!!
        assertTrue(view.x + fade.left <= party.x)
        assertTrue(view.y + view.height - fade.bottom >= party.y + party.height)
        assertTrue(view.x + view.width - fade.right >= party.x + party.width)
        assertTrue(view.y + fade.top <= party.y)
        // Room to spare on the right: that edge still fades its full depth.
        assertTrue(fade.right > 1f)
    }

    @Test fun theTopAndBottomFadeShallowerThanTheSides() {
        // A big picture, so the pitch caps: 1.3 across, 0.65 down.
        val fade = SpotMapPartyLayout.closeUpFade(MapFrame(4f, 1f, 6f, 5f), MapFrame(0f, -10f, 20f, 30f), 1f)!!
        assertEquals(1.3f, fade.left, 0.0001f)
        assertEquals(1.3f, fade.right, 0.0001f)
        assertEquals(0.65f, fade.top, 0.0001f)
        assertEquals(0.65f, fade.bottom, 0.0001f)
        // A short picture: never more than a fifth of its height.
        val short = SpotMapPartyLayout.closeUpFade(MapFrame(4f, 1f, 6f, 2f), MapFrame(0f, -10f, 20f, 30f), 1f)!!
        assertEquals(0.4f, short.top, 0.0001f)
        assertEquals(1.3f, short.left, 0.0001f)
    }

    @Test fun theTopAndBottomFadeStopAtHalfStrength() {
        val stops = SpotMapPartyLayout.fadeStops(1f, 1f, 10f, SpotMapPartyLayout.FADE_DOWN_EDGE_OPACITY)
        assertEquals(0f to 0.5f, stops.first())
        assertEquals(1f to 0.5f, stops.last())
        // No clear band: already easing up a quarter of the way in, full at the fade's inner end.
        assertTrue(stops[1].second > 0.5f && stops[1].second < 1f)
        assertTrue(stops.all { it.second >= 0.5f })
        assertTrue(stops.any { it.first == 0.1f && it.second == 1f })
        assertTrue(stops.zipWithNext().all { (a, b) -> a.first <= b.first })
    }

    @Test fun drawsNoFadeForTheWholeRoom() {
        assertNull(SpotMapPartyLayout.closeUpFade(room, room, 1f))
        assertNull(SpotMapPartyLayout.closeUpFade(MapFrame(4f, 1f, 6f, 3f), room, 0f))
    }

    @Test fun theFadeIsClearAtTheEdgeAndFullInTheMiddle() {
        val stops = SpotMapPartyLayout.fadeStops(1f, 0f, 10f)
        assertEquals(0f to 0f, stops.first())
        // Clear for the outer 30% of the fade's depth.
        assertEquals(0.03f, stops[1].first, 0.0001f)
        assertEquals(0f, stops[1].second, 0f)
        assertEquals(0.1f to 1f, stops[stops.size - 2])
        assertEquals(1f to 1f, stops.last())
        assertTrue(stops.zipWithNext().all { (a, b) -> a.first <= b.first })
        // Both edges: opaque in the middle, clear at each end.
        val both = SpotMapPartyLayout.fadeStops(1f, 1f, 10f)
        assertEquals(0f, both.first().second, 0f)
        assertEquals(1f to 0f, both.last())
        assertTrue(both.zipWithNext().all { (a, b) -> a.first <= b.first })
    }

    private fun rowSpot(id: String, x: Float, y: Float, row: String, section: String = "orch") =
        spot(id, x, y).copy(rowLabel = row, sectionId = section)

    @Test fun namesOnlyLetteredRowsAPitchPastEachEnd() {
        val spots = listOf(
            rowSpot("e1", 2f, 2.5f, "E"), rowSpot("e2", 3f, 2.5f, "E"), rowSpot("e3", 4f, 2.5f, "E"),
            rowSpot("n1", 2f, 3.5f, "5"), rowSpot("n2", 3f, 3.5f, "5"),
            rowSpot("lone", 2f, 4.5f, "F"),
        )
        val labels = SpotMapPartyLayout.rowEndLabels(spots, 1f)
        assertEquals(2, labels.size)
        assertTrue(labels.all { it.key == "orch|E" && it.label == "E" && it.y == 2.5f })
        assertEquals(listOf(1.05f, 4.95f), labels.map { it.x }.sorted().map { Math.round(it * 100) / 100f })
    }

    private val closeUpView = MapFrame(4f, 1f, 6f, 3f)
    private val allFaded = CloseUpFade(1f, 1f, 1f, 1f)
    private val partySeats = listOf(6.5f to 2.5f, 7.5f to 2.5f)

    @Test fun bringsARowsLettersInFromPastThePictureToJustInsideItsFadedEdges() {
        val placed = SpotMapPartyLayout.closeUpRowLabels(
            listOf(CloseUpRowLabel("orch|E", "E", -1f, 2.5f), CloseUpRowLabel("orch|E", "E", 17f, 2.5f)),
            closeUpView, allFaded, partySeats, 1f,
        )
        // One letter a row: the left end's, brought in over the left fade.
        assertEquals(1, placed.size)
        assertTrue(placed[0].x > closeUpView.x && placed[0].x < closeUpView.x + 1f)
        assertTrue(placed.all { it.y == 2.5f })
    }

    @Test fun showsARowsLeftLetterOnlyWhicheverWayTheyAreListed() {
        val ends = listOf(CloseUpRowLabel("orch|E", "E", 17f, 2.5f), CloseUpRowLabel("orch|E", "E", -1f, 2.5f))
        val placed = SpotMapPartyLayout.closeUpRowLabels(ends, closeUpView, allFaded, partySeats, 1f)
        assertEquals(1, placed.size)
        assertTrue(placed[0].x < closeUpView.x + 1f)
    }

    @Test fun fallsBackToARowsRightLetterWhenTheLeftIsLeftOut() {
        val ends = listOf(CloseUpRowLabel("orch|E", "E", -1f, 2.5f), CloseUpRowLabel("orch|E", "E", 17f, 2.5f))
        // The left edge is drawn at full strength: the left letter is dropped, the right one shows.
        val placed = SpotMapPartyLayout.closeUpRowLabels(ends, closeUpView, allFaded.copy(left = 0f), partySeats, 1f)
        assertEquals(1, placed.size)
        assertTrue(placed[0].x > closeUpView.x + closeUpView.width - 1f)
        // Each row keeps its own letter.
        val two = SpotMapPartyLayout.closeUpRowLabels(
            ends + CloseUpRowLabel("orch|F", "F", -1f, 3.5f),
            closeUpView, allFaded, partySeats, 1f,
        )
        assertEquals(listOf("E", "F"), two.map { it.label })
    }

    @Test fun leavesALetterOutOverAnEdgeDrawnAtFullStrengthOrOnTheParty() {
        val past = listOf(CloseUpRowLabel("orch|E", "E", -1f, 2.5f))
        assertEquals(emptyList<CloseUpRowLabel>(), SpotMapPartyLayout.closeUpRowLabels(past, closeUpView, allFaded.copy(left = 0f), partySeats, 1f))
        assertEquals(emptyList<CloseUpRowLabel>(), SpotMapPartyLayout.closeUpRowLabels(past, closeUpView, allFaded, listOf(4.6f to 2.5f), 1f))
    }

    @Test fun keepsALetterAlreadyInThePictureWhereItIs() {
        val inside = CloseUpRowLabel("orch|E", "E", 5f, 2.5f)
        assertEquals(listOf(inside), SpotMapPartyLayout.closeUpRowLabels(listOf(inside), closeUpView, allFaded, partySeats, 1f))
    }

    @Test fun aRowsTwoLettersBroughtToOnePlaceAreOne() {
        val placed = SpotMapPartyLayout.closeUpRowLabels(
            listOf(CloseUpRowLabel("orch|E", "E", -1f, 2.5f), CloseUpRowLabel("orch|E", "E", -3f, 2.5f)),
            closeUpView, allFaded, partySeats, 1f,
        )
        assertEquals(1, placed.size)
    }

    @Test
    fun aQuietSeatInAFadedEdgeIsKnownSoItsNumberCanBeLeftOut() {
        val view = MapFrame(4f, 1f, 6f, 3f)
        val fade = CloseUpFade(left = 1f, right = 0f, top = 0f, bottom = 0f)
        assertTrue(SpotMapPartyLayout.inFade(4.5f, 2.5f, view, fade))
        assertFalse(SpotMapPartyLayout.inFade(5.5f, 2.5f, view, fade))
        // The room's own edge doesn't fade, so a seat there keeps its number.
        assertFalse(SpotMapPartyLayout.inFade(9.5f, 2.5f, view, fade))
        assertFalse(SpotMapPartyLayout.inFade(4.5f, 2.5f, view, null))
    }
}
