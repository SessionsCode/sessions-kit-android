package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import website.sessions.core.design.SpotMapMarking
import website.sessions.core.design.SpotMapSpot
import website.sessions.core.design.SpotMapStageShape
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.graphql.execute
import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.model.Id
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToLong
import kotlin.math.sin

// The booked room's outline: what the booked card paints while the room itself is read. One small
// read — the map's block rules, the stage, the markings and the viewer's spots, no spot rows and no
// occupancy — expanded here into every spot's place, so the card draws the room at its real shape
// with the party's own spots lit where they sit, and the room fades in over it. iPhone's
// `BookedRoomOutline`.

/**
 * The map's shape for the booked card's placeholder: its blocks as rules (`SpotMap.blocks`, the
 * map's wire format) and the few spots an operator moved by hand (`overrides`), so every spot can
 * be placed without reading a section's rows. The same document as iPhone's.
 */
internal object BookedRoomOutlineDocuments {
    const val NAME = "BookedRoomOutline"
    val DOCUMENT = """
        query BookedRoomOutline(${'$'}id: ID!) {
          session(id: ${'$'}id) {
            id
            spotMap {
              map {
                id
                stage { kind label x y width depth rotation form icon labelDisplay }
                elements { kind label x y width height rotation }
                sections { id assignment }
                blocks {
                  id
                  section { id }
                  kind
                  icon
                  accessible
                  rows
                  spotsPerRow
                  spotsPerRowByRow
                  origin { x y }
                  spotSpacing
                  rowSpacing
                  curveRadius
                  curveCenter { x y }
                  stagger
                  rotation
                  aisles
                  aisleWidth
                  faceToward { x y }
                  skipRows
                  skipSpots
                }
                overrides { spotId x y rotation kind accessible }
              }
              viewerSpotIds
            }
          }
        }
    """
}

@Serializable private data class BookedRoomOutlineVars(val id: Id)

@Serializable internal data class MapPointDto(val x: Double, val y: Double)

@Serializable internal data class OutlineSectionDto(val id: Id, val assignment: String)

@Serializable internal data class OutlineBlockDto(
    val id: Id,
    val section: IdRefDto,
    val kind: String = "spot",
    val icon: String? = null,
    val accessible: Boolean = false,
    val rows: Int,
    val spotsPerRow: Int? = null,
    val spotsPerRowByRow: List<Int>? = null,
    val origin: MapPointDto,
    val spotSpacing: Double,
    val rowSpacing: Double,
    val curveRadius: Double? = null,
    val curveCenter: MapPointDto? = null,
    val stagger: Double? = null,
    val rotation: Double? = null,
    val aisles: List<Int>? = null,
    val aisleWidth: Double? = null,
    val faceToward: MapPointDto? = null,
    val skipRows: List<Int>? = null,
    val skipSpots: List<String>? = null,
)

@Serializable internal data class OutlineOverrideDto(
    val spotId: String,
    val x: Double? = null,
    val y: Double? = null,
    val rotation: Double? = null,
    val kind: String? = null,
    val accessible: Boolean? = null,
)

@Serializable internal data class OutlineMapDto(
    val id: Id,
    val stage: StageDto? = null,
    val elements: List<SpotMapElementDto> = emptyList(),
    val sections: List<OutlineSectionDto> = emptyList(),
    val blocks: List<OutlineBlockDto> = emptyList(),
    val overrides: List<OutlineOverrideDto> = emptyList(),
)

@Serializable internal data class OutlineSpotMapDto(val map: OutlineMapDto, val viewerSpotIds: List<Id> = emptyList())

@Serializable internal data class OutlineSessionDto(val id: Id, val spotMap: OutlineSpotMapDto? = null)

@Serializable internal data class BookedRoomOutlineData(val session: OutlineSessionDto? = null)

/**
 * One block's rule, as far as where its spots sit: the geometry half of the web's `SpotBlockRule`
 * (`packages/core/spot-map.ts`), with no labels or numbering — a placeholder names no spot.
 */
