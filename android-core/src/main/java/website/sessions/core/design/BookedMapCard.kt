package website.sessions.core.design

import android.content.res.Resources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.zIndex
import website.sessions.core.R
import java.text.Collator
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The part of a map a party picture frames, in map units — the web's `partyPreviewFrame`,
 * and its turned twin (`turnRect`).
 */
data class MapFrame(val x: Float, val y: Float, val width: Float, val height: Float) {
    /** The same window as the turned layout draws it: a quarter counter-clockwise, the authored top on the left. */
    fun turned(): MapFrame = MapFrame(y, -(x + width), height, width)
}

/** Which corner of the picture the party's capsule takes. Physical sides: the picture is never mirrored. */
enum class PartyCorner(val alignment: Alignment) {
    TopLeft(AbsoluteAlignment.TopLeft),
    TopRight(AbsoluteAlignment.TopRight),
    BottomLeft(AbsoluteAlignment.BottomLeft),
    BottomRight(AbsoluteAlignment.BottomRight),
}

/**
 * The geometry of a party picture, kept free of Compose so the JVM tests can run it: the
 * frame, the quarter turn and the capsule's corner. The web's `SpotMapPartyPicture` and
 * `orientation.ts`.
 */
object SpotMapPartyLayout {
    /** How much larger a turned map must draw before it is worth turning: the web's `TURN_ADVANTAGE`. */
    const val TURN_ADVANTAGE = 1.15f

    /** Air around the room, in map units, so nothing touches the box's edge. */
    private const val PAD = 0.4f

    /** The tight frame round every spot, the stage and the room's drawn markings; null with no spots. */
    fun frame(spots: List<SpotMapSpot>, stage: SpotMapStageShape?, markings: List<SpotMapMarking>): MapFrame? {
        if (spots.isEmpty()) return null
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        fun take(x: Float, y: Float, width: Float, height: Float, rotation: Float) {
            val radians = Math.toRadians(rotation.toDouble())
            val c = abs(cos(radians)).toFloat()
            val s = abs(sin(radians)).toFloat()
            val halfX = (width * c + height * s) / 2
            val halfY = (width * s + height * c) / 2
            minX = min(minX, x - halfX)
            maxX = max(maxX, x + halfX)
            minY = min(minY, y - halfY)
            maxY = max(maxY, y + halfY)
        }
        spots.forEach { take(it.x, it.y, it.cellWidth * SPOT_ICON_FILL, it.cellDepth * SPOT_ICON_FILL, it.rotation) }
        stage?.let { take(it.x, it.y, it.width, it.depth, it.rotation) }
        markings.filter { it.isDrawn }.forEach { take(it.x, it.y, it.width, it.height, it.rotation) }
        return MapFrame(minX - PAD, minY - PAD, maxX - minX + PAD * 2, maxY - minY + PAD * 2)
    }

    /** Whether a room of [frame] draws markedly larger turned a quarter in a [boxWidth] × [boxHeight] box: the web's `decideTurn`. */
    fun shouldTurn(frame: MapFrame, boxWidth: Float, boxHeight: Float): Boolean {
        if (frame.width <= 0f || frame.height <= 0f || boxWidth <= 0f || boxHeight <= 0f) return false
        val upright = min(boxWidth / frame.width, boxHeight / frame.height)
        val turned = min(boxWidth / frame.height, boxHeight / frame.width)
        return turned > upright * TURN_ADVANTAGE
    }

    /** A map point as the turned layout draws it: what SVG's `rotate(-90)` does. */
    fun turnPoint(x: Float, y: Float): Pair<Float, Float> = y to -x

    /**
     * Where the capsule sits: the top right, unless it would cover any part of one of the party's
     * seats, then the first clear corner of top left, bottom right, bottom left — the same rule
     * on every client (the web's `capsuleCorner`). [party] are the party's spot centres in the
     * drawn layout, [pitch] their spacing; a seat is its centre ± half a pitch. [across] and
     * [down] are the capsule's share of the picture's width and height (its size plus its margin
     * over the box's).
     */
    fun capsuleCorner(
        party: List<Pair<Float, Float>>,
        view: MapFrame,
        pitch: Float = 0f,
        across: Float = CAPSULE_ACROSS,
        down: Float = CAPSULE_DOWN,
    ): PartyCorner {
        val order = listOf(PartyCorner.TopRight, PartyCorner.TopLeft, PartyCorner.BottomRight, PartyCorner.BottomLeft)
        return order.firstOrNull { corner ->
            party.none { covers(corner, it.first, it.second, pitch / 2, view, across, down) }
        } ?: PartyCorner.TopRight
    }

    /** The capsule's size with its margin, in dp: what [capsuleCorner] keeps clear. */
    const val CAPSULE_WIDTH_DP = 140f
    const val CAPSULE_HEIGHT_DP = 44f

    /** The capsule's share of the picture when the box isn't known, generously. */
    private const val CAPSULE_ACROSS = 0.5f
    private const val CAPSULE_DOWN = 0.3f

    /**
     * Whether a capsule in [corner] would sit over any of a spot centred at ([x], [y]), [half]
     * a pitch each way: its seat and the face on it, not just its centre.
     */
    private fun covers(corner: PartyCorner, x: Float, y: Float, half: Float, view: MapFrame, across: Float, down: Float): Boolean {
        val left = (x - half - view.x) / view.width
        val right = (x + half - view.x) / view.width
        val top = (y - half - view.y) / view.height
        val bottom = (y + half - view.y) / view.height
        val trailing = corner == PartyCorner.TopRight || corner == PartyCorner.BottomRight
        val lower = corner == PartyCorner.BottomLeft || corner == PartyCorner.BottomRight
        val inX = if (trailing) right > 1 - across else left < across
        val inY = if (lower) bottom > 1 - down else top < down
        return inX && inY
    }

