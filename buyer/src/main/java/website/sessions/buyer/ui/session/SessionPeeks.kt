package website.sessions.buyer.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.data.BookedPaymentChipLine
import website.sessions.buyer.data.StaffSessionRef
import website.sessions.buyer.ui.booking.BookingManagement
import website.sessions.buyer.ui.booking.CheckInQr
import website.sessions.core.design.Avatar
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.PeekCaption
import website.sessions.core.design.PeekEyebrow
import website.sessions.core.design.PeekInset
import website.sessions.core.design.PeekMedia
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.SpotMapMarking
import website.sessions.core.design.SpotMapPartyLayout
import website.sessions.core.design.SpotMapSpot
import website.sessions.core.design.SpotMapStageShape
import website.sessions.core.model.Id
import website.sessions.core.util.formatClockRange
import website.sessions.core.util.localizedFormatter

// What a press and hold on the booked session page shows ([website.sessions.core.design.Peekable]):
// each card's own content, larger — the place's map, the door code, what paid, the party's room,
// who leads it, the class itself. One family: a picture edge to edge on top (PeekMedia) when the
// card has one, then its words (PeekCaption) at one inset and one type scale. A tap on the card
// still opens what it opened. iPhone's `SessionPeeks.swift`.

/** The check-in place: its map, large, with the place's name and address. */
@Composable
internal fun CheckInPlacePeek(place: CheckInPlace) {
    val brand = LocalBrandTheme.current
    Column {
        if (place.latitude != null && place.longitude != null && !place.mapboxToken.isNullOrBlank()) {
            PeekMedia {
                coil.compose.AsyncImage(
                    model = website.sessions.buyer.ui.home.blocks.mapboxStaticMapUrl(
                        place.latitude,
                        place.longitude,
                        brand.accent.toArgb(),
                        brand.colorScheme == BrandColorScheme.Dark,
                        place.mapboxToken,
                    ),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(PEEK_MAP_ASPECT),
                )
            }
        }
        val name = place.name?.takeIf { it.isNotBlank() && it != place.address }
        PeekCaption(name ?: place.address.orEmpty(), place.address.takeIf { name != null })
    }
}

/** The map's shape in its peek: the static tile's own 2:1, cut a little taller. */
private const val PEEK_MAP_ASPECT = 1.6f

/** A place peek only when it has a map to show larger: otherwise it would repeat the card's own line. */
internal val CheckInPlace.showsPeek: Boolean
    get() = latitude != null && longitude != null && !mapboxToken.isNullOrBlank()

/** The door code at the size it is scanned at, on the card's wash; what it is and the spot under it. */
@Composable
internal fun CheckInCodePeek(management: BookingManagement) {
    val booking by management.vm.booking.collectAsState()
    val b = booking ?: return
    val url = b.checkInUrl(Deps.current.environment.host) ?: return
    val heading = stringResource(if (management.guests.isEmpty()) R.string.check_in_heading else R.string.check_in_heading_many)
    val spot = b.spotLabel?.let { "${stringResource(if (b.spotIsSeat) R.string.tickets_seat else R.string.manage_spot)} $it" }
    Column {
        PeekMedia(Modifier.padding(vertical = Spacing.xl)) {
            // The heading below names it; the code isn't read out twice.
            Box(Modifier.shadow(12.dp, RoundedCornerShape(20.dp), clip = false)) { CheckInQr(url, heading, b) }
        }
        PeekCaption(heading, spot)
    }
}

/**
 * What paid, whole: each method's card large with its full name (the chip cuts a long pass name
 * short), what it has left and the amount, on the card's wash; then the confirmation code large
 * enough to read out.
 */
@Composable
internal fun BookedPaymentPeek(lines: List<BookedPaymentChipLine>, code: String?) {
    val brand = LocalBrandTheme.current
    Column {
        if (lines.isNotEmpty()) {
            PeekMedia {
                Column(Modifier.fillMaxWidth().padding(PeekInset), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    lines.forEach { line -> PaymentPeekRow(line) }
                }
            }
        }
        code?.let { value ->
            Column(Modifier.fillMaxWidth().padding(PeekInset), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                PeekEyebrow(stringResource(R.string.booking_confirmation_code_eyebrow))
                Text(value, style = SessionsType.codeDigit, color = brand.surfacePrimaryText)
            }
        }
    }
}

