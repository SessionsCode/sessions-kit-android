package website.sessions.buyer.ui.showtimes

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import coil.compose.AsyncImage
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.model.Id
import website.sessions.core.util.Money
import website.sessions.buyer.R
import website.sessions.buyer.data.EventAction
import website.sessions.buyer.data.EventDateLine
import website.sessions.buyer.data.EventPresentation
import website.sessions.buyer.data.firstParagraph
import website.sessions.buyer.data.Production
import website.sessions.buyer.data.ShowtimeSummary
import java.time.ZoneId

/**
 * One event up front: an optional eyebrow, the name, its date line (or the next
 * of several, with "+N more dates"), venue, price and access features beside the
 * poster, then one primary action and the pitch's first paragraph full width
 * beneath both. A one-off showtime's action opens its session sheet, which holds
 * everything about the night; a run's "See dates" opens the production page. The poster is artwork, so it keeps its own 2:3 and is never
 * cropped; at a very large font scale it stacks above the facts so the name isn't
 * squeezed, and with no art the facts take the full width. Used by the
 * `featuredSession` and `featuredActivity` home blocks and by a showtimes block
 * holding one production.
 */
@Composable
fun FeaturedEventCard(
    production: Production,
    zone: ZoneId,
    currency: String,
    onOpenSession: (Id) -> Unit,
    onSeeDates: (Id) -> Unit,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    blurb: String? = null,
    /** A `featuredSession` block: its one showtime is the action, whatever else the run holds. */
    pinnedSession: Boolean = false,
    /** Sessions the viewer holds a place on: the night's action offers their tickets instead. */
    heldSessionIds: Set<Id> = emptySet(),
) {
    val brand = LocalBrandTheme.current
    val presentation = production.eventPresentation(pinnedSession, heldSessionIds)
    val showtime = presentation.showtime
    val pitch = firstParagraph(blurb) ?: firstParagraph(production.synopsis)
    val stacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE
    // The poster goes where the action does: the night's one screen, or the run's dates.
    val open = { eventAction(presentation.action, showtime, production, onOpenSession, onSeeDates) }
    SessionsCard(modifier.fillMaxWidth(), padding = Spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            val posterUrl = production.posterUrl
            when {
                posterUrl == null -> EventFacts(production, presentation, zone, currency, eyebrow)
                stacked -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    EventPoster(posterUrl, production.id, open, Modifier.fillMaxWidth(0.6f))
                    EventFacts(production, presentation, zone, currency, eyebrow)
                }
                else -> BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val posterWidth = max(maxWidth * 0.38f, 104.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.Top) {
                        EventPoster(posterUrl, production.id, open, Modifier.width(posterWidth))
                        EventFacts(production, presentation, zone, currency, eyebrow, Modifier.weight(1f))
                    }
                }
            }
            SessionsButton(eventActionLabel(presentation.action), onClick = open)
            pitch?.let {
                Text(
                    it,
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryText,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** At or above this font scale the poster stacks above the facts instead of sitting beside them. */
internal const val STACKED_FONT_SCALE = 1.5f

/** The poster at its own 2:3, whole: fitted, never cropped. */
@Composable
private fun EventPoster(url: String, productionId: Id, onOpen: () -> Unit, modifier: Modifier) {
    val brand = LocalBrandTheme.current
    val shape = RoundedCornerShape(brand.radii.md)
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(shape)
            .background(brand.accent.copy(alpha = 0.16f), shape)
            // A tap shortcut to where the action goes, kept out of TalkBack: the action is the accessible route.
            .pointerInput(productionId) { detectTapGestures { onOpen() } },
    )
}

/** Eyebrow, name, date line, "+N more dates", venue, price with availability, then access features. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventFacts(
    production: Production,
    presentation: EventPresentation,
    zone: ZoneId,
    currency: String,
    eyebrow: String?,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val showtime = presentation.showtime
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        eyebrow?.takeIf { it.isNotBlank() }?.let {
            Text(it.uppercase(), style = SessionsType.captionStrong, color = brand.accentText)
        }
        Text(
            production.name,
            style = SessionsType.sectionTitle,
            color = brand.surfacePrimaryText,
            modifier = Modifier.semantics { heading() },
        )
        showtime?.let {
            Text(EventDateLine.format(it.startAt, it.endAt, zone), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        }
        if (presentation.moreDates > 0) {
            Text(
                pluralStringResource(R.plurals.showtimes_more_dates, presentation.moreDates, presentation.moreDates),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
            )
        }
        production.venueName?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        }
        EventPriceRow(production, presentation, currency)
        // A single showtime carries its access features; the next of several leaves them to the production page.
        if (showtime != null && presentation.action != EventAction.SEE_DATES && showtime.accessibility.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                AccessibilityTags(showtime)
            }
        }
    }
}

/**
 * A one-off production's compact strip on a multi-production card: the date
 * line and its action, in place of the showtime rows.
 */
@Composable
internal fun OneOffEventRow(production: Production, zone: ZoneId, onOpenSession: (Id) -> Unit, onSeeDates: (Id) -> Unit) {
    val brand = LocalBrandTheme.current
    val presentation = production.eventPresentation()
    val showtime = presentation.showtime ?: return
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(
            EventDateLine.format(showtime.startAt, showtime.endAt, zone),
            style = SessionsType.rowTitleStrong,
            color = brand.surfacePrimaryText,
            modifier = Modifier.weight(1f),
        )
        SessionsButton(
            eventActionLabel(presentation.action),
            onClick = { eventAction(presentation.action, showtime, production, onOpenSession, onSeeDates) },
            variant = if (presentation.action == EventAction.VIEW_EVENT) ButtonVariant.Secondary else ButtonVariant.Primary,
            fullWidth = false,
        )
    }
}

