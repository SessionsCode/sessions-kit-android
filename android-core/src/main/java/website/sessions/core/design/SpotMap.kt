package website.sessions.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// region Drawings

/** Which colour of a spot's state a part takes: the body, or a step deeper for detail. */
enum class SpotIconTone { Body, Detail }

/** One step of a part's outline, in the drawing's own units. */
sealed interface SpotPathCommand {
    data class Move(val x: Float, val y: Float) : SpotPathCommand
    data class Line(val x: Float, val y: Float) : SpotPathCommand
    data class Quad(val x1: Float, val y1: Float, val x: Float, val y: Float) : SpotPathCommand
    data class Cubic(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : SpotPathCommand
    data object Close : SpotPathCommand
}

/** A filled primitive of a drawing, as the web's `SpotIconPart`. */
sealed interface SpotIconPart {
    val tone: SpotIconTone

    data class Rect(override val tone: SpotIconTone, val x: Float, val y: Float, val width: Float, val height: Float, val radius: Float) : SpotIconPart
    data class Circle(override val tone: SpotIconTone, val cx: Float, val cy: Float, val r: Float) : SpotIconPart
    data class Path(override val tone: SpotIconTone, val commands: List<SpotPathCommand>) : SpotIconPart
}

/**
 * What a seat, a reformer or a bike looks like from above: the web map's drawing
 * (`spotIcons.ts`), generated into `SpotIconDrawingsGenerated.kt` so the two can't
 * drift. Faces `+y` at rotation 0, centred on the origin in a `width` × `depth` box.
 */
data class SpotIconDrawing(
    val width: Float,
    val depth: Float,
    val labelX: Float,
    val labelY: Float,
    val parts: List<SpotIconPart>,
) {
    /** The scale that fits the drawing into the room its block gives a spot — the web's `spotIconScale`, unturned. */
    fun scale(cellWidth: Float, cellDepth: Float) = min(cellWidth * SPOT_ICON_FILL / width, cellDepth * SPOT_ICON_FILL / depth)
}

private fun SpotIconPart.path(): Path = Path().also { path ->
    when (this) {
        is SpotIconPart.Rect -> path.addRoundRect(RoundRect(Rect(x, y, x + width, y + height), CornerRadius(radius, radius)))
        is SpotIconPart.Circle -> path.addOval(Rect(cx - r, cy - r, cx + r, cy + r))
        is SpotIconPart.Path -> commands.forEach { command ->
            when (command) {
                is SpotPathCommand.Move -> path.moveTo(command.x, command.y)
                is SpotPathCommand.Line -> path.lineTo(command.x, command.y)
                is SpotPathCommand.Quad -> path.quadraticTo(command.x1, command.y1, command.x, command.y)
                is SpotPathCommand.Cubic -> path.cubicTo(command.x1, command.y1, command.x2, command.y2, command.x, command.y)
                SpotPathCommand.Close -> path.close()
            }
        }
    }
}

// endregion

// region Spots

/** A spot as the map draws it, in the map's own units. */
data class SpotMapSpot(
    val id: String,
    /** The whole label ("A4"), for TalkBack and readouts. */
    val label: String,
    /** What the drawing carries: the spot's number in its row ("4"). */
    val number: String,
    val x: Float,
    val y: Float,
    /** Degrees, as the web map turns a spot with its row. */
    val rotation: Float,
    /** A `SpotIcon` name ("seat", "bike", …); null draws a plain disc. */
    val icon: String?,
    /** The room its block gives each spot: spot spacing across, row spacing deep. */
    val cellWidth: Float,
    val cellDepth: Float,
    /** A wheelchair space: a square-ish space with the wheelchair drawn inside it, in place of a number. */
    val wheelchair: Boolean,
    val state: State,
    /** A step-free seat (not itself a wheelchair space): its number, with the solid access badge on its corner. */
    val accessible: Boolean = false,
    /** A companion seat beside a wheelchair space: its number, with the outlined person badge on its corner. */
    val companion: Boolean = false,
    /** Its row's name ("E"): a close-up names the party's lettered rows at their ends. Empty when unknown. */
    val rowLabel: String = "",
    /** Its section, by bare id: rows are runs within one section. Empty when unknown. */
    val sectionId: String = "",
) {
    enum class State {
        /** Free to pick. */
        Available,

        /** The pick being made now. */
        Selected,

        /** Already this party's: context in a picker, not the choice. */
        Owned,

        /** Sold or held by someone else. */
        Unavailable,

        /** Never on sale (a house seat, a kill): barely there, so it doesn't read as one somebody else took. */
        Withheld,
    }
}

/**
 * How close two neighbours in a row may be drawn, as a share of their cells' width: a drawing fills
 * [SPOT_ICON_FILL] of its cell, so this leaves a hairline between them.
 */
const val ROW_SEPARATION_SHARE = 0.92

/** One spot as [separatedPositions] reads it: its centre, its row's facing in degrees, and its block's cell (width 0: a spot whose block isn't known, never moved). */
data class RowSpacingPoint(val x: Double, val y: Double, val rotation: Double, val width: Double, val depth: Double)

/**
 * Spots crowded together in a row, drawn just far enough apart to clear each other, every one at its
 * own size: the web's `separateCrowdedSpots`. A hand-moved seat, or a wheelchair space and its
 * companion laid down as blocks of their own half a pitch off the row, covered half its neighbour.
 * Each row whose neighbours are closer than [ROW_SEPARATION_SHARE] of a cell is spread along itself to
 * that gap, by the least movement in all: the crowded spots part, a neighbour makes room where it
 * must, and the seats on the row's grid stay where they are. A row with room everywhere is untouched.
 * A row is a chain of spots each less than a pitch and a half from the next and less than half a row
 * deep off its axis, so the rows in front and behind are never pulled in. Returns where each is drawn.
 */
fun separatedPositions(points: List<RowSpacingPoint>): List<Pair<Double, Double>> {
    val placed = points.map { it.x to it.y }.toMutableList()
    if (points.size < 2) return placed
    fun axis(point: RowSpacingPoint): Pair<Double, Double> {
        val turn = Math.toRadians(point.rotation)
        return cos(turn) to sin(turn)
    }
    // Chain each spot to its row-mates, swept along x.
    val reach = (points.maxOf { it.width }) * 1.5
    val parent = IntArray(points.size) { it }
    fun root(start: Int): Int {
        var index = start
        while (parent[index] != index) {
            parent[index] = parent[parent[index]]
            index = parent[index]
        }
        return index
    }
    val order = points.indices.sortedBy { points[it].x }
    for (at in order.indices) {
        val spot = points[order[at]]
        if (spot.width <= 0.0) continue
        val (ax, ay) = axis(spot)
        for (next in at + 1 until order.size) {
            val other = points[order[next]]
            val dx = other.x - spot.x
            if (dx >= reach) break
            if (other.width <= 0.0) continue
            val dy = other.y - spot.y
            if (abs(dy * ax - dx * ay) >= spot.depth / 2) continue
            if (hypot(dx, dy) >= 1.5 * max(spot.width, other.width)) continue
            parent[root(order[next])] = root(order[at])
        }
    }
    val rows = order.groupBy { root(it) }.values
    for (unsorted in rows) {
        if (unsorted.size < 2) continue
        val (ax, ay) = axis(points[unsorted.first()])
        val row = unsorted.sortedWith(compareBy({ points[it].x * ax + points[it].y * ay }, { it }))
        // Each spot's distance along the row, and the least it may be.
        val at = DoubleArray(row.size)
        val least = DoubleArray(row.size)
        var crowded = false
        for (index in 1 until row.size) {
            val a = points[row[index - 1]]
            val b = points[row[index]]
            val gap = hypot(b.x - a.x, b.y - a.y)
            val room = ROW_SEPARATION_SHARE * (a.width + b.width) / 2
            if (gap < room - 1e-9) crowded = true
            at[index] = at[index - 1] + gap
            least[index] = least[index - 1] + room
        }
        if (!crowded) continue
        val moved = leastMovement(DoubleArray(row.size) { at[it] - least[it] })
        for (index in row.indices) {
            val shift = moved[index] + least[index] - at[index]
            if (abs(shift) < 1e-6) continue
            // Along the row where it stands: toward the next spot from the last.
            val from = points[row[max(0, index - 1)]]
            val to = points[row[min(row.size - 1, index + 1)]]
            val length = hypot(to.x - from.x, to.y - from.y)
            val (dx, dy) = if (length > 1e-9) (to.x - from.x) / length to (to.y - from.y) / length else ax to ay
            val spot = points[row[index]]
            placed[row[index]] = (spot.x + dx * shift) to (spot.y + dy * shift)
        }
    }
    return placed
}

/**
 * The nondecreasing run nearest [values] in total distance: pool-adjacent-violators, each pool at its
 * median (the middle of the two middle values for an even pool, so a row and its mirror image part alike).
 */
internal fun leastMovement(values: DoubleArray): DoubleArray {
    fun median(pool: List<Double>): Double {
        val sorted = pool.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
    }
    val pools = ArrayList<Pair<List<Double>, Double>>()
    for (value in values) {
        pools += listOf(value) to value
        while (pools.size > 1 && pools[pools.size - 2].second > pools[pools.size - 1].second) {
            val last = pools.removeAt(pools.size - 1)
            val before = pools.removeAt(pools.size - 1)
            val merged = before.first + last.first
            pools += merged to median(merged)
        }
    }
    return pools.flatMap { (pool, at) -> pool.map { at } }.toDoubleArray()
}

/** The spots with any crowded into one another drawn apart ([separatedPositions]); spots with room are returned as they were. */
fun separateCrowdedSpots(spots: List<SpotMapSpot>): List<SpotMapSpot> {
    val placed = separatedPositions(
        spots.map { RowSpacingPoint(it.x.toDouble(), it.y.toDouble(), it.rotation.toDouble(), it.cellWidth.toDouble(), it.cellDepth.toDouble()) },
    )
    return spots.mapIndexed { index, spot ->
        val (x, y) = placed[index]
        if (x == spot.x.toDouble() && y == spot.y.toDouble()) spot else spot.copy(x = x.toFloat(), y = y.toFloat())
    }
}

/** The stage or screen the spots face, in map units. */
data class SpotMapStageShape(
    val x: Float,
    val y: Float,
    val width: Float,
    val depth: Float,
    val label: String,
    /** Its mark (`SpotMapStageIcon`: "instructor", "screen", …), or null. */
    val icon: String? = null,
    /**
     * `text`, `icon`, `both` or `none`: the name, the mark, the mark over the name, or just the
     * bare edge (a mirror wall), unlabelled and unkeyed.
     */
    val labelDisplay: String = "text",
    /** Degrees it is turned about its centre. */
    val rotation: Float = 0f,
) {
    /** The mark drawn in place of the name, when the stage shows one. */
    val mark: SpotIconDrawing? get() = stageMark(icon, labelDisplay)

    /** Drawn as a bare edge: no name, no mark, no legend entry. */
    val isEdge: Boolean get() = labelDisplay == "none"
}

/** A stage's mark when its display shows one: the rule the web's `StageShape` and legend run. */
fun stageMark(icon: String?, labelDisplay: String?): SpotIconDrawing? =
    if (icon == null || (labelDisplay ?: "text") !in setOf("icon", "both")) null else STAGE_ICON_DRAWINGS[icon]

/**
 * The condensed stage (`labelDisplay: none`): a bar the map's ink at 28%, round-ended, drawn
 * no thinner than a hairline. The web's `.StageEdge`.
 */
fun DrawScope.drawStageEdge(center: Offset, width: Float, depth: Float, rotation: Float, brand: BrandTheme) {
    val w = max(width, 2.dp.toPx())
    val h = max(depth, 2.dp.toPx())
    rotate(degrees = rotation, pivot = center) {
        drawRoundRect(
            color = spotMapInk(brand).copy(alpha = 0.28f),
            topLeft = Offset(center.x - w / 2, center.y - h / 2),
            size = androidx.compose.ui.geometry.Size(w, h),
            cornerRadius = CornerRadius(min(w, h) / 2),
        )
    }
}

// region Room markings

/**
 * The map's own ink, `--_qui-spot-ink` on the web: the text with a quarter of the accent, so
 * the room's lines sit in its colour family rather than a cold grey.
 */
fun spotMapInk(brand: BrandTheme): Color = mix(brand.surfacePrimaryText, brand.accent, 0.25f)

/**
 * A `SpotMapElement` the picker draws, in map units: the street outside (`label`), a `wall` or
 * an `entrance`. Centred on [x]/[y], [width] along its own axis, turned [rotation] degrees. The
 * web's `MapElements`, with its numbers.
 */
data class SpotMapMarking(
    val kind: String,
    val label: String?,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val rotation: Float = 0f,
    /**
     * Drawn on a map turned on its side ([SpotMapTurn]): its words stand upright on screen and,
     * on end, read bottom to top, down the left where the turned map's front is.
     */
    val onTurnedMap: Boolean = false,
) {
    /** Whether the picker draws it at all: the other kinds are left as empty room. */
    val isDrawn: Boolean
        get() = when (kind) {
            "label" -> !label.isNullOrBlank()
            "wall", "entrance" -> true
            else -> false
        }

    private val turned: Pair<Float, Float>
        get() {
            val radians = Math.toRadians(rotation.toDouble())
            return abs(cos(radians)).toFloat() to abs(sin(radians)).toFloat()
        }

    /** Its box along the page's axes, after the rotation. */
    val extentX: Float get() = width * turned.first + height * turned.second
    val extentY: Float get() = width * turned.second + height * turned.first

    companion object {
        /**
         * What a screen reader hears for the room's drawn names: the streets outside, then an
         * edge stage's name, as the web map reads them.
         */
        fun spokenNames(markings: List<SpotMapMarking>, stage: String?): String =
            (markings.mapNotNull { if (it.kind == "label") it.label?.trim() else null } + listOfNotNull(stage))
                .filter { it.isNotEmpty() }
                .joinToString(", ")

        /** The largest a label is set, in map units: under the seat numbers, as on the web. */
        const val LABEL_MAX_FONT_SIZE = 0.26f

        /** `rotation` turned into (-90, 90], so text drawn at it reads upright. */
        fun uprightRotation(rotation: Float): Float {
            var turned = ((rotation % 360f) + 360f) % 360f
            if (turned > 180f) turned -= 360f
            if (turned > 90f) turned -= 180f
            if (turned <= -90f) turned += 180f
            return turned
        }
    }
}

/**
 * Draws a [SpotMapMarking] centred on [center] (in pixels), [mapScale] pixels to the map unit:
 * a label as small capitals between two hairlines, a wall as a hairline bar, an entrance as a
 * dashed threshold. Quiet on purpose — it orients, it never competes with the spots.
 */
fun DrawScope.drawSpotMapMarking(marking: SpotMapMarking, center: Offset, mapScale: Float, brand: BrandTheme, measurer: TextMeasurer) {
    val ink = spotMapInk(brand)
    val half = marking.width * mapScale / 2
    when (marking.kind) {
        "wall" -> rotate(degrees = marking.rotation, pivot = center) {
            val h = max(marking.height * mapScale, 1.dp.toPx())
            drawRect(
                ink.copy(alpha = 0.22f),
                topLeft = Offset(center.x - half, center.y - h / 2),
                size = androidx.compose.ui.geometry.Size(half * 2, h),
            )
        }
        "entrance" -> rotate(degrees = marking.rotation, pivot = center) {
            drawLine(
                ink.copy(alpha = 0.4f),
                Offset(center.x - half, center.y),
                Offset(center.x + half, center.y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
            )
        }
        "label" -> {
            val text = marking.label?.trim().orEmpty()
            if (text.isEmpty()) return
            // The web's size in map units, held to what a caption reads at on a phone.
            val byMap = min(SpotMapMarking.LABEL_MAX_FONT_SIZE, marking.height * 0.7f) * mapScale
            var fontPx = byMap.coerceIn(9.sp.toPx(), 12.sp.toPx())
            fun style(px: Float) = TextStyle(
                fontSize = px.toSp(),
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.14.em,
                color = ink.copy(alpha = 0.62f),
            )
            var measured = measurer.measure(text.uppercase(), style(fontPx), maxLines = 1)
            if (measured.size.width > half * 2 * 0.9f && measured.size.width > 0) {
                fontPx = max(8.sp.toPx(), fontPx * half * 2 * 0.9f / measured.size.width)
                measured = measurer.measure(text.uppercase(), style(fontPx), maxLines = 1, softWrap = false)
                // Still too long at the smallest size: cut it back, as the web does.
                var keep = text.length
                while (measured.size.width > half * 2 * 0.9f && keep > 1) {
                    keep -= 1
                    measured = measurer.measure(text.take(keep).trimEnd().uppercase() + "…", style(fontPx), maxLines = 1, softWrap = false)
                }
            }
            val upright = if (marking.onTurnedMap) SpotMapTurn.uprightOnScreen(marking.rotation) else SpotMapMarking.uprightRotation(marking.rotation)
            rotate(degrees = upright, pivot = center) {
                val ruleStart = min(half, measured.size.width / 2f + fontPx * 0.6f)
                if (half - ruleStart >= fontPx) {
                    val rule = ink.copy(alpha = 0.28f)
                    val stroke = 1.dp.toPx()
                    drawLine(rule, Offset(center.x - half, center.y), Offset(center.x - ruleStart, center.y), strokeWidth = stroke)
                    drawLine(rule, Offset(center.x + ruleStart, center.y), Offset(center.x + half, center.y), strokeWidth = stroke)
                }
                drawText(measured, topLeft = Offset(center.x - measured.size.width / 2f, center.y - measured.size.height / 2f))
            }
        }
    }
}

// endregion

/**
 * A stage mark's two inks: the stage label's (the map ink at 62%) for its body and a step
 * lighter for detail, as the web's `.StageIconBody` and `.StageIconDetail`.
 */
fun stageInk(brand: BrandTheme): Pair<Color, Color> {
    val ink = mix(brand.surfacePrimaryText, brand.accent, 0.25f)
    return ink.copy(alpha = 0.62f) to ink.copy(alpha = 0.3f)
}

/** Draws [drawing] upright, [size] px across its longer side, centred on [center]. */
fun DrawScope.drawStageIcon(drawing: SpotIconDrawing, center: Offset, size: Float, body: Color, detail: Color) {
    val scale = size / max(drawing.width, drawing.depth)
    translate(center.x, center.y) {
        scale(scale, scale, pivot = Offset.Zero) {
            drawing.parts.forEach { part -> drawPath(part.path(), if (part.tone == SpotIconTone.Body) body else detail) }
        }
    }
}

/**
 * The largest a stage's mark is drawn, in map units: one spot pitch, a little under the spots
 * themselves — the web's `STAGE_ICON_MAX_SIZE`. Scaled to the stage, a studio's instructor
 * towered over every bike in the room; the mark is a key, not a picture of the stage.
 */
const val STAGE_ICON_MAX_SIZE = 0.8f

/**
 * How big to draw a stage's mark, in map units: as much of the stage's shorter side as leaves
 * a margin, but never bigger than a spot. The web's `stageIconSize`.
 */
fun stageIconSize(width: Float, depth: Float): Float =
    max(0f, min(min(width, depth) * 0.72f, STAGE_ICON_MAX_SIZE))

/**
 * A stage's mark centred in the stage's [rect] (px), with its name under it for `both` when
 * the name fits whole — never cut short, since the legend carries it. The web's `StageShape`.
 * [mapScale] is px per map unit, so the mark is capped at [STAGE_ICON_MAX_SIZE] — a spot's size.
 */
fun DrawScope.drawStageMark(mark: SpotIconDrawing, label: String, labelDisplay: String, rect: Rect, mapScale: Float, brand: BrandTheme, measurer: TextMeasurer) {
    val (body, detail) = stageInk(brand)
    val side = min(rect.width, rect.height)
    val caption = if (labelDisplay == "both") {
        val fontSize = max(side * 0.16f, 9.sp.toPx()).toSp()
        measurer.measure(label.uppercase(), TextStyle(fontSize = fontSize, fontWeight = FontWeight.Bold, color = body))
            .takeIf { it.size.width <= rect.width * 0.86f && side * 0.45f + it.size.height * 1.2f <= side * 0.95f }
    } else {
        null
    }
    val size = min(side * 0.72f, STAGE_ICON_MAX_SIZE * mapScale) * (if (caption != null) 0.62f else 1f)
    val centerY = if (caption != null) rect.center.y - caption.size.height * 0.6f else rect.center.y
    drawStageIcon(mark, Offset(rect.center.x, centerY), size, body, detail)
    if (caption != null) {
        drawText(caption, topLeft = Offset(rect.center.x - caption.size.width / 2f, centerY + size / 2 + caption.size.height * 0.1f))
    }
}

/** A stage's mark as a legend swatch, keyed beside its name — the web legend's stage entry. */
@Composable
fun StageIconSwatch(drawing: SpotIconDrawing, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Canvas(modifier) {
        val (body, detail) = stageInk(brand)
        drawStageIcon(drawing, center, min(size.width, size.height), body, detail)
    }
}

// endregion

/**
 * A spot map to pick from, drawn the way the web's `SpotMapView` draws it: each spot is
 * its block's drawing (a seat, a bike, a mat), coloured part by part from its state with
 * the web's own mixes, its number on top. Fits its width, and scrolls sideways when the
 * spots would get too small to tap.
 */
@Composable
fun SpotMapCanvas(
    spots: List<SpotMapSpot>,
    stage: SpotMapStageShape?,
    contentDescription: String,
    spotDescription: (SpotMapSpot) -> String,
    onTap: (SpotMapSpot) -> Unit,
    modifier: Modifier = Modifier,
    minimumSpot: Dp = 26.dp,
    /** The room around the spots: the street outside, walls, the way in. */
    markings: List<SpotMapMarking> = emptyList(),
    /**
     * Who is on which spot, by bare spot id: their face is drawn on the spot in place of its
     * number, as the web map's `SpotOccupants`. The map's semantics still name every spot.
     */
    occupants: Map<String, SpotOccupant> = emptyMap(),
    /**
     * Fit the whole room into this height as well as the width (drawn centred, never scrolled),
     * for a card of a fixed size. Null fits the width and scrolls sideways past [minimumSpot].
     */
    fitHeight: Dp? = null,
    /**
     * The padding of the card or row the map sits in, which a zoomed map runs out over to its
     * edges ([SpotMapZoomScroll]).
     */
    bleed: Dp = 0.dp,
) {
    // Seats crowded closer than a seat's width drawn clear of each other, each at its own size.
    @Suppress("NAME_SHADOWING")
    val spots = remember(spots) { separateCrowdedSpots(spots) }
    val drawnMarkings = markings.filter { it.isDrawn }
    val brand = LocalBrandTheme.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // How far two fingers have drawn the map in: 1 is fitted. A map fitted to a fixed card never zooms.
    var zoom by remember { mutableFloatStateOf(1f) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val available = with(density) { maxWidth.toPx() }
            val minimum = with(density) { minimumSpot.toPx() }
            val fitPx = fitHeight?.let { with(density) { it.toPx() } }
            val geometry = spotMapGeometry(spots, stage, drawnMarkings, available, minimum, fitPx, if (fitHeight == null) zoom else 1f)
            val drawn = if (occupants.isEmpty()) spots else spots.map { it.withoutNumberUnder(occupants) }
            val scroller: @Composable (@Composable () -> Unit) -> Unit = { map ->
                if (fitHeight != null) {
                    androidx.compose.foundation.layout.Box(Modifier.horizontalScroll(rememberScrollState())) { map() }
                } else {
                    SpotMapZoomScroll(
                        fittedHeight = with(density) { spotMapGeometry(spots, stage, drawnMarkings, available, minimum).height.toDp() },
                        zoom = zoom,
                        onZoomChange = { zoom = it },
                        bleed = bleed,
                    ) { map() }
                }
            }
            scroller {
                Canvas(
                    Modifier
                        .width(with(density) { geometry.width.toDp() })
                        .height(with(density) { geometry.height.toDp() })
                        .semantics {
                            // The street outside and an edge stage are drawn, not laid out, so they
                            // are read with the map.
                            val names = SpotMapMarking.spokenNames(drawnMarkings, stage?.takeIf { it.isEdge }?.label)
                            this.contentDescription = if (names.isEmpty()) contentDescription else "$contentDescription, $names"
                        }
                        .pointerInput(spots, geometry) {
                            detectTapGestures { offset -> spotAt(spots, geometry, offset)?.let(onTap) }
                        },
                ) {
                    draw(drawn, stage, drawnMarkings, geometry, brand, measurer)
                }
                SpotOccupantFaces(spots, occupants, geometry)
                // One node per pickable spot over its drawing, inside the scroller so it moves and
                // zooms with the map, so TalkBack can reach and pick it where it is drawn.
                SpotMapTargetLayer {
                    pickableSpots(spots).forEach { spot ->
                        val box = spotTargetBox(spot, geometry)
                        androidx.compose.foundation.layout.Box(
                            Modifier
                                .offset { androidx.compose.ui.unit.IntOffset(box.left, box.top) }
                                .size(with(density) { box.width.toDp() }, with(density) { box.height.toDp() })
                                .semantics {
                                    this.contentDescription = spotDescription(spot)
                                    role = Role.Button
                                    selected = spot.state == SpotMapSpot.State.Selected
                                    onClick { onTap(spot); true }
                                },
                        )
                    }
                }
            }
        }
        // A stage drawn as a mark is keyed with its name, as on the web — not inside a card
        // of a fixed size, which the map already fills.
        if (fitHeight == null) stage?.let { SpotMapStageLegend(it) }
    }
}

/** The legend entry for a stage drawn as a mark: the mark beside the stage's name. Nothing otherwise. */
@Composable
fun SpotMapStageLegend(stage: SpotMapStageShape, modifier: Modifier = Modifier) {
    val mark = stage.mark ?: return
    val brand = LocalBrandTheme.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StageIconSwatch(mark, Modifier.size(14.dp))
        Text(stage.label, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
    }
}

internal data class MapGeometry(
    val minX: Float,
    val minY: Float,
    val scale: Float,
    val width: Float,
    val height: Float,
    val inset: Offset = Offset.Zero,
    /** How far two fingers have drawn the map in: 1 is fitted. */
    val zoom: Float = 1f,
) {
    fun point(x: Float, y: Float) = Offset((x - minX) * scale + inset.x, (y - minY) * scale + inset.y)
}

internal fun spotMapGeometry(spots: List<SpotMapSpot>, stage: SpotMapStageShape?, markings: List<SpotMapMarking>, available: Float, minimumSpot: Float, fitHeight: Float? = null, zoom: Float = 1f): MapGeometry {
    val padding = 0.6f
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    spots.forEach {
        minX = min(minX, it.x - it.cellWidth * padding)
        maxX = max(maxX, it.x + it.cellWidth * padding)
        minY = min(minY, it.y - it.cellDepth * padding)
        maxY = max(maxY, it.y + it.cellDepth * padding)
    }
    stage?.let {
        minX = min(minX, it.x - it.width / 2)
        maxX = max(maxX, it.x + it.width / 2)
        minY = min(minY, it.y - it.depth / 2)
        maxY = max(maxY, it.y + it.depth / 2)
    }
    markings.forEach {
        minX = min(minX, it.x - it.extentX / 2)
        maxX = max(maxX, it.x + it.extentX / 2)
        minY = min(minY, it.y - it.extentY / 2)
        maxY = max(maxY, it.y + it.extentY / 2)
    }
    if (!minX.isFinite()) return MapGeometry(0f, 0f, 1f, available, 0f)
    val extentX = max(maxX - minX, 1f)
    val extentY = max(maxY - minY, 1f)
    if (fitHeight != null && fitHeight > 0f) {
        // Meet: the whole room in the box, centred both ways.
        val scale = min(available / extentX, fitHeight / extentY)
        return MapGeometry(minX, minY, scale, available, fitHeight, Offset((available - extentX * scale) / 2, (fitHeight - extentY * scale) / 2))
    }
    val cell = spots.minOfOrNull { min(it.cellWidth, it.cellDepth) } ?: 1f
    val scale = max(available / extentX, minimumSpot / max(cell, 0.001f)) * zoom
    return MapGeometry(minX, minY, scale, max(available, extentX * scale), extentY * scale, zoom = zoom)
}

private fun pickableSpots(spots: List<SpotMapSpot>) =
    spots.filter { it.state == SpotMapSpot.State.Available || it.state == SpotMapSpot.State.Selected }

/** The spot a tap at [offset] on the map picks: the one whose TalkBack node it is on, else the nearest pickable one in reach. */
internal fun spotAt(spots: List<SpotMapSpot>, geometry: MapGeometry, offset: Offset): SpotMapSpot? =
    SpotMapTargets.pick(
        pickableSpots(spots),
        offset,
        center = { geometry.point(it.x, it.y) },
        half = { spotTargetHalf(it, geometry) },
        reach = { max(min(it.cellWidth, it.cellDepth) * geometry.scale * 0.6f, 42f) },
    )

/** Half the side of a spot's TalkBack node: its cell's short side as drawn, so neighbours' nodes never overlap. */
private fun spotTargetHalf(spot: SpotMapSpot, geometry: MapGeometry) =
    min(spot.cellWidth, spot.cellDepth) * geometry.scale * SPOT_ICON_FILL / 2

/** The box a spot's TalkBack node covers on the drawn map, centred where the spot is drawn. */
internal fun spotTargetBox(spot: SpotMapSpot, geometry: MapGeometry) =
    SpotMapTargets.box(geometry.point(spot.x, spot.y), spotTargetHalf(spot, geometry))

/** `a` mixed with `b` at [amount] of `b`, as CSS `color-mix` with `b` at that share. */
private fun mix(a: Color, b: Color, amount: Float) = lerp(a, b, amount)

/**
 * The web's state mixes (`SpotMapView.module.css`): a free spot rests in the map's neutral
 * ink a quarter strength over the surface, a step deeper for detail — never a tint of the
 * accent, which on a red brand made the whole room read as picked; the pick is the full
 * accent, the only strong colour on the map; the party's own seats a deeper accent; a taken
 * spot the ink fainter still (below the free seats' grey, so the two can't be confused).
 */
fun spotMapColors(state: SpotMapSpot.State, brand: BrandTheme): Triple<Color, Color, Color> {
    val surface = brand.surfacePrimaryBackground
    val accent = brand.accent
    val text = brand.surfacePrimaryText
    // The web's `--_qui-spot-ink`: the text with a quarter of the accent, so taken seats sit
    // in the room's colour family, not a cold grey.
    val ink = mix(text, accent, 0.25f)
    return when (state) {
        SpotMapSpot.State.Available -> Triple(mix(surface, ink, 0.24f), mix(surface, ink, 0.44f), mix(ink, text, 0.74f))
        SpotMapSpot.State.Selected -> Triple(accent, mix(accent, Color.Black, 0.28f), brand.accentOn)
        SpotMapSpot.State.Owned -> Triple(mix(text, accent, 0.58f), mix(text, accent, 0.42f), surface)
        SpotMapSpot.State.Unavailable -> Triple(mix(surface, ink, 0.09f), mix(surface, ink, 0.15f), ink.copy(alpha = 0.36f))
        SpotMapSpot.State.Withheld -> Triple(mix(surface, ink, 0.05f), mix(surface, ink, 0.09f), ink.copy(alpha = 0.32f))
    }
}

internal fun DrawScope.draw(
    spots: List<SpotMapSpot>,
    stage: SpotMapStageShape?,
    markings: List<SpotMapMarking>,
    geometry: MapGeometry,
    brand: BrandTheme,
    measurer: TextMeasurer,
) {
    markings.forEach { drawSpotMapMarking(it, geometry.point(it.x, it.y), geometry.scale, brand, measurer) }
    stage?.takeIf { it.isEdge }?.let {
        drawStageEdge(geometry.point(it.x, it.y), it.width * geometry.scale, it.depth * geometry.scale, it.rotation, brand)
    }
    stage?.takeUnless { it.isEdge }?.let {
        val center = geometry.point(it.x, it.y)
        val w = it.width * geometry.scale
        val h = max(it.depth * geometry.scale, 16.dp.toPx())
        drawRoundRect(
            color = brand.surfacePrimaryText.copy(alpha = 0.1f),
            topLeft = Offset(center.x - w / 2, center.y - h / 2),
            size = androidx.compose.ui.geometry.Size(w, h),
            cornerRadius = CornerRadius(6.dp.toPx()),
        )
        val mark = it.mark
        if (mark != null) {
            drawStageMark(mark, it.label, it.labelDisplay, Rect(center.x - w / 2, center.y - h / 2, center.x + w / 2, center.y + h / 2), geometry.scale, brand, measurer)
        } else {
            val label = measurer.measure(it.label.uppercase(), TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = brand.surfacePrimaryTextSubdued))
            // Along the stage's longer side: an instructor's strip down the side of a studio
            // is deeper than it is wide, and a label laid across it ran past both edges.
            rotate(degrees = if (h > w * 1.5f) -90f else 0f, pivot = center) {
                drawText(label, topLeft = Offset(center.x - label.size.width / 2f, center.y - label.size.height / 2f))
            }
        }
    }
    spots.forEach { spot -> drawMapSpot(spot, geometry.point(spot.x, spot.y), geometry.scale, brand, measurer, geometry.zoom) }
}

