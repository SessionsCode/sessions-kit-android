package website.sessions.buyer.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.data.GuestBuyer
import website.sessions.core.graphql.OperationError
import website.sessions.core.util.UiText
import website.sessions.core.util.orUiText
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.util.toUiText

/**
 * Who checked out as a guest: the address and name they typed, snapshotted as
 * the order completes (before the form or the viewer changes). Drives the
 * confirmation's account offer, which sends that address a code. Null for an
 * order placed signed in.
 */
data class CompletedGuest(val email: String, val name: String?) {
    companion object {
        /**
         * The guest behind an order that just completed: [asGuest] when it was
         * checked out signed out, with [buyer]'s details. A blank name stays
         * null — never an invented one; the server names a new account after
         * the address.
         */
        fun of(asGuest: Boolean, buyer: GuestBuyer?): CompletedGuest? {
            if (!asGuest || buyer == null) return null
            val email = buyer.email.trim().takeIf { it.isNotEmpty() } ?: return null
            return CompletedGuest(email, buyer.name.trim().ifEmpty { null })
        }
    }
}

/**
 * The account a guest can make, offered on the confirmation of a purchase or
 * booking they checked out without signing in. One tap sends a create-account
 * code to the address they paid with (`createAccount(email, name)`), then the
 * sign-in sheet opens already on its code step, in create-account mode
 * ([SignInIntent.CreateAccount]). Redeeming it makes (or finds) the account
 * for that address and links the order to it, as the receipt's "Create
 * Sessions account" link does. The web's `startCreateAccount` on the session
 * sheet and purchase models, and the Kotlin twin of the iOS offer.
 *
 * It replaces a line at checkout that promised an account nothing made.
 *
 * @param send The create-account call ([website.sessions.core.auth.AuthClient.createAccount]).
 * @param requestSignIn Raises the sign-in sheet ([AppSession.requestSignIn]).
 */
class GuestAccountOffer(
    private val scope: CoroutineScope,
    private val send: suspend (email: String, name: String?) -> List<OperationError>,
    private val requestSignIn: (SignInIntent) -> Unit,
) {
    private val _busy = MutableStateFlow(false)

    /** The code is on its way: the card's strip spins and stops taking taps. */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /**
     * "Create account": the code goes out, and the sheet opens on its code
     * step. Refused, it opens on the create-account form with the reason, for
     * the guest to fix or retry from there.
     */
    fun start(guest: CompletedGuest, businessName: String?, businessIconUrl: String?) {
        if (_busy.value) return
        _busy.value = true
        scope.launch {
            try {
                val sendError: UiText? = try {
                    val errors = send(guest.email, guest.name)
                    if (errors.isEmpty()) null else errors.first().message.orUiText(R.string.auth_error_send_failed)
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    e.toUiText(R.string.auth_error_send_failed)
                }
                requestSignIn(SignInIntent.CreateAccount(guest.email, guest.name, businessName, businessIconUrl, sendError))
            } finally {
                _busy.value = false
            }
        }
    }

    companion object {
        /**
         * Whether the confirmation offers the account: the order was completed
         * as a guest, and the viewer is still signed out. Gone once they have
         * made it, or signed in.
         */
        fun shows(guest: CompletedGuest?, signedIn: Boolean): Boolean = guest != null && !signedIn
    }
}