    /** The spots, stage and markings of a map turned a quarter counter-clockwise, every word and face still upright. */
    fun turn(spots: List<SpotMapSpot>): List<SpotMapSpot> = spots.map { spot ->
        val (x, y) = turnPoint(spot.x, spot.y)
        spot.copy(x = x, y = y, rotation = spot.rotation - 90f)
    }

    fun turn(stage: SpotMapStageShape?): SpotMapStageShape? = stage?.let {
        val (x, y) = turnPoint(it.x, it.y)
        // A stage block is drawn along the page's axes, so it turns by trading its sides; an
        // edge is drawn at its rotation.
        if (it.isEdge) it.copy(x = x, y = y, rotation = it.rotation - 90f) else it.copy(x = x, y = y, width = it.depth, depth = it.width)
    }

    fun turnMarkings(markings: List<SpotMapMarking>): List<SpotMapMarking> = markings.map {
        val (x, y) = turnPoint(it.x, it.y)
        it.copy(x = x, y = y, rotation = it.rotation - 90f)
    }

    /** Spot pitches of the room shown around the party on each side: the web's `AROUND_PITCHES`. */
    private const val AROUND_PITCHES = 0.5f
    private const val MIN_ACROSS_PITCHES = 3f
    private const val MIN_DOWN_PITCHES = 3f

    /** How much larger the spots must draw before the card zooms in: the web's `MIN_GAIN`. */
    private const val MIN_GAIN = 1.15f

    /** The largest one spot pitch draws in a close-up, in dp: the web's `MAX_PITCH_SIZE`. A wide card takes in more of the room. */
    private const val MAX_PITCH_SIZE = 72f

    /** The bounds of the [lit] spots (bare ids) as drawn, in map units; null with none. */
    fun partyBounds(spots: List<SpotMapSpot>, lit: Set<String>): MapFrame? {
        val party = spots.filter { bareSpotId(it.id) in lit }
        if (party.isEmpty()) return null
        val frame = frame(party, null, emptyList()) ?: return null
        // `frame` pads for the room's edge; the party's own bounds don't need it.
        return MapFrame(frame.x + 0.4f, frame.y + 0.4f, frame.width - 0.8f, frame.height - 0.8f)
    }

    /**
     * The step a close-up is framed in: the rows' typical gap (the web's `spotPitchOf`, the median gap
     * row by row) wherever the spots name their rows, else the party's nearest neighbour. The
     * nearest neighbour alone framed a party with a seat set half a pitch beside it twice as close
     * as the web did.
     */
    fun pitch(spots: List<SpotMapSpot>, lit: Set<String>): Float =
        if (spots.any { it.rowLabel.isNotEmpty() }) rowPitch(spots) else nearestPitch(spots, lit)

    /** The median gap between neighbouring spots along a row, row by row: 1 with no row of two. */
    fun rowPitch(spots: List<SpotMapSpot>): Float {
        val gaps = spots.groupBy { "${it.sectionId}\u0000${it.rowLabel}" }.values.filter { it.size >= 2 }.flatMap { row ->
            row.sortedWith(compareBy({ it.x }, { it.y })).zipWithNext { a, b -> kotlin.math.hypot(b.x - a.x, b.y - a.y) }
        }.sorted()
        return if (gaps.isEmpty()) 1f else gaps[gaps.size / 2]
    }

    /** The distance from the party's spots to their nearest neighbour. */
    fun nearestPitch(spots: List<SpotMapSpot>, lit: Set<String>): Float {
        var best = Float.POSITIVE_INFINITY
        for (mine in spots) {
            if (bareSpotId(mine.id) !in lit) continue
            for (other in spots) {
                if (other === mine) continue
                val d = kotlin.math.hypot(other.x - mine.x, other.y - mine.y)
                if (d > 0f && d < best) best = d
            }
        }
        return if (best.isFinite()) best else 0f
    }

    /**
     * The close-up a booked card draws: the [party]'s spots and the ones right around them,
     * stretched to the box's proportions and kept inside the [room] where it is big enough — the
     * web's `partyCloseUp`. The whole [room] when a close-up would draw it barely bigger.
     */
    fun closeUp(room: MapFrame, party: MapFrame?, pitch: Float, boxWidth: Float, boxHeight: Float, density: Float = 1f): MapFrame {
        if (party == null || pitch <= 0f || boxWidth <= 0f || boxHeight <= 0f || room.width <= 0f || room.height <= 0f) return room
        val around = pitch * AROUND_PITCHES
        var width = max(party.width + around * 2, pitch * MIN_ACROSS_PITCHES)
        var height = max(party.height + around * 2, pitch * MIN_DOWN_PITCHES)
        val aspect = boxWidth / boxHeight
        if (width / height < aspect) width = height * aspect else height = width / aspect
        // Never larger than a spot's most (the box is in px): a wide card takes in more of the room.
        val most = MAX_PITCH_SIZE * density / pitch
        if (boxWidth / width > most) {
            width = boxWidth / most
            height = boxHeight / most
        }
        val roomScale = min(boxWidth / room.width, boxHeight / room.height)
        if (boxWidth / width < roomScale * MIN_GAIN) return room
        fun fit(center: Float, size: Float, start: Float, length: Float): Float =
            if (size >= length) start + length / 2 - size / 2 else min(max(center - size / 2, start), start + length - size)
        // Slid inside the room grown by the ring, so a party by the wall keeps the ring on that
        // side too: a party in the back row is never cut by the card's edge.
        return MapFrame(
            fit(party.x + party.width / 2, width, room.x - around, room.width + around * 2),
            fit(party.y + party.height / 2, height, room.y - around, room.height + around * 2),
            width,
            height,
        )
    }

