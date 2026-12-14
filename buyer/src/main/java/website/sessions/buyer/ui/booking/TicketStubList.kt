package website.sessions.buyer.ui.booking

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import website.sessions.buyer.R
import website.sessions.buyer.data.ManagedBooking
import website.sessions.buyer.data.ManagedTicket
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.PartyPlaces
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.initials

/** How many stubs to list before "Show all N tickets" stands in for the rest, as the web's. */
private const val TICKET_STUBS_VISIBLE = 3

/**
 * Seated tickets by row then seat, the numbers in a label compared as numbers ("R9" before "R10",
 * [PartyPlaces.compare]), ahead of the unseated ones by type — the web's `orderTickets`, which
 * numbers a wallet pass by. A stable sort keeps tickets alike in the order they were read.
 */
internal val TicketSeatOrder = Comparator<ManagedTicket> { l, r ->
    val lSeated = l.rowLabel != null && l.seatLabel != null
    val rSeated = r.rowLabel != null && r.seatLabel != null
    when {
        lSeated && rSeated ->
            PartyPlaces.compare(l.rowLabel!!, r.rowLabel!!).takeIf { it != 0 } ?: PartyPlaces.compare(l.seatLabel!!, r.seatLabel!!)
        lSeated -> -1
        rSeated -> 1
        else -> PartyPlaces.compare(l.typeName.orEmpty(), r.typeName.orEmpty())
    }
}

/** The stub's width past the tear, the notches' radius, and the card's corners. */
private val StubWidth = 68.dp
private val NotchRadius = 5.dp

/** A stub's height at the default font scale (band, headline, type line, padding), as the shots measure it. */
private val StubHeight = 84.dp

/** Material's minimum touch target, for "Show all N tickets". */
private val ShowAllHeight = 48.dp

/** How far the link's target reaches up into the gap under the last stub, so its words sit close under it. */
private val ShowAllOverlap = (-14).dp

/** And how much of the target's lower half it lends to the step below, so the words sit close to it too. */
private val ShowAllTrail = 8.dp

/**
 * A ticket order's tickets on the booked timeline's door step, one stub a ticket — the web's
 * `TicketStubList`, iPhone's `TicketStubList`. Each row reads like the top of a printed ticket: the
 * business across the head, the row and seat as the headline, the type under it; then a torn edge,
 * and a code glyph on the stub that says what a tap does — open that ticket full size, in the sheet
 * of all of them. Past three, "Show all N tickets" stands in for the rest.
 *
 * Draws only for a booking whose tickets are stubs ([ManagedBooking.showsTicketStubs]).
 */
