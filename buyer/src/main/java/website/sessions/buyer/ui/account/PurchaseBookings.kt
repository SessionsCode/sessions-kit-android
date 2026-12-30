package website.sessions.buyer.ui.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import kotlinx.coroutines.launch
import website.sessions.buyer.data.EntitlementBookingsPage
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.model.Id
import java.time.ZoneId
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.util.formatShortDateTime
import website.sessions.core.util.stringsLocale

/**
 * Opens a session's page by its id, with its title for the bar before it loads: what a purchase
 * sheet's booking row does on tap. Provided by the screens that host purchase sheets (the account,
 * its Purchases, a business's account parts, a session's page), each from its own `NavController`;
 * null leaves the rows as plain text.
 */
val LocalOpenSession = compositionLocalOf<((id: Id, title: String) -> Unit)?> { null }

/**
 * Every booking a pass or membership paid for, on its purchase sheet, newest first and a page at a
 * time: each session's name and when, a guest's place naming the guest, what didn't go ahead
 * tagged, and each row opening its session — the web's purchase page's list and iPhone's
 * `PurchaseBookingsSection`. Nothing until there is one to list.
 */
@Composable
internal fun PurchaseBookingsSection(entitlementId: Id) {
    val container = Deps.current
    val brand = LocalBrandTheme.current
    // The bookings' rows read on the device's clock, as every session row does.
    val zone = ZoneId.systemDefault()
    val openSession = LocalOpenSession.current
    val scope = rememberCoroutineScope()
    var page by remember(entitlementId) { mutableStateOf(EntitlementBookingsPage()) }
    var loadingMore by remember(entitlementId) { mutableStateOf(false) }
    LaunchedEffect(entitlementId) {
        page = try {
            container.account.entitlementBookings(entitlementId)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            EntitlementBookingsPage()
        }
    }
    val bookings = page.bookings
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
                val sessionId = booking.sessionId
                val opens = openSession != null && sessionId != null
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (opens) {
                                Modifier.clickable(role = Role.Button) { openSession?.invoke(sessionId!!, booking.title) }
                            } else {
                                Modifier
                            },
                        )
                        .padding(vertical = Spacing.sm),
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
                        val locale = stringsLocale()
                        val line = listOfNotNull(booking.startAt?.let { formatShortDateTime(it, zone, locale) }, guest).joinToString(" · ")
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
                    if (opens) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = brand.surfacePrimaryTextSubdued,
                        )
                    }
                }
            }
        }
        if (page.hasMore) {
            SessionsButton(
                text = stringResource(R.string.purchase_bookings_show_more),
                variant = ButtonVariant.Secondary,
                loading = loadingMore,
                onClick = {
                    if (loadingMore) return@SessionsButton
                    loadingMore = true
                    scope.launch {
                        try {
                            page = page.appending(container.account.entitlementBookings(entitlementId, page.nextCursor))
                        } catch (e: Exception) {
                            // The button stays, to try again.
                            e.rethrowIfCancellation()
                        } finally {
                            loadingMore = false
                        }
                    }
                },
            )
        }
    }
}