    /** The most a close-up widens to give the capsule floor of its own: the web's `CAPSULE_ROOM_MAX_GROWTH`. */
    const val CAPSULE_ROOM_MAX_GROWTH = 1.25f

    /**
     * The close-up moved so its spare floor sits under the capsule — the web's `clearCapsule`. A
     * close-up wider than the room it shows (a narrow house on a wide card) centred the room with
     * floor either side, and the capsule in its corner covered the room's last column. The room
     * moves away from the capsule's side, its ring kept, until the capsule sits over floor; a
     * little short of floor, the close-up widens (up to [CAPSULE_ROOM_MAX_GROWTH], never to the
     * room's whole depth) so it fits. The same down the card when moving across doesn't clear it.
     */
    fun clearCapsule(view: MapFrame, room: MapFrame, pitch: Float, corner: PartyCorner, across: Float, down: Float): MapFrame {
        if (pitch <= 0f || view.width <= 0f || view.height <= 0f) return view
        val around = pitch * AROUND_PITCHES
        val trailing = corner == PartyCorner.TopRight || corner == PartyCorner.BottomRight
        val lower = corner == PartyCorner.BottomLeft || corner == PartyCorner.BottomRight
        var moved = view
        val x = clearAxis(view.x, view.width, view.y, view.height, room.x, room.width, room.y, room.height, around, across, trailing)
        if (x != null) moved = MapFrame(x.start, x.cross, x.size, x.crossSize)
        if (x?.cleared != true) {
            clearAxis(moved.y, moved.height, moved.x, moved.width, room.y, room.height, room.x, room.width, around, down, lower)?.let {
                moved = MapFrame(it.cross, it.start, it.crossSize, it.size)
            }
        }
        return moved
    }

    private class ClearedAxis(val start: Float, val size: Float, val cross: Float, val crossSize: Float, val cleared: Boolean)

    /**
     * One axis of [clearCapsule]: the close-up along it (and the cross axis, which grows with it)
     * moved so the room ends short of the capsule's [share] at the [end] of the picture, or starts
     * past it at the start, as far as its floor allows. Null with no floor to spare along it.
     */
    private fun clearAxis(
        start: Float, size: Float, crossStart: Float, crossSize: Float,
        roomStart: Float, roomSize: Float, roomCrossStart: Float, roomCrossSize: Float,
        around: Float, share: Float, end: Boolean,
    ): ClearedAxis? {
        val grownStart = roomStart - around
        val grownSize = roomSize + around * 2
        if (size <= grownSize || share >= 1f) return null
        val needed = (roomSize + around) / (1 - share)
        var newSize = size
        var newCrossSize = crossSize
        var newCrossStart = crossStart
        if (needed > size) {
            val growth = needed / size
            val grownCrossStart = roomCrossStart - around
            val grownCrossSize = roomCrossSize + around * 2
            // Short of floor by more than the close-up may grow: it only moves.
            if (growth <= CAPSULE_ROOM_MAX_GROWTH && crossSize * growth < grownCrossSize) {
                newSize = needed
                newCrossSize = crossSize * growth
                val center = crossStart + crossSize / 2
                newCrossStart = min(max(center - newCrossSize / 2, grownCrossStart), grownCrossStart + grownCrossSize - newCrossSize)
            }
        }
        val at = if (end) {
            min(grownStart, max(start, roomStart + roomSize - newSize * (1 - share)))
        } else {
            max(grownStart + grownSize - newSize, min(start, roomStart - newSize * share))
        }
        return ClearedAxis(at, newSize, newCrossStart, newCrossSize, newSize >= needed - 1e-4f)
    }

    /** How deep the close-up's fade runs, in spot pitches: the web's `FADE_PITCHES`. */
    private const val FADE_PITCHES = 1.3f

    /** The most of the picture's width or height a fade may take, per edge: the web's `FADE_MAX_SHARE`. */
    private const val FADE_MAX_SHARE = 0.32f

    /**
     * The top and bottom fades: shallower, and never fully clear — the card's top and bottom are hard,
     * fixed borders, so the seats along them thin only to half strength. The web's `FADE_DOWN_PITCHES`,
     * `FADE_DOWN_MAX_SHARE` and `FADE_DOWN_EDGE_OPACITY`.
     */
    private const val FADE_DOWN_PITCHES = 0.65f
    private const val FADE_DOWN_MAX_SHARE = 0.2f
    const val FADE_DOWN_EDGE_OPACITY = 0.5f

    /** The party's glow past its seats, in spot pitches, kept out of the fade: the web's `PARTY_CLEARANCE_PITCHES`. */
    private const val PARTY_CLEARANCE_PITCHES = 0.15f

