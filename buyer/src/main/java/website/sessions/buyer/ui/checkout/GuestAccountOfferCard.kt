package website.sessions.buyer.ui.checkout

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.CompletedGuest
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.GuestAccountOffer
import website.sessions.buyer.data.absoluteAssetUrl
import website.sessions.core.design.AccountConnectionMedallion
import website.sessions.core.design.SessionsInviteCard
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit

/** What the guest just did, which decides what the account offer says it's for. */
enum class GuestAccountOfferKind(@StringRes val body: Int) {
    /** A product bought: the web's `products.modal.createAccountOffer.body`. */
    Purchase(R.string.guest_account_offer_purchase_body),
    /** A place or appointment booked: `sessionSheet.createAccountOffer.body`. */
    Booking(R.string.guest_account_offer_booking_body),
    /** A place in line, not a booking yet, and it says so: `bodyWaitlist`. */
    Waitlist(R.string.guest_account_offer_waitlist_body),
}

/**
 * The account a guest can make, on the confirmation of an order they placed
 * signed out ([guest], from [CompletedGuest.of]): the web's
 * `CreateAccountOffer`, an invite card led by the business they paid with the
 * Sessions badge on its corner. One tap sends a code to the address they paid
 * with and opens the sign-in sheet on its code step ([GuestAccountOffer]); the
 * strip spins while the code is on its way. It folds away once the viewer is
 * signed in, and draws nothing for an order placed signed in.
 */
@Composable
fun GuestAccountOfferCard(
    guest: CompletedGuest?,
    kind: GuestAccountOfferKind,
    businessName: String?,
    businessIconUrl: String?,
    modifier: Modifier = Modifier,
) {
    val container = Deps.current
    val phase by container.session.phase.collectAsState()
    val scope = rememberCoroutineScope()
    val offer = remember(container) {
        GuestAccountOffer(scope, send = container.authClient::createAccount, requestSignIn = { container.session.requestSignIn(it) })
    }
    val busy by offer.busy.collectAsState()
    // A host-relative mark (`/assets/…`) drawn here and on the sign-in sheet it opens.
    val iconUrl = businessIconUrl?.takeIf { it.isNotBlank() }?.let { absoluteAssetUrl(container.origin, it) }
    val shows = GuestAccountOffer.shows(guest, signedIn = phase is AppPhase.SignedIn)
    // The guest the card last offered to, so it can fold away with its words in place.
    var shown by remember { mutableStateOf(guest) }
    if (guest != null) shown = guest
    AnimatedVisibility(visible = shows, modifier = modifier, enter = sessionsEnter(), exit = sessionsExit()) {
        val current = shown ?: return@AnimatedVisibility
        SessionsInviteCard(
            heading = stringResource(R.string.guest_account_offer_heading),
            description = stringResource(kind.body),
            actionLabel = stringResource(R.string.guest_account_offer_action),
            loading = busy,
            onAction = { offer.start(current, businessName, iconUrl) },
        ) {
            AccountConnectionMedallion(businessName.orEmpty(), iconUrl)
        }
    }
}