/** Who is on a spot: their photo (and its ThumbHash), or their initials. The web's `SpotOccupant`. */
data class SpotOccupant(
    val key: String,
    val name: String,
    val imageUrl: String? = null,
    val thumbHash: String? = null,
)

/** A spot id as the map and a booking's tickets compare them: the bare id of a `gid://` one. */
fun bareSpotId(id: String): String = if (id.startsWith("gid://")) id.substringAfterLast('/') else id

/** The spot with nothing drawn where a face goes, when somebody is on it. */
internal fun SpotMapSpot.withoutNumberUnder(occupants: Map<String, SpotOccupant>): SpotMapSpot =
    if (occupants.containsKey(bareSpotId(id))) copy(number = "", accessible = false, companion = false) else this

/**
 * Where a spot's number sits, in pixels: its drawing's label point (a bike's saddle, a seat's
 * cushion) turned with its row, about the spot's [center] — the point [drawMapSpot] writes the
 * number at, and where a face takes its place.
 */
fun spotLabelCenter(spot: SpotMapSpot, center: Offset, mapScale: Float): Offset {
    val drawing = spot.icon?.let { SPOT_ICON_DRAWINGS[it] }?.takeIf { !spot.wheelchair } ?: return center
    val scale = drawing.scale(spot.cellWidth, spot.cellDepth) * mapScale
    val radians = Math.toRadians(spot.rotation.toDouble())
    val x = drawing.labelX * scale
    val y = drawing.labelY * scale
    return Offset(
        center.x + (x * cos(radians) - y * sin(radians)).toFloat(),
        center.y + (x * sin(radians) + y * cos(radians)).toFloat(),
    )
}