    /**
     * How far in from each edge a close-up fades the room out, in map units — the web's
     * `closeUpFade`. Only on an edge where the [view] cuts through the [room], so the seats past it
     * trail off and the picture reads as a corner of something bigger; zero on the room's own edge.
     * The left and right fade 1.3 pitches deep, never more than a third of the picture across; the
     * top and bottom a shallower 0.65 pitches, never more than a fifth of its height, and never onto the [party]'s own seats (their
     * bounds, in the picture's frame): each edge stops short of them and their glow, so the seats
     * the picture is about are drawn at full strength on every side. Null with nothing to fade.
     */
    fun closeUpFade(view: MapFrame, room: MapFrame, pitch: Float, party: MapFrame? = null): CloseUpFade? {
        if (!(pitch > 0f)) return null
        // A hair of slack: a close-up slid against the wall lands on it exactly.
        val slack = pitch * 0.05f
        val across = min(pitch * FADE_PITCHES, view.width * FADE_MAX_SHARE)
        val down = min(pitch * FADE_DOWN_PITCHES, view.height * FADE_DOWN_MAX_SHARE)
        val clearance = pitch * PARTY_CLEARANCE_PITCHES
        fun clearOf(distance: Float) = max(0f, distance - clearance)
        val limitLeft = party?.let { clearOf(it.x - view.x) } ?: Float.POSITIVE_INFINITY
        val limitRight = party?.let { clearOf(view.x + view.width - (it.x + it.width)) } ?: Float.POSITIVE_INFINITY
        val limitTop = party?.let { clearOf(it.y - view.y) } ?: Float.POSITIVE_INFINITY
        val limitBottom = party?.let { clearOf(view.y + view.height - (it.y + it.height)) } ?: Float.POSITIVE_INFINITY
        val fade = CloseUpFade(
            left = if (view.x > room.x + slack) min(across, limitLeft) else 0f,
            right = if (view.x + view.width < room.x + room.width - slack) min(across, limitRight) else 0f,
            top = if (view.y > room.y + slack) min(down, limitTop) else 0f,
            bottom = if (view.y + view.height < room.y + room.height - slack) min(down, limitBottom) else 0f,
        )
        return if (fade.left + fade.right + fade.top + fade.bottom > 0f) fade else null
    }

    /**
     * One axis of the fade's mask as gradient stops (offset along [length], opacity), the web's
     * `CloseUpFadeMask` ramp: clear for the outer 30% of each faded edge (where a row's letter is
     * brought in), then a smoothstep up to full strength, so the seats trail off rather than
     * meeting a visible band. [start] and [end] are the two edges' depths. With an [edgeOpacity] (the
     * top and bottom's [FADE_DOWN_EDGE_OPACITY]) there is no clear band: the edge is drawn at that
     * strength, smoothstepping up to full at the fade's inner end.
     */
    fun fadeStops(start: Float, end: Float, length: Float, edgeOpacity: Float = 0f): List<Pair<Float, Float>> {
        val steps = if (edgeOpacity > 0f) listOf(0f, 0.25f, 0.5f, 0.75f, 1f) else listOf(0f, 0.3f, 0.5f, 0.65f, 0.8f, 1f)
        val band = if (edgeOpacity > 0f) 0f else 0.3f
        fun ease(t: Float): Float {
            val u = max(0f, (t - band) / (1 - band))
            return edgeOpacity + (1 - edgeOpacity) * u * u * (3 - 2 * u)
        }
        val stops = mutableListOf<Pair<Float, Float>>()
        if (start > 0f && length > 0f) steps.forEach { stops += (it * start / length) to ease(it) } else stops += 0f to 1f
        if (end > 0f && length > 0f) steps.reversed().forEach { stops += (1 - it * end / length) to ease(it) } else stops += 1f to 1f
        return stops
    }

    /**
     * Whether a spot at ([x], [y]) sits inside one of the close-up's faded edges. Such a spot, if it
     * isn't the party's, draws no number: the fade thins its seat, but a dark number stays legible
     * for longer, and beside a row letter brought in over that edge it read as one label ("F" by
     * seat 17's "7" read "F7"). The web's picture draws no number on a quiet seat at all.
     */
    fun inFade(x: Float, y: Float, view: MapFrame, fade: CloseUpFade?): Boolean {
        if (fade == null) return false
        return (fade.left > 0f && x < view.x + fade.left) ||
            (fade.right > 0f && x > view.x + view.width - fade.right) ||
            (fade.top > 0f && y < view.y + fade.top) ||
            (fade.bottom > 0f && y > view.y + view.height - fade.bottom)
    }

    /** How far past a row's end seat its letter sits, in spot pitches: the web's `ROW_LABEL_GAP`. */
    private const val ROW_LABEL_GAP = 0.95f

    /** Half a row letter's footprint, in map units: the web's `ROW_LABEL_HALF_SIZE`. */
    const val ROW_LABEL_HALF_SIZE = 0.3f

    /** A row letter's size, in map units: the web's `.RowEndLabel` font size. */
    const val ROW_LABEL_FONT_SIZE = 0.44f

    private val letters = Regex("[A-Za-z]")

    /**
     * Every lettered row's name at both of its ends — "E ● ● ● ● E" — the web's `rowEndLabels`:
     * one [pitch] step ([ROW_LABEL_GAP]) past each end seat, continuing the row's own line. Only
     * rows named with letters (numbered rows would read as seat numbers) of two seats or more. The
     * ends are found along the row, across the way its middle seat faces, so a curved row labels
     * its true ends. Keyed `section|row`. (The web also lines a block's letters up on one curve;
     * a close-up shows one row's, so each keeps its natural place here.)
     */
    fun rowEndLabels(spots: List<SpotMapSpot>, pitch: Float): List<CloseUpRowLabel> {
        val rows = LinkedHashMap<String, MutableList<SpotMapSpot>>()
        for (spot in spots) {
            if (!letters.containsMatchIn(spot.rowLabel)) continue
            rows.getOrPut("${spot.sectionId}|${spot.rowLabel}") { mutableListOf() } += spot
        }
        val gap = pitch * ROW_LABEL_GAP
        return rows.flatMap { (key, row) ->
            if (row.size < 2) return@flatMap emptyList()
            val middle = row[row.size / 2]
            val radians = Math.toRadians(middle.rotation.toDouble())
            val acrossX = cos(radians).toFloat()
            val acrossY = sin(radians).toFloat()
            val ordered = row.sortedBy { it.x * acrossX + it.y * acrossY }
            listOf(ordered[0] to ordered[1], ordered.last() to ordered[ordered.size - 2]).map { (end, next) ->
                val dx = end.x - next.x
                val dy = end.y - next.y
                val length = kotlin.math.hypot(dx, dy).takeIf { it > 0f } ?: 1f
                CloseUpRowLabel(key, middle.rowLabel, end.x + dx / length * gap, end.y + dy / length * gap)
            }
        }
    }

