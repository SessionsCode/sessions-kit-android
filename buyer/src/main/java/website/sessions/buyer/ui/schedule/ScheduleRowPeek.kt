package website.sessions.buyer.ui.schedule

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.ui.util.openMaps
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.PeekAction
import website.sessions.core.design.PeekCaption
import website.sessions.core.design.PeekMedia
import website.sessions.core.design.SessionCoverArt
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.listedNames

// What a press and hold on a schedule row shows ([website.sessions.core.design.Peekable]): the
// row's session larger, in the booked page's peek family — its cover edge to edge on top, then the
// class's name over its title, the day and times on the business's clock, the row's state, who
// leads it, where, and the description's opening lines. Under it, the tap's own Open (View booking
// on a place the viewer holds), then the class's other dates and its instructors' sessions on this
// schedule, then the way to the door. A tap still opens the session. iPhone's `ListPeeks.swift`.

/** A schedule row's session, larger. */
@Composable
internal fun ScheduleSessionPeek(session: ScheduleSession, formatters: DateFormatters) {
    val brand = LocalBrandTheme.current
    val tag = rowStateBadge(session.viewerBooking, session.room, session.holding)
    Column {
        session.cover?.let { cover ->
            PeekMedia {
                SessionCoverArt(cover, Modifier.fillMaxWidth().height(176.dp))
            }
        }
        // The class it's a date of, when its title says something else.
        val eyebrow = session.activityName?.takeIf { it.isNotBlank() && !it.equals(session.title, ignoreCase = true) }
        val whenLine = "${formatters.shortDay(session.startAt)} · ${formatters.timeRange(session.startAt, session.endAt)}"
        PeekCaption(session.title, whenLine, eyebrow = eyebrow) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Spacer(Modifier.height(Spacing.xs))
                tag?.let { StatusBadge(it.label, it.tone, it.icon, singleLine = true) }
                if (session.instructors.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Row {
                            session.instructors.take(3).forEachIndexed { index, person ->
                                Avatar(
                                    person.imageUrl,
                                    person.initials,
                                    diameter = 24.dp,
                                    modifier = Modifier.offset(x = (-6 * index).dp),
                                )
                            }
                        }
                        Text(
                            listedNames(session.instructors.map { it.name }, narrow = true),
                            style = SessionsType.rowSubtitle,
                            color = brand.surfacePrimaryTextSubdued,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                session.locationName?.takeIf { it.isNotBlank() }?.let { place ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        // The pin centred in the avatars' column, so place lines up with the names.
                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Place, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(20.dp))
                        }
                        Text(place, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                session.description?.takeIf { it.isNotBlank() }?.let {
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
}

/**
 * A schedule row's choices under its peek: the tap's own [onOpen]; then, when given, the class's
 * other dates ([onMoreOf], the session page's "More dates for …") and one instructor's sessions
 * ([onMoreFrom], "More from …"); then Open in Maps and Copy address when the row knows an address.
 */
@Composable
internal fun scheduleSessionPeekActions(
    session: ScheduleSession,
    onOpen: () -> Unit,
    onMoreOf: (() -> Unit)?,
    onMoreFrom: ((String) -> Unit)?,
): List<PeekAction> {
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val booked = session.isViewerBooked
    val openLabel = stringResource(if (booked) R.string.showtimes_view_booking else R.string.buyer_peek_open)
    val activity = session.activityName?.takeIf { it.isNotBlank() } ?: session.title
    val moreOfLabel = stringResource(R.string.session_more_of, activity)
    val moreFromLabels = session.instructors.take(3).map { it.name to stringResource(R.string.session_more_from, it.name) }
    val mapsLabel = stringResource(R.string.homeblocks_location_open_in_maps)
    val copyLabel = stringResource(R.string.session_copy_address)
    val copiedMessage = stringResource(R.string.session_address_copied)
    return buildList {
        add(PeekAction(openLabel, if (booked) Icons.Outlined.ConfirmationNumber else Icons.Outlined.NorthEast, onClick = onOpen))
        onMoreOf?.let { add(PeekAction(moreOfLabel, Icons.Outlined.CalendarMonth, onClick = it)) }
        onMoreFrom?.let { moreFrom ->
            moreFromLabels.forEach { (name, label) -> add(PeekAction(label, Icons.Outlined.Person) { moreFrom(name) }) }
        }
        // Directions only to a place with an address: an online session or a bare name has none.
        val name = session.locationName?.takeIf { it.isNotBlank() }
        val address = session.locationAddress?.takeIf { it.isNotBlank() }
        if (name != null && address != null) {
            add(PeekAction(mapsLabel, Icons.Outlined.Map) { openMaps(context, null, null, address) })
            add(
                PeekAction(copyLabel, Icons.Outlined.ContentCopy) {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(ClipData.newPlainText(copyLabel, "$name, $address"))
                    toasts.show(copiedMessage)
                },
            )
        }
    }
}
