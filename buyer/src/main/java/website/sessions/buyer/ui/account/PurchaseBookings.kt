package website.sessions.buyer.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.data.EntitlementBooking
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.model.Id
import website.sessions.core.util.businessZone
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.util.formatShortDateTime

/**
 * Every booking a pass or membership paid for, on its purchase sheet: each session's name and when,
 * a guest's place naming the guest, and what didn't go ahead tagged — the web's purchase page's list
 * and iPhone's `PurchaseBookingsSection`. Nothing until there is one to list.
 */
@Composable
internal fun PurchaseBookingsSection(entitlementId: Id) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val zone = businessZone(LocalBusiness.current.chrome?.timezone)
    var bookings by remember(entitlementId) { mutableStateOf<List<EntitlementBooking>>(emptyList()) }
    LaunchedEffect(entitlementId) {
        bookings = try {
            container.account.entitlementBookings(entitlementId)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            emptyList()
        }
    }
    if (bookings.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            stringResource(R.string.purchase_bookings_heading),
            style = SessionsType.sectionTitle,
            color = brand.surfacePrimaryText,
            modifier = Modifier.semantics { heading() },
        )
        Column {
            bookings.forEachIndexed { index, booking ->
                if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                Row(
                    Modifier.fillMaxWidth().padding(vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            booking.title,
                            style = SessionsType.rowTitleStrong,
                            color = brand.surfacePrimaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val guest = booking.guestName?.let { name ->
                            if (name.isBlank()) stringResource(R.string.purchase_bookings_guest) else stringResource(R.string.purchase_bookings_guest_named, name)
                        }
                        val line = listOfNotNull(booking.startAt?.let { formatShortDateTime(it, zone) }, guest).joinToString(" · ")
                        if (line.isNotEmpty()) {
                            Text(line, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    // Only what didn't go ahead is tagged; a confirmed booking carries none.
                    when (booking.status) {
                        "cancelled" -> StatusBadge(stringResource(R.string.session_status_cancelled), StatusTone.Neutral)
                        "waitlisted" -> StatusBadge(stringResource(R.string.schedule_row_waitlisted), StatusTone.Neutral)
                        else -> Unit
                    }
                }
            }
        }
    }
}