    /**
     * The party's own rows' letters for a close-up — the web's `closeUpRowLabels`. [labels] are
     * the party's rows' end letters ([rowEndLabels]), in the picture's frame. Each row shows one:
     * its left end's (smaller x), or its right end's only when the left one is left out. A letter
     * whose row runs on past the picture is brought in to just inside the edge it was cut off by,
     * over the faded seats there; one that would then sit on an edge the close-up doesn't [fade]
     * (over a seat drawn at full strength), or on the [party]'s own seats (their centres), is left out.
     */
    fun closeUpRowLabels(
        labels: List<CloseUpRowLabel>,
        view: MapFrame,
        fade: CloseUpFade?,
        party: List<Pair<Float, Float>>,
        pitch: Float,
        halfSize: Float = ROW_LABEL_HALF_SIZE,
    ): List<CloseUpRowLabel> {
        val inset = halfSize + pitch * 0.12f
        val left = view.x + inset
        val right = view.x + view.width - inset
        val top = view.y + inset
        val bottom = view.y + view.height - inset
        fun place(label: CloseUpRowLabel): CloseUpRowLabel? {
            val x = min(max(label.x, left), right)
            val y = min(max(label.y, top), bottom)
            // Brought in over an edge the close-up draws at full strength, it would sit on a seat
            // there: leave it out.
            if ((x > label.x && (fade?.left ?: 0f) <= 0f) ||
                (x < label.x && (fade?.right ?: 0f) <= 0f) ||
                (y > label.y && (fade?.top ?: 0f) <= 0f) ||
                (y < label.y && (fade?.bottom ?: 0f) <= 0f)
            ) {
                return null
            }
            if (party.any { (sx, sy) -> kotlin.math.hypot(sx - x, sy - y) < pitch * 0.5f + halfSize }) return null
            return label.copy(x = x, y = y)
        }
        // One letter a row: the left end's, the right end's only when the left one is left out.
        return labels.groupBy { it.key }.values.mapNotNull { ends ->
            ends.sortedWith(compareBy({ it.x }, { it.y })).firstNotNullOfOrNull(::place)
        }
    }
}

/** How far in from each edge a close-up fades the room out, in map units: zero on the room's own edges. */
data class CloseUpFade(val left: Float, val right: Float, val top: Float, val bottom: Float)

/** A row's letter as a close-up draws it, keyed `section|row`, centred on [x]/[y] in map units. */
data class CloseUpRowLabel(val key: String, val label: String, val x: Float, val y: Float)

/**
 * The words for the places a party holds, from the activity's noun: "Spot 5", "Spots 3 and 4",
 * "5 spots" (or seats). The web's `bookedPlaces` / `placeCount`.
 */
class PartyPlacesWords(
    val one: (label: String, seat: Boolean) -> String,
    val two: (first: String, second: String, seat: Boolean) -> String,
    val count: (count: Int, seat: Boolean) -> String,
) {
    companion object {
        /** The words from android-core's own strings. */
        fun from(resources: Resources) = PartyPlacesWords(
            one = { label, seat -> resources.getString(if (seat) R.string.party_place_seat else R.string.party_place_spot, label) },
            two = { first, second, seat -> resources.getString(if (seat) R.string.party_places_two_seat else R.string.party_places_two_spot, first, second) },
            count = { count, seat ->
                resources.getQuantityString(if (seat) R.plurals.party_place_count_seat else R.plurals.party_place_count_spot, count, count)
            },
        )
    }
}

object PartyPlaces {
    /**
     * The capsule's short words for the party's places, [labels] already in the picture's order
     * (left to right): "F14", "F14 + F15", "F14 + F15 + F16"; past three, or with none, [fallback]
     * (the count, "4 seats", or the caller's own words). The full sentence ("Spots F14 and F15")
     * stays for TalkBack.
     */
    fun compact(labels: List<String>, fallback: String?): String? {
        val distinct = labels.distinct()
        return if (distinct.size in 1..MAX_COMPACT_PLACES && distinct.none { it.isBlank() }) distinct.joinToString(" + ") else fallback
    }

    /** How many places the capsule names one by one before it counts them. */
    private const val MAX_COMPACT_PLACES = 3

    /**
     * The party's places in reading order, numbers compared as numbers ("A9" before "A10"),
     * as the web sorts them with `localeCompare(…, {numeric: true})`.
     */
    fun sorted(labels: List<String>): List<String> {
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        return labels.distinct().sortedWith { a, b -> compareNumeric(a, b, collator) }
    }

    /** Two place labels in that same reading order ("A9" before "A10"): a ticket order's seats, too. */
    fun compare(a: String, b: String): Int =
        compareNumeric(a, b, Collator.getInstance().apply { strength = Collator.SECONDARY })

    /** "Spot 5", "Spots 3 and 4", or "5 spots" past two; null with no labels. */
    fun label(labels: List<String>, seat: Boolean, words: PartyPlacesWords): String? {
        val sorted = sorted(labels)
        return when (sorted.size) {
            0 -> null
            1 -> words.one(sorted[0], seat)
            2 -> words.two(sorted[0], sorted[1], seat)
            else -> words.count(sorted.size, seat)
        }
    }

    private val chunk = Regex("\\d+|\\D+")