/**
 * Where an occupant's face sits on [spot] around [center], and how wide, in pixels: the web's
 * `occupantPlacement`. On a long drawing whose number sits off its middle (a reformer, a bench) the
 * face takes the far end, sized to the short side, and the number keeps its place; on a seat or a
 * dot the face takes the number's place, as large as fits. iPhone's `occupantPlacement`.
 */
internal fun spotOccupantPlacement(spot: SpotMapSpot, center: Offset, mapScale: Float): Pair<Offset, Float> {
    val drawing = spot.icon?.let { SPOT_ICON_DRAWINGS[it] }?.takeIf { !spot.wheelchair }
        ?: return center to min(spot.cellWidth, spot.cellDepth) * SPOT_ICON_FILL * mapScale * 0.98f
    val scale = drawing.scale(spot.cellWidth, spot.cellDepth) * mapScale
    val width = drawing.width * scale
    val depth = drawing.depth * scale
    val radians = Math.toRadians(spot.rotation.toDouble())
    val cos = kotlin.math.cos(radians).toFloat()
    val sin = kotlin.math.sin(radians).toFloat()
    fun turned(x: Float, y: Float) = Offset(x * cos - y * sin, x * sin + y * cos)
    val lx = drawing.labelX * scale
    val ly = drawing.labelY * scale
    val long = max(width, depth)
    val short = min(width, depth)
    return if (long >= short * 1.8f && kotlin.math.hypot(lx, ly) >= short * 0.45f) {
        center + turned(-lx, -ly) to short * 1.1f
    } else {
        center + turned(lx, ly) to short * 0.98f
    }
}

