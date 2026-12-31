package website.sessions.buyer.ui.account

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import website.sessions.buyer.R
import website.sessions.buyer.data.AccountBooking
import website.sessions.buyer.data.ChallengeItem
import website.sessions.buyer.data.Purchase
import website.sessions.buyer.ui.util.openMaps
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.PeekAction
import website.sessions.core.design.PeekCaption
import website.sessions.core.design.PeekInset
import website.sessions.core.design.PeekMedia
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProgressRing
import website.sessions.core.design.SessionCoverArt
import website.sessions.core.design.SessionCoverImage
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.util.DateFormatters
import website.sessions.core.util.Money
import website.sessions.core.util.formatClockRange
import website.sessions.core.util.listedNames
import website.sessions.core.util.localizedFormatter
import website.sessions.core.util.stringsLocale

// What a press and hold on the viewer's own rows shows ([website.sessions.core.design.Peekable]):
// a booking's session, a pass's card, a challenge's progress — larger, in the booked page's peek
// family (SessionPeeks.kt): a picture edge to edge on top when there is one, then its words. The
// peek's choices sit under it: the tap's own destination first, then where the thing leads. A tap
// on the row still opens what it did. iPhone's `BookingRowPeek.swift` and `PurchasePeek.swift`.

/** What a booking row knows of its session, for its peek. Built from the row's own fields: nothing is fetched. */
@Immutable
data class BookingPeekContent(
    val title: String,
    val startAt: Instant?,
    val endAt: Instant? = null,
    /** Who the booking is with, over the title, in an app that spans businesses (Go); null inside one. */
    val businessName: String? = null,
    val locationName: String? = null,
    val locationAddress: String? = null,
    val instructors: List<String> = emptyList(),
    val cover: SessionCoverImage? = null,
    /** A waitlist place, an offer or a check-in, under the title. A plain confirmed place says nothing. */
    val status: Pair<String, StatusTone>? = null,
    val description: String? = null,
) {
    /** The place the row names, its address the one maps search by. */
    val place: String? get() = locationName?.takeIf { it.isNotBlank() } ?: locationAddress?.takeIf { it.isNotBlank() }
}

/** An account booking's peek, its tag the row's own. */
internal fun AccountBooking.peekContent(status: Pair<String, StatusTone>?, businessName: String? = null) = BookingPeekContent(
    title = title,
    startAt = startAt,
    endAt = endAt,
    businessName = businessName,
    locationName = locationName,
    locationAddress = locationAddress,
    instructors = instructors.map { it.name },
    cover = cover,
    status = status,
    description = description,
)

/** The booked session, larger: its cover across the top, who it's with, the title and when, then where, who leads it and the opening lines of what it is. */
@Composable
fun BookingRowPeek(content: BookingPeekContent, zone: ZoneId = ZoneId.systemDefault()) {
    val brand = LocalBrandTheme.current
    val locale = stringsLocale()
    val whenText = remember(content.startAt, content.endAt, zone, locale) {
        content.startAt?.let { start ->
            "${localizedFormatter("MMMEd", zone, locale).format(start)} · ${formatClockRange(start, content.endAt, zone, locale)}"
        }
    }
    Column {
        content.cover?.let { cover ->
            PeekMedia { SessionCoverArt(cover, Modifier.fillMaxWidth().height(PeekCoverHeight)) }
        }
        PeekCaption(content.title, whenText, eyebrow = content.businessName) {
            Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                content.status?.let { (label, tone) ->
                    Box(Modifier.padding(bottom = Spacing.xs)) { StatusBadge(label, tone) }
                }
                content.place?.let { PeekLine(Icons.Outlined.Place, it) }
                if (content.instructors.isNotEmpty()) PeekLine(Icons.Outlined.Person, listedNames(content.instructors))
                content.description?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = SessionsType.rowSubtitle,
                        color = brand.surfacePrimaryText,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                }
            }
        }
    }
}

/** A peek's cover band: the booked page's About peek height. */
private val PeekCoverHeight = 176.dp

/** One subdued line of a peek, behind its glyph. */
@Composable
private fun PeekLine(icon: ImageVector, text: String) {
    val brand = LocalBrandTheme.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Icon(icon, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(18.dp))
        Text(text, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A booking peek's choices: View session (the row's tap) first; then, where the app spans
 * businesses, the business's page and the account there; then the way to the door — Open in Maps
 * and Copy address — when the row knows the place.
 */
@Composable
fun bookingPeekActions(
    content: BookingPeekContent,
    onOpen: (() -> Unit)?,
    onOpenBusiness: (() -> Unit)? = null,
    onOpenAccount: (() -> Unit)? = null,
): List<PeekAction> {
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val view = stringResource(R.string.acct_peek_view_session)
    val business = content.businessName?.let { stringResource(R.string.acct_peek_open_business, it) }
        ?: stringResource(R.string.acct_peek_business_page)
    val account = stringResource(R.string.acct_peek_your_account)
    val maps = stringResource(R.string.homeblocks_location_open_in_maps)
    val copy = stringResource(R.string.session_copy_address)
    val copied = stringResource(R.string.session_address_copied)
    return buildList {
        onOpen?.let { add(PeekAction(view, Icons.Outlined.CalendarMonth, onClick = it)) }
        onOpenBusiness?.let { add(PeekAction(business, Icons.Outlined.Storefront, onClick = it)) }
        onOpenAccount?.let { add(PeekAction(account, Icons.Outlined.AccountCircle, onClick = it)) }
        content.place?.let { place ->
            add(PeekAction(maps, Icons.Outlined.Map) { openMaps(context, null, null, content.locationAddress?.takeIf { it.isNotBlank() } ?: place) })
            content.locationAddress?.takeIf { it.isNotBlank() }?.let { address ->
                add(
                    PeekAction(copy, Icons.Outlined.ContentCopy) {
                        val text = content.locationName?.takeIf { it.isNotBlank() && it != address }?.let { "$it, $address" } ?: address
                        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(copy, text))
                        toasts.show(copied)
                    },
                )
            }
        }
    }
}

