package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** [separateCrowdedSpots]: seats crowded together in a row are drawn just clear of each other, each at its own size — the web's cases. */
class SpotMapRowSpacingTest {
    private fun seat(x: Float, y: Float, rotation: Float = 180f) = SpotMapSpot(
        id = "$x,$y", label = "", number = "", x = x, y = y, rotation = rotation, icon = "seat",
        cellWidth = 1f, cellDepth = 1.15f, wheelchair = false, state = SpotMapSpot.State.Available,
    )

    private fun rounded(value: Float) = Math.round(value * 1000) / 1000f

    @Test fun crowdedSeatsPartJustEnoughAndTheSeatsOnTheGridStayPut() {
        // Row E of a small hall under row D: two seats half a pitch off the rest.
        val rowD = (0 until 8).map { seat(it.toFloat(), 0f) }
        val rowE = listOf(1.5f, 2.5f, 3f, 4f, 5f, 6f, 7f, 8f).map { seat(it, 1.15f) }
        val placed = separateCrowdedSpots(rowD + rowE)
        rowD.forEachIndexed { index, spot -> assertSame(spot, placed[index]) }
        assertEquals(listOf(1.32f, 2.24f, 3.16f, 4.08f, 5f, 6f, 7f, 8f), placed.drop(8).map { rounded(it.x) })
        placed.drop(8).forEach { assertEquals(1.15f, it.y, 1e-4f); assertEquals(1f, it.cellWidth) }
    }

    @Test fun aRowFannedTowardTheStageIsUntouched() {
        // Twelve seats a pitch apart, each turned toward a point four rows off.
        val fanned = (0 until 12).map { index ->
            val x = index.toFloat()
            seat(x, 0f, Math.toDegrees(kotlin.math.atan2(-(5.5 - x), -4.0)).toFloat())
        }
        val placed = separateCrowdedSpots(fanned)
        fanned.forEachIndexed { index, spot -> assertSame(spot, placed[index]) }
    }

    @Test fun aTurnedRowSpreadsAlongItselfNotAcross() {
        val placed = separateCrowdedSpots(
            listOf(seat(0f, 0f, 90f), seat(0f, 1f, 90f), seat(1.15f, 0f, 90f), seat(1.15f, 0.6f, 90f)),
        )
        assertEquals(
            listOf(0f to 0f, 0f to 1f, 1.15f to -0.16f, 1.15f to 0.76f),
            placed.map { rounded(it.x) to rounded(it.y) },
        )
    }

    @Test fun twoSeatsOnOnePointPart() {
        assertEquals(listOf(0.46f, 0.46f), separateCrowdedSpots(listOf(seat(0f, 0f), seat(0f, 0f))).map { rounded(kotlin.math.abs(it.x)) })
    }
}