    private fun compareNumeric(a: String, b: String, collator: Collator): Int {
        val left = chunk.findAll(a).map { it.value }.toList()
        val right = chunk.findAll(b).map { it.value }.toList()
        for (i in 0 until min(left.size, right.size)) {
            val l = left[i]
            val r = right[i]
            val ln = l.toBigIntegerOrNull()
            val rn = r.toBigIntegerOrNull()
            val order = if (ln != null && rn != null) ln.compareTo(rn) else collator.compare(l, r)
            if (order != 0) return order
        }
        return left.size.compareTo(right.size)
    }
}

/** The booked map card's one height, whoever and however many were booked: the buyer's booked views and the staff Booking screen alike. */
val BOOKED_MAP_CARD_HEIGHT: Dp = 168.dp

/** How many faces the capsule shows before the rest are counted: the web's `MAX_FACES`. */
private const val MAX_FACES = 3

/**
 * The party's spots in the order the picture draws them: left to right by their drawn x, ties top
 * first. [spots] are in the picture's (turned, when it turns) frame.
 */
fun partySpotsInMapOrder(spots: List<SpotMapSpot>, lit: Set<String>): List<SpotMapSpot> =
    spots.filter { bareSpotId(it.id) in lit }.sortedWith(compareBy({ it.x }, { it.y }))

/**
 * The capsule's faces in the order their seats read in the picture — a theatre's seat numbers
 * often run right to left, so seat order isn't map order: left to right by the leftmost seat each
 * person holds ([occupants], by bare spot id, matched to [people] by key), ties top first. Anyone
 * with no seat in the picture follows, in their own order.
 */
fun facesInMapOrder(people: List<SpotOccupant>, occupants: Map<String, SpotOccupant>, spots: List<SpotMapSpot>): List<SpotOccupant> {
    val seatOf = mutableMapOf<String, SpotMapSpot>()
    for (spot in spots.sortedWith(compareBy({ it.x }, { it.y }))) {
        val person = occupants[bareSpotId(spot.id)] ?: continue
        seatOf.putIfAbsent(person.key, spot)
    }
    // A stable sort: the unseated keep their order, after everyone seated.
    return people.sortedWith(
        compareBy<SpotOccupant>({ if (seatOf[it.key] == null) 1 else 0 }, { seatOf[it.key]?.x ?: 0f }, { seatOf[it.key]?.y ?: 0f }),
    )
}

/**
 * A small still picture of the room with only the party in it — the web's
 * `SpotMapPartyPreview` in its `BookedHero` card, and the buyer's booked `BookedMapCard` made shared. Drawn by the picker's own renderer
 * ([drawMapSpot] and the room's markings), so every reformer, bike or seat looks as it did when
 * it was picked; framed tightly round the room and turned a quarter when that fills the strip
 * better. The party's spots are lit in the accent, each with its occupant's face (or its number
 * when nobody is named); every other spot is one quiet tone, free and taken alike.
 *
 * A capsule over the corner away from the party carries up to three faces (+N) and [places]
 * ("Spots 3 and 4"). One fixed [height], in a rounded card, whatever was booked. Nothing on it
 * responds; [contentDescription] says who sits where.
 */