@Composable
private fun PaymentPeekRow(line: BookedPaymentChipLine) {
    val brand = LocalBrandTheme.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Box(Modifier.width(64.dp), contentAlignment = Alignment.Center) {
            // The chip's own tiles, at the peek's size and in the same proportions.
            when (line.method) {
                BookedPaymentChipLine.Method.Pass -> ProductMiniCard(ProductCardKind.Pass, currentBusinessIssuer(), size = ProductMiniCardSize.Large)
                BookedPaymentChipLine.Method.Membership -> ProductMiniCard(ProductCardKind.Membership, currentBusinessIssuer(), size = ProductMiniCardSize.Large)
                BookedPaymentChipLine.Method.Card -> Box(Modifier.size(width = 64.dp, height = 40.dp).background(brand.surfacePrimaryText, RoundedCornerShape(8.dp)))
                BookedPaymentChipLine.Method.Later -> Box(Modifier.size(width = 64.dp, height = 40.dp).border(1.dp, brand.surfacePrimaryBorder, RoundedCornerShape(8.dp)))
                null -> Box(
                    Modifier.size(44.dp).background(brand.accent.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(22.dp))
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(line.label.resolve(), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            if (line.detail.isNotEmpty()) {
                Text(line.detail.map { it.resolve() }.joinToString(" · "), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
        }
        line.amount?.let { Text(it, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, softWrap = false) }
    }
}

/**
 * The party's room, large: [card] fills the peek edge to edge at the room's own shape across the
 * card's width, kept between a third of a screen and a square-ish card, so a wide room is cut
 * around the party rather than drawn small over an empty band.
 */
@Composable
internal fun BookedRoomPeek(
    spots: List<SpotMapSpot>,
    stage: SpotMapStageShape?,
    markings: List<SpotMapMarking>,
    card: @Composable (Dp) -> Unit,
) {
    val frame = remember(spots, stage, markings) { SpotMapPartyLayout.frame(spots, stage, markings.filter { it.isDrawn }) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val aspect = frame?.let { it.height / it.width.coerceAtLeast(1f) } ?: 0.75f
        card((maxWidth * aspect).coerceIn(240.dp, 360.dp))
    }
}

/**
 * Who leads it, as the instructor sheet opens (#6805's header): the photo beside their name and
 * role, the start of their bio, then their next few sessions on date tiles. Several people: a row
 * each.
 */
@Composable
internal fun StaffPeek(people: List<SessionStaffPerson>, zone: ZoneId, sessionId: Id?) {
    val brand = LocalBrandTheme.current
    val only = people.singleOrNull()
    Column(Modifier.fillMaxWidth().padding(PeekInset), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (only == null) {
            people.forEach { person -> StaffPeekHeader(person, 56.dp) }
            return@Column
        }
        StaffPeekHeader(only, 56.dp)
        only.bio?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val upcoming = only.upcoming.filter { it.id != sessionId }.take(STAFF_PEEK_ROWS)
        if (upcoming.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PeekEyebrow(stringResource(R.string.session_staff_upcoming))
                Column(Modifier.clip(brand.radii.cardShape).background(brand.surfacePrimaryText.copy(alpha = 0.05f))) {
                    upcoming.forEachIndexed { index, ref ->
                        StaffPeekRow(ref, zone)
                        if (index < upcoming.lastIndex) {
                            Box(
                                Modifier
                                    .padding(start = Spacing.md + TileSize + Spacing.md)
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(brand.surfacePrimaryText.copy(alpha = 0.12f)),
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val STAFF_PEEK_ROWS = 3

/** The photo beside the name and role: the instructor sheet's resource header, expanded. */
@Composable
private fun StaffPeekHeader(person: SessionStaffPerson, size: Dp) {
    val brand = LocalBrandTheme.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Avatar(imageUrl = person.imageUrl, initials = person.initials, diameter = size, colorSeed = person.name)
        Column(Modifier.weight(1f, fill = false)) {
            Text(
                person.name,
                style = SessionsType.pageTitle.copy(fontSize = SessionsType.pageTitle.fontSize * 0.85f),
                color = brand.surfacePrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            person.role?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1)
            }
        }
    }
}

/** One of their next sessions: the date tile, the title over the time. */
@Composable
private fun StaffPeekRow(ref: StaffSessionRef, zone: ZoneId) {
    val brand = LocalBrandTheme.current
    val locale = LocalConfiguration.current.locales[0]
    val times = remember(ref.startAt, ref.endAt, zone, locale) { formatClockRange(ref.startAt, ref.endAt, zone, locale) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        DateTile(ref.startAt, zone)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(ref.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(times, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1)
        }
    }
}

/**
 * The class itself, as About this class opens it: its photo across the top, its title and when,
 * and the description's opening lines. No label: the photo and the title say what it is.
 */
@Composable
internal fun SessionAboutPeek(title: String, whenLine: String?, description: String?, coverUrl: String? = null) {
    val brand = LocalBrandTheme.current
    Column {
        coverUrl?.let { url ->
            PeekMedia {
                coil.compose.AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(176.dp),
                )
            }
        }
        PeekCaption(title, whenLine) {
            description?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(Spacing.sm))
                Text(it, style = SessionsType.rowTitle.copy(fontWeight = FontWeight.Normal), color = brand.surfacePrimaryText, maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
