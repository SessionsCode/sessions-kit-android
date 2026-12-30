package website.sessions.buyer.ui.session

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandSheetShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.data.BookedPartyMap
import website.sessions.buyer.data.CurrentUser
import website.sessions.buyer.data.ManagedBooking
import website.sessions.buyer.data.MyBooking
import website.sessions.buyer.data.SpotIds
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.buyer.ui.booking.BookingManagement
import website.sessions.core.design.BOOKED_MAP_CARD_HEIGHT
import website.sessions.core.design.BookedMapCard
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.bareSpotId
import website.sessions.core.design.SpotMapSpot
import website.sessions.core.design.PartyPlaces
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.spotMapGround
import website.sessions.core.design.SpotOccupant
import website.sessions.core.design.rememberPartyPlacesWords
import website.sessions.core.model.Id
import website.sessions.buyer.data.BookedGuest
import website.sessions.buyer.data.BookedPartyMapCache
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.design.Peekable

/**
 * Who sits where in a booked party, from the booking as the buyer manages it: each named
 * ticket's face on its spot, the booker on theirs when the place has no tickets, and the
 * party's place labels. The web's `bookedParty` for its `BookedHero`.
 */
internal data class BookedParty(
    val highlight: Set<String>,
    val occupants: Map<String, SpotOccupant>,
    val people: List<SpotOccupant>,
    val labels: List<String>,
    val seat: Boolean,
) {
    companion object {
        fun of(
            booking: MyBooking,
            managed: ManagedBooking?,
            viewer: CurrentUser?,
            map: BookedPartyMap,
            origin: String,
            you: String = "",
            saysSeats: Boolean = managed?.spotIsSeat == true,
            /** The places the viewer booked for others on bookings of their own. */
            guests: List<BookedGuest> = emptyList(),
        ): BookedParty {
            val absolute = { url: String? -> url?.let { absoluteAssetUrl(origin, it) } }
            // The booker's place shows the participant as the server names it to the viewer
            // (`Participant.name`): their account's name on their own record, and the record's
            // own on anyone else's — a child staff filed under the viewer's address keeps the
            // child's name, as on the web and iPhone. The viewer's photo goes only on a place
            // that names them; a place shared with the viewer keeps its record. With no name at
            // all it reads "You", never a "?".
            val ownPlace = managed?.isSharedWithViewer != true
            val viewerName = viewer?.name?.takeIf { it.isNotBlank() && ownPlace }
            val viewerFace = { recordName: String?, recordUrl: String?, recordThumbhash: String? ->
                val record = recordName?.takeIf { it.isNotBlank() }
                val namesViewer = ownPlace && (record == null || record == viewerName)
                val url = if (namesViewer) absolute(viewer?.avatarUrl) else null
                SpotOccupant(
                    "viewer",
                    record ?: viewerName ?: you,
                    url ?: absolute(recordUrl),
                    if (url == null) recordThumbhash else null,
                )
            }
            val tickets = managed?.tickets.orEmpty()
            val occupants = mutableMapOf<String, SpotOccupant>()
            val people = mutableListOf<SpotOccupant>()
            if (tickets.isNotEmpty()) {
                tickets.forEachIndexed { index, ticket ->
                    // The booker's own ticket, or the first when it names nobody, is the viewer's.
                    val isViewer = if (ticket.participantId == null) index == 0 else ticket.participantId == managed?.bookerParticipantId
                    val face = if (isViewer) {
                        viewerFace(ticket.participantName, ticket.avatarUrl, ticket.avatarThumbhash)
                    } else {
                        SpotOccupant(ticket.id.raw, ticket.participantName ?: return@forEachIndexed, absolute(ticket.avatarUrl), ticket.avatarThumbhash)
                    }
                    if (people.none { it.key == face.key }) people += face
                    ticket.spotId?.let { occupants[SpotIds.bare(it.raw)] = face }
                }
                // Unnamed places still count in the capsule's +N, as on iPhone.
                val unnamed = tickets.size - people.size
                repeat(unnamed.coerceAtLeast(0)) { people += SpotOccupant("place-$it", "", null, null) }
            } else {
                val face = viewerFace(managed?.bookerName, managed?.bookerAvatarUrl, managed?.bookerAvatarThumbhash)
                people += face
                managed?.spotId?.let { occupants[SpotIds.bare(it.raw)] = face }
            }
            // The guests the viewer booked on bookings of their own: lit, with their faces on
            // the spots they hold, as the web's booked hero draws them.
            val guestSpots = guests.mapNotNull { guest ->
                // An unnamed ticket guest's spot is lit, with no face to put on it.
                val face = guest.name?.let { SpotOccupant("guest-${guest.id.raw}", it, absolute(guest.avatarUrl), null) }
                face?.let { people += it }
                guest.spotId?.let { SpotIds.bare(it.raw) }?.also { spot -> face?.let { occupants[spot] = it } }
            }
            // The viewer first, then their guests.
            val ordered = people.sortedBy { if (it.key == "viewer") 0 else 1 }.ifEmpty { listOf(viewerFace(null, null, null)) }
            val own = (tickets.mapNotNull { it.spotId } + listOfNotNull(managed?.spotId)).map { SpotIds.bare(it.raw) }.toSet()
            val held = if (own.isEmpty()) own else own + guestSpots
            val highlight = held.ifEmpty { map.viewerSpotIds }
            // Alone and not yet read back: the viewer is on their one spot.
            if (occupants.isEmpty() && highlight.size == 1 && booking.admissions <= 1) occupants[highlight.first()] = ordered.first()
            val labels = tickets.mapNotNull { it.spotLabel }.ifEmpty { listOfNotNull(managed?.spotLabel ?: booking.spotLabel) } +
                guests.mapNotNull { it.spotLabel }
            return BookedParty(highlight, occupants, ordered, labels, saysSeats)
        }
    }
}

