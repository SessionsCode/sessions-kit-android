package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The booked card's placeholder room: every spot placed from its block's rule where the web's
 * `expandSpotBlock` puts it (the expected values are that function's own output, as iPhone's
 * `BookedRoomOutlineTests` hold them), and the outline read turned into the room with the
 * viewer's spots lit.
 */
class BookedRoomOutlineTest {
    private fun p(x: Double, y: Double) = MapPointDto(x, y)

    private fun placed(rule: SpotBlockRule) = rule.placed().map { listOf(it.id, it.x, it.y, it.rotation) }

    private fun row(id: String, x: Double, y: Double, rotation: Double) = listOf(id, x, y, rotation)

    @Test fun aStraightBlockCentresOnItsOrigin() {
        val rule = SpotBlockRule("b1", 2, 3, p(100.0, 50.0), 10.0, 12.0)
        assertEquals(
            listOf(
                row("b1-0-0", 90.0, 50.0, 180.0), row("b1-0-1", 100.0, 50.0, 180.0), row("b1-0-2", 110.0, 50.0, 180.0),
                row("b1-1-0", 90.0, 62.0, 180.0), row("b1-1-1", 100.0, 62.0, 180.0), row("b1-1-2", 110.0, 62.0, 180.0),
            ),
            placed(rule),
        )
    }

    @Test fun aCurvedTurnedBlockWithAislesStaggerAndGapsMatchesTheWeb() {
        val rule = SpotBlockRule(
            "b2", 2, 0, p(0.0, 0.0), 10.0, 12.0, spotsPerRowByRow = listOf(3, 4),
            curveRadius = 60.0, stagger = 0.5, rotation = 30.0, aisles = listOf(1), skipSpots = listOf("1:2"),
        )
        assertEquals(
            listOf(
                row("b2-0-0", -11.923, -9.037, -135.676), row("b2-0-1", 4.429, 2.317, -154.775), row("b2-0-2", 13.788, 5.807, -164.324),
                row("b2-1-0", -18.118, 1.598, -138.063), row("b2-1-1", -1.587, 12.74, -153.979), row("b2-1-3", 17.367, 18.921, -169.894),
            ),
            placed(rule),
        )
    }

    @Test fun aBowlWedgeCurvesAboutItsSharedCentre() {
        val rule = SpotBlockRule("b3", 1, 2, p(40.0, 30.0), 8.0, 8.0, curveCenter = p(0.0, 0.0))
        assertEquals(listOf(row("b3-0-0", 37.475, 33.101, 131.454), row("b3-0-1", 42.27, 26.707, 122.286)), placed(rule))
    }

    @Test fun aStraightRowFacesItsPoint() {
        val rule = SpotBlockRule("b4", 1, 3, p(0.0, 20.0), 10.0, 10.0, faceToward = p(0.0, 0.0))
        assertEquals(listOf(row("b4-0-0", -10.0, 20.0, -153.435), row("b4-0-1", 0.0, 20.0, 180.0), row("b4-0-2", 10.0, 20.0, 153.435)), placed(rule))
    }

    @Test fun aOneEntryRowListGivesOnlyTheFrontRowItsSpots() {
        // As the web's rule: a per-row list says nothing about the rows past its end.
        val rule = SpotBlockRule("b5", 3, 0, p(0.0, 0.0), 10.0, 10.0, spotsPerRowByRow = listOf(2))
        assertEquals(listOf("b5-0-0", "b5-0-1"), rule.placed().map { it.id })
    }

    // The outline read

    private val json = Json { ignoreUnknownKeys = true }

    private fun data(viewerSpotIds: List<String>, overrides: String = "[]"): BookedRoomOutlineData = json.decodeFromString(
        """
        {"session": {"id": "s1", "spotMap": {
          "viewerSpotIds": ${viewerSpotIds.joinToString(",", "[", "]") { "\"$it\"" }},
          "map": {
            "id": "m1",
            "stage": {"kind": "stage", "label": "Instructor", "x": 20, "y": -20, "width": 20, "depth": 6, "rotation": 0, "form": "end", "icon": null, "labelDisplay": "text"},
            "elements": [],
            "sections": [{"id": "gid://sessions/SpotMapSection/floor", "assignment": "assigned"}, {"id": "gid://sessions/SpotMapSection/lawn", "assignment": "unassigned"}],
            "blocks": [
              {"id": "gid://sessions/SpotBlock/front", "section": {"id": "gid://sessions/SpotMapSection/floor"}, "kind": "spot", "icon": "reformer",
               "rows": 2, "spotsPerRow": 3, "spotsPerRowByRow": null, "origin": {"x": 20, "y": 0}, "spotSpacing": 10, "rowSpacing": 20},
              {"id": "gid://sessions/SpotBlock/grass", "section": {"id": "gid://sessions/SpotMapSection/lawn"}, "kind": "standing", "icon": null,
               "rows": 1, "spotsPerRow": 4, "spotsPerRowByRow": null, "origin": {"x": 0, "y": 100}, "spotSpacing": 10, "rowSpacing": 10}
            ],
            "overrides": $overrides
          }
        }}}
        """,
    )

    @Test fun theOutlineLightsTheViewersSpotsOnTheAssignedSectionsOnly() {
        val outline = bookedRoomOutline(data(listOf("gid://sessions/Spot/front-1-2")))!!
        // Six reformers on the floor; the lawn's standing room is no spot.
        assertEquals(listOf("front-0-0", "front-0-1", "front-0-2", "front-1-0", "front-1-1", "front-1-2"), outline.spots.map { it.id })
        assertEquals(setOf("front-1-2"), outline.viewerSpotIds)
        val mine = outline.spots.first { it.id == "front-1-2" }
        assertEquals(30f, mine.x)
        assertEquals(20f, mine.y)
        assertEquals("reformer", mine.icon)
        assertEquals(10f, mine.cellWidth)
        assertEquals(20f, mine.cellDepth)
        // A placeholder names no spot.
        assertTrue(outline.spots.all { it.label.isEmpty() && it.number.isEmpty() })
        assertEquals("Instructor", outline.stage?.label)
    }

    @Test fun aSpotMovedByHandSitsWhereItWasMoved() {
        val outline = bookedRoomOutline(
            data(listOf("gid://sessions/Spot/front-0-0"), """[{"spotId": "front-0-0", "x": 4, "y": null, "rotation": 90, "kind": "wheelchair", "accessible": true}]"""),
        )!!
        val moved = outline.spots.first { it.id == "front-0-0" }
        assertEquals(4f, moved.x)
        assertEquals(0f, moved.y)
        assertEquals(90f, moved.rotation)
        assertTrue(moved.wheelchair)
        assertTrue(moved.accessible)
    }

    @Test fun noOutlineWithoutAViewerSpotOnTheMap() {
        assertNull(bookedRoomOutline(data(emptyList())))
        assertNull(bookedRoomOutline(data(listOf("gid://sessions/Spot/elsewhere-0-0"))))
        assertNull(bookedRoomOutline(json.decodeFromString<BookedRoomOutlineData>("""{"session": {"id": "s1", "spotMap": null}}""")))
    }
}