/** The occupants' faces over a drawn map, each clear of its spot's number where the spot is long enough. Decorative: the map's semantics name the spots. */
@Composable
internal fun SpotOccupantFaces(spots: List<SpotMapSpot>, occupants: Map<String, SpotOccupant>, geometry: MapGeometry) {
    if (occupants.isEmpty()) return
    val density = LocalDensity.current
    val brand = LocalBrandTheme.current
    spots.forEach { spot ->
        val occupant = occupants[bareSpotId(spot.id)] ?: return@forEach
        val (at, size) = spotOccupantPlacement(spot, geometry.point(spot.x, spot.y), geometry.scale)
        val diameterPx = with(density) { size.coerceIn(14.dp.toPx(), 48.dp.toPx()) }
        val diameter = with(density) { diameterPx.toDp() }
        Avatar(
            imageUrl = occupant.imageUrl,
            initials = initials(occupant.name),
            thumbHash = occupant.thumbHash,
            colorSeed = occupant.name,
            diameter = diameter,
            modifier = Modifier
                .offset { androidx.compose.ui.unit.IntOffset((at.x - diameterPx / 2).toInt(), (at.y - diameterPx / 2).toInt()) }
                .border(1.5.dp, brand.accentOn, CircleShape)
                .clearAndSetSemantics {},
        )
    }
}