/**
 * The booked view's lead card when the party holds spots on the session's map: the room with
 * only their spots lit and their faces on them, and the "Spots 3 and 4" capsule — android-core's
 * [BookedMapCard], as the web's booked sheet leads with its `BookedHero`. Its height is held
 * while the map loads, and it leaves when the session turns out to have none.
 */
@Composable
internal fun BookedPartyMapArea(
    sessionId: Id,
    booking: MyBooking,
    management: BookingManagement?,
    viewer: CurrentUser?,
    // The activity's word for its places: a show's are seats, a class's spots, as iPhone and the
    // page's own "Spot 2" say them — not whether a ticket happens to carry a row.
    saysSeats: Boolean,
    /** The places the viewer booked for others, faced on their spots. */
    guests: List<BookedGuest> = emptyList(),
) {
    val managed = management?.vm?.booking?.collectAsState()?.value
    // On the map once the booking itself says so (iPhone's `holdsSpots`), never on a spot label
    // alone: a label can land before the booking confirms its spot is on the map.
    val holdsSpots = managed?.onSpotMap == true
    val container = Deps.current
    // The room this session last drew, handed on from the booking sheet or an earlier visit — this
    // run's, else the one kept from before a relaunch: no skeleton while the fresh read lands.
    var map by remember(sessionId) {
        mutableStateOf(
            BookedPartyMapCache[sessionId.raw]
                ?: container.sessionBooking.keptBookedPartyMap(sessionId)?.also { BookedPartyMapCache[sessionId.raw] = it },
        )
    }
    var settled by remember(sessionId) { mutableStateOf(false) }
    // The room's shape with the viewer's spots in it, from one small read beside the room's own
    // (or kept from an earlier one): drawn until the room lands, so the card opens on the room's
    // real outline rather than an empty box.
    var outline by remember(sessionId) { mutableStateOf(if (map == null) container.sessionBooking.keptBookedRoomOutline(sessionId) else null) }
    // While the booking is still read, the room this session last drew stands in, as on iPhone;
    // with none, a booked place that names a spot holds the card's height (its skeleton) from the
    // first frame, so the room doesn't push the page down when it lands. Once the booking says its
    // spot isn't on the map, or its read fails, there is no room to show.
    val bookingSettled = management?.vm?.settled?.collectAsState()?.value ?: true
    val awaitingBooking = awaitsBookingForMap(managed != null, bookingSettled, booking.spotLabel)
    if (!holdsSpots && !awaitingBooking && (managed != null || map == null)) return
    LaunchedEffect(sessionId, holdsSpots) {
        if (!holdsSpots || map != null) return@LaunchedEffect
        val read = try {
            container.sessionBooking.bookedRoomOutline(sessionId)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            null
        }
        if (map == null && read != null) outline = read
    }
    LaunchedEffect(sessionId, booking.id, holdsSpots) {
        if (!holdsSpots) return@LaunchedEffect
        map = try {
            container.sessionBooking.bookedPartyMap(sessionId)?.also { BookedPartyMapCache[sessionId.raw] = it }
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            map
        }
        settled = true
    }
    val words = rememberPartyPlacesWords()
    val seatWords = rememberBookedSeatWords()
    val you = stringResource(R.string.session_booking_party_you)
    var showsWholeMap by remember(sessionId) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().animateContentSize()) {
        val loaded = map
        when {
            loaded != null -> {
                val party = BookedParty.of(booking, managed, viewer, loaded, container.origin, you, saysSeats, guests)
                val places = PartyPlaces.label(party.labels, party.seat, words)
                // Who sits where, each seat with its kind: the close-up draws no access badges, so
                // TalkBack hears "Sam, E3, accessible", as iPhone and the web's booked card say it.
                val sitsWhere = whoSitsWhere(loaded.spots, party.occupants, seatWords)
                val description = listOfNotNull(places, sitsWhere.ifEmpty { null }).joinToString(". ")
                // A close-up of the party's corner of the room; a tap anywhere on it opens the
                // whole room, as the web's booked card does.
                Peekable(preview = {
                    // The room large, filling the card edge to edge, its spots lit and the capsule
                    // naming their places: SessionPeeks' BookedRoomPeek.
                    BookedRoomPeek(loaded.spots, loaded.stage, loaded.markings) { peekHeight ->
                        BookedMapCard(
                            spots = loaded.spots,
                            stage = loaded.stage,
                            markings = loaded.markings,
                            highlight = party.highlight,
                            occupants = party.occupants,
                            people = party.people,
                            places = places,
                            contentDescription = description,
                            height = peekHeight,
                            fill = true,
                            flush = true,
                        )
                    }
                }) {
                BookedMapCard(
                    spots = loaded.spots,
                    stage = loaded.stage,
                    markings = loaded.markings,
                    highlight = party.highlight,
                    occupants = party.occupants,
                    people = party.people,
                    places = places,
                    contentDescription = description,
                    closeUp = true,
                    onOpen = { showsWholeMap = true },
                    openLabel = places?.let { stringResource(R.string.session_booked_map_open_places, it) }
                        ?: stringResource(R.string.session_booked_map_open),
                )
                }
                // Opened from the card or from the check-in step's Spot map.
                if (showsWholeMap || management?.showsSpotMap == true) {
                    WholeMapSheet(onDismiss = { showsWholeMap = false; management?.showsSpotMap = false }, title = places ?: stringResource(R.string.session_booked_map_heading)) {
                        BookedMapCard(
                            spots = loaded.spots,
                            stage = loaded.stage,
                            markings = loaded.markings,
                            highlight = party.highlight,
                            occupants = party.occupants,
                            people = party.people,
                            places = places,
                            contentDescription = description,
                            height = WHOLE_MAP_HEIGHT,
                        )
                    }
                }
            }
            // Not drawn yet, but its outline is known: the room's spots where they sit, quiet and
            // shimmering, with the viewer's own lit where the room will light them.
            !settled && holdsSpots && outline != null -> outline?.let { shape ->
                BookedMapCard(
                    spots = shape.spots,
                    stage = shape.stage,
                    markings = shape.markings,
                    highlight = shape.viewerSpotIds,
                    occupants = emptyMap(),
                    people = emptyList(),
                    places = null,
                    contentDescription = "",
                    closeUp = true,
                    placeholder = true,
                )
            }
            // Not read this run nor kept from the last day's reads (the response cache's max age), and
            // no outline yet: the card's own box, shimmering, with no room drawn in it — what the room
            // holds isn't known yet, so it draws no spots rather than a room that isn't the one coming.
            // It shimmers over the map's own ground and hairline (SpotMapGround), so the card the
            // map fades into is already the map's colour.
            !settled -> {
                val brand = LocalBrandTheme.current
                SkeletonView(
                    Modifier.fillMaxWidth().height(BOOKED_MAP_CARD_HEIGHT).spotMapGround(brand, brand.radii.mdShape),
                    shape = brand.radii.mdShape,
                )
            }
        }
    }
}

