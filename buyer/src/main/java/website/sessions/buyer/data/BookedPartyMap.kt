package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import website.sessions.core.design.SPOT_ICON_FILL
import website.sessions.core.design.SpotMapMarking
import website.sessions.core.design.SpotMapSpot
import website.sessions.core.design.SpotMapStageShape
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.graphql.execute
import website.sessions.core.model.Id

/**
 * The room a booked party sits in, for the booked view's picture of it (android-core's
 * `SpotMapPartyPreview`): every spot of every assigned section, the stage and the room's
 * markings, and which spots are the viewer's. The web's booked sheet reads the same map
 * (`SessionSheetModel.spotMap`) and lights the party on it.
 */
data class BookedPartyMap(
    val spots: List<SpotMapSpot>,
    val stage: SpotMapStageShape?,
    val markings: List<SpotMapMarking>,
    /** Bare ids of the spots the viewer holds on this session. */
    val viewerSpotIds: Set<String>,
)

/**
 * The booked room each session last drew, for the app's run: a page opened again, or straight after
 * its booking sheet closes (which leaves the room it just drew here), draws the room at once rather
 * than a skeleton, then confirms it with a fresh read. A session not drawn yet this run opens on
 * the room built from the client's kept answers ([keptBookedPartyMap]). iPhone's `BookedRoomCache`.
 */
object BookedPartyMapCache {
    private val rooms = java.util.concurrent.ConcurrentHashMap<String, BookedPartyMap>()

    operator fun get(sessionId: String): BookedPartyMap? = rooms[sessionId]

    operator fun set(sessionId: String, map: BookedPartyMap) {
        rooms[sessionId] = map
    }
}

internal object BookedPartyMapDocuments {
    const val NAME = "BookedPartyMap"
    val DOCUMENT = """
        query BookedPartyMap(${'$'}id: ID!) {
          session(id: ${'$'}id) {
            id
            spotMap {
              map {
                id
                name
                stage { kind label x y width depth rotation icon labelDisplay }
                elements { kind label x y width height rotation }
                sections { id name assignment sortOrder }
              }
              viewerSpotIds
            }
          }
        }
    """
}

@Serializable private data class BookedPartyMapVars(val id: Id)

@Serializable internal data class BookedPartyMapSessionDto(val id: Id, val spotMap: BookedPartyMapSpotMapDto? = null)

@Serializable internal data class BookedPartyMapSpotMapDto(val map: SpotMapLayoutDto, val viewerSpotIds: List<Id> = emptyList())

@Serializable internal data class BookedPartyMapData(val session: BookedPartyMapSessionDto? = null)

/** A seat of the picker as the shared map draws it, in its block's drawing. */
internal fun Seat.toMapSpot(fallbackCell: Float): SpotMapSpot = SpotMapSpot(
    id = id.raw,
    label = label,
    number = spotLabel,
    x = x.toFloat(),
    y = y.toFloat(),
    rotation = rotation.toFloat(),
    icon = icon,
    cellWidth = cellWidth?.toFloat() ?: fallbackCell,
    cellDepth = cellDepth?.toFloat() ?: fallbackCell,
    wheelchair = wheelchair,
    accessible = accessible,
    companion = kind == "companion",
    // A close-up names the party's lettered row at its ends.
    rowLabel = rowLabel,
    sectionId = sectionId,
    state = when (state) {
        Seat.State.Available -> SpotMapSpot.State.Available
        Seat.State.Selected -> SpotMapSpot.State.Selected
        Seat.State.Owned -> SpotMapSpot.State.Owned
        Seat.State.Unavailable -> SpotMapSpot.State.Unavailable
        Seat.State.Withheld -> SpotMapSpot.State.Withheld
    },
)

/**
 * Reads [session]'s room for its booked view: the map's shape, then each assigned section's
 * spots (`SessionSectionSpots`, the picker's own document), the sections side by side. Null when
 * the session has no map. Every read is under a key that never changes for the session, so the
 * answers are kept ([cachingResponses] around it) and [keptBookedPartyMap] draws the room again at
 * once, even after a relaunch.
 */
internal suspend fun loadBookedPartyMap(repository: SessionBookingRepository, client: GraphQlClient, session: Id): BookedPartyMap? {
    val data: BookedPartyMapData = client.execute(BookedPartyMapDocuments.NAME, BookedPartyMapDocuments.DOCUMENT, BookedPartyMapVars(session))
    val spotMap = data.session?.spotMap ?: return null
    val layout = spotMap.map
    val sections = layout.sections.filter { it.assignment == "assigned" }.sortedBy { it.sortOrder }
    // A few at a time: a class has one or two sections, an arena dozens.
    val reads = Semaphore(BOOKED_SECTION_READS)
    val seats = coroutineScope {
        sections.map { section ->
            async {
                // A key that holds nothing and never changes for the session: the picture reads
                // the room, it never holds a seat, and its answer is kept under the same key.
                reads.withPermit { repository.sectionSeats(session, section.id, holderKey = bookedRoomHolderKey(session), selected = null, sectionName = section.name) }?.seats.orEmpty()
            }
        }.awaitAll().flatten()
    }
    if (seats.isEmpty()) return null
    // A seat whose block isn't known keeps one map unit of room, as the picker's disc.
    val fallback = 1f / SPOT_ICON_FILL
    return BookedPartyMap(
        spots = seats.map { it.toMapSpot(fallback) },
        stage = layout.stage?.let {
            SpotMapStageShape(
                x = it.x.toFloat(), y = it.y.toFloat(), width = it.width.toFloat(), depth = it.depth.toFloat(),
                label = it.label?.takeIf { label -> label.isNotBlank() }.orEmpty(),
                icon = it.icon, labelDisplay = it.labelDisplay ?: "text", rotation = it.rotation.toFloat(),
            )
        },
        markings = layout.elements.map {
            SpotMapMarking(
                kind = it.kind, label = it.label,
                x = it.x.toFloat(), y = it.y.toFloat(), width = it.width.toFloat(), height = it.height.toFloat(),
                rotation = it.rotation.toFloat(),
            )
        }.filter { it.isDrawn },
        viewerSpotIds = spotMap.viewerSpotIds.map { SpotIds.bare(it.raw) }.toSet(),
    )
}

/** How many of the booked room's section reads run at once. */
private const val BOOKED_SECTION_READS = 4

/** [loadBookedPartyMap], keeping its answers for [keptBookedPartyMap]. */
internal suspend fun fetchBookedPartyMap(repository: SessionBookingRepository, client: GraphQlClient, session: Id): BookedPartyMap? =
    cachingResponses { loadBookedPartyMap(repository, client, session) }

/**
 * The room as it was last read, from the kept answers alone — no network, safe on the main thread —
 * so the booked card opens on it before its first frame. Null when any read was never kept.
 */
internal fun keptBookedPartyMap(repository: SessionBookingRepository, client: GraphQlClient, session: Id): BookedPartyMap? =
    fromResponseCache { loadBookedPartyMap(repository, client, session) }

/**
 * The key the booked room reads its seats under: one that holds nothing and never changes for the
 * session, so its answers are kept and drawn again — by the booked map, and by Update booking's
 * map before its own seats land ([SessionBookingRepository.keptSeats]).
 */
internal fun bookedRoomHolderKey(session: Id): String = "booked:${SpotIds.bare(session.raw)}"