/**
 * One spot as every native map draws it — the staff sheet's [SpotMapCanvas] and the buyer
 * apps' seat picker alike — so a seat looks the same wherever a person picks it, and the
 * same as on the web: its block's drawing turned with its row (a disc when the block has
 * none), coloured from its state, its number upright on top when there is room to read it.
 */
fun DrawScope.drawMapSpot(spot: SpotMapSpot, center: Offset, mapScale: Float, brand: BrandTheme, measurer: TextMeasurer, zoom: Float = 1f) {
    val (body, detail, ink) = spotMapColors(spot.state, brand)
    // A seat already yours, while picking more, is striped as the web picker stripes it:
    // never mistaken for the seat being picked.
    val stripe = if (spot.state == SpotMapSpot.State.Owned) mix(brand.surfacePrimaryBackground, body, 0.8f) else null
    val stripePitch = spot.cellWidth * OWNED_STRIPE_SHARE * mapScale
    val drawing = spot.icon?.let { SPOT_ICON_DRAWINGS[it] }
    var labelOffset = Offset.Zero
    var room = 0f
    translate(center.x, center.y) {
        rotate(spot.rotation, pivot = Offset.Zero) {
            if (drawing != null && !spot.wheelchair) {
                val scale = drawing.scale(spot.cellWidth, spot.cellDepth) * mapScale
                scale(scale, scale, pivot = Offset.Zero) {
                    drawing.parts.forEach { part ->
                        val path = part.path()
                        drawPath(path, if (part.tone == SpotIconTone.Body) body else detail)
                        if (stripe != null && part.tone == SpotIconTone.Body) drawStripes(path, stripePitch / scale, stripe)
                    }
                }
                labelOffset = Offset(drawing.labelX * scale, drawing.labelY * scale)
                // A narrow drawing like a bike still has its whole cell for the number.
                room = max(drawing.width * scale, min(spot.cellWidth, spot.cellDepth) * SPOT_ICON_FILL * mapScale)
            } else {
                val radius = min(spot.cellWidth, spot.cellDepth) * SPOT_ICON_FILL / 2 * mapScale
                // A wheelchair space is a space, not a seat: square-ish corners at every zoom, as the
                // web draws it, with the wheelchair inside. A plain seat stays a bare drawCircle: no
                // Path allocated per seat per frame.
                if (spot.wheelchair) {
                    val corner = radius * 2 * WHEELCHAIR_CORNER_SHARE
                    val outline = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, radius), CornerRadius(corner, corner))) }
                    drawPath(outline, body)
                    if (stripe != null) drawStripes(outline, stripePitch, stripe)
                } else {
                    drawCircle(body, radius, Offset.Zero)
                    if (stripe != null) drawStripes(Path().apply { addOval(Rect(Offset.Zero, radius)) }, stripePitch, stripe)
                }
                room = radius * 2
            }
        }
        // Upright whichever way its row turns.
        val radians = Math.toRadians(spot.rotation.toDouble())
        val upright = Offset(
            (labelOffset.x * kotlin.math.cos(radians) - labelOffset.y * kotlin.math.sin(radians)).toFloat(),
            (labelOffset.x * kotlin.math.sin(radians) + labelOffset.y * kotlin.math.cos(radians)).toFloat(),
        )
        // A wheelchair space carries the wheelchair, in the number's own ink so it reads on every
        // state's fill, and its number under it when there's room for one, as a seat shows its
        // own: the web's `WHEELCHAIR_SPACE_NUMBERED`.
        if (spot.wheelchair) {
            if (spot.number.isNotEmpty() && room * 0.42f >= 8.sp.toPx()) {
                drawAccessGlyph(
                    AccessGlyph.Wheelchair,
                    Offset(upright.x, upright.y - room * SPACE_NUMBERED_GLYPH_RAISE),
                    room * SPACE_NUMBERED_GLYPH_SHARE,
                    ink,
                    SPACE_GLYPH_STROKE,
                )
                val size = min(room * SPACE_NUMBERED_NUMBER_SHARE, room * 0.9f / (spot.number.length * 0.6f)).coerceAtMost(13.sp.toPx()).toSp()
                val text = measurer.measure(spot.number, TextStyle(fontSize = size, fontWeight = FontWeight.SemiBold, color = ink))
                val at = upright.y + room * SPACE_NUMBERED_NUMBER_DROP
                drawText(text, topLeft = Offset(upright.x - text.size.width / 2f, at - text.size.height / 2f))
            } else {
                drawAccessGlyph(AccessGlyph.Wheelchair, upright, room * WHEELCHAIR_GLYPH_SHARE, ink, SPACE_GLYPH_STROKE)
            }
            return@translate
        }
        // A number squeezed under 8dp reads as noise; the map's own semantics still name every spot.
        // The size rule is `SpotMapFit`'s, shared with iPhone and the web.
        val numberDp = if (spot.number.isEmpty()) null else SpotMapFit.seatNumberSize((room / density).toDouble())
        if (numberDp != null) {
            val size = (numberDp.toFloat() * density).toSp()
            val text = measurer.measure(spot.number, TextStyle(fontSize = size, fontWeight = FontWeight.SemiBold, color = ink))
            drawText(text, topLeft = Offset(upright.x - text.size.width / 2f, upright.y - text.size.height / 2f))
        }
        // A step-free or companion seat keeps its number and wears its badge on the top-right
        // corner, as the web does.
        if (spot.accessible || spot.companion) {
            val (radius, inset) = accessBadge(room, ACCESS_BADGE_MAX_RADIUS.toPx() * max(zoom, 1f))
            // On a seat that can't be had the badge recedes with it: mixed into the seat rather
            // than drawn see-through, so the seat's backrest doesn't show through the disc.
            val faded = spot.state == SpotMapSpot.State.Unavailable || spot.state == SpotMapSpot.State.Withheld
            drawAccessBadge(
                companion = spot.companion,
                center = Offset(upright.x + room / 2 - inset, upright.y - room / 2 + inset),
                radius = radius,
                ink = if (faded) mix(body, spotMapInk(brand), 0.45f) else ink,
                ground = body,
            )
        }
    }
}