/**
 * Whether the booked card holds its skeleton for a booking still being read: only while that read
 * is in flight ([bookingSettled] false) and the booked place names a spot. A read that failed
 * (offline, with nothing cached) settles without a booking, and the card leaves rather than
 * shimmering with nothing coming to replace it.
 */
internal fun awaitsBookingForMap(bookingRead: Boolean, bookingSettled: Boolean, spotLabel: String?): Boolean =
    !bookingRead && !bookingSettled && spotLabel != null

/** The booked card's words for a seat's kind: `"%1$s, accessible"` and its siblings. */
internal data class BookedSeatWords(
    val stepFree: String,
    val companion: String,
    val accessibleCompanion: String,
    val wheelchair: String,
)

@Composable
internal fun rememberBookedSeatWords(): BookedSeatWords = BookedSeatWords(
    stepFree = stringResource(R.string.session_booked_map_spot_step_free),
    companion = stringResource(R.string.session_booked_map_spot_companion),
    accessibleCompanion = stringResource(R.string.session_booked_map_spot_accessible_companion),
    wheelchair = stringResource(R.string.session_booked_map_spot_wheelchair),
)

/**
 * A booked seat as TalkBack reads it on the booked card: its label and the kind its access badge
 * would show ("E3, accessible"), as the picker's map and the web's booked card name it. The
 * card's close-up draws no badges, so the words carry them.
 */