@Composable
fun BookedMapCard(
    spots: List<SpotMapSpot>,
    stage: SpotMapStageShape?,
    markings: List<SpotMapMarking>,
    /** The party's spot ids (bare or `gid://`): the only spots lit. */
    highlight: Set<String>,
    /** Who is on which of them, by bare spot id: their face replaces the spot's number. */
    occupants: Map<String, SpotOccupant>,
    /** Everyone holding a place: the capsule's faces, drawn in the order their seats read in the picture. */
    people: List<SpotOccupant>,
    /**
     * "Spot 5", "Spots 3 and 4", "5 spots"; null leaves the capsule to the faces. The capsule itself
     * shows the party's spot labels in map order ("F14 + F15") for up to three, this past them.
     */
    places: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    height: Dp = BOOKED_MAP_CARD_HEIGHT,
    /** Frame the party and its neighbours, filling the card, rather than the whole room. */
    closeUp: Boolean = false,
    /** Makes the card one button that opens the whole map; [openLabel] says so to TalkBack. */
    onOpen: (() -> Unit)? = null,
    openLabel: String? = null,
    /**
     * Stands in for the card while its room is read: the room's spots where they sit, in the card's
     * quiet tone over the skeleton's sweep, with the party's own lit — no faces and no capsule,
     * which come with the booking's people. Built from the room's outline, at the framing the room
     * will take, so the room fades in over it with nothing moving.
     */
    placeholder: Boolean = false,
    /**
     * Fill the card edge to edge, upright: the whole room when it is the card's shape, its long side
     * cut around the party when it isn't — a press-and-hold peek, where the room is large, never banded.
     */
    fill: Boolean = false,
    /** No corners or hairline of its own: the host's surface is the card (a peek). */
    flush: Boolean = false,
) {
    // Seats crowded closer than a seat's width drawn clear of each other, each at its own size.
    @Suppress("NAME_SHADOWING")
    val spots = remember(spots) { separateCrowdedSpots(spots) }
    val brand = LocalBrandTheme.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val lit = highlight.map(::bareSpotId).toSet()
    val drawnMarkings = markings.filter { it.isDrawn }
    val frame = SpotMapPartyLayout.frame(spots, stage, drawnMarkings) ?: return
    // The picker's own frame (SpotMapGround): an accent-traced wash and hairline, so the small map
    // is the room the buyer picked from, not a grey copy of it.
    val shape = if (flush) androidx.compose.ui.graphics.RectangleShape else brand.radii.mdShape
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .spotMapGround(brand, shape, hairline = !flush)
            .then(
                if (onOpen != null) {
                    Modifier.clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
                } else {
                    Modifier
                },
            )
            .then(
                if (placeholder) {
                    // Read as loading, not as a map to act on.
                    Modifier.clearAndSetSemantics {}
                } else {
                    Modifier.semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
                },
            ),
    ) {
        // A placeholder's surface carries the skeleton's sweep, under the room's spots.
        if (placeholder) Box(Modifier.matchParentSize().skeletonShimmer())
        val roomInset = with(density) { 12.dp.toPx() }
        val fullWidth = with(density) { maxWidth.toPx() }
        val fullHeight = with(density) { maxHeight.toPx() }
        // A close-up never turns: the party's corner reads the same way on every client, the
        // front at the top, whatever the card's shape.
        val turned = !fill && !closeUp && SpotMapPartyLayout.shouldTurn(frame, fullWidth - roomInset * 2, fullHeight - roomInset * 2)
        val roomView = if (turned) frame.turned() else frame
        val shownSpots = bookedPictureSpots(if (turned) SpotMapPartyLayout.turn(spots) else spots, lit)
        // The close-up is cut from the room as drawn, edge to edge: the spots it cuts are cut by
        // the card, not by a margin inside it.
        val framed = if (closeUp) {
            SpotMapPartyLayout.closeUp(
                roomView,
                SpotMapPartyLayout.partyBounds(shownSpots, lit),
                SpotMapPartyLayout.pitch(shownSpots, lit),
                fullWidth,
                fullHeight,
                density.density,
            )
        } else {
            roomView
        }
        val partySpots = shownSpots.filter { bareSpotId(it.id) in lit }
        val capsuleAcross = (SpotMapPartyLayout.CAPSULE_WIDTH_DP * density.density / fullWidth).coerceIn(0f, 1f)
        val capsuleDown = (SpotMapPartyLayout.CAPSULE_HEIGHT_DP * density.density / fullHeight).coerceIn(0f, 1f)
        val partyPitch = SpotMapPartyLayout.pitch(shownSpots, lit)
        val framedCorner = SpotMapPartyLayout.capsuleCorner(partySpots.map { it.x to it.y }, framed, partyPitch, capsuleAcross, capsuleDown)
        // A close-up with floor to spare puts it under the capsule, so the capsule covers no seat
        // (the web's `clearCapsule`).
        val zoomed = if (framed != roomView) {
            SpotMapPartyLayout.clearCapsule(framed, roomView, partyPitch, framedCorner, capsuleAcross, capsuleDown)
        } else {
            framed
        }
        val view = zoomed
        val inset = if (zoomed != roomView || fill) 0f else roomInset
        val boxWidth = fullWidth - inset * 2
        val boxHeight = fullHeight - inset * 2
        val shownStage = if (turned) SpotMapPartyLayout.turn(stage) else stage
        val shownMarkings = if (turned) SpotMapPartyLayout.turnMarkings(drawnMarkings) else drawnMarkings
        val geometry = if (fill) {
            // Covering the box: as much of the room as fits its shape, centred on the party and
            // kept inside the room.
            val scale = max(0.0001f, max(boxWidth / view.width, boxHeight / view.height))
            val shownWidth = boxWidth / scale
            val shownHeight = boxHeight / scale
            val party = shownSpots.filter { bareSpotId(it.id) in lit }.ifEmpty { shownSpots }
            val focusX = party.map { it.x }.average().toFloat()
            val focusY = party.map { it.y }.average().toFloat()
            val x = (focusX - shownWidth / 2).coerceIn(view.x, max(view.x, view.x + view.width - shownWidth))
            val y = (focusY - shownHeight / 2).coerceIn(view.y, max(view.y, view.y + view.height - shownHeight))
            MapGeometry(x, y, scale, boxWidth, boxHeight)
        } else {
            val scale = max(0.0001f, min(boxWidth / view.width, boxHeight / view.height))
            // Centred in the box: the frame's origin moved back by the slack on each side.
            val slackX = (boxWidth - view.width * scale) / 2 + inset
            val slackY = (boxHeight - view.height * scale) / 2 + inset
            MapGeometry(view.x - slackX / scale, view.y - slackY / scale, scale, boxWidth + inset * 2, boxHeight + inset * 2)
        }
        val partyOccupants = occupants.filterKeys { it in lit }
        // A close-up cut from a bigger room fades out toward the edges it cuts through (never over
        // the party's own seats), and names the party's row at its ends (or, past the picture,
        // just inside the faded edge), so it reads as a corner of the house: the web's
        // `closeUpFade` and `closeUpRowLabels`. Everything here is in the drawn (turned) frame.
        val cutFromRoom = zoomed != roomView
        val pitch = if (cutFromRoom) SpotMapPartyLayout.pitch(shownSpots, lit) else 0f
        val fade = if (cutFromRoom) {
            SpotMapPartyLayout.closeUpFade(view, roomView, pitch, SpotMapPartyLayout.partyBounds(shownSpots, lit))
        } else {
            null
        }
        val rowLabels = if (cutFromRoom && !placeholder) {
            val partyRows = partySpots.map { "${it.sectionId}|${it.rowLabel}" }.toSet()
            SpotMapPartyLayout.closeUpRowLabels(
                SpotMapPartyLayout.rowEndLabels(shownSpots, pitch).filter { it.key in partyRows },
                view,
                fade,
                partySpots.map { it.x to it.y },
                pitch,
            )
        } else {
            emptyList()
        }
        val rowInk = spotMapInk(brand).copy(alpha = 0.62f)
        Box(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    // Its own layer, so the fade can thin what's drawn into it and nothing under it.
                    .then(if (fade != null) Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else Modifier),
            ) {
                val drawn = shownSpots.map { spot ->
                    val quietInFade = bareSpotId(spot.id) !in lit && SpotMapPartyLayout.inFade(spot.x, spot.y, view, fade)
                    (if (quietInFade) spot.copy(number = "") else spot).withoutNumberUnder(partyOccupants)
                }
                draw(drawn, shownStage, shownMarkings, geometry, brand, measurer)
                if (fade != null) drawCloseUpFade(fade, view, geometry)
            }
            // Over the fade: the one word of where the party is, firmer than the picker's.
            if (rowLabels.isNotEmpty()) {
                Canvas(Modifier.fillMaxSize()) {
                    val style = TextStyle(
                        fontSize = (SpotMapPartyLayout.ROW_LABEL_FONT_SIZE * geometry.scale).toSp(),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.02.em,
                        color = rowInk,
                    )
                    rowLabels.forEach { label ->
                        val text = measurer.measure(label.label, style, maxLines = 1, softWrap = false)
                        val at = geometry.point(label.x, label.y)
                        drawText(text, topLeft = Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f))
                    }
                }
            }
            if (!placeholder) SpotOccupantFaces(shownSpots, partyOccupants, geometry)
        }
        // Worked out on the close-up as framed: moving it for the capsule never brings the party under it.
        val corner = framedCorner
        if (!placeholder) {
            // Faces and labels in the order the picture draws the party's seats, after any turn.
            PartyCapsule(
                facesInMapOrder(people, partyOccupants, shownSpots),
                PartyPlaces.compact(partySpotsInMapOrder(shownSpots, lit).map { it.label }, places),
                Modifier.align(corner.alignment).padding(10.dp).clearAndSetSemantics {},
            )
        }
    }
}

