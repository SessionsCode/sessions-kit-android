package website.sessions.core.design

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * How a seat picker fits a room to its card: to what the spots actually draw, with the row
 * letters close beside their rows and the rows centred.
 *
 * A block's cell is the floor a spot is given, not what it draws: a reformer is a third as wide
 * as its cell, so fitting the cells left a band of empty floor between every reformer and past
 * both ends of a row, and the room drew small inside a wide card. The iPhone's `SpotMapFit` is
 * the same math.
 */
object SpotMapFit {
    /** The gap between a spot's drawn edge and its row letter, as a share of the letter's size. */
    const val ROW_LETTER_GAP_SHARE = 0.3

    /** Half a capital's width, as a share of its size. */
    const val LETTER_HALF_WIDTH_SHARE = 0.36

    /**
     * Half the box a spot's drawing covers on the map, turned with its row: its block's drawing
     * at the size [drawMapSpot] paints it, or a disc (a wheelchair space's square) the cell's
     * short side across.
     */
    fun drawnHalfExtent(
        icon: String?,
        wheelchair: Boolean,
        cellWidth: Double,
        cellDepth: Double,
        rotation: Double,
    ): Pair<Double, Double> {
        val drawing = icon?.let { SPOT_ICON_DRAWINGS[it] }?.takeUnless { wheelchair }
        val width: Double
        val depth: Double
        if (drawing != null) {
            val scale = drawing.scale(cellWidth.toFloat(), cellDepth.toFloat()).toDouble()
            width = drawing.width.toDouble() * scale
            depth = drawing.depth.toDouble() * scale
        } else {
            width = min(cellWidth, cellDepth) * SPOT_ICON_FILL
            depth = width
        }
        val radians = rotation * PI / 180
        val cosine = abs(cos(radians))
        val sine = abs(sin(radians))
        return (width * cosine + depth * sine) / 2 to (width * sine + depth * cosine) / 2
    }

    /**
     * How far a row letter's centre sits from its end spot's centre, along the row: just past
     * the spot's drawn edge, not a spot pitch away.
     */
    fun rowLetterOffset(drawnHalfAlong: Double, letterSize: Double): Double =
        drawnHalfAlong + letterSize * (ROW_LETTER_GAP_SHARE + LETTER_HALF_WIDTH_SHARE)

    /** The room a row letter takes past its end spot's drawn edge. */
    fun rowLetterRoom(letterSize: Double): Double =
        letterSize * (ROW_LETTER_GAP_SHARE + LETTER_HALF_WIDTH_SHARE * 2)

    /**
     * `minX…maxX` widened just enough that [center] is its middle: the rows sit in the middle of
     * the card, the letters at both ends the same distance from its edges, even when a stage set
     * off to one side reaches past them.
     */
    fun centred(minX: Double, maxX: Double, center: Double): Pair<Double, Double> {
        val half = max(center - minX, maxX - center)
        return center - half to center + half
    }
}