/** The two access glyphs, on the web's 24-unit grid (`SpotMapView`'s `WheelchairPaths` / `CompanionPaths`). */
private enum class AccessGlyph(val head: Triple<Float, Float, Float>, d: String) {
    // The plain access symbol, upright: the web's `WheelchairPaths`.
    Wheelchair(Triple(11f, 4f, 2.4f), "M11 8V14h6v5.5h2.2M11 10.5h4M12.38 11.33A5.5 5.5 0 1 0 14.71 20.04"),
    Companion(Triple(12f, 7.2f, 3.4f), "M5.5 20.5a6.5 6.5 0 0 1 13 0"),
    ;

    val body: Path = PathParser().parsePathString(d).toPath()
}

/** [glyph], `side` px across and centred on [center], its strokes [stroke] grid units wide. */
private fun DrawScope.drawAccessGlyph(glyph: AccessGlyph, center: Offset, side: Float, color: Color, stroke: Float) {
    val scale = side / 24f
    translate(center.x - 12f * scale, center.y - 12f * scale) {
        scale(scale, scale, pivot = Offset.Zero) {
            val (cx, cy, r) = glyph.head
            drawCircle(color, r, Offset(cx, cy))
            drawPath(
                glyph.body,
                color,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = stroke,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
            )
        }
    }
}

