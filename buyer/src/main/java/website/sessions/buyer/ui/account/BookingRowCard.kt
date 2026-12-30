package website.sessions.buyer.ui.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.core.design.Avatar
import website.sessions.core.design.BookingPeopleLead
import website.sessions.core.design.BookingSummaryPerson
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.initials
import website.sessions.core.util.localizedFormatter
import website.sessions.core.util.stringsLocale
import java.time.Instant
import java.time.ZoneId

/** The business a [BookingRowCard] names: its mark rides the staff's photos, or leads alone. */
@Immutable
data class BookingRowBusiness(val name: String, val iconUrl: String?)

/** The thumbnail a [BookingRowCard] leads with. */
val BookingRowThumbnailSize = 52.dp

/**
 * One of the viewer's bookings in a list or under a calendar's day — Go's
 * Schedule and the white label's My sessions draw this one card, the twin of
 * swift-core's `BookingRowCard`. Tight: the [staff]'s photos (with the
 * [business]'s small mark on their corner) or else the business's mark leading,
 * the title on up to two lines, one line of when and one of "staff ·
 * business · place", and a [status] badge only for a state that needs attention (a
 * waitlist, an offer) — never for a plain confirmed booking.
 */
@Composable
fun BookingRowCard(
    title: String,
    startAt: Instant?,
    locationName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    status: Pair<String, StatusTone>? = null,
    business: BookingRowBusiness? = null,
    /**
     * The business whose mark rides the staff's photos (or leads alone). [business] by default; a
     * single-business app passes its own here without naming it in the text.
     */
    mark: BookingRowBusiness? = business,
    /** Who runs the session: their photos lead the row, the business's mark on the corner. */
    staff: List<BookingSummaryPerson> = emptyList(),
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val brand = LocalBrandTheme.current
    val locale = stringsLocale()
    val format = remember(zone, locale) { localizedFormatter("MMMEdjmm", zone, locale) }
    SessionsCard(modifier.fillMaxWidth().clip(brand.radii.cardShape).clickable(onClick = onClick), padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Leading(staff, mark)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                startAt?.let {
                    Text(format.format(it), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1)
                }
                // Who and where: the lead staff member by name (their face leads the
                // row), then the business and its place. Each named once: a business
                // whose one location shares its name reads "Harbour Yoga Downtown", not
                // "Harbour Yoga Downtown · Harbour Yoga Downtown".
                val place = listOfNotNull(staffLine(staff), business?.name, locationName)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .joinToString(" · ")
                if (place.isNotEmpty()) {
                    Text(
                        place,
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryTextSubdued,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            status?.let { (label, tone) -> StatusBadge(label, tone) }
        }
    }
}

/** The lead staff member's name, "+N" when more run it — swift-core's `BookingRowCard.staffLine`. */
internal fun staffLine(staff: List<BookingSummaryPerson>): String? {
    val first = staff.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: return null
    return if (staff.size > 1) "$first +${staff.size - 1}" else first
}

/**
 * Who the booking is with: the staff's photos with the business's mark on the corner, else the
 * mark alone — the booking summary card's lead, never the class's photo. Without a business (a
 * caller that names none) the staff stand alone.
 */
@Composable
private fun Leading(staff: List<BookingSummaryPerson>, business: BookingRowBusiness?) {
    when {
        business != null -> BookingPeopleLead(staff, business.name, business.iconUrl, square = true)
        staff.isNotEmpty() -> Avatar(
            staff.first().imageUrl,
            initials(staff.first().name),
            modifier = Modifier.clearAndSetSemantics {},
            diameter = BookingRowThumbnailSize,
            thumbHash = staff.first().thumbHash,
            colorSeed = staff.first().name,
        )
    }
}