/**
 * "Get tickets", "Book", "View event" (sold out — the sheet holds the waitlist) or "See dates"; "Show
 * tickets" or "View booking" for a night the viewer already holds.
 */
@Composable
internal fun eventActionLabel(action: EventAction): String = stringResource(
    when (action) {
        EventAction.GET_TICKETS -> R.string.showtimes_get_tickets
        EventAction.BOOK -> R.string.showtimes_book
        EventAction.VIEW_EVENT -> R.string.showtimes_view_event
        EventAction.SEE_DATES -> R.string.showtimes_see_dates
        EventAction.SHOW_TICKETS -> R.string.tickets_show_tickets
        EventAction.VIEW_BOOKING -> R.string.showtimes_view_booking
    },
)

internal fun eventAction(
    action: EventAction,
    showtime: ShowtimeSummary?,
    production: Production,
    onOpenSession: (Id) -> Unit,
    onSeeDates: (Id) -> Unit,
) {
    if (action != EventAction.SEE_DATES && showtime != null) onOpenSession(showtime.id) else onSeeDates(production.id)
}

/**
 * "From $38.87" (or "$41.00" when every ticket costs the same), with a single showtime's availability
 * ("3 seats left", "Sold out") as a neutral tag beside it; nothing when neither applies.
 */
@Composable
internal fun EventPriceRow(production: Production, presentation: EventPresentation, currency: String) {
    val brand = LocalBrandTheme.current
    val price = eventPriceLabel(production, currency)
    val availability = presentation.showtime?.takeIf { presentation.action != EventAction.SEE_DATES }?.let { availabilityLabel(it) }
    if (price == null && availability == null) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        price?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText) }
        availability?.let { StatusBadge(it, StatusTone.Neutral) }
    }
}

@Composable
internal fun eventPriceLabel(production: Production, currency: String): String? {
    val price = production.price ?: return null
    val amount = Money.formatOrFree(price.cents, stringResource(R.string.common_free), currency)
    return when {
        price.setSize != null -> stringResource(R.string.showtimes_price_each_in_group, amount, price.setSize)
        price.from -> stringResource(R.string.showtimes_price_from, amount)
        else -> amount
    }
}