internal fun bookedSeatName(spot: SpotMapSpot, words: BookedSeatWords): String = when {
    spot.wheelchair -> words.wheelchair.format(spot.label)
    spot.companion && spot.accessible -> words.accessibleCompanion.format(spot.label)
    spot.companion -> words.companion.format(spot.label)
    spot.accessible -> words.stepFree.format(spot.label)
    else -> spot.label
}

/** "Sam, E3, accessible; Ari, E4": each face on the card and the seat it is on, in map order. */
internal fun whoSitsWhere(
    spots: List<SpotMapSpot>,
    occupants: Map<String, SpotOccupant>,
    words: BookedSeatWords,
): String = spots.mapNotNull { spot ->
    occupants[bareSpotId(spot.id)]?.takeIf { it.name.isNotBlank() }?.let { "${it.name}, ${bookedSeatName(spot, words)}" }
}.joinToString("; ")

/** The whole map's height in its sheet: the room drawn large, as the picker drew it. */
internal val WHOLE_MAP_HEIGHT = 420.dp

/**
 * The whole room, read-only, with the party's spots lit: what the booked card's close-up opens.
 * The same renderer the picker and the card draw with, framed round the whole room.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WholeMapSheet(onDismiss: () -> Unit, title: String, map: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                title,
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            map()
        }
    }
}
