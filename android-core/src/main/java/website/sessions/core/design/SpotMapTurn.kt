package website.sessions.core.design

import kotlin.math.min

/**
 * Turning a long map on its side to fit its box — the web's `spot-map/orientation.ts`.
 *
 * Maps are authored the way the room is drawn, front at the top. A studio of two long lines of
 * reformers down one wall is tall and thin, and drawn upright into a phone-wide box it fits by
 * its height and leaves most of the width empty; turned a quarter it fills the box.
 *
 * The turn is a quarter *counter-clockwise* of the layout: a map point (x, y) draws at (y, −x),
 * so the authored top (the front, the stage, the street) ends up on the left. It turns the
 * coordinates, not the picture: every facing gets [TURN_DEGREES], while numbers, avatars and
 * labels stay upright. Map coordinates stay authored everywhere else; only the drawing and the
 * pointer go through [turnPoint] / [unturnPoint].
 *
 * Buyer maps only: staff and kiosk maps keep the layout the venue drew.
 */
object SpotMapTurn {
    /** How much larger a turned map must draw before it is worth turning. */
    const val TURN_ADVANTAGE = 1.15f

    /** The rotation that turns the layout: a quarter counter-clockwise. */
    const val TURN_DEGREES = -90f

    /** The scales a map of [contentWidth] × [contentHeight] draws at in the box, fitted whole: upright, then turned. */
    fun scales(contentWidth: Float, contentHeight: Float, boxWidth: Float, boxHeight: Float): Pair<Float, Float> {
        if (!(contentWidth > 0f) || !(contentHeight > 0f) || !(boxWidth > 0f) || !(boxHeight > 0f)) return 0f to 0f
        return min(boxWidth / contentWidth, boxHeight / contentHeight) to min(boxWidth / contentHeight, boxHeight / contentWidth)
    }

    /**
     * Whether a map whose authored extent is [contentWidth] × [contentHeight] should be drawn
     * turned in a [boxWidth] × [boxHeight] box: only when turned it draws more than
     * [TURN_ADVANTAGE] times larger. [current] is what is on screen now: a turned map goes back
     * upright only once upright is the same margin better, so a wobbling box can't flip it.
     */
    fun decideTurn(contentWidth: Float, contentHeight: Float, boxWidth: Float, boxHeight: Float, current: Boolean = false): Boolean {
        val (upright, turned) = scales(contentWidth, contentHeight, boxWidth, boxHeight)
        if (!(upright > 0f) || !(turned > 0f)) return current
        return if (current) !(upright > turned * TURN_ADVANTAGE) else turned > upright * TURN_ADVANTAGE
    }

    /** A map point (or vector) where the turned layout draws it: (x, y) → (y, −x). */
    fun turnPoint(x: Float, y: Float): Pair<Float, Float> = y to -x

    /** A point on the turned layout, back in map coordinates. */
    fun unturnPoint(x: Float, y: Float): Pair<Float, Float> = -y to x

    /** A map rectangle (left, top, width, height) as the turned layout draws it. */
    fun turnRect(left: Float, top: Float, width: Float, height: Float): FloatArray =
        floatArrayOf(top, -(left + width), height, width)

    /** A facing, in degrees, as the layout draws it. */
    fun turnRotation(rotation: Float, turned: Boolean): Float = if (turned) rotation + TURN_DEGREES else rotation

    /**
     * A text rotation on screen brought into [-90, 90), so it never reads upside down and a
     * label on end reads bottom to top — down the left of a turned map, where its front is.
     */
    fun uprightOnScreen(rotation: Float): Float {
        var turned = ((rotation % 360f) + 360f) % 360f
        if (turned >= 180f) turned -= 360f
        if (turned >= 90f) turned -= 180f
        if (turned < -90f) turned += 180f
        return turned
    }
}

/** This spot as the turned layout draws it: moved, and its facing turned with the room. */
fun SpotMapSpot.turned(): SpotMapSpot {
    val (tx, ty) = SpotMapTurn.turnPoint(x, y)
    return copy(x = tx, y = ty, rotation = rotation + SpotMapTurn.TURN_DEGREES)
}

/**
 * The stage as the turned layout draws it. A box turned a quarter is the same box with its sides
 * swapped, which also suits the axis-aligned stage the canvases draw.
 */
fun SpotMapStageShape.turned(): SpotMapStageShape {
    val (tx, ty) = SpotMapTurn.turnPoint(x, y)
    return copy(x = tx, y = ty, width = depth, depth = width)
}

/** A room marking as the turned layout draws it; its words still read upright. */
fun SpotMapMarking.turned(): SpotMapMarking {
    val (tx, ty) = SpotMapTurn.turnPoint(x, y)
    return copy(x = tx, y = ty, rotation = rotation + SpotMapTurn.TURN_DEGREES, onTurnedMap = true)
}
