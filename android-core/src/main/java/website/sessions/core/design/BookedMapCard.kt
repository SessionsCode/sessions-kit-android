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
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
     * The corner away from the party's own spots, so the capsule never covers what it
     * describes: the party in the right half puts it on the left, in the top half at the
     * bottom. [party] are the party's spot centres in the drawn layout; with none it sits
     * bottom right, as on the web.
     */
    fun capsuleCorner(party: List<Pair<Float, Float>>, view: MapFrame): PartyCorner {
        if (party.isEmpty()) return PartyCorner.BottomRight
        val meanX = party.sumOf { it.first.toDouble() }.toFloat() / party.size
        val meanY = party.sumOf { it.second.toDouble() }.toFloat() / party.size
        val partyLeft = meanX - view.x < view.width / 2
        val partyTop = meanY - view.y < view.height / 2
        return when {
            partyTop && partyLeft -> PartyCorner.BottomRight
            partyTop -> PartyCorner.BottomLeft
            partyLeft -> PartyCorner.TopRight
            else -> PartyCorner.TopLeft
        }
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

    /** The bounds of the [lit] spots (bare ids) as drawn, in map units; null with none. */
    fun partyBounds(spots: List<SpotMapSpot>, lit: Set<String>): MapFrame? {
        val party = spots.filter { bareSpotId(it.id) in lit }
        if (party.isEmpty()) return null
        val frame = frame(party, null, emptyList()) ?: return null
        // `frame` pads for the room's edge; the party's own bounds don't need it.
        return MapFrame(frame.x + 0.4f, frame.y + 0.4f, frame.width - 0.8f, frame.height - 0.8f)
    }

    /** The distance from the party's spots to their nearest neighbour: one spot's pitch. */
    fun pitch(spots: List<SpotMapSpot>, lit: Set<String>): Float {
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
    fun closeUp(room: MapFrame, party: MapFrame?, pitch: Float, boxWidth: Float, boxHeight: Float): MapFrame {
        if (party == null || pitch <= 0f || boxWidth <= 0f || boxHeight <= 0f || room.width <= 0f || room.height <= 0f) return room
        val around = pitch * AROUND_PITCHES
        var width = max(party.width + around * 2, pitch * MIN_ACROSS_PITCHES)
        var height = max(party.height + around * 2, pitch * MIN_DOWN_PITCHES)
        val aspect = boxWidth / boxHeight
        if (width / height < aspect) width = height * aspect else height = width / aspect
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
}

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
val BOOKED_MAP_CARD_HEIGHT: Dp = 188.dp

/** How many faces the capsule shows before the rest are counted: the web's `MAX_FACES`. */
private const val MAX_FACES = 3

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
    /** Everyone holding a place, the viewer first: the capsule's faces. */
    people: List<SpotOccupant>,
    /** "Spot 5", "Spots 3 and 4", "5 spots"; null leaves the capsule to the faces. */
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
    val brand = LocalBrandTheme.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val lit = highlight.map(::bareSpotId).toSet()
    val drawnMarkings = markings.filter { it.isDrawn }
    val frame = SpotMapPartyLayout.frame(spots, stage, drawnMarkings) ?: return
    // The picker's own frame: an accent-traced wash and hairline, so the small map is the room
    // the buyer picked from, not a grey copy of it.
    val wash = lerp(lerp(brand.surfacePrimaryBackground, brand.surfacePrimaryText, 0.04f), brand.accent, 0.05f)
    val hairline = lerp(brand.surfacePrimaryText, brand.accent, 0.4f).copy(alpha = 0.1f)
    val shape = if (flush) androidx.compose.ui.graphics.RectangleShape else brand.radii.mdShape
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(wash)
            .then(if (flush) Modifier else Modifier.border(1.dp, hairline, shape))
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
        val turned = !fill && SpotMapPartyLayout.shouldTurn(frame, fullWidth - roomInset * 2, fullHeight - roomInset * 2)
        val roomView = if (turned) frame.turned() else frame
        val shownSpots = (if (turned) SpotMapPartyLayout.turn(spots) else spots).map { spot ->
            val party = bareSpotId(spot.id) in lit
            spot.copy(state = if (party) SpotMapSpot.State.Selected else SpotMapSpot.State.Unavailable)
        }
        // The close-up is cut from the room as drawn, edge to edge: the spots it cuts are cut by
        // the card, not by a margin inside it.
        val zoomed = if (closeUp) {
            SpotMapPartyLayout.closeUp(
                roomView,
                SpotMapPartyLayout.partyBounds(shownSpots, lit),
                SpotMapPartyLayout.pitch(shownSpots, lit),
                fullWidth,
                fullHeight,
            )
        } else {
            roomView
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
        Box(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            Canvas(Modifier.fillMaxSize()) {
                draw(shownSpots.map { it.withoutNumberUnder(partyOccupants) }, shownStage, shownMarkings, geometry, brand, measurer)
            }
            if (!placeholder) SpotOccupantFaces(shownSpots, partyOccupants, geometry)
        }
        val corner = SpotMapPartyLayout.capsuleCorner(
            shownSpots.filter { bareSpotId(it.id) in lit }.map { it.x to it.y },
            view,
        )
        if (!placeholder) PartyCapsule(people, places, Modifier.align(corner.alignment).padding(10.dp).clearAndSetSemantics {})
    }
}

/** The party over the map: up to three faces, "+N", and the places they hold, on a frosted capsule. */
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
            .padding(start = 4.dp, end = if (places != null) 10.dp else 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (faces.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp), verticalAlignment = Alignment.CenterVertically) {
                faces.forEachIndexed { index, person ->
                    Avatar(
                        imageUrl = person.imageUrl,
                        initials = initials(person.name),
                        thumbHash = person.thumbHash,
                        colorSeed = person.name,
                        diameter = 24.dp,
                        modifier = Modifier
                            .zIndex((faces.size - index).toFloat())
                            .border(1.5.dp, brand.surfacePrimaryBackground, CircleShape),
                    )
                }
                if (more > 0) {
                    Box(
                        Modifier
                            .size(24.dp)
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

/** The places wording from android-core's strings, for a composable caller. */
@Composable
fun rememberPartyPlacesWords(): PartyPlacesWords = PartyPlacesWords.from(LocalContext.current.resources)