@Composable
fun TicketStubList(management: BookingManagement) {
    val booking by management.vm.booking.collectAsState()
    val b = booking ?: return
    if (!b.showsTicketStubs) return
    val brand = LocalBrandTheme.current
    // Row by row, seat by seat ("C4, C5, C6"), as the web lists them; an unseated ticket keeps its place.
    val tickets = b.tickets.sortedWith(TicketSeatOrder)
    val visible = tickets.take(TICKET_STUBS_VISIBLE)
    val open = { ticket: ManagedTicket ->
        management.openingTicketId = ticket.id
        management.sheet = BookingSheet.Tickets
    }
    // A ticket's proportions, not the column's, as the web holds them.
    Column(Modifier.widthIn(max = 448.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        visible.forEachIndexed { index, ticket ->
            TicketStubRow(ticket, position = index + 1, total = tickets.size, booking = b) { open(ticket) }
        }
        if (tickets.size > visible.size) {
            // "Show all 5 tickets ›": a compact link hugging its words, set close under the last stub so it
            // reads as the stack's own; its 48dp target reaches up into the gap rather than pushing the step down.
            Row(
                Modifier
                    .reachUp(ShowAllOverlap, trimBottom = ShowAllTrail)
                    .heightIn(min = ShowAllHeight)
                    .clip(RoundedCornerShape(brand.radii.sm))
                    .clickable(role = Role.Button) { open(tickets.first()) }
                    .padding(start = 2.dp, end = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    pluralStringResource(R.plurals.tickets_show_all, tickets.size, tickets.size),
                    // Subdued, as every "See more" is: the stubs are the news, this only says there are more.
                    style = SessionsType.caption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = brand.surfacePrimaryTextSubdued,
                )
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * The stubs' footprint while a booking just made is read back: [count] rows (at most three) of the
 * stub's height, so the door step doesn't grow under the buyer when the tickets land.
 */
@Composable
fun TicketStubListSkeleton(count: Int) {
    val brand = LocalBrandTheme.current
    Column(Modifier.widthIn(max = 448.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        repeat(count.coerceIn(1, TICKET_STUBS_VISIBLE)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(StubHeight)
                    .clip(RoundedCornerShape(brand.radii.lg))
                    .background(brand.surfacePrimaryText.copy(alpha = 0.06f)),
            )
        }
        // The "Show all N tickets" link the list adds past three, reaching up into the gap as it does.
        if (count > TICKET_STUBS_VISIBLE) Spacer(Modifier.height(ShowAllHeight + ShowAllOverlap - ShowAllTrail))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TicketStubRow(ticket: ManagedTicket, position: Int, total: Int, booking: ManagedBooking, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    val accent = brand.accent
    val ink = brand.accentOn
    val subdued = ink.copy(alpha = 0.82f)
    // The brand's large radius, as the web's pass takes `--_qui-radius-lg`: a brand that squares its
    // corners squares its tickets too.
    val outline = remember(brand.radii.lg) { TicketStubOutline(brand.radii.lg) }
    val openLabel = stringResource(R.string.tickets_open_ticket, position, total)
    val seated = ticket.rowLabel != null && ticket.seatLabel != null
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .heightIn(min = 72.dp)
            // The shadow follows the cut edge into each notch.
            .shadow(1.dp, outline, clip = false, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.22f))
            .clip(outline)
            // The row reads its own words (Row C, Seat 4, Adult, Checked in); the action says which ticket opens.
            .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onClick),
    ) {
        // The face: three lines on the accent's gradient, lit from the upper-left.
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(
                    Brush.linearGradient(
                        0f to lerp(accent, Color.White, 0.14f),
                        0.48f to accent,
                        1f to lerp(accent, Color.Black, 0.2f),
                    ),
                )
                .background(Brush.linearGradient(0f to Color.White.copy(alpha = 0.16f), 0.6f to Color.Transparent))
                .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
        ) {
            // The business across the head; "Admits one" only where it fits beside the whole name — never
            // at the cost of truncating the name for words every ticket says.
            val band = SessionsType.caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            val name = booking.businessName.orEmpty().uppercase()
            val admits = stringResource(R.string.tickets_scan_hint).uppercase()
            // Compose has no `ViewThatFits`, and the timeline measures its rows' intrinsics, which a
            // `BoxWithConstraints` can't answer: [TicketBand] lays the three out itself, dropping "Admits one"
            // rather than ellipsizing the name.
            TicketBand(
                mark = { Avatar(imageUrl = booking.businessIconUrl, initials = initials(booking.businessName), diameter = 20.dp, rounded = true, brandFill = true) },
                name = { Text(name, style = band, color = subdued, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                admits = { Text(admits, style = band, color = subdued, maxLines = 1, softWrap = false) },
            )
            val headline = SessionsType.sectionTitle.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 23.sp)
            if (seated) {
                // On one line while it fits; at a large font scale the seat wraps under the row
                // rather than clipping the number shown at the door.
                FlowRow {
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(end = 12.dp)) {
                        SmallCaps(stringResource(R.string.tickets_row), subdued)
                        Text(ticket.rowLabel.orEmpty(), style = headline, color = ink, maxLines = 1, softWrap = false)
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        SmallCaps(stringResource(R.string.tickets_seat), subdued)
                        Text(ticket.seatLabel.orEmpty(), style = headline, color = ink, maxLines = 1, softWrap = false)
                    }
                }
            } else {
                // No seat to name: the type is the headline.
                Text(ticket.typeName ?: stringResource(R.string.tickets_ticket), style = headline, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // Under a seat, its type; without one, its place in the order, which tells one row from the next.
            val meta = if (seated) ticket.typeName else stringResource(R.string.tickets_position, position, total)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                meta?.let {
                    Text(it, style = SessionsType.caption.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium), color = subdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (ticket.checkedIn) {
                    Text(
                        stringResource(R.string.tickets_checked_in),
                        style = SessionsType.caption.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ink.copy(alpha = 0.18f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        // The tear, standing up, stopping just short of each notch.
        val tear = lerp(ink, accent, 0.45f)
        Canvas(Modifier.width(0.dp).fillMaxHeight().padding(vertical = NotchRadius + 3.dp)) {
            drawLine(
                tear,
                start = Offset(0f, 0f),
                end = Offset(0f, size.height),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            )
        }
        // The stub: a wash of the accent over the page's own ink, the code glyph and the chevron.
        Row(
            Modifier
                .width(StubWidth)
                .fillMaxHeight()
                // Opaque underneath the washes: the row's shadow is drawn beneath the whole outline, and a
                // see-through stub showed it as a dark rim along the stub's edge.
                .background(brand.surfacePrimaryBackground)
                .background(brand.surfacePrimaryText.copy(alpha = 0.05f))
                .background(accent.copy(alpha = 0.07f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .alpha(if (ticket.checkedIn) 0.35f else 1f)
                    // White like the code it stands for, whatever the brand: a code is always dark on white,
                    // ringed in a breath of the accent as the web's tile.
                    .shadow(1.dp, RoundedCornerShape(minOf(7.dp, brand.radii.sm)))
                    .background(Color.White, RoundedCornerShape(minOf(7.dp, brand.radii.sm)))
                    .border(1.dp, accent.copy(alpha = 0.18f), RoundedCornerShape(minOf(7.dp, brand.radii.sm))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.QrCode2, contentDescription = null, tint = Color(0xFF15141A), modifier = Modifier.size(18.dp))
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * The stub's head band: the business's [mark] and [name] at the start, and [admits] at the end only
 * when the whole name fits beside it — otherwise the name takes the line and [admits] isn't drawn.
 */
@Composable
private fun TicketBand(mark: @Composable () -> Unit, name: @Composable () -> Unit, admits: @Composable () -> Unit) {
    Layout(
        contents = listOf(mark, name, admits),
        modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp),
    ) { (markM, nameM, admitsM), constraints ->
        val gap = 6.dp.roundToPx()
        val wideGap = Spacing.sm.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val markP = markM.first().measure(loose)
        val admitsP = admitsM.first().measure(loose)
        val nameWhole = nameM.first().maxIntrinsicWidth(constraints.maxHeight)
        // Unbounded (an intrinsic query): as wide as everything on one line.
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else markP.width + gap + nameWhole + wideGap + admitsP.width
        val room = (width - markP.width - gap).coerceAtLeast(0)
        val fits = nameWhole + wideGap + admitsP.width <= room
        val nameP = nameM.first().measure(loose.copy(maxWidth = if (fits) nameWhole else room))
        val height = maxOf(markP.height, nameP.height, if (fits) admitsP.height else 0, constraints.minHeight)
        layout(width, height) {
            markP.placeRelative(0, (height - markP.height) / 2)
            nameP.placeRelative(markP.width + gap, (height - nameP.height) / 2)
            if (fits) admitsP.placeRelative(width - admitsP.width, (height - admitsP.height) / 2)
        }
    }
}

/**
 * Draws the content [by] higher (a negative Dp) and takes that much less height, as a negative top
 * margin would, and [trimBottom] less below it, as a negative bottom margin would.
 */
private fun Modifier.reachUp(by: Dp, trimBottom: Dp = 0.dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = by.roundToPx()
    val height = (placeable.height + shift - trimBottom.roundToPx()).coerceAtLeast(0)
    layout(placeable.width, height) { placeable.placeRelative(0, shift) }
}

@Composable
private fun SmallCaps(text: String, color: Color) {
    Text(
        text.uppercase(),
        style = SessionsType.caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp),
        color = color,
        modifier = Modifier.padding(end = 5.dp, bottom = 3.dp),
    )
}

/** The ticket's outline: a rounded card with a round bite out of its top and bottom edges at the tear. */
private class TicketStubOutline(private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cornerPx = with(density) { corner.toPx() }
        val radius = with(density) { NotchRadius.toPx() }
        val stub = with(density) { StubWidth.toPx() }
        val seam = if (layoutDirection == LayoutDirection.Ltr) size.width - stub else stub
        val card = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(cornerPx))) }
        val notches = Path().apply {
            addOval(Rect(Offset(seam, 0f), radius))
            addOval(Rect(Offset(seam, size.height), radius))
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, card, notches))
    }
}