/**
 * The access badge's radius on a seat [room] px across, and how far in from the corner of that room
 * its centre sits. Small, it is the web's: a third of the seat, straddling the corner so it clears
 * the number. Drawn big (a full-width picker, a staff sheet) it stops at [maxRadius] and slides in
 * to sit wholly on the seat's corner, where it no longer spills over the row ahead or the seat
 * beside it. [maxRadius] is the fitted map's cap times its pinch zoom, so zooming in to find the
 * step-free row grows the badges with the seats. iPhone's `SpotMapDrawing.accessBadge(room:zoom:)`.
 */
internal fun accessBadge(room: Float, maxRadius: Float): Pair<Float, Float> {
    val natural = room * ACCESS_BADGE_SHARE
    val radius = min(natural, maxRadius)
    return radius to min(radius, radius * 0.4f + (natural - radius))
}

/**
 * The step-free badge (a solid disc in the seat's own number ink, the wheelchair and a ring in the
 * seat's colour) or, for a companion seat, the same badge turned inside out (a disc in the seat's
 * colour, an ink ring, a person in ink). A solid disc and a hollow one tell apart at any size, where
 * the two glyphs alone don't. In the seat's own two colours, it reads as a mark on the seat rather
 * than a sticker over it.
 */
private fun DrawScope.drawAccessBadge(companion: Boolean, center: Offset, radius: Float, ink: Color, ground: Color) {
    drawCircle(if (companion) ground else ink, radius, center)
    drawCircle(
        if (companion) ink else ground,
        radius,
        center,
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = max(1f, radius * if (companion) 0.22f else 0.18f)),
    )
    drawAccessGlyph(
        if (companion) AccessGlyph.Companion else AccessGlyph.Wheelchair,
        center,
        radius * 2 * 0.72f,
        if (companion) ink else ground,
        BADGE_GLYPH_STROKE,
    )
}