internal data class SpotBlockRule(
    /** The block's bare id. */
    val id: String,
    val rows: Int,
    /** Spots in every row; ignored when [spotsPerRowByRow] gives each row's own. */
    val spotsPerRow: Int,
    val origin: MapPointDto,
    val spotSpacing: Double,
    val rowSpacing: Double,
    val curveRadius: Double? = null,
    val curveCenter: MapPointDto? = null,
    val stagger: Double? = null,
    val rotation: Double? = null,
    val aisles: List<Int>? = null,
    val aisleWidth: Double? = null,
    val faceToward: MapPointDto? = null,
    val skipRows: List<Int>? = null,
    val skipSpots: List<String>? = null,
    /** Each row's own count, front row first; a row past its end has none. */
    val spotsPerRowByRow: List<Int>? = null,
) {
    /** A spot the rule places: its id (`<blockId>-<rowIndex>-<spotIndex>`, the server's own), where it sits and which way it faces. */
    data class Placed(val id: String, val x: Double, val y: Double, val rotation: Double)

    /**
     * Every spot the rule makes, in row order: the web's `expandSpotBlock`, positions and facings
     * only, to the same three places the server stores them to — so a spot lands where the room
     * will draw it.
     */
    fun placed(): List<Placed> {
        val skipRows = skipRows.orEmpty().toSet()
        val skipSpots = skipSpots.orEmpty().toSet()
        val aisles = aisles.orEmpty().toSet()
        val aisleWidth = aisleWidth ?: 1.0
        val stagger = stagger ?: 0.0
        // An absolute centre sets the radius and the bearing: every block sharing it is exactly concentric.
        val focusRadius = curveCenter?.let { hypot(origin.x - it.x, origin.y - it.y) }
        val blockRotation = curveCenter?.let { atan2(-(origin.x - it.x), origin.y - it.y) * 180 / Math.PI } ?: (rotation ?: 0.0)
        val radius0 = if (focusRadius != null && focusRadius > 0) focusRadius else curveRadius
        val curveFocus = when {
            radius0 == null || radius0 <= 0 -> null
            curveCenter != null -> curveCenter
            else -> rotate(0.0, -radius0, blockRotation).let { (x, y) -> MapPointDto(origin.x + x, origin.y + y) }
        }
        val spots = mutableListOf<Placed>()
        for (rowIndex in 0 until rows.coerceAtLeast(0)) {
            if (rowIndex in skipRows) continue
            val count = spotsPerRowByRow?.getOrElse(rowIndex) { 0 } ?: spotsPerRow
            if (count <= 0) continue
            // Laid out straight first, aisles widening the row, then bent.
            val offsets = DoubleArray(count)
            var cursor = 0.0
            for (spotIndex in 0 until count) {
                offsets[spotIndex] = cursor
                cursor += spotSpacing
                if (spotIndex + 1 in aisles) cursor += spotSpacing * aisleWidth
            }
            val rowWidth = cursor - spotSpacing
            val staggerOffset = if (rowIndex % 2 == 1) stagger * spotSpacing else 0.0
            for (spotIndex in 0 until count) {
                if ("$rowIndex:$spotIndex" in skipSpots) continue
                val lateral = offsets[spotIndex] - rowWidth / 2 + staggerOffset
                var depth = rowIndex * rowSpacing
                var localX = lateral
                if (radius0 != null && radius0 > 0) {
                    // Concentric arcs about the focus; `lateral` is arc length.
                    val radius = radius0 + rowIndex * rowSpacing
                    val angle = lateral / radius
                    localX = radius * sin(angle)
                    depth = radius * cos(angle) - radius0
                }
                val (dx, dy) = rotate(localX, depth, blockRotation)
                val x = origin.x + dx
                val y = origin.y + dy
                val facing = when {
                    curveFocus != null -> bearing(x, y, curveFocus)
                    faceToward != null -> bearing(x, y, faceToward)
                    else -> normalized(blockRotation + 180)
                }
                spots += Placed("$id-$rowIndex-$spotIndex", rounded(x), rounded(y), rounded(facing))
            }
        }
        return spots
    }

    companion object {
        /** Clockwise in a y-down space, as SVG's `rotate()`. */
        private fun rotate(x: Double, y: Double, degrees: Double): Pair<Double, Double> {
            if (degrees == 0.0) return x to y
            val radians = degrees * Math.PI / 180
            return (x * cos(radians) - y * sin(radians)) to (x * sin(radians) + y * cos(radians))
        }

        /** The rotation that turns a spot at `(x, y)` to face [target]. */
        fun bearing(x: Double, y: Double, target: MapPointDto): Double {
            val degrees = atan2(-(target.x - x), target.y - y) * 180 / Math.PI
            return if (degrees <= -180 + 0.0005) 180.0 else degrees
        }

        /** A rotation in `(-180, 180]`. */
        fun normalized(degrees: Double): Double {
            val wrapped = (((degrees + 180) % 360) + 360) % 360 - 180
            return if (wrapped <= -180 + 0.0005) 180.0 else wrapped
        }

        // JavaScript's Math.round: halves round up, as the server stored them.
        private fun rounded(value: Double): Double = Math.floor(value * 1000 + 0.5) / 1000

        fun of(block: OutlineBlockDto) = SpotBlockRule(
            id = SpotIds.bare(block.id.raw),
            rows = block.rows,
            spotsPerRow = block.spotsPerRow ?: 0,
            spotsPerRowByRow = block.spotsPerRowByRow,
            origin = block.origin,
            spotSpacing = block.spotSpacing,
            rowSpacing = block.rowSpacing,
            curveRadius = block.curveRadius,
            curveCenter = block.curveCenter,
            stagger = block.stagger,
            rotation = block.rotation,
            aisles = block.aisles,
            aisleWidth = block.aisleWidth,
            faceToward = block.faceToward,
            skipRows = block.skipRows,
            skipSpots = block.skipSpots,
        )
    }
}

