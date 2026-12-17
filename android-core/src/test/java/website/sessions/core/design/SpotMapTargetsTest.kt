package website.sessions.core.design

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A spot's TalkBack node sits over the spot as it is drawn, and a tap anywhere on that node (its
 * centre, where UiAutomator and TalkBack's touch land, or its corners) picks that spot and no
 * neighbour.
 */
class SpotMapTargetsTest {
    /** Rows G and H of a small house, seats 13–16, one unit apart, row H a little staggered. */
    private val house: List<SpotMapSpot> = listOf("G" to 0f, "H" to 1f).flatMap { (row, y) ->
        (13..16).map { n ->
            SpotMapSpot(
                id = "$row$n",
                label = "$row$n",
                number = "$n",
                x = n.toFloat() + if (row == "H") 0.5f else 0f,
                y = y,
                rotation = 0f,
                icon = null,
                cellWidth = 1f,
                cellDepth = 1f,
                wheelchair = false,
                accessible = false,
                companion = false,
                state = SpotMapSpot.State.Available,
            )
        }
    }

    private fun geometries() = listOf(
        // Fitted to a phone's width, zoomed in, and fitted into a fixed card (centred with an inset).
        spotMapGeometry(house, null, emptyList(), available = 1080f, minimumSpot = 78f),
        spotMapGeometry(house, null, emptyList(), available = 1080f, minimumSpot = 78f, zoom = 3.2f),
        spotMapGeometry(house, null, emptyList(), available = 1080f, minimumSpot = 78f, fitHeight = 900f),
    )

    @Test fun eachNodeCentresOnItsSpotAndPicksIt() {
        geometries().forEach { geometry ->
            house.forEach { spot ->
                val box = spotTargetBox(spot, geometry)
                val drawn = geometry.point(spot.x, spot.y)
                assertEquals(drawn.x, box.center.x.toFloat(), 1f)
                assertEquals(drawn.y, box.center.y.toFloat(), 1f)
                val corners = listOf(
                    box.center,
                    androidx.compose.ui.unit.IntOffset(box.left, box.top),
                    androidx.compose.ui.unit.IntOffset(box.right - 1, box.top),
                    androidx.compose.ui.unit.IntOffset(box.left, box.bottom - 1),
                    androidx.compose.ui.unit.IntOffset(box.right - 1, box.bottom - 1),
                )
                corners.forEach { at ->
                    assertEquals("${spot.id} at $at", spot.id, spotAt(house, geometry, Offset(at.x.toFloat(), at.y.toFloat()))?.id)
                }
            }
        }
    }

    @Test fun neighboursNodesNeverOverlap() {
        geometries().forEach { geometry ->
            val boxes = house.map { it.id to spotTargetBox(it, geometry) }
            boxes.forEach { (a, boxA) ->
                boxes.filter { it.first != a }.forEach { (b, boxB) ->
                    assertFalse("$a overlaps $b", boxA.overlaps(boxB))
                }
            }
        }
    }

    @Test fun aTakenSpotIsNeverPicked() {
        val geometry = geometries().first()
        val taken = house.map { if (it.id == "H14") it.copy(state = SpotMapSpot.State.Unavailable) else it }
        val at = geometry.point(14.5f, 1f)
        assertFalse(spotAt(taken, geometry, at)?.id == "H14")
    }

    @Test fun offEveryNodeTheNearestInReachIsPicked() {
        val points = listOf(Offset(0f, 0f), Offset(100f, 0f))
        assertEquals(Offset(100f, 0f), SpotMapTargets.pick(points, Offset(70f, 0f), { it }, { 10f }, { 40f }))
        assertNull(SpotMapTargets.pick(points, Offset(50f, 200f), { it }, { 10f }, { 40f }))
    }

    @Test fun onANodeItsOwnSpotIsPickedOverANearerNeighbour() {
        // The corner of A's node is nearer B's centre than A's.
        val a = Offset(0f, 0f)
        val b = Offset(50f, 100f)
        assertEquals(a, SpotMapTargets.pick(listOf(a, b), Offset(44f, 44f), { it }, { 45f }, { 60f }))
    }

    @Test fun aBoxIsCentredOnItsSpot() {
        val box = SpotMapTargets.box(Offset(240.4f, 96.6f), 30f)
        assertEquals(60, box.width)
        assertEquals(60, box.height)
        assertEquals(240, box.center.x)
        assertEquals(97, box.center.y)
    }
}