/** The badge's radius as a share of the seat's width: the web's 0.27 on a 0.86 seat. */
private const val ACCESS_BADGE_SHARE = 0.27f / 0.86f

/** The largest a badge is drawn: a small icon's 14dp across. */
private val ACCESS_BADGE_MAX_RADIUS = 7.dp

/** A badge's glyph strokes, in grid units: the web's `.AccessibleGlyph`. */
private const val BADGE_GLYPH_STROKE = 2.6f

/** A wheelchair space's glyph strokes, a touch heavier: the web's `.SpaceGlyph`. */
private const val SPACE_GLYPH_STROKE = 2.8f

/**
 * How much of a wheelchair space's side the wheelchair in it fills standing alone (zoomed out, or
 * in the legend): the web's `WHEELCHAIR_GLYPH_SHARE`. About a seat's number's size, so the space
 * reads as a place in the row rather than a road sign.
 */
private const val WHEELCHAIR_GLYPH_SHARE = 0.56f

/** A wheelchair space with its number: the web's `WHEELCHAIR_SPACE_NUMBERED`, shares of its side. */
private const val SPACE_NUMBERED_GLYPH_SHARE = 0.42f
private const val SPACE_NUMBERED_GLYPH_RAISE = 0.16f
private const val SPACE_NUMBERED_NUMBER_SHARE = 0.34f
private const val SPACE_NUMBERED_NUMBER_DROP = 0.25f

/** A wheelchair space's corner radius, as a share of its side: the web's `WHEELCHAIR_CORNER_SHARE`. */
private const val WHEELCHAIR_CORNER_SHARE = 0.22f

/** Which access key a [SpotMapAccessSwatch] draws. */
enum class SpotMapAccessKind { Accessible, Wheelchair, Companion }

/**
 * A free place as the map draws it, for a legend — a step-free seat with its solid badge, a
 * wheelchair space with the wheelchair inside, or a companion seat with its outlined badge — drawn
 * by [drawMapSpot] itself, so the key can't drift from the map. A seat sits low and left in the box
 * so the badge on its corner fits inside it; a space fills it.
 */
@Composable
fun SpotMapAccessSwatch(kind: SpotMapAccessKind, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val side = min(size.width, size.height)
        val wheelchair = kind == SpotMapAccessKind.Wheelchair
        // A seat's badge reaches 0.6 of its radius past the seat's corner at a swatch's size (well
        // under the badge's cap, so [accessBadge] still straddles it).
        val seat = if (wheelchair) side else side / (1 + ACCESS_BADGE_SHARE * 0.6f)
        val at = Offset(seat / 2, side - seat / 2)
        // The Available key's faint ring, under the place, so it holds its edge on a dark card.
        val ring = spotMapColors(SpotMapSpot.State.Available, brand).second
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
        val half = seat / 2 - stroke.width / 2
        if (wheelchair) {
            val corner = seat * WHEELCHAIR_CORNER_SHARE
            drawRoundRect(ring, Offset(at.x - half, at.y - half), androidx.compose.ui.geometry.Size(half * 2, half * 2), CornerRadius(corner, corner), style = stroke)
        } else {
            drawCircle(ring, half, at, style = stroke)
        }
        val spot = SpotMapSpot(
            id = "", label = "", number = "", x = 0f, y = 0f, rotation = 0f, icon = null,
            cellWidth = 1f, cellDepth = 1f, wheelchair = wheelchair, state = SpotMapSpot.State.Available,
            accessible = kind == SpotMapAccessKind.Accessible, companion = kind == SpotMapAccessKind.Companion,
        )
        drawMapSpot(spot, at, seat / SPOT_ICON_FILL, brand, measurer)
    }
}

/** One light and one dark stripe of an owned seat, as a share of its pitch — the web's `OWNED_STRIPE_SHARE`. */
private const val OWNED_STRIPE_SHARE = 0.25f

/** Light bands half a [pitch] wide across [path], at 45°. */
private fun DrawScope.drawStripes(path: Path, pitch: Float, tone: Color) {
    if (pitch <= 0f) return
    val bounds = path.getBounds()
    val reach = hypot(bounds.width, bounds.height) / 2 + pitch
    clipPath(path) {
        rotate(45f, pivot = bounds.center) {
            var x = bounds.center.x - reach
            while (x < bounds.center.x + reach) {
                drawRect(tone, topLeft = Offset(x, bounds.center.y - reach), size = androidx.compose.ui.geometry.Size(pitch / 2, reach * 2))
                x += pitch
            }
        }
    }
}
