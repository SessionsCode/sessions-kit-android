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
    // Seat map text — one rule on every client. These constants have twins that must move with
    // them: iPhone's `SpotMapFit.swift` (packages/swift-core, SessionsDesignSystem) and the web's
    // `SpotMapModel.ts` / `SpotMapView.tsx`. Change one, change all three. Sizes are in dp, the
    // iPhone's points: fixed on-screen sizes, not scaled with the font size.

    /**
     * A seat's number, as a share of the room its drawing gives it (the drawn width, or the cell's
     * short side × `SPOT_ICON_FILL` for a narrow drawing), centred on the drawing's number window
     * (a reformer's lower box): a fitted reformer's number fills it without touching its edges.
     */
    const val SEAT_NUMBER_SHARE = 0.42

    /** The largest a seat's number is set, in dp. */
    const val SEAT_NUMBER_MAX_DP = 13.0

    /** Under this many dp the number isn't drawn: squeezed, it reads as noise. */
    const val SEAT_NUMBER_MIN_DP = 8.0

    /** A seat's number size in dp for [labelRoomDp] of drawing, or null when too small to read. */
    fun seatNumberSize(labelRoomDp: Double): Double? {
        val size = labelRoomDp * SEAT_NUMBER_SHARE
        return if (size >= SEAT_NUMBER_MIN_DP) min(SEAT_NUMBER_MAX_DP, size) else null
    }

    /**
     * A row letter's size as a share of a seat's drawn radius on screen, clamped to
     * [ROW_LETTER_MIN_DP]…[ROW_LETTER_MAX_DP], medium weight, in the map's ink at
     * [ROW_LETTER_INK_ALPHA].
     */
    const val ROW_LETTER_SEAT_SHARE = 0.95
    const val ROW_LETTER_MIN_DP = 9.0
    const val ROW_LETTER_MAX_DP = 15.0
    const val ROW_LETTER_INK_ALPHA = 0.42f

    /** A row letter's size in dp for a seat drawn [seatRadiusDp] round. */
    fun rowLetterSize(seatRadiusDp: Double): Double =
        (seatRadiusDp * ROW_LETTER_SEAT_SHARE).coerceIn(ROW_LETTER_MIN_DP, ROW_LETTER_MAX_DP)

    /**
     * The gap between a spot's drawn edge and its row letter, as a share of the letter's size:
     * enough that the letter reads as the row's name, not part of its first spot — 9dp at a fitted
     * studio's 15dp letters.
     */
    const val ROW_LETTER_GAP_SHARE = 0.6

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