/**
 * What a pass, membership or gift card is, whole: its card at full size on the peek's wash, then
 * its name with what it has left, when it renews or ends (or its billing problem), and anything
 * still owed. iPhone's `PurchasePeek`.
 */
@Composable
internal fun PurchasePeek(purchase: Purchase, zone: DateFormatters, currency: String) {
    val brand = LocalBrandTheme.current
    // The row's own line: sessions left, Unlimited or sessions used for a pass with no count, or a gift card's balance.
    val left = entitlementLine(purchase)
    val issue = purchase.billingIssueReason?.takeIf { it.isNotBlank() }
    val date = renewalLine(purchase, zone)
        ?: purchase.purchasedAt?.let { stringResource(R.string.account_purchased_on, zone.mediumDate(it)) }
    Column {
        // The wash runs edge to edge, as every peek's picture does; the card sits inset on it.
        PeekMedia { Box(Modifier.padding(PeekInset)) { PurchaseWalletCard(purchase, zone, currency) } }
        PeekCaption(purchase.name, left) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                when {
                    issue != null -> Text(issue, style = SessionsType.rowSubtitle, color = brand.critical)
                    date != null -> Text(date, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                }
                purchase.balanceDueSubunits?.takeIf { it > 0 }?.let { due ->
                    Text(
                        stringResource(R.string.acct_balance_due, Money.format(due, currency)),
                        style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                        color = brand.warning,
                    )
                }
            }
        }
    }
}

/**
 * A purchase peek's choices: View details (the row's tap) first; Book, for a pass or membership
 * that can still book, where the screen has one schedule to open; Copy code for a gift card.
 */
@Composable
internal fun purchasePeekActions(purchase: Purchase, onOpen: () -> Unit, onBook: (() -> Unit)?): List<PeekAction> {
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val details = stringResource(R.string.acct_peek_view_details)
    val book = stringResource(R.string.home_account_book)
    val copyCode = stringResource(R.string.account_gift_card_copy_code)
    val codeLabel = stringResource(R.string.checkout_gift_card_code)
    val copied = stringResource(R.string.acct_common_copied)
    val code = purchase.giftCardCode?.trim()?.takeIf { it.isNotEmpty() && purchase.cardKind == ProductCardKind.GiftCard }
    return buildList {
        add(PeekAction(details, Icons.Outlined.Info, onClick = onOpen))
        if (onBook != null && purchase.canBook) add(PeekAction(book, Icons.Outlined.CalendarMonth, onClick = onBook))
        code?.let {
            add(
                PeekAction(copyCode, Icons.Outlined.ContentCopy) {
                    copySensitive(context, codeLabel, it)
                    toasts.show(copied)
                },
            )
        }
    }
}

/** A pass or membership still live with something left to book with. */
private val Purchase.canBook: Boolean
    get() = cardKind != ProductCardKind.GiftCard &&
        status.lowercase() in setOf("active", "trialing") &&
        (sessionsRemaining == null || sessionsRemaining > 0)

/**
 * A gift card's code on the clipboard, marked sensitive — whoever holds it can spend it — so
 * Android 13+ keeps it out of the clipboard preview, as the purchase sheet's copy button does.
 */
private fun copySensitive(context: Context, label: String, text: String) {
    val clip = ClipData.newPlainText(label, text).apply {
        description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}

/** A challenge, larger: its dates, name and what it asks, then a large ring of how far along the viewer is. iPhone's `ChallengePeek`. */
@Composable
internal fun ChallengePeek(item: ChallengeItem) {
    val brand = LocalBrandTheme.current
    val locale = stringsLocale()
    val dates = remember(item.startAt, item.endAt, locale) {
        val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).withZone(ZoneId.systemDefault())
        listOfNotNull(item.startAt?.let(format::format), item.endAt?.let(format::format)).joinToString(" – ").takeIf { it.isNotEmpty() }
    }
    val fraction = item.progress?.fraction ?: 0f
    val completed = item.progress?.completed ?: 0
    Column {
        PeekMedia(Modifier.padding(vertical = Spacing.xl)) {
            ProgressRing(
                fraction = fraction,
                diameter = 128.dp,
                strokeWidth = 12.dp,
                center = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(R.string.account_challenge_percent, (fraction.coerceIn(0f, 1f) * 100).toInt()),
                            style = SessionsType.numberLarge,
                            color = brand.surfacePrimaryText,
                        )
                        Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(18.dp))
                    }
                },
            )
        }
        PeekCaption(item.name, stringResource(R.string.account_challenge_progress, completed, item.goalSessionCount), eyebrow = dates) {
            item.description?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryText,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
            }
        }
    }
}

/**
 * A press and hold on a row whose choices live behind its ⋮ opens that same menu, as a long press
 * on a list item does across Android, with the long-press tick — where a larger look would only
 * repeat the row (a family member, a saved card, an alert). A tap is left to the row.
 */
@Composable
internal fun Modifier.holdOpensMenu(enabled: Boolean = true, onHold: () -> Unit): Modifier {
    if (!enabled) return this
    val haptics = LocalHapticFeedback.current
    return this.pointerInput(onHold) {
        detectTapGestures(
            onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onHold()
            },
        )
    }
}