/**
 * Thins what's already drawn toward each faded edge of the close-up: a mask across and one down,
 * multiplied in (`DstIn`), as the web's `CloseUpFadeMask`. Drawn into the room's own offscreen layer.
 */
private fun DrawScope.drawCloseUpFade(fade: CloseUpFade, view: MapFrame, geometry: MapGeometry) {
    val topLeft = geometry.point(view.x, view.y)
    val bottomRight = geometry.point(view.x + view.width, view.y + view.height)
    fun stops(start: Float, end: Float, length: Float, edgeOpacity: Float = 0f) =
        SpotMapPartyLayout.fadeStops(start, end, length, edgeOpacity).map { (offset, opacity) -> offset to Color.Black.copy(alpha = opacity) }.toTypedArray()
    if (fade.left > 0f || fade.right > 0f) {
        drawRect(
            Brush.horizontalGradient(*stops(fade.left, fade.right, view.width), startX = topLeft.x, endX = bottomRight.x),
            blendMode = BlendMode.DstIn,
        )
    }
    if (fade.top > 0f || fade.bottom > 0f) {
        drawRect(
            Brush.verticalGradient(*stops(fade.top, fade.bottom, view.height, SpotMapPartyLayout.FADE_DOWN_EDGE_OPACITY), startY = topLeft.y, endY = bottomRight.y),
            blendMode = BlendMode.DstIn,
        )
    }
}

/**
 * The room's spots as a booked picture draws them: the party's ([lit], bare ids) as picked, every
 * other one in one quiet tone, and no step-free or companion badges: they help a person choose a
 * seat, and on a picture of seats already booked they only crowd the faces. A wheelchair space
 * stays a space. The card's own description says who sits where.
 */
internal fun bookedPictureSpots(spots: List<SpotMapSpot>, lit: Set<String>): List<SpotMapSpot> = spots.map { spot ->
    spot.copy(
        state = if (bareSpotId(spot.id) in lit) SpotMapSpot.State.Selected else SpotMapSpot.State.Unavailable,
        accessible = false,
        companion = false,
    )
}

/** The party over the map: up to three faces, "+N", and the places they hold, on a small frosted tag. */
@Composable
private fun PartyCapsule(people: List<SpotOccupant>, places: String?, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    // A place that names nobody has no face to show: it counts in "+N" only.
    val faces = people.filter { it.name.isNotBlank() || it.imageUrl != null }.take(MAX_FACES)
    val more = people.size - faces.size
    if (faces.isEmpty() && places == null) return
    Row(
        modifier
            .shadow(6.dp, CircleShape, ambientColor = brand.surfacePrimaryText.copy(alpha = 0.25f), spotColor = brand.surfacePrimaryText.copy(alpha = 0.25f))
            .background(brand.surfacePrimaryBackground.copy(alpha = 0.92f), CircleShape)
            .padding(start = 3.dp, end = if (places != null) 8.dp else 3.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (faces.isNotEmpty()) {
            // Each face over a third of the one before, the leftmost on top.
            Row(horizontalArrangement = Arrangement.spacedBy((-7).dp), verticalAlignment = Alignment.CenterVertically) {
                faces.forEachIndexed { index, person ->
                    Avatar(
                        imageUrl = person.imageUrl,
                        initials = initials(person.name),
                        thumbHash = person.thumbHash,
                        colorSeed = person.name,
                        diameter = CAPSULE_FACE,
                        modifier = Modifier
                            .zIndex((faces.size - index).toFloat())
                            .border(1.5.dp, brand.surfacePrimaryBackground, CircleShape),
                    )
                }
                if (more > 0) {
                    Box(
                        Modifier
                            .size(CAPSULE_FACE)
                            .border(1.5.dp, brand.surfacePrimaryBackground, CircleShape)
                            .background(brand.surfaceSecondaryBackground, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+$more", style = SessionsType.captionStrong, color = brand.surfacePrimaryText, maxLines = 1)
                    }
                }
            }
        }
        places?.let {
            Text(it, style = SessionsType.captionStrong, color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A face's size in the capsule. */
private val CAPSULE_FACE = 20.dp

/** The places wording from android-core's strings, for a composable caller. */
@Composable
fun rememberPartyPlacesWords(): PartyPlacesWords = PartyPlacesWords.from(LocalContext.current.resources)