/**
 * The booked card's placeholder room from an outline read: every spot of the assigned sections
 * placed from its rules (a hand-moved spot where it was moved), nameless, with the viewer's spots
 * as [BookedPartyMap.viewerSpotIds]. Null off a map, or when none of the viewer's spots is on it:
 * the card then falls back to its bare shimmering box.
 */
internal fun bookedRoomOutline(data: BookedRoomOutlineData): BookedPartyMap? {
    val spotMap = data.session?.spotMap ?: return null
    val map = spotMap.map
    val assigned = map.sections.filter { it.assignment == "assigned" }.map { SpotIds.bare(it.id.raw) }.toSet()
    val overrides = map.overrides.associateBy { it.spotId }
    val spots = map.blocks.filter { SpotIds.bare(it.section.id.raw) in assigned }.flatMap { block ->
        SpotBlockRule.of(block).placed().map { spot ->
            val moved = overrides[spot.id]
            SpotMapSpot(
                id = spot.id,
                label = "",
                number = "",
                x = (moved?.x ?: spot.x).toFloat(),
                y = (moved?.y ?: spot.y).toFloat(),
                rotation = (moved?.rotation ?: spot.rotation).toFloat(),
                icon = block.icon,
                cellWidth = block.spotSpacing.toFloat(),
                cellDepth = block.rowSpacing.toFloat(),
                wheelchair = (moved?.kind ?: block.kind) == "wheelchair",
                state = SpotMapSpot.State.Unavailable,
                // Badged as the room badges them, so nothing changes as it lands.
                accessible = moved?.accessible ?: block.accessible,
                companion = (moved?.kind ?: block.kind) == "companion",
            )
        }
    }
    val ids = spots.map { it.id }.toSet()
    val party = spotMap.viewerSpotIds.map { SpotIds.bare(it.raw) }.filter { it in ids }.toSet()
    if (party.isEmpty()) return null
    return BookedPartyMap(
        spots = spots,
        stage = map.stage?.let {
            SpotMapStageShape(
                x = it.x.toFloat(), y = it.y.toFloat(), width = it.width.toFloat(), depth = it.depth.toFloat(),
                label = it.label?.takeIf { label -> label.isNotBlank() }.orEmpty(),
                icon = it.icon, labelDisplay = it.labelDisplay ?: "text", rotation = it.rotation.toFloat(),
            )
        },
        markings = map.elements.map {
            SpotMapMarking(
                kind = it.kind, label = it.label,
                x = it.x.toFloat(), y = it.y.toFloat(), width = it.width.toFloat(), height = it.height.toFloat(),
                rotation = it.rotation.toFloat(),
            )
        }.filter { it.isDrawn },
        viewerSpotIds = party,
    )
}

private suspend fun loadBookedRoomOutline(client: GraphQlClient, session: Id): BookedPartyMap? =
    bookedRoomOutline(client.execute(BookedRoomOutlineDocuments.NAME, BookedRoomOutlineDocuments.DOCUMENT, BookedRoomOutlineVars(session)))

/** The booked room's outline, read fresh and kept for [keptBookedRoomOutline]. */
internal suspend fun fetchBookedRoomOutline(client: GraphQlClient, session: Id): BookedPartyMap? =
    cachingResponses { loadBookedRoomOutline(client, session) }

/** The outline as last read, from the kept answers alone — no network, safe on the main thread. */
internal fun keptBookedRoomOutline(client: GraphQlClient, session: Id): BookedPartyMap? =
    fromResponseCache { loadBookedRoomOutline(client, session) }
